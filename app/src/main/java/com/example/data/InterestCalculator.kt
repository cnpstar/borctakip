package com.example.data

import com.example.data.model.DebtCategory
import com.example.data.model.DebtEntity
import com.example.data.model.DebtWithInstallments
import com.example.data.model.PlanType
import java.math.BigDecimal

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
    val totalTaxPart: Double get() = MoneyMath.round2Double(MoneyMath.add(MoneyMath.bd(kkdfPart), MoneyMath.bd(bsmvPart)))
    val totalInterestAndTax: Double get() = MoneyMath.round2Double(MoneyMath.add(MoneyMath.bd(netInterestPart), MoneyMath.bd(totalTaxPart)))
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
    val totalTaxAllTerms: Double get() = MoneyMath.round2Double(MoneyMath.add(MoneyMath.bd(totalKkdfAllTerms), MoneyMath.bd(totalBsmvAllTerms)))
    val totalCostAllTerms: Double get() = MoneyMath.round2Double(MoneyMath.add(MoneyMath.bd(totalNetInterestAllTerms), MoneyMath.bd(totalTaxAllTerms)))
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
    val monthlyTotalTax: Double get() = MoneyMath.round2Double(MoneyMath.add(MoneyMath.bd(monthlyKkdf), MoneyMath.bd(monthlyBsmv)))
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
    val totalTax: Double get() = MoneyMath.round2Double(MoneyMath.add(MoneyMath.bd(kkdfTotal), MoneyMath.bd(bsmvTotal)))
    val totalInterestAndTax: Double get() = MoneyMath.round2Double(MoneyMath.add(MoneyMath.bd(netInterestTotal), MoneyMath.bd(totalTax)))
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

    private val KKDF_BD: BigDecimal = BigDecimal("0.15")
    private val BSMV_BD: BigDecimal = BigDecimal("0.15")
    private val TAX_MULT_BD: BigDecimal = BigDecimal("1.30")
    private val ZERO_RATE_EPSILON: BigDecimal = BigDecimal("0.000000001")
    private val SOLVER_TOLERANCE: BigDecimal = BigDecimal("0.01")
    private val TWO_BD: BigDecimal = BigDecimal("2")
    private val TEN_BD: BigDecimal = BigDecimal("10")

    fun taxMultiplier(includeKkdfBsmv: Boolean): Double =
        taxMultiplierBd(includeKkdfBsmv).toDouble()

    private fun taxMultiplierBd(includeKkdfBsmv: Boolean): BigDecimal =
        if (includeKkdfBsmv) TAX_MULT_BD else MoneyMath.ONE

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
        val clean = MoneyMath.nonNegative(monthlyInterestRatePercent)
        return MoneyMath.mul(clean, taxMultiplierBd(includeKkdfBsmv)).toDouble()
    }

    fun calculateForwardLoan(
        principalAmount: Double,
        monthlyInterestRatePercent: Double,
        totalTermMonths: Int,
        remainingTermMonths: Int = totalTermMonths,
        includeKkdfBsmv: Boolean = true,
    ): LoanCalculationSummary {
        val safePrincipal = MoneyMath.nonNegative(principalAmount)
        val n = totalTermMonths.coerceIn(1, 360)
        val remN = remainingTermMonths.coerceIn(1, n)
        val priorPaid = (n - remN).coerceAtLeast(0)
        val nominalPct = MoneyMath.nonNegative(monthlyInterestRatePercent)
        val mult = taxMultiplierBd(includeKkdfBsmv)
        val effPct = MoneyMath.mul(nominalPct, mult)
        val effRate = MoneyMath.div(effPct, MoneyMath.HUNDRED)
        val nominalRate = MoneyMath.div(nominalPct, MoneyMath.HUNDRED)

        val rawMonthlyPayment = MoneyMath.annuityPayment(safePrincipal, effRate, n)
        val monthlyInstallment = MoneyMath.round2(rawMonthlyPayment)

        val rows = mutableListOf<AmortizationRow>()
        var balance = safePrincipal
        var sumNetInterest = MoneyMath.ZERO
        var sumKkdf = MoneyMath.ZERO
        var sumBsmv = MoneyMath.ZERO
        var sumPayment = MoneyMath.ZERO

        for (period in 1..n) {
            if (balance <= MoneyMath.HALF_CENT) {
                balance = MoneyMath.ZERO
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
                    ),
                )
                continue
            }

            val netInterest = if (effRate <= ZERO_RATE_EPSILON) {
                MoneyMath.ZERO
            } else {
                MoneyMath.round2(MoneyMath.mul(balance, nominalRate))
            }
            val kkdf = if (includeKkdfBsmv && netInterest > MoneyMath.ZERO) {
                MoneyMath.round2(MoneyMath.mul(netInterest, KKDF_BD))
            } else {
                MoneyMath.ZERO
            }
            val bsmv = if (includeKkdfBsmv && netInterest > MoneyMath.ZERO) {
                MoneyMath.round2(MoneyMath.mul(netInterest, BSMV_BD))
            } else {
                MoneyMath.ZERO
            }
            val interestAndTax = MoneyMath.add(netInterest, MoneyMath.add(kkdf, bsmv))

            val isLast = period == n
            val principalPart = if (isLast) {
                MoneyMath.round2(balance)
            } else {
                MoneyMath.round2(
                    MoneyMath.clamp(
                        MoneyMath.sub(monthlyInstallment, interestAndTax),
                        MoneyMath.ZERO,
                        balance,
                    ),
                )
            }
            val actualPayment = if (isLast) {
                MoneyMath.round2(MoneyMath.add(principalPart, interestAndTax))
            } else {
                monthlyInstallment
            }
            balance = MoneyMath.round2(MoneyMath.sub(balance, principalPart).max(MoneyMath.ZERO))

            sumNetInterest = MoneyMath.add(sumNetInterest, netInterest)
            sumKkdf = MoneyMath.add(sumKkdf, kkdf)
            sumBsmv = MoneyMath.add(sumBsmv, bsmv)
            sumPayment = MoneyMath.add(sumPayment, actualPayment)

            rows.add(
                AmortizationRow(
                    periodNumber = period,
                    totalPeriods = n,
                    payment = actualPayment.toDouble(),
                    principalPart = principalPart.toDouble(),
                    netInterestPart = netInterest.toDouble(),
                    kkdfPart = kkdf.toDouble(),
                    bsmvPart = bsmv.toDouble(),
                    remainingPrincipalAfter = balance.toDouble(),
                ),
            )
        }

        val remRows = rows.drop(priorPaid)
        var remPayment = MoneyMath.ZERO
        var remPrincipal = MoneyMath.ZERO
        var remNetInt = MoneyMath.ZERO
        var remTax = MoneyMath.ZERO
        for (row in remRows) {
            remPayment = MoneyMath.add(remPayment, MoneyMath.bd(row.payment))
            remPrincipal = MoneyMath.add(remPrincipal, MoneyMath.bd(row.principalPart))
            remNetInt = MoneyMath.add(remNetInt, MoneyMath.bd(row.netInterestPart))
            remTax = MoneyMath.add(remTax, MoneyMath.bd(row.totalTaxPart))
        }

        return LoanCalculationSummary(
            principalAmount = MoneyMath.round2Double(safePrincipal),
            monthlyInterestRatePercent = nominalPct.toDouble(),
            includeKkdfBsmv = includeKkdfBsmv,
            effectiveMonthlyRatePercent = effPct.toDouble(),
            totalTermMonths = n,
            remainingTermMonths = remN,
            priorPaidInstallments = priorPaid,
            monthlyInstallment = monthlyInstallment.toDouble(),
            totalRepaymentAllTerms = MoneyMath.round2Double(sumPayment),
            totalNetInterestAllTerms = MoneyMath.round2Double(sumNetInterest),
            totalKkdfAllTerms = MoneyMath.round2Double(sumKkdf),
            totalBsmvAllTerms = MoneyMath.round2Double(sumBsmv),
            remainingRepayment = MoneyMath.round2Double(remPayment),
            remainingPrincipal = MoneyMath.round2Double(remPrincipal),
            remainingNetInterest = MoneyMath.round2Double(remNetInt),
            remainingTax = MoneyMath.round2Double(remTax),
            schedule = rows,
        )
    }

    /**
     * Inverse annuity solver using BigDecimal bisection:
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
        val principal = MoneyMath.bd(principalAmount)
        val targetPmt = MoneyMath.bd(monthlyInstallment)
        val totalRepaid = MoneyMath.mul(targetPmt, MoneyMath.bd(totalTermMonths))
        if (totalRepaid <= MoneyMath.add(principal, SOLVER_TOLERANCE)) {
            return 0.0
        }
        val taxMult = taxMultiplierBd(includeKkdfBsmv)
        if (totalTermMonths == 1) {
            val effRate = MoneyMath.div(MoneyMath.sub(targetPmt, principal), principal)
            val nominalPct = MoneyMath.mul(MoneyMath.div(effRate, taxMult), MoneyMath.HUNDRED)
            return MoneyMath.round2Double(nominalPct.max(MoneyMath.ZERO))
        }

        var low = MoneyMath.ZERO
        var high = MoneyMath.ONE // 100% effective monthly rate upper bound
        while (MoneyMath.annuityPayment(principal, high, totalTermMonths) < targetPmt && high < TEN_BD) {
            high = MoneyMath.mul(high, TWO_BD)
        }

        repeat(80) {
            val mid = MoneyMath.div(MoneyMath.add(low, high), TWO_BD)
            val pmt = MoneyMath.annuityPayment(principal, mid, totalTermMonths)
            if (pmt < targetPmt) {
                low = mid
            } else {
                high = mid
            }
        }

        val effRate = MoneyMath.div(MoneyMath.add(low, high), TWO_BD)
        val nominalPct = MoneyMath.mul(MoneyMath.div(effRate, taxMult), MoneyMath.HUNDRED)
        return MoneyMath.round2Double(nominalPct.max(MoneyMath.ZERO))
    }

    fun calculateRevolvingPreview(
        balance: Double,
        monthlyInterestRatePercent: Double,
        includeKkdfBsmv: Boolean = true,
    ): RevolvingInterestPreview {
        val safeBal = MoneyMath.nonNegative(balance)
        val nominalPct = MoneyMath.nonNegative(monthlyInterestRatePercent)
        val effPct = MoneyMath.mul(nominalPct, taxMultiplierBd(includeKkdfBsmv))
        val netInt = MoneyMath.round2(MoneyMath.mul(safeBal, MoneyMath.div(nominalPct, MoneyMath.HUNDRED)))
        val kkdf = if (includeKkdfBsmv && netInt > MoneyMath.ZERO) {
            MoneyMath.round2(MoneyMath.mul(netInt, KKDF_BD))
        } else {
            MoneyMath.ZERO
        }
        val bsmv = if (includeKkdfBsmv && netInt > MoneyMath.ZERO) {
            MoneyMath.round2(MoneyMath.mul(netInt, BSMV_BD))
        } else {
            MoneyMath.ZERO
        }
        val total = MoneyMath.round2(MoneyMath.add(netInt, MoneyMath.add(kkdf, bsmv)))
        val daily = MoneyMath.round2(MoneyMath.div(total, MoneyMath.THIRTY))
        return RevolvingInterestPreview(
            balance = MoneyMath.round2Double(safeBal),
            monthlyInterestRatePercent = nominalPct.toDouble(),
            includeKkdfBsmv = includeKkdfBsmv,
            effectiveMonthlyRatePercent = effPct.toDouble(),
            monthlyNetInterest = netInt.toDouble(),
            monthlyKkdf = kkdf.toDouble(),
            monthlyBsmv = bsmv.toDouble(),
            monthlyTotalCost = total.toDouble(),
            dailyTotalCost = daily.toDouble(),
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
                val taxMult = taxMultiplierBd(includeTax)
                val totalPlannedBd = MoneyMath.bd(totalPlanned)
                val debtPrincipalBd = MoneyMath.bd(debt.principalAmount)
                val perInstallmentMap = sorted.associate { inst ->
                    val instAmt = MoneyMath.bd(inst.amount)
                    val ratio = if (totalPlannedBd > MoneyMath.ZERO) {
                        MoneyMath.div(instAmt, totalPlannedBd)
                    } else {
                        MoneyMath.ONE
                    }
                    val principalPortion = MoneyMath.round2(
                        MoneyMath.clamp(MoneyMath.mul(debtPrincipalBd, ratio), MoneyMath.ZERO, instAmt),
                    )
                    val costTotal = MoneyMath.round2(MoneyMath.sub(instAmt, principalPortion).max(MoneyMath.ZERO))
                    val netInt = MoneyMath.round2(MoneyMath.div(costTotal, taxMult))
                    val kkdf = if (includeTax && costTotal > MoneyMath.ZERO) {
                        MoneyMath.round2(MoneyMath.mul(netInt, KKDF_BD))
                    } else {
                        MoneyMath.ZERO
                    }
                    val bsmv = if (includeTax && costTotal > MoneyMath.ZERO) {
                        MoneyMath.round2(MoneyMath.sub(MoneyMath.sub(costTotal, netInt), kkdf).max(MoneyMath.ZERO))
                    } else {
                        MoneyMath.ZERO
                    }
                    inst.id to AmortizationRow(
                        periodNumber = priorPaid + inst.installmentNumber,
                        totalPeriods = originalTerm,
                        payment = MoneyMath.round2Double(instAmt),
                        principalPart = principalPortion.toDouble(),
                        netInterestPart = netInt.toDouble(),
                        kkdfPart = kkdf.toDouble(),
                        bsmvPart = bsmv.toDouble(),
                        remainingPrincipalAfter = 0.0,
                    )
                }
                var principalSum = MoneyMath.ZERO
                var netIntSum = MoneyMath.ZERO
                var kkdfSum = MoneyMath.ZERO
                var bsmvSum = MoneyMath.ZERO
                for (row in perInstallmentMap.values) {
                    principalSum = MoneyMath.add(principalSum, MoneyMath.bd(row.principalPart))
                    netIntSum = MoneyMath.add(netIntSum, MoneyMath.bd(row.netInterestPart))
                    kkdfSum = MoneyMath.add(kkdfSum, MoneyMath.bd(row.kkdfPart))
                    bsmvSum = MoneyMath.add(bsmvSum, MoneyMath.bd(row.bsmvPart))
                }
                val grand = MoneyMath.add(
                    MoneyMath.add(principalSum, netIntSum),
                    MoneyMath.add(kkdfSum, bsmvSum),
                )
                return DebtCostBreakdown(
                    hasInterestData = true,
                    principalTotal = MoneyMath.round2Double(principalSum),
                    netInterestTotal = MoneyMath.round2Double(netIntSum),
                    kkdfTotal = MoneyMath.round2Double(kkdfSum),
                    bsmvTotal = MoneyMath.round2Double(bsmvSum),
                    grandTotal = MoneyMath.round2Double(grand),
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
                inst.id to AmortizationRow(
                    periodNumber = priorPaid + inst.installmentNumber,
                    totalPeriods = originalTerm,
                    payment = MoneyMath.round2Double(MoneyMath.add(MoneyMath.bd(inst.amount), MoneyMath.bd(instPreview.monthlyTotalCost))),
                    principalPart = round2(inst.amount),
                    netInterestPart = instPreview.monthlyNetInterest,
                    kkdfPart = instPreview.monthlyKkdf,
                    bsmvPart = instPreview.monthlyBsmv,
                    remainingPrincipalAfter = 0.0,
                )
            }
            return DebtCostBreakdown(
                hasInterestData = true,
                principalTotal = round2(basePrincipal),
                netInterestTotal = preview.monthlyNetInterest,
                kkdfTotal = preview.monthlyKkdf,
                bsmvTotal = preview.monthlyBsmv,
                grandTotal = MoneyMath.round2Double(MoneyMath.add(MoneyMath.bd(basePrincipal), MoneyMath.bd(preview.monthlyTotalCost))),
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
            val avgPmt = MoneyMath.div(MoneyMath.bd(totalPlanned), MoneyMath.bd(sorted.size))
            val effRate = MoneyMath.div(MoneyMath.bd(effPct), MoneyMath.HUNDRED)
            MoneyMath.round2Double(MoneyMath.presentValueFromAnnuity(avgPmt, effRate, originalTerm))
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
        val displayKkdf = if (priorPaid > 0) {
            MoneyMath.round2Double(remSchedule.fold(MoneyMath.ZERO) { acc, r -> MoneyMath.add(acc, MoneyMath.bd(r.kkdfPart)) })
        } else {
            summary.totalKkdfAllTerms
        }
        val displayBsmv = if (priorPaid > 0) {
            MoneyMath.round2Double(remSchedule.fold(MoneyMath.ZERO) { acc, r -> MoneyMath.add(acc, MoneyMath.bd(r.bsmvPart)) })
        } else {
            summary.totalBsmvAllTerms
        }
        val displayTotal = MoneyMath.round2Double(
            MoneyMath.add(
                MoneyMath.add(MoneyMath.bd(displayPrincipal), MoneyMath.bd(displayNetInt)),
                MoneyMath.add(MoneyMath.bd(displayKkdf), MoneyMath.bd(displayBsmv)),
            ),
        )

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

    fun round2(value: Double): Double = MoneyMath.round2Double(value)
}
