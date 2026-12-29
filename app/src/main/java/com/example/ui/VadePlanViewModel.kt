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
import com.example.data.model.CustomInstallmentDraft
import com.example.data.model.CustomTagColor
import com.example.data.model.CustomTagItem
import com.example.data.model.DebtCategory
import com.example.data.model.DebtWithInstallments
import com.example.data.model.InstallmentEditPatch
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
import com.example.data.network.CloudSyncConfig
import com.example.data.network.CloudSyncService
import com.example.data.network.GeminiFinancialService
import com.example.data.repository.DebtRepository
import com.example.data.repository.InstallmentToggleOutcome
import com.example.data.sync.CloudSyncManager
import com.example.notifications.ReminderNotificationHelper
import com.example.notifications.ReminderScheduler
import com.example.security.BiometricAuthHelper
import com.example.security.BiometricLockController
import com.example.security.EncryptedBackupManager
import com.example.ui.components.FinancialFeedbackEvent
import com.example.widget.VadePlanWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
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

data class WebSyncUiState(
    val isRegistered: Boolean = false,
    val appCode: String = "",
    val webUrl: String = "",
    val totpSecret: String = "",
    val webAccessEnabled: Boolean = false,
    val linkedEmail: String = "",
    val liveConnected: Boolean = false,
    val lastSyncMillis: Long = 0L,
    val isLoading: Boolean = false,
    val isSyncing: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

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
    val filteredAnnualExpenses: List<AnnualExpenseEntity> = emptyList(),
    val selectedPolicyCategoryFilter: AnnualExpenseCategory? = null,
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

class VadePlanViewModel(
    private val repository: DebtRepository,
    private val appContext: Context,
    private val geminiService: GeminiFinancialService = GeminiFinancialService(),
) : ViewModel() {

    val lockController = BiometricLockController()
    private val _feedbackEvents = MutableSharedFlow<FinancialFeedbackEvent>(extraBufferCapacity = 8)
    val feedbackEvents: SharedFlow<FinancialFeedbackEvent> = _feedbackEvents.asSharedFlow()
    private val aiReportParseCache = ConcurrentHashMap<Long, Pair<String, AiFinancialReport?>>()
    private val cloudSyncService = CloudSyncService()
    private val cloudSyncManager = CloudSyncManager(repository, cloudSyncService)
    private val _webSyncState = MutableStateFlow(WebSyncUiState())
    val webSyncState: StateFlow<WebSyncUiState> = _webSyncState.asStateFlow()
    private var sseCancelAction: (() -> Unit)? = null
    private var sseSupervisorJob: Job? = null
    private var cloudPushJob: Job? = null

    private val categoryFilter = MutableStateFlow<DebtCategory?>(null)
    private val incomeCategoryFilter = MutableStateFlow<IncomeCategory?>(null)
    private val assetGroupFilter = MutableStateFlow<SavingsAssetGroup?>(null)
    private val policyCategoryFilter = MutableStateFlow<AnnualExpenseCategory?>(null)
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

    private val heavyFilterSliceFlow = combine(
        scheduleMonth,
        reportMonth,
        simExtraMonthly,
        simStrategy,
    ) { sMonth, rMonth, extra, strategy ->
        HeavyFilterSlice(
            scheduleMonth = sMonth,
            reportMonth = rMonth,
            simExtraMonthly = extra,
            simStrategy = strategy,
        )
    }.distinctUntilChanged()

    private val financeFiltersFlow = combine(
        categoryFilter,
        incomeCategoryFilter,
        ledgerFilter,
        searchQuery,
        selectedTag,
    ) { cat, incCat, lFilter, query, tag ->
        Quint(cat, incCat, lFilter, query, tag)
    }

    private val lightFilterSliceFlow = combine(
        financeFiltersFlow,
        assetGroupFilter,
        policyCategoryFilter,
        scheduleFilter,
        scheduleSelectedDayEpoch,
    ) { fin, assetGrp, polCat, sFilter, sDay ->
        LightFilterSlice(
            categoryFilter = fin.first,
            incomeCategoryFilter = fin.second,
            assetGroupFilter = assetGrp,
            policyCategoryFilter = polCat,
            ledgerFilter = fin.third,
            searchQuery = fin.fourth,
            selectedTag = fin.fifth,
            scheduleFilter = sFilter,
            scheduleSelectedDayEpoch = sDay,
        )
    }.distinctUntilChanged()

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
    }.distinctUntilChanged()

    /**
     * Heavy financial analytics pipeline (payoff simulator, health score, stock portfolios,
     * monthly 6-month trend report, payday buffer, milestones).
     * Isolated from search typing and list filter chip taps via [distinctUntilChanged].
     */
    private val heavyAnalyticsFlow = combine(
        coreBundleFlow.distinctUntilChanged(),
        exchangeRateState,
        vaultAndStockBundleFlow,
        heavyFilterSliceFlow,
    ) { bundle, fxState, vsBundle, heavyFilters ->
        VadePlanStateAssembler.computeHeavySnapshot(
            bundle = bundle,
            fxState = fxState,
            vaultAndStock = vsBundle,
            heavyFilters = heavyFilters,
        )
    }

    val uiState: StateFlow<VadePlanUiState> = combine(
        heavyAnalyticsFlow,
        lightFilterSliceFlow,
        aiStateBundleFlow,
    ) { heavy, lightFilters, aiQuad ->
        VadePlanStateAssembler.assembleUiState(
            heavy = heavy,
            light = lightFilters,
            aiFocus = aiQuad.first,
            aiState = aiQuad.second,
            keyTestState = aiQuad.third,
            aiHistory = aiQuad.fourth,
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
        viewModelScope.launch {
            repository.webSyncPreferences.collect { prefs ->
                val baseUrl = CloudSyncConfig.normalizeBaseUrl(prefs.baseUrlOverride)
                val secretPlain = repository.decryptWebSyncSecret(prefs.encryptedTotpSecret)
                val current = _webSyncState.value
                _webSyncState.value = current.copy(
                    isRegistered = prefs.isRegistered,
                    appCode = prefs.appCode,
                    webUrl = if (prefs.appCode.isNotBlank()) CloudSyncConfig.webUrlForApp(prefs.appCode, baseUrl) else "",
                    totpSecret = secretPlain,
                    webAccessEnabled = prefs.webAccessEnabled,
                    linkedEmail = prefs.linkedEmail,
                    lastSyncMillis = prefs.lastSyncAtMillis,
                )
                if (prefs.isRegistered && prefs.webAccessEnabled && prefs.appCode.isNotBlank()) {
                    startSseIfNeeded(baseUrl, prefs.appCode, repository.decryptWebSyncSecret(prefs.encryptedDeviceToken))
                } else {
                    stopSse()
                }
            }
        }
        viewModelScope.launch {
            // Observe all synced entities & personalization prefs and debounce pushes cleanly
            combine(
                repository.debtsWithInstallments,
                repository.allAnnualExpenses,
                repository.allIncomes,
                repository.allSavingsAssets,
                combine(
                    repository.allSavingsGoals,
                    repository.allPersonalLedger,
                    repository.personalizationPreferences,
                    repository.securityPreferences,
                ) { goals, ledger, pers, sec ->
                    listOf<Any>(goals, ledger, pers, sec.privacyModeEnabled)
                },
            ) { debts, policies, incomes, assets, tail ->
                Triple(debts.size + policies.size + incomes.size + assets.size, tail.hashCode(), debts.hashCode() xor policies.hashCode() xor incomes.hashCode() xor assets.hashCode())
            }
                .distinctUntilChanged()
                .drop(1) // Skip initial cold load snapshot
                .collect {
                    if (!cloudSyncManager.applyingRemoteChange.get()) {
                        scheduleCloudPush()
                    }
                }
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

    fun selectPolicyCategoryFilter(category: AnnualExpenseCategory?) {
        policyCategoryFilter.value = category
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
        includeKkdfBsmv: Boolean = false,
        originalTermMonths: Int = 0,
        priorPaidInstallments: Int = 0,
        creditCardStatementMode: CreditCardStatementMode = CreditCardStatementMode.PENDING_STATEMENT,
        isAutoPay: Boolean = false,
        customInstallments: List<CustomInstallmentDraft> = emptyList(),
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
                includeKkdfBsmv = false,
                originalTermMonths = originalTermMonths,
                priorPaidInstallments = priorPaidInstallments,
                creditCardStatementMode = creditCardStatementMode,
                customInstallments = customInstallments,
            )
            val createdAmount = if (customInstallments.isNotEmpty()) {
                customInstallments.sumOf { it.amount.coerceAtLeast(0.0) }
            } else {
                when (amountInputMode) {
                    AmountInputMode.PER_INSTALLMENT -> amountValue * installmentCount.coerceAtLeast(1)
                    AmountInputMode.PRINCIPAL_WITH_INTEREST -> principalAmount.takeIf { it > 0.0 } ?: amountValue
                    AmountInputMode.TOTAL_DEBT,
                    AmountInputMode.CUSTOM_SCHEDULE -> amountValue
                }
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

    fun updateInstallmentsBatch(
        debtId: Long,
        patches: List<InstallmentEditPatch>,
        onComplete: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            val ok = repository.updateInstallmentsBatch(debtId, patches)
            if (ok) {
                val settings = repository.getReminderSettingsOnce()
                ReminderScheduler.scheduleDailyCheck(appContext, settings)
                VadePlanWidgetProvider.requestUpdate(appContext)
            }
            onComplete(ok)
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
                includeKkdfBsmv = false,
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
                        AmountInputMode.TOTAL_DEBT,
                        AmountInputMode.CUSTOM_SCHEDULE -> request.scheduleAmountValue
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
            scheduleDeletionTombstone(CloudSyncManager.ENTITY_ASSET, assetId)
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
                            title = outcome.debtTitle.ifBlank { matchedDebt.debt.title.ifBlank { "Ödeme" } },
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
                        includeKkdfBsmv = false,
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
                SmartEntryKind.POLICY -> {
                    val policyTitle = entry.title.trim().ifBlank { entry.policyCategory.titleTr }
                    repository.addAnnualExpense(
                        title = policyTitle,
                        category = entry.policyCategory,
                        recurrence = entry.policyCategory.defaultRecurrence,
                        amount = entry.amount,
                        nextDueDateEpochDay = entry.dueDateEpochDay,
                        warningDaysBefore = entry.policyCategory.legalRenewalWindowDays,
                        tags = listOf(entry.policyCategory.defaultTag),
                        notes = "Hızlı Yaz ile eklendi",
                        installmentCount = entry.installmentCount.coerceIn(1, 24),
                        companyName = entry.institution.trim(),
                    )
                    val settings = repository.getReminderSettingsOnce()
                    ReminderScheduler.scheduleDailyCheck(appContext, settings)
                    onComplete("\"$policyTitle\" poliçesi eklendi!")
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
            scheduleDeletionTombstone(CloudSyncManager.ENTITY_DEBT, debtId)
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
            scheduleDeletionTombstone(CloudSyncManager.ENTITY_INCOME, incomeId)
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
            scheduleDeletionTombstone(CloudSyncManager.ENTITY_GOAL, goalId)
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
            scheduleDeletionTombstone(CloudSyncManager.ENTITY_LEDGER, entryId)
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

    // Annual / Periodic Sinking Fund & Insurance Policy Actions
    fun addAnnualExpense(
        title: String,
        category: AnnualExpenseCategory,
        recurrence: AnnualRecurrence,
        amount: Double,
        nextDueDateEpochDay: Long,
        warningDaysBefore: Int,
        tags: List<String>,
        notes: String,
        installmentCount: Int = 1,
        companyName: String = "",
        syncInstallmentsToDebts: Boolean = false,
        firstInstallmentDueDateEpochDay: Long = DateUtils.todayEpochDay() + 30L,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            val safeInstallments = installmentCount.coerceIn(1, 24)
            repository.addAnnualExpense(
                title = title,
                category = category,
                recurrence = recurrence,
                amount = amount,
                nextDueDateEpochDay = nextDueDateEpochDay,
                warningDaysBefore = warningDaysBefore,
                tags = tags,
                notes = notes,
                installmentCount = safeInstallments,
                companyName = companyName,
            )
            if (syncInstallmentsToDebts && safeInstallments > 1 && amount > 0.0) {
                repository.createDebtWithSchedule(
                    title = "${title.trim()} (Poliçe Taksit)",
                    institution = companyName.trim().ifBlank { category.shortTitleTr },
                    category = DebtCategory.OTHER,
                    planType = PlanType.INSTALLMENT,
                    amountValue = amount,
                    amountInputMode = AmountInputMode.TOTAL_DEBT,
                    installmentCount = safeInstallments,
                    firstDueDateEpochDay = firstInstallmentDueDateEpochDay,
                    reminderDaysBefore = uiState.value.reminderSettings.defaultDaysBefore,
                    isAutoPay = false,
                    tags = tags,
                    notes = "Sigorta poliçesi taksit planı",
                    includeKkdfBsmv = false,
                )
            }
            val settings = repository.getReminderSettingsOnce()
            ReminderScheduler.scheduleDailyCheck(appContext, settings)
            VadePlanWidgetProvider.requestUpdate(appContext)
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
        installmentCount: Int = existing.safeInstallmentCount,
        companyName: String = existing.companyName,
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
                installmentCount = installmentCount,
                companyName = companyName,
            )
            val settings = repository.getReminderSettingsOnce()
            ReminderScheduler.scheduleDailyCheck(appContext, settings)
            onComplete()
        }
    }

    fun renewAnnualExpense(
        existing: AnnualExpenseEntity,
        newDueDateEpochDay: Long,
        newAmount: Double,
        newInstallmentCount: Int,
        newCompanyName: String,
        onRenewed: (AnnualExpenseEntity) -> Unit = {},
    ) {
        viewModelScope.launch {
            val previous = repository.renewAnnualExpense(
                existing = existing,
                newDueDateEpochDay = newDueDateEpochDay,
                newAmount = newAmount,
                newInstallmentCount = newInstallmentCount,
                newCompanyName = newCompanyName,
            )
            val settings = repository.getReminderSettingsOnce()
            ReminderScheduler.scheduleDailyCheck(appContext, settings)
            onRenewed(previous)
        }
    }

    fun restoreAnnualExpenseSnapshot(previous: AnnualExpenseEntity) {
        viewModelScope.launch {
            repository.restoreAnnualExpenseSnapshot(previous)
            val settings = repository.getReminderSettingsOnce()
            ReminderScheduler.scheduleDailyCheck(appContext, settings)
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
            scheduleDeletionTombstone(CloudSyncManager.ENTITY_POLICY, expenseId)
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

    // =========================================================================
    // Web Access, TOTP Identity & Real-Time Cloud Sync
    // =========================================================================

    fun enableWebAccess() {
        viewModelScope.launch {
            _webSyncState.value = _webSyncState.value.copy(
                isLoading = true,
                errorMessage = null,
                statusMessage = null,
            )
            val existingPrefs = repository.getWebSyncPreferencesOnce()
            val baseUrl = CloudSyncConfig.normalizeBaseUrl(existingPrefs.baseUrlOverride)
            val existingToken = repository.decryptWebSyncSecret(existingPrefs.encryptedDeviceToken)
            val regRes = cloudSyncService.registerDevice(
                baseUrl = baseUrl,
                existingAppCode = existingPrefs.appCode.takeIf { it.isNotBlank() },
                existingDeviceToken = existingToken.takeIf { it.isNotBlank() },
            )
            regRes.fold(
                onSuccess = { reg ->
                    val tokenToSave = reg.deviceToken.ifBlank { existingToken }
                    repository.saveWebSyncIdentity(
                        appCode = reg.appCode,
                        totpSecretPlain = reg.totpSecretBase32,
                        deviceTokenPlain = tokenToSave,
                        webAccessEnabled = true,
                        linkedEmail = reg.linkedEmail,
                    )
                    _webSyncState.value = _webSyncState.value.copy(
                        isRegistered = true,
                        appCode = reg.appCode,
                        webUrl = reg.webUrl,
                        totpSecret = reg.totpSecretBase32,
                        webAccessEnabled = true,
                        linkedEmail = reg.linkedEmail,
                        isLoading = false,
                        isSyncing = true,
                        statusMessage = "Web kimliği hazırlandı, mevcut kayıtlar eşitleniyor...",
                    )
                    val pushRes = cloudSyncManager.pushAll(baseUrl, reg.appCode, tokenToSave)
                    pushRes.fold(
                        onSuccess = { pushed ->
                            _webSyncState.value = _webSyncState.value.copy(
                                isSyncing = false,
                                lastSyncMillis = pushed.serverTimeMs,
                                statusMessage = "${pushed.pushed} kayıt web ile eşitlendi.",
                                errorMessage = null,
                            )
                        },
                        onFailure = { err ->
                            _webSyncState.value = _webSyncState.value.copy(
                                isSyncing = false,
                                errorMessage = "İlk eşitleme başarısız: ${err.message ?: "Bağlantı hatası"}",
                            )
                        },
                    )
                    startSseIfNeeded(baseUrl, reg.appCode, tokenToSave)
                },
                onFailure = { err ->
                    _webSyncState.value = _webSyncState.value.copy(
                        isLoading = false,
                        errorMessage = err.message ?: "Web erişimi etkinleştirilemedi.",
                    )
                },
            )
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            val prefs = repository.getWebSyncPreferencesOnce()
            if (!prefs.isRegistered) {
                enableWebAccess()
                return@launch
            }
            val baseUrl = CloudSyncConfig.normalizeBaseUrl(prefs.baseUrlOverride)
            val token = repository.decryptWebSyncSecret(prefs.encryptedDeviceToken)
            if (token.isBlank()) return@launch
            _webSyncState.value = _webSyncState.value.copy(isSyncing = true, errorMessage = null, statusMessage = null)
            val pullRes = cloudSyncManager.pullAndApply(baseUrl, prefs.appCode, token, prefs.lastPullAtMillis)
            val pushRes = cloudSyncManager.pushAll(baseUrl, prefs.appCode, token)
            pushRes.fold(
                onSuccess = { pushed ->
                    val pulledCount = pullRes.getOrDefault(0)
                    _webSyncState.value = _webSyncState.value.copy(
                        isSyncing = false,
                        lastSyncMillis = pushed.serverTimeMs,
                        statusMessage = "Eşitleme tamamlandı (${pushed.pushed} gönderildi, $pulledCount alındı).",
                        errorMessage = null,
                    )
                },
                onFailure = { err ->
                    _webSyncState.value = _webSyncState.value.copy(
                        isSyncing = false,
                        errorMessage = err.message ?: "Eşitleme sırasında hata oluştu.",
                    )
                },
            )
        }
    }

    fun toggleWebAccess(enabled: Boolean) {
        viewModelScope.launch {
            val prefs = repository.getWebSyncPreferencesOnce()
            if (!prefs.isRegistered) {
                if (enabled) enableWebAccess()
                return@launch
            }
            val baseUrl = CloudSyncConfig.normalizeBaseUrl(prefs.baseUrlOverride)
            val token = repository.decryptWebSyncSecret(prefs.encryptedDeviceToken)
            _webSyncState.value = _webSyncState.value.copy(isLoading = true, errorMessage = null)
            val res = cloudSyncService.toggleAccess(baseUrl, prefs.appCode, token, enabled)
            res.fold(
                onSuccess = { actualEnabled ->
                    repository.setWebAccessEnabled(actualEnabled)
                    if (!actualEnabled) {
                        stopSse()
                    }
                    _webSyncState.value = _webSyncState.value.copy(
                        isLoading = false,
                        webAccessEnabled = actualEnabled,
                        statusMessage = if (actualEnabled) "Web erişimi açıldı." else "Web erişimi duraklatıldı.",
                    )
                },
                onFailure = { err ->
                    _webSyncState.value = _webSyncState.value.copy(
                        isLoading = false,
                        errorMessage = err.message ?: "Durum güncellenemedi.",
                    )
                },
            )
        }
    }

    fun rotateWebTotpSecret() {
        viewModelScope.launch {
            val prefs = repository.getWebSyncPreferencesOnce()
            if (!prefs.isRegistered) return@launch
            val baseUrl = CloudSyncConfig.normalizeBaseUrl(prefs.baseUrlOverride)
            val token = repository.decryptWebSyncSecret(prefs.encryptedDeviceToken)
            _webSyncState.value = _webSyncState.value.copy(isLoading = true, errorMessage = null)
            val res = cloudSyncService.rotateTotp(baseUrl, prefs.appCode, token)
            res.fold(
                onSuccess = { rotated ->
                    repository.updateWebSyncTotpSecret(rotated.totpSecretBase32)
                    _webSyncState.value = _webSyncState.value.copy(
                        isLoading = false,
                        totpSecret = rotated.totpSecretBase32,
                        statusMessage = "AUTH anahtarı yenilendi; açık web oturumları kapatıldı.",
                    )
                },
                onFailure = { err ->
                    _webSyncState.value = _webSyncState.value.copy(
                        isLoading = false,
                        errorMessage = err.message ?: "AUTH anahtarı yenilenemedi.",
                    )
                },
            )
        }
    }

    fun revokeAllWebSessions() {
        viewModelScope.launch {
            val prefs = repository.getWebSyncPreferencesOnce()
            if (!prefs.isRegistered) return@launch
            val baseUrl = CloudSyncConfig.normalizeBaseUrl(prefs.baseUrlOverride)
            val token = repository.decryptWebSyncSecret(prefs.encryptedDeviceToken)
            _webSyncState.value = _webSyncState.value.copy(isLoading = true, errorMessage = null)
            val res = cloudSyncService.revokeSessions(baseUrl, prefs.appCode, token)
            res.fold(
                onSuccess = {
                    _webSyncState.value = _webSyncState.value.copy(
                        isLoading = false,
                        statusMessage = "Tüm aktif web oturumları kapatıldı.",
                    )
                },
                onFailure = { err ->
                    _webSyncState.value = _webSyncState.value.copy(
                        isLoading = false,
                        errorMessage = err.message ?: "Oturumlar kapatılamadı.",
                    )
                },
            )
        }
    }

    fun refreshWebStatus() {
        viewModelScope.launch {
            val prefs = repository.getWebSyncPreferencesOnce()
            if (!prefs.isRegistered) return@launch
            val baseUrl = CloudSyncConfig.normalizeBaseUrl(prefs.baseUrlOverride)
            val token = repository.decryptWebSyncSecret(prefs.encryptedDeviceToken)
            _webSyncState.value = _webSyncState.value.copy(isLoading = true, errorMessage = null)
            val res = cloudSyncService.fetchStatus(baseUrl, prefs.appCode, token)
            res.fold(
                onSuccess = { status ->
                    repository.setWebAccessEnabled(status.webAccessEnabled)
                    repository.setWebSyncLinkedEmail(status.linkedEmail)
                    _webSyncState.value = _webSyncState.value.copy(
                        isLoading = false,
                        webAccessEnabled = status.webAccessEnabled,
                        linkedEmail = status.linkedEmail,
                        lastSyncMillis = maxOf(_webSyncState.value.lastSyncMillis, status.lastSyncAtMs),
                        statusMessage = if (status.linked) {
                            "Bağlı hesap: ${status.linkedEmail}"
                        } else {
                            "Henüz eşleştirilmiş web hesabı yok."
                        },
                    )
                },
                onFailure = { err ->
                    _webSyncState.value = _webSyncState.value.copy(
                        isLoading = false,
                        errorMessage = err.message ?: "Bağlantı durumu alınamadı.",
                    )
                },
            )
        }
    }

    private fun scheduleCloudPush() {
        cloudPushJob?.cancel()
        cloudPushJob = viewModelScope.launch {
            delay(900L)
            val prefs = repository.getWebSyncPreferencesOnce()
            if (!prefs.isRegistered || !prefs.webAccessEnabled) return@launch
            if (cloudSyncManager.applyingRemoteChange.get()) return@launch
            val baseUrl = CloudSyncConfig.normalizeBaseUrl(prefs.baseUrlOverride)
            val token = repository.decryptWebSyncSecret(prefs.encryptedDeviceToken)
            if (token.isBlank()) return@launch
            cloudSyncManager.pushAll(baseUrl, prefs.appCode, token)
        }
    }

    private fun scheduleDeletionTombstone(entityType: String, localId: Long) {
        if (localId <= 0L || cloudSyncManager.applyingRemoteChange.get()) return
        viewModelScope.launch {
            val prefs = repository.getWebSyncPreferencesOnce()
            if (!prefs.isRegistered || !prefs.webAccessEnabled) return@launch
            val baseUrl = CloudSyncConfig.normalizeBaseUrl(prefs.baseUrlOverride)
            val token = repository.decryptWebSyncSecret(prefs.encryptedDeviceToken)
            if (token.isBlank()) return@launch
            cloudSyncManager.pushSingleDeletion(baseUrl, prefs.appCode, token, entityType, localId)
        }
    }

    @Volatile
    private var activeSseKey: String = ""

    private fun startSseIfNeeded(baseUrl: String, appCode: String, deviceToken: String) {
        if (appCode.isBlank() || deviceToken.isBlank()) return
        val key = "$baseUrl|$appCode"
        if (sseSupervisorJob?.isActive == true && activeSseKey == key) return
        stopSse()
        activeSseKey = key

        sseSupervisorJob = viewModelScope.launch(Dispatchers.IO) {
            var backoffMs = 2_000L
            while (isActive) {
                val closedSignal = kotlinx.coroutines.CompletableDeferred<Unit>()
                val cancel = cloudSyncService.openEventStream(
                    baseUrl = baseUrl,
                    appCode = appCode,
                    deviceToken = deviceToken,
                    onRecord = { json ->
                        viewModelScope.launch(Dispatchers.IO) {
                            cloudSyncManager.applyRemoteRecordJson(json)
                        }
                    },
                    onPreferences = { json ->
                        viewModelScope.launch(Dispatchers.IO) {
                            cloudSyncManager.applyRemotePreferences(json)
                        }
                    },
                    onState = { connected ->
                        _webSyncState.value = _webSyncState.value.copy(liveConnected = connected)
                        if (connected) {
                            backoffMs = 2_000L
                        } else if (!closedSignal.isCompleted) {
                            closedSignal.complete(Unit)
                        }
                    },
                )
                sseCancelAction = cancel
                try {
                    closedSignal.await()
                } catch (_: kotlinx.coroutines.CancellationException) {
                    cancel()
                    break
                }
                if (!isActive) break
                delay(backoffMs)
                backoffMs = (backoffMs * 2L).coerceAtMost(30_000L)
            }
        }
    }

    private fun stopSse() {
        sseSupervisorJob?.cancel()
        sseSupervisorJob = null
        sseCancelAction?.invoke()
        sseCancelAction = null
        activeSseKey = ""
        _webSyncState.value = _webSyncState.value.copy(liveConnected = false)
    }

    override fun onCleared() {
        cloudPushJob?.cancel()
        stopSse()
        super.onCleared()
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
        internal fun buildFinancialSnapshot(state: VadePlanUiState): String =
            VadePlanStateAssembler.buildFinancialSnapshot(state)

        fun computeIncomeForBillingPeriod(
            incomes: List<IncomeEntity>,
            period: BillingPeriodRange,
        ): Double = VadePlanStateAssembler.computeIncomeForBillingPeriod(incomes, period)
    }
}
