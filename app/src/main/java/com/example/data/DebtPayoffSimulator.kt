package com.example.data

import com.example.data.model.DebtCategory
import com.example.data.model.DebtWithInstallments
import com.example.data.model.PlanType
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.pow

enum class PayoffStrategy(
    val titleTr: String,
    val descTr: String,
) {
    AVALANCHE(
        titleTr = "Çığ (Yüksek Faiz Önce)",
        descTr = "Önce efektif aylık faiz+vergi oranı en yüksek borcu kapatır; toplam faiz maliyetini en aza indirir.",
    ),
    SNOWBALL(
        titleTr = "Kartopu (Küçükten Büyüğe)",
        descTr = "Önce en küçük bakiyeli borcu bitirip açılan bütçeyi diğerine aktarır.",
    ),
    LARGEST_FIRST(
        titleTr = "Büyük Bakiye Önce",
        descTr = "Önce en büyük toplam borç yükünü azaltmaya odaklanır.",
    ),
}

data class SimulatedDebtOutcome(
    val debtId: Long,
    val title: String,
    val remainingBalance: Double,
    val baselineMonths: Int,
    val simulatedMonths: Int,
    val monthlyInterestRate: Double = 0.0,
    val effectiveMonthlyRate: Double = 0.0,
    val estimatedInterestSaved: Double = 0.0,
) {
    val monthsSaved: Int get() = (baselineMonths - simulatedMonths).coerceAtLeast(0)
}

data class PayoffSimulationResult(
    val totalRemainingDebt: Double,
    val baselineMonthsRemaining: Int,
    val baselineDebtFreeMonth: YearMonthKey?,
    val simulatedMonthsRemaining: Int,
    val simulatedDebtFreeMonth: YearMonthKey?,
    val monthsSaved: Int,
    val monthlyExtraPayment: Double,
    val strategy: PayoffStrategy,
    val debtOutcomes: List<SimulatedDebtOutcome>,
    val estimatedInterestSaved: Double = 0.0,
)

object DebtPayoffSimulator {

    fun computeDebtFreeDate(debts: List<DebtWithInstallments>): Long? {
        // Ongoing utility/subscription bills and unbilled (pending) credit card cycles
        // are not fixed-maturity debts and must not distort the debt-free target date.
        return debts
            .filter { !it.debt.isArchived && it.debt.category != DebtCategory.SUBSCRIPTION_BILL }
            .flatMap { it.installments }
            .filter { !it.isPaid && !it.isAmountPending && it.amount > 0.01 }
            .maxOfOrNull { it.dueDateEpochDay }
    }

    private data class SimDebtInput(
        val id: Long,
        val title: String,
        val displayRemainingTotal: Double,
        val startingPrincipal: Double,
        val monthlyRegular: Double,
        val nominalMonthlyRatePercent: Double,
        val effectiveMonthlyRatePercent: Double,
        val baselineMonthsHint: Int,
    )

    private data class SimPassOutput(
        val payoffMonths: Map<Long, Int>,
        val interestPaidByDebt: Map<Long, Double>,
    )

    fun simulate(
        debts: List<DebtWithInstallments>,
        monthlyExtraPayment: Double,
        strategy: PayoffStrategy,
    ): PayoffSimulationResult {
        val currentYm = DateUtils.currentYearMonth()
        val activeDebts = debts.filter {
            !it.debt.isArchived &&
                it.debt.category != DebtCategory.SUBSCRIPTION_BILL &&
                it.remainingTotal > 0.01
        }
        if (activeDebts.isEmpty()) {
            return PayoffSimulationResult(
                totalRemainingDebt = 0.0,
                baselineMonthsRemaining = 0,
                baselineDebtFreeMonth = null,
                simulatedMonthsRemaining = 0,
                simulatedDebtFreeMonth = null,
                monthsSaved = 0,
                monthlyExtraPayment = monthlyExtraPayment,
                strategy = strategy,
                debtOutcomes = emptyList(),
                estimatedInterestSaved = 0.0,
            )
        }

        val totalRemaining = activeDebts.sumOf { it.remainingTotal }
        val extra = monthlyExtraPayment.coerceAtLeast(0.0)

        val inputs = activeDebts.map { dwi ->
            val unpaid = dwi.sortedInstallments.filter { !it.isPaid && !it.isAmountPending && it.amount > 0.01 }
            val maxDue = unpaid.maxOfOrNull { it.dueDateEpochDay } ?: DateUtils.todayEpochDay()
            val endYm = DateUtils.yearMonthOf(maxDue)
            val diffMonths = ((endYm.year - currentYm.year) * 12 + (endYm.month - currentYm.month) + 1)
                .coerceAtLeast(unpaid.size.coerceAtLeast(1))
            val avgPayment = if (unpaid.isNotEmpty()) {
                (dwi.remainingTotal / unpaid.size).coerceAtLeast(1.0)
            } else {
                dwi.remainingTotal
            }

            val effPct = InterestCalculator.effectiveMonthlyRateForDebt(dwi.debt)
            val effRate = effPct / 100.0
            val startPrincipal = if (effRate > 1e-6 && unpaid.isNotEmpty()) {
                // Present value of remaining scheduled payments at effective rate so scheduled
                // payments (including 1-period single/revolving payoffs) amortize in exact period count.
                val n = unpaid.size
                val factor = (1.0 + effRate).pow(n.toDouble())
                val pv = if (factor.isFinite()) {
                    avgPayment * (factor - 1.0) / (effRate * factor)
                } else {
                    avgPayment / effRate
                }
                pv.coerceIn(minOf(1.0, dwi.remainingTotal), dwi.remainingTotal)
            } else {
                dwi.remainingTotal
            }

            SimDebtInput(
                id = dwi.debt.id,
                title = dwi.debt.title,
                displayRemainingTotal = dwi.remainingTotal,
                startingPrincipal = startPrincipal,
                monthlyRegular = avgPayment,
                nominalMonthlyRatePercent = dwi.debt.monthlyInterestRate,
                effectiveMonthlyRatePercent = effPct,
                baselineMonthsHint = diffMonths,
            )
        }

        val baselinePass = runSimulationPass(
            inputs = inputs,
            extra = 0.0,
            strategy = strategy,
            enableRollover = false,
        )
        val acceleratedPass = runSimulationPass(
            inputs = inputs,
            extra = extra,
            strategy = strategy,
            enableRollover = true,
        )

        val baselineMaxMonths = inputs.maxOfOrNull { it.baselineMonthsHint } ?: 0
        val simRawMax = acceleratedPass.payoffMonths.values.maxOrNull() ?: baselineMaxMonths
        val baseRawMax = baselinePass.payoffMonths.values.maxOrNull() ?: baselineMaxMonths
        val savedGlobalMonths = (baseRawMax - simRawMax).coerceAtLeast(0)
        val effectiveSimMonths = (baselineMaxMonths - savedGlobalMonths).coerceAtLeast(1)

        val outcomes = inputs.map { inp ->
            val baseHint = inp.baselineMonthsHint
            val basePassM = baselinePass.payoffMonths[inp.id] ?: baseHint
            val simPassM = acceleratedPass.payoffMonths[inp.id] ?: basePassM
            val debtSavedMonths = (basePassM - simPassM).coerceAtLeast(0)
            val simDisplayMonths = (baseHint - debtSavedMonths).coerceAtLeast(1)
            val baseInt = baselinePass.interestPaidByDebt[inp.id] ?: 0.0
            val simInt = acceleratedPass.interestPaidByDebt[inp.id] ?: 0.0
            val interestSaved = InterestCalculator.round2((baseInt - simInt).coerceAtLeast(0.0))

            SimulatedDebtOutcome(
                debtId = inp.id,
                title = inp.title,
                remainingBalance = inp.displayRemainingTotal,
                baselineMonths = baseHint,
                simulatedMonths = simDisplayMonths,
                monthlyInterestRate = inp.nominalMonthlyRatePercent,
                effectiveMonthlyRate = inp.effectiveMonthlyRatePercent,
                estimatedInterestSaved = interestSaved,
            )
        }.sortedWith(
            when (strategy) {
                PayoffStrategy.AVALANCHE -> compareByDescending<SimulatedDebtOutcome> { it.effectiveMonthlyRate }
                    .thenBy { it.simulatedMonths }
                else -> compareBy<SimulatedDebtOutcome> { it.simulatedMonths }
            }
        )

        val totalInterestSaved = InterestCalculator.round2(outcomes.sumOf { it.estimatedInterestSaved })

        return PayoffSimulationResult(
            totalRemainingDebt = totalRemaining,
            baselineMonthsRemaining = baselineMaxMonths,
            baselineDebtFreeMonth = currentYm.plusMonths((baselineMaxMonths - 1).coerceAtLeast(0)),
            simulatedMonthsRemaining = effectiveSimMonths,
            simulatedDebtFreeMonth = currentYm.plusMonths((effectiveSimMonths - 1).coerceAtLeast(0)),
            monthsSaved = (baselineMaxMonths - effectiveSimMonths).coerceAtLeast(0),
            monthlyExtraPayment = extra,
            strategy = strategy,
            debtOutcomes = outcomes,
            estimatedInterestSaved = totalInterestSaved,
        )
    }

    private fun runSimulationPass(
        inputs: List<SimDebtInput>,
        extra: Double,
        strategy: PayoffStrategy,
        enableRollover: Boolean,
    ): SimPassOutput {
        data class MutableDebt(
            val id: Long,
            var balance: Double,
            val monthlyRegular: Double,
            val effectiveMonthlyRate: Double,
            var payoffMonth: Int = 0,
            var totalInterestPaid: Double = 0.0,
        )

        val simDebts = inputs.map {
            MutableDebt(
                id = it.id,
                balance = it.startingPrincipal,
                monthlyRegular = it.monthlyRegular,
                effectiveMonthlyRate = it.effectiveMonthlyRatePercent / 100.0,
            )
        }.toMutableList()

        val maxSimulationMonths = 360
        var month = 0

        while (simDebts.any { it.balance > 0.01 } && month < maxSimulationMonths) {
            month++
            var freedPool = extra

            // 1. Accrue monthly interest+tax and pay regular monthly payment
            simDebts.forEach { d ->
                if (d.balance <= 0.01) {
                    if (enableRollover) {
                        freedPool += d.monthlyRegular
                    }
                } else {
                    val interest = if (d.effectiveMonthlyRate > 1e-7) {
                        d.balance * d.effectiveMonthlyRate
                    } else {
                        0.0
                    }
                    d.totalInterestPaid += interest
                    val dueWithInterest = d.balance + interest
                    val paid = minOf(dueWithInterest, d.monthlyRegular)
                    d.balance = (dueWithInterest - paid).coerceAtLeast(0.0)
                    if (d.balance <= 0.01) {
                        d.balance = 0.0
                        d.payoffMonth = month
                        if (enableRollover) {
                            freedPool += (d.monthlyRegular - paid).coerceAtLeast(0.0)
                        }
                    }
                }
            }

            // 2. Apply extra + rolled-over budget to prioritized debts directly against principal
            var remainingPool = freedPool
            while (remainingPool > 0.01) {
                val active = simDebts.filter { it.balance > 0.01 }
                val target = when (strategy) {
                    PayoffStrategy.AVALANCHE ->
                        active.maxWithOrNull(
                            compareBy<MutableDebt> { it.effectiveMonthlyRate }
                                .thenBy { -it.balance }
                        )
                    PayoffStrategy.SNOWBALL ->
                        active.minByOrNull { it.balance }
                    PayoffStrategy.LARGEST_FIRST ->
                        active.maxByOrNull { it.balance }
                } ?: break

                val applied = minOf(target.balance, remainingPool)
                target.balance -= applied
                remainingPool -= applied
                if (target.balance <= 0.01) {
                    target.balance = 0.0
                    target.payoffMonth = month
                }
            }
        }

        simDebts.filter { it.payoffMonth == 0 }.forEach { d ->
            val fallbackBase = inputs.firstOrNull { it.id == d.id }?.baselineMonthsHint
                ?: ceil(d.balance / max(1.0, d.monthlyRegular)).toInt()
            d.payoffMonth = fallbackBase.coerceAtLeast(month)
        }

        return SimPassOutput(
            payoffMonths = simDebts.associate { it.id to it.payoffMonth },
            interestPaidByDebt = simDebts.associate { it.id to it.totalInterestPaid },
        )
    }
}
