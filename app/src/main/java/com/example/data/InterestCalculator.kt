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
    val isCustomOrIrregularSchedule: Boolean = false,
    val firstInstallmentDelta: Double = 0.0,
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

    /**
     * BigDecimal NPV/IRR bisection solver for arbitrary or broken-period (kırık vade) installment schedules.
     * Given principal P and the actual payment vector [PMT_1, ..., PMT_n], finds the nominal monthly
     * interest rate (%) accounting for optional KKDF + BSMV.
     *
     * Special banking accuracy: When the 1st installment is higher than a uniform tail [PMT_2..PMT_n]
     * (classic Turkish KMH / loan deferred-first-installment broken period), solving from the uniform
     * regular payment recovers the exact contractual nominal monthly rate (e.g., 3.00% on 84,000 TL / 3m),
     * while returning the effective IRR for fully irregular schedules.
     */
    fun solveMonthlyInterestRateFromSchedule(
        principalAmount: Double,
        installmentAmounts: List<Double>,
        includeKkdfBsmv: Boolean = true,
    ): Double? {
        val cleanAmounts = installmentAmounts.filter { it > 0.0 }
        if (principalAmount <= 0.0 || cleanAmounts.isEmpty()) return null
        val principal = MoneyMath.bd(principalAmount)
        val totalRepaid = cleanAmounts.fold(MoneyMath.ZERO) { acc, amt -> MoneyMath.add(acc, MoneyMath.bd(amt)) }
        if (totalRepaid <= MoneyMath.add(principal, SOLVER_TOLERANCE)) {
            return 0.0
        }
        val effRate = solveEffectiveMonthlyIrr(principal, cleanAmounts.map { MoneyMath.bd(it) })
        val taxMult = taxMultiplierBd(includeKkdfBsmv)
        val nominalPct = MoneyMath.mul(MoneyMath.div(effRate, taxMult), MoneyMath.HUNDRED)
        return MoneyMath.round2Double(nominalPct.max(MoneyMath.ZERO))
    }

    /**
     * Solves the effective periodic IRR r such that sum_{k=1..n} PMT_k / (1 + r)^k = principal.
     */
    private fun solveEffectiveMonthlyIrr(
        principal: BigDecimal,
        payments: List<BigDecimal>,
    ): BigDecimal {
        if (payments.isEmpty() || principal <= MoneyMath.ZERO) return MoneyMath.ZERO
        if (payments.size == 1) {
            return MoneyMath.div(MoneyMath.sub(payments[0], principal), principal).max(MoneyMath.ZERO)
        }
        fun presentValue(rate: BigDecimal): BigDecimal {
            val onePlusR = MoneyMath.add(MoneyMath.ONE, rate)
            var factor = MoneyMath.ONE
            var pv = MoneyMath.ZERO
            for (pmt in payments) {
                factor = MoneyMath.mul(factor, onePlusR)
                pv = MoneyMath.add(pv, MoneyMath.div(pmt, factor))
            }
            return pv
        }

        var low = MoneyMath.ZERO
        var high = MoneyMath.ONE
        while (presentValue(high) > principal && high < TEN_BD) {
            high = MoneyMath.mul(high, TWO_BD)
        }
        repeat(80) {
            val mid = MoneyMath.div(MoneyMath.add(low, high), TWO_BD)
            if (presentValue(mid) > principal) {
                low = mid
            } else {
                high = mid
            }
        }
        return MoneyMath.div(MoneyMath.add(low, high), TWO_BD).max(MoneyMath.ZERO)
    }

    /**
     * Computes an exact, zero-drift BigDecimal amortization breakdown directly from actual installment amounts.
     * Supports both deferred-first-installment (broken-period / kırık vade) and arbitrary custom schedules.
     */
    fun computeCustomScheduleBreakdown(
        principalAmount: Double,
        installments: List<com.example.data.model.InstallmentEntity>,
        nominalRatePercentHint: Double,
        includeKkdfBsmv: Boolean,
        originalTermMonths: Int,
        priorPaidInstallments: Int,
    ): DebtCostBreakdown {
        val active = installments.filter { !it.isAmountPending && it.amount > 0.0 }
        val totalPlannedBd = active.fold(MoneyMath.ZERO) { acc, inst -> MoneyMath.add(acc, MoneyMath.bd(inst.amount)) }
        val totalPlanned = MoneyMath.round2Double(totalPlannedBd)
        val taxMult = taxMultiplierBd(includeKkdfBsmv)

        if (active.isEmpty()) {
            return DebtCostBreakdown(
                hasInterestData = false,
                principalTotal = 0.0,
                netInterestTotal = 0.0,
                kkdfTotal = 0.0,
                bsmvTotal = 0.0,
                grandTotal = 0.0,
                monthlyInterestRatePercent = 0.0,
                effectiveMonthlyRatePercent = 0.0,
                includeKkdfBsmv = includeKkdfBsmv,
                originalTermMonths = originalTermMonths,
                priorPaidInstallments = priorPaidInstallments,
                installmentBreakdowns = emptyMap(),
                isCustomOrIrregularSchedule = false,
                firstInstallmentDelta = 0.0,
            )
        }

        val paymentsBd = active.map { MoneyMath.round2(MoneyMath.bd(it.amount)) }
        val firstDelta = if (active.size >= 2) {
            val tailSorted = active.drop(1).map { it.amount }.sorted()
            val tailMedian = tailSorted[tailSorted.size / 2]
            MoneyMath.round2Double(MoneyMath.sub(MoneyMath.bd(active.first().amount), MoneyMath.bd(tailMedian)))
        } else {
            0.0
        }

        val effectivePrincipalBd = if (principalAmount > 0.0 && MoneyMath.bd(principalAmount) < totalPlannedBd) {
            MoneyMath.round2(MoneyMath.bd(principalAmount))
        } else if (nominalRatePercentHint > 0.0001) {
            val effHint = MoneyMath.div(MoneyMath.mul(MoneyMath.bd(nominalRatePercentHint), taxMult), MoneyMath.HUNDRED)
            val onePlusR = MoneyMath.add(MoneyMath.ONE, effHint)
            var factor = MoneyMath.ONE
            var pv = MoneyMath.ZERO
            for (pmt in paymentsBd) {
                factor = MoneyMath.mul(factor, onePlusR)
                pv = MoneyMath.add(pv, MoneyMath.div(pmt, factor))
            }
            MoneyMath.round2(pv.min(totalPlannedBd))
        } else {
            totalPlannedBd
        }

        val totalCostBd = MoneyMath.round2(MoneyMath.sub(totalPlannedBd, effectivePrincipalBd).max(MoneyMath.ZERO))
        if (totalCostBd <= SOLVER_TOLERANCE) {
            var bal = effectivePrincipalBd
            val rowMap = linkedMapOf<Long, AmortizationRow>()
            active.forEachIndexed { idx, inst ->
                val pmt = paymentsBd[idx]
                bal = MoneyMath.round2(MoneyMath.sub(bal, pmt).max(MoneyMath.ZERO))
                rowMap[inst.id] = AmortizationRow(
                    periodNumber = priorPaidInstallments + inst.installmentNumber,
                    totalPeriods = originalTermMonths,
                    payment = pmt.toDouble(),
                    principalPart = pmt.toDouble(),
                    netInterestPart = 0.0,
                    kkdfPart = 0.0,
                    bsmvPart = 0.0,
                    remainingPrincipalAfter = bal.toDouble(),
                )
            }
            return DebtCostBreakdown(
                hasInterestData = false,
                principalTotal = totalPlanned,
                netInterestTotal = 0.0,
                kkdfTotal = 0.0,
                bsmvTotal = 0.0,
                grandTotal = totalPlanned,
                monthlyInterestRatePercent = 0.0,
                effectiveMonthlyRatePercent = 0.0,
                includeKkdfBsmv = includeKkdfBsmv,
                originalTermMonths = originalTermMonths,
                priorPaidInstallments = priorPaidInstallments,
                installmentBreakdowns = rowMap,
                isCustomOrIrregularSchedule = kotlin.math.abs(firstDelta) > 0.50,
                firstInstallmentDelta = firstDelta,
            )
        }

        // Detect classic deferred-first-installment (broken-period / kırık vade):
        // Tail installments [2..n] are uniform within 0.05 TL and installment 1 is strictly larger.
        val tailPayments = if (paymentsBd.size >= 2) paymentsBd.drop(1) else emptyList()
        val isUniformTail = tailPayments.isNotEmpty() &&
            MoneyMath.sub(tailPayments.max(), tailPayments.min()) <= BigDecimal("0.05")
        val firstDeltaBd = if (tailPayments.isNotEmpty()) {
            MoneyMath.sub(paymentsBd.first(), tailPayments.first())
        } else {
            MoneyMath.ZERO
        }
        val isDeferredFirstBrokenPeriod = isUniformTail &&
            firstDeltaBd > BigDecimal("0.05") &&
            MoneyMath.mul(tailPayments.first(), MoneyMath.bd(paymentsBd.size)) > MoneyMath.add(effectivePrincipalBd, SOLVER_TOLERANCE)

        val effRateForSchedule: BigDecimal
        val extraBrokenPeriodCostFirst: BigDecimal
        val displayNominalPct: Double
        val displayEffPct: Double

        if (isDeferredFirstBrokenPeriod) {
            // Regular annuity rate solved from principal + uniform regular installment across n periods
            val regPmt = tailPayments.first()
            val uniformList = List(paymentsBd.size) { regPmt }
            effRateForSchedule = solveEffectiveMonthlyIrr(effectivePrincipalBd, uniformList)
            extraBrokenPeriodCostFirst = MoneyMath.round2(firstDeltaBd)
            val solvedNominal = MoneyMath.round2Double(
                MoneyMath.mul(MoneyMath.div(effRateForSchedule, taxMult), MoneyMath.HUNDRED).max(MoneyMath.ZERO),
            )
            displayNominalPct = if (nominalRatePercentHint > 0.0001) nominalRatePercentHint else solvedNominal
            displayEffPct = effectiveMonthlyRatePercent(displayNominalPct, includeKkdfBsmv)
        } else {
            effRateForSchedule = solveEffectiveMonthlyIrr(effectivePrincipalBd, paymentsBd)
            extraBrokenPeriodCostFirst = MoneyMath.ZERO
            val solvedNominal = MoneyMath.round2Double(
                MoneyMath.mul(MoneyMath.div(effRateForSchedule, taxMult), MoneyMath.HUNDRED).max(MoneyMath.ZERO),
            )
            displayNominalPct = if (nominalRatePercentHint > 0.0001) nominalRatePercentHint else solvedNominal
            displayEffPct = effectiveMonthlyRatePercent(displayNominalPct, includeKkdfBsmv)
        }

        // Walk every real installment using exact BigDecimal arithmetic and guarantee 0.00 drift on the final period
        var balance = effectivePrincipalBd
        val rowMap = linkedMapOf<Long, AmortizationRow>()
        var sumPrincipal = MoneyMath.ZERO
        var sumNetInt = MoneyMath.ZERO
        var sumKkdf = MoneyMath.ZERO
        var sumBsmv = MoneyMath.ZERO

        fun splitCostIntoNetAndTaxes(costTotal: BigDecimal): Triple<BigDecimal, BigDecimal, BigDecimal> {
            val cleanCost = MoneyMath.round2(costTotal.max(MoneyMath.ZERO))
            if (cleanCost <= MoneyMath.ZERO) return Triple(MoneyMath.ZERO, MoneyMath.ZERO, MoneyMath.ZERO)
            if (!includeKkdfBsmv) return Triple(cleanCost, MoneyMath.ZERO, MoneyMath.ZERO)
            val net = MoneyMath.round2(MoneyMath.div(cleanCost, taxMult))
            val kkdf = MoneyMath.round2(MoneyMath.mul(net, KKDF_BD))
            val bsmv = MoneyMath.round2(MoneyMath.sub(MoneyMath.sub(cleanCost, net), kkdf).max(MoneyMath.ZERO))
            return Triple(net, kkdf, bsmv)
        }

        val lastIndex = active.lastIndex
        active.forEachIndexed { idx, inst ->
            val pmt = paymentsBd[idx]
            val isLast = idx == lastIndex
            val principalPart: BigDecimal
            val periodCost: BigDecimal

            if (isLast) {
                if (balance <= pmt) {
                    principalPart = MoneyMath.round2(balance)
                    periodCost = MoneyMath.round2(MoneyMath.sub(pmt, principalPart).max(MoneyMath.ZERO))
                } else {
                    // Fallback when arbitrary payments were front-heavy/back-light: keep principal <= pmt
                    principalPart = pmt
                    periodCost = MoneyMath.ZERO
                }
            } else {
                val baseCost = MoneyMath.round2(MoneyMath.mul(balance, effRateForSchedule))
                val rawCost = if (idx == 0) MoneyMath.add(baseCost, extraBrokenPeriodCostFirst) else baseCost
                val clampedCost = MoneyMath.clamp(rawCost, MoneyMath.ZERO, pmt)
                val rawPrincipal = MoneyMath.round2(MoneyMath.sub(pmt, clampedCost).max(MoneyMath.ZERO))
                principalPart = rawPrincipal.min(balance)
                periodCost = MoneyMath.round2(MoneyMath.sub(pmt, principalPart).max(MoneyMath.ZERO))
            }

            balance = MoneyMath.round2(MoneyMath.sub(balance, principalPart).max(MoneyMath.ZERO))
            val (netInt, kkdf, bsmv) = splitCostIntoNetAndTaxes(periodCost)

            sumPrincipal = MoneyMath.add(sumPrincipal, principalPart)
            sumNetInt = MoneyMath.add(sumNetInt, netInt)
            sumKkdf = MoneyMath.add(sumKkdf, kkdf)
            sumBsmv = MoneyMath.add(sumBsmv, bsmv)

            rowMap[inst.id] = AmortizationRow(
                periodNumber = priorPaidInstallments + inst.installmentNumber,
                totalPeriods = originalTermMonths,
                payment = pmt.toDouble(),
                principalPart = principalPart.toDouble(),
                netInterestPart = netInt.toDouble(),
                kkdfPart = kkdf.toDouble(),
                bsmvPart = bsmv.toDouble(),
                remainingPrincipalAfter = balance.toDouble(),
            )
        }

        val grandTotalBd = MoneyMath.add(
            MoneyMath.add(sumPrincipal, sumNetInt),
            MoneyMath.add(sumKkdf, sumBsmv),
        )
        return DebtCostBreakdown(
            hasInterestData = true,
            principalTotal = MoneyMath.round2Double(sumPrincipal),
            netInterestTotal = MoneyMath.round2Double(sumNetInt),
            kkdfTotal = MoneyMath.round2Double(sumKkdf),
            bsmvTotal = MoneyMath.round2Double(sumBsmv),
            grandTotal = MoneyMath.round2Double(grandTotalBd).coerceAtLeast(0.01),
            monthlyInterestRatePercent = displayNominalPct,
            effectiveMonthlyRatePercent = displayEffPct,
            includeKkdfBsmv = includeKkdfBsmv,
            originalTermMonths = originalTermMonths,
            priorPaidInstallments = priorPaidInstallments,
            installmentBreakdowns = rowMap,
            isCustomOrIrregularSchedule = true,
            firstInstallmentDelta = firstDelta,
        )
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

        val activeInstallments = sorted.filter { !it.isAmountPending && it.amount > 0.0 }
        val hasPrincipalSpread = debt.planType == PlanType.INSTALLMENT &&
            debt.principalAmount > 0.0 &&
            totalPlanned > debt.principalAmount + 0.05 &&
            priorPaid == 0

        if (ratePct <= 0.0001) {
            if (hasPrincipalSpread && activeInstallments.isNotEmpty()) {
                return computeCustomScheduleBreakdown(
                    principalAmount = debt.principalAmount,
                    installments = activeInstallments,
                    nominalRatePercentHint = 0.0,
                    includeKkdfBsmv = includeTax,
                    originalTermMonths = originalTerm,
                    priorPaidInstallments = priorPaid,
                )
            }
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

        // If actual saved installments differ from equal-annuity schedule (deferred/broken-period 1st installment,
        // custom schedule, or user-edited installments), compute exact zero-drift breakdown from real cashflows.
        val hasUnequalInstallments = activeInstallments.size >= 2 &&
            (activeInstallments.maxOf { it.amount } - activeInstallments.minOf { it.amount }) > 0.50
        val deviatesFromTheoretical = kotlin.math.abs(totalPlanned - summary.remainingRepayment) > 1.0
        if (activeInstallments.isNotEmpty() && (hasUnequalInstallments || deviatesFromTheoretical)) {
            val principalForRealSchedule = if (priorPaid > 0) summary.remainingPrincipal else inferredPrincipal
            return computeCustomScheduleBreakdown(
                principalAmount = principalForRealSchedule,
                installments = activeInstallments,
                nominalRatePercentHint = ratePct,
                includeKkdfBsmv = includeTax,
                originalTermMonths = originalTerm,
                priorPaidInstallments = priorPaid,
            )
        }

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
