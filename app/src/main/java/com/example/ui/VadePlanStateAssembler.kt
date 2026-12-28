package com.example.ui

import com.example.data.BillingPeriodRange
import com.example.data.DateUtils
import com.example.data.DebtPayoffSimulator
import com.example.data.FinanceAnalyticsEngine
import com.example.data.FinancialHealthReport
import com.example.data.InterestCalculator
import com.example.data.MilestoneEngine
import com.example.data.MilestonesSummary
import com.example.data.PaydayBufferSummary
import com.example.data.PayoffSimulationResult
import com.example.data.PayoffStrategy
import com.example.data.PortfolioSummary
import com.example.data.StockPortfolioCalculator
import com.example.data.YearMonthKey
import com.example.data.local.GeminiPreferences
import com.example.data.model.AnnualExpenseCategory
import com.example.data.model.AnnualExpenseEntity
import com.example.data.model.BillingCycleMode
import com.example.data.model.DebtCategory
import com.example.data.model.DebtWithInstallments
import com.example.data.model.EvaluatedSavingsAsset
import com.example.data.model.ExchangeRateState
import com.example.data.model.ExtendedPreferences
import com.example.data.model.IncomeCategory
import com.example.data.model.IncomeEntity
import com.example.data.model.IncomeFrequency
import com.example.data.model.InstallmentWithDebt
import com.example.data.model.LedgerDirection
import com.example.data.model.PersonalLedgerEntity
import com.example.data.model.PersonalizationPreferences
import com.example.data.model.PlanType
import com.example.data.model.ReminderSettings
import com.example.data.model.RenewalAlertItem
import com.example.data.model.RenewalAlertSource
import com.example.data.model.SavingsAssetEntity
import com.example.data.model.SavingsAssetGroup
import com.example.data.model.SavingsAssetValuation
import com.example.data.model.SavingsGoalEntity
import com.example.data.model.SecurityPreferences
import com.example.data.model.StockPortfolioEntity
import com.example.data.model.StockQuoteCacheEntity
import com.example.data.model.StockTransactionEntity
import com.example.data.model.TagUtils
import com.example.data.model.VaultItemEntity
import com.example.data.network.AiAdviceFocus
import java.util.Calendar
import java.util.TimeZone

internal data class CoreDataBundle(
    val debts: List<DebtWithInstallments>,
    val incomes: List<IncomeEntity>,
    val goals: List<SavingsGoalEntity>,
    val ledger: List<PersonalLedgerEntity>,
    val annualExpenses: List<AnnualExpenseEntity>,
    val savingsAssets: List<SavingsAssetEntity>,
    val settings: ReminderSettings,
    val security: SecurityPreferences,
    val extended: ExtendedPreferences,
    val geminiPrefs: GeminiPreferences,
    val personalization: PersonalizationPreferences,
)

internal data class VaultAndStockBundle(
    val vaultItems: List<VaultItemEntity>,
    val portfolios: List<StockPortfolioEntity>,
    val transactions: List<StockTransactionEntity>,
    val quotes: List<StockQuoteCacheEntity>,
    val selectedPortfolioId: Long?,
    val isRefreshingQuotes: Boolean,
)

/**
 * Heavy analytics inputs — changes only when data, FX rates, simulation controls,
 * or calendar/report months change. Typing in search or toggling category chips
 * NEVER triggers recomputation of this slice.
 */
internal data class HeavyFilterSlice(
    val scheduleMonth: YearMonthKey,
    val reportMonth: YearMonthKey,
    val simExtraMonthly: Double,
    val simStrategy: PayoffStrategy,
)

/**
 * Lightweight UI filter inputs — cheap O(N) list filtering on top of cached [HeavyAnalyticsSnapshot].
 */
internal data class LightFilterSlice(
    val categoryFilter: DebtCategory?,
    val incomeCategoryFilter: IncomeCategory?,
    val assetGroupFilter: SavingsAssetGroup?,
    val ledgerFilter: LedgerFilter,
    val searchQuery: String,
    val selectedTag: String?,
    val scheduleFilter: ScheduleStatusFilter,
    val scheduleSelectedDayEpoch: Long?,
    val policyCategoryFilter: AnnualExpenseCategory? = null,
)

internal data class HeavyAnalyticsSnapshot(
    val bundle: CoreDataBundle,
    val fxState: ExchangeRateState,
    val vaultAndStock: VaultAndStockBundle,
    val heavyFilters: HeavyFilterSlice,
    val today: Long,
    val currentMonth: YearMonthKey,
    val currentBillingPeriod: BillingPeriodRange,
    val allItems: List<InstallmentWithDebt>,
    val activeDebts: List<DebtWithInstallments>,
    val archivedDebts: List<DebtWithInstallments>,
    val availableTags: List<String>,
    val allSelectableTags: List<String>,
    val evaluatedAssets: List<EvaluatedSavingsAsset>,
    val totalAssetsValueTry: Double,
    val totalAssetsCostTry: Double,
    val totalAssetsProfitLossTry: Double?,
    val ledgerReceivableTry: Double,
    val ledgerPayableTry: Double,
    val annualYearlyTotal: Double,
    val annualMonthlyReserveTotal: Double,
    val activeRenewalAlerts: List<RenewalAlertItem>,
    val currentMonthIncomeTotal: Double,
    val currentMonthSalaryTotal: Double,
    val currentMonthTotal: Double,
    val currentMonthPaid: Double,
    val currentMonthRemaining: Double,
    val currentMonthNetBalance: Double,
    val currentMonthProgress: Float,
    val currentMonthPendingStatementsCount: Int,
    val totalActiveRemainingBalance: Double,
    val debtFreeDate: Long?,
    val debtFreeDays: Long,
    val simulation: PayoffSimulationResult,
    val paydayBuffer: PaydayBufferSummary,
    val financialHealth: FinancialHealthReport,
    val salaryInUsd: Double?,
    val salaryInEur: Double?,
    val salaryInGoldGrams: Double?,
    val salaryInQuarterGold: Double?,
    val overdueItems: List<InstallmentWithDebt>,
    val dueSoonItems: List<InstallmentWithDebt>,
    val upcomingItems: List<InstallmentWithDebt>,
    val monthScheduleAll: List<InstallmentWithDebt>,
    val scheduleDayDensities: List<DayDensityPoint>,
    val monthlyReport: MonthlyReportData,
    val vaultItemsByDebtId: Map<Long, List<VaultItemEntity>>,
    val vaultItemsByAnnualExpenseId: Map<Long, List<VaultItemEntity>>,
    val stockQuotesBySymbol: Map<String, StockQuoteCacheEntity>,
    val validSelectedPortfolioId: Long?,
    val allStocksSummary: PortfolioSummary,
    val activeStockSummary: PortfolioSummary,
    val totalCombinedNetAssetsTry: Double,
    val netWorthTry: Double,
    val milestones: MilestonesSummary,
    val lastStockQuotesUpdatedMillis: Long,
)

/**
 * Pure, stateless UI-state assembler separated from [VadePlanViewModel] for clean architecture,
 * zero recomputation of heavy financial engines during search/filter ticks, and direct testability.
 */
internal object VadePlanStateAssembler {

    fun computeHeavySnapshot(
        bundle: CoreDataBundle,
        fxState: ExchangeRateState,
        vaultAndStock: VaultAndStockBundle,
        heavyFilters: HeavyFilterSlice,
        today: Long = DateUtils.todayEpochDay(),
        nowMillis: Long = System.currentTimeMillis(),
    ): HeavyAnalyticsSnapshot {
        val debts = bundle.debts
        val incomes = bundle.incomes
        val ledger = bundle.ledger
        val annualExpenses = bundle.annualExpenses
        val personalization = bundle.personalization
        val effectivePayday = bundle.extended.customPaydayOfMonth
            ?: incomes.firstOrNull { it.isActive && it.category == IncomeCategory.SALARY }
                ?.let { DateUtils.toDateParts(it.dateEpochDay).day }
            ?: 15
        val currentMonth = DateUtils.currentBillingYearMonth(
            todayEpochDay = today,
            mode = personalization.billingCycleMode,
            paydayOfMonth = effectivePayday,
        )
        val currentBillingPeriod = DateUtils.resolveBillingPeriod(
            yearMonth = currentMonth,
            mode = personalization.billingCycleMode,
            paydayOfMonth = effectivePayday,
        )

        val allItems = debts.flatMap { dwi ->
            dwi.installments.map { inst -> InstallmentWithDebt(inst, dwi.debt) }
        }.sortedBy { it.installment.dueDateEpochDay }

        val currentMonthItems = allItems.filter {
            it.installment.dueDateEpochDay in currentBillingPeriod.startEpochDay..currentBillingPeriod.endEpochDay
        }
        val currentMonthTotal = currentMonthItems.sumOf { it.installment.amount }
        val currentMonthPaid = currentMonthItems.filter { it.installment.isPaid }.sumOf { it.installment.amount }
        val currentMonthRemaining = currentMonthItems.filter { !it.installment.isPaid }.sumOf { it.installment.amount }
        val currentMonthProgress = if (currentMonthTotal > 0.0) {
            (currentMonthPaid / currentMonthTotal).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }

        val currentMonthIncomeTotal = computeIncomeForBillingPeriod(incomes, currentBillingPeriod)
        val currentMonthSalaryTotal = computeSalaryForPeriod(incomes, currentBillingPeriod)
        val currentMonthNetBalance = currentMonthIncomeTotal - currentMonthTotal

        val salaryInUsd = fxState.usdToTry?.takeIf { it > 0.0 }?.let { rate ->
            if (currentMonthSalaryTotal > 0.0) currentMonthSalaryTotal / rate else null
        }
        val salaryInEur = fxState.eurToTry?.takeIf { it > 0.0 }?.let { rate ->
            if (currentMonthSalaryTotal > 0.0) currentMonthSalaryTotal / rate else null
        }
        val salaryInGoldGrams = fxState.goldGramTry?.takeIf { it > 0.0 }?.let { rate ->
            if (currentMonthSalaryTotal > 0.0) currentMonthSalaryTotal / rate else null
        }
        val salaryInQuarterGold = fxState.goldQuarterTry?.takeIf { it > 0.0 }?.let { rate ->
            if (currentMonthSalaryTotal > 0.0) currentMonthSalaryTotal / rate else null
        }

        val unpaidAll = allItems.filter { !it.installment.isPaid }
        val totalActiveRemainingBalance = unpaidAll
            .filter { it.debt.category != DebtCategory.SUBSCRIPTION_BILL }
            .sumOf { it.installment.amount }

        val debtFreeDate = DebtPayoffSimulator.computeDebtFreeDate(debts)
        val debtFreeDays = debtFreeDate?.let { (it - today).coerceAtLeast(0L) } ?: 0L
        val simulation = DebtPayoffSimulator.simulate(
            debts = debts,
            monthlyExtraPayment = heavyFilters.simExtraMonthly,
            strategy = heavyFilters.simStrategy,
        )

        val overdueItems = unpaidAll.filter { it.installment.dueDateEpochDay < today }
        val dueSoonItems = unpaidAll.filter {
            val diff = DateUtils.daysUntil(it.installment.dueDateEpochDay, today)
            diff in 0L..7L
        }
        val upcomingItems = unpaidAll.filter { it.installment.dueDateEpochDay >= today }

        val availableTags = buildList {
            debts.forEach { addAll(TagUtils.parseTags(it.debt.tags)) }
            annualExpenses.forEach { addAll(TagUtils.parseTags(it.tags)) }
        }.distinctBy { it.lowercase() }.sorted()

        val allSelectableTags = buildList {
            personalization.customTags.forEach { add(it.name) }
            addAll(TagUtils.PRESET_TAGS)
            addAll(availableTags)
        }.distinctBy { it.lowercase() }

        val activeDebts = debts.filter { !it.isArchived }
        val archivedDebts = debts
            .filter { it.isArchived }
            .sortedByDescending { it.effectiveArchivedDateEpochDay }

        val evaluatedAssets = bundle.savingsAssets.map { asset ->
            SavingsAssetValuation.evaluate(asset, fxState)
        }
        val totalAssetsValueTry = evaluatedAssets.sumOf { it.currentValueTry ?: 0.0 }
        val assetsWithCost = evaluatedAssets.filter { it.totalCostTry != null && it.currentValueTry != null }
        val totalAssetsCostTry = assetsWithCost.sumOf { it.totalCostTry ?: 0.0 }
        val totalAssetsProfitLossTry = if (assetsWithCost.isNotEmpty()) {
            assetsWithCost.sumOf { it.profitLossTry ?: 0.0 }
        } else {
            null
        }

        val openLedger = ledger.filter { !it.isSettled }
        val ledgerReceivableTry = openLedger
            .filter { it.direction == LedgerDirection.RECEIVABLE }
            .sumOf { FinanceAnalyticsEngine.convertLedgerToTry(it, fxState) ?: 0.0 }
        val ledgerPayableTry = openLedger
            .filter { it.direction == LedgerDirection.PAYABLE }
            .sumOf { FinanceAnalyticsEngine.convertLedgerToTry(it, fxState) ?: 0.0 }

        val annualYearlyTotal = annualExpenses.sumOf { it.annualTotalAmount }
        val annualMonthlyReserveTotal = annualExpenses.sumOf { it.monthlyReserveAmount }

        val activeRenewalAlerts = buildList {
            annualExpenses.forEach { exp ->
                if (exp.isInRenewalWindow(today)) {
                    add(
                        RenewalAlertItem(
                            source = RenewalAlertSource.ANNUAL_EXPENSE,
                            sourceId = exp.id,
                            title = exp.title,
                            category = exp.category,
                            dueDateEpochDay = exp.nextDueDateEpochDay,
                            warningDaysBefore = exp.effectiveWarningDays,
                            daysRemaining = exp.nextDueDateEpochDay - today,
                            amount = exp.amount,
                            installmentCount = exp.safeInstallmentCount,
                        ),
                    )
                }
            }
            debts.forEach { dwi ->
                val d = dwi.debt
                val renewalDate = d.renewalDateEpochDay
                if (renewalDate != null && d.isRenewalWindowActive(today)) {
                    add(
                        RenewalAlertItem(
                            source = RenewalAlertSource.DEBT_POLICY,
                            sourceId = d.id,
                            title = d.title,
                            category = d.renewalCategoryEnum ?: AnnualExpenseCategory.OTHER,
                            dueDateEpochDay = renewalDate,
                            warningDaysBefore = d.effectiveRenewalWarningDays,
                            daysRemaining = renewalDate - today,
                            amount = null,
                        ),
                    )
                }
            }
        }.sortedBy { it.daysRemaining }

        val paydayBuffer = FinanceAnalyticsEngine.computePaydayBuffer(
            incomes = incomes,
            unpaidInstallments = unpaidAll,
            annualExpenses = annualExpenses,
            customPaydayOfMonth = bundle.extended.customPaydayOfMonth,
            todayEpochDay = today,
        )

        val financialHealth = FinanceAnalyticsEngine.computeHealthReport(
            allInstallments = allItems,
            overdueCount = overdueItems.size,
            monthIncome = currentMonthIncomeTotal,
            monthPlannedDebt = currentMonthTotal,
            monthCompletionFraction = currentMonthProgress,
            savingsGoals = bundle.goals,
            annualExpenses = annualExpenses,
            todayEpochDay = today,
            dtiWarningPercent = personalization.dtiWarningPercent,
            dtiCriticalPercent = personalization.dtiCriticalPercent,
        )

        val monthScheduleAll = allItems.filter {
            DateUtils.yearMonthOf(it.installment.dueDateEpochDay) == heavyFilters.scheduleMonth
        }
        val dayDensities = buildDayDensities(heavyFilters.scheduleMonth, monthScheduleAll, today)

        val report = computeMonthlyReport(
            allItems = allItems,
            incomes = incomes,
            reportMonth = heavyFilters.reportMonth,
            billingCycleMode = personalization.billingCycleMode,
            paydayOfMonth = effectivePayday,
            today = today,
        )

        val vaultItems = vaultAndStock.vaultItems
        val vaultItemsByDebtId = mutableMapOf<Long, MutableList<VaultItemEntity>>()
        val vaultItemsByAnnualExpenseId = mutableMapOf<Long, MutableList<VaultItemEntity>>()
        for (item in vaultItems) {
            item.linkedDebtId?.let { id ->
                vaultItemsByDebtId.getOrPut(id) { mutableListOf() }.add(item)
            }
            item.linkedAnnualExpenseId?.let { id ->
                vaultItemsByAnnualExpenseId.getOrPut(id) { mutableListOf() }.add(item)
            }
        }

        val stockPortfolios = vaultAndStock.portfolios
        val stockTransactions = vaultAndStock.transactions
        val stockQuotesBySymbol = vaultAndStock.quotes.associateBy { it.symbol.uppercase() }
        val validSelectedPortfolioId = vaultAndStock.selectedPortfolioId?.takeIf { selId ->
            stockPortfolios.any { it.id == selId }
        }
        val selectedPortfolioEntity = validSelectedPortfolioId?.let { id ->
            stockPortfolios.firstOrNull { it.id == id }
        }
        val allStocksSummary = StockPortfolioCalculator.calculatePortfolioSummary(
            portfolio = null,
            transactions = stockTransactions,
            quotesBySymbol = stockQuotesBySymbol,
            fxRates = fxState,
        )
        val activeStockSummary = if (validSelectedPortfolioId == null) {
            allStocksSummary
        } else {
            val portfolioTxs = stockTransactions.filter { it.portfolioId == validSelectedPortfolioId }
            StockPortfolioCalculator.calculatePortfolioSummary(
                portfolio = selectedPortfolioEntity,
                transactions = portfolioTxs,
                quotesBySymbol = stockQuotesBySymbol,
                fxRates = fxState,
            )
        }
        val lastStockQuotesUpdatedMillis = vaultAndStock.quotes.maxOfOrNull { it.lastUpdatedMillis } ?: 0L
        val totalCombinedNetAssetsTry = totalAssetsValueTry + allStocksSummary.totalMarketValueTry
        val netWorthTry = totalCombinedNetAssetsTry + ledgerReceivableTry - ledgerPayableTry - totalActiveRemainingBalance
        val lastBackupTs = personalization.lastBackupTimestampMillis
        val hasRecentBackup = lastBackupTs > 0L && (nowMillis - lastBackupTs) <= 30L * 86_400_000L
        val milestones = MilestoneEngine.evaluate(
            debtsCount = debts.size,
            archivedDebtsCount = archivedDebts.size,
            activeNonSubRemainingTry = totalActiveRemainingBalance,
            overdueCount = overdueItems.size,
            onTimeStreak = financialHealth.onTimeStreak,
            monthIncomeTry = currentMonthIncomeTotal,
            monthPlannedDebtTry = currentMonthTotal,
            totalAssetsAndStocksTry = totalCombinedNetAssetsTry,
            biometricLockEnabled = bundle.security.biometricLockEnabled,
            hasRecentBackup = hasRecentBackup,
        )

        return HeavyAnalyticsSnapshot(
            bundle = bundle,
            fxState = fxState,
            vaultAndStock = vaultAndStock,
            heavyFilters = heavyFilters,
            today = today,
            currentMonth = currentMonth,
            currentBillingPeriod = currentBillingPeriod,
            allItems = allItems,
            activeDebts = activeDebts,
            archivedDebts = archivedDebts,
            availableTags = availableTags,
            allSelectableTags = allSelectableTags,
            evaluatedAssets = evaluatedAssets,
            totalAssetsValueTry = totalAssetsValueTry,
            totalAssetsCostTry = totalAssetsCostTry,
            totalAssetsProfitLossTry = totalAssetsProfitLossTry,
            ledgerReceivableTry = ledgerReceivableTry,
            ledgerPayableTry = ledgerPayableTry,
            annualYearlyTotal = annualYearlyTotal,
            annualMonthlyReserveTotal = annualMonthlyReserveTotal,
            activeRenewalAlerts = activeRenewalAlerts,
            currentMonthIncomeTotal = currentMonthIncomeTotal,
            currentMonthSalaryTotal = currentMonthSalaryTotal,
            currentMonthTotal = currentMonthTotal,
            currentMonthPaid = currentMonthPaid,
            currentMonthRemaining = currentMonthRemaining,
            currentMonthNetBalance = currentMonthNetBalance,
            currentMonthProgress = currentMonthProgress,
            currentMonthPendingStatementsCount = currentMonthItems.count { !it.installment.isPaid && it.installment.isAmountPending },
            totalActiveRemainingBalance = totalActiveRemainingBalance,
            debtFreeDate = debtFreeDate,
            debtFreeDays = debtFreeDays,
            simulation = simulation,
            paydayBuffer = paydayBuffer,
            financialHealth = financialHealth,
            salaryInUsd = salaryInUsd,
            salaryInEur = salaryInEur,
            salaryInGoldGrams = salaryInGoldGrams,
            salaryInQuarterGold = salaryInQuarterGold,
            overdueItems = overdueItems,
            dueSoonItems = dueSoonItems,
            upcomingItems = upcomingItems,
            monthScheduleAll = monthScheduleAll,
            scheduleDayDensities = dayDensities,
            monthlyReport = report,
            vaultItemsByDebtId = vaultItemsByDebtId,
            vaultItemsByAnnualExpenseId = vaultItemsByAnnualExpenseId,
            stockQuotesBySymbol = stockQuotesBySymbol,
            validSelectedPortfolioId = validSelectedPortfolioId,
            allStocksSummary = allStocksSummary,
            activeStockSummary = activeStockSummary,
            totalCombinedNetAssetsTry = totalCombinedNetAssetsTry,
            netWorthTry = netWorthTry,
            milestones = milestones,
            lastStockQuotesUpdatedMillis = lastStockQuotesUpdatedMillis,
        )
    }

    fun assembleUiState(
        heavy: HeavyAnalyticsSnapshot,
        light: LightFilterSlice,
        aiFocus: AiAdviceFocus,
        aiState: AiAdvisorUiState,
        keyTestState: GeminiKeyTestState,
        aiHistory: List<SavedAiAnalysisItem>,
    ): VadePlanUiState {
        val bundle = heavy.bundle
        val debts = bundle.debts
        val incomes = bundle.incomes
        val ledger = bundle.ledger
        val query = light.searchQuery.trim().lowercase()

        val tagCostSummary = light.selectedTag?.let { tag ->
            FinanceAnalyticsEngine.computeTagCostSummary(
                tag = tag,
                debts = debts,
                annualExpenses = bundle.annualExpenses,
                currentMonth = heavy.currentMonth,
            )
        }

        val filteredDebts = debts.filter { dwi ->
            val catOk = light.categoryFilter == null || dwi.debt.category == light.categoryFilter
            val tagOk = light.selectedTag == null || TagUtils.hasTag(dwi.debt.tags, light.selectedTag)
            val queryOk = query.isBlank() ||
                dwi.debt.title.lowercase().contains(query) ||
                dwi.debt.institution.lowercase().contains(query) ||
                dwi.debt.notes.lowercase().contains(query) ||
                dwi.debt.tags.lowercase().contains(query)
            catOk && tagOk && queryOk
        }

        val filteredActiveDebts = filteredDebts.filter { !it.isArchived }
        val filteredArchivedDebts = filteredDebts
            .filter { it.isArchived }
            .sortedByDescending { it.effectiveArchivedDateEpochDay }

        val filteredIncomes = incomes.filter { inc ->
            val catOk = light.incomeCategoryFilter == null || inc.category == light.incomeCategoryFilter
            val queryOk = query.isBlank() ||
                inc.title.lowercase().contains(query) ||
                inc.source.lowercase().contains(query) ||
                inc.notes.lowercase().contains(query)
            catOk && queryOk
        }

        val filteredAssets = heavy.evaluatedAssets.filter { ev ->
            val grpOk = light.assetGroupFilter == null || ev.asset.assetType.group == light.assetGroupFilter
            val queryOk = query.isBlank() ||
                ev.asset.title.lowercase().contains(query) ||
                ev.asset.assetType.titleTr.lowercase().contains(query) ||
                ev.asset.locationOrCustody.lowercase().contains(query) ||
                ev.asset.notes.lowercase().contains(query)
            grpOk && queryOk
        }

        val filteredLedger = ledger.filter { entry ->
            val statusOk = when (light.ledgerFilter) {
                LedgerFilter.ALL -> !entry.isSettled
                LedgerFilter.RECEIVABLE -> !entry.isSettled && entry.direction == LedgerDirection.RECEIVABLE
                LedgerFilter.PAYABLE -> !entry.isSettled && entry.direction == LedgerDirection.PAYABLE
                LedgerFilter.SETTLED -> entry.isSettled
            }
            val queryOk = query.isBlank() ||
                entry.personName.lowercase().contains(query) ||
                entry.notes.lowercase().contains(query)
            statusOk && queryOk
        }

        val filteredAnnualExpenses = bundle.annualExpenses.filter { exp ->
            val catOk = light.policyCategoryFilter == null || exp.category == light.policyCategoryFilter
            val queryOk = query.isBlank() ||
                exp.title.lowercase().contains(query) ||
                exp.companyName.lowercase().contains(query) ||
                exp.category.titleTr.lowercase().contains(query) ||
                exp.category.shortTitleTr.lowercase().contains(query) ||
                exp.tags.lowercase().contains(query) ||
                exp.notes.lowercase().contains(query)
            catOk && queryOk
        }.sortedBy { it.nextDueDateEpochDay }

        val statusFilteredSchedule = when (light.scheduleFilter) {
            ScheduleStatusFilter.ALL -> heavy.monthScheduleAll
            ScheduleStatusFilter.PENDING -> heavy.monthScheduleAll.filter {
                !it.installment.isPaid && it.installment.dueDateEpochDay >= heavy.today
            }
            ScheduleStatusFilter.OVERDUE -> heavy.monthScheduleAll.filter {
                !it.installment.isPaid && it.installment.dueDateEpochDay < heavy.today
            }
            ScheduleStatusFilter.PAID -> heavy.monthScheduleAll.filter { it.installment.isPaid }
        }

        val finalScheduleItems = if (light.scheduleSelectedDayEpoch != null) {
            statusFilteredSchedule.filter { it.installment.dueDateEpochDay == light.scheduleSelectedDayEpoch }
        } else {
            statusFilteredSchedule
        }

        return VadePlanUiState(
            isLoading = false,
            debts = debts,
            filteredDebts = filteredDebts,
            activeDebts = heavy.activeDebts,
            archivedDebts = heavy.archivedDebts,
            filteredActiveDebts = filteredActiveDebts,
            filteredArchivedDebts = filteredArchivedDebts,
            selectedCategoryFilter = light.categoryFilter,
            searchQuery = light.searchQuery,
            selectedTag = light.selectedTag,
            availableTags = heavy.availableTags,
            tagCostSummary = tagCostSummary,
            incomes = incomes,
            filteredIncomes = filteredIncomes,
            selectedIncomeCategoryFilter = light.incomeCategoryFilter,
            personalLedger = ledger,
            filteredPersonalLedger = filteredLedger,
            ledgerFilter = light.ledgerFilter,
            ledgerReceivableTotalTry = heavy.ledgerReceivableTry,
            ledgerPayableTotalTry = heavy.ledgerPayableTry,
            annualExpenses = bundle.annualExpenses,
            filteredAnnualExpenses = filteredAnnualExpenses,
            selectedPolicyCategoryFilter = light.policyCategoryFilter,
            activeRenewalAlerts = heavy.activeRenewalAlerts,
            annualYearlyTotal = heavy.annualYearlyTotal,
            annualMonthlyReserveTotal = heavy.annualMonthlyReserveTotal,
            savingsGoals = bundle.goals,
            savingsAssets = bundle.savingsAssets,
            evaluatedSavingsAssets = heavy.evaluatedAssets,
            filteredSavingsAssets = filteredAssets,
            selectedAssetGroupFilter = light.assetGroupFilter,
            totalAssetsValueTry = heavy.totalAssetsValueTry,
            totalAssetsCostTry = heavy.totalAssetsCostTry,
            totalAssetsProfitLossTry = heavy.totalAssetsProfitLossTry,
            currentMonth = heavy.currentMonth,
            currentMonthIncomeTotal = heavy.currentMonthIncomeTotal,
            currentMonthSalaryTotal = heavy.currentMonthSalaryTotal,
            currentMonthTotal = heavy.currentMonthTotal,
            currentMonthPaid = heavy.currentMonthPaid,
            currentMonthRemaining = heavy.currentMonthRemaining,
            currentMonthNetBalance = heavy.currentMonthNetBalance,
            currentMonthProgress = heavy.currentMonthProgress,
            currentMonthPendingStatementsCount = heavy.currentMonthPendingStatementsCount,
            totalActiveRemainingBalance = heavy.totalActiveRemainingBalance,
            debtFreeDateEpochDay = heavy.debtFreeDate,
            debtFreeDaysRemaining = heavy.debtFreeDays,
            simulationResult = heavy.simulation,
            paydayBuffer = heavy.paydayBuffer,
            financialHealth = heavy.financialHealth,
            salaryInUsd = heavy.salaryInUsd,
            salaryInEur = heavy.salaryInEur,
            salaryInGoldGrams = heavy.salaryInGoldGrams,
            salaryInQuarterGold = heavy.salaryInQuarterGold,
            exchangeRateState = heavy.fxState,
            overdueItems = heavy.overdueItems,
            dueSoonItems = heavy.dueSoonItems,
            upcomingItems = heavy.upcomingItems,
            scheduleMonth = heavy.heavyFilters.scheduleMonth,
            scheduleFilter = light.scheduleFilter,
            scheduleSelectedDayEpoch = light.scheduleSelectedDayEpoch,
            scheduleDayDensities = heavy.scheduleDayDensities,
            scheduleItems = finalScheduleItems,
            reportMonth = heavy.heavyFilters.reportMonth,
            monthlyReport = heavy.monthlyReport,
            reminderSettings = bundle.settings,
            securityPreferences = bundle.security,
            extendedPreferences = bundle.extended,
            geminiPreferences = bundle.geminiPrefs,
            personalization = bundle.personalization,
            currentBillingPeriod = heavy.currentBillingPeriod,
            allSelectableTags = heavy.allSelectableTags,
            selectedAiFocus = aiFocus,
            aiAdvisorState = aiState,
            aiAnalysisHistory = aiHistory,
            geminiKeyTestState = keyTestState,
            vaultItems = heavy.vaultAndStock.vaultItems,
            vaultItemsByDebtId = heavy.vaultItemsByDebtId,
            vaultItemsByAnnualExpenseId = heavy.vaultItemsByAnnualExpenseId,
            stockPortfolios = heavy.vaultAndStock.portfolios,
            stockTransactions = heavy.vaultAndStock.transactions,
            stockQuotesBySymbol = heavy.stockQuotesBySymbol,
            selectedStockPortfolioId = heavy.validSelectedPortfolioId,
            allStocksSummary = heavy.allStocksSummary,
            activeStockPortfolioSummary = heavy.activeStockSummary,
            totalCombinedNetAssetsTry = heavy.totalCombinedNetAssetsTry,
            netWorthTry = heavy.netWorthTry,
            milestones = heavy.milestones,
            isRefreshingStockQuotes = heavy.vaultAndStock.isRefreshingQuotes,
            lastStockQuotesUpdatedMillis = heavy.lastStockQuotesUpdatedMillis,
        )
    }

    fun computeIncomeForBillingPeriod(
        incomes: List<IncomeEntity>,
        period: BillingPeriodRange,
    ): Double {
        return incomes.filter { it.isActive }.sumOf { income ->
            val applies = when (income.frequency) {
                IncomeFrequency.MONTHLY_RECURRING -> {
                    if (!period.isPaydayCycle) {
                        period.yearMonth >= DateUtils.yearMonthOf(income.dateEpochDay)
                    } else {
                        income.dateEpochDay <= period.endEpochDay
                    }
                }
                IncomeFrequency.ONE_TIME -> {
                    income.dateEpochDay in period.startEpochDay..period.endEpochDay
                }
            }
            if (applies) income.amount else 0.0
        }
    }

    private fun computeSalaryForPeriod(
        incomes: List<IncomeEntity>,
        period: BillingPeriodRange,
    ): Double {
        val monthlySalaries = incomes.filter { it.isActive && it.category == IncomeCategory.SALARY }
        val inCurrentPeriod = computeIncomeForBillingPeriod(monthlySalaries, period)
        return if (inCurrentPeriod > 0.0) {
            inCurrentPeriod
        } else {
            monthlySalaries
                .filter { it.frequency == IncomeFrequency.MONTHLY_RECURRING }
                .sumOf { it.amount }
        }
    }

    private fun buildDayDensities(
        month: YearMonthKey,
        monthItems: List<InstallmentWithDebt>,
        today: Long,
    ): List<DayDensityPoint> {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(Calendar.YEAR, month.year)
            set(Calendar.MONTH, (month.month - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val byDay = monthItems.groupBy { DateUtils.toDateParts(it.installment.dueDateEpochDay).day }

        return (1..daysInMonth).map { day ->
            val epochDay = DateUtils.epochDayOf(month.year, month.month, day)
            val list = byDay[day].orEmpty()
            DayDensityPoint(
                dayOfMonth = day,
                epochDay = epochDay,
                totalAmount = list.sumOf { it.installment.amount },
                unpaidAmount = list.filter { !it.installment.isPaid }.sumOf { it.installment.amount },
                hasOverdue = list.any { !it.installment.isPaid && it.installment.dueDateEpochDay < today },
                count = list.size,
                hasUnpaidPending = list.any { !it.installment.isPaid && it.installment.isAmountPending },
            )
        }
    }

    private fun computeMonthlyReport(
        allItems: List<InstallmentWithDebt>,
        incomes: List<IncomeEntity>,
        reportMonth: YearMonthKey,
        billingCycleMode: BillingCycleMode,
        paydayOfMonth: Int,
        today: Long,
    ): MonthlyReportData {
        val period = DateUtils.resolveBillingPeriod(
            yearMonth = reportMonth,
            mode = billingCycleMode,
            paydayOfMonth = paydayOfMonth,
        )
        val totalIncome = computeIncomeForBillingPeriod(incomes, period)
        val monthItems = allItems.filter {
            it.installment.dueDateEpochDay in period.startEpochDay..period.endEpochDay
        }
        val totalPlanned = monthItems.sumOf { it.installment.amount }
        val totalPaid = monthItems.filter { it.installment.isPaid }.sumOf { it.installment.amount }
        val totalRemaining = monthItems.filter { !it.installment.isPaid }.sumOf { it.installment.amount }
        val overdueAmount = monthItems
            .filter { !it.installment.isPaid && it.installment.dueDateEpochDay < today }
            .sumOf { it.installment.amount }
        val paidCount = monthItems.count { it.installment.isPaid }
        val unpaidCount = monthItems.count { !it.installment.isPaid }
        val pendingStatementsCount = monthItems.count { !it.installment.isPaid && it.installment.isAmountPending }
        val completion = if (totalPlanned > 0.0) {
            (totalPaid / totalPlanned).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }

        val categoryBreakdown = monthItems
            .groupBy { it.debt.category }
            .map { (cat, list) ->
                val catTotal = list.sumOf { it.installment.amount }
                val catPaid = list.filter { it.installment.isPaid }.sumOf { it.installment.amount }
                CategoryBreakdownItem(
                    category = cat,
                    totalAmount = catTotal,
                    paidAmount = catPaid,
                    count = list.size,
                    shareFraction = if (totalPlanned > 0.0) (catTotal / totalPlanned).toFloat() else 0f,
                )
            }
            .sortedByDescending { it.totalAmount }

        val trendMonths = (-2..3).map { offset -> reportMonth.plusMonths(offset) }
        val trend = trendMonths.map { ym ->
            val ymPeriod = DateUtils.resolveBillingPeriod(ym, billingCycleMode, paydayOfMonth)
            val ymItems = allItems.filter {
                it.installment.dueDateEpochDay in ymPeriod.startEpochDay..ymPeriod.endEpochDay
            }
            MonthlyTrendPoint(
                yearMonth = ym,
                paidAmount = ymItems.filter { it.installment.isPaid }.sumOf { it.installment.amount },
                remainingAmount = ymItems.filter { !it.installment.isPaid }.sumOf { it.installment.amount },
                incomeAmount = computeIncomeForBillingPeriod(incomes, ymPeriod),
            )
        }

        return MonthlyReportData(
            yearMonth = reportMonth,
            periodRange = period,
            totalIncome = totalIncome,
            totalPlanned = totalPlanned,
            totalPaid = totalPaid,
            totalRemaining = totalRemaining,
            overdueAmount = overdueAmount,
            paidCount = paidCount,
            unpaidCount = unpaidCount,
            pendingStatementsCount = pendingStatementsCount,
            completionFraction = completion,
            categoryBreakdown = categoryBreakdown,
            sixMonthTrend = trend,
            monthInstallments = monthItems,
        )
    }

    /**
     * Builds the sanitized financial snapshot sent to Gemini AI.
     * Includes aggregate stock portfolio totals (TRY value, BIST vs Foreign %, P&L, dividends)
     * and STRICTLY EXCLUDES all Encrypted Vault items (IBAN, customer numbers, policy numbers, notes).
     */
    fun buildFinancialSnapshot(state: VadePlanUiState): String = buildString {
        val today = DateUtils.todayEpochDay()
        appendLine("Tarih: ${DateUtils.formatDateShort(today)} (${DateUtils.formatMonthYear(state.currentMonth)})")
        appendLine("Finansal Sağlık Skoru: ${state.financialHealth.score}/100 (${state.financialHealth.gradeLabelTr})")
        appendLine("Aylık Toplam Gelir: ${DateUtils.formatCurrency(state.currentMonthIncomeTotal, false)} (Maaş: ${DateUtils.formatCurrency(state.currentMonthSalaryTotal, false)})")
        appendLine("Bu Ay Planlanan Borç: ${DateUtils.formatCurrency(state.currentMonthTotal, false)} | Ödenen: ${DateUtils.formatCurrency(state.currentMonthPaid, false)} | Kalan: ${DateUtils.formatCurrency(state.currentMonthRemaining, false)}")
        appendLine("Aylık Net Kalan Bakiye: ${DateUtils.formatCurrency(state.currentMonthNetBalance, false)}")
        appendLine("Tüm Aktif Kalan Borç Toplamı: ${DateUtils.formatCurrency(state.totalActiveRemainingBalance, false)}")
        if (state.evaluatedSavingsAssets.isNotEmpty() || state.allStocksSummary.totalMarketValueTry > 0.0) {
            appendLine("Toplam Net Varlık Portföyü (Maden/Döviz + Hisse): ${DateUtils.formatCurrency(state.totalCombinedNetAssetsTry, false)}")
        }
        if (state.evaluatedSavingsAssets.isNotEmpty()) {
            appendLine("Maden / Döviz / Nakit Birikim Portföyü (Tahmini): ${DateUtils.formatCurrency(state.totalAssetsValueTry, false)}")
        }
        if (state.allStocksSummary.holdings.isNotEmpty() || state.allStocksSummary.closedHoldings.isNotEmpty()) {
            val sp = state.allStocksSummary
            val bistSlice = sp.marketAllocations.firstOrNull { it.key == "BIST" }
            val foreignSlice = sp.marketAllocations.firstOrNull { it.key == "FOREIGN" }
            val bistPct = ((bistSlice?.fraction ?: 0.0) * 100.0).toInt()
            val foreignPct = ((foreignSlice?.fraction ?: 0.0) * 100.0).toInt()
            val signOpen = if (sp.totalUnrealizedPnLTry >= 0.0) "+" else ""
            val signReal = if (sp.totalRealizedPnLTry >= 0.0) "+" else ""
            appendLine(
                "Hisse Senedi Portföyleri Özeti (${state.stockPortfolios.size} portföy, ${sp.openHoldingCount} açık hisse): " +
                    "Toplam Değer ${DateUtils.formatCurrency(sp.totalMarketValueTry, false)}, " +
                    "BIST %$bistPct / Yabancı %$foreignPct, " +
                    "Açık K/Z $signOpen${DateUtils.formatCurrency(sp.totalUnrealizedPnLTry, false)}, " +
                    "Realize K/Z $signReal${DateUtils.formatCurrency(sp.totalRealizedPnLTry, false)}, " +
                    "Toplam Temettü ${DateUtils.formatCurrency(sp.totalDividendsTry, false)}",
            )
        }
        appendLine("Geciken Ödeme Sayısı: ${state.overdueItems.size} (${DateUtils.formatCurrency(state.overdueItems.sumOf { it.installment.amount }, false)})")
        appendLine("Maaş Gününe (${state.paydayBuffer.daysUntilPayday} gün) Gerekli Nakit Tamponu: ${DateUtils.formatCurrency(state.paydayBuffer.requiredBufferAmount, false)} (${state.paydayBuffer.itemsBeforePayday.size} ödeme)")

        val fx = state.exchangeRateState
        if (fx.hasRates || fx.hasGoldRate) {
            append("Güncel Kurlar: ")
            fx.usdToTry?.let { append("USD=${DateUtils.formatCurrency(it, true)} ") }
            fx.eurToTry?.let { append("EUR=${DateUtils.formatCurrency(it, true)} ") }
            fx.goldGramTry?.let { append("24K Gram Altın=${DateUtils.formatCurrency(it, false)} ") }
            fx.silverGramTry?.let { append("Gram Gümüş=${DateUtils.formatCurrency(it, true)}") }
            appendLine()
        }

        appendLine()
        appendLine("Aktif Borçlar:")
        val activeDebts = state.debts.filter { it.remainingTotal > 0.01 }
        if (activeDebts.isEmpty()) {
            appendLine("- Aktif borç bulunmuyor.")
        } else {
            activeDebts.forEach { dwi ->
                val d = dwi.debt
                val unpaid = dwi.installments.filter { !it.isPaid }
                val avgMonthly = if (unpaid.isNotEmpty()) dwi.remainingTotal / unpaid.size else dwi.remainingTotal
                val rateInfo = if (d.hasInterestRate) {
                    "Aylık Faiz: ${InterestCalculator.formatPercent(d.monthlyInterestRate)}"
                } else {
                    "Faiz oranı girilmemiş"
                }
                val termProgress = if (d.planType == PlanType.INSTALLMENT && dwi.totalInstallmentCount > 1) {
                    "${dwi.paidCount}/${dwi.totalInstallmentCount} taksit ödendi (${unpaid.size} kalan, ödenen ≈${DateUtils.formatCurrency(dwi.paidTotal, false)})"
                } else {
                    "${unpaid.size} taksit"
                }
                appendLine("- ${d.title} [${d.category.titleTr}]: Kalan ${DateUtils.formatCurrency(dwi.remainingTotal, false)}, $termProgress (≈${DateUtils.formatCurrency(avgMonthly, false)}/ay), $rateInfo")
            }
        }

        if (state.evaluatedSavingsAssets.isNotEmpty()) {
            appendLine()
            appendLine("Mevcut Varlıklar ve Değerli Maden Portföyü (Spot piyasa tahmini):")
            state.evaluatedSavingsAssets.take(10).forEach { ev ->
                val qtyStr = SavingsAssetValuation.formatQuantity(ev.asset.quantity, ev.asset.assetType)
                val valStr = ev.currentValueTry?.let { DateUtils.formatCurrency(it, false) } ?: "kur bekleniyor"
                val plStr = ev.profitLossTry?.let { pl ->
                    val sign = if (pl >= 0.0) "+" else ""
                    " (K/Z: $sign${DateUtils.formatCurrency(pl, false)})"
                }.orEmpty()
                appendLine("- ${ev.asset.title} [${ev.asset.assetType.titleTr}]: $qtyStr ≈ $valStr$plStr")
            }
        }

        if (state.annualExpenses.isNotEmpty() || state.activeRenewalAlerts.isNotEmpty()) {
            appendLine()
            appendLine("Yıllık Giderler & Yaklaşan Poliçeler (Aylık yedek hedefi: ${DateUtils.formatCurrency(state.annualMonthlyReserveTotal, false)}):")
            state.activeRenewalAlerts.take(6).forEach { alert ->
                appendLine("- UYARI: ${alert.title} (${alert.category.shortTitleTr}), kalan gün: ${alert.daysRemaining}, tutar: ${alert.amount?.let { DateUtils.formatCurrency(it, false) } ?: "taksitli"}")
            }
            state.annualExpenses.take(6).forEach { exp ->
                val days = exp.nextDueDateEpochDay - today
                appendLine("- ${exp.title} (${exp.category.shortTitleTr}): ${DateUtils.formatCurrency(exp.amount, false)}, $days gün sonra")
            }
        }

        if (state.savingsGoals.isNotEmpty()) {
            appendLine()
            appendLine("Birikim Hedefleri:")
            state.savingsGoals.take(5).forEach { g ->
                appendLine("- ${g.title}: ${g.currentAmount}/${g.targetAmount} ${g.currency.code} (%${(g.progressFraction * 100).toInt()})")
            }
        }

        if (state.ledgerReceivableTotalTry > 0.0 || state.ledgerPayableTotalTry > 0.0) {
            appendLine()
            appendLine("Kişisel Alacak/Borç: Alacak ${DateUtils.formatCurrency(state.ledgerReceivableTotalTry, false)}, Borç ${DateUtils.formatCurrency(state.ledgerPayableTotalTry, false)}")
        }
    }
}
