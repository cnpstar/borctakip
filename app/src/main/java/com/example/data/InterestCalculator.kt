package com.example.data

import com.example.data.model.DebtCategory
import com.example.data.model.DebtEntity
import com.example.data.model.DebtWithInstallments
import com.example.data.model.PlanType
import kotlin.math.pow
import kotlin.math.roundToLong

data class AmortizationRow(
    val periodNumber: Int,
    val totalPeriods: Int,
    val payment: Double,
    val principalPart: Double,
    val netInterestPart: Double,
    val kkdfPart: Double,
    val bsmvPart: Double,
    val remainingPrincipalAfter: Double,
) {
    val totalTaxPart: Double get() = kkdfPart + bsmvPart
    val totalInterestAndTax: Double get() = netInterestPart + totalTaxPart
}

data class LoanCalculationSummary(
    val principalAmount: Double,
    val monthlyInterestRatePercent: Double,
    val includeKkdfBsmv: Boolean,
    val effectiveMonthlyRatePercent: Double,
    val totalTermMonths: Int,
    val remainingTermMonths: Int,
    val priorPaidInstallments: Int,
    val monthlyInstallment: Double,
    val totalRepaymentAllTerms: Double,
    val totalNetInterestAllTerms: Double,
    val totalKkdfAllTerms: Double,
    val totalBsmvAllTerms: Double,
    val remainingRepayment: Double,
    val remainingPrincipal: Double,
    val remainingNetInterest: Double,
    val remainingTax: Double,
    val schedule: List<AmortizationRow>,
) {
    val totalTaxAllTerms: Double get() = totalKkdfAllTerms + totalBsmvAllTerms
    val totalCostAllTerms: Double get() = totalNetInterestAllTerms + totalTaxAllTerms
    val remainingSchedule: List<AmortizationRow>
        get() = schedule.drop(priorPaidInstallments.coerceIn(0, schedule.size))
}

data class RevolvingInterestPreview(
    val balance: Double,
    val monthlyInterestRatePercent: Double,
    val includeKkdfBsmv: Boolean,
    val effectiveMonthlyRatePercent: Double,
    val monthlyNetInterest: Double,
    val monthlyKkdf: Double,
    val monthlyBsmv: Double,
    val monthlyTotalCost: Double,
    val dailyTotalCost: Double,
) {
    val monthlyTotalTax: Double get() = monthlyKkdf + monthlyBsmv
}

data class DebtCostBreakdown(
    val hasInterestData: Boolean,
    val principalTotal: Double,
    val netInterestTotal: Double,
    val kkdfTotal: Double,
    val bsmvTotal: Double,
    val grandTotal: Double,
    val monthlyInterestRatePercent: Double,
    val effectiveMonthlyRatePercent: Double,
    val includeKkdfBsmv: Boolean,
    val originalTermMonths: Int,
    val priorPaidInstallments: Int,
    val installmentBreakdowns: Map<Long, AmortizationRow>,
) {
    val totalTax: Double get() = kkdfTotal + bsmvTotal
    val totalInterestAndTax: Double get() = netInterestTotal + totalTax
    val principalFraction: Float
        get() = if (grandTotal > 0.0) (principalTotal / grandTotal).toFloat().coerceIn(0f, 1f) else 1f
    val netInterestFraction: Float
        get() = if (grandTotal > 0.0) (netInterestTotal / grandTotal).toFloat().coerceIn(0f, 1f) else 0f
    val taxFraction: Float
        get() = if (grandTotal > 0.0) (totalTax / grandTotal).toFloat().coerceIn(0f, 1f) else 0f
}

object InterestCalculator {
    const val KKDF_RATE: Double = 0.15
    const val BSMV_RATE: Double = 0.15

    fun taxMultiplier(includeKkdfBsmv: Boolean): Double =
        if (includeKkdfBsmv) 1.0 + KKDF_RATE + BSMV_RATE else 1.0

    fun defaultIncludeKkdfBsmv(category: DebtCategory): Boolean = when (category) {
        DebtCategory.LOAN,
        DebtCategory.OVERDRAFT,
        DebtCategory.CASH_ADVANCE,
        DebtCategory.CREDIT_CARD -> true
        DebtCategory.SUBSCRIPTION_BILL,
        DebtCategory.OTHER -> false
    }

    fun effectiveMonthlyRatePercent(
        monthlyInterestRatePercent: Double,
        includeKkdfBsmv: Boolean,
    ): Double {
        val clean = monthlyInterestRatePercent.coerceAtLeast(0.0)
        return clean * taxMultiplier(includeKkdfBsmv)
    }

    fun calculateForwardLoan(
        principalAmount: Double,
        monthlyInterestRatePercent: Double,
        totalTermMonths: Int,
        remainingTermMonths: Int = totalTermMonths,
        includeKkdfBsmv: Boolean = true,
    ): LoanCalculationSummary {
        val safePrincipal = principalAmount.coerceAtLeast(0.0)
        val n = totalTermMonths.coerceIn(1, 360)
        val remN = remainingTermMonths.coerceIn(1, n)
        val priorPaid = (n - remN).coerceAtLeast(0)
        val nominalPct = monthlyInterestRatePercent.coerceAtLeast(0.0)
        val mult = taxMultiplier(includeKkdfBsmv)
        val effPct = nominalPct * mult
        val effRate = effPct / 100.0

        val rawMonthlyPayment = if (safePrincipal <= 0.0) {
            0.0
        } else if (effRate <= 1e-9) {
            safePrincipal / n
        } else {
            val factor = (1.0 + effRate).pow(n.toDouble())
            if (!factor.isFinite()) {
                safePrincipal * effRate
            } else {
                safePrincipal * (effRate * factor) / (factor - 1.0)
            }
        }
        val monthlyInstallment = round2(rawMonthlyPayment)

        val rows = mutableListOf<AmortizationRow>()
        var balance = safePrincipal
        var sumNetInterest = 0.0
        var sumKkdf = 0.0
        var sumBsmv = 0.0
        var sumPayment = 0.0

        for (period in 1..n) {
            if (balance <= 0.005) {
                balance = 0.0
                rows.add(
                    AmortizationRow(
                        periodNumber = period,
                        totalPeriods = n,
                        payment = 0.0,
                        principalPart = 0.0,
                        netInterestPart = 0.0,
                        kkdfPart = 0.0,
                        bsmvPart = 0.0,
                        remainingPrincipalAfter = 0.0,
                    )
                )
                continue
            }
            val netInterest = if (effRate <= 1e-9) 0.0 else round2(balance * (nominalPct / 100.0))
            val kkdf = if (includeKkdfBsmv && netInterest > 0.0) round2(netInterest * KKDF_RATE) else 0.0
            val bsmv = if (includeKkdfBsmv && netInterest > 0.0) round2(netInterest * BSMV_RATE) else 0.0
            val interestAndTax = netInterest + kkdf + bsmv

            val isLast = period == n
            val principalPart = if (isLast) {
                round2(balance)
            } else {
                round2((monthlyInstallment - interestAndTax).coerceIn(0.0, balance))
            }
            val actualPayment = if (isLast) {
                round2(principalPart + interestAndTax)
            } else {
                monthlyInstallment
            }
            balance = round2((balance - principalPart).coerceAtLeast(0.0))

            sumNetInterest += netInterest
            sumKkdf += kkdf
            sumBsmv += bsmv
            sumPayment += actualPayment

            rows.add(
                AmortizationRow(
                    periodNumber = period,
                    totalPeriods = n,
                    payment = actualPayment,
                    principalPart = principalPart,
                    netInterestPart = netInterest,
                    kkdfPart = kkdf,
                    bsmvPart = bsmv,
                    remainingPrincipalAfter = balance,
                )
            )
        }

        val remRows = rows.drop(priorPaid)
        return LoanCalculationSummary(
            principalAmount = round2(safePrincipal),
            monthlyInterestRatePercent = nominalPct,
            includeKkdfBsmv = includeKkdfBsmv,
            effectiveMonthlyRatePercent = effPct,
            totalTermMonths = n,
            remainingTermMonths = remN,
            priorPaidInstallments = priorPaid,
            monthlyInstallment = monthlyInstallment,
            totalRepaymentAllTerms = round2(sumPayment),
            totalNetInterestAllTerms = round2(sumNetInterest),
            totalKkdfAllTerms = round2(sumKkdf),
            totalBsmvAllTerms = round2(sumBsmv),
            remainingRepayment = round2(remRows.sumOf { it.payment }),
            remainingPrincipal = round2(remRows.sumOf { it.principalPart }),
            remainingNetInterest = round2(remRows.sumOf { it.netInterestPart }),
            remainingTax = round2(remRows.sumOf { it.totalTaxPart }),
            schedule = rows,
        )
    }

    /**
     * Inverse annuity solver:
     * Given principal P, total term n, and fixed monthly installment PMT,
     * solves for nominal monthly interest rate (%) accounting for optional KKDF+BSMV.
     */
    fun solveMonthlyInterestRatePercent(
        principalAmount: Double,
        monthlyInstallment: Double,
        totalTermMonths: Int,
        includeKkdfBsmv: Boolean = true,
    ): Double? {
        if (principalAmount <= 0.0 || monthlyInstallment <= 0.0 || totalTermMonths <= 0) {
            return null
        }
        val totalRepaid = monthlyInstallment * totalTermMonths
        if (totalRepaid <= principalAmount + 0.01) {
            return 0.0
        }
        if (totalTermMonths == 1) {
            val effRate = (monthlyInstallment - principalAmount) / principalAmount
            val nominalPct = (effRate / taxMultiplier(includeKkdfBsmv)) * 100.0
            return round2(nominalPct.coerceAtLeast(0.0))
        }

        var low = 0.0
        var high = 1.0 // 100% effective monthly rate upper bound
        // Expand upper bound if needed for extreme rates
        while (annuityPayment(principalAmount, high, totalTermMonths) < monthlyInstallment && high < 10.0) {
            high *= 2.0
        }

        repeat(72) {
            val mid = (low + high) / 2.0
            val pmt = annuityPayment(principalAmount, mid, totalTermMonths)
            if (pmt < monthlyInstallment) {
                low = mid
            } else {
                high = mid
            }
        }

        val effRate = (low + high) / 2.0
        val nominalPct = (effRate / taxMultiplier(includeKkdfBsmv)) * 100.0
        return round2(nominalPct.coerceAtLeast(0.0))
    }

    fun calculateRevolvingPreview(
        balance: Double,
        monthlyInterestRatePercent: Double,
        includeKkdfBsmv: Boolean = true,
    ): RevolvingInterestPreview {
        val safeBal = balance.coerceAtLeast(0.0)
        val nominalPct = monthlyInterestRatePercent.coerceAtLeast(0.0)
        val effPct = effectiveMonthlyRatePercent(nominalPct, includeKkdfBsmv)
        val netInt = round2(safeBal * (nominalPct / 100.0))
        val kkdf = if (includeKkdfBsmv && netInt > 0.0) round2(netInt * KKDF_RATE) else 0.0
        val bsmv = if (includeKkdfBsmv && netInt > 0.0) round2(netInt * BSMV_RATE) else 0.0
        val total = round2(netInt + kkdf + bsmv)
        return RevolvingInterestPreview(
            balance = round2(safeBal),
            monthlyInterestRatePercent = nominalPct,
            includeKkdfBsmv = includeKkdfBsmv,
            effectiveMonthlyRatePercent = effPct,
            monthlyNetInterest = netInt,
            monthlyKkdf = kkdf,
            monthlyBsmv = bsmv,
            monthlyTotalCost = total,
            dailyTotalCost = round2(total / 30.0),
        )
    }

    fun computeDebtCostBreakdown(dwi: DebtWithInstallments): DebtCostBreakdown {
        val debt = dwi.debt
        val sorted = dwi.sortedInstallments
        val totalPlanned = dwi.trackedTotalPlanned
        val ratePct = debt.monthlyInterestRate.coerceAtLeast(0.0)
        val includeTax = debt.includeKkdfBsmv
        val effPct = effectiveMonthlyRatePercent(ratePct, includeTax)
        val originalTerm = if (debt.originalTermMonths > 0) {
            debt.originalTermMonths
        } else {
            (debt.priorPaidInstallments + sorted.size).coerceAtLeast(1)
        }
        val priorPaid = debt.priorPaidInstallments.coerceAtLeast(0)

        if (ratePct <= 0.0001) {
            return DebtCostBreakdown(
                hasInterestData = false,
                principalTotal = totalPlanned,
                netInterestTotal = 0.0,
                kkdfTotal = 0.0,
                bsmvTotal = 0.0,
                grandTotal = totalPlanned,
                monthlyInterestRatePercent = 0.0,
                effectiveMonthlyRatePercent = 0.0,
                includeKkdfBsmv = includeTax,
                originalTermMonths = originalTerm,
                priorPaidInstallments = priorPaid,
                installmentBreakdowns = emptyMap(),
            )
        }

        // For revolving / monthly recurring (KMH, credit card) or single payment with interest rate:
        if (debt.planType == PlanType.MONTHLY_RECURRING || debt.planType == PlanType.SINGLE_DEADLINE) {
            val isSingleInclusive = debt.planType == PlanType.SINGLE_DEADLINE &&
                debt.principalAmount > 0.0 &&
                totalPlanned > debt.principalAmount + 0.01

            if (isSingleInclusive) {
                val taxMult = taxMultiplier(includeTax)
                val perInstallmentMap = sorted.associate { inst ->
                    val ratio = if (totalPlanned > 0.0) inst.amount / totalPlanned else 1.0
                    val principalPortion = round2((debt.principalAmount * ratio).coerceIn(0.0, inst.amount))
                    val costTotal = round2((inst.amount - principalPortion).coerceAtLeast(0.0))
                    val netInt = round2(costTotal / taxMult)
                    val kkdf = if (includeTax && costTotal > 0.0) round2(netInt * KKDF_RATE) else 0.0
                    val bsmv = if (includeTax && costTotal > 0.0) {
                        round2((costTotal - netInt - kkdf).coerceAtLeast(0.0))
                    } else {
                        0.0
                    }
                    inst.id to AmortizationRow(
                        periodNumber = priorPaid + inst.installmentNumber,
                        totalPeriods = originalTerm,
                        payment = round2(inst.amount),
                        principalPart = principalPortion,
                        netInterestPart = netInt,
                        kkdfPart = kkdf,
                        bsmvPart = bsmv,
                        remainingPrincipalAfter = 0.0,
                    )
                }
                val principalSum = round2(perInstallmentMap.values.sumOf { it.principalPart })
                val netIntSum = round2(perInstallmentMap.values.sumOf { it.netInterestPart })
                val kkdfSum = round2(perInstallmentMap.values.sumOf { it.kkdfPart })
                val bsmvSum = round2(perInstallmentMap.values.sumOf { it.bsmvPart })
                return DebtCostBreakdown(
                    hasInterestData = true,
                    principalTotal = principalSum,
                    netInterestTotal = netIntSum,
                    kkdfTotal = kkdfSum,
                    bsmvTotal = bsmvSum,
                    grandTotal = round2(principalSum + netIntSum + kkdfSum + bsmvSum),
                    monthlyInterestRatePercent = ratePct,
                    effectiveMonthlyRatePercent = effPct,
                    includeKkdfBsmv = includeTax,
                    originalTermMonths = originalTerm,
                    priorPaidInstallments = priorPaid,
                    installmentBreakdowns = perInstallmentMap,
                )
            }

            // Revolving / principal-only statement assumption: monthly interest+tax accrues on top of balance
            val basePrincipal = when {
                debt.planType == PlanType.MONTHLY_RECURRING && dwi.remainingTotal > 0.0 -> dwi.remainingTotal
                debt.principalAmount > 0.0 -> debt.principalAmount
                else -> totalPlanned
            }
            val preview = calculateRevolvingPreview(basePrincipal, ratePct, includeTax)
            val perInstallmentMap = sorted.associate { inst ->
                val instPreview = calculateRevolvingPreview(inst.amount, ratePct, includeTax)
                val netInt = instPreview.monthlyNetInterest
                val kkdf = instPreview.monthlyKkdf
                val bsmv = instPreview.monthlyBsmv
                inst.id to AmortizationRow(
                    periodNumber = priorPaid + inst.installmentNumber,
                    totalPeriods = originalTerm,
                    payment = round2(inst.amount + instPreview.monthlyTotalCost),
                    principalPart = round2(inst.amount),
                    netInterestPart = netInt,
                    kkdfPart = kkdf,
                    bsmvPart = bsmv,
                    remainingPrincipalAfter = 0.0,
                )
            }
            return DebtCostBreakdown(
                hasInterestData = true,
                principalTotal = round2(basePrincipal),
                netInterestTotal = preview.monthlyNetInterest,
                kkdfTotal = preview.monthlyKkdf,
                bsmvTotal = preview.monthlyBsmv,
                grandTotal = round2(basePrincipal + preview.monthlyTotalCost),
                monthlyInterestRatePercent = ratePct,
                effectiveMonthlyRatePercent = effPct,
                includeKkdfBsmv = includeTax,
                originalTermMonths = originalTerm,
                priorPaidInstallments = priorPaid,
                installmentBreakdowns = perInstallmentMap,
            )
        }

        // Installment loan: compute amortization schedule from original principal (or solve principal if missing)
        val inferredPrincipal = if (debt.principalAmount > 0.0) {
            debt.principalAmount
        } else if (ratePct > 0.0001 && sorted.isNotEmpty()) {
            val avgPmt = totalPlanned / sorted.size
            val effRate = effPct / 100.0
            val factor = (1.0 + effRate).pow(originalTerm.toDouble())
            if (!factor.isFinite()) {
                round2(avgPmt / effRate)
            } else {
                round2(avgPmt * (factor - 1.0) / (effRate * factor))
            }
        } else {
            totalPlanned
        }

        val remTermForCalc = if (priorPaid > 0) {
            (originalTerm - priorPaid).coerceIn(1, originalTerm)
        } else {
            sorted.size.coerceIn(1, originalTerm)
        }
        val summary = calculateForwardLoan(
            principalAmount = inferredPrincipal,
            monthlyInterestRatePercent = ratePct,
            totalTermMonths = originalTerm,
            remainingTermMonths = remTermForCalc,
            includeKkdfBsmv = includeTax,
        )

        val rowMap = mutableMapOf<Long, AmortizationRow>()
        val remSchedule = summary.remainingSchedule
        sorted.forEachIndexed { idx, inst ->
            val row = remSchedule.getOrNull(idx)
            if (row != null) {
                rowMap[inst.id] = row
            }
        }

        val displayPrincipal = if (priorPaid > 0) summary.remainingPrincipal else summary.principalAmount
        val displayNetInt = if (priorPaid > 0) summary.remainingNetInterest else summary.totalNetInterestAllTerms
        val displayKkdf = if (priorPaid > 0) round2(remSchedule.sumOf { it.kkdfPart }) else summary.totalKkdfAllTerms
        val displayBsmv = if (priorPaid > 0) round2(remSchedule.sumOf { it.bsmvPart }) else summary.totalBsmvAllTerms
        val displayTotal = round2(displayPrincipal + displayNetInt + displayKkdf + displayBsmv)

        return DebtCostBreakdown(
            hasInterestData = true,
            principalTotal = displayPrincipal,
            netInterestTotal = displayNetInt,
            kkdfTotal = displayKkdf,
            bsmvTotal = displayBsmv,
            grandTotal = displayTotal.coerceAtLeast(0.01),
            monthlyInterestRatePercent = ratePct,
            effectiveMonthlyRatePercent = effPct,
            includeKkdfBsmv = includeTax,
            originalTermMonths = originalTerm,
            priorPaidInstallments = priorPaid,
            installmentBreakdowns = rowMap,
        )
    }

    fun effectiveMonthlyRateForDebt(debt: DebtEntity): Double =
        effectiveMonthlyRatePercent(debt.monthlyInterestRate, debt.includeKkdfBsmv)

    fun formatPercent(value: Double): String {
        val clean = if (value < 0.0) 0.0 else value
        return String.format(java.util.Locale.forLanguageTag("tr-TR"), "%%%.2f", clean)
    }

    private fun annuityPayment(principal: Double, rate: Double, n: Int): Double {
        if (rate <= 1e-10) return principal / n
        val factor = (1.0 + rate).pow(n.toDouble())
        if (!factor.isFinite()) return round2(principal * rate)
        return principal * (rate * factor) / (factor - 1.0)
    }

    fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0
}
