package com.example.data

import com.example.data.model.AnnualExpenseEntity
import com.example.data.model.DebtWithInstallments
import com.example.data.model.ExchangeRateState
import com.example.data.model.IncomeCategory
import com.example.data.model.IncomeEntity
import com.example.data.model.IncomeFrequency
import com.example.data.model.InstallmentWithDebt
import com.example.data.model.LedgerCurrency
import com.example.data.model.PersonalLedgerEntity
import com.example.data.model.SavingsGoalEntity
import com.example.data.model.TagUtils
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

data class PaydayBufferItem(
    val title: String,
    val amount: Double,
    val dueDateEpochDay: Long,
    val isAnnualExpense: Boolean = false,
    val isAmountPending: Boolean = false,
)

data class PaydayBufferSummary(
    val paydayOfMonth: Int,
    val isAutoDetectedFromSalary: Boolean,
    val nextPaydayEpochDay: Long,
    val daysUntilPayday: Long,
    val requiredBufferAmount: Double,
    val itemsBeforePayday: List<PaydayBufferItem>,
    val hasSalaryOrCustomPayday: Boolean,
)

enum class DtiAlertLevel {
    HEALTHY,
    WARNING,
    CRITICAL,
    NO_INCOME,
}

data class FinancialHealthReport(
    val score: Int,
    val gradeLabelTr: String,
    val onTimeStreak: Int,
    val overdueScore: Int,
    val debtRatioScore: Int,
    val completionScore: Int,
    val reserveDisciplineScore: Int,
    val tips: List<String>,
    val dtiPercent: Int? = null,
    val dtiAlertLevel: DtiAlertLevel = DtiAlertLevel.NO_INCOME,
)

data class TagCostSummary(
    val tag: String,
    val monthlyCost: Double,
    val yearlyCost: Double,
    val debtCount: Int,
    val annualExpenseCount: Int,
)

object FinanceAnalyticsEngine {
    private val trLocale = Locale.forLanguageTag("tr-TR")

    fun convertLedgerToTry(
        entry: PersonalLedgerEntity,
        fx: ExchangeRateState,
    ): Double? {
        return when (entry.currency) {
            LedgerCurrency.TRY -> entry.amount
            LedgerCurrency.USD -> fx.usdToTry?.let { entry.amount * it }
            LedgerCurrency.EUR -> fx.eurToTry?.let { entry.amount * it }
            LedgerCurrency.GOLD_GRAM -> fx.goldGramTry?.let { entry.amount * it }
            LedgerCurrency.GOLD_QUARTER -> fx.goldQuarterTry?.let { entry.amount * it }
        }
    }

    fun formatGoldGrams(grams: Double): String {
        val nf = NumberFormat.getNumberInstance(trLocale).apply {
            minimumFractionDigits = if (grams >= 100.0) 1 else 2
            maximumFractionDigits = if (grams >= 100.0) 1 else 2
        }
        return "${nf.format(grams)} gr"
    }

    fun formatQuarterGold(quarters: Double): String {
        val nf = NumberFormat.getNumberInstance(trLocale).apply {
            minimumFractionDigits = 1
            maximumFractionDigits = 1
        }
        return "${nf.format(quarters)} Çeyrek"
    }

    fun formatLedgerNativeAmount(amount: Double, currency: LedgerCurrency): String {
        val isWhole = amount == amount.toLong().toDouble()
        val nf = NumberFormat.getNumberInstance(trLocale).apply {
            minimumFractionDigits = if (isWhole) 0 else 2
            maximumFractionDigits = 2
        }
        return when (currency) {
            LedgerCurrency.TRY -> DateUtils.formatCurrency(amount, showDecimals = !isWhole)
            LedgerCurrency.USD -> DateUtils.formatUsd(amount)
            LedgerCurrency.EUR -> DateUtils.formatEur(amount)
            LedgerCurrency.GOLD_GRAM -> "${nf.format(amount)} gr Altın"
            LedgerCurrency.GOLD_QUARTER -> "${nf.format(amount)} Çeyrek Altın"
        }
    }

    fun computePaydayBuffer(
        incomes: List<IncomeEntity>,
        unpaidInstallments: List<InstallmentWithDebt>,
        annualExpenses: List<AnnualExpenseEntity>,
        customPaydayOfMonth: Int?,
        todayEpochDay: Long = DateUtils.todayEpochDay(),
    ): PaydayBufferSummary {
        val activeSalary = incomes.firstOrNull {
            it.isActive &&
                it.category == IncomeCategory.SALARY &&
                it.frequency == IncomeFrequency.MONTHLY_RECURRING
        }
        val salaryDay = activeSalary?.let { DateUtils.toDateParts(it.dateEpochDay).day }
        val resolvedPayday = customPaydayOfMonth ?: salaryDay ?: 15
        val isAuto = customPaydayOfMonth == null && salaryDay != null
        val hasExplicit = customPaydayOfMonth != null || salaryDay != null

        val nextPaydayEpoch = computeNextPaydayEpochDay(resolvedPayday, todayEpochDay)
        val daysUntil = (nextPaydayEpoch - todayEpochDay).coerceAtLeast(0L)

        // Payments due strictly before next payday (including any already-overdue items)
        val installmentItems = unpaidInstallments
            .filter { it.installment.dueDateEpochDay < nextPaydayEpoch }
            .map {
                PaydayBufferItem(
                    title = it.debt.title,
                    amount = it.installment.amount,
                    dueDateEpochDay = it.installment.dueDateEpochDay,
                    isAnnualExpense = false,
                    isAmountPending = it.installment.isAmountPending,
                )
            }

        val annualItems = annualExpenses
            .filter { it.nextDueDateEpochDay < nextPaydayEpoch }
            .map {
                PaydayBufferItem(
                    title = it.title,
                    amount = it.amount,
                    dueDateEpochDay = it.nextDueDateEpochDay,
                    isAnnualExpense = true,
                )
            }

        val combined = (installmentItems + annualItems).sortedBy { it.dueDateEpochDay }
        return PaydayBufferSummary(
            paydayOfMonth = resolvedPayday,
            isAutoDetectedFromSalary = isAuto,
            nextPaydayEpochDay = nextPaydayEpoch,
            daysUntilPayday = daysUntil,
            requiredBufferAmount = combined.sumOf { it.amount },
            itemsBeforePayday = combined,
            hasSalaryOrCustomPayday = hasExplicit,
        )
    }

    private fun computeNextPaydayEpochDay(paydayOfMonth: Int, todayEpochDay: Long): Long {
        val parts = DateUtils.toDateParts(todayEpochDay)
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(Calendar.YEAR, parts.year)
            set(Calendar.MONTH, (parts.month - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val maxDayThisMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val thisMonthPayday = DateUtils.epochDayOf(
            parts.year,
            parts.month,
            paydayOfMonth.coerceIn(1, maxDayThisMonth),
        )
        return if (thisMonthPayday > todayEpochDay) {
            thisMonthPayday
        } else {
            val nextMonthYm = YearMonthKey(parts.year, parts.month).plusMonths(1)
            val nextCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(Calendar.YEAR, nextMonthYm.year)
                set(Calendar.MONTH, (nextMonthYm.month - 1).coerceIn(0, 11))
                set(Calendar.DAY_OF_MONTH, 1)
            }
            val maxDayNext = nextCal.getActualMaximum(Calendar.DAY_OF_MONTH)
            DateUtils.epochDayOf(
                nextMonthYm.year,
                nextMonthYm.month,
                paydayOfMonth.coerceIn(1, maxDayNext),
            )
        }
    }

    fun computeHealthReport(
        allInstallments: List<InstallmentWithDebt>,
        overdueCount: Int,
        monthIncome: Double,
        monthPlannedDebt: Double,
        monthCompletionFraction: Float,
        savingsGoals: List<SavingsGoalEntity>,
        annualExpenses: List<AnnualExpenseEntity>,
        todayEpochDay: Long = DateUtils.todayEpochDay(),
        dtiWarningPercent: Int = 40,
        dtiCriticalPercent: Int = 60,
    ): FinancialHealthReport {
        val safeWarn = dtiWarningPercent.coerceIn(20, 75)
        val safeCrit = dtiCriticalPercent.coerceIn(safeWarn + 10, 95)
        val warnRatio = safeWarn / 100.0
        val critRatio = safeCrit / 100.0

        // 1. Overdue discipline (0..35)
        val overdueScore = when {
            overdueCount == 0 -> 35
            overdueCount == 1 -> 18
            overdueCount == 2 -> 8
            else -> 0
        }

        // 2. Debt-to-income ratio (0..30) using personalized thresholds
        val debtRatio = if (monthIncome > 0.0) monthPlannedDebt / monthIncome else -1.0
        val dtiPct = if (debtRatio >= 0.0) (debtRatio * 100.0).roundToInt() else null
        val dtiLevel = when {
            debtRatio < 0.0 -> DtiAlertLevel.NO_INCOME
            debtRatio >= critRatio -> DtiAlertLevel.CRITICAL
            debtRatio >= warnRatio -> DtiAlertLevel.WARNING
            else -> DtiAlertLevel.HEALTHY
        }
        val debtRatioScore = when {
            monthPlannedDebt <= 0.0 -> 30
            debtRatio < 0.0 -> 18 // Income not entered yet — neutral baseline
            debtRatio <= warnRatio * 0.75 -> 30
            debtRatio < warnRatio -> 25
            debtRatio < critRatio -> 16
            debtRatio < (critRatio + 0.20).coerceAtMost(1.0) -> 7
            else -> 0
        }

        // 3. Monthly payment progress (0..20)
        val completionScore = if (monthPlannedDebt <= 0.0) {
            20
        } else {
            (monthCompletionFraction.coerceIn(0f, 1f) * 20f).roundToInt()
        }

        // 4. Savings & annual reserve awareness (0..15)
        val hasGoalsProgress = savingsGoals.any { it.currentAmount > 0.0 }
        val hasGoalsOrAnnual = savingsGoals.isNotEmpty() || annualExpenses.isNotEmpty()
        val reserveScore = when {
            hasGoalsProgress && annualExpenses.isNotEmpty() -> 15
            hasGoalsProgress || hasGoalsOrAnnual -> 11
            else -> 6
        }

        val totalScore = (overdueScore + debtRatioScore + completionScore + reserveScore).coerceIn(0, 100)
        val grade = when {
            totalScore >= 85 -> "Mükemmel"
            totalScore >= 70 -> "Güçlü"
            totalScore >= 50 -> "Dengeli"
            else -> "Dikkat Gerekiyor"
        }

        val streak = computeOnTimeStreak(allInstallments, overdueCount, todayEpochDay)

        val tips = buildList {
            if (overdueCount > 0) {
                add("Geciken $overdueCount ödemeyi tamamlarsan skorun anında +${35 - overdueScore} puan yükselir.")
            }
            if (monthIncome <= 0.0 && monthPlannedDebt > 0.0) {
                add("Aylık gelirini eklersen borç/gelir dengeni net ölçüp +12 puana kadar kazanabilirsin.")
            } else if (dtiLevel == DtiAlertLevel.CRITICAL && dtiPct != null) {
                add("Borç/gelir oranın %$dtiPct ile kritik eşiğini (%$safeCrit) aştı; simülatörle erken kapatma planı oluştur.")
            } else if (dtiLevel == DtiAlertLevel.WARNING && dtiPct != null) {
                add("Borç/gelir oranın %$dtiPct ile uyarı eşiğini (%$safeWarn) geçti; yeni borç alırken dikkatli ol.")
            }
            if (savingsGoals.isEmpty()) {
                add("Bir birikim hedefi veya yıllık gider yedeği ekleyerek finansal yastığını güçlendirebilirsin.")
            }
            if (isEmpty()) {
                add("Harika gidiyorsun! Gecikmesiz ödeme düzenini ve aylık yedek disiplinini koru.")
            }
        }

        return FinancialHealthReport(
            score = totalScore,
            gradeLabelTr = grade,
            onTimeStreak = streak,
            overdueScore = overdueScore,
            debtRatioScore = debtRatioScore,
            completionScore = completionScore,
            reserveDisciplineScore = reserveScore,
            tips = tips.take(2),
            dtiPercent = dtiPct,
            dtiAlertLevel = dtiLevel,
        )
    }

    private fun computeOnTimeStreak(
        allInstallments: List<InstallmentWithDebt>,
        overdueCount: Int,
        todayEpochDay: Long,
    ): Int {
        if (overdueCount > 0) return 0
        val paidSortedDesc = allInstallments
            .map { it.installment }
            .filter { it.isPaid }
            .sortedByDescending { it.paidAtMillis ?: DateUtils.epochDayToUtcMillis(it.dueDateEpochDay) }

        var count = 0
        for (inst in paidSortedDesc) {
            val paidEpoch = inst.paidAtMillis?.let { DateUtils.millisLocalToEpochDay(it) } ?: inst.dueDateEpochDay
            if (paidEpoch <= inst.dueDateEpochDay + 1L) {
                count++
            } else {
                break
            }
        }
        return count
    }

    fun computeTagCostSummary(
        tag: String,
        debts: List<DebtWithInstallments>,
        annualExpenses: List<AnnualExpenseEntity>,
        currentMonth: YearMonthKey = DateUtils.currentYearMonth(),
    ): TagCostSummary {
        val matchedDebts = debts.filter { !it.debt.isArchived && TagUtils.hasTag(it.debt.tags, tag) }
        val matchedAnnual = annualExpenses.filter { TagUtils.hasTag(it.tags, tag) }

        val monthlyFromDebts = matchedDebts.sumOf { dwi ->
            val thisMonthTotal = dwi.installments
                .filter { DateUtils.yearMonthOf(it.dueDateEpochDay) == currentMonth }
                .sumOf { it.amount }
            if (thisMonthTotal > 0.0) {
                thisMonthTotal
            } else {
                dwi.nextUnpaidInstallment?.amount ?: 0.0
            }
        }
        val monthlyFromAnnual = matchedAnnual.sumOf { it.monthlyReserveAmount }

        val yearlyWindowStart = currentMonth
        val yearlyWindowEnd = currentMonth.plusMonths(11)
        val yearlyFromDebts = matchedDebts.sumOf { dwi ->
            val scheduledInWindow = dwi.installments
                .filter {
                    val ym = DateUtils.yearMonthOf(it.dueDateEpochDay)
                    ym >= yearlyWindowStart && ym <= yearlyWindowEnd
                }
                .sumOf { it.amount }
            if (dwi.debt.isOpenEndedRecurring) {
                val monthlyRef = dwi.nextUnpaidInstallment?.amount
                    ?.takeIf { it > 0.0 }
                    ?: dwi.sortedInstallments.lastOrNull { it.amount > 0.0 }?.amount
                    ?: 0.0
                monthlyRef * 12.0
            } else {
                scheduledInWindow
            }
        }
        val yearlyFromAnnual = matchedAnnual.sumOf { it.annualTotalAmount }

        return TagCostSummary(
            tag = tag,
            monthlyCost = monthlyFromDebts + monthlyFromAnnual,
            yearlyCost = yearlyFromDebts + yearlyFromAnnual,
            debtCount = matchedDebts.size,
            annualExpenseCount = matchedAnnual.size,
        )
    }
}
