package com.example.data.repository

import com.example.data.BackupManager
import com.example.data.DateUtils
import com.example.data.DebtEditRequest
import com.example.data.DebtRestructuringEngine
import com.example.data.DemoDataSeeder
import com.example.data.InterestCalculator
import com.example.data.MoneyMath
import com.example.data.local.DaoArchiveTransition
import com.example.data.local.GeminiPreferences
import com.example.data.local.GeminiRiskProfile
import com.example.data.local.ReminderPreferences
import com.example.data.local.VadePlanDao
import com.example.data.local.WebSyncPreferences
import com.example.data.model.AiAnalysisHistoryEntity
import com.example.data.model.AmountInputMode
import com.example.data.model.AnnualExpenseCategory
import com.example.data.model.AnnualExpenseEntity
import com.example.data.model.AnnualRecurrence
import com.example.data.model.AppIconStyle
import com.example.data.model.AppThemeMode
import com.example.data.model.CachedExchangeRates
import com.example.data.model.CreditCardStatementMode
import com.example.data.model.CustomInstallmentDraft
import com.example.data.model.DebtCategory
import com.example.data.model.DebtEntity
import com.example.data.model.DebtWithInstallments
import com.example.data.model.ExchangeRateState
import com.example.data.model.ExtendedPreferences
import com.example.data.model.GoalCurrency
import com.example.data.model.IncomeCategory
import com.example.data.model.IncomeEntity
import com.example.data.model.IncomeFrequency
import com.example.data.model.InstallmentEditPatch
import com.example.data.model.InstallmentEntity
import com.example.data.model.LedgerCurrency
import com.example.data.model.LedgerDirection
import com.example.data.model.PersonalLedgerEntity
import com.example.data.model.PlanType
import com.example.data.model.ReminderSettings
import com.example.data.model.SavingsAssetEntity
import com.example.data.model.SavingsAssetType
import com.example.data.model.SavingsGoalEntity
import com.example.data.model.SecurityPreferences
import com.example.data.model.TagUtils
import android.content.Context
import com.example.data.BackupPayload
import com.example.data.PayoffStrategy
import com.example.data.model.AccentPalette
import com.example.data.model.AiResponseTone
import com.example.data.model.BillingCycleMode
import com.example.data.model.BiometricRelockTimeout
import com.example.data.model.CustomTagItem
import com.example.data.model.FontScaleOption
import com.example.data.model.HomeWidgetConfig
import com.example.data.model.ModuleVisibility
import com.example.data.model.NotificationChannelPrefs
import com.example.data.model.PersonalizationPreferences
import com.example.data.model.PrivacyMaskStyle
import com.example.data.model.QuietHoursPrefs
import com.example.data.model.BackupStockPortfolio
import com.example.data.model.BackupStockTransaction
import com.example.data.model.BackupVaultItem
import com.example.data.model.DecryptedVaultItem
import com.example.data.model.SecondaryReferenceCurrency
import com.example.data.model.StartupDestination
import com.example.data.model.StockCurrency
import com.example.data.model.StockMarket
import com.example.data.model.StockPortfolioEntity
import com.example.data.model.StockQuoteCacheEntity
import com.example.data.model.StockSearchResult
import com.example.data.model.StockTransactionEntity
import com.example.data.model.StockTransactionType
import com.example.data.model.UiDensity
import com.example.data.model.VaultCategory
import com.example.data.model.VaultItemEntity
import com.example.data.network.AiAdviceFocus
import com.example.data.network.AiFinancialReport
import com.example.data.network.ExchangeRateService
import com.example.data.network.StockMarketService
import com.example.notifications.ReminderScheduler
import com.example.security.BiometricAuthHelper
import com.example.security.CryptoVault
import com.example.security.SecretDecryptResult
import com.example.security.VaultValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlin.math.roundToLong

enum class ArchiveTransition {
    NONE,
    AUTO_ARCHIVED,
    AUTO_RESTORED,
}

data class InstallmentToggleOutcome(
    val transition: ArchiveTransition = ArchiveTransition.NONE,
    val debtTitle: String = "",
)

class DebtRepository(
    private val dao: VadePlanDao,
    private val reminderPreferences: ReminderPreferences,
    private val exchangeRateService: ExchangeRateService = ExchangeRateService(),
    private val stockMarketService: StockMarketService = StockMarketService(),
    private val cryptoVault: CryptoVault = CryptoVault(),
) {
    val debtsWithInstallments: Flow<List<DebtWithInstallments>> =
        dao.observeDebtsWithInstallments()

    val allIncomes: Flow<List<IncomeEntity>> = dao.observeAllIncomes()

    val allSavingsGoals: Flow<List<SavingsGoalEntity>> = dao.observeAllSavingsGoals()

    val allPersonalLedger: Flow<List<PersonalLedgerEntity>> = dao.observePersonalLedger()

    val allAnnualExpenses: Flow<List<AnnualExpenseEntity>> = dao.observeAnnualExpenses()

    val allSavingsAssets: Flow<List<SavingsAssetEntity>> = dao.observeAllSavingsAssets()

    val allVaultItems: Flow<List<VaultItemEntity>> = dao.observeVaultItems()

    val allStockPortfolios: Flow<List<StockPortfolioEntity>> = dao.observeStockPortfolios()

    val allStockTransactions: Flow<List<StockTransactionEntity>> = dao.observeAllStockTransactions()

    val allStockQuotes: Flow<List<StockQuoteCacheEntity>> = dao.observeStockQuoteCache()

    val reminderSettings: Flow<ReminderSettings> = reminderPreferences.settingsFlow

    val securityPreferences: Flow<SecurityPreferences> = reminderPreferences.securityPrefsFlow

    val extendedPreferences: Flow<ExtendedPreferences> = reminderPreferences.extendedPrefsFlow

    val personalizationPreferences: Flow<PersonalizationPreferences> =
        reminderPreferences.personalizationFlow

    val cachedExchangeRates: Flow<CachedExchangeRates?> = reminderPreferences.cachedRatesFlow

    val geminiPreferences: Flow<GeminiPreferences> = reminderPreferences.geminiPrefsFlow

    val aiAnalysisHistory: Flow<List<AiAnalysisHistoryEntity>> = dao.observeAiAnalysisHistory()

    fun observeDebt(debtId: Long): Flow<DebtWithInstallments?> =
        dao.observeDebtWithInstallments(debtId)

    fun observeVaultItemsForDebt(debtId: Long): Flow<List<VaultItemEntity>> =
        dao.observeVaultItemsForDebt(debtId)

    fun observeVaultItemsForAnnualExpense(annualExpenseId: Long): Flow<List<VaultItemEntity>> =
        dao.observeVaultItemsForAnnualExpense(annualExpenseId)

    suspend fun getAllDebtsOnce(): List<DebtWithInstallments> =
        dao.getAllDebtsWithInstallmentsOnce()

    suspend fun getAllPersonalLedgerOnce(): List<PersonalLedgerEntity> =
        dao.getAllPersonalLedgerOnce()

    suspend fun getAllAnnualExpensesOnce(): List<AnnualExpenseEntity> =
        dao.getAllAnnualExpensesOnce()

    suspend fun getReminderSettingsOnce(): ReminderSettings =
        reminderPreferences.getSettingsOnce()

    suspend fun getExtendedPreferencesOnce(): ExtendedPreferences =
        reminderPreferences.getExtendedPrefsOnce()

    suspend fun getPersonalizationOnce(): PersonalizationPreferences =
        reminderPreferences.getPersonalizationOnce()

    suspend fun updateReminderSettings(settings: ReminderSettings) {
        reminderPreferences.updateSettings(settings)
    }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        reminderPreferences.setBiometricLockEnabled(enabled)
    }

    suspend fun setPrivacyModeEnabled(enabled: Boolean) {
        reminderPreferences.setPrivacyModeEnabled(enabled)
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        reminderPreferences.setThemeMode(mode)
    }

    suspend fun setAccentPalette(palette: AccentPalette) =
        reminderPreferences.setAccentPalette(palette)

    suspend fun setUseDynamicColor(enabled: Boolean) =
        reminderPreferences.setUseDynamicColor(enabled)

    suspend fun setUiDensity(density: UiDensity) =
        reminderPreferences.setUiDensity(density)

    suspend fun setFontScale(scale: FontScaleOption) =
        reminderPreferences.setFontScale(scale)

    suspend fun setShowDecimals(show: Boolean) =
        reminderPreferences.setShowDecimals(show)

    suspend fun setSecondaryCurrency(currency: SecondaryReferenceCurrency) =
        reminderPreferences.setSecondaryCurrency(currency)

    suspend fun setStartupDestination(destination: StartupDestination) =
        reminderPreferences.setStartupDestination(destination)

    suspend fun setDefaultFinanceSegmentName(segmentName: String) =
        reminderPreferences.setDefaultFinanceSegmentName(segmentName)

    suspend fun saveLastVisited(tabName: String, segmentName: String) =
        reminderPreferences.saveLastVisited(tabName, segmentName)

    suspend fun setHomeWidgets(widgets: List<HomeWidgetConfig>) =
        reminderPreferences.setHomeWidgets(widgets)

    suspend fun setModuleVisibility(visibility: ModuleVisibility) =
        reminderPreferences.setModuleVisibility(visibility)

    suspend fun setGoldSpreadPercent(spreadPercent: Double) =
        reminderPreferences.setGoldSpreadPercent(spreadPercent)

    suspend fun setAnimationsEnabled(enabled: Boolean) =
        reminderPreferences.setAnimationsEnabled(enabled)

    suspend fun setHapticsEnabled(enabled: Boolean) =
        reminderPreferences.setHapticsEnabled(enabled)

    suspend fun setBillingCycleMode(mode: BillingCycleMode) =
        reminderPreferences.setBillingCycleMode(mode)

    suspend fun setDtiThresholds(warningPercent: Int, criticalPercent: Int) =
        reminderPreferences.setDtiThresholds(warningPercent, criticalPercent)

    suspend fun setDefaultSimulatorStrategy(strategy: PayoffStrategy) =
        reminderPreferences.setDefaultSimulatorStrategy(strategy)

    suspend fun setDefaultDebtCategory(category: DebtCategory) =
        reminderPreferences.setDefaultDebtCategory(category)

    suspend fun setCustomTags(tags: List<CustomTagItem>) =
        reminderPreferences.setCustomTags(tags)

    suspend fun setFavoriteInstitutions(institutions: List<String>) =
        reminderPreferences.setFavoriteInstitutions(institutions)

    suspend fun setNotificationChannels(channels: NotificationChannelPrefs) =
        reminderPreferences.setNotificationChannels(channels)

    suspend fun setQuietHours(quietHours: QuietHoursPrefs) =
        reminderPreferences.setQuietHours(quietHours)

    suspend fun setBiometricRelockTimeout(timeout: BiometricRelockTimeout) =
        reminderPreferences.setBiometricRelockTimeout(timeout)

    suspend fun setPrivacyMaskStyle(style: PrivacyMaskStyle) =
        reminderPreferences.setPrivacyMaskStyle(style)

    suspend fun setScreenshotProtectionEnabled(enabled: Boolean) =
        reminderPreferences.setScreenshotProtectionEnabled(enabled)

    suspend fun recordBackupTimestamp(timestampMillis: Long = System.currentTimeMillis()) =
        reminderPreferences.recordBackupTimestamp(timestampMillis)

    suspend fun setAiResponseTone(tone: AiResponseTone) =
        reminderPreferences.setAiResponseTone(tone)

    suspend fun setDefaultAiFocus(focus: AiAdviceFocus) =
        reminderPreferences.setDefaultAiFocus(focus)

    suspend fun setWeeklyDigestEnabled(enabled: Boolean) {
        reminderPreferences.setWeeklyDigestEnabled(enabled)
    }

    suspend fun setCustomPaydayOfMonth(day: Int?) {
        reminderPreferences.setCustomPaydayOfMonth(day)
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        reminderPreferences.setOnboardingCompleted(completed)
    }

    suspend fun setDemoModeActive(active: Boolean) {
        reminderPreferences.setDemoModeActive(active)
    }

    suspend fun setAppIconStyle(style: AppIconStyle) {
        reminderPreferences.setAppIconStyle(style)
    }

    suspend fun setCustomAppName(name: String) {
        reminderPreferences.setCustomAppName(name)
    }

    suspend fun setCustomAppIconPath(path: String) {
        reminderPreferences.setCustomAppIconPath(path)
    }

    suspend fun seedDemoPortfolio() {
        DemoDataSeeder.seed(this)
        reminderPreferences.setDemoModeActive(true)
    }

    suspend fun clearDemoPortfolio() {
        DemoDataSeeder.clear(this)
        reminderPreferences.setDemoModeActive(false)
    }

    suspend fun getGeminiPreferencesOnce(): GeminiPreferences =
        reminderPreferences.getGeminiPrefsOnce()

    suspend fun saveGeminiApiKey(apiKey: String) {
        reminderPreferences.saveGeminiApiKey(apiKey)
    }

    suspend fun saveGeminiModel(modelName: String) {
        reminderPreferences.saveGeminiModel(modelName)
    }

    suspend fun saveGeminiAvailableModels(models: List<String>) {
        reminderPreferences.saveGeminiAvailableModels(models)
    }

    suspend fun saveCachedGeminiReport(rawJson: String, focusKey: String, timestampMillis: Long) {
        reminderPreferences.saveCachedGeminiReport(rawJson, focusKey, timestampMillis)
    }

    suspend fun saveGeminiUserProfile(profileNote: String, riskProfile: GeminiRiskProfile) {
        reminderPreferences.saveGeminiUserProfile(profileNote, riskProfile)
    }

    suspend fun saveAiAnalysisHistory(report: AiFinancialReport): Long {
        return dao.insertAiAnalysisHistory(
            AiAnalysisHistoryEntity(
                createdAtMillis = report.generatedAtMillis,
                focusKey = report.focus.key,
                modelUsed = report.modelUsed,
                headline = report.headline,
                riskLevel = report.riskLevel,
                reportJson = report.toStorageJson(),
            )
        )
    }

    suspend fun getRecentAiAnalysesOnce(limit: Int = 3): List<AiAnalysisHistoryEntity> =
        dao.getRecentAiAnalysesOnce(limit)

    suspend fun deleteAiAnalysisHistory(entryId: Long) {
        dao.deleteAiAnalysisHistoryById(entryId)
    }

    suspend fun clearCachedGeminiReport() {
        reminderPreferences.clearCachedGeminiReport()
    }

    suspend fun migrateOrRepairStoredApiKey() {
        reminderPreferences.migrateOrRepairStoredApiKey()
    }

    suspend fun createDebtWithSchedule(
        title: String,
        institution: String,
        category: DebtCategory,
        planType: PlanType,
        amountValue: Double,
        amountInputMode: AmountInputMode,
        installmentCount: Int,
        firstDueDateEpochDay: Long,
        reminderDaysBefore: Int,
        isAutoPay: Boolean = false,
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
        customInstallments: List<CustomInstallmentDraft> = emptyList(),
    ): Long {
        val sanitizedCustom = if (planType == PlanType.INSTALLMENT && customInstallments.isNotEmpty()) {
            customInstallments.take(240).map { draft ->
                CustomInstallmentDraft(
                    amount = MoneyMath.round2Double(MoneyMath.nonNegative(draft.amount)),
                    dueDateEpochDay = draft.dueDateEpochDay,
                )
            }
        } else {
            emptyList()
        }
        val count = when {
            sanitizedCustom.isNotEmpty() -> sanitizedCustom.size.coerceIn(1, 240)
            planType == PlanType.SINGLE_DEADLINE -> 1
            planType == PlanType.MONTHLY_RECURRING -> 1
            else -> installmentCount.coerceIn(1, 240)
        }
        val cleanRate = if (category == DebtCategory.SUBSCRIPTION_BILL) 0.0 else monthlyInterestRate.coerceAtLeast(0.0)
        val safeOriginalTerm = when {
            planType != PlanType.INSTALLMENT -> count
            originalTermMonths >= count -> originalTermMonths.coerceIn(1, 360)
            else -> count
        }
        val safePriorPaid = if (planType == PlanType.INSTALLMENT) {
            priorPaidInstallments.coerceIn(0, (safeOriginalTerm - count).coerceAtLeast(0))
        } else {
            0
        }

        val isPendingCreditCard = category == DebtCategory.CREDIT_CARD &&
            planType == PlanType.MONTHLY_RECURRING

        val perInstallmentAmount: Double
        val totalDebtAmount: Double
        val storedPrincipal: Double

        when {
            sanitizedCustom.isNotEmpty() -> {
                val customSumBd = sanitizedCustom.fold(MoneyMath.ZERO) { acc, item ->
                    MoneyMath.add(acc, MoneyMath.bd(item.amount))
                }
                totalDebtAmount = MoneyMath.round2Double(customSumBd)
                perInstallmentAmount = MoneyMath.round2Double(MoneyMath.div(customSumBd, MoneyMath.bd(count)))
                storedPrincipal = roundTwoDecimals(principalAmount.coerceAtLeast(0.0))
            }
            isPendingCreditCard && creditCardStatementMode == CreditCardStatementMode.PENDING_STATEMENT -> {
                perInstallmentAmount = 0.0
                totalDebtAmount = 0.0
                storedPrincipal = 0.0
            }
            isPendingCreditCard && creditCardStatementMode == CreditCardStatementMode.CURRENT_KNOWN -> {
                perInstallmentAmount = roundTwoDecimals(amountValue.coerceAtLeast(0.0))
                totalDebtAmount = perInstallmentAmount
                storedPrincipal = perInstallmentAmount
            }
            planType == PlanType.SINGLE_DEADLINE -> {
                perInstallmentAmount = roundTwoDecimals(amountValue)
                totalDebtAmount = perInstallmentAmount
                storedPrincipal = if (principalAmount > 0.0) roundTwoDecimals(principalAmount) else perInstallmentAmount
            }
            planType == PlanType.MONTHLY_RECURRING -> {
                perInstallmentAmount = roundTwoDecimals(amountValue.coerceAtLeast(0.0))
                totalDebtAmount = perInstallmentAmount
                storedPrincipal = if (principalAmount > 0.0) roundTwoDecimals(principalAmount) else perInstallmentAmount
            }
            else -> {
                when (amountInputMode) {
                    AmountInputMode.PRINCIPAL_WITH_INTEREST -> {
                        val loanCalc = InterestCalculator.calculateForwardLoan(
                            principalAmount = amountValue,
                            monthlyInterestRatePercent = cleanRate,
                            totalTermMonths = safeOriginalTerm,
                            remainingTermMonths = count,
                            includeKkdfBsmv = false,
                        )
                        perInstallmentAmount = loanCalc.monthlyInstallment
                        totalDebtAmount = roundTwoDecimals(loanCalc.remainingRepayment)
                        storedPrincipal = roundTwoDecimals(amountValue)
                    }
                    AmountInputMode.PER_INSTALLMENT -> {
                        perInstallmentAmount = roundTwoDecimals(amountValue)
                        totalDebtAmount = roundTwoDecimals(perInstallmentAmount * count)
                        storedPrincipal = roundTwoDecimals(principalAmount.coerceAtLeast(0.0))
                    }
                    AmountInputMode.TOTAL_DEBT,
                    AmountInputMode.CUSTOM_SCHEDULE -> {
                        totalDebtAmount = roundTwoDecimals(amountValue)
                        perInstallmentAmount = roundTwoDecimals(totalDebtAmount / count)
                        storedPrincipal = roundTwoDecimals(principalAmount.coerceAtLeast(0.0))
                    }
                }
            }
        }

        val effectiveFirstDueEpochDay = if (sanitizedCustom.isNotEmpty()) {
            sanitizedCustom.minOf { it.dueDateEpochDay }
        } else {
            firstDueDateEpochDay
        }
        val maturityEpochDay = if (sanitizedCustom.isNotEmpty()) {
            sanitizedCustom.maxOf { it.dueDateEpochDay }
        } else {
            DateUtils.addMonths(firstDueDateEpochDay, count - 1)
        }
        val hasRenewal = renewalDateEpochDay != null && renewalCategory != null
        val debt = DebtEntity(
            title = title.trim(),
            institution = institution.trim(),
            category = category,
            planType = planType,
            totalAmount = totalDebtAmount,
            installmentCount = count,
            firstDueDateEpochDay = effectiveFirstDueEpochDay,
            maturityDateEpochDay = maturityEpochDay,
            reminderDaysBefore = reminderDaysBefore.coerceIn(0, 14),
            isAutoPay = isAutoPay,
            tags = TagUtils.serializeTags(tags),
            notes = notes.trim(),
            renewalPolicyType = if (hasRenewal) renewalCategory?.name.orEmpty() else "",
            renewalDateEpochDay = if (hasRenewal) renewalDateEpochDay else null,
            renewalWarningDaysBefore = if (hasRenewal) {
                if (renewalWarningDaysBefore > 0) renewalWarningDaysBefore else (renewalCategory?.legalRenewalWindowDays ?: 0)
            } else {
                0
            },
            principalAmount = storedPrincipal,
            monthlyInterestRate = cleanRate,
            includeKkdfBsmv = false,
            originalTermMonths = safeOriginalTerm,
            priorPaidInstallments = safePriorPaid,
        )

        val forwardSchedule = if (sanitizedCustom.isEmpty() &&
            planType == PlanType.INSTALLMENT &&
            amountInputMode == AmountInputMode.PRINCIPAL_WITH_INTEREST
        ) {
            InterestCalculator.calculateForwardLoan(
                principalAmount = storedPrincipal,
                monthlyInterestRatePercent = cleanRate,
                totalTermMonths = safeOriginalTerm,
                remainingTermMonths = count,
                includeKkdfBsmv = false,
            ).remainingSchedule
        } else {
            emptyList()
        }

        return dao.insertDebtWithInstallments(debt) { generatedDebtId ->
            if (sanitizedCustom.isNotEmpty()) {
                sanitizedCustom.mapIndexed { idx, draft ->
                    InstallmentEntity(
                        debtId = generatedDebtId,
                        installmentNumber = idx + 1,
                        totalInstallments = count,
                        amount = draft.amount,
                        dueDateEpochDay = draft.dueDateEpochDay,
                        isPaid = false,
                        paidAtMillis = null,
                        isAmountPending = false,
                    )
                }
            } else {
                (0 until count).map { idx ->
                    val isLast = idx == count - 1
                    val pending = when {
                        isPendingCreditCard && creditCardStatementMode == CreditCardStatementMode.PENDING_STATEMENT -> true
                        isPendingCreditCard && creditCardStatementMode == CreditCardStatementMode.CURRENT_KNOWN -> idx > 0
                        else -> false
                    }
                    val amt = when {
                        pending -> 0.0
                        isPendingCreditCard && creditCardStatementMode == CreditCardStatementMode.CURRENT_KNOWN -> perInstallmentAmount
                        forwardSchedule.isNotEmpty() -> forwardSchedule.getOrNull(idx)?.payment ?: perInstallmentAmount
                        planType == PlanType.INSTALLMENT &&
                            (amountInputMode == AmountInputMode.TOTAL_DEBT || amountInputMode == AmountInputMode.CUSTOM_SCHEDULE) &&
                            isLast -> {
                            val assignedSoFar = perInstallmentAmount * (count - 1)
                            roundTwoDecimals((totalDebtAmount - assignedSoFar).coerceAtLeast(0.01))
                        }
                        else -> perInstallmentAmount
                    }
                    InstallmentEntity(
                        debtId = generatedDebtId,
                        installmentNumber = idx + 1,
                        totalInstallments = count,
                        amount = amt,
                        dueDateEpochDay = DateUtils.addMonths(firstDueDateEpochDay, idx),
                        isPaid = false,
                        paidAtMillis = null,
                        isAmountPending = pending,
                    )
                }
            }
        }
    }

    suspend fun updateDebtWithSchedule(
        debtId: Long,
        request: DebtEditRequest,
    ): Boolean {
        val existing = dao.getDebtWithInstallmentsByIdOnce(debtId) ?: return false
        val plan = DebtRestructuringEngine.buildPlan(existing, request)
        if (plan.shouldUpdateInstallments) {
            dao.updateDebtAndRestructureInstallments(
                updatedDebt = plan.updatedDebt,
                updatedPaidInstallments = plan.updatedPaidInstallments,
                newUnpaidInstallments = plan.newUnpaidInstallments,
                replaceAll = plan.replaceAll,
            )
        } else {
            dao.updateDebt(plan.updatedDebt)
        }
        return true
    }

    suspend fun toggleInstallmentPaid(
        installmentId: Long,
        markPaid: Boolean,
        currentRates: ExchangeRateState? = null,
    ): InstallmentToggleOutcome {
        val snap = if (markPaid) resolveRateSnapshot(currentRates) else null
        val result = dao.toggleInstallmentPaidTransaction(
            installmentId = installmentId,
            markPaid = markPaid,
            paidAtMillis = if (markPaid) System.currentTimeMillis() else null,
            todayEpochDay = DateUtils.todayEpochDay(),
            usdRate = snap?.usd,
            eurRate = snap?.eur,
            goldGramRate = snap?.goldGram,
            goldQuarterRate = snap?.goldQuarter,
        )
        return result.toOutcome()
    }

    suspend fun snoozeInstallmentByDays(installmentId: Long, days: Long = 1L): Boolean {
        val existing = dao.getInstallmentByIdOnce(installmentId) ?: return false
        dao.updateInstallmentDueDate(installmentId, existing.dueDateEpochDay + days)
        resyncDebtSummaryDatesAndTotal(existing.debtId)
        return true
    }

    suspend fun restoreInstallmentDueDate(installmentId: Long, dueDateEpochDay: Long): Boolean {
        val existing = dao.getInstallmentByIdOnce(installmentId) ?: return false
        dao.updateInstallmentDueDate(installmentId, dueDateEpochDay)
        resyncDebtSummaryDatesAndTotal(existing.debtId)
        return true
    }

    suspend fun updateInstallment(
        installmentId: Long,
        newAmount: Double,
        newDueDateEpochDay: Long,
        markPaid: Boolean = false,
        currentRates: ExchangeRateState? = null,
    ): InstallmentToggleOutcome {
        val snap = if (markPaid) resolveRateSnapshot(currentRates) else null
        val result = dao.updateInstallmentTransaction(
            installmentId = installmentId,
            newAmount = newAmount,
            newDueDateEpochDay = newDueDateEpochDay,
            markPaid = markPaid,
            paidAtMillis = if (markPaid) System.currentTimeMillis() else null,
            todayEpochDay = DateUtils.todayEpochDay(),
            usdRate = snap?.usd,
            eurRate = snap?.eur,
            goldGramRate = snap?.goldGram,
            goldQuarterRate = snap?.goldQuarter,
        )
        return result.toOutcome()
    }

    suspend fun updateInstallmentsBatch(
        debtId: Long,
        patches: List<InstallmentEditPatch>,
    ): Boolean = dao.updateInstallmentsBatchTransaction(debtId, patches)

    private fun DaoArchiveTransition.toOutcome(): InstallmentToggleOutcome = when (transitionCode) {
        DaoArchiveTransition.CODE_AUTO_ARCHIVED ->
            InstallmentToggleOutcome(ArchiveTransition.AUTO_ARCHIVED, debtTitle)
        DaoArchiveTransition.CODE_AUTO_RESTORED ->
            InstallmentToggleOutcome(ArchiveTransition.AUTO_RESTORED, debtTitle)
        else -> InstallmentToggleOutcome()
    }

    private suspend fun resyncDebtSummaryDatesAndTotal(debtId: Long) {
        val allForDebt = dao.getInstallmentsForDebtOnce(debtId)
        if (allForDebt.isEmpty()) return
        val updatedTotal = roundTwoDecimals(allForDebt.sumOf { it.amount })
        val updatedFirstDue = allForDebt.minOf { it.dueDateEpochDay }
        val updatedMaturity = allForDebt.maxOf { it.dueDateEpochDay }
        dao.updateDebtSummaryDatesAndTotal(
            debtId = debtId,
            totalAmount = updatedTotal,
            firstDueDateEpochDay = updatedFirstDue,
            maturityDateEpochDay = updatedMaturity,
        )
    }

    private suspend fun resolveRateSnapshot(currentRates: ExchangeRateState?): QuadRates {
        val cached = reminderPreferences.getCachedRatesOnce()
        val usd = currentRates?.usdToTry?.takeIf { it > 0.0 }
            ?: cached?.usdToTry?.takeIf { it > 0.0 }
        val eur = currentRates?.eurToTry?.takeIf { it > 0.0 }
            ?: cached?.eurToTry?.takeIf { it > 0.0 }
        val goldGram = currentRates?.goldGramTry?.takeIf { it > 0.0 }
            ?: cached?.goldGramTry?.takeIf { it > 0.0 }
        val goldQuarter = currentRates?.goldQuarterTry?.takeIf { it > 0.0 }
            ?: goldGram?.let { it * LedgerCurrency.QUARTER_GOLD_GRAMS }
        return QuadRates(
            usd = usd?.let { roundTwoDecimals(it) },
            eur = eur?.let { roundTwoDecimals(it) },
            goldGram = goldGram?.let { roundTwoDecimals(it) },
            goldQuarter = goldQuarter?.let { roundTwoDecimals(it) },
        )
    }

    suspend fun updateDebtArchiveRates(
        debtId: Long,
        archivedAtEpochDay: Long?,
        usdRate: Double?,
        eurRate: Double?,
        goldGramRate: Double?,
        goldQuarterRate: Double?,
    ) {
        val dwi = dao.getDebtWithInstallmentsByIdOnce(debtId) ?: return
        val debt = dwi.debt
        dao.updateDebtArchiveState(
            debtId = debt.id,
            isArchived = debt.isArchived,
            archivedAtEpochDay = archivedAtEpochDay ?: debt.archivedAtEpochDay ?: DateUtils.todayEpochDay(),
            archivedUsdRate = usdRate?.takeIf { it > 0.0 }?.let { roundTwoDecimals(it) },
            archivedEurRate = eurRate?.takeIf { it > 0.0 }?.let { roundTwoDecimals(it) },
            archivedGoldGramRate = goldGramRate?.takeIf { it > 0.0 }?.let { roundTwoDecimals(it) },
            archivedGoldQuarterRate = goldQuarterRate?.takeIf { it > 0.0 }?.let { roundTwoDecimals(it) },
        )
    }

    suspend fun setDebtArchived(
        debtId: Long,
        archived: Boolean,
        currentRates: ExchangeRateState? = null,
    ) {
        val dwi = dao.getDebtWithInstallmentsByIdOnce(debtId) ?: return
        val debt = dwi.debt
        if (archived) {
            val snap = resolveRateSnapshot(currentRates)
            dao.updateDebtArchiveState(
                debtId = debt.id,
                isArchived = true,
                archivedAtEpochDay = debt.archivedAtEpochDay ?: DateUtils.todayEpochDay(),
                archivedUsdRate = debt.archivedUsdRate ?: snap.usd,
                archivedEurRate = debt.archivedEurRate ?: snap.eur,
                archivedGoldGramRate = debt.archivedGoldGramRate ?: snap.goldGram,
                archivedGoldQuarterRate = debt.archivedGoldQuarterRate ?: snap.goldQuarter,
            )
        } else {
            dao.updateDebtArchiveState(
                debtId = debt.id,
                isArchived = false,
                archivedAtEpochDay = debt.archivedAtEpochDay,
                archivedUsdRate = debt.archivedUsdRate,
                archivedEurRate = debt.archivedEurRate,
                archivedGoldGramRate = debt.archivedGoldGramRate,
                archivedGoldQuarterRate = debt.archivedGoldQuarterRate,
            )
        }
    }

    private data class QuadRates(
        val usd: Double?,
        val eur: Double?,
        val goldGram: Double?,
        val goldQuarter: Double?,
    )

    suspend fun addNextRecurringCycle(debtId: Long): Boolean =
        dao.addNextRecurringCycleTransaction(debtId)

    suspend fun updateDebtRenewal(
        debtId: Long,
        renewalCategory: AnnualExpenseCategory?,
        renewalDateEpochDay: Long?,
        renewalWarningDaysBefore: Int,
    ) {
        val hasRenewal = renewalCategory != null && renewalDateEpochDay != null
        dao.updateDebtRenewal(
            debtId = debtId,
            renewalPolicyType = if (hasRenewal) renewalCategory?.name.orEmpty() else "",
            renewalDateEpochDay = if (hasRenewal) renewalDateEpochDay else null,
            renewalWarningDaysBefore = if (hasRenewal) {
                if (renewalWarningDaysBefore > 0) renewalWarningDaysBefore else (renewalCategory?.legalRenewalWindowDays ?: 0)
            } else {
                0
            },
        )
    }

    suspend fun updateDebtInterest(
        debtId: Long,
        principalAmount: Double,
        monthlyInterestRate: Double,
        includeKkdfBsmv: Boolean,
        originalTermMonths: Int,
        priorPaidInstallments: Int,
    ) {
        dao.updateDebtInterest(
            debtId = debtId,
            principalAmount = roundTwoDecimals(principalAmount.coerceAtLeast(0.0)),
            monthlyInterestRate = monthlyInterestRate.coerceAtLeast(0.0),
            includeKkdfBsmv = false,
            originalTermMonths = originalTermMonths.coerceAtLeast(0),
            priorPaidInstallments = priorPaidInstallments.coerceAtLeast(0),
        )
    }

    suspend fun deleteDebt(debtId: Long) {
        dao.deleteDebtById(debtId)
    }

    suspend fun addIncome(
        title: String,
        source: String,
        category: IncomeCategory,
        frequency: IncomeFrequency,
        amount: Double,
        dateEpochDay: Long,
        notes: String,
    ): Long {
        val income = IncomeEntity(
            title = title.trim(),
            source = source.trim(),
            category = category,
            frequency = frequency,
            amount = roundTwoDecimals(amount),
            dateEpochDay = dateEpochDay,
            isActive = true,
            notes = notes.trim(),
        )
        return dao.insertIncome(income)
    }

    suspend fun updateIncome(
        existing: IncomeEntity,
        title: String,
        source: String,
        category: IncomeCategory,
        frequency: IncomeFrequency,
        amount: Double,
        dateEpochDay: Long,
        notes: String,
    ) {
        dao.updateIncome(
            existing.copy(
                title = title.trim(),
                source = source.trim(),
                category = category,
                frequency = frequency,
                amount = roundTwoDecimals(amount),
                dateEpochDay = dateEpochDay,
                notes = notes.trim(),
            )
        )
    }

    suspend fun setIncomeActive(incomeId: Long, isActive: Boolean) {
        dao.setIncomeActive(incomeId, isActive)
    }

    suspend fun deleteIncome(incomeId: Long) {
        dao.deleteIncomeById(incomeId)
    }

    suspend fun addSavingsGoal(
        title: String,
        currency: GoalCurrency,
        targetAmount: Double,
        currentAmount: Double,
        targetDateEpochDay: Long?,
        notes: String,
    ): Long {
        val goal = SavingsGoalEntity(
            title = title.trim(),
            currency = currency,
            targetAmount = roundTwoDecimals(targetAmount),
            currentAmount = roundTwoDecimals(currentAmount.coerceAtLeast(0.0)),
            targetDateEpochDay = targetDateEpochDay,
            notes = notes.trim(),
        )
        return dao.insertSavingsGoal(goal)
    }

    suspend fun updateSavingsGoal(
        existing: SavingsGoalEntity,
        title: String,
        currency: GoalCurrency,
        targetAmount: Double,
        currentAmount: Double,
        targetDateEpochDay: Long?,
        notes: String,
    ) {
        dao.updateSavingsGoal(
            existing.copy(
                title = title.trim(),
                currency = currency,
                targetAmount = roundTwoDecimals(targetAmount),
                currentAmount = roundTwoDecimals(currentAmount.coerceAtLeast(0.0)),
                targetDateEpochDay = targetDateEpochDay,
                notes = notes.trim(),
            )
        )
    }

    suspend fun addContributionToGoal(goal: SavingsGoalEntity, delta: Double) {
        dao.incrementGoalAmount(goal.id, roundTwoDecimals(delta))
    }

    suspend fun deleteSavingsGoal(goalId: Long) {
        dao.deleteSavingsGoalById(goalId)
    }

    // Personal Ledger CRUD
    suspend fun addPersonalLedger(
        personName: String,
        direction: LedgerDirection,
        currency: LedgerCurrency,
        amount: Double,
        dueDateEpochDay: Long?,
        notes: String,
    ): Long {
        return dao.insertPersonalLedger(
            PersonalLedgerEntity(
                personName = personName.trim(),
                direction = direction,
                currency = currency,
                amount = roundTwoDecimals(amount),
                dueDateEpochDay = dueDateEpochDay,
                isSettled = false,
                notes = notes.trim(),
            )
        )
    }

    suspend fun updatePersonalLedger(
        existing: PersonalLedgerEntity,
        personName: String,
        direction: LedgerDirection,
        currency: LedgerCurrency,
        amount: Double,
        dueDateEpochDay: Long?,
        notes: String,
    ) {
        dao.updatePersonalLedger(
            existing.copy(
                personName = personName.trim(),
                direction = direction,
                currency = currency,
                amount = roundTwoDecimals(amount),
                dueDateEpochDay = dueDateEpochDay,
                notes = notes.trim(),
            )
        )
    }

    suspend fun setPersonalLedgerSettled(entryId: Long, settled: Boolean) {
        dao.setPersonalLedgerSettled(entryId, settled)
    }

    suspend fun deletePersonalLedger(entryId: Long) {
        dao.deletePersonalLedgerById(entryId)
    }

    // Annual / Periodic Expenses & Insurance Policies CRUD
    suspend fun addAnnualExpense(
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
    ): Long {
        return dao.insertAnnualExpense(
            AnnualExpenseEntity(
                title = title.trim(),
                category = category,
                recurrence = recurrence,
                amount = roundTwoDecimals(amount),
                nextDueDateEpochDay = nextDueDateEpochDay,
                warningDaysBefore = if (warningDaysBefore > 0) warningDaysBefore else category.legalRenewalWindowDays,
                tags = TagUtils.serializeTags(tags),
                notes = notes.trim(),
                installmentCount = installmentCount.coerceIn(1, 24),
                companyName = companyName.trim(),
            )
        )
    }

    suspend fun updateAnnualExpense(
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
    ) {
        dao.updateAnnualExpense(
            existing.copy(
                title = title.trim(),
                category = category,
                recurrence = recurrence,
                amount = roundTwoDecimals(amount),
                nextDueDateEpochDay = nextDueDateEpochDay,
                warningDaysBefore = if (warningDaysBefore > 0) warningDaysBefore else category.legalRenewalWindowDays,
                tags = TagUtils.serializeTags(tags),
                notes = notes.trim(),
                installmentCount = installmentCount.coerceIn(1, 24),
                companyName = companyName.trim(),
            )
        )
    }

    suspend fun renewAnnualExpense(
        existing: AnnualExpenseEntity,
        newDueDateEpochDay: Long,
        newAmount: Double,
        newInstallmentCount: Int,
        newCompanyName: String = existing.companyName,
    ): AnnualExpenseEntity {
        dao.updateAnnualExpense(
            existing.copy(
                nextDueDateEpochDay = newDueDateEpochDay,
                amount = roundTwoDecimals(newAmount),
                installmentCount = newInstallmentCount.coerceIn(1, 24),
                companyName = newCompanyName.trim(),
            )
        )
        return existing
    }

    suspend fun restoreAnnualExpenseSnapshot(previous: AnnualExpenseEntity) {
        dao.updateAnnualExpense(previous)
    }

    suspend fun markAnnualExpensePaidAndAdvance(expense: AnnualExpenseEntity): Long {
        val anchorDay = DateUtils.toDateParts(expense.nextDueDateEpochDay).day
        val nextDue = DateUtils.addMonthsAnchored(
            anchorDay = anchorDay,
            fromEpochDay = expense.nextDueDateEpochDay,
            monthsToAdd = expense.recurrence.monthsPerCycle,
        )
        dao.updateAnnualExpenseDueDate(expense.id, nextDue)
        return nextDue
    }

    suspend fun restoreAnnualExpenseDueDate(expenseId: Long, previousDueDateEpochDay: Long) {
        dao.updateAnnualExpenseDueDate(expenseId, previousDueDateEpochDay)
    }

    suspend fun deleteAnnualExpense(expenseId: Long) {
        dao.deleteAnnualExpenseById(expenseId)
    }

    // Savings Assets (Gold, Silver, Platinum, Jewelry, FX & Cash) CRUD
    suspend fun addSavingsAsset(
        title: String,
        assetType: SavingsAssetType,
        quantity: Double,
        purchaseUnitPriceTry: Double?,
        customUnitPriceTry: Double?,
        locationOrCustody: String,
        notes: String,
    ): Long {
        return dao.insertSavingsAsset(
            SavingsAssetEntity(
                title = title.trim(),
                assetType = assetType,
                quantity = roundFourDecimals(quantity.coerceAtLeast(0.0)),
                purchaseUnitPriceTry = purchaseUnitPriceTry?.takeIf { it > 0.0 }?.let { roundTwoDecimals(it) },
                customUnitPriceTry = customUnitPriceTry?.takeIf { it > 0.0 }?.let { roundTwoDecimals(it) },
                locationOrCustody = locationOrCustody.trim(),
                notes = notes.trim(),
            )
        )
    }

    suspend fun updateSavingsAsset(
        existing: SavingsAssetEntity,
        title: String,
        assetType: SavingsAssetType,
        quantity: Double,
        purchaseUnitPriceTry: Double?,
        customUnitPriceTry: Double?,
        locationOrCustody: String,
        notes: String,
    ) {
        dao.updateSavingsAsset(
            existing.copy(
                title = title.trim(),
                assetType = assetType,
                quantity = roundFourDecimals(quantity.coerceAtLeast(0.0)),
                purchaseUnitPriceTry = purchaseUnitPriceTry?.takeIf { it > 0.0 }?.let { roundTwoDecimals(it) },
                customUnitPriceTry = customUnitPriceTry?.takeIf { it > 0.0 }?.let { roundTwoDecimals(it) },
                locationOrCustody = locationOrCustody.trim(),
                notes = notes.trim(),
            )
        )
    }

    suspend fun deleteSavingsAsset(assetId: Long) {
        dao.deleteSavingsAssetById(assetId)
    }

    // -------------------------------------------------------------------------
    // Encrypted Financial Info & IBAN Vault CRUD (AES-256-GCM via AndroidKeyStore)
    // -------------------------------------------------------------------------
    suspend fun addVaultItem(
        title: String,
        category: VaultCategory,
        institution: String,
        primaryValue: String,
        secondaryValue: String = "",
        notes: String = "",
        linkedDebtId: Long? = null,
        linkedAnnualExpenseId: Long? = null,
        isFavorite: Boolean = false,
    ): Long = withContext(Dispatchers.IO) {
        val cleanPrimary = if (category == VaultCategory.IBAN_BANK) {
            VaultValidator.formatIban(primaryValue)
        } else {
            primaryValue.trim()
        }
        val cleanSecondary = secondaryValue.trim()
        val cleanNotes = notes.trim()
        val now = System.currentTimeMillis()
        dao.insertVaultItem(
            VaultItemEntity(
                title = title.trim(),
                category = category,
                institution = institution.trim(),
                encryptedPrimaryValue = cryptoVault.encrypt(cleanPrimary),
                encryptedSecondaryValue = if (cleanSecondary.isBlank()) "" else cryptoVault.encrypt(cleanSecondary),
                maskedPreview = VaultValidator.buildMaskedPreview(category, cleanPrimary),
                encryptedNotes = if (cleanNotes.isBlank()) "" else cryptoVault.encrypt(cleanNotes),
                linkedDebtId = linkedDebtId,
                linkedAnnualExpenseId = linkedAnnualExpenseId,
                isFavorite = isFavorite,
                createdAtMillis = now,
                updatedAtMillis = now,
            ),
        )
    }

    suspend fun updateVaultItem(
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
    ) = withContext(Dispatchers.IO) {
        val cleanPrimary = if (category == VaultCategory.IBAN_BANK) {
            VaultValidator.formatIban(primaryValue)
        } else {
            primaryValue.trim()
        }
        val cleanSecondary = secondaryValue.trim()
        val cleanNotes = notes.trim()
        dao.updateVaultItem(
            existing.copy(
                title = title.trim(),
                category = category,
                institution = institution.trim(),
                encryptedPrimaryValue = cryptoVault.encrypt(cleanPrimary),
                encryptedSecondaryValue = if (cleanSecondary.isBlank()) "" else cryptoVault.encrypt(cleanSecondary),
                maskedPreview = VaultValidator.buildMaskedPreview(category, cleanPrimary),
                encryptedNotes = if (cleanNotes.isBlank()) "" else cryptoVault.encrypt(cleanNotes),
                linkedDebtId = linkedDebtId,
                linkedAnnualExpenseId = linkedAnnualExpenseId,
                isFavorite = isFavorite,
                updatedAtMillis = System.currentTimeMillis(),
            ),
        )
    }

    fun decryptVaultItem(entity: VaultItemEntity): DecryptedVaultItem {
        fun decryptField(raw: String): String = when (val res = cryptoVault.decrypt(raw)) {
            is SecretDecryptResult.Success -> res.plainText
            SecretDecryptResult.Empty, SecretDecryptResult.Corrupted -> ""
        }
        return DecryptedVaultItem(
            id = entity.id,
            title = entity.title,
            category = entity.category,
            institution = entity.institution,
            primaryValue = decryptField(entity.encryptedPrimaryValue),
            secondaryValue = decryptField(entity.encryptedSecondaryValue),
            maskedPreview = entity.maskedPreview,
            notes = decryptField(entity.encryptedNotes),
            linkedDebtId = entity.linkedDebtId,
            linkedAnnualExpenseId = entity.linkedAnnualExpenseId,
            isFavorite = entity.isFavorite,
            createdAtMillis = entity.createdAtMillis,
            updatedAtMillis = entity.updatedAtMillis,
        )
    }

    suspend fun setVaultItemFavorite(vaultItemId: Long, isFavorite: Boolean) {
        dao.setVaultItemFavorite(vaultItemId, isFavorite, System.currentTimeMillis())
    }

    suspend fun deleteVaultItem(vaultItemId: Long) {
        dao.deleteVaultItemById(vaultItemId)
    }

    // -------------------------------------------------------------------------
    // Stock Portfolios, Transactions & Quote Cache CRUD
    // -------------------------------------------------------------------------
    suspend fun addStockPortfolio(
        name: String,
        colorKey: String,
        description: String = "",
    ): Long {
        val current = dao.getAllStockPortfoliosOnce()
        val nextOrder = (current.maxOfOrNull { it.sortOrder } ?: -1) + 1
        return dao.insertStockPortfolio(
            StockPortfolioEntity(
                name = name.trim(),
                colorKey = colorKey,
                description = description.trim(),
                sortOrder = nextOrder,
            ),
        )
    }

    suspend fun updateStockPortfolio(
        existing: StockPortfolioEntity,
        name: String,
        colorKey: String,
        description: String = "",
    ) {
        dao.updateStockPortfolio(
            existing.copy(
                name = name.trim(),
                colorKey = colorKey,
                description = description.trim(),
            ),
        )
    }

    suspend fun deleteStockPortfolio(portfolioId: Long) {
        dao.deleteStockPortfolioById(portfolioId)
    }

    suspend fun addStockTransaction(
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
    ): Long {
        val canonicalSymbol = symbol.trim().uppercase()
        val cleanDisplay = displayCode.trim().uppercase().ifBlank { canonicalSymbol.substringBefore(".") }
        return dao.insertStockTransaction(
            StockTransactionEntity(
                portfolioId = portfolioId,
                symbol = canonicalSymbol,
                displayCode = cleanDisplay,
                companyName = companyName.trim(),
                market = market,
                currency = currency,
                type = type,
                quantity = roundFourDecimals(quantity.coerceAtLeast(0.0)),
                unitPrice = roundFourDecimals(unitPrice.coerceAtLeast(0.0)),
                commission = roundTwoDecimals(commission.coerceAtLeast(0.0)),
                splitMultiplier = if (type == StockTransactionType.SPLIT_BONUS) {
                    splitMultiplier.coerceAtLeast(0.0001)
                } else {
                    1.0
                },
                dividendTotalNet = roundTwoDecimals(dividendTotalNet.coerceAtLeast(0.0)),
                dividendPerShare = roundFourDecimals(dividendPerShare.coerceAtLeast(0.0)),
                transactionDateEpochDay = transactionDateEpochDay,
                notes = notes.trim(),
            ),
        )
    }

    suspend fun updateStockTransaction(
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
    ) {
        dao.updateStockTransaction(
            existing.copy(
                type = type,
                quantity = roundFourDecimals(quantity.coerceAtLeast(0.0)),
                unitPrice = roundFourDecimals(unitPrice.coerceAtLeast(0.0)),
                commission = roundTwoDecimals(commission.coerceAtLeast(0.0)),
                splitMultiplier = if (type == StockTransactionType.SPLIT_BONUS) {
                    splitMultiplier.coerceAtLeast(0.0001)
                } else {
                    1.0
                },
                dividendTotalNet = roundTwoDecimals(dividendTotalNet.coerceAtLeast(0.0)),
                dividendPerShare = roundFourDecimals(dividendPerShare.coerceAtLeast(0.0)),
                transactionDateEpochDay = transactionDateEpochDay,
                notes = notes.trim(),
            ),
        )
    }

    suspend fun deleteStockTransaction(transactionId: Long) {
        dao.deleteStockTransactionById(transactionId)
    }

    suspend fun deleteStockPositionInPortfolio(portfolioId: Long, symbol: String) {
        dao.deleteStockTransactionsForSymbolInPortfolio(portfolioId, symbol.trim().uppercase())
    }

    suspend fun searchStockSymbols(query: String): List<StockSearchResult> =
        stockMarketService.searchSymbols(query)

    suspend fun refreshStockQuote(
        symbol: String,
        range: String = "1y",
        overwriteManualOverride: Boolean = false,
    ): Result<StockQuoteCacheEntity> {
        val canonical = symbol.trim().uppercase()
        val existing = dao.getStockQuoteBySymbolOnce(canonical)
        if (existing != null && existing.isManualOverride && !overwriteManualOverride) {
            return Result.success(existing)
        }
        val res = stockMarketService.fetchQuoteAndHistory(symbol = canonical, range = range)
        res.onSuccess { quote ->
            dao.upsertStockQuote(quote)
        }
        return res
    }

    suspend fun refreshAllPortfolioQuotes(
        forceRefresh: Boolean = false,
        range: String = "1y",
    ): Int {
        val allTxs = dao.getAllStockTransactionsOnce()
        val symbols = allTxs.map { it.symbol.trim().uppercase() }.filter { it.isNotBlank() }.distinct()
        if (symbols.isEmpty()) return 0
        val existingMap = dao.getAllStockQuotesOnce().associateBy { it.symbol.uppercase() }
        val refreshed = stockMarketService.refreshQuotesBatch(
            symbols = symbols,
            existingCache = existingMap,
            forceRefresh = forceRefresh,
            range = range,
        )
        if (refreshed.isNotEmpty()) {
            dao.upsertStockQuotes(refreshed)
        }
        return refreshed.size
    }

    suspend fun setManualStockPriceOverride(
        symbol: String,
        displayCode: String,
        companyName: String,
        market: StockMarket,
        currency: StockCurrency,
        manualPrice: Double,
    ) {
        val canonical = symbol.trim().uppercase()
        val existing = dao.getStockQuoteBySymbolOnce(canonical)
        val safeManualPrice = roundFourDecimals(manualPrice.coerceAtLeast(0.0))
        val updated = (existing ?: StockQuoteCacheEntity(
            symbol = canonical,
            displayCode = displayCode.ifBlank { canonical.substringBefore(".") },
            companyName = companyName,
            market = market,
            currency = currency,
            regularMarketPrice = safeManualPrice,
        )).copy(
            regularMarketPrice = safeManualPrice,
            previousClose = safeManualPrice,
            changePercent = 0.0,
            lastUpdatedMillis = System.currentTimeMillis(),
            isManualOverride = true,
        )
        dao.upsertStockQuote(updated)
    }

    suspend fun clearManualStockPriceOverride(symbol: String): Result<StockQuoteCacheEntity> {
        val canonical = symbol.trim().uppercase()
        val existing = dao.getStockQuoteBySymbolOnce(canonical)
        if (existing != null && existing.isManualOverride) {
            dao.upsertStockQuote(existing.copy(isManualOverride = false))
        }
        return refreshStockQuote(symbol = canonical, overwriteManualOverride = true)
    }

    suspend fun exportBackupJson(
        includePersonalization: Boolean = true,
        includeVault: Boolean = false,
    ): String = withContext(Dispatchers.IO) {
        val debts = dao.getAllDebtsWithInstallmentsOnce()
        val incomes = dao.getAllIncomesOnce()
        val goals = dao.getAllSavingsGoalsOnce()
        val ledger = dao.getAllPersonalLedgerOnce()
        val annual = dao.getAllAnnualExpensesOnce()
        val assets = dao.getAllSavingsAssetsOnce()
        val portfolios = dao.getAllStockPortfoliosOnce()
        val stockTxs = dao.getAllStockTransactionsOnce()

        val debtIdToIndex = debts.mapIndexed { idx, dwi -> dwi.debt.id to idx }.toMap()
        val annualIdToIndex = annual.mapIndexed { idx, exp -> exp.id to idx }.toMap()
        val portfolioIdToIndex = portfolios.mapIndexed { idx, p -> p.id to idx }.toMap()

        val backupVaultItems = if (includeVault) {
            dao.getAllVaultItemsOnce().map { entity ->
                val dec = decryptVaultItem(entity)
                BackupVaultItem(
                    title = dec.title,
                    category = dec.category,
                    institution = dec.institution,
                    primaryValue = dec.primaryValue,
                    secondaryValue = dec.secondaryValue,
                    maskedPreview = dec.maskedPreview,
                    notes = dec.notes,
                    linkedDebtIndex = entity.linkedDebtId?.let { debtIdToIndex[it] },
                    linkedAnnualExpenseIndex = entity.linkedAnnualExpenseId?.let { annualIdToIndex[it] },
                    isFavorite = dec.isFavorite,
                    createdAtMillis = dec.createdAtMillis,
                    updatedAtMillis = dec.updatedAtMillis,
                )
            }
        } else {
            emptyList()
        }

        val backupPortfolios = portfolios.map { p ->
            BackupStockPortfolio(
                name = p.name,
                colorKey = p.colorKey,
                description = p.description,
                sortOrder = p.sortOrder,
                createdAtMillis = p.createdAtMillis,
            )
        }
        val backupStockTxs = stockTxs.mapNotNull { tx ->
            val pIdx = portfolioIdToIndex[tx.portfolioId] ?: return@mapNotNull null
            BackupStockTransaction(
                portfolioIndex = pIdx,
                symbol = tx.symbol,
                displayCode = tx.displayCode,
                companyName = tx.companyName,
                market = tx.market,
                currency = tx.currency,
                type = tx.type,
                quantity = tx.quantity,
                unitPrice = tx.unitPrice,
                commission = tx.commission,
                splitMultiplier = tx.splitMultiplier,
                dividendTotalNet = tx.dividendTotalNet,
                dividendPerShare = tx.dividendPerShare,
                transactionDateEpochDay = tx.transactionDateEpochDay,
                notes = tx.notes,
                createdAtMillis = tx.createdAtMillis,
            )
        }

        val personalization = if (includePersonalization) {
            reminderPreferences.getPersonalizationOnce()
        } else {
            null
        }
        return@withContext BackupManager.exportToJson(
            debts = debts,
            incomes = incomes,
            goals = goals,
            personalLedger = ledger,
            annualExpenses = annual,
            savingsAssets = assets,
            personalization = personalization,
            vaultItems = backupVaultItems,
            stockPortfolios = backupPortfolios,
            stockTransactions = backupStockTxs,
            includeVault = includeVault,
        )
    }

    suspend fun exportCsv(): String {
        val debts = dao.getAllDebtsWithInstallmentsOnce()
        val incomes = dao.getAllIncomesOnce()
        val goals = dao.getAllSavingsGoalsOnce()
        val ledger = dao.getAllPersonalLedgerOnce()
        val annual = dao.getAllAnnualExpensesOnce()
        val assets = dao.getAllSavingsAssetsOnce()
        val portfolios = dao.getAllStockPortfoliosOnce()
        val stockTxs = dao.getAllStockTransactionsOnce()
        return BackupManager.exportToCsv(
            debts = debts,
            incomes = incomes,
            goals = goals,
            personalLedger = ledger,
            annualExpenses = annual,
            savingsAssets = assets,
            stockPortfolios = portfolios,
            stockTransactions = stockTxs,
        )
    }

    fun parseBackupJson(rawJson: String): Result<BackupPayload> =
        BackupManager.parseBackupJson(rawJson)

    suspend fun applyBackupPayload(
        payload: BackupPayload,
        applyPersonalization: Boolean,
    ): Int = withContext(Dispatchers.IO) {
        val encryptedVaultTriples = if (payload.hasVaultSection) {
            payload.vaultItems.map { item ->
                val cleanPrimary = if (item.category == VaultCategory.IBAN_BANK) {
                    VaultValidator.formatIban(item.primaryValue)
                } else {
                    item.primaryValue.trim()
                }
                val cleanSecondary = item.secondaryValue.trim()
                val cleanNotes = item.notes.trim()
                val preview = item.maskedPreview.ifBlank {
                    VaultValidator.buildMaskedPreview(item.category, cleanPrimary)
                }
                val entity = VaultItemEntity(
                    title = item.title,
                    category = item.category,
                    institution = item.institution,
                    encryptedPrimaryValue = cryptoVault.encrypt(cleanPrimary),
                    encryptedSecondaryValue = if (cleanSecondary.isBlank()) "" else cryptoVault.encrypt(cleanSecondary),
                    maskedPreview = preview,
                    encryptedNotes = if (cleanNotes.isBlank()) "" else cryptoVault.encrypt(cleanNotes),
                    linkedDebtId = null,
                    linkedAnnualExpenseId = null,
                    isFavorite = item.isFavorite,
                    createdAtMillis = item.createdAtMillis,
                    updatedAtMillis = item.updatedAtMillis,
                )
                Triple(entity, item.linkedDebtIndex, item.linkedAnnualExpenseIndex)
            }
        } else {
            emptyList()
        }

        val portfolioEntities = payload.stockPortfolios.map { p ->
            StockPortfolioEntity(
                name = p.name,
                colorKey = p.colorKey,
                description = p.description,
                sortOrder = p.sortOrder,
                createdAtMillis = p.createdAtMillis,
            )
        }
        val txWithPortfolioIndex = payload.stockTransactions.map { tx ->
            StockTransactionEntity(
                portfolioId = 0L,
                symbol = tx.symbol,
                displayCode = tx.displayCode,
                companyName = tx.companyName,
                market = tx.market,
                currency = tx.currency,
                type = tx.type,
                quantity = tx.quantity,
                unitPrice = tx.unitPrice,
                commission = tx.commission,
                splitMultiplier = tx.splitMultiplier,
                dividendTotalNet = tx.dividendTotalNet,
                dividendPerShare = tx.dividendPerShare,
                transactionDateEpochDay = tx.transactionDateEpochDay,
                notes = tx.notes,
                createdAtMillis = tx.createdAtMillis,
            ) to tx.portfolioIndex
        }

        dao.replaceAllData(
            debtsWithInstallments = payload.debts,
            incomes = payload.incomes,
            goals = payload.goals,
            ledgerEntries = payload.personalLedger,
            annualExpenses = payload.annualExpenses,
            savingsAssets = payload.savingsAssets,
            vaultItemsWithIndices = encryptedVaultTriples,
            stockPortfolios = portfolioEntities,
            stockTransactionsWithPortfolioIndex = txWithPortfolioIndex,
            replaceVaultItems = payload.hasVaultSection,
        )
        if (applyPersonalization && payload.personalization != null) {
            reminderPreferences.applyBackupPersonalization(payload.personalization)
        }
        return@withContext payload.totalFinancialRecords
    }

    suspend fun importBackupJson(
        rawJson: String,
        applyPersonalization: Boolean = false,
    ): Result<Int> {
        val parsed = BackupManager.parseBackupJson(rawJson)
        return parsed.mapCatching { payload ->
            applyBackupPayload(payload, applyPersonalization = applyPersonalization)
        }
    }

    /**
     * Authenticated Panic Wipe: permanently erases all Room tables, DataStore prefs,
     * AndroidKeyStore keys, scheduled reminder work, and app caches.
     */
    suspend fun panicWipeAllData(appContext: Context) = withContext(Dispatchers.IO) {
        dao.wipeAllTables()
        reminderPreferences.clearAllPreferencesAndVault()
        BiometricAuthHelper.resetBiometricKey()
        runCatching { ReminderScheduler.cancelAllWork(appContext) }
        runCatching { appContext.cacheDir?.deleteRecursively() }
        runCatching { appContext.codeCacheDir?.deleteRecursively() }
        runCatching { java.io.File(appContext.filesDir, "custom_app_icon.png").delete() }
    }

    suspend fun getCachedExchangeRatesOnce(): CachedExchangeRates? =
        reminderPreferences.getCachedRatesOnce()

    suspend fun fetchAndCacheExchangeRates(): Result<CachedExchangeRates> {
        val previous = reminderPreferences.getCachedRatesOnce()
        val spreadPercent = runCatching {
            reminderPreferences.getPersonalizationOnce().goldSpreadPercent
        }.getOrDefault(0.0)
        val result = exchangeRateService.fetchLiveTryRates(
            previousCached = previous,
            goldSpreadPercent = spreadPercent,
        )
        result.onSuccess { rates ->
            reminderPreferences.saveCachedRates(rates)
        }
        return result
    }

    val webSyncPreferences: Flow<WebSyncPreferences> = reminderPreferences.webSyncPrefsFlow

    suspend fun getWebSyncPreferencesOnce(): WebSyncPreferences =
        reminderPreferences.getWebSyncPrefsOnce()

    fun decryptWebSyncSecret(stored: String?): String =
        reminderPreferences.decryptSecretFromStorage(stored)

    suspend fun saveWebSyncIdentity(
        appCode: String,
        totpSecretPlain: String,
        deviceTokenPlain: String,
        webAccessEnabled: Boolean,
        linkedEmail: String = "",
    ) = reminderPreferences.saveWebSyncIdentity(
        appCode = appCode,
        totpSecretPlain = totpSecretPlain,
        deviceTokenPlain = deviceTokenPlain,
        webAccessEnabled = webAccessEnabled,
        linkedEmail = linkedEmail,
    )

    suspend fun updateWebSyncTotpSecret(totpSecretPlain: String) =
        reminderPreferences.updateWebSyncTotpSecret(totpSecretPlain)

    suspend fun setWebAccessEnabled(enabled: Boolean) =
        reminderPreferences.setWebAccessEnabled(enabled)

    suspend fun setWebSyncLinkedEmail(email: String) =
        reminderPreferences.setWebSyncLinkedEmail(email)

    suspend fun recordWebSyncTimestamps(
        lastSyncAtMillis: Long? = null,
        lastPullAtMillis: Long? = null,
    ) = reminderPreferences.recordWebSyncTimestamps(lastSyncAtMillis, lastPullAtMillis)

    suspend fun saveSyncIdMapJson(json: String) =
        reminderPreferences.saveSyncIdMapJson(json)

    suspend fun setWebSyncBaseUrlOverride(url: String) =
        reminderPreferences.setWebSyncBaseUrlOverride(url)

    suspend fun getAllIncomesOnce(): List<IncomeEntity> = dao.getAllIncomesOnce()

    suspend fun getAllSavingsGoalsOnce(): List<SavingsGoalEntity> = dao.getAllSavingsGoalsOnce()

    suspend fun getAllSavingsAssetsOnce(): List<SavingsAssetEntity> = dao.getAllSavingsAssetsOnce()

    suspend fun upsertDebtFromRemote(
        debt: DebtEntity,
        installments: List<InstallmentEntity>,
    ): Long {
        return if (debt.id > 0L && dao.getDebtWithInstallmentsByIdOnce(debt.id) != null) {
            dao.updateDebtAndRestructureInstallments(
                updatedDebt = debt,
                updatedPaidInstallments = emptyList(),
                newUnpaidInstallments = installments.map { it.copy(id = 0L, debtId = debt.id) },
                replaceAll = true,
            )
            debt.id
        } else {
            dao.insertDebtWithInstallments(debt.copy(id = 0L)) { generatedId ->
                installments.map { it.copy(id = 0L, debtId = generatedId) }
            }
        }
    }

    suspend fun upsertAnnualExpenseFromRemote(expense: AnnualExpenseEntity): Long {
        val exists = expense.id > 0L && dao.getAllAnnualExpensesOnce().any { it.id == expense.id }
        return if (exists) {
            dao.updateAnnualExpense(expense)
            expense.id
        } else {
            dao.insertAnnualExpense(expense.copy(id = 0L))
        }
    }

    suspend fun upsertIncomeFromRemote(income: IncomeEntity): Long {
        val exists = income.id > 0L && dao.getAllIncomesOnce().any { it.id == income.id }
        return if (exists) {
            dao.updateIncome(income)
            income.id
        } else {
            dao.insertIncome(income.copy(id = 0L))
        }
    }

    suspend fun upsertSavingsAssetFromRemote(asset: SavingsAssetEntity): Long {
        val exists = asset.id > 0L && dao.getAllSavingsAssetsOnce().any { it.id == asset.id }
        return if (exists) {
            dao.updateSavingsAsset(asset)
            asset.id
        } else {
            dao.insertSavingsAsset(asset.copy(id = 0L))
        }
    }

    suspend fun upsertSavingsGoalFromRemote(goal: SavingsGoalEntity): Long {
        val exists = goal.id > 0L && dao.getAllSavingsGoalsOnce().any { it.id == goal.id }
        return if (exists) {
            dao.updateSavingsGoal(goal)
            goal.id
        } else {
            dao.insertSavingsGoal(goal.copy(id = 0L))
        }
    }

    suspend fun upsertPersonalLedgerFromRemote(entry: PersonalLedgerEntity): Long {
        val exists = entry.id > 0L && dao.getAllPersonalLedgerOnce().any { it.id == entry.id }
        return if (exists) {
            dao.updatePersonalLedger(entry)
            entry.id
        } else {
            dao.insertPersonalLedger(entry.copy(id = 0L))
        }
    }

    private fun roundTwoDecimals(value: Double): Double =
        (value * 100.0).roundToLong() / 100.0

    private fun roundFourDecimals(value: Double): Double =
        (value * 10_000.0).roundToLong() / 10_000.0
}
