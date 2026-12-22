package com.example.data

import kotlin.math.roundToLong

data class RefinanceAnalysis(
    val currentMonthlyPayment: Double,
    val currentTotalRemainingCost: Double,
    val newMonthlyPayment: Double,
    val newTotalCostWithFees: Double,
    val netSavingsTry: Double,
    val monthlyPaymentDeltaTry: Double,
    val isProfitable: Boolean,
    val verdictTitleTr: String,
    val verdictDetailTr: String,
)

data class CardMinimumTrapResult(
    val initialDebt: Double,
    val minimumRatioPercent: Double,
    val monthsToPayOff: Int,
    val reachedCap: Boolean,
    val totalPaidTry: Double,
    val totalInterestAndTaxTry: Double,
    val firstMonthMinimumPayment: Double,
    val interestMultiplier: Double,
)

data class EarlyPayoffResult(
    val baselineMonths: Int,
    val acceleratedMonths: Int,
    val monthsSaved: Int,
    val baselineInterestAndTax: Double,
    val acceleratedInterestAndTax: Double,
    val interestAndTaxSaved: Double,
    val newMonthlyPaymentSameTerm: Double,
)

object FinancialLabEngine {
    private const val BDDK_TIER_THRESHOLD_TRY = 50_000.0
    private const val BDDK_LOW_LIMIT_MIN_RATIO_PCT = 20.0
    private const val BDDK_HIGH_LIMIT_MIN_RATIO_PCT = 40.0

    fun evaluateRefinancing(
        remainingPrincipalTry: Double,
        remainingMonths: Int,
        currentMonthlyRatePercent: Double,
        newMonthlyRatePercent: Double,
        newTermMonths: Int = remainingMonths,
        fileFeeTry: Double = 0.0,
        includeKkdfBsmv: Boolean = true,
    ): RefinanceAnalysis {
        val safePrincipal = remainingPrincipalTry.coerceAtLeast(0.0)
        val safeCurrentMonths = remainingMonths.coerceIn(1, 360)
        val safeNewMonths = newTermMonths.coerceIn(1, 360)
        val safeCurrentRate = currentMonthlyRatePercent.coerceAtLeast(0.0)
        val safeNewRate = newMonthlyRatePercent.coerceAtLeast(0.0)
        val safeFee = fileFeeTry.coerceAtLeast(0.0)

        val currentLoan = InterestCalculator.calculateForwardLoan(
            principalAmount = safePrincipal,
            monthlyInterestRatePercent = safeCurrentRate,
            totalTermMonths = safeCurrentMonths,
            remainingTermMonths = safeCurrentMonths,
            includeKkdfBsmv = includeKkdfBsmv,
        )
        val newLoan = InterestCalculator.calculateForwardLoan(
            principalAmount = safePrincipal,
            monthlyInterestRatePercent = safeNewRate,
            totalTermMonths = safeNewMonths,
            remainingTermMonths = safeNewMonths,
            includeKkdfBsmv = includeKkdfBsmv,
        )

        val currentTotal = round2(currentLoan.totalRepaymentAllTerms)
        val newTotalWithFees = round2(newLoan.totalRepaymentAllTerms + safeFee)
        val netSavings = round2(currentTotal - newTotalWithFees)
        val monthlyDelta = round2(newLoan.monthlyInstallment - currentLoan.monthlyInstallment)
        val isProfitable = netSavings > 0.0

        val verdictTitle = when {
            safePrincipal <= 0.0 -> "Geçerli Anapara Girin"
            netSavings > 0.0 && monthlyDelta <= 0.0 -> "Yapılandırma Kesinlikle Kârlı"
            netSavings > 0.0 && monthlyDelta > 0.0 -> "Toplamda Kârlı, Aylık Yük Artıyor"
            netSavings <= 0.0 && monthlyDelta < 0.0 -> "Aylık Taksit Düşer, Toplam Maliyet Artar"
            else -> "Mevcut Krediyi Korumak Daha Avantajlı"
        }

        val verdictDetail = when {
            safePrincipal <= 0.0 ->
                "Hesaplama için kalan anapara tutarını 0'dan büyük girin."
            netSavings > 0.0 && monthlyDelta <= 0.0 ->
                "Masraf dahil net ${DateUtils.formatCurrency(netSavings)} tasarruf ederken aylık ödemeniz de ${DateUtils.formatCurrency(-monthlyDelta)} düşüyor."
            netSavings > 0.0 && monthlyDelta > 0.0 ->
                "Masraf dahil net ${DateUtils.formatCurrency(netSavings)} tasarruf sağlarsınız; ancak aylık taksit ${DateUtils.formatCurrency(monthlyDelta)} yükseliyor."
            netSavings <= 0.0 && monthlyDelta < 0.0 ->
                "Vade uzadığı için aylık yük ${DateUtils.formatCurrency(-monthlyDelta)} azalıyor fakat toplam maliyet ${DateUtils.formatCurrency(-netSavings)} artıyor."
            else ->
                "Dosya masrafı ve yeni faiz oranıyla toplam geri ödeme ${DateUtils.formatCurrency(-netSavings)} daha yüksek çıkıyor."
        }

        return RefinanceAnalysis(
            currentMonthlyPayment = currentLoan.monthlyInstallment,
            currentTotalRemainingCost = currentTotal,
            newMonthlyPayment = newLoan.monthlyInstallment,
            newTotalCostWithFees = newTotalWithFees,
            netSavingsTry = netSavings,
            monthlyPaymentDeltaTry = monthlyDelta,
            isProfitable = isProfitable,
            verdictTitleTr = verdictTitle,
            verdictDetailTr = verdictDetail,
        )
    }

    fun simulateMinimumPaymentTrap(
        balanceTry: Double,
        monthlyContractRatePercent: Double = 4.25,
        minimumRatioPercent: Double? = null,
        includeKkdfBsmv: Boolean = true,
        minPaymentFloorTry: Double = 200.0,
        maxMonths: Int = 240,
    ): CardMinimumTrapResult {
        val safeBalance = balanceTry.coerceAtLeast(0.0)
        val safeRatioPct = (minimumRatioPercent ?: if (safeBalance < BDDK_TIER_THRESHOLD_TRY) {
            BDDK_LOW_LIMIT_MIN_RATIO_PCT
        } else {
            BDDK_HIGH_LIMIT_MIN_RATIO_PCT
        }).coerceIn(1.0, 100.0)

        if (safeBalance <= 0.01) {
            return CardMinimumTrapResult(
                initialDebt = 0.0,
                minimumRatioPercent = safeRatioPct,
                monthsToPayOff = 0,
                reachedCap = false,
                totalPaidTry = 0.0,
                totalInterestAndTaxTry = 0.0,
                firstMonthMinimumPayment = 0.0,
                interestMultiplier = 0.0,
            )
        }

        val safeRatePct = monthlyContractRatePercent.coerceAtLeast(0.0)
        val taxMult = if (includeKkdfBsmv) 1.30 else 1.0
        val effectiveRate = (safeRatePct / 100.0) * taxMult
        val ratio = safeRatioPct / 100.0
        val safeFloor = minPaymentFloorTry.coerceAtLeast(1.0)
        val safeMaxMonths = maxMonths.coerceIn(1, 600)

        var balance = safeBalance
        var months = 0
        var totalPaid = 0.0
        var totalInterestAndTax = 0.0
        var firstMonthMin = 0.0

        while (balance > 0.01 && months < safeMaxMonths) {
            months++
            val payment = if (balance <= safeFloor) {
                balance
            } else {
                (balance * ratio).coerceAtLeast(safeFloor).coerceAtMost(balance)
            }
            if (months == 1) {
                firstMonthMin = round2(payment)
            }
            val remainingAfterPayment = (balance - payment).coerceAtLeast(0.0)
            val interestAndTax = if (remainingAfterPayment > 0.0) {
                remainingAfterPayment * effectiveRate
            } else {
                0.0
            }

            totalPaid += payment
            totalInterestAndTax += interestAndTax
            balance = remainingAfterPayment + interestAndTax
        }

        val reachedCap = balance > 0.01
        val roundedTotalPaid = round2(totalPaid)
        val roundedInterestTax = round2(totalInterestAndTax)
        val multiplier = if (safeBalance > 0.0) round2(roundedTotalPaid / safeBalance) else 0.0

        return CardMinimumTrapResult(
            initialDebt = round2(safeBalance),
            minimumRatioPercent = safeRatioPct,
            monthsToPayOff = months,
            reachedCap = reachedCap,
            totalPaidTry = roundedTotalPaid,
            totalInterestAndTaxTry = roundedInterestTax,
            firstMonthMinimumPayment = firstMonthMin,
            interestMultiplier = multiplier,
        )
    }

    fun evaluateEarlyLumpSum(
        remainingPrincipalTry: Double,
        remainingMonths: Int,
        monthlyRatePercent: Double,
        extraLumpSumTry: Double,
        includeKkdfBsmv: Boolean = true,
    ): EarlyPayoffResult {
        val safePrincipal = remainingPrincipalTry.coerceAtLeast(0.0)
        val safeMonths = remainingMonths.coerceIn(1, 360)
        val safeRatePct = monthlyRatePercent.coerceAtLeast(0.0)
        val safeExtra = extraLumpSumTry.coerceIn(0.0, safePrincipal)

        val baseline = InterestCalculator.calculateForwardLoan(
            principalAmount = safePrincipal,
            monthlyInterestRatePercent = safeRatePct,
            totalTermMonths = safeMonths,
            remainingTermMonths = safeMonths,
            includeKkdfBsmv = includeKkdfBsmv,
        )
        val baselineInterestAndTax = round2(baseline.totalCostAllTerms)

        val reducedPrincipal = round2((safePrincipal - safeExtra).coerceAtLeast(0.0))
        if (reducedPrincipal <= 0.01) {
            return EarlyPayoffResult(
                baselineMonths = safeMonths,
                acceleratedMonths = 0,
                monthsSaved = safeMonths,
                baselineInterestAndTax = baselineInterestAndTax,
                acceleratedInterestAndTax = 0.0,
                interestAndTaxSaved = baselineInterestAndTax,
                newMonthlyPaymentSameTerm = 0.0,
            )
        }

        val sameTermLoan = InterestCalculator.calculateForwardLoan(
            principalAmount = reducedPrincipal,
            monthlyInterestRatePercent = safeRatePct,
            totalTermMonths = safeMonths,
            remainingTermMonths = safeMonths,
            includeKkdfBsmv = includeKkdfBsmv,
        )

        val effRate = InterestCalculator.effectiveMonthlyRatePercent(safeRatePct, includeKkdfBsmv) / 100.0
        val fixedMonthlyPayment = baseline.monthlyInstallment
        var balance = reducedPrincipal
        var acceleratedMonths = 0
        var acceleratedInterestAndTax = 0.0

        while (balance > 0.01 && acceleratedMonths < safeMonths) {
            acceleratedMonths++
            val monthCost = if (effRate <= 1e-9) 0.0 else balance * effRate
            val principalPaid = (fixedMonthlyPayment - monthCost).coerceAtLeast(0.0)
            if (principalPaid <= 0.0) {
                acceleratedMonths = safeMonths
                break
            }
            val appliedPrincipal = principalPaid.coerceAtMost(balance)
            acceleratedInterestAndTax += monthCost
            balance = (balance - appliedPrincipal).coerceAtLeast(0.0)
        }

        val roundedAccCost = round2(acceleratedInterestAndTax)
        val savedMonths = (safeMonths - acceleratedMonths).coerceAtLeast(0)
        val savedCost = round2((baselineInterestAndTax - roundedAccCost).coerceAtLeast(0.0))

        return EarlyPayoffResult(
            baselineMonths = safeMonths,
            acceleratedMonths = acceleratedMonths,
            monthsSaved = savedMonths,
            baselineInterestAndTax = baselineInterestAndTax,
            acceleratedInterestAndTax = roundedAccCost,
            interestAndTaxSaved = savedCost,
            newMonthlyPaymentSameTerm = sameTermLoan.monthlyInstallment,
        )
    }

    private fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0
}
