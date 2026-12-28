package com.example.data.model

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

enum class DebtCategory(
    val titleTr: String,
    val shortTitleTr: String,
    val defaultPlanType: PlanType,
) {
    LOAN(
        titleTr = "Kredi",
        shortTitleTr = "Kredi",
        defaultPlanType = PlanType.INSTALLMENT,
    ),
    OVERDRAFT(
        titleTr = "Ek Hesap (KMH)",
        shortTitleTr = "Ek Hesap",
        defaultPlanType = PlanType.INSTALLMENT,
    ),
    CREDIT_CARD(
        titleTr = "Kredi Kartı",
        shortTitleTr = "Kredi Kartı",
        defaultPlanType = PlanType.MONTHLY_RECURRING,
    ),
    CASH_ADVANCE(
        titleTr = "Nakit Avans",
        shortTitleTr = "Nakit Avans",
        defaultPlanType = PlanType.INSTALLMENT,
    ),
    SUBSCRIPTION_BILL(
        titleTr = "Fatura / Abonelik",
        shortTitleTr = "Fatura",
        defaultPlanType = PlanType.MONTHLY_RECURRING,
    ),
    OTHER(
        titleTr = "Diğer Borç",
        shortTitleTr = "Diğer",
        defaultPlanType = PlanType.SINGLE_DEADLINE,
    );

    companion object {
        fun fromNameSafe(name: String): DebtCategory =
            entries.firstOrNull { it.name == name } ?: OTHER
    }
}

enum class CreditCardStatementMode(
    val titleTr: String,
    val subtitleTr: String,
) {
    PENDING_STATEMENT(
        titleTr = "Ekstre Bekleniyor",
        subtitleTr = "Tutar belli değil; kesilince tek tıkla girilir, ödendikçe sonraki ay açılır",
    ),
    CURRENT_KNOWN(
        titleTr = "Bu Ayın Ekstresi Belli",
        subtitleTr = "Bu ayın tutarı girilir; ödendikçe sonraki ay otomatik açılır",
    ),
}

enum class PlanType(
    val titleTr: String,
    val subtitleTr: String,
) {
    INSTALLMENT(
        titleTr = "Taksitli Vade",
        subtitleTr = "Kredi ve taksitli nakit avans ödeme planı",
    ),
    SINGLE_DEADLINE(
        titleTr = "Tek Ödeme (Son Tarih)",
        subtitleTr = "Belirli bir vade/son ödeme tarihli tek borç",
    ),
    MONTHLY_RECURRING(
        titleTr = "Aylık Döngü (Sürekli)",
        subtitleTr = "Kredi kartı, ek hesap veya aylık abonelik — ödendikçe sonraki ay açılır",
    );

    companion object {
        fun fromNameSafe(name: String): PlanType =
            entries.firstOrNull { it.name == name } ?: SINGLE_DEADLINE
    }
}

enum class AmountInputMode(val titleTr: String) {
    PRINCIPAL_WITH_INTEREST("Ana Paradan"),
    PER_INSTALLMENT("Hazır Taksit"),
    TOTAL_DEBT("Toplam Tutar"),
    CUSTOM_SCHEDULE("Özel Plan"),
}

/**
 * In-memory draft for a single custom or deferred (broken-period) installment during debt creation.
 */
data class CustomInstallmentDraft(
    val amount: Double,
    val dueDateEpochDay: Long,
)

/**
 * In-memory patch for atomic bulk installment editing on an existing debt.
 */
data class InstallmentEditPatch(
    val installmentId: Long,
    val amount: Double,
    val dueDateEpochDay: Long,
    val isAmountPending: Boolean = false,
)

@Entity(tableName = "debts")
data class DebtEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val institution: String = "",
    val category: DebtCategory = DebtCategory.LOAN,
    val planType: PlanType = PlanType.INSTALLMENT,
    val totalAmount: Double,
    val installmentCount: Int = 1,
    val firstDueDateEpochDay: Long,
    val maturityDateEpochDay: Long,
    val reminderDaysBefore: Int = 3,
    val isAutoPay: Boolean = false,
    val tags: String = "",
    val notes: String = "",
    val renewalPolicyType: String = "",
    val renewalDateEpochDay: Long? = null,
    val renewalWarningDaysBefore: Int = 0,
    val principalAmount: Double = 0.0,
    val monthlyInterestRate: Double = 0.0,
    val includeKkdfBsmv: Boolean = true,
    val originalTermMonths: Int = 0,
    val priorPaidInstallments: Int = 0,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val isArchived: Boolean = false,
    val archivedAtEpochDay: Long? = null,
    val archivedUsdRate: Double? = null,
    val archivedEurRate: Double? = null,
    val archivedGoldGramRate: Double? = null,
    val archivedGoldQuarterRate: Double? = null,
) {
    val hasPolicyRenewal: Boolean
        get() = renewalDateEpochDay != null

    val isOpenEndedRecurring: Boolean
        get() = planType == PlanType.MONTHLY_RECURRING

    val hasInterestRate: Boolean
        get() = monthlyInterestRate > 0.0001

    val effectiveMonthlyInterestRate: Double
        get() = if (includeKkdfBsmv) monthlyInterestRate * 1.30 else monthlyInterestRate

    val effectivePriorPaidCount: Int
        get() = if (planType == PlanType.INSTALLMENT) priorPaidInstallments.coerceAtLeast(0) else 0

    fun displayInstallmentNumber(inst: InstallmentEntity): Int =
        if (planType == PlanType.INSTALLMENT) {
            effectivePriorPaidCount + inst.installmentNumber
        } else {
            inst.installmentNumber
        }

    fun displayTotalInstallments(inst: InstallmentEntity): Int =
        if (planType == PlanType.INSTALLMENT) {
            maxOf(originalTermMonths, effectivePriorPaidCount + inst.totalInstallments)
        } else {
            inst.totalInstallments
        }

    val renewalCategoryEnum: AnnualExpenseCategory?
        get() = if (renewalPolicyType.isBlank()) null else AnnualExpenseCategory.fromNameSafe(renewalPolicyType)

    val effectiveRenewalWarningDays: Int
        get() = when {
            renewalWarningDaysBefore > 0 -> renewalWarningDaysBefore
            renewalCategoryEnum != null -> renewalCategoryEnum!!.legalRenewalWindowDays
            else -> 15
        }

    fun renewalDaysRemaining(todayEpochDay: Long): Long? =
        renewalDateEpochDay?.let { it - todayEpochDay }

    fun isRenewalWindowActive(todayEpochDay: Long): Boolean {
        val diff = renewalDaysRemaining(todayEpochDay) ?: return false
        return diff <= effectiveRenewalWarningDays.toLong()
    }
}

@Entity(
    tableName = "installments",
    foreignKeys = [
        ForeignKey(
            entity = DebtEntity::class,
            parentColumns = ["id"],
            childColumns = ["debtId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index(value = ["debtId"]), Index(value = ["dueDateEpochDay"])],
)
data class InstallmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val debtId: Long,
    val installmentNumber: Int,
    val totalInstallments: Int,
    val amount: Double,
    val dueDateEpochDay: Long,
    val isPaid: Boolean = false,
    val paidAtMillis: Long? = null,
    val isAmountPending: Boolean = false,
)

data class DebtWithInstallments(
    @Embedded val debt: DebtEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "debtId",
    )
    val installments: List<InstallmentEntity>,
) {
    val sortedInstallments: List<InstallmentEntity>
        get() = installments.sortedBy { it.dueDateEpochDay }

    val priorPaidCount: Int
        get() = debt.effectivePriorPaidCount

    val priorPaidAmount: Double
        get() {
            val prior = priorPaidCount
            if (prior <= 0) return 0.0
            val amounts = installments
                .filter { !it.isAmountPending && it.amount > 0.0 }
                .map { it.amount }
                .sorted()
            if (amounts.isEmpty()) return 0.0
            val refInstallment = amounts[amounts.size / 2]
            return kotlin.math.round(refInstallment * prior * 100.0) / 100.0
        }

    val trackedPaidCount: Int
        get() = installments.count { it.isPaid }

    val paidCount: Int
        get() = priorPaidCount + trackedPaidCount

    val totalInstallmentCount: Int
        get() = if (debt.planType == PlanType.INSTALLMENT) {
            maxOf(debt.originalTermMonths, priorPaidCount + installments.size)
        } else {
            installments.size
        }

    val trackedPaidTotal: Double
        get() = installments.filter { it.isPaid }.sumOf { it.amount }

    val paidTotal: Double
        get() = priorPaidAmount + trackedPaidTotal

    val remainingTotal: Double
        get() = installments.filter { !it.isPaid }.sumOf { it.amount }

    val trackedTotalPlanned: Double
        get() = installments.sumOf { it.amount }

    val totalPlanned: Double
        get() = priorPaidAmount + trackedTotalPlanned

    val pendingStatementCount: Int
        get() = installments.count { !it.isPaid && it.isAmountPending }

    val hasPendingStatements: Boolean
        get() = pendingStatementCount > 0

    val isAllInstallmentsPaid: Boolean
        get() = !debt.isOpenEndedRecurring && installments.isNotEmpty() && installments.all { it.isPaid }

    val isArchived: Boolean
        get() = debt.isArchived

    val hasArchivedRates: Boolean
        get() = (debt.archivedUsdRate ?: 0.0) > 0.0 ||
            (debt.archivedEurRate ?: 0.0) > 0.0 ||
            (debt.archivedGoldGramRate ?: 0.0) > 0.0 ||
            (debt.archivedGoldQuarterRate ?: 0.0) > 0.0

    val effectiveArchivedDateEpochDay: Long
        get() = debt.archivedAtEpochDay
            ?: installments.mapNotNull { it.paidAtMillis }.maxOrNull()?.let {
                com.example.data.DateUtils.millisLocalToEpochDay(it)
            }
            ?: debt.maturityDateEpochDay

    val progressFraction: Float
        get() = if (totalPlanned > 0.0) {
            (paidTotal / totalPlanned).toFloat().coerceIn(0f, 1f)
        } else if (totalInstallmentCount > 0) {
            (paidCount.toFloat() / totalInstallmentCount.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val nextUnpaidInstallment: InstallmentEntity?
        get() = sortedInstallments.firstOrNull { !it.isPaid }
}

data class InstallmentWithDebt(
    val installment: InstallmentEntity,
    val debt: DebtEntity,
)

data class ReminderSettings(
    val enabled: Boolean = true,
    val defaultDaysBefore: Int = 3,
    val reminderHour: Int = 9,
    val reminderMinute: Int = 0,
) {
    val formattedTime: String
        get() = String.format(java.util.Locale.US, "%02d:%02d", reminderHour.coerceIn(0, 23), reminderMinute.coerceIn(0, 59))
}
