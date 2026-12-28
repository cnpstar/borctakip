package com.example.data

import com.example.data.model.AmountInputMode
import com.example.data.model.AnnualExpenseCategory
import com.example.data.model.DebtCategory
import com.example.data.model.DebtEntity
import com.example.data.model.DebtWithInstallments
import com.example.data.model.InstallmentEntity
import com.example.data.model.PlanType
import com.example.data.model.TagUtils
import kotlin.math.roundToLong

enum class ScheduleRestructureMode {
    /** Rule A: Only metadata changed; existing paid & unpaid installments remain untouched. */
    METADATA_ONLY,

    /** Rule B (Default): Paid installments are preserved untouched; unpaid installments are rebuilt. */
    PRESERVE_PAID_REBUILD_UNPAID,

    /** Rule C (Optional): All installments are deleted and regenerated from scratch. */
    FULL_REBUILD,
}

data class DebtEditRequest(
    val title: String,
    val institution: String,
    val category: DebtCategory,
    val planType: PlanType,
    val reminderDaysBefore: Int,
    val isAutoPay: Boolean = false,
    val tags: List<String>,
    val notes: String,
    val renewalCategory: AnnualExpenseCategory? = null,
    val renewalDateEpochDay: Long? = null,
    val renewalWarningDaysBefore: Int = 0,
    val principalAmount: Double = 0.0,
    val monthlyInterestRate: Double = 0.0,
    val includeKkdfBsmv: Boolean = true,
    val originalTermMonths: Int = 0,
    val priorPaidInstallments: Int = 0,
    val restructureMode: ScheduleRestructureMode = ScheduleRestructureMode.METADATA_ONLY,
    /** Amount for the schedule being built (remaining amount in Rule B, full amount in Rule C). */
    val scheduleAmountValue: Double = 0.0,
    val amountInputMode: AmountInputMode = AmountInputMode.TOTAL_DEBT,
    /** Installment count for the schedule being built (remaining unpaid count in Rule B, total count in Rule C). */
    val scheduleInstallmentCount: Int = 1,
    /** First due date for the newly built installments (first unpaid date in Rule B, first date in Rule C). */
    val scheduleFirstDueDateEpochDay: Long = 0L,
)

data class DebtRestructurePlan(
    val updatedDebt: DebtEntity,
    val updatedPaidInstallments: List<InstallmentEntity>,
    val newUnpaidInstallments: List<InstallmentEntity>,
    val replaceAll: Boolean,
    val shouldUpdateInstallments: Boolean,
)

object DebtRestructuringEngine {
    fun buildPlan(
        existing: DebtWithInstallments,
        request: DebtEditRequest,
    ): DebtRestructurePlan {
        val oldDebt = existing.debt
        val sortedExisting = existing.sortedInstallments
        val cleanRate = if (request.category == DebtCategory.SUBSCRIPTION_BILL) {
            0.0
        } else {
            request.monthlyInterestRate.coerceAtLeast(0.0)
        }
        val hasRenewal = request.renewalDateEpochDay != null && request.renewalCategory != null
        val baseUpdatedDebt = oldDebt.copy(
            title = request.title.trim(),
            institution = request.institution.trim(),
            category = request.category,
            planType = request.planType,
            reminderDaysBefore = request.reminderDaysBefore.coerceIn(0, 14),
            isAutoPay = request.isAutoPay,
            tags = TagUtils.serializeTags(request.tags),
            notes = request.notes.trim(),
            renewalPolicyType = if (hasRenewal) request.renewalCategory?.name.orEmpty() else "",
            renewalDateEpochDay = if (hasRenewal) request.renewalDateEpochDay else null,
            renewalWarningDaysBefore = if (hasRenewal) {
                if (request.renewalWarningDaysBefore > 0) {
                    request.renewalWarningDaysBefore
                } else {
                    request.renewalCategory?.legalRenewalWindowDays ?: 0
                }
            } else {
                0
            },
            principalAmount = roundTwoDecimals(request.principalAmount.coerceAtLeast(0.0)),
            monthlyInterestRate = cleanRate,
            includeKkdfBsmv = request.includeKkdfBsmv,
            originalTermMonths = request.originalTermMonths.coerceAtLeast(0),
            priorPaidInstallments = request.priorPaidInstallments.coerceAtLeast(0),
        )

        if (request.restructureMode == ScheduleRestructureMode.METADATA_ONLY) {
            val trackedCount = sortedExisting.size.coerceAtLeast(1)
            val clampedOriginalTerm = when {
                request.planType != PlanType.INSTALLMENT -> request.originalTermMonths.coerceIn(0, 360)
                request.originalTermMonths >= trackedCount -> request.originalTermMonths.coerceIn(1, 360)
                request.originalTermMonths > 0 -> trackedCount.coerceIn(1, 360)
                else -> 0
            }
            val clampedPriorPaid = if (request.planType == PlanType.INSTALLMENT) {
                val maxPrior = if (clampedOriginalTerm > 0) {
                    (clampedOriginalTerm - trackedCount).coerceAtLeast(0)
                } else {
                    360
                }
                request.priorPaidInstallments.coerceIn(0, maxPrior)
            } else {
                0
            }
            return DebtRestructurePlan(
                updatedDebt = baseUpdatedDebt.copy(
                    originalTermMonths = clampedOriginalTerm,
                    priorPaidInstallments = clampedPriorPaid,
                ),
                updatedPaidInstallments = emptyList(),
                newUnpaidInstallments = emptyList(),
                replaceAll = false,
                shouldUpdateInstallments = false,
            )
        }

        val targetCount = when (request.planType) {
            PlanType.SINGLE_DEADLINE -> 1
            PlanType.MONTHLY_RECURRING -> request.scheduleInstallmentCount.coerceIn(1, 240)
            PlanType.INSTALLMENT -> request.scheduleInstallmentCount.coerceIn(1, 240)
        }

        val preservedPaid = if (request.restructureMode == ScheduleRestructureMode.PRESERVE_PAID_REBUILD_UNPAID) {
            sortedExisting.filter { it.isPaid }
        } else {
            emptyList()
        }

        val totalInstallmentsInDb = preservedPaid.size + targetCount
        val startDueDate = if (request.scheduleFirstDueDateEpochDay > 0L) {
            request.scheduleFirstDueDateEpochDay
        } else {
            sortedExisting.firstOrNull { !it.isPaid }?.dueDateEpochDay
                ?: oldDebt.firstDueDateEpochDay
        }

        val generatedAmounts = buildInstallmentAmounts(
            planType = request.planType,
            amountValue = request.scheduleAmountValue.coerceAtLeast(0.0),
            amountInputMode = request.amountInputMode,
            count = targetCount,
            monthlyInterestRatePercent = cleanRate,
            includeKkdfBsmv = request.includeKkdfBsmv,
        )

        val updatedPaid = preservedPaid.mapIndexed { idx, inst ->
            inst.copy(
                installmentNumber = idx + 1,
                totalInstallments = totalInstallmentsInDb,
            )
        }

        val newUnpaid = generatedAmounts.mapIndexed { idx, amt ->
            InstallmentEntity(
                debtId = oldDebt.id,
                installmentNumber = preservedPaid.size + idx + 1,
                totalInstallments = totalInstallmentsInDb,
                amount = amt,
                dueDateEpochDay = DateUtils.addMonths(startDueDate, idx),
                isPaid = false,
                paidAtMillis = null,
                isAmountPending = false,
            )
        }

        val allAfter = updatedPaid + newUnpaid
        val totalAfter = roundTwoDecimals(allAfter.sumOf { it.amount })
        val firstDueAfter = allAfter.minOfOrNull { it.dueDateEpochDay } ?: startDueDate
        val maturityAfter = allAfter.maxOfOrNull { it.dueDateEpochDay } ?: startDueDate
        val safeOriginalTerm = when {
            request.planType != PlanType.INSTALLMENT -> totalInstallmentsInDb
            request.originalTermMonths >= totalInstallmentsInDb -> request.originalTermMonths.coerceIn(1, 360)
            else -> totalInstallmentsInDb
        }
        val safePriorPaid = if (request.planType == PlanType.INSTALLMENT) {
            request.priorPaidInstallments.coerceIn(0, (safeOriginalTerm - totalInstallmentsInDb).coerceAtLeast(0))
        } else {
            0
        }

        val storedPrincipal = when {
            request.amountInputMode == AmountInputMode.PRINCIPAL_WITH_INTEREST &&
                request.scheduleAmountValue > 0.0 -> roundTwoDecimals(request.scheduleAmountValue)
            request.principalAmount > 0.0 -> roundTwoDecimals(request.principalAmount)
            else -> oldDebt.principalAmount
        }

        val finalDebt = baseUpdatedDebt.copy(
            totalAmount = totalAfter,
            installmentCount = totalInstallmentsInDb,
            firstDueDateEpochDay = firstDueAfter,
            maturityDateEpochDay = maturityAfter,
            principalAmount = storedPrincipal,
            originalTermMonths = safeOriginalTerm,
            priorPaidInstallments = safePriorPaid,
            isArchived = if (newUnpaid.isNotEmpty()) false else oldDebt.isArchived,
        )

        return DebtRestructurePlan(
            updatedDebt = finalDebt,
            updatedPaidInstallments = updatedPaid,
            newUnpaidInstallments = newUnpaid,
            replaceAll = request.restructureMode == ScheduleRestructureMode.FULL_REBUILD,
            shouldUpdateInstallments = true,
        )
    }

    internal fun buildInstallmentAmounts(
        planType: PlanType,
        amountValue: Double,
        amountInputMode: AmountInputMode,
        count: Int,
        monthlyInterestRatePercent: Double,
        includeKkdfBsmv: Boolean,
    ): List<Double> {
        val safeCount = count.coerceAtLeast(1)
        val safeAmount = roundTwoDecimals(amountValue.coerceAtLeast(0.0))

        if (planType != PlanType.INSTALLMENT ||
            (safeCount == 1 && amountInputMode != AmountInputMode.PRINCIPAL_WITH_INTEREST)
        ) {
            return List(safeCount) { safeAmount }
        }

        return when (amountInputMode) {
            AmountInputMode.PRINCIPAL_WITH_INTEREST -> {
                val calc = InterestCalculator.calculateForwardLoan(
                    principalAmount = safeAmount,
                    monthlyInterestRatePercent = monthlyInterestRatePercent,
                    totalTermMonths = safeCount,
                    remainingTermMonths = safeCount,
                    includeKkdfBsmv = includeKkdfBsmv,
                )
                if (calc.remainingSchedule.size == safeCount) {
                    calc.remainingSchedule.map { roundTwoDecimals(it.payment) }
                } else {
                    List(safeCount) { roundTwoDecimals(calc.monthlyInstallment) }
                }
            }
            AmountInputMode.PER_INSTALLMENT -> {
                List(safeCount) { safeAmount }
            }
            AmountInputMode.TOTAL_DEBT,
            AmountInputMode.CUSTOM_SCHEDULE -> {
                val basePerInstallment = roundTwoDecimals(safeAmount / safeCount)
                val assignedSoFar = roundTwoDecimals(basePerInstallment * (safeCount - 1))
                val lastInstallment = roundTwoDecimals((safeAmount - assignedSoFar).coerceAtLeast(0.0))
                List(safeCount) { idx ->
                    if (idx == safeCount - 1) lastInstallment else basePerInstallment
                }
            }
        }
    }

    fun roundTwoDecimals(value: Double): Double =
        (value * 100.0).roundToLong() / 100.0
}
