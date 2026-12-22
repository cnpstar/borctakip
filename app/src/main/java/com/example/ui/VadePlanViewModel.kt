package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.BackupPayload
import com.example.data.BillingPeriodRange
import com.example.data.DateUtils
import com.example.data.DebtEditRequest
import com.example.data.DebtPayoffSimulator
import com.example.data.FinanceAnalyticsEngine
import com.example.data.FinancialHealthReport
import com.example.data.InterestCalculator
import com.example.data.MilestoneEngine
import com.example.data.MilestonesSummary
import com.example.data.MonthlyPdfReportGenerator
import com.example.data.PaydayBufferSummary
import com.example.data.PayoffSimulationResult
import com.example.data.PayoffStrategy
import com.example.data.PdfReportInput
import com.example.data.PortfolioSummary
import com.example.data.SmartEntryKind
import com.example.data.SmartParsedEntry
import com.example.data.StockPortfolioCalculator
import com.example.data.TagCostSummary
import com.example.data.YearMonthKey
import com.example.data.local.GeminiPreferences
import com.example.data.local.GeminiRiskProfile
import com.example.data.model.AccentPalette
import com.example.data.model.AiAnalysisHistoryEntity
import com.example.data.model.AiResponseTone
import com.example.data.model.AmountInputMode
import com.example.data.model.AnnualExpenseCategory
import com.example.data.model.AnnualExpenseEntity
import com.example.data.model.AnnualRecurrence
import com.example.data.model.AppIconStyle
import com.example.data.model.AppThemeMode
import com.example.data.model.BillingCycleMode
import com.example.data.model.BiometricRelockTimeout
import com.example.data.model.CreditCardStatementMode
import com.example.data.model.CustomTagColor
import com.example.data.model.CustomTagItem
import com.example.data.model.DebtCategory
import com.example.data.model.DebtWithInstallments
import com.example.data.model.DecryptedVaultItem
import com.example.data.model.EvaluatedSavingsAsset
import com.example.data.model.ExchangeRateState
import com.example.data.model.ExtendedPreferences
import com.example.data.model.FontScaleOption
import com.example.data.model.GoalCurrency
import com.example.data.model.HomeWidgetConfig
import com.example.data.model.HomeWidgetId
import com.example.data.model.IncomeCategory
import com.example.data.model.IncomeEntity
import com.example.data.model.IncomeFrequency
import com.example.data.model.InstallmentWithDebt
import com.example.data.model.KkdfDefaultMode
import com.example.data.model.LedgerCurrency
import com.example.data.model.LedgerDirection
import com.example.data.model.ModuleVisibility
import com.example.data.model.NotificationChannelPrefs
import com.example.data.model.PersonalLedgerEntity
import com.example.data.model.PersonalizationPreferences
import com.example.data.model.PlanType
import com.example.data.model.PrivacyMaskStyle
import com.example.data.model.QuietHoursPrefs
import com.example.data.model.ReminderSettings
import com.example.data.model.RenewalAlertItem
import com.example.data.model.RenewalAlertSource
import com.example.data.model.SavingsAssetEntity
import com.example.data.model.SavingsAssetGroup
import com.example.data.model.SavingsAssetType
import com.example.data.model.SavingsAssetValuation
import com.example.data.model.SavingsGoalEntity
import com.example.data.model.SecondaryReferenceCurrency
import com.example.data.model.SecurityPreferences
import com.example.data.model.StartupDestination
import com.example.data.model.StockCurrency
import com.example.data.model.StockMarket
import com.example.data.model.StockPortfolioEntity
import com.example.data.model.StockQuoteCacheEntity
import com.example.data.model.StockSearchResult
import com.example.data.model.StockTransactionEntity
import com.example.data.model.StockTransactionType
import com.example.data.model.TagUtils
import com.example.data.model.UiDensity
import com.example.data.model.VaultCategory
import com.example.data.model.VaultItemEntity
import com.example.data.network.AiAdviceFocus
import com.example.data.network.AiFinancialReport
import com.example.data.network.GeminiFinancialService
import com.example.data.repository.DebtRepository
import com.example.data.repository.InstallmentToggleOutcome
import com.example.notifications.ReminderNotificationHelper
import com.example.notifications.ReminderScheduler
import com.example.security.BiometricAuthHelper
import com.example.security.BiometricLockController
import com.example.security.EncryptedBackupManager
import com.example.ui.components.FinancialFeedbackEvent
import com.example.widget.VadePlanWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

enum class ScheduleStatusFilter(val labelTr: String) {
    ALL("Tümü"),
    PENDING("Bekleyen"),
    OVERDUE("Geciken"),
    PAID("Ödenen"),
}

enum class LedgerFilter(val labelTr: String) {
    ALL("Açık Tümü"),
    RECEIVABLE("Alacaklarım"),
    PAYABLE("Borçlarım"),
    SETTLED("Kapananlar"),
}

sealed interface AiAdvisorUiState {
    data object Idle : AiAdvisorUiState
    data class Loading(
        val statusMessage: String = "Finansal analiz hazırlanıyor...",
        val previousReport: AiFinancialReport? = null,
    ) : AiAdvisorUiState
    data class Ready(val report: AiFinancialReport) : AiAdvisorUiState
    data class Error(val message: String, val previousReport: AiFinancialReport? = null) : AiAdvisorUiState
}

data class SavedAiAnalysisItem(
    val id: Long,
    val report: AiFinancialReport,
)

sealed interface GeminiKeyTestState {
    data object Idle : GeminiKeyTestState
    data object Testing : GeminiKeyTestState
    data class Success(val models: List<String>, val recommendedModel: String) : GeminiKeyTestState
    data class Failure(val message: String) : GeminiKeyTestState
}

data class CategoryBreakdownItem(
    val category: DebtCategory,
    val totalAmount: Double,
    val paidAmount: Double,
    val count: Int,
    val shareFraction: Float,
)

data class MonthlyTrendPoint(
    val yearMonth: YearMonthKey,
    val paidAmount: Double,
    val remainingAmount: Double,
    val incomeAmount: Double = 0.0,
) {
    val totalAmount: Double get() = paidAmount + remainingAmount
    val netBalance: Double get() = incomeAmount - totalAmount
}

data class DayDensityPoint(
    val dayOfMonth: Int,
    val epochDay: Long,
    val totalAmount: Double,
    val unpaidAmount: Double,
    val hasOverdue: Boolean,
    val count: Int,
    val hasUnpaidPending: Boolean = false,
)

data class MonthlyReportData(
    val yearMonth: YearMonthKey,
    val periodRange: BillingPeriodRange = DateUtils.resolveBillingPeriod(
        yearMonth = yearMonth,
        mode = BillingCycleMode.CALENDAR_MONTH,
        paydayOfMonth = 15,
    ),
    val totalIncome: Double,
    val totalPlanned: Double,
    val totalPaid: Double,
    val totalRemaining: Double,
    val overdueAmount: Double,
    val paidCount: Int,
    val unpaidCount: Int,
    val pendingStatementsCount: Int = 0,
    val completionFraction: Float,
    val categoryBreakdown: List<CategoryBreakdownItem>,
    val sixMonthTrend: List<MonthlyTrendPoint>,
    val monthInstallments: List<InstallmentWithDebt>,
) {
    val netBalance: Double get() = totalIncome - totalPlanned
    val debtToIncomeFraction: Float
        get() = if (totalIncome > 0.0) (totalPlanned / totalIncome).toFloat().coerceAtLeast(0f) else 0f
}

data class VadePlanUiState(
    val isLoading: Boolean = true,
    val debts: List<DebtWithInstallments> = emptyList(),
    val filteredDebts: List<DebtWithInstallments> = emptyList(),
    val activeDebts: List<DebtWithInstallments> = emptyList(),
    val archivedDebts: List<DebtWithInstallments> = emptyList(),
    val filteredActiveDebts: List<DebtWithInstallments> = emptyList(),
    val filteredArchivedDebts: List<DebtWithInstallments> = emptyList(),
    val selectedCategoryFilter: DebtCategory? = null,
    val searchQuery: String = "",
    val selectedTag: String? = null,
    val availableTags: List<String> = emptyList(),
    val tagCostSummary: TagCostSummary? = null,
    val incomes: List<IncomeEntity> = emptyList(),
    val filteredIncomes: List<IncomeEntity> = emptyList(),
    val selectedIncomeCategoryFilter: IncomeCategory? = null,
    val personalLedger: List<PersonalLedgerEntity> = emptyList(),
    val filteredPersonalLedger: List<PersonalLedgerEntity> = emptyList(),
    val ledgerFilter: LedgerFilter = LedgerFilter.ALL,
    val ledgerReceivableTotalTry: Double = 0.0,
    val ledgerPayableTotalTry: Double = 0.0,
    val annualExpenses: List<AnnualExpenseEntity> = emptyList(),
    val activeRenewalAlerts: List<RenewalAlertItem> = emptyList(),
    val annualYearlyTotal: Double = 0.0,
    val annualMonthlyReserveTotal: Double = 0.0,
    val savingsGoals: List<SavingsGoalEntity> = emptyList(),
    val savingsAssets: List<SavingsAssetEntity> = emptyList(),
    val evaluatedSavingsAssets: List<EvaluatedSavingsAsset> = emptyList(),
    val filteredSavingsAssets: List<EvaluatedSavingsAsset> = emptyList(),
    val selectedAssetGroupFilter: SavingsAssetGroup? = null,
    val totalAssetsValueTry: Double = 0.0,
    val totalAssetsCostTry: Double = 0.0,
    val totalAssetsProfitLossTry: Double? = null,
    val currentMonth: YearMonthKey = DateUtils.currentYearMonth(),
    val currentMonthIncomeTotal: Double = 0.0,
    val currentMonthSalaryTotal: Double = 0.0,
    val currentMonthTotal: Double = 0.0,
    val currentMonthPaid: Double = 0.0,
    val currentMonthRemaining: Double = 0.0,
    val currentMonthNetBalance: Double = 0.0,
    val currentMonthProgress: Float = 0f,
    val currentMonthPendingStatementsCount: Int = 0,
    val totalActiveRemainingBalance: Double = 0.0,
    val debtFreeDateEpochDay: Long? = null,
    val debtFreeDaysRemaining: Long = 0L,
    val simulationResult: PayoffSimulationResult = DebtPayoffSimulator.simulate(emptyList(), 0.0, PayoffStrategy.SNOWBALL),
    val paydayBuffer: PaydayBufferSummary = FinanceAnalyticsEngine.computePaydayBuffer(
        incomes = emptyList(),
        unpaidInstallments = emptyList(),
        annualExpenses = emptyList(),
        customPaydayOfMonth = null,
    ),
    val financialHealth: FinancialHealthReport = FinanceAnalyticsEngine.computeHealthReport(
        allInstallments = emptyList(),
        overdueCount = 0,
        monthIncome = 0.0,
        monthPlannedDebt = 0.0,
        monthCompletionFraction = 0f,
        savingsGoals = emptyList(),
        annualExpenses = emptyList(),
    ),
    val salaryInUsd: Double? = null,
    val salaryInEur: Double? = null,
    val salaryInGoldGrams: Double? = null,
    val salaryInQuarterGold: Double? = null,
    val exchangeRateState: ExchangeRateState = ExchangeRateState(),
    val overdueItems: List<InstallmentWithDebt> = emptyList(),
    val dueSoonItems: List<InstallmentWithDebt> = emptyList(),
    val upcomingItems: List<InstallmentWithDebt> = emptyList(),
    val scheduleMonth: YearMonthKey = DateUtils.currentYearMonth(),
    val scheduleFilter: ScheduleStatusFilter = ScheduleStatusFilter.ALL,
    val scheduleSelectedDayEpoch: Long? = null,
    val scheduleDayDensities: List<DayDensityPoint> = emptyList(),
    val scheduleItems: List<InstallmentWithDebt> = emptyList(),
    val reportMonth: YearMonthKey = DateUtils.currentYearMonth(),
    val monthlyReport: MonthlyReportData = MonthlyReportData(
        yearMonth = DateUtils.currentYearMonth(),
        totalIncome = 0.0,
        totalPlanned = 0.0,
        totalPaid = 0.0,
        totalRemaining = 0.0,
        overdueAmount = 0.0,
        paidCount = 0,
        unpaidCount = 0,
        completionFraction = 0f,
        categoryBreakdown = emptyList(),
        sixMonthTrend = emptyList(),
        monthInstallments = emptyList(),
    ),
    val reminderSettings: ReminderSettings = ReminderSettings(),
    val securityPreferences: SecurityPreferences = SecurityPreferences(),
    val extendedPreferences: ExtendedPreferences = ExtendedPreferences(),
    val geminiPreferences: GeminiPreferences = GeminiPreferences(),
    val personalization: PersonalizationPreferences = PersonalizationPreferences(),
    val currentBillingPeriod: BillingPeriodRange = DateUtils.resolveBillingPeriod(
        yearMonth = DateUtils.currentYearMonth(),
        mode = BillingCycleMode.CALENDAR_MONTH,
        paydayOfMonth = 15,
    ),
    val allSelectableTags: List<String> = TagUtils.PRESET_TAGS,
    val selectedAiFocus: AiAdviceFocus = AiAdviceFocus.OVERALL,
    val aiAdvisorState: AiAdvisorUiState = AiAdvisorUiState.Idle,
    val aiAnalysisHistory: List<SavedAiAnalysisItem> = emptyList(),
    val geminiKeyTestState: GeminiKeyTestState = GeminiKeyTestState.Idle,
    // Faz B: Encrypted Financial Info & IBAN Vault (ciphertext + maskedPreview only)
    val vaultItems: List<VaultItemEntity> = emptyList(),
    val vaultItemsByDebtId: Map<Long, List<VaultItemEntity>> = emptyMap(),
    val vaultItemsByAnnualExpenseId: Map<Long, List<VaultItemEntity>> = emptyMap(),
    // Faz C & D: BIST & Foreign Multi-Portfolio Stock Tracking
    val stockPortfolios: List<StockPortfolioEntity> = emptyList(),
    val stockTransactions: List<StockTransactionEntity> = emptyList(),
    val stockQuotesBySymbol: Map<String, StockQuoteCacheEntity> = emptyMap(),
    val selectedStockPortfolioId: Long? = null,
    val allStocksSummary: PortfolioSummary = PortfolioSummary(),
    val activeStockPortfolioSummary: PortfolioSummary = PortfolioSummary(),
    val totalCombinedNetAssetsTry: Double = 0.0,
    val netWorthTry: Double = 0.0,
    val milestones: MilestonesSummary = MilestonesSummary(emptyList(), 0, 8, "Başlangıç"),
    val isRefreshingStockQuotes: Boolean = false,
    val lastStockQuotesUpdatedMillis: Long = 0L,
)

private data class FilterSelection(
    val categoryFilter: DebtCategory?,
    val incomeCategoryFilter: IncomeCategory?,
    val assetGroupFilter: SavingsAssetGroup?,
    val ledgerFilter: LedgerFilter,
    val searchQuery: String,
    val selectedTag: String?,
    val scheduleMonth: YearMonthKey,
    val scheduleFilter: ScheduleStatusFilter,
    val scheduleSelectedDayEpoch: Long?,
    val reportMonth: YearMonthKey,
    val simExtraMonthly: Double,
    val simStrategy: PayoffStrategy,
)

private data class CoreDataBundle(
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

private data class VaultAndStockBundle(
    val vaultItems: List<VaultItemEntity>,
    val portfolios: List<StockPortfolioEntity>,
    val transactions: List<StockTransactionEntity>,
    val quotes: List<StockQuoteCacheEntity>,
    val selectedPortfolioId: Long?,
    val isRefreshingQuotes: Boolean,
)

class VadePlanViewModel(
    private val repository: DebtRepository,
    private val appContext: Context,
    private val geminiService: GeminiFinancialService = GeminiFinancialService(),
) : ViewModel() {

    val lockController = BiometricLockController()
    private val _feedbackEvents = MutableSharedFlow<FinancialFeedbackEvent>(extraBufferCapacity = 8)
    val feedbackEvents: SharedFlow<FinancialFeedbackEvent> = _feedbackEvents.asSharedFlow()
    private val aiReportParseCache = ConcurrentHashMap<Long, Pair<String, AiFinancialReport?>>()

    private val categoryFilter = MutableStateFlow<DebtCategory?>(null)
    private val incomeCategoryFilter = MutableStateFlow<IncomeCategory?>(null)
    private val assetGroupFilter = MutableStateFlow<SavingsAssetGroup?>(null)
    private val ledgerFilter = MutableStateFlow(LedgerFilter.ALL)
    private val searchQuery = MutableStateFlow("")
    private val selectedTag = MutableStateFlow<String?>(null)
    private val scheduleMonth = MutableStateFlow(DateUtils.currentYearMonth())
    private val scheduleFilter = MutableStateFlow(ScheduleStatusFilter.ALL)
    private val scheduleSelectedDayEpoch = MutableStateFlow<Long?>(null)
    private val reportMonth = MutableStateFlow(DateUtils.currentYearMonth())
    private val simExtraMonthly = MutableStateFlow(0.0)
    private val simStrategy = MutableStateFlow(PayoffStrategy.AVALANCHE)
    private val exchangeRateState = MutableStateFlow(ExchangeRateState(isLoading = true))
    private val selectedAiFocus = MutableStateFlow(AiAdviceFocus.OVERALL)
    private val aiAdvisorState = MutableStateFlow<AiAdvisorUiState>(AiAdvisorUiState.Idle)
    private val geminiKeyTestState = MutableStateFlow<GeminiKeyTestState>(GeminiKeyTestState.Idle)
    private val selectedStockPortfolioId = MutableStateFlow<Long?>(null)
    private val isRefreshingStockQuotes = MutableStateFlow(false)

    private val entitiesBundleFlow = combine(
        repository.debtsWithInstallments,
        repository.allIncomes,
        repository.allSavingsGoals,
        repository.allPersonalLedger,
        repository.allAnnualExpenses,
    ) { debts, incomes, goals, ledger, annual ->
        Quint(debts, incomes, goals, ledger, annual)
    }

    private val prefsBundleFlow = combine(
        repository.reminderSettings,
        repository.securityPreferences,
        repository.extendedPreferences,
        repository.geminiPreferences,
        repository.personalizationPreferences,
    ) { settings, security, extended, gemini, personalization ->
        Quint(settings, security, extended, gemini, personalization)
    }

    private val coreBundleFlow = combine(
        entitiesBundleFlow,
        repository.allSavingsAssets,
        prefsBundleFlow,
    ) { entities, assets, prefs ->
        CoreDataBundle(
            debts = entities.first,
            incomes = entities.second,
            goals = entities.third,
            ledger = entities.fourth,
            annualExpenses = entities.fifth,
            savingsAssets = assets,
            settings = prefs.first,
            security = prefs.second,
            extended = prefs.third,
            geminiPrefs = prefs.fourth,
            personalization = prefs.fifth,
        )
    }

    private val financeFiltersFlow = combine(
        categoryFilter,
        incomeCategoryFilter,
        ledgerFilter,
        searchQuery,
        selectedTag,
    ) { cat, incCat, lFilter, query, tag ->
        Quint(cat, incCat, lFilter, query, tag)
    }

    private val scheduleAndReportFilters = combine(
        scheduleMonth,
        scheduleFilter,
        scheduleSelectedDayEpoch,
        reportMonth,
    ) { sMonth, sFilter, sDay, rMonth ->
        Quadruple(sMonth, sFilter, sDay, rMonth)
    }

    private val filtersFlow = combine(
        financeFiltersFlow,
        assetGroupFilter,
        scheduleAndReportFilters,
        simExtraMonthly,
        simStrategy,
    ) { fin, assetGrp, sr, extra, strategy ->
        FilterSelection(
            categoryFilter = fin.first,
            incomeCategoryFilter = fin.second,
            assetGroupFilter = assetGrp,
            ledgerFilter = fin.third,
            searchQuery = fin.fourth,
            selectedTag = fin.fifth,
            scheduleMonth = sr.first,
            scheduleFilter = sr.second,
            scheduleSelectedDayEpoch = sr.third,
            reportMonth = sr.fourth,
            simExtraMonthly = extra,
            simStrategy = strategy,
        )
    }

    private val aiStateBundleFlow = combine(
        selectedAiFocus,
        aiAdvisorState,
        geminiKeyTestState,
        repository.aiAnalysisHistory,
    ) { focus, advisor, test, historyEntities ->
        val activeIds = historyEntities.mapTo(HashSet(historyEntities.size)) { it.id }
        aiReportParseCache.keys.retainAll(activeIds)
        val savedItems = historyEntities.mapNotNull { entity ->
            val cached = aiReportParseCache[entity.id]
            val parsed = if (cached != null && cached.first == entity.reportJson) {
                cached.second
            } else {
                AiFinancialReport.fromStorageJson(entity.reportJson).also {
                    aiReportParseCache[entity.id] = entity.reportJson to it
                }
            }
            parsed?.let { report ->
                SavedAiAnalysisItem(
                    id = entity.id,
                    report = report.copy(generatedAtMillis = entity.createdAtMillis),
                )
            }
        }
        Quadruple(focus, advisor, test, savedItems)
    }

    private val vaultAndStockRawFlow = combine(
        repository.allVaultItems,
        repository.allStockPortfolios,
        repository.allStockTransactions,
        repository.allStockQuotes,
    ) { vault, portfolios, txs, quotes ->
        Quadruple(vault, portfolios, txs, quotes)
    }

    private val vaultAndStockBundleFlow = combine(
        vaultAndStockRawFlow,
        selectedStockPortfolioId,
        isRefreshingStockQuotes,
    ) { raw, selectedId, refreshing ->
        VaultAndStockBundle(
            vaultItems = raw.first,
            portfolios = raw.second,
            transactions = raw.third,
            quotes = raw.fourth,
            selectedPortfolioId = selectedId,
            isRefreshingQuotes = refreshing,
        )
    }

    val uiState: StateFlow<VadePlanUiState> = combine(
        coreBundleFlow,
        exchangeRateState,
        filtersFlow,
        aiStateBundleFlow,
        vaultAndStockBundleFlow,
    ) { bundle, fxState, filters, aiQuad, vsBundle ->
        buildUiState(
            bundle = bundle,
            fxState = fxState,
            filters = filters,
            aiFocus = aiQuad.first,
            aiState = aiQuad.second,
            keyTestState = aiQuad.third,
            aiHistory = aiQuad.fourth,
            vaultAndStock = vsBundle,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = VadePlanUiState(isLoading = true),
    )

    init {
        viewModelScope.launch {
            val currentSettings = repository.getReminderSettingsOnce()
            val extended = repository.getExtendedPreferencesOnce()
            val personalization = repository.getPersonalizationOnce()
            simStrategy.value = personalization.defaultSimulatorStrategy
            ReminderScheduler.scheduleDailyCheck(appContext, currentSettings)
            ReminderScheduler.scheduleWeeklyDigest(
                appContext,
                currentSettings.enabled && extended.weeklyDigestEnabled && personalization.notificationChannels.weeklyDigestEnabled,
            )
            if (personalization.billingCycleMode == BillingCycleMode.PAYDAY_CYCLE) {
                val firstSalaryDay = uiState.value.incomes
                    .firstOrNull {
                        it.isActive &&
                            it.category == IncomeCategory.SALARY &&
                            it.frequency == IncomeFrequency.MONTHLY_RECURRING
                    }
                    ?.let { DateUtils.toDateParts(it.dateEpochDay).day }
                val payday = extended.customPaydayOfMonth ?: firstSalaryDay ?: 15
                reportMonth.value = DateUtils.currentBillingYearMonth(
                    todayEpochDay = DateUtils.todayEpochDay(),
                    mode = BillingCycleMode.PAYDAY_CYCLE,
                    paydayOfMonth = payday,
                )
            }
        }
        viewModelScope.launch {
            repository.migrateOrRepairStoredApiKey()
            val personalization = repository.getPersonalizationOnce()
            val latestRoom = repository.getRecentAiAnalysesOnce(limit = 1).firstOrNull()
            val roomReport = latestRoom?.let { entity ->
                AiFinancialReport.fromStorageJson(entity.reportJson)?.copy(
                    generatedAtMillis = entity.createdAtMillis,
                )
            }
            if (roomReport != null) {
                selectedAiFocus.value = roomReport.focus
                aiAdvisorState.value = AiAdvisorUiState.Ready(roomReport)
            } else {
                val cachedGemini = repository.getGeminiPreferencesOnce()
                if (cachedGemini.cachedReportJson.isNotBlank()) {
                    val parsed = AiFinancialReport.fromStorageJson(cachedGemini.cachedReportJson)
                    if (parsed != null) {
                        repository.saveAiAnalysisHistory(parsed)
                        selectedAiFocus.value = parsed.focus
                        aiAdvisorState.value = AiAdvisorUiState.Ready(parsed)
                    } else {
                        repository.clearCachedGeminiReport()
                        selectedAiFocus.value = personalization.defaultAiFocus
                    }
                } else {
                    selectedAiFocus.value = personalization.defaultAiFocus
                }
            }
        }
        viewModelScope.launch {
            val cached = repository.getCachedExchangeRatesOnce()
            if (cached != null) {
                exchangeRateState.value = ExchangeRateState(
                    usdToTry = cached.usdToTry,
                    eurToTry = cached.eurToTry,
                    goldGramTry = cached.goldGramTry,
                    silverGramTry = cached.silverGramTry,
                    platinumGramTry = cached.platinumGramTry,
                    rateDateLabel = cached.rateDateLabel,
                    sourceLabel = cached.sourceLabel,
                    goldSourceLabel = cached.goldSourceLabel,
                    isLoading = true,
                    isFromCache = true,
                )
            }
            refreshExchangeRates()
        }
    }

    fun selectCategoryFilter(category: DebtCategory?) {
        categoryFilter.value = category
    }

    fun selectIncomeCategoryFilter(category: IncomeCategory?) {
        incomeCategoryFilter.value = category
    }

    fun selectAssetGroupFilter(group: SavingsAssetGroup?) {
        assetGroupFilter.value = group
    }

    fun selectLedgerFilter(filter: LedgerFilter) {
        ledgerFilter.value = filter
    }

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun selectTag(tag: String?) {
        selectedTag.value = if (selectedTag.value == tag) null else tag
    }

    fun shiftScheduleMonth(delta: Int) {
        scheduleMonth.value = scheduleMonth.value.plusMonths(delta)
        scheduleSelectedDayEpoch.value = null
    }

    fun setScheduleMonth(ym: YearMonthKey) {
        scheduleMonth.value = ym
        scheduleSelectedDayEpoch.value = null
    }

    fun selectScheduleFilter(filter: ScheduleStatusFilter) {
        scheduleFilter.value = filter
    }

    fun toggleScheduleSelectedDay(epochDay: Long?) {
        scheduleSelectedDayEpoch.value =
            if (scheduleSelectedDayEpoch.value == epochDay) null else epochDay
    }

    fun shiftReportMonth(delta: Int) {
        reportMonth.value = reportMonth.value.plusMonths(delta)
    }

    fun setReportMonth(ym: YearMonthKey) {
        reportMonth.value = ym
    }

    fun setSimulatorExtraPayment(extra: Double) {
        simExtraMonthly.value = extra.coerceAtLeast(0.0)
    }

    fun setSimulatorStrategy(strategy: PayoffStrategy) {
        simStrategy.value = strategy
    }

    fun refreshExchangeRates() {
        viewModelScope.launch {
            val prev = exchangeRateState.value
            exchangeRateState.value = prev.copy(isLoading = true, errorMessage = null)
            val result = repository.fetchAndCacheExchangeRates()
            result.fold(
                onSuccess = { live ->
                    exchangeRateState.value = ExchangeRateState(
                        usdToTry = live.usdToTry,
                        eurToTry = live.eurToTry,
                        goldGramTry = live.goldGramTry,
                        silverGramTry = live.silverGramTry,
                        platinumGramTry = live.platinumGramTry,
                        rateDateLabel = live.rateDateLabel,
                        sourceLabel = live.sourceLabel,
                        goldSourceLabel = live.goldSourceLabel,
                        isLoading = false,
                        isFromCache = false,
                        errorMessage = null,
                    )
                },
                onFailure = {
                    val fallback = repository.getCachedExchangeRatesOnce()
                    if (fallback != null) {
                        exchangeRateState.value = ExchangeRateState(
                            usdToTry = fallback.usdToTry,
                            eurToTry = fallback.eurToTry,
                            goldGramTry = fallback.goldGramTry,
                            silverGramTry = fallback.silverGramTry,
                            platinumGramTry = fallback.platinumGramTry,
                            rateDateLabel = fallback.rateDateLabel,
                            sourceLabel = fallback.sourceLabel,
                            goldSourceLabel = fallback.goldSourceLabel,
                            isLoading = false,
                            isFromCache = true,
                            errorMessage = "Canlı kur alınamadı, son kayıtlı kur gösteriliyor.",
                        )
                    } else {
                        exchangeRateState.value = ExchangeRateState(
                            isLoading = false,
                            isFromCache = false,
                            errorMessage = "Kur bilgisi alınamadı. İnternet bağlantınızı kontrol edip tekrar deneyin.",
                        )
                    }
                },
            )
        }
    }

    fun addDebt(
        title: String,
        institution: String,
        category: DebtCategory,
        planType: PlanType,
        amountValue: Double,
        amountInputMode: AmountInputMode,
        installmentCount: Int,
        firstDueDateEpochDay: Long,
        reminderDaysBefore: Int,
        tags: List<String>,
        notes: String,
        renewalCategory: AnnualExpenseCategory? = null,
        renewalDateEpochDay: Long? = null,
        renewalWarningDaysBefore: Int = 0,
        principalAmount: Double = 0.0,
        monthlyInterestRate: Double = 0.0,
        includeKkdfBsmv: Boolean = InterestCalculator.defaultIncludeKkdfBsmv(category),
        originalTermMonths: Int = 0,
        priorPaidInstallments: Int = 0,
        creditCardStatementMode: CreditCardStatementMode = CreditCardStatementMode.PENDING_STATEMENT,
        isAutoPay: Boolean = false,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.createDebtWithSchedule(
                title = title,
                institution = institution,
                category = category,
                planType = planType,
                amountValue = amountValue,
                amountInputMode = amountInputMode,
                installmentCount = installmentCount,
                firstDueDateEpochDay = firstDueDateEpochDay,
                reminderDaysBefore = reminderDaysBefore,
                isAutoPay = isAutoPay,
                tags = tags,
                notes = notes,
                renewalCategory = renewalCategory,
                renewalDateEpochDay = renewalDateEpochDay,
                renewalWarningDaysBefore = renewalWarningDaysBefore,
                principalAmount = principalAmount,
                monthlyInterestRate = monthlyInterestRate,
                includeKkdfBsmv = includeKkdfBsmv,
                originalTermMonths = originalTermMonths,
                priorPaidInstallments = priorPaidInstallments,
                creditCardStatementMode = creditCardStatementMode,
            )
            val createdAmount = when (amountInputMode) {
                AmountInputMode.PER_INSTALLMENT -> amountValue * installmentCount.coerceAtLeast(1)
                AmountInputMode.PRINCIPAL_WITH_INTEREST -> principalAmount.takeIf { it > 0.0 } ?: amountValue
                AmountInputMode.TOTAL_DEBT -> amountValue
            }.coerceAtLeast(0.0)
            _feedbackEvents.tryEmit(
                FinancialFeedbackEvent.DebtCreated(
                    title = title.trim().ifBlank { "Yeni Borç" },
                    amountTry = createdAmount,
                )
            )
            val settings = repository.getReminderSettingsOnce()
            ReminderScheduler.scheduleDailyCheck(appContext, settings)
            VadePlanWidgetProvider.requestUpdate(appContext)
            onComplete()
        }
    }

    fun updateDebtRenewal(
        debtId: Long,
        renewalCategory: AnnualExpenseCategory?,
        renewalDateEpochDay: Long?,
        renewalWarningDaysBefore: Int,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.updateDebtRenewal(
                debtId = debtId,
                renewalCategory = renewalCategory,
                renewalDateEpochDay = renewalDateEpochDay,
                renewalWarningDaysBefore = renewalWarningDaysBefore,
            )
            onComplete()
        }
    }

    fun updateDebtInterest(
        debtId: Long,
        principalAmount: Double,
        monthlyInterestRate: Double,
        includeKkdfBsmv: Boolean,
        originalTermMonths: Int,
        priorPaidInstallments: Int,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.updateDebtInterest(
                debtId = debtId,
                principalAmount = principalAmount,
                monthlyInterestRate = monthlyInterestRate,
                includeKkdfBsmv = includeKkdfBsmv,
                originalTermMonths = originalTermMonths,
                priorPaidInstallments = priorPaidInstallments,
            )
            onComplete()
        }
    }

    fun updateDebtWithSchedule(
        debtId: Long,
        request: DebtEditRequest,
        onComplete: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            val previousDebt = uiState.value.debts.firstOrNull { it.debt.id == debtId }
            val previousRemaining = previousDebt?.remainingTotal ?: 0.0
            val ok = repository.updateDebtWithSchedule(debtId, request)
            if (ok) {
                if (request.restructureMode != com.example.data.ScheduleRestructureMode.METADATA_ONLY) {
                    val estimatedNewRemaining = when (request.amountInputMode) {
                        AmountInputMode.PER_INSTALLMENT ->
                            request.scheduleAmountValue * request.scheduleInstallmentCount.coerceAtLeast(1)
                        AmountInputMode.PRINCIPAL_WITH_INTEREST ->
                            request.principalAmount.takeIf { it > 0.0 } ?: request.scheduleAmountValue
                        AmountInputMode.TOTAL_DEBT -> request.scheduleAmountValue
                    }
                    val delta = estimatedNewRemaining - previousRemaining
                    if (delta > 0.5) {
                        _feedbackEvents.tryEmit(
                            FinancialFeedbackEvent.DebtIncreased(
                                title = request.title.trim().ifBlank { previousDebt?.debt?.title ?: "Borç" },
                                deltaTry = delta,
                            )
                        )
                    }
                }
                val settings = repository.getReminderSettingsOnce()
                ReminderScheduler.scheduleDailyCheck(appContext, settings)
                VadePlanWidgetProvider.requestUpdate(appContext)
            }
            onComplete(ok)
        }
    }

    // Savings Assets Actions (Gold, Silver, Platinum, Jewelry, FX & Cash)
    fun addSavingsAsset(
        title: String,
        assetType: SavingsAssetType,
        quantity: Double,
        purchaseUnitPriceTry: Double?,
        customUnitPriceTry: Double?,
        locationOrCustody: String,
        notes: String,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.addSavingsAsset(
                title = title,
                assetType = assetType,
                quantity = quantity,
                purchaseUnitPriceTry = purchaseUnitPriceTry,
                customUnitPriceTry = customUnitPriceTry,
                locationOrCustody = locationOrCustody,
                notes = notes,
            )
            onComplete()
        }
    }

    fun updateSavingsAsset(
        existing: SavingsAssetEntity,
        title: String,
        assetType: SavingsAssetType,
        quantity: Double,
        purchaseUnitPriceTry: Double?,
        customUnitPriceTry: Double?,
        locationOrCustody: String,
        notes: String,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.updateSavingsAsset(
                existing = existing,
                title = title,
                assetType = assetType,
                quantity = quantity,
                purchaseUnitPriceTry = purchaseUnitPriceTry,
                customUnitPriceTry = customUnitPriceTry,
                locationOrCustody = locationOrCustody,
                notes = notes,
            )
            onComplete()
        }
    }

    fun deleteSavingsAsset(assetId: Long) {
        viewModelScope.launch {
            repository.deleteSavingsAsset(assetId)
        }
    }

    // Gemini Personal Financial Advisor Actions
    fun saveGeminiApiKey(apiKey: String) {
        viewModelScope.launch {
            repository.saveGeminiApiKey(apiKey)
            geminiKeyTestState.value = GeminiKeyTestState.Idle
        }
    }

    fun saveGeminiModel(modelName: String) {
        viewModelScope.launch {
            repository.saveGeminiModel(modelName)
        }
    }

    fun saveGeminiUserProfile(profileNote: String, riskProfile: GeminiRiskProfile) {
        viewModelScope.launch {
            repository.saveGeminiUserProfile(profileNote, riskProfile)
        }
    }

    fun testGeminiConnection(apiKey: String) {
        viewModelScope.launch {
            val clean = apiKey.trim()
            if (clean.isBlank()) {
                geminiKeyTestState.value = GeminiKeyTestState.Failure("Lütfen önce Gemini API anahtarınızı girin.")
                return@launch
            }
            geminiKeyTestState.value = GeminiKeyTestState.Testing
            val res = geminiService.testConnectionAndListModels(clean)
            res.fold(
                onSuccess = { testResult ->
                    repository.saveGeminiApiKey(clean)
                    repository.saveGeminiAvailableModels(testResult.availableModels)
                    val currentModel = repository.getGeminiPreferencesOnce().modelName
                    if (currentModel !in testResult.availableModels) {
                        repository.saveGeminiModel(testResult.recommendedModel)
                    }
                    geminiKeyTestState.value = GeminiKeyTestState.Success(
                        models = testResult.availableModels,
                        recommendedModel = testResult.recommendedModel,
                    )
                },
                onFailure = { err ->
                    geminiKeyTestState.value = GeminiKeyTestState.Failure(
                        err.message ?: "Gemini bağlantısı doğrulanamadı."
                    )
                },
            )
        }
    }

    fun selectAiFocus(focus: AiAdviceFocus) {
        selectedAiFocus.value = focus
    }

    fun generateAiFinancialAnalysis(focusOverride: AiAdviceFocus? = null) {
        val targetFocus = focusOverride ?: selectedAiFocus.value
        selectedAiFocus.value = targetFocus
        val previousReport = when (val cur = aiAdvisorState.value) {
            is AiAdvisorUiState.Ready -> cur.report
            is AiAdvisorUiState.Loading -> cur.previousReport
            is AiAdvisorUiState.Error -> cur.previousReport
            else -> null
        }

        viewModelScope.launch {
            val prefs = repository.getGeminiPreferencesOnce()
            if (!prefs.hasApiKey) {
                aiAdvisorState.value = AiAdvisorUiState.Error(
                    message = "Önce Ayarlar ekranından kendi Gemini API anahtarınızı ekleyin.",
                    previousReport = previousReport,
                )
                return@launch
            }
            aiAdvisorState.value = AiAdvisorUiState.Loading(
                statusMessage = "${prefs.modelName} analiz hazırlıyor...",
                previousReport = previousReport,
            )
            val snapshot = buildFinancialSnapshotForAi(uiState.value)
            val userProfileCtx = buildUserProfileContextForAi(prefs)
            val recentAnalyses = repository.getRecentAiAnalysesOnce(limit = 3)
            val pastContext = buildPastAnalysesContextForAi(recentAnalyses)
            val result = geminiService.generateFinancialAdvice(
                apiKey = prefs.apiKey,
                preferredModel = prefs.modelName,
                focus = targetFocus,
                financialSnapshotText = snapshot,
                userProfileContext = userProfileCtx,
                pastAnalysesContext = pastContext,
                knownModels = prefs.availableModels,
                responseTone = uiState.value.personalization.aiResponseTone,
                onStatusUpdate = { status ->
                    aiAdvisorState.value = AiAdvisorUiState.Loading(
                        statusMessage = status,
                        previousReport = previousReport,
                    )
                },
            )
            result.fold(
                onSuccess = { report ->
                    if (report.primaryModelWasNotFound && report.modelUsed.isNotBlank() && report.modelUsed != prefs.modelName) {
                        repository.saveGeminiModel(report.modelUsed)
                    }
                    repository.saveAiAnalysisHistory(report)
                    repository.saveCachedGeminiReport(
                        rawJson = report.toStorageJson(),
                        focusKey = report.focus.key,
                        timestampMillis = report.generatedAtMillis,
                    )
                    aiAdvisorState.value = AiAdvisorUiState.Ready(report)
                },
                onFailure = { err ->
                    aiAdvisorState.value = AiAdvisorUiState.Error(
                        message = err.message ?: "Gemini analizi alınamadı.",
                        previousReport = previousReport,
                    )
                },
            )
        }
    }

    fun deleteAiAnalysisHistory(entryId: Long) {
        viewModelScope.launch {
            repository.deleteAiAnalysisHistory(entryId)
        }
    }

    private fun buildPastAnalysesContextForAi(entries: List<AiAnalysisHistoryEntity>): String {
        val validReports = entries.mapNotNull { entity ->
            AiFinancialReport.fromStorageJson(entity.reportJson)?.let { report ->
                entity.createdAtMillis to report
            }
        }
        if (validReports.isEmpty()) return ""
        val formatter = java.text.SimpleDateFormat("dd MMM yyyy HH:mm", java.util.Locale.forLanguageTag("tr-TR"))
        return buildString {
            validReports.forEachIndexed { idx, (timestamp, rep) ->
                val dateLabel = formatter.format(java.util.Date(timestamp))
                appendLine("${idx + 1}) [$dateLabel | ${rep.focus.titleTr} | Risk: ${rep.riskLevel}] ${rep.headline}")
                if (rep.executiveSummary.isNotBlank()) {
                    appendLine("   Özet: ${rep.executiveSummary.take(260)}")
                }
                val topActions = rep.priorityActions.take(2).joinToString("; ") { it.title }
                if (topActions.isNotBlank()) {
                    appendLine("   Önerilen Adımlar: $topActions")
                }
            }
        }.trim()
    }

    private fun buildUserProfileContextForAi(prefs: GeminiPreferences): String = buildString {
        appendLine("Risk ve Strateji Tercihi: ${prefs.riskProfile.titleTr} (${prefs.riskProfile.subtitleTr})")
        if (prefs.userProfileNote.isNotBlank()) {
            appendLine("Kullanıcının Kişisel Finansal Notu / Hedefleri: ${prefs.userProfileNote}")
        }
    }.trim()

    private fun buildFinancialSnapshotForAi(state: VadePlanUiState): String =
        buildFinancialSnapshot(state)

    fun toggleInstallmentPaid(
        installmentId: Long,
        markPaid: Boolean,
        onOutcome: (InstallmentToggleOutcome) -> Unit = {},
    ) {
        viewModelScope.launch {
            val matchedDebt = uiState.value.debts.firstOrNull { dwi ->
                dwi.installments.any { it.id == installmentId }
            }
            val matchedInst = matchedDebt?.installments?.firstOrNull { it.id == installmentId }
            val outcome = repository.toggleInstallmentPaid(
                installmentId = installmentId,
                markPaid = markPaid,
                currentRates = exchangeRateState.value,
            )
            if (markPaid) {
                if (outcome.transition == com.example.data.repository.ArchiveTransition.AUTO_ARCHIVED) {
                    val remainingOtherActive = uiState.value.activeDebts.count {
                        it.debt.id != matchedDebt?.debt?.id && it.debt.category != DebtCategory.SUBSCRIPTION_BILL
                    }
                    _feedbackEvents.tryEmit(
                        FinancialFeedbackEvent.DebtPaidOff(
                            debtTitle = outcome.debtTitle.ifBlank { matchedDebt?.debt?.title ?: "Borç" },
                            allDebtsCleared = remainingOtherActive == 0,
                        )
                    )
                } else if (matchedInst != null && matchedInst.amount > 0.0) {
                    _feedbackEvents.tryEmit(
                        FinancialFeedbackEvent.PaymentMade(
                            title = outcome.debtTitle.ifBlank { matchedDebt?.debt?.title ?: "Ödeme" },
                            amountTry = matchedInst.amount,
                        )
                    )
                }
            }
            VadePlanWidgetProvider.requestUpdate(appContext)
            onOutcome(outcome)
        }
    }

    fun updateInstallment(
        installmentId: Long,
        newAmount: Double,
        newDueDateEpochDay: Long,
        markPaid: Boolean = false,
        onOutcome: (InstallmentToggleOutcome) -> Unit = {},
    ) {
        viewModelScope.launch {
            val matchedDebt = uiState.value.debts.firstOrNull { dwi ->
                dwi.installments.any { it.id == installmentId }
            }
            val matchedInst = matchedDebt?.installments?.firstOrNull { it.id == installmentId }
            val prevAmount = matchedInst?.amount ?: 0.0
            val wasPaid = matchedInst?.isPaid == true
            val outcome = repository.updateInstallment(
                installmentId = installmentId,
                newAmount = newAmount,
                newDueDateEpochDay = newDueDateEpochDay,
                markPaid = markPaid,
                currentRates = exchangeRateState.value,
            )
            when {
                markPaid && outcome.transition == com.example.data.repository.ArchiveTransition.AUTO_ARCHIVED -> {
                    val remainingOtherActive = uiState.value.activeDebts.count {
                        it.debt.id != matchedDebt?.debt?.id && it.debt.category != DebtCategory.SUBSCRIPTION_BILL
                    }
                    _feedbackEvents.tryEmit(
                        FinancialFeedbackEvent.DebtPaidOff(
                            debtTitle = outcome.debtTitle.ifBlank { matchedDebt?.debt?.title ?: "Borç" },
                            allDebtsCleared = remainingOtherActive == 0,
                        )
                    )
                }
                markPaid && newAmount > 0.0 -> {
                    _feedbackEvents.tryEmit(
                        FinancialFeedbackEvent.PaymentMade(
                            title = outcome.debtTitle.ifBlank { matchedDebt?.debt?.title ?: "Ödeme" },
                            amountTry = newAmount,
                        )
                    )
                }
                !wasPaid && newAmount > prevAmount + 0.5 -> {
                    _feedbackEvents.tryEmit(
                        FinancialFeedbackEvent.DebtIncreased(
                            title = matchedDebt?.debt?.title ?: "Taksit",
                            deltaTry = newAmount - prevAmount,
                        )
                    )
                }
            }
            VadePlanWidgetProvider.requestUpdate(appContext)
            onOutcome(outcome)
        }
    }

    fun updateDebtArchiveRates(
        debtId: Long,
        archivedAtEpochDay: Long?,
        usdRate: Double?,
        eurRate: Double?,
        goldGramRate: Double?,
        goldQuarterRate: Double?,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.updateDebtArchiveRates(
                debtId = debtId,
                archivedAtEpochDay = archivedAtEpochDay,
                usdRate = usdRate,
                eurRate = eurRate,
                goldGramRate = goldGramRate,
                goldQuarterRate = goldQuarterRate,
            )
            onComplete()
        }
    }

    fun setDebtArchived(
        debtId: Long,
        archived: Boolean,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            val targetTitle = uiState.value.debts.firstOrNull { it.debt.id == debtId }?.debt?.title.orEmpty()
            repository.setDebtArchived(
                debtId = debtId,
                archived = archived,
                currentRates = exchangeRateState.value,
            )
            if (archived) {
                val remainingOtherActive = uiState.value.activeDebts.count {
                    it.debt.id != debtId && it.debt.category != DebtCategory.SUBSCRIPTION_BILL
                }
                _feedbackEvents.tryEmit(
                    FinancialFeedbackEvent.DebtPaidOff(
                        debtTitle = targetTitle.ifBlank { "Borç" },
                        allDebtsCleared = remainingOtherActive == 0,
                    )
                )
            }
            VadePlanWidgetProvider.requestUpdate(appContext)
            onComplete()
        }
    }

    fun addNextRecurringCycle(
        debtId: Long,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.addNextRecurringCycle(debtId)
            VadePlanWidgetProvider.requestUpdate(appContext)
            onComplete()
        }
    }

    fun snoozeInstallmentByDays(
        installmentId: Long,
        days: Int = 1,
        onDone: (previousDueEpochDay: Long?) -> Unit = {},
    ) {
        viewModelScope.launch {
            val prevDue = uiState.value.debts.asSequence()
                .flatMap { it.installments.asSequence() }
                .firstOrNull { it.id == installmentId }
                ?.dueDateEpochDay
            val ok = repository.snoozeInstallmentByDays(installmentId, days.toLong())
            if (ok) {
                VadePlanWidgetProvider.requestUpdate(appContext)
                onDone(prevDue)
            } else {
                onDone(null)
            }
        }
    }

    fun restoreInstallmentDueDate(
        installmentId: Long,
        dueDateEpochDay: Long,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            if (repository.restoreInstallmentDueDate(installmentId, dueDateEpochDay)) {
                VadePlanWidgetProvider.requestUpdate(appContext)
            }
            onComplete()
        }
    }

    fun applySmartQuickAdd(
        entry: SmartParsedEntry,
        onComplete: (String) -> Unit = {},
    ) {
        viewModelScope.launch {
            when (entry.kind) {
                SmartEntryKind.DEBT -> {
                    val amountMode = if (entry.planType == PlanType.INSTALLMENT && entry.monthlyInterestRate > 0.0) {
                        AmountInputMode.PRINCIPAL_WITH_INTEREST
                    } else {
                        AmountInputMode.TOTAL_DEBT
                    }
                    repository.createDebtWithSchedule(
                        title = entry.title.trim().ifBlank { "Yeni Borç" },
                        institution = entry.institution.trim(),
                        category = entry.debtCategory,
                        planType = entry.planType,
                        amountValue = entry.amount,
                        amountInputMode = amountMode,
                        installmentCount = entry.installmentCount.coerceAtLeast(1),
                        firstDueDateEpochDay = entry.dueDateEpochDay,
                        reminderDaysBefore = uiState.value.reminderSettings.defaultDaysBefore,
                        isAutoPay = false,
                        tags = emptyList(),
                        notes = "Hızlı Yaz ile eklendi",
                        principalAmount = if (entry.monthlyInterestRate > 0.0) entry.amount else 0.0,
                        monthlyInterestRate = entry.monthlyInterestRate,
                        includeKkdfBsmv = entry.includeKkdfBsmv,
                        originalTermMonths = if (entry.planType == PlanType.INSTALLMENT) entry.installmentCount.coerceAtLeast(1) else 0,
                        priorPaidInstallments = 0,
                        creditCardStatementMode = CreditCardStatementMode.CURRENT_KNOWN,
                    )
                    _feedbackEvents.tryEmit(
                        FinancialFeedbackEvent.DebtCreated(
                            title = entry.title.trim().ifBlank { "Yeni Borç" },
                            amountTry = entry.amount,
                        )
                    )
                    val settings = repository.getReminderSettingsOnce()
                    ReminderScheduler.scheduleDailyCheck(appContext, settings)
                    VadePlanWidgetProvider.requestUpdate(appContext)
                    onComplete("\"${entry.title}\" eklendi!")
                }
                SmartEntryKind.INCOME -> {
                    repository.addIncome(
                        title = entry.title.trim().ifBlank { "Gelir" },
                        source = entry.institution.trim(),
                        category = entry.incomeCategory,
                        frequency = entry.incomeFrequency,
                        amount = entry.amount,
                        dateEpochDay = entry.dueDateEpochDay,
                        notes = "Hızlı Yaz ile eklendi",
                    )
                    onComplete("\"${entry.title}\" geliri eklendi!")
                }
                SmartEntryKind.PERSONAL_LEDGER -> {
                    val person = entry.personName.trim().ifBlank { entry.title.trim().ifBlank { "Kişi" } }
                    repository.addPersonalLedger(
                        personName = person,
                        direction = entry.ledgerDirection,
                        amount = entry.amount,
                        currency = LedgerCurrency.TRY,
                        dueDateEpochDay = entry.dueDateEpochDay,
                        notes = "Hızlı Yaz ile eklendi",
                    )
                    onComplete("\"$person\" kaydı eklendi!")
                }
            }
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            repository.setOnboardingCompleted(true)
        }
    }

    fun replayOnboarding() {
        viewModelScope.launch {
            repository.setOnboardingCompleted(false)
        }
    }

    fun loadDemoPortfolio(onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.seedDemoPortfolio()
            repository.setOnboardingCompleted(true)
            VadePlanWidgetProvider.requestUpdate(appContext)
            onComplete()
        }
    }

    fun clearDemoPortfolio(onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.clearDemoPortfolio()
            VadePlanWidgetProvider.requestUpdate(appContext)
            onComplete()
        }
    }

    fun generateMonthlyPdfBytes(report: MonthlyReportData): ByteArray {
        val state = uiState.value
        val today = DateUtils.todayEpochDay()
        val dtiPct = if (report.totalIncome > 0.0) {
            ((report.totalPlanned / report.totalIncome) * 100.0).toInt().coerceIn(0, 999)
        } else {
            0
        }
        val categoryRows = report.categoryBreakdown.map { item ->
            Triple(item.category.titleTr, item.totalAmount, item.shareFraction)
        }
        val activeDebtRows = state.activeDebts.take(25).map { dwi ->
            Triple(
                dwi.debt.title,
                dwi.debt.institution.ifBlank { dwi.debt.category.titleTr },
                dwi.remainingTotal,
            )
        }
        val upcomingRows = (state.overdueItems + state.upcomingItems).take(20).map { item ->
            Triple(
                item.debt.title,
                DateUtils.formatDateShort(item.installment.dueDateEpochDay),
                item.installment.amount,
            )
        }
        return MonthlyPdfReportGenerator.generatePdfBytes(
            PdfReportInput(
                monthTitleTr = DateUtils.formatMonthYear(report.yearMonth),
                billingPeriodLabelTr = report.periodRange.labelTr,
                generatedDateTr = DateUtils.formatDateShort(today),
                netWorthTry = state.netWorthTry,
                totalAssetsTry = state.totalCombinedNetAssetsTry,
                totalActiveDebtTry = state.totalActiveRemainingBalance,
                monthIncomeTry = report.totalIncome,
                monthPlannedDebtTry = report.totalPlanned,
                monthPaidTry = report.totalPaid,
                monthRemainingTry = report.totalRemaining,
                healthScore = state.financialHealth.score,
                healthGradeTr = state.financialHealth.gradeLabelTr,
                dtiPercent = dtiPct,
                categoryRows = categoryRows,
                activeDebtRows = activeDebtRows,
                upcomingRows = upcomingRows,
                privacyMode = state.securityPreferences.privacyModeEnabled,
                appName = state.personalization.effectiveAppName,
            )
        )
    }

    fun deleteDebt(debtId: Long) {
        viewModelScope.launch {
            repository.deleteDebt(debtId)
            VadePlanWidgetProvider.requestUpdate(appContext)
        }
    }

    fun addIncome(
        title: String,
        source: String,
        category: IncomeCategory,
        frequency: IncomeFrequency,
        amount: Double,
        dateEpochDay: Long,
        notes: String,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.addIncome(
                title = title,
                source = source,
                category = category,
                frequency = frequency,
                amount = amount,
                dateEpochDay = dateEpochDay,
                notes = notes,
            )
            onComplete()
        }
    }

    fun updateIncome(
        existing: IncomeEntity,
        title: String,
        source: String,
        category: IncomeCategory,
        frequency: IncomeFrequency,
        amount: Double,
        dateEpochDay: Long,
        notes: String,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.updateIncome(
                existing = existing,
                title = title,
                source = source,
                category = category,
                frequency = frequency,
                amount = amount,
                dateEpochDay = dateEpochDay,
                notes = notes,
            )
            onComplete()
        }
    }

    fun setIncomeActive(incomeId: Long, isActive: Boolean) {
        viewModelScope.launch {
            repository.setIncomeActive(incomeId, isActive)
        }
    }

    fun deleteIncome(incomeId: Long) {
        viewModelScope.launch {
            repository.deleteIncome(incomeId)
        }
    }

    fun addSavingsGoal(
        title: String,
        currency: GoalCurrency,
        targetAmount: Double,
        currentAmount: Double,
        targetDateEpochDay: Long?,
        notes: String,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.addSavingsGoal(
                title = title,
                currency = currency,
                targetAmount = targetAmount,
                currentAmount = currentAmount,
                targetDateEpochDay = targetDateEpochDay,
                notes = notes,
            )
            onComplete()
        }
    }

    fun updateSavingsGoal(
        existing: SavingsGoalEntity,
        title: String,
        currency: GoalCurrency,
        targetAmount: Double,
        currentAmount: Double,
        targetDateEpochDay: Long?,
        notes: String,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.updateSavingsGoal(
                existing = existing,
                title = title,
                currency = currency,
                targetAmount = targetAmount,
                currentAmount = currentAmount,
                targetDateEpochDay = targetDateEpochDay,
                notes = notes,
            )
            onComplete()
        }
    }

    fun addContributionToGoal(goal: SavingsGoalEntity, delta: Double) {
        viewModelScope.launch {
            repository.addContributionToGoal(goal, delta)
        }
    }

    fun deleteSavingsGoal(goalId: Long) {
        viewModelScope.launch {
            repository.deleteSavingsGoal(goalId)
        }
    }

    // Personal Ledger Actions
    fun addPersonalLedger(
        personName: String,
        direction: LedgerDirection,
        currency: LedgerCurrency,
        amount: Double,
        dueDateEpochDay: Long?,
        notes: String,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.addPersonalLedger(
                personName = personName,
                direction = direction,
                currency = currency,
                amount = amount,
                dueDateEpochDay = dueDateEpochDay,
                notes = notes,
            )
            onComplete()
        }
    }

    fun updatePersonalLedger(
        existing: PersonalLedgerEntity,
        personName: String,
        direction: LedgerDirection,
        currency: LedgerCurrency,
        amount: Double,
        dueDateEpochDay: Long?,
        notes: String,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.updatePersonalLedger(
                existing = existing,
                personName = personName,
                direction = direction,
                currency = currency,
                amount = amount,
                dueDateEpochDay = dueDateEpochDay,
                notes = notes,
            )
            onComplete()
        }
    }

    fun togglePersonalLedgerSettled(entryId: Long, settled: Boolean) {
        viewModelScope.launch {
            repository.setPersonalLedgerSettled(entryId, settled)
        }
    }

    fun deletePersonalLedger(entryId: Long) {
        viewModelScope.launch {
            repository.deletePersonalLedger(entryId)
        }
    }

    fun buildPersonalLedgerShareMessage(entry: PersonalLedgerEntity): String {
        val amountLabel = FinanceAnalyticsEngine.formatLedgerNativeAmount(entry.amount, entry.currency)
        val tryEq = FinanceAnalyticsEngine.convertLedgerToTry(
            entry = entry,
            fx = uiState.value.exchangeRateState,
        )
        val trySuffix = if (entry.currency != LedgerCurrency.TRY && tryEq != null) {
            " (yaklaşık ${DateUtils.formatCurrency(tryEq, false)})"
        } else {
            ""
        }
        val dueSuffix = entry.dueDateEpochDay?.let {
            " Planlanan tarih: ${DateUtils.formatDateShort(it)}."
        }.orEmpty()

        return if (entry.direction == LedgerDirection.RECEIVABLE) {
            "Merhaba ${entry.personName}, $amountLabel$trySuffix tutarındaki ödemeyi müsait olduğunda hatırlatmak istedim.$dueSuffix Teşekkürler!"
        } else {
            "Merhaba ${entry.personName}, sana olan $amountLabel$trySuffix borcumu notlarımda takip ediyorum.$dueSuffix En kısa sürede ileteceğim."
        }
    }

    // Annual / Periodic Sinking Fund Expenses Actions
    fun addAnnualExpense(
        title: String,
        category: AnnualExpenseCategory,
        recurrence: AnnualRecurrence,
        amount: Double,
        nextDueDateEpochDay: Long,
        warningDaysBefore: Int,
        tags: List<String>,
        notes: String,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.addAnnualExpense(
                title = title,
                category = category,
                recurrence = recurrence,
                amount = amount,
                nextDueDateEpochDay = nextDueDateEpochDay,
                warningDaysBefore = warningDaysBefore,
                tags = tags,
                notes = notes,
            )
            onComplete()
        }
    }

    fun updateAnnualExpense(
        existing: AnnualExpenseEntity,
        title: String,
        category: AnnualExpenseCategory,
        recurrence: AnnualRecurrence,
        amount: Double,
        nextDueDateEpochDay: Long,
        warningDaysBefore: Int,
        tags: List<String>,
        notes: String,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.updateAnnualExpense(
                existing = existing,
                title = title,
                category = category,
                recurrence = recurrence,
                amount = amount,
                nextDueDateEpochDay = nextDueDateEpochDay,
                warningDaysBefore = warningDaysBefore,
                tags = tags,
                notes = notes,
            )
            onComplete()
        }
    }

    fun markAnnualExpensePaid(
        expense: AnnualExpenseEntity,
        onAdvanced: (previousDue: Long, nextDue: Long) -> Unit = { _, _ -> },
    ) {
        viewModelScope.launch {
            val prev = expense.nextDueDateEpochDay
            val next = repository.markAnnualExpensePaidAndAdvance(expense)
            onAdvanced(prev, next)
        }
    }

    fun restoreAnnualExpenseDueDate(expenseId: Long, previousDueDateEpochDay: Long) {
        viewModelScope.launch {
            repository.restoreAnnualExpenseDueDate(expenseId, previousDueDateEpochDay)
        }
    }

    fun deleteAnnualExpense(expenseId: Long) {
        viewModelScope.launch {
            repository.deleteAnnualExpense(expenseId)
        }
    }

    // Security, Theme & Extended Preferences
    fun setBiometricLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setBiometricLockEnabled(enabled)
        }
    }

    fun togglePrivacyMode() {
        val next = !uiState.value.securityPreferences.privacyModeEnabled
        setPrivacyModeEnabled(next)
    }

    fun setPrivacyModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setPrivacyModeEnabled(enabled)
            VadePlanWidgetProvider.requestUpdate(appContext)
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun setCustomPaydayOfMonth(day: Int?) {
        viewModelScope.launch {
            repository.setCustomPaydayOfMonth(day)
        }
    }

    // Personalization Actions
    fun setAccentPalette(palette: AccentPalette) {
        viewModelScope.launch { repository.setAccentPalette(palette) }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch { repository.setUseDynamicColor(enabled) }
    }

    fun setUiDensity(density: UiDensity) {
        viewModelScope.launch { repository.setUiDensity(density) }
    }

    fun setFontScale(scale: FontScaleOption) {
        viewModelScope.launch { repository.setFontScale(scale) }
    }

    fun setShowDecimals(show: Boolean) {
        viewModelScope.launch { repository.setShowDecimals(show) }
    }

    fun setAnimationsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setAnimationsEnabled(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setHapticsEnabled(enabled) }
    }

    fun setAppIconStyle(style: AppIconStyle) {
        viewModelScope.launch {
            repository.setAppIconStyle(style)
            VadePlanWidgetProvider.requestUpdate(appContext)
        }
    }

    fun setCustomAppName(name: String) {
        viewModelScope.launch {
            repository.setCustomAppName(name)
            VadePlanWidgetProvider.requestUpdate(appContext)
        }
    }

    fun setCustomAppIconPath(path: String) {
        viewModelScope.launch { repository.setCustomAppIconPath(path) }
    }

    fun setSecondaryReferenceCurrency(currency: SecondaryReferenceCurrency) {
        viewModelScope.launch { repository.setSecondaryCurrency(currency) }
    }

    fun setStartupDestination(dest: StartupDestination) {
        viewModelScope.launch { repository.setStartupDestination(dest) }
    }

    fun setDefaultFinanceSegment(segmentName: String) {
        viewModelScope.launch { repository.setDefaultFinanceSegmentName(segmentName) }
    }

    fun saveLastVisited(tabRoute: String, financeSegment: String) {
        viewModelScope.launch { repository.saveLastVisited(tabRoute, financeSegment) }
    }

    fun updateHomeWidgets(widgets: List<HomeWidgetConfig>) {
        viewModelScope.launch { repository.setHomeWidgets(widgets) }
    }

    fun toggleHomeWidgetVisibility(id: HomeWidgetId, visible: Boolean) {
        val updated = uiState.value.personalization.homeWidgets.map {
            if (it.id == id) it.copy(visible = visible) else it
        }
        updateHomeWidgets(updated)
    }

    fun moveHomeWidget(id: HomeWidgetId, delta: Int) {
        val current = uiState.value.personalization.homeWidgets.toMutableList()
        val index = current.indexOfFirst { it.id == id }
        if (index < 0) return
        val target = (index + delta).coerceIn(0, current.lastIndex)
        if (target == index) return
        val item = current.removeAt(index)
        current.add(target, item)
        updateHomeWidgets(current)
    }

    fun resetHomeWidgets() {
        updateHomeWidgets(HomeWidgetId.DEFAULT_ORDER)
    }

    fun updateModuleVisibility(visibility: ModuleVisibility) {
        viewModelScope.launch { repository.setModuleVisibility(visibility) }
    }

    fun setBillingCycleMode(mode: BillingCycleMode) {
        viewModelScope.launch {
            repository.setBillingCycleMode(mode)
            val effectivePayday = uiState.value.paydayBuffer.paydayOfMonth
            reportMonth.value = DateUtils.currentBillingYearMonth(
                todayEpochDay = DateUtils.todayEpochDay(),
                mode = mode,
                paydayOfMonth = effectivePayday,
            )
        }
    }

    fun setDtiThresholds(warningPercent: Int, criticalPercent: Int) {
        viewModelScope.launch { repository.setDtiThresholds(warningPercent, criticalPercent) }
    }

    fun setDefaultSimulatorStrategy(strategy: PayoffStrategy) {
        simStrategy.value = strategy
        viewModelScope.launch { repository.setDefaultSimulatorStrategy(strategy) }
    }

    fun setDefaultDebtCategory(category: DebtCategory) {
        viewModelScope.launch { repository.setDefaultDebtCategory(category) }
    }

    fun setKkdfDefaultMode(mode: KkdfDefaultMode) {
        viewModelScope.launch { repository.setKkdfDefaultMode(mode) }
    }

    fun addCustomTag(name: String, color: CustomTagColor) {
        val clean = name.trim().take(24)
        if (clean.isBlank()) return
        val existing = uiState.value.personalization.customTags
        val updated = existing.filterNot { it.name.equals(clean, ignoreCase = true) } +
            CustomTagItem(name = clean, colorKey = color.key)
        viewModelScope.launch { repository.setCustomTags(updated.take(40)) }
    }

    fun deleteCustomTag(name: String) {
        val updated = uiState.value.personalization.customTags.filterNot {
            it.name.equals(name, ignoreCase = true)
        }
        viewModelScope.launch { repository.setCustomTags(updated) }
    }

    fun addFavoriteInstitution(name: String) {
        val clean = name.trim().take(36)
        if (clean.isBlank()) return
        val existing = uiState.value.personalization.favoriteInstitutions
        if (existing.any { it.equals(clean, ignoreCase = true) }) return
        viewModelScope.launch { repository.setFavoriteInstitutions((existing + clean).take(25)) }
    }

    fun removeFavoriteInstitution(name: String) {
        val updated = uiState.value.personalization.favoriteInstitutions.filterNot {
            it.equals(name, ignoreCase = true)
        }
        viewModelScope.launch { repository.setFavoriteInstitutions(updated) }
    }

    fun resetFavoriteInstitutions() {
        viewModelScope.launch {
            repository.setFavoriteInstitutions(PersonalizationPreferences.DEFAULT_FAVORITE_INSTITUTIONS)
        }
    }

    fun updateNotificationChannels(channels: NotificationChannelPrefs) {
        viewModelScope.launch {
            repository.setNotificationChannels(channels)
            repository.setWeeklyDigestEnabled(channels.weeklyDigestEnabled)
            val rem = repository.getReminderSettingsOnce()
            ReminderScheduler.scheduleWeeklyDigest(appContext, rem.enabled && channels.weeklyDigestEnabled)
        }
    }

    fun updateQuietHours(quietHours: QuietHoursPrefs) {
        viewModelScope.launch { repository.setQuietHours(quietHours) }
    }

    fun setBiometricRelockTimeout(timeout: BiometricRelockTimeout) {
        viewModelScope.launch { repository.setBiometricRelockTimeout(timeout) }
    }

    fun setScreenshotProtectionEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setScreenshotProtectionEnabled(enabled) }
    }

    fun setPrivacyMaskStyle(style: PrivacyMaskStyle) {
        viewModelScope.launch { repository.setPrivacyMaskStyle(style) }
    }

    fun setAiResponseTone(tone: AiResponseTone) {
        viewModelScope.launch { repository.setAiResponseTone(tone) }
    }

    fun setDefaultAiFocus(focus: AiAdviceFocus) {
        selectedAiFocus.value = focus
        viewModelScope.launch { repository.setDefaultAiFocus(focus) }
    }

    fun setGoldSpreadPercent(spreadPercent: Double) {
        viewModelScope.launch {
            repository.setGoldSpreadPercent(spreadPercent)
            refreshExchangeRates()
        }
    }

    // -------------------------------------------------------------------------
    // Faz B: Encrypted Financial Info & IBAN Vault Actions
    // -------------------------------------------------------------------------
    suspend fun decryptVaultItem(entity: VaultItemEntity): DecryptedVaultItem =
        withContext(Dispatchers.Default) {
            repository.decryptVaultItem(entity)
        }

    fun addVaultItem(
        title: String,
        category: VaultCategory,
        institution: String,
        primaryValue: String,
        secondaryValue: String = "",
        notes: String = "",
        linkedDebtId: Long? = null,
        linkedAnnualExpenseId: Long? = null,
        isFavorite: Boolean = false,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.addVaultItem(
                title = title,
                category = category,
                institution = institution,
                primaryValue = primaryValue,
                secondaryValue = secondaryValue,
                notes = notes,
                linkedDebtId = linkedDebtId,
                linkedAnnualExpenseId = linkedAnnualExpenseId,
                isFavorite = isFavorite,
            )
            onComplete()
        }
    }

    fun updateVaultItem(
        existing: VaultItemEntity,
        title: String,
        category: VaultCategory,
        institution: String,
        primaryValue: String,
        secondaryValue: String = "",
        notes: String = "",
        linkedDebtId: Long? = null,
        linkedAnnualExpenseId: Long? = null,
        isFavorite: Boolean = existing.isFavorite,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.updateVaultItem(
                existing = existing,
                title = title,
                category = category,
                institution = institution,
                primaryValue = primaryValue,
                secondaryValue = secondaryValue,
                notes = notes,
                linkedDebtId = linkedDebtId,
                linkedAnnualExpenseId = linkedAnnualExpenseId,
                isFavorite = isFavorite,
            )
            onComplete()
        }
    }

    fun setVaultItemFavorite(vaultItemId: Long, isFavorite: Boolean) {
        viewModelScope.launch {
            repository.setVaultItemFavorite(vaultItemId, isFavorite)
        }
    }

    fun deleteVaultItem(vaultItemId: Long, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteVaultItem(vaultItemId)
            onComplete()
        }
    }

    // -------------------------------------------------------------------------
    // Faz C & D: Stock Multi-Portfolio, Transactions & Market Quote Actions
    // -------------------------------------------------------------------------
    fun selectStockPortfolio(portfolioId: Long?) {
        selectedStockPortfolioId.value = portfolioId
    }

    fun addStockPortfolio(
        name: String,
        colorKey: String,
        description: String = "",
        selectAfterCreate: Boolean = true,
        onComplete: (Long) -> Unit = {},
    ) {
        viewModelScope.launch {
            val id = repository.addStockPortfolio(
                name = name,
                colorKey = colorKey,
                description = description,
            )
            if (selectAfterCreate) {
                selectedStockPortfolioId.value = id
            }
            onComplete(id)
        }
    }

    fun updateStockPortfolio(
        existing: StockPortfolioEntity,
        name: String,
        colorKey: String,
        description: String = "",
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.updateStockPortfolio(
                existing = existing,
                name = name,
                colorKey = colorKey,
                description = description,
            )
            onComplete()
        }
    }

    fun deleteStockPortfolio(portfolioId: Long, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            if (selectedStockPortfolioId.value == portfolioId) {
                selectedStockPortfolioId.value = null
            }
            repository.deleteStockPortfolio(portfolioId)
            onComplete()
        }
    }

    fun addStockTransaction(
        portfolioId: Long,
        symbol: String,
        displayCode: String,
        companyName: String,
        market: StockMarket,
        currency: StockCurrency,
        type: StockTransactionType,
        quantity: Double = 0.0,
        unitPrice: Double = 0.0,
        commission: Double = 0.0,
        splitMultiplier: Double = 1.0,
        dividendTotalNet: Double = 0.0,
        dividendPerShare: Double = 0.0,
        transactionDateEpochDay: Long,
        notes: String = "",
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.addStockTransaction(
                portfolioId = portfolioId,
                symbol = symbol,
                displayCode = displayCode,
                companyName = companyName,
                market = market,
                currency = currency,
                type = type,
                quantity = quantity,
                unitPrice = unitPrice,
                commission = commission,
                splitMultiplier = splitMultiplier,
                dividendTotalNet = dividendTotalNet,
                dividendPerShare = dividendPerShare,
                transactionDateEpochDay = transactionDateEpochDay,
                notes = notes,
            )
            onComplete()
            // Fetch live quote & history silently if not cached yet
            val canonical = symbol.trim().uppercase()
            if (canonical.isNotBlank() && uiState.value.stockQuotesBySymbol[canonical] == null) {
                repository.refreshStockQuote(symbol = canonical, range = "1y")
            }
        }
    }

    fun updateStockTransaction(
        existing: StockTransactionEntity,
        type: StockTransactionType,
        quantity: Double,
        unitPrice: Double,
        commission: Double,
        splitMultiplier: Double,
        dividendTotalNet: Double,
        dividendPerShare: Double,
        transactionDateEpochDay: Long,
        notes: String,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.updateStockTransaction(
                existing = existing,
                type = type,
                quantity = quantity,
                unitPrice = unitPrice,
                commission = commission,
                splitMultiplier = splitMultiplier,
                dividendTotalNet = dividendTotalNet,
                dividendPerShare = dividendPerShare,
                transactionDateEpochDay = transactionDateEpochDay,
                notes = notes,
            )
            onComplete()
        }
    }

    fun deleteStockTransaction(transactionId: Long, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteStockTransaction(transactionId)
            onComplete()
        }
    }

    suspend fun searchStockSymbols(query: String): List<StockSearchResult> =
        repository.searchStockSymbols(query)

    fun refreshAllStockQuotes(
        forceRefresh: Boolean = false,
        range: String = "1y",
        onComplete: (Int) -> Unit = {},
    ) {
        if (isRefreshingStockQuotes.value) return
        viewModelScope.launch {
            isRefreshingStockQuotes.value = true
            val count = runCatching {
                repository.refreshAllPortfolioQuotes(
                    forceRefresh = forceRefresh,
                    range = range,
                )
            }.getOrDefault(0)
            isRefreshingStockQuotes.value = false
            onComplete(count)
        }
    }

    fun refreshSingleStockQuote(
        symbol: String,
        range: String = "1y",
        overwriteManualOverride: Boolean = false,
        onComplete: (Boolean) -> Unit = {},
    ) {
        if (isRefreshingStockQuotes.value) return
        viewModelScope.launch {
            isRefreshingStockQuotes.value = true
            val res = runCatching {
                repository.refreshStockQuote(
                    symbol = symbol,
                    range = range,
                    overwriteManualOverride = overwriteManualOverride,
                )
            }.getOrElse { Result.failure(it) }
            isRefreshingStockQuotes.value = false
            onComplete(res.isSuccess)
        }
    }

    fun setManualStockPriceOverride(
        symbol: String,
        displayCode: String,
        companyName: String,
        market: StockMarket,
        currency: StockCurrency,
        manualPrice: Double,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            repository.setManualStockPriceOverride(
                symbol = symbol,
                displayCode = displayCode,
                companyName = companyName,
                market = market,
                currency = currency,
                manualPrice = manualPrice,
            )
            onComplete()
        }
    }

    fun clearManualStockPriceOverride(symbol: String, onComplete: (Boolean) -> Unit = {}) {
        if (isRefreshingStockQuotes.value) return
        viewModelScope.launch {
            isRefreshingStockQuotes.value = true
            val res = runCatching { repository.clearManualStockPriceOverride(symbol) }
                .getOrElse { Result.failure(it) }
            isRefreshingStockQuotes.value = false
            onComplete(res.isSuccess)
        }
    }

    suspend fun generateBackupJson(): String {
        val json = repository.exportBackupJson()
        repository.recordBackupTimestamp()
        return json
    }

    suspend fun generateEncryptedBackup(passwordChars: CharArray): Result<String> = withContext(Dispatchers.Default) {
        try {
            val plainJson = repository.exportBackupJson(includePersonalization = true, includeVault = true)
            val encrypted = EncryptedBackupManager.encrypt(plainJson, passwordChars)
            if (encrypted.isSuccess) {
                repository.recordBackupTimestamp()
            }
            encrypted
        } finally {
            java.util.Arrays.fill(passwordChars, '\u0000')
        }
    }

    suspend fun generateCsvExport(): String = repository.exportCsv()

    fun parseBackupPayload(rawJson: String): Result<BackupPayload> = repository.parseBackupJson(rawJson)

    suspend fun decryptAndParseBackup(
        rawEncrypted: String,
        passwordChars: CharArray,
    ): Result<BackupPayload> = withContext(Dispatchers.Default) {
        try {
            val decrypted = EncryptedBackupManager.decrypt(rawEncrypted, passwordChars)
            decrypted.fold(
                onSuccess = { json -> repository.parseBackupJson(json) },
                onFailure = { err -> Result.failure(err) },
            )
        } finally {
            java.util.Arrays.fill(passwordChars, '\u0000')
        }
    }

    suspend fun applyBackupPayload(
        payload: BackupPayload,
        applyPersonalization: Boolean,
    ): Result<Int> {
        val result = runCatching {
            repository.applyBackupPayload(payload, applyPersonalization)
        }
        if (result.isSuccess) {
            VadePlanWidgetProvider.requestUpdate(appContext)
            if (applyPersonalization && payload.personalization != null) {
                val rem = repository.getReminderSettingsOnce()
                ReminderScheduler.scheduleDailyCheck(appContext, rem)
                ReminderScheduler.scheduleWeeklyDigest(
                    appContext,
                    rem.enabled && payload.personalization.notificationChannels.weeklyDigestEnabled,
                )
            }
        }
        return result
    }

    fun panicWipeAllData(onComplete: () -> Unit) {
        viewModelScope.launch {
            ReminderScheduler.cancelAllWork(appContext)
            BiometricAuthHelper.resetBiometricKey()
            repository.panicWipeAllData(appContext)
            aiReportParseCache.clear()
            aiAdvisorState.value = AiAdvisorUiState.Idle
            geminiKeyTestState.value = GeminiKeyTestState.Idle
            selectedAiFocus.value = AiAdviceFocus.OVERALL
            searchQuery.value = ""
            selectedTag.value = null
            categoryFilter.value = null
            incomeCategoryFilter.value = null
            assetGroupFilter.value = null
            ledgerFilter.value = LedgerFilter.ALL
            scheduleMonth.value = DateUtils.currentYearMonth()
            scheduleFilter.value = ScheduleStatusFilter.ALL
            scheduleSelectedDayEpoch.value = null
            reportMonth.value = DateUtils.currentYearMonth()
            simExtraMonthly.value = 0.0
            simStrategy.value = PayoffStrategy.AVALANCHE
            exchangeRateState.value = ExchangeRateState(isLoading = false)
            selectedStockPortfolioId.value = null
            lockController.recordAuthSuccess()
            com.example.ui.AppIconManager.applyLauncherIconStyle(appContext, AppIconStyle.DEFAULT)
            VadePlanWidgetProvider.requestUpdate(appContext)
            onComplete()
        }
    }

    fun updateReminderSettings(newSettings: ReminderSettings) {
        viewModelScope.launch {
            repository.updateReminderSettings(newSettings)
            ReminderScheduler.scheduleDailyCheck(appContext, newSettings)
            val ext = repository.getExtendedPreferencesOnce()
            val pers = repository.getPersonalizationOnce()
            ReminderScheduler.scheduleWeeklyDigest(
                appContext,
                newSettings.enabled && ext.weeklyDigestEnabled && pers.notificationChannels.weeklyDigestEnabled,
            )
        }
    }

    fun triggerImmediateReminderCheck() {
        ReminderScheduler.triggerImmediateCheck(appContext)
    }

    fun sendTestNotification(): Boolean {
        val next = uiState.value.overdueItems.firstOrNull()
            ?: uiState.value.dueSoonItems.firstOrNull()
            ?: uiState.value.upcomingItems.firstOrNull()
        return ReminderNotificationHelper.showTestNotification(appContext, next)
    }

    fun sendWeeklyDigestPreview(): Boolean {
        val today = DateUtils.todayEpochDay()
        val weekEnd = today + 7L
        val state = uiState.value
        val upcomingInst = state.upcomingItems.filter { it.installment.dueDateEpochDay in today..weekEnd }
        val upcomingAnnual = state.annualExpenses.filter { it.nextDueDateEpochDay in today..weekEnd }
        val dueLedgerCount = state.personalLedger.count {
            !it.isSettled && it.dueDateEpochDay != null && it.dueDateEpochDay in today..weekEnd
        }
        return ReminderNotificationHelper.showWeeklyDigestNotification(
            context = appContext,
            upcomingInstallments = upcomingInst,
            upcomingAnnual = upcomingAnnual,
            dueLedgerCount = dueLedgerCount,
        )
    }

    fun buildShareableMonthlySummary(report: MonthlyReportData): String {
        val monthTitle = DateUtils.formatMonthYear(report.yearMonth)
        val pct = (report.completionFraction * 100).toInt()
        val health = uiState.value.financialHealth
        return buildString {
            appendLine("VadePlan — $monthTitle Aylık Özet Raporu")
            appendLine("-----------------------------------")
            appendLine("Finansal Sağlık Skoru: ${health.score}/100 (${health.gradeLabelTr})")
            if (report.totalIncome > 0.0) {
                appendLine("Aylık Toplam Gelir: ${DateUtils.formatCurrency(report.totalIncome)}")
            }
            appendLine("Planlanan Borç Ödemesi: ${DateUtils.formatCurrency(report.totalPlanned)}")
            appendLine("Ödenen: ${DateUtils.formatCurrency(report.totalPaid)} (%$pct)")
            appendLine("Kalan Borç Ödemesi: ${DateUtils.formatCurrency(report.totalRemaining)}")
            if (report.totalIncome > 0.0) {
                appendLine("Aylık Net Kalan Bakiye: ${DateUtils.formatCurrency(report.netBalance)}")
            }
            if (report.overdueAmount > 0.0) {
                appendLine("Geciken: ${DateUtils.formatCurrency(report.overdueAmount)}")
            }
            if (report.categoryBreakdown.isNotEmpty()) {
                appendLine()
                appendLine("Borç Türüne Göre Dağılım:")
                report.categoryBreakdown.forEach { cat ->
                    val share = (cat.shareFraction * 100).toInt()
                    appendLine("• ${cat.category.titleTr}: ${DateUtils.formatCurrency(cat.totalAmount)} (%$share)")
                }
            }
        }
    }

    private fun computeIncomeForPeriod(
        incomes: List<IncomeEntity>,
        period: BillingPeriodRange,
    ): Double = computeIncomeForBillingPeriod(incomes, period)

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
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(java.util.Calendar.YEAR, month.year)
            set(java.util.Calendar.MONTH, (month.month - 1).coerceIn(0, 11))
            set(java.util.Calendar.DAY_OF_MONTH, 1)
        }
        val daysInMonth = cal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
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

    private fun buildUiState(
        bundle: CoreDataBundle,
        fxState: ExchangeRateState,
        filters: FilterSelection,
        aiFocus: AiAdviceFocus,
        aiState: AiAdvisorUiState,
        keyTestState: GeminiKeyTestState,
        aiHistory: List<SavedAiAnalysisItem>,
        vaultAndStock: VaultAndStockBundle,
    ): VadePlanUiState {
        val debts = bundle.debts
        val incomes = bundle.incomes
        val ledger = bundle.ledger
        val annualExpenses = bundle.annualExpenses
        val personalization = bundle.personalization
        val today = DateUtils.todayEpochDay()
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
        val query = filters.searchQuery.trim().lowercase()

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

        val currentMonthIncomeTotal = computeIncomeForPeriod(incomes, currentBillingPeriod)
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
            monthlyExtraPayment = filters.simExtraMonthly,
            strategy = filters.simStrategy,
        )

        val overdueItems = unpaidAll.filter { it.installment.dueDateEpochDay < today }
        val dueSoonItems = unpaidAll.filter {
            val diff = DateUtils.daysUntil(it.installment.dueDateEpochDay, today)
            diff in 0L..7L
        }
        val upcomingItems = unpaidAll.filter { it.installment.dueDateEpochDay >= today }

        // Available tags across debts & annual expenses + custom tags
        val availableTags = buildList {
            debts.forEach { addAll(TagUtils.parseTags(it.debt.tags)) }
            annualExpenses.forEach { addAll(TagUtils.parseTags(it.tags)) }
        }.distinctBy { it.lowercase() }.sorted()

        val allSelectableTags = buildList {
            personalization.customTags.forEach { add(it.name) }
            addAll(TagUtils.PRESET_TAGS)
            addAll(availableTags)
        }.distinctBy { it.lowercase() }

        val tagCostSummary = filters.selectedTag?.let { tag ->
            FinanceAnalyticsEngine.computeTagCostSummary(
                tag = tag,
                debts = debts,
                annualExpenses = annualExpenses,
                currentMonth = currentMonth,
            )
        }

        val activeDebts = debts.filter { !it.isArchived }
        val archivedDebts = debts
            .filter { it.isArchived }
            .sortedByDescending { it.effectiveArchivedDateEpochDay }

        val filteredDebts = debts.filter { dwi ->
            val catOk = filters.categoryFilter == null || dwi.debt.category == filters.categoryFilter
            val tagOk = filters.selectedTag == null || TagUtils.hasTag(dwi.debt.tags, filters.selectedTag)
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
            val catOk = filters.incomeCategoryFilter == null || inc.category == filters.incomeCategoryFilter
            val queryOk = query.isBlank() ||
                inc.title.lowercase().contains(query) ||
                inc.source.lowercase().contains(query) ||
                inc.notes.lowercase().contains(query)
            catOk && queryOk
        }

        // Savings Assets valuation & filtering
        val evaluatedAssets = bundle.savingsAssets.map { asset ->
            SavingsAssetValuation.evaluate(asset, fxState)
        }
        val filteredAssets = evaluatedAssets.filter { ev ->
            val grpOk = filters.assetGroupFilter == null || ev.asset.assetType.group == filters.assetGroupFilter
            val queryOk = query.isBlank() ||
                ev.asset.title.lowercase().contains(query) ||
                ev.asset.assetType.titleTr.lowercase().contains(query) ||
                ev.asset.locationOrCustody.lowercase().contains(query) ||
                ev.asset.notes.lowercase().contains(query)
            grpOk && queryOk
        }
        val totalAssetsValueTry = evaluatedAssets.sumOf { it.currentValueTry ?: 0.0 }
        val assetsWithCost = evaluatedAssets.filter { it.totalCostTry != null && it.currentValueTry != null }
        val totalAssetsCostTry = assetsWithCost.sumOf { it.totalCostTry ?: 0.0 }
        val totalAssetsProfitLossTry = if (assetsWithCost.isNotEmpty()) {
            assetsWithCost.sumOf { it.profitLossTry ?: 0.0 }
        } else {
            null
        }

        // Personal ledger totals & filtering
        val openLedger = ledger.filter { !it.isSettled }
        val ledgerReceivableTry = openLedger
            .filter { it.direction == LedgerDirection.RECEIVABLE }
            .sumOf { FinanceAnalyticsEngine.convertLedgerToTry(it, fxState) ?: 0.0 }
        val ledgerPayableTry = openLedger
            .filter { it.direction == LedgerDirection.PAYABLE }
            .sumOf { FinanceAnalyticsEngine.convertLedgerToTry(it, fxState) ?: 0.0 }

        val filteredLedger = ledger.filter { entry ->
            val statusOk = when (filters.ledgerFilter) {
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

        // Annual expenses totals & unified legal renewal alerts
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
                        )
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
                        )
                    )
                }
            }
        }.sortedBy { it.daysRemaining }

        // Payday buffer & Financial health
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
            DateUtils.yearMonthOf(it.installment.dueDateEpochDay) == filters.scheduleMonth
        }
        val dayDensities = buildDayDensities(filters.scheduleMonth, monthScheduleAll, today)

        val statusFilteredSchedule = when (filters.scheduleFilter) {
            ScheduleStatusFilter.ALL -> monthScheduleAll
            ScheduleStatusFilter.PENDING -> monthScheduleAll.filter {
                !it.installment.isPaid && it.installment.dueDateEpochDay >= today
            }
            ScheduleStatusFilter.OVERDUE -> monthScheduleAll.filter {
                !it.installment.isPaid && it.installment.dueDateEpochDay < today
            }
            ScheduleStatusFilter.PAID -> monthScheduleAll.filter { it.installment.isPaid }
        }

        val finalScheduleItems = if (filters.scheduleSelectedDayEpoch != null) {
            statusFilteredSchedule.filter { it.installment.dueDateEpochDay == filters.scheduleSelectedDayEpoch }
        } else {
            statusFilteredSchedule
        }

        val report = computeMonthlyReport(
            allItems = allItems,
            incomes = incomes,
            reportMonth = filters.reportMonth,
            billingCycleMode = personalization.billingCycleMode,
            paydayOfMonth = effectivePayday,
            today = today,
        )

        val vaultItems = vaultAndStock.vaultItems
        val vaultItemsByDebtId = vaultItems
            .filter { it.linkedDebtId != null }
            .groupBy { it.linkedDebtId!! }
        val vaultItemsByAnnualExpenseId = vaultItems
            .filter { it.linkedAnnualExpenseId != null }
            .groupBy { it.linkedAnnualExpenseId!! }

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
        val hasRecentBackup = lastBackupTs > 0L && (System.currentTimeMillis() - lastBackupTs) <= 30L * 86_400_000L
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

        return VadePlanUiState(
            isLoading = false,
            debts = debts,
            filteredDebts = filteredDebts,
            activeDebts = activeDebts,
            archivedDebts = archivedDebts,
            filteredActiveDebts = filteredActiveDebts,
            filteredArchivedDebts = filteredArchivedDebts,
            selectedCategoryFilter = filters.categoryFilter,
            searchQuery = filters.searchQuery,
            selectedTag = filters.selectedTag,
            availableTags = availableTags,
            tagCostSummary = tagCostSummary,
            incomes = incomes,
            filteredIncomes = filteredIncomes,
            selectedIncomeCategoryFilter = filters.incomeCategoryFilter,
            personalLedger = ledger,
            filteredPersonalLedger = filteredLedger,
            ledgerFilter = filters.ledgerFilter,
            ledgerReceivableTotalTry = ledgerReceivableTry,
            ledgerPayableTotalTry = ledgerPayableTry,
            annualExpenses = annualExpenses,
            activeRenewalAlerts = activeRenewalAlerts,
            annualYearlyTotal = annualYearlyTotal,
            annualMonthlyReserveTotal = annualMonthlyReserveTotal,
            savingsGoals = bundle.goals,
            savingsAssets = bundle.savingsAssets,
            evaluatedSavingsAssets = evaluatedAssets,
            filteredSavingsAssets = filteredAssets,
            selectedAssetGroupFilter = filters.assetGroupFilter,
            totalAssetsValueTry = totalAssetsValueTry,
            totalAssetsCostTry = totalAssetsCostTry,
            totalAssetsProfitLossTry = totalAssetsProfitLossTry,
            currentMonth = currentMonth,
            currentMonthIncomeTotal = currentMonthIncomeTotal,
            currentMonthSalaryTotal = currentMonthSalaryTotal,
            currentMonthTotal = currentMonthTotal,
            currentMonthPaid = currentMonthPaid,
            currentMonthRemaining = currentMonthRemaining,
            currentMonthNetBalance = currentMonthNetBalance,
            currentMonthProgress = currentMonthProgress,
            currentMonthPendingStatementsCount = currentMonthItems.count { !it.installment.isPaid && it.installment.isAmountPending },
            totalActiveRemainingBalance = totalActiveRemainingBalance,
            debtFreeDateEpochDay = debtFreeDate,
            debtFreeDaysRemaining = debtFreeDays,
            simulationResult = simulation,
            paydayBuffer = paydayBuffer,
            financialHealth = financialHealth,
            salaryInUsd = salaryInUsd,
            salaryInEur = salaryInEur,
            salaryInGoldGrams = salaryInGoldGrams,
            salaryInQuarterGold = salaryInQuarterGold,
            exchangeRateState = fxState,
            overdueItems = overdueItems,
            dueSoonItems = dueSoonItems,
            upcomingItems = upcomingItems,
            scheduleMonth = filters.scheduleMonth,
            scheduleFilter = filters.scheduleFilter,
            scheduleSelectedDayEpoch = filters.scheduleSelectedDayEpoch,
            scheduleDayDensities = dayDensities,
            scheduleItems = finalScheduleItems,
            reportMonth = filters.reportMonth,
            monthlyReport = report,
            reminderSettings = bundle.settings,
            securityPreferences = bundle.security,
            extendedPreferences = bundle.extended,
            geminiPreferences = bundle.geminiPrefs,
            personalization = personalization,
            currentBillingPeriod = currentBillingPeriod,
            allSelectableTags = allSelectableTags,
            selectedAiFocus = aiFocus,
            aiAdvisorState = aiState,
            aiAnalysisHistory = aiHistory,
            geminiKeyTestState = keyTestState,
            vaultItems = vaultItems,
            vaultItemsByDebtId = vaultItemsByDebtId,
            vaultItemsByAnnualExpenseId = vaultItemsByAnnualExpenseId,
            stockPortfolios = stockPortfolios,
            stockTransactions = stockTransactions,
            stockQuotesBySymbol = stockQuotesBySymbol,
            selectedStockPortfolioId = validSelectedPortfolioId,
            allStocksSummary = allStocksSummary,
            activeStockPortfolioSummary = activeStockSummary,
            totalCombinedNetAssetsTry = totalCombinedNetAssetsTry,
            netWorthTry = netWorthTry,
            milestones = milestones,
            isRefreshingStockQuotes = vaultAndStock.isRefreshingQuotes,
            lastStockQuotesUpdatedMillis = lastStockQuotesUpdatedMillis,
        )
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
        val totalIncome = computeIncomeForPeriod(incomes, period)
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
                incomeAmount = computeIncomeForPeriod(incomes, ymPeriod),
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

    private data class Quadruple<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D,
    )

    private data class Quint<A, B, C, D, E>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D,
        val fifth: E,
    )

    class Factory(
        private val repository: DebtRepository,
        private val appContext: Context,
        private val geminiService: GeminiFinancialService = GeminiFinancialService(),
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return VadePlanViewModel(repository, appContext.applicationContext, geminiService) as T
        }
    }

    companion object {
        /**
         * Builds the sanitized financial snapshot sent to Gemini AI.
         * Includes aggregate stock portfolio totals (TRY value, BIST vs Foreign %, P&L, dividends)
         * and STRICTLY EXCLUDES all Encrypted Vault items (IBAN, customer numbers, policy numbers, notes).
         */
        internal fun buildFinancialSnapshot(state: VadePlanUiState): String = buildString {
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
                        "Toplam Temettü ${DateUtils.formatCurrency(sp.totalDividendsTry, false)}"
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
                        val eff = InterestCalculator.effectiveMonthlyRateForDebt(d)
                        val taxLabel = if (d.includeKkdfBsmv) "KKDF+BSMV dahil" else "vergisiz"
                        "Aylık Faiz: ${InterestCalculator.formatPercent(d.monthlyInterestRate)} (Efektif: ${InterestCalculator.formatPercent(eff)}, $taxLabel)"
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

        /**
         * Computes total active income for a billing period.
         * Under PAYDAY_CYCLE, MONTHLY_RECURRING incomes are counted exactly ONCE per period
         * (as long as their start date is on or before the period end), while ONE_TIME incomes
         * are included iff their date falls inside [period.startEpochDay..period.endEpochDay].
         */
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
    }
}
