package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.example.data.DateUtils
import com.example.data.InterestCalculator
import com.example.data.MoneyMath
import com.example.data.PayoffStrategy
import com.example.data.StockPortfolioCalculator
import com.example.data.local.GeminiPreferences
import com.example.data.model.DebtCategory
import com.example.data.model.DebtEntity
import com.example.data.model.DebtWithInstallments
import com.example.data.model.ExchangeRateState
import com.example.data.model.ExtendedPreferences
import com.example.data.model.InstallmentEntity
import com.example.data.model.PersonalizationPreferences
import com.example.data.model.PlanType
import com.example.data.model.ReminderSettings
import com.example.data.model.SecurityPreferences
import com.example.data.model.StockCurrency
import com.example.data.model.StockMarket
import com.example.data.model.StockQuoteCacheEntity
import com.example.data.model.StockTransactionEntity
import com.example.data.model.StockTransactionType
import com.example.security.ClipboardHelper
import com.example.ui.AppIconManager
import com.example.ui.CoreDataBundle
import com.example.ui.HeavyFilterSlice
import com.example.ui.LedgerFilter
import com.example.ui.LightFilterSlice
import com.example.ui.ScheduleStatusFilter
import com.example.ui.VadePlanStateAssembler
import com.example.ui.VaultAndStockBundle
import com.example.ui.AiAdvisorUiState
import com.example.ui.GeminiKeyTestState
import com.example.data.network.AiAdviceFocus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VadePlanPrecisionAndSecurityTest {

    @Test
    fun moneyMath_and_interestCalculator_360MonthAmortizationHasZeroPrincipalDrift() {
        // Half-cent HALF_UP rounding precision (IEEE-754 Double fails on 1.005 * 100.0)
        assertEquals(1.01, InterestCalculator.round2(1.005), 0.0)
        assertEquals(2.68, InterestCalculator.round2(2.675), 0.0)
        assertEquals(100.01, MoneyMath.round2Double(MoneyMath.bd("100.005")), 0.0)

        // 360-month long-term mortgage schedule with KKDF + BSMV
        val summary = InterestCalculator.calculateForwardLoan(
            principalAmount = 1_500_000.0,
            monthlyInterestRatePercent = 2.89,
            totalTermMonths = 360,
            includeKkdfBsmv = true,
        )
        assertEquals(360, summary.schedule.size)
        assertEquals(0.0, summary.schedule.last().remainingPrincipalAfter, 0.0001)
        val sumPrincipals = summary.schedule.fold(MoneyMath.ZERO) { acc, r ->
            MoneyMath.add(acc, MoneyMath.bd(r.principalPart))
        }
        assertEquals(1_500_000.0, MoneyMath.round2Double(sumPrincipals), 0.01)

        // Inverse annuity solver recovers original nominal rate on 120-month loan
        val forward120 = InterestCalculator.calculateForwardLoan(
            principalAmount = 500_000.0,
            monthlyInterestRatePercent = 3.15,
            totalTermMonths = 120,
            includeKkdfBsmv = true,
        )
        val solvedRate = InterestCalculator.solveMonthlyInterestRatePercent(
            principalAmount = 500_000.0,
            monthlyInstallment = forward120.monthlyInstallment,
            totalTermMonths = 120,
            includeKkdfBsmv = true,
        )
        assertEquals(3.15, solvedRate ?: -1.0, 0.02)
    }

    @Test
    fun stockPortfolioCalculator_bigDecimalMultiSplitAndFractionalDripAccuracy() {
        val d0 = DateUtils.epochDayOf(2025, 1, 10)
        val txs = listOf(
            // Buy 33.333333 shares @ 120.15 + 1.50 commission = 4006.49996...
            StockTransactionEntity(
                id = 1L, portfolioId = 1L, symbol = "AAPL", displayCode = "AAPL",
                companyName = "Apple Inc.", market = StockMarket.US, currency = StockCurrency.USD,
                type = StockTransactionType.BUY, quantity = 10.0, unitPrice = 150.0, commission = 2.0,
                transactionDateEpochDay = d0,
            ),
            // 2-for-1 split -> 20 shares, cost basis stays 1502.0, split-adjusted avg = 75.10
            StockTransactionEntity(
                id = 2L, portfolioId = 1L, symbol = "AAPL", displayCode = "AAPL",
                companyName = "Apple Inc.", market = StockMarket.US, currency = StockCurrency.USD,
                type = StockTransactionType.SPLIT_BONUS, splitMultiplier = 2.0,
                transactionDateEpochDay = d0 + 10,
            ),
            // 1.5x bonus -> 30 shares, split-adjusted avg = 1502 / 30 = 50.066666...
            StockTransactionEntity(
                id = 3L, portfolioId = 1L, symbol = "AAPL", displayCode = "AAPL",
                companyName = "Apple Inc.", market = StockMarket.US, currency = StockCurrency.USD,
                type = StockTransactionType.SPLIT_BONUS, splitMultiplier = 1.5,
                transactionDateEpochDay = d0 + 20,
            ),
            // Sell 15 shares @ 100.0 (fee 1.0) -> proceeds 1499.0 - basis 751.0 = +748.0 realized P&L
            StockTransactionEntity(
                id = 4L, portfolioId = 1L, symbol = "AAPL", displayCode = "AAPL",
                companyName = "Apple Inc.", market = StockMarket.US, currency = StockCurrency.USD,
                type = StockTransactionType.SELL, quantity = 15.0, unitPrice = 100.0, commission = 1.0,
                transactionDateEpochDay = d0 + 30,
            ),
            // Dividend 800.0 exceeds remaining cost basis (751.0) -> zero-cost stock!
            StockTransactionEntity(
                id = 5L, portfolioId = 1L, symbol = "AAPL", displayCode = "AAPL",
                companyName = "Apple Inc.", market = StockMarket.US, currency = StockCurrency.USD,
                type = StockTransactionType.DIVIDEND, dividendTotalNet = 800.0,
                transactionDateEpochDay = d0 + 40,
            ),
        )
        val quote = StockQuoteCacheEntity(
            symbol = "AAPL", displayCode = "AAPL", companyName = "Apple Inc.",
            market = StockMarket.US, currency = StockCurrency.USD,
            regularMarketPrice = 120.0, previousClose = 115.0, changePercent = 4.35,
            lastUpdatedMillis = 1_700_000_000_000L,
        )
        val fx = ExchangeRateState(usdToTry = 40.0)
        val holding = StockPortfolioCalculator.calculateHolding("AAPL", txs, quote, fx)

        assertEquals(15.0, holding.currentShares, 1e-9)
        assertEquals(3.0, holding.cumulativeSplitFactor, 1e-9)
        assertEquals(751.0, holding.activeCostBasis, 1e-9)
        assertEquals(748.0, holding.realizedPnL, 1e-9)
        assertEquals(0.0, holding.dividendAdjustedAvgCost, 1e-9)
        assertTrue(holding.isZeroCostStock)
        assertEquals(1800.0, holding.marketValueNative, 1e-9)
        assertEquals(72_000.0, holding.marketValueTry, 1e-9)
    }

    @Test
    fun manifestAndClipboardSecurityHardening_verified() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appInfo = context.applicationInfo

        // allowBackup=false and usesCleartextTraffic=false
        assertEquals(0, appInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP)
        assertEquals(0, appInfo.flags and ApplicationInfo.FLAG_USES_CLEARTEXT_TRAFFIC)

        // MainActivity must be non-exported while LauncherDefault alias is exported
        val pm = context.packageManager
        val mainActivityInfo = pm.getActivityInfo(
            ComponentName(context.packageName, MainActivity::class.java.name),
            PackageManager.MATCH_DISABLED_COMPONENTS,
        )
        assertFalse("MainActivity should not be exported directly", mainActivityInfo.exported)

        val defaultAlias = AppIconManager.resolveActiveLauncherAlias(context)
        assertEquals("com.example.LauncherDefault", defaultAlias)
        val aliasInfo = pm.getActivityInfo(
            ComponentName(context.packageName, defaultAlias),
            PackageManager.MATCH_DISABLED_COMPONENTS,
        )
        assertTrue("Active launcher alias must be exported", aliasInfo.exported)

        // ClipboardHelper sensitive copy + conditional clearIfMatches
        assertTrue(ClipboardHelper.copySensitiveText(context, "IBAN", "TR330006100519786457841326"))
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        assertEquals("TR330006100519786457841326", cm.primaryClip?.getItemAt(0)?.text?.toString())

        // Does NOT clear if user copied something else meanwhile
        assertFalse(ClipboardHelper.clearIfMatches(context, "DIFFERENT_SECRET"))
        assertEquals("TR330006100519786457841326", cm.primaryClip?.getItemAt(0)?.text?.toString())

        // Clears when matching secret is still on clipboard
        assertTrue(ClipboardHelper.clearIfMatches(context, "TR330006100519786457841326"))

        // Verify unrelated clip stays intact
        cm.setPrimaryClip(ClipData.newPlainText("note", "public-text"))
        assertFalse(ClipboardHelper.clearIfMatches(context, "TR330006100519786457841326"))
        assertEquals("public-text", cm.primaryClip?.getItemAt(0)?.text?.toString())
    }

    @Test
    fun bilingualLocalization_turkishAndEnglishStringsResolveDistinctly() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()

        val trConfig = Configuration(baseContext.resources.configuration).apply {
            setLocale(Locale.forLanguageTag("tr"))
        }
        val enConfig = Configuration(baseContext.resources.configuration).apply {
            setLocale(Locale.ENGLISH)
        }
        val trCtx = baseContext.createConfigurationContext(trConfig)
        val enCtx = baseContext.createConfigurationContext(enConfig)

        assertEquals("Özet", trCtx.getString(R.string.nav_home))
        assertEquals("Summary", enCtx.getString(R.string.nav_home))
        assertEquals("Kilidi Aç", trCtx.getString(R.string.security_unlock_button))
        assertEquals("Unlock", enCtx.getString(R.string.security_unlock_button))
        assertNotEquals(
            trCtx.getString(R.string.topbar_schedule_title),
            enCtx.getString(R.string.topbar_schedule_title),
        )
    }

    @Test
    fun stateAssembler_lightFiltersReuseCachedHeavySnapshotWithoutMutatingAnalytics() {
        val today = DateUtils.epochDayOf(2026, 5, 10)
        val debt1 = DebtWithInstallments(
            debt = DebtEntity(
                id = 1L, title = "Konut Kredisi", institution = "Garanti",
                category = DebtCategory.LOAN, planType = PlanType.INSTALLMENT,
                totalAmount = 24_000.0, installmentCount = 2,
                firstDueDateEpochDay = today + 5, maturityDateEpochDay = today + 35,
            ),
            installments = listOf(
                InstallmentEntity(id = 10L, debtId = 1L, installmentNumber = 1, totalInstallments = 2, amount = 12_000.0, dueDateEpochDay = today + 5),
                InstallmentEntity(id = 11L, debtId = 1L, installmentNumber = 2, totalInstallments = 2, amount = 12_000.0, dueDateEpochDay = today + 35),
            ),
        )
        val debt2 = DebtWithInstallments(
            debt = DebtEntity(
                id = 2L, title = "Axess Kart", institution = "Akbank",
                category = DebtCategory.CREDIT_CARD, planType = PlanType.SINGLE_DEADLINE,
                totalAmount = 8_000.0, installmentCount = 1,
                firstDueDateEpochDay = today + 10, maturityDateEpochDay = today + 10,
            ),
            installments = listOf(
                InstallmentEntity(id = 20L, debtId = 2L, installmentNumber = 1, totalInstallments = 1, amount = 8_000.0, dueDateEpochDay = today + 10),
            ),
        )
        val bundle = CoreDataBundle(
            debts = listOf(debt1, debt2),
            incomes = emptyList(),
            goals = emptyList(),
            ledger = emptyList(),
            annualExpenses = emptyList(),
            savingsAssets = emptyList(),
            settings = ReminderSettings(),
            security = SecurityPreferences(),
            extended = ExtendedPreferences(),
            geminiPrefs = GeminiPreferences(),
            personalization = PersonalizationPreferences(),
        )
        val heavy = VadePlanStateAssembler.computeHeavySnapshot(
            bundle = bundle,
            fxState = ExchangeRateState(),
            vaultAndStock = VaultAndStockBundle(emptyList(), emptyList(), emptyList(), emptyList(), null, false),
            heavyFilters = HeavyFilterSlice(
                scheduleMonth = DateUtils.yearMonthOf(today),
                reportMonth = DateUtils.yearMonthOf(today),
                simExtraMonthly = 0.0,
                simStrategy = PayoffStrategy.AVALANCHE,
            ),
            today = today,
        )

        val stateAll = VadePlanStateAssembler.assembleUiState(
            heavy = heavy,
            light = LightFilterSlice(null, null, null, LedgerFilter.ALL, "", null, ScheduleStatusFilter.ALL, null),
            aiFocus = AiAdviceFocus.OVERALL,
            aiState = AiAdvisorUiState.Idle,
            keyTestState = GeminiKeyTestState.Idle,
            aiHistory = emptyList(),
        )
        val stateFiltered = VadePlanStateAssembler.assembleUiState(
            heavy = heavy,
            light = LightFilterSlice(DebtCategory.CREDIT_CARD, null, null, LedgerFilter.ALL, "axess", null, ScheduleStatusFilter.ALL, null),
            aiFocus = AiAdviceFocus.OVERALL,
            aiState = AiAdvisorUiState.Idle,
            keyTestState = GeminiKeyTestState.Idle,
            aiHistory = emptyList(),
        )

        assertEquals(2, stateAll.filteredActiveDebts.size)
        assertEquals(1, stateFiltered.filteredActiveDebts.size)
        assertEquals("Axess Kart", stateFiltered.filteredActiveDebts.first().debt.title)
        // Heavy analytics snapshot remained identical across light filter changes
        assertEquals(stateAll.financialHealth, stateFiltered.financialHealth)
        assertEquals(stateAll.simulationResult, stateFiltered.simulationResult)
        assertEquals(32_000.0, stateFiltered.totalActiveRemainingBalance, 0.01)
    }
}
