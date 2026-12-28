package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BackupManager
import com.example.data.DateUtils
import com.example.data.StockPortfolioCalculator
import com.example.data.local.ReminderPreferences
import com.example.data.local.VadePlanDatabase
import com.example.data.model.AnnualExpenseCategory
import com.example.data.model.AnnualExpenseEntity
import com.example.data.model.AnnualRecurrence
import com.example.data.model.DebtCategory
import com.example.data.model.ExchangeRateState
import com.example.data.model.PlanType
import com.example.data.model.PortfolioColor
import com.example.data.model.StockChartPoint
import com.example.data.model.StockCurrency
import com.example.data.model.StockMarket
import com.example.data.model.StockPortfolioEntity
import com.example.data.model.StockQuoteCacheEntity
import com.example.data.model.StockSplitEvent
import com.example.data.model.StockTransactionEntity
import com.example.data.model.StockTransactionType
import com.example.data.model.VaultCategory
import com.example.data.model.VaultItemEntity
import com.example.data.network.ExchangeRateService
import com.example.data.network.HostAllowlistInterceptor
import com.example.data.network.StockCatalog
import com.example.data.network.StockMarketService
import com.example.data.repository.DebtRepository
import com.example.security.Base64Codec
import com.example.security.CryptoVault
import com.example.security.EncryptedBackupManager
import com.example.security.SecretDecryptResult
import com.example.security.SecretKeyProvider
import com.example.security.VaultValidator
import kotlinx.coroutines.runBlocking
import okhttp3.Call
import okhttp3.Connection
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.io.IOException
import java.util.Base64
import java.util.concurrent.TimeUnit
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

@RunWith(RobolectricTestRunner::class)
class VadePlanPhaseADataTest {

    private val jvmBase64 = object : Base64Codec {
        override fun encode(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)
        override fun decode(value: String): ByteArray = Base64.getDecoder().decode(value)
    }

    private fun createTestCryptoVault(): CryptoVault {
        val keyProvider = object : SecretKeyProvider {
            private var key: SecretKey = generateAesKey()
            override fun getOrCreateKey(): SecretKey = key
            override fun resetKey() {
                key = generateAesKey()
            }
            private fun generateAesKey(): SecretKey {
                val gen = KeyGenerator.getInstance("AES")
                gen.init(256)
                return gen.generateKey()
            }
        }
        return CryptoVault(keyProvider = keyProvider, base64 = jvmBase64)
    }

    // -------------------------------------------------------------------------
    // 1. StockPortfolioCalculator: Multi-Buy, Partial Sell, Re-Buy, Splits,
    //    Dividends, Zero-Cost Edge Case, Deterministic Replay
    // -------------------------------------------------------------------------
    @Test
    fun stockCalculator_multiBuy_partialSell_rebuy_and_realizedPnL() {
        val d1 = DateUtils.epochDayOf(2025, 1, 10)
        val d2 = DateUtils.epochDayOf(2025, 2, 10)
        val d3 = DateUtils.epochDayOf(2025, 3, 10)
        val d4 = DateUtils.epochDayOf(2025, 4, 10)

        val txs = listOf(
            // Buy 100 @ 100 + 20 fee = 10,020
            StockTransactionEntity(
                id = 1, portfolioId = 1, symbol = "THYAO.IS", displayCode = "THYAO",
                companyName = "Türk Hava Yolları", market = StockMarket.BIST, currency = StockCurrency.TRY,
                type = StockTransactionType.BUY, quantity = 100.0, unitPrice = 100.0, commission = 20.0,
                transactionDateEpochDay = d1, createdAtMillis = 1L,
            ),
            // Buy 100 @ 140 + 20 fee = 14,020 -> total 200 shares, basis = 24,040, avg = 120.20
            StockTransactionEntity(
                id = 2, portfolioId = 1, symbol = "THYAO.IS", displayCode = "THYAO",
                companyName = "Türk Hava Yolları", market = StockMarket.BIST, currency = StockCurrency.TRY,
                type = StockTransactionType.BUY, quantity = 100.0, unitPrice = 140.0, commission = 20.0,
                transactionDateEpochDay = d2, createdAtMillis = 2L,
            ),
            // Partial Sell 50 @ 160 - 10 fee -> proceeds = 7,990; soldBasis = 50 * 120.20 = 6,010
            // Realized P&L = +1,980; remaining 150 shares, basis = 18,030
            StockTransactionEntity(
                id = 3, portfolioId = 1, symbol = "THYAO.IS", displayCode = "THYAO",
                companyName = "Türk Hava Yolları", market = StockMarket.BIST, currency = StockCurrency.TRY,
                type = StockTransactionType.SELL, quantity = 50.0, unitPrice = 160.0, commission = 10.0,
                transactionDateEpochDay = d3, createdAtMillis = 3L,
            ),
            // Re-buy 50 @ 180 + 0 fee = 9,000 -> total 200 shares, basis = 27,030, avg = 135.15
            StockTransactionEntity(
                id = 4, portfolioId = 1, symbol = "THYAO.IS", displayCode = "THYAO",
                companyName = "Türk Hava Yolları", market = StockMarket.BIST, currency = StockCurrency.TRY,
                type = StockTransactionType.BUY, quantity = 50.0, unitPrice = 180.0, commission = 0.0,
                transactionDateEpochDay = d4, createdAtMillis = 4L,
            ),
        )

        val quote = StockQuoteCacheEntity(
            symbol = "THYAO.IS", displayCode = "THYAO", companyName = "Türk Hava Yolları",
            market = StockMarket.BIST, currency = StockCurrency.TRY,
            regularMarketPrice = 200.0, previousClose = 190.0, changePercent = 5.263,
        )

        val holding = StockPortfolioCalculator.calculateHolding("THYAO.IS", txs, quote, null)
        assertEquals(200.0, holding.currentShares, 1e-6)
        assertEquals(27_030.0, holding.activeCostBasis, 1e-4)
        assertEquals(135.15, holding.splitAdjustedAvgCost, 1e-4)
        assertEquals(1_980.0, holding.realizedPnL, 1e-4)
        assertEquals(40_000.0, holding.marketValueNative, 1e-4)
        assertEquals(12_970.0, holding.unrealizedPnLNative, 1e-4)
        assertEquals(14_950.0, holding.totalReturnNative, 1e-4)

        // Deterministic replay check: removing transaction #2 recalculates cleanly
        val replayed = StockPortfolioCalculator.calculateHolding(
            "THYAO.IS",
            txs.filterNot { it.id == 2L },
            quote,
            null,
        )
        // 100 @ 100.2 -> sell 50 @ 160 (-10) => realized = 7990 - 5010 = 2980; rem 50 (5010) + buy 50 @ 180 (9000) => 100 shares, basis 14010
        assertEquals(100.0, replayed.currentShares, 1e-6)
        assertEquals(14_010.0, replayed.activeCostBasis, 1e-4)
        assertEquals(2_980.0, replayed.realizedPnL, 1e-4)
    }

    @Test
    fun stockCalculator_bedelsizSplits_dividends_and_zeroCostEdgeCase() {
        val d1 = DateUtils.epochDayOf(2024, 1, 10)
        val d2 = DateUtils.epochDayOf(2024, 6, 1)
        val d3 = DateUtils.epochDayOf(2024, 9, 1)
        val d4 = DateUtils.epochDayOf(2025, 3, 1)

        // Buy 100 @ 100 TL = 10,000 TL
        // 100% bedelsiz (x2.0) -> 200 shares, splitAdjustedAvgCost = 50 TL, rawAvgCost = 100 TL
        // 250% bedelsiz (x3.5) -> 700 shares, splitAdjustedAvgCost = 10,000 / 700 = 14.2857 TL
        // Dividend per share 2.0 TL on 700 shares = 1,400 TL -> dividendAdjustedAvgCost = (10,000 - 1,400)/700 = 12.2857
        val txs = listOf(
            StockTransactionEntity(
                id = 1, portfolioId = 1, symbol = "FROTO.IS", displayCode = "FROTO",
                market = StockMarket.BIST, currency = StockCurrency.TRY,
                type = StockTransactionType.BUY, quantity = 100.0, unitPrice = 100.0,
                transactionDateEpochDay = d1,
            ),
            StockTransactionEntity(
                id = 2, portfolioId = 1, symbol = "FROTO.IS", displayCode = "FROTO",
                market = StockMarket.BIST, currency = StockCurrency.TRY,
                type = StockTransactionType.SPLIT_BONUS, splitMultiplier = 2.0,
                transactionDateEpochDay = d2,
            ),
            StockTransactionEntity(
                id = 3, portfolioId = 1, symbol = "FROTO.IS", displayCode = "FROTO",
                market = StockMarket.BIST, currency = StockCurrency.TRY,
                type = StockTransactionType.SPLIT_BONUS, splitMultiplier = 3.5,
                transactionDateEpochDay = d3,
            ),
            StockTransactionEntity(
                id = 4, portfolioId = 1, symbol = "FROTO.IS", displayCode = "FROTO",
                market = StockMarket.BIST, currency = StockCurrency.TRY,
                type = StockTransactionType.DIVIDEND, dividendPerShare = 2.0,
                transactionDateEpochDay = d4,
            ),
        )

        val h = StockPortfolioCalculator.calculateHolding("FROTO.IS", txs, null, null)
        assertEquals(700.0, h.currentShares, 1e-6)
        assertEquals(600.0, h.totalBonusSharesAdded, 1e-6)
        assertEquals(7.0, h.cumulativeSplitFactor, 1e-6)
        assertEquals(100.0, h.rawAvgCost, 1e-4)
        assertEquals(10_000.0 / 700.0, h.splitAdjustedAvgCost, 1e-4)
        assertEquals(1_400.0, h.totalDividends, 1e-4)
        assertEquals((10_000.0 - 1_400.0) / 700.0, h.dividendAdjustedAvgCost, 1e-4)
        assertFalse(h.isZeroCostStock)
        assertEquals("Kümülatif temettü düşülmüş başabaş", StockPortfolioCalculator.DIVIDEND_BREAKEVEN_LABEL_TR)

        // Zero-cost edge case: add net dividend of 12,000 TL -> totalDividends = 13,400 >= 10,000 cost basis
        val zeroCostTxs = txs + StockTransactionEntity(
            id = 5, portfolioId = 1, symbol = "FROTO.IS", displayCode = "FROTO",
            market = StockMarket.BIST, currency = StockCurrency.TRY,
            type = StockTransactionType.DIVIDEND, dividendTotalNet = 12_000.0,
            transactionDateEpochDay = d4 + 30,
        )
        val zeroHolding = StockPortfolioCalculator.calculateHolding("FROTO.IS", zeroCostTxs, null, null)
        assertEquals(0.0, zeroHolding.dividendAdjustedAvgCost, 1e-6)
        assertTrue(zeroHolding.isZeroCostStock)
        // 1:10 US split check
        val nvdaTxs = listOf(
            StockTransactionEntity(
                id = 10, portfolioId = 1, symbol = "NVDA", displayCode = "NVDA",
                market = StockMarket.US, currency = StockCurrency.USD,
                type = StockTransactionType.BUY, quantity = 5.0, unitPrice = 1_000.0,
                transactionDateEpochDay = d1,
            ),
            StockTransactionEntity(
                id = 11, portfolioId = 1, symbol = "NVDA", displayCode = "NVDA",
                market = StockMarket.US, currency = StockCurrency.USD,
                type = StockTransactionType.SPLIT_BONUS, splitMultiplier = 10.0,
                transactionDateEpochDay = d2,
            ),
        )
        val nvda = StockPortfolioCalculator.calculateHolding("NVDA", nvdaTxs, null, ExchangeRateState(usdToTry = 40.0))
        assertEquals(50.0, nvda.currentShares, 1e-6)
        assertEquals(100.0, nvda.splitAdjustedAvgCost, 1e-4)
        assertEquals(1_000.0, nvda.rawAvgCost, 1e-4)
    }

    @Test
    fun stockCalculator_doubleSplitSafeHistoricalPerformance_and_foreignFxNote() {
        val dBuy = DateUtils.epochDayOf(2025, 1, 10)
        val dMid = DateUtils.epochDayOf(2025, 2, 10)
        val dSplit = DateUtils.epochDayOf(2025, 3, 10)
        val dAfter = DateUtils.epochDayOf(2025, 4, 10)

        // User buys 100 @ 100 TL on dBuy (cost = 10,000 TL).
        // On dSplit, 100% bedelsiz (2x): user now has 200 shares, market price halves from 100 -> 50.
        // Yahoo v8 chart closes are ALREADY backward split-adjusted to today: [50, 50, 50, 50],
        // and events.splits reports (dSplit, 2.0).
        val txs = listOf(
            StockTransactionEntity(
                id = 1, portfolioId = 1, symbol = "TUPRS.IS", displayCode = "TUPRS",
                market = StockMarket.BIST, currency = StockCurrency.TRY,
                type = StockTransactionType.BUY, quantity = 100.0, unitPrice = 100.0,
                transactionDateEpochDay = dBuy,
            ),
            StockTransactionEntity(
                id = 2, portfolioId = 1, symbol = "TUPRS.IS", displayCode = "TUPRS",
                market = StockMarket.BIST, currency = StockCurrency.TRY,
                type = StockTransactionType.SPLIT_BONUS, splitMultiplier = 2.0,
                transactionDateEpochDay = dSplit,
            ),
        )

        val historyJson = StockMarketService.serializeDailyHistory(
            listOf(
                StockChartPoint(dBuy, 50.0),
                StockChartPoint(dMid, 50.0),
                StockChartPoint(dSplit, 50.0),
                StockChartPoint(dAfter, 55.0),
            ),
        )
        val splitsJson = StockMarketService.serializeSplitEvents(
            listOf(StockSplitEvent(dSplit, 2.0)),
        )

        val quoteWithSplits = StockQuoteCacheEntity(
            symbol = "TUPRS.IS", displayCode = "TUPRS",
            regularMarketPrice = 55.0,
            dailyHistoryJson = historyJson,
            splitEventsJson = splitsJson,
        )

        val seriesWithSplits = StockPortfolioCalculator.computePortfolioPerformanceSeries(
            transactions = txs,
            quotesBySymbol = mapOf("TUPRS.IS" to quoteWithSplits),
            fxRates = null,
            rangeDays = null,
            todayEpochDay = dAfter,
        )
        assertFalse(seriesWithSplits.usesCurrentFxRateForForeignHistory)
        assertNull(seriesWithSplits.fxNoteTr)

        val byDay = seriesWithSplits.points.associateBy { it.epochDay }
        // NO double-split cliff! Before split: 100 shares * (50 * 2.0) = 10,000 TL
        // On split day: 200 shares * (50 * 1.0) = 10,000 TL
        // After split: 200 shares * 55 = 11,000 TL
        assertEquals(10_000.0, byDay[dBuy]!!.marketValueTry, 1e-4)
        assertEquals(10_000.0, byDay[dMid]!!.marketValueTry, 1e-4)
        assertEquals(10_000.0, byDay[dSplit]!!.marketValueTry, 1e-4)
        assertEquals(11_000.0, byDay[dAfter]!!.marketValueTry, 1e-4)

        // Also test when splitEventsJson is empty (fallback reconciliation using user SPLIT_BONUS)
        val quoteNoSplitEvents = quoteWithSplits.copy(splitEventsJson = "")
        val seriesFallback = StockPortfolioCalculator.computePortfolioPerformanceSeries(
            transactions = txs,
            quotesBySymbol = mapOf("TUPRS.IS" to quoteNoSplitEvents),
            fxRates = null,
            rangeDays = null,
            todayEpochDay = dAfter,
        )
        val byDayFallback = seriesFallback.points.associateBy { it.epochDay }
        assertEquals(10_000.0, byDayFallback[dBuy]!!.marketValueTry, 1e-4)
        assertEquals(10_000.0, byDayFallback[dSplit]!!.marketValueTry, 1e-4)
        assertEquals(11_000.0, byDayFallback[dAfter]!!.marketValueTry, 1e-4)

        // Foreign USD stock sets usesCurrentFxRateForForeignHistory = true & "Güncel kur bazlı"
        val usTxs = listOf(
            StockTransactionEntity(
                id = 9, portfolioId = 1, symbol = "AAPL", displayCode = "AAPL",
                market = StockMarket.US, currency = StockCurrency.USD,
                type = StockTransactionType.BUY, quantity = 10.0, unitPrice = 200.0,
                transactionDateEpochDay = dBuy,
            ),
        )
        val usQuote = StockQuoteCacheEntity(
            symbol = "AAPL", displayCode = "AAPL", market = StockMarket.US, currency = StockCurrency.USD,
            regularMarketPrice = 220.0,
            dailyHistoryJson = StockMarketService.serializeDailyHistory(listOf(StockChartPoint(dBuy, 200.0), StockChartPoint(dAfter, 220.0))),
        )
        val fx = ExchangeRateState(usdToTry = 40.0, eurToTry = 44.0)
        val usSeries = StockPortfolioCalculator.computePortfolioPerformanceSeries(
            transactions = usTxs,
            quotesBySymbol = mapOf("AAPL" to usQuote),
            fxRates = fx,
            rangeDays = null,
            todayEpochDay = dAfter,
        )
        assertTrue(usSeries.usesCurrentFxRateForForeignHistory)
        assertEquals("Güncel kur bazlı", usSeries.fxNoteTr)
        assertEquals(88_000.0, usSeries.points.last().marketValueTry, 1e-4)
    }

    @Test
    fun stockCalculator_mixedMultiCurrencyPortfolioAggregation() {
        val today = DateUtils.epochDayOf(2026, 4, 15)
        val portfolio = StockPortfolioEntity(id = 1, name = "Karma Portföy", colorKey = PortfolioColor.EMERALD.key)
        val txs = listOf(
            StockTransactionEntity(
                id = 1, portfolioId = 1, symbol = "THYAO.IS", displayCode = "THYAO",
                market = StockMarket.BIST, currency = StockCurrency.TRY,
                type = StockTransactionType.BUY, quantity = 100.0, unitPrice = 300.0,
                transactionDateEpochDay = today - 30,
            ),
            StockTransactionEntity(
                id = 2, portfolioId = 1, symbol = "AAPL", displayCode = "AAPL",
                market = StockMarket.US, currency = StockCurrency.USD,
                type = StockTransactionType.BUY, quantity = 10.0, unitPrice = 200.0,
                transactionDateEpochDay = today - 20,
            ),
        )
        val quotes = mapOf(
            "THYAO.IS" to StockQuoteCacheEntity(
                symbol = "THYAO.IS", displayCode = "THYAO", market = StockMarket.BIST, currency = StockCurrency.TRY,
                regularMarketPrice = 330.0, previousClose = 320.0, changePercent = 3.125,
            ),
            "AAPL" to StockQuoteCacheEntity(
                symbol = "AAPL", displayCode = "AAPL", market = StockMarket.US, currency = StockCurrency.USD,
                regularMarketPrice = 220.0, previousClose = 215.0, changePercent = 2.3256,
            ),
        )
        val fx = ExchangeRateState(usdToTry = 40.0, eurToTry = 44.0)
        val summary = StockPortfolioCalculator.calculatePortfolioSummary(portfolio, txs, quotes, fx)

        // THYAO: 100 * 330 = 33,000 TRY (cost 30,000)
        // AAPL: 10 * 220 * 40 = 88,000 TRY (cost 80,000)
        assertEquals(121_000.0, summary.totalMarketValueTry, 1e-4)
        assertEquals(110_000.0, summary.totalCostBasisTry, 1e-4)
        assertEquals(11_000.0, summary.totalUnrealizedPnLTry, 1e-4)
        assertEquals(10.0, summary.totalUnrealizedPnLPercent, 1e-4)
        assertEquals(2, summary.marketAllocations.size)
        assertEquals(2, summary.currencyAllocations.size)
        assertTrue(summary.hasForeignHoldings)
    }

    // -------------------------------------------------------------------------
    // 2. VaultValidator & CryptoVault
    // -------------------------------------------------------------------------
    @Test
    fun vaultValidator_trIbanMod97_masking_and_forbiddenKeywordGuard() {
        // Known valid Turkish IBAN (ISO 7064 Mod-97 == 1): TR330006100519786457841326
        val valid = VaultValidator.validateIban("tr33 0006 1005 1978 6457 8413 26")
        assertTrue(valid.isTurkishIban)
        assertTrue(valid.isValid)
        assertNull(valid.warningMessageTr)
        assertEquals("TR33 0006 1005 1978 6457 8413 26", valid.formatted)

        // Tampered check digit -> fails Mod-97
        val badChecksum = VaultValidator.validateIban("TR340006100519786457841326")
        assertTrue(badChecksum.isTurkishIban)
        assertFalse(badChecksum.isValid)
        assertNotNull(badChecksum.warningMessageTr)

        // Wrong length TR IBAN
        val shortTr = VaultValidator.validateIban("TR33000610051978")
        assertFalse(shortTr.isValid)

        // Foreign IBAN (Germany DE89370400440532013000 is valid Mod-97)
        val validDe = VaultValidator.validateIban("DE89 3704 0044 0532 0130 00")
        assertFalse(validDe.isTurkishIban)
        assertTrue(validDe.isValid)

        // Masked previews
        assertEquals(
            "TR•• •••• •••• 1326",
            VaultValidator.buildMaskedPreview(VaultCategory.IBAN_BANK, "TR330006100519786457841326"),
        )
        assertEquals(
            "•••• •••• 5678",
            VaultValidator.buildMaskedPreview(VaultCategory.CUSTOMER_NUMBER, "12345678"),
        )

        // Forbidden secret keyword guard
        assertNotNull(VaultValidator.detectForbiddenSecretKeywords("Kart şifrem"))
        assertNotNull(VaultValidator.detectForbiddenSecretKeywords("Banka", "PIN kodu 1234"))
        assertNotNull(VaultValidator.detectForbiddenSecretKeywords("Kredi kartı CVV"))
        assertNotNull(VaultValidator.detectForbiddenSecretKeywords("Mobil parola"))
        // Ordinary Turkish words must NOT trigger false positives
        assertNull(VaultValidator.detectForbiddenSecretKeywords("Pınar Hanım Maaş Hesabı", "Şişli Şubesi"))

        // AES-256-GCM CryptoVault round-trip
        val vault = createTestCryptoVault()
        val secretIban = "TR33 0006 1005 1978 6457 8413 26"
        val encrypted = vault.encrypt(secretIban)
        assertTrue(encrypted.startsWith("enc_v1:"))
        assertFalse(encrypted.contains("TR33"))
        val dec = vault.decrypt(encrypted)
        assertTrue(dec is SecretDecryptResult.Success)
        assertEquals(secretIban, (dec as SecretDecryptResult.Success).plainText)
    }

    // -------------------------------------------------------------------------
    // 3. Room v11 + Repository + Backup v5 (.vpbackup index remapping) +
    //    Plaintext/CSV exclusion + Panic Wipe
    // -------------------------------------------------------------------------
    @Test
    fun backupV5_encryptedVaultRemapsForeignKeys_plaintextExcludesVault_and_panicWipeClearsAll() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db1 = Room.inMemoryDatabaseBuilder(context, VadePlanDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val db2 = Room.inMemoryDatabaseBuilder(context, VadePlanDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val prefs = ReminderPreferences(context, createTestCryptoVault())
        val crypto = createTestCryptoVault()
        val repo1 = DebtRepository(db1.vadePlanDao(), prefs, cryptoVault = crypto)
        val repo2 = DebtRepository(db2.vadePlanDao(), prefs, cryptoVault = crypto)

        try {
            val today = DateUtils.epochDayOf(2026, 4, 15)
            // Insert dummy debt first and delete it so debt ID in db1 starts at 2 (different from db2's ID = 1!)
            val dummyDebtId = repo1.createDebtWithSchedule(
                title = "Silinecek", institution = "X", category = DebtCategory.LOAN,
                planType = PlanType.SINGLE_DEADLINE, amountValue = 1000.0,
                amountInputMode = com.example.data.model.AmountInputMode.TOTAL_DEBT,
                installmentCount = 1, firstDueDateEpochDay = today, reminderDaysBefore = 3,
                tags = emptyList(), notes = "",
            )
            repo1.deleteDebt(dummyDebtId)

            val debtId = repo1.createDebtWithSchedule(
                title = "Konut Kredisi", institution = "Garanti BBVA", category = DebtCategory.LOAN,
                planType = PlanType.SINGLE_DEADLINE, amountValue = 50_000.0,
                amountInputMode = com.example.data.model.AmountInputMode.TOTAL_DEBT,
                installmentCount = 1, firstDueDateEpochDay = today, reminderDaysBefore = 3,
                tags = emptyList(), notes = "",
            )
            val annualId = repo1.addAnnualExpense(
                title = "Araç Kasko", category = AnnualExpenseCategory.KASKO,
                recurrence = AnnualRecurrence.YEARLY, amount = 18_000.0,
                nextDueDateEpochDay = today + 60, warningDaysBefore = 30,
                tags = emptyList(), notes = "",
            )

            // Add encrypted vault items linked to debtId and annualId
            val secretIban = "TR33 0006 1005 1978 6457 8413 26"
            repo1.addVaultItem(
                title = "Kredi Ödeme IBAN",
                category = VaultCategory.IBAN_BANK,
                institution = "Garanti BBVA",
                primaryValue = secretIban,
                secondaryValue = "Ahmet Yılmaz",
                notes = "Otomatik ödeme hesabı",
                linkedDebtId = debtId,
                isFavorite = true,
            )
            repo1.addVaultItem(
                title = "Kasko Poliçesi",
                category = VaultCategory.INSURANCE_POLICY,
                institution = "Allianz",
                primaryValue = "POL-2026-998877",
                secondaryValue = "34 ABC 123",
                linkedAnnualExpenseId = annualId,
            )

            // Verify raw Room entity stores ciphertext, NOT plaintext IBAN
            val rawVaultRows = db1.vadePlanDao().getAllVaultItemsOnce()
            assertEquals(2, rawVaultRows.size)
            assertTrue(rawVaultRows.first().encryptedPrimaryValue.startsWith("enc_v1:"))
            assertFalse(rawVaultRows.first().encryptedPrimaryValue.contains("TR33"))

            // Add Stock Portfolio + Transactions
            val portfolioId = repo1.addStockPortfolio("Uzun Vade BIST", PortfolioColor.EMERALD.key, "Temettü hisseleri")
            repo1.addStockTransaction(
                portfolioId = portfolioId, symbol = "THYAO.IS", displayCode = "THYAO",
                companyName = "Türk Hava Yolları", market = StockMarket.BIST, currency = StockCurrency.TRY,
                type = StockTransactionType.BUY, quantity = 50.0, unitPrice = 300.0, commission = 15.0,
                transactionDateEpochDay = today - 10,
            )

            // 1) Plaintext JSON MUST EXCLUDE vault items, MUST INCLUDE stock portfolio/tx
            val plainExport = repo1.exportBackupJson(includePersonalization = true, includeVault = false)
            val plainObj = JSONObject(plainExport)
            assertEquals(BackupManager.BACKUP_SCHEMA_VERSION, plainObj.getInt("version"))
            assertFalse(plainObj.has("vaultItems"))
            assertFalse(plainExport.contains("TR33 0006"))
            assertFalse(plainExport.contains("POL-2026-998877"))
            assertEquals(1, plainObj.getJSONArray("stockPortfolios").length())
            assertEquals(1, plainObj.getJSONArray("stockTransactions").length())

            // 2) CSV export MUST EXCLUDE vault items, MUST INCLUDE stock transactions
            val csv = repo1.exportCsv()
            assertFalse(csv.contains("TR33 0006"))
            assertFalse(csv.contains("POL-2026-998877"))
            assertTrue(csv.contains("Hisse_BUY"))
            assertTrue(csv.contains("THYAO"))

            // 3) Encrypted .vpbackup export WITH vault -> encrypt -> decrypt -> restore into db2
            val vaultExport = repo1.exportBackupJson(includePersonalization = true, includeVault = true)
            val encryptedEnvelope = EncryptedBackupManager.encryptJsonPayload(
                plainJson = vaultExport,
                passwordChars = "StrongVault!2026".toCharArray(),
                base64 = jvmBase64,
                iterations = 100_000,
            ).getOrThrow()
            assertFalse(encryptedEnvelope.contains("TR33"))

            val decryptedJson = EncryptedBackupManager.decryptEnvelopeToJson(
                envelopeText = encryptedEnvelope,
                passwordChars = "StrongVault!2026".toCharArray(),
                base64 = jvmBase64,
            ).getOrThrow()
            val payload = BackupManager.parseBackupJson(decryptedJson).getOrThrow()
            assertTrue(payload.hasVaultSection)
            assertEquals(2, payload.vaultItems.size)
            assertEquals(0, payload.vaultItems[0].linkedDebtIndex)
            assertEquals(0, payload.vaultItems[1].linkedAnnualExpenseIndex)

            // Restore into fresh db2 where new debtId will be 1 (distinct from db1's debtId = 2!)
            repo2.applyBackupPayload(payload, applyPersonalization = false)

            val restoredDebts = db2.vadePlanDao().getAllDebtsWithInstallmentsOnce()
            val restoredAnnuals = db2.vadePlanDao().getAllAnnualExpensesOnce()
            val restoredVault = db2.vadePlanDao().getAllVaultItemsOnce()
            val restoredPortfolios = db2.vadePlanDao().getAllStockPortfoliosOnce()
            val restoredStockTxs = db2.vadePlanDao().getAllStockTransactionsOnce()

            assertEquals(1, restoredDebts.size)
            val newDebtId = restoredDebts.first().debt.id
            assertNotEquals(debtId, newDebtId) // proves genuine ID remapping happened!
            val newAnnualId = restoredAnnuals.first().id

            assertEquals(2, restoredVault.size)
            val ibanVaultRow = restoredVault.first { it.category == VaultCategory.IBAN_BANK }
            val policyVaultRow = restoredVault.first { it.category == VaultCategory.INSURANCE_POLICY }
            assertEquals(newDebtId, ibanVaultRow.linkedDebtId)
            assertEquals(newAnnualId, policyVaultRow.linkedAnnualExpenseId)
            assertEquals(secretIban, repo2.decryptVaultItem(ibanVaultRow).primaryValue)
            assertEquals("POL-2026-998877", repo2.decryptVaultItem(policyVaultRow).primaryValue)

            assertEquals(1, restoredPortfolios.size)
            assertEquals(1, restoredStockTxs.size)
            assertEquals(restoredPortfolios.first().id, restoredStockTxs.first().portfolioId)

            // 4) Panic Wipe clears all 4 new tables completely
            db2.vadePlanDao().upsertStockQuote(
                StockQuoteCacheEntity(symbol = "THYAO.IS", displayCode = "THYAO", regularMarketPrice = 310.0),
            )
            db2.vadePlanDao().wipeAllTables()
            assertTrue(db2.vadePlanDao().getAllVaultItemsOnce().isEmpty())
            assertTrue(db2.vadePlanDao().getAllStockPortfoliosOnce().isEmpty())
            assertTrue(db2.vadePlanDao().getAllStockTransactionsOnce().isEmpty())
            assertTrue(db2.vadePlanDao().getAllStockQuotesOnce().isEmpty())
        } finally {
            db1.close()
            db2.close()
        }
    }

    // -------------------------------------------------------------------------
    // 4. Real SQLite v10 -> v11 MIGRATION_10_11 Verification + FK Integrity
    // -------------------------------------------------------------------------
    @Test
    fun roomMigration_10_to_11_preservesDataAndEnforcesForeignKeys() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "vadeplan_mig_test_${System.nanoTime()}.db"
        val dbFile: File = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        // Step 1: Create exact Room v10 database tables & seed v10 records
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { sqlite ->
            sqlite.execSQL(
                "CREATE TABLE IF NOT EXISTS `debts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `institution` TEXT NOT NULL, `category` TEXT NOT NULL, `planType` TEXT NOT NULL, `totalAmount` REAL NOT NULL, `installmentCount` INTEGER NOT NULL, `firstDueDateEpochDay` INTEGER NOT NULL, `maturityDateEpochDay` INTEGER NOT NULL, `reminderDaysBefore` INTEGER NOT NULL, `isAutoPay` INTEGER NOT NULL, `tags` TEXT NOT NULL, `notes` TEXT NOT NULL, `renewalPolicyType` TEXT NOT NULL, `renewalDateEpochDay` INTEGER, `renewalWarningDaysBefore` INTEGER NOT NULL, `principalAmount` REAL NOT NULL, `monthlyInterestRate` REAL NOT NULL, `includeKkdfBsmv` INTEGER NOT NULL, `originalTermMonths` INTEGER NOT NULL, `priorPaidInstallments` INTEGER NOT NULL, `createdAtMillis` INTEGER NOT NULL, `isArchived` INTEGER NOT NULL, `archivedAtEpochDay` INTEGER, `archivedUsdRate` REAL, `archivedEurRate` REAL, `archivedGoldGramRate` REAL, `archivedGoldQuarterRate` REAL)",
            )
            sqlite.execSQL(
                "CREATE TABLE IF NOT EXISTS `installments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `debtId` INTEGER NOT NULL, `installmentNumber` INTEGER NOT NULL, `totalInstallments` INTEGER NOT NULL, `amount` REAL NOT NULL, `dueDateEpochDay` INTEGER NOT NULL, `isPaid` INTEGER NOT NULL, `paidAtMillis` INTEGER, `isAmountPending` INTEGER NOT NULL, FOREIGN KEY(`debtId`) REFERENCES `debts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
            sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_installments_debtId` ON `installments` (`debtId`)")
            sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_installments_dueDateEpochDay` ON `installments` (`dueDateEpochDay`)")
            sqlite.execSQL(
                "CREATE TABLE IF NOT EXISTS `incomes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `source` TEXT NOT NULL, `category` TEXT NOT NULL, `frequency` TEXT NOT NULL, `amount` REAL NOT NULL, `dateEpochDay` INTEGER NOT NULL, `isActive` INTEGER NOT NULL, `notes` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL)",
            )
            sqlite.execSQL(
                "CREATE TABLE IF NOT EXISTS `savings_goals` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `currency` TEXT NOT NULL, `targetAmount` REAL NOT NULL, `currentAmount` REAL NOT NULL, `targetDateEpochDay` INTEGER, `notes` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL)",
            )
            sqlite.execSQL(
                "CREATE TABLE IF NOT EXISTS `personal_ledger` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `personName` TEXT NOT NULL, `direction` TEXT NOT NULL, `currency` TEXT NOT NULL, `amount` REAL NOT NULL, `dueDateEpochDay` INTEGER, `isSettled` INTEGER NOT NULL, `notes` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL)",
            )
            sqlite.execSQL(
                "CREATE TABLE IF NOT EXISTS `annual_expenses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `category` TEXT NOT NULL, `recurrence` TEXT NOT NULL, `amount` REAL NOT NULL, `nextDueDateEpochDay` INTEGER NOT NULL, `warningDaysBefore` INTEGER NOT NULL, `tags` TEXT NOT NULL, `notes` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL)",
            )
            sqlite.execSQL(
                "CREATE TABLE IF NOT EXISTS `ai_analysis_history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `createdAtMillis` INTEGER NOT NULL, `focusKey` TEXT NOT NULL, `modelUsed` TEXT NOT NULL, `headline` TEXT NOT NULL, `riskLevel` TEXT NOT NULL, `reportJson` TEXT NOT NULL)",
            )
            sqlite.execSQL(
                "CREATE TABLE IF NOT EXISTS `savings_assets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `assetType` TEXT NOT NULL, `quantity` REAL NOT NULL, `purchaseUnitPriceTry` REAL, `customUnitPriceTry` REAL, `locationOrCustody` TEXT NOT NULL, `notes` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL)",
            )
            sqlite.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            sqlite.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '5a4e801fe2a572c9105c4446d2e7d1c8')")
            sqlite.execSQL(
                "INSERT INTO `debts` (`id`, `title`, `institution`, `category`, `planType`, `totalAmount`, `installmentCount`, `firstDueDateEpochDay`, `maturityDateEpochDay`, `reminderDaysBefore`, `isAutoPay`, `tags`, `notes`, `renewalPolicyType`, `renewalDateEpochDay`, `renewalWarningDaysBefore`, `principalAmount`, `monthlyInterestRate`, `includeKkdfBsmv`, `originalTermMonths`, `priorPaidInstallments`, `createdAtMillis`, `isArchived`) VALUES (42, 'Eski Kredi', 'Akbank', 'LOAN', 'SINGLE_DEADLINE', 15000.0, 1, 20500, 20500, 3, 0, '', '', '', NULL, 0, 15000.0, 0.0, 1, 1, 0, 1700000000000, 0)",
            )
            sqlite.execSQL(
                "INSERT INTO `annual_expenses` (`id`, `title`, `category`, `recurrence`, `amount`, `nextDueDateEpochDay`, `warningDaysBefore`, `tags`, `notes`, `createdAtMillis`) VALUES (7, 'Eski Trafik', 'TRAFFIC_INSURANCE', 'YEARLY', 8500.0, 20700, 14, 'arac', '', 1700000000000)",
            )
            sqlite.version = 10
        }

        // Step 2: Open Room v12 with MIGRATION_10_11 + MIGRATION_11_12 (no fallbackToDestructiveMigration!)
        val migratedDb = Room.databaseBuilder(context, VadePlanDatabase::class.java, dbName)
            .addMigrations(VadePlanDatabase.MIGRATION_10_11, VadePlanDatabase.MIGRATION_11_12)
            .allowMainThreadQueries()
            .build()

        try {
            val dao = migratedDb.vadePlanDao()
            val debts = dao.getAllDebtsWithInstallmentsOnce()
            assertEquals(1, debts.size)
            assertEquals(42L, debts.first().debt.id)
            assertEquals("Eski Kredi", debts.first().debt.title)

            val expenses = dao.getAllAnnualExpensesOnce()
            assertEquals(1, expenses.size)
            assertEquals(7L, expenses.first().id)
            assertEquals(1, expenses.first().installmentCount)
            assertEquals("", expenses.first().companyName)

            // Verify vault_items FK ON DELETE SET NULL
            val vId = dao.insertVaultItem(
                VaultItemEntity(
                    title = "Kredi IBAN",
                    category = VaultCategory.IBAN_BANK,
                    encryptedPrimaryValue = "enc_v1:dummy",
                    maskedPreview = "TR•• •••• •••• 1326",
                    linkedDebtId = 42L,
                ),
            )
            dao.deleteDebtById(42L)
            val vaultAfterDebtDelete = dao.getVaultItemByIdOnce(vId)
            assertNotNull(vaultAfterDebtDelete)
            assertNull(vaultAfterDebtDelete!!.linkedDebtId)

            // Verify stock_transactions FK ON DELETE CASCADE
            val pId = dao.insertStockPortfolio(StockPortfolioEntity(name = "BIST"))
            dao.insertStockTransaction(
                StockTransactionEntity(
                    portfolioId = pId, symbol = "ASELS.IS", displayCode = "ASELS",
                    type = StockTransactionType.BUY, quantity = 10.0, unitPrice = 90.0,
                    transactionDateEpochDay = 20500L,
                ),
            )
            assertEquals(1, dao.getAllStockTransactionsOnce().size)
            dao.deleteStockPortfolioById(pId)
            assertTrue(dao.getAllStockTransactionsOnce().isEmpty())
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    @Test
    fun roomMigration_11_to_12_addsPolicyInstallmentCountAndCompanyName() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_11_12_test.db"
        val dbFile: File = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()
        if (dbFile.exists()) dbFile.delete()

        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { sqlite ->
            sqlite.execSQL(
                "CREATE TABLE IF NOT EXISTS `debts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `institution` TEXT NOT NULL, `category` TEXT NOT NULL, `planType` TEXT NOT NULL, `totalAmount` REAL NOT NULL, `installmentCount` INTEGER NOT NULL, `firstDueDateEpochDay` INTEGER NOT NULL, `maturityDateEpochDay` INTEGER NOT NULL, `reminderDaysBefore` INTEGER NOT NULL, `isAutoPay` INTEGER NOT NULL, `tags` TEXT NOT NULL, `notes` TEXT NOT NULL, `renewalPolicyType` TEXT NOT NULL, `renewalDateEpochDay` INTEGER, `renewalWarningDaysBefore` INTEGER NOT NULL, `principalAmount` REAL NOT NULL, `monthlyInterestRate` REAL NOT NULL, `includeKkdfBsmv` INTEGER NOT NULL, `originalTermMonths` INTEGER NOT NULL, `priorPaidInstallments` INTEGER NOT NULL, `createdAtMillis` INTEGER NOT NULL, `isArchived` INTEGER NOT NULL, `archivedAtEpochDay` INTEGER, `archivedUsdRate` REAL, `archivedEurRate` REAL, `archivedGoldGramRate` REAL, `archivedGoldQuarterRate` REAL)",
            )
            sqlite.execSQL(
                "CREATE TABLE IF NOT EXISTS `installments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `debtId` INTEGER NOT NULL, `installmentNumber` INTEGER NOT NULL, `totalInstallments` INTEGER NOT NULL, `amount` REAL NOT NULL, `dueDateEpochDay` INTEGER NOT NULL, `isPaid` INTEGER NOT NULL, `paidAtMillis` INTEGER, `isAmountPending` INTEGER NOT NULL, FOREIGN KEY(`debtId`) REFERENCES `debts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
            sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_installments_debtId` ON `installments` (`debtId`)")
            sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_installments_dueDateEpochDay` ON `installments` (`dueDateEpochDay`)")
            sqlite.execSQL(
                "CREATE TABLE IF NOT EXISTS `incomes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `source` TEXT NOT NULL, `category` TEXT NOT NULL, `frequency` TEXT NOT NULL, `amount` REAL NOT NULL, `dateEpochDay` INTEGER NOT NULL, `isActive` INTEGER NOT NULL, `notes` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL)",
            )
            sqlite.execSQL(
                "CREATE TABLE IF NOT EXISTS `savings_goals` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `currency` TEXT NOT NULL, `targetAmount` REAL NOT NULL, `currentAmount` REAL NOT NULL, `targetDateEpochDay` INTEGER, `notes` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL)",
            )
            sqlite.execSQL(
                "CREATE TABLE IF NOT EXISTS `personal_ledger` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `personName` TEXT NOT NULL, `direction` TEXT NOT NULL, `currency` TEXT NOT NULL, `amount` REAL NOT NULL, `dueDateEpochDay` INTEGER, `isSettled` INTEGER NOT NULL, `notes` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL)",
            )
            sqlite.execSQL(
                "CREATE TABLE IF NOT EXISTS `annual_expenses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `category` TEXT NOT NULL, `recurrence` TEXT NOT NULL, `amount` REAL NOT NULL, `nextDueDateEpochDay` INTEGER NOT NULL, `warningDaysBefore` INTEGER NOT NULL, `tags` TEXT NOT NULL, `notes` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL)",
            )
            sqlite.execSQL(
                "CREATE TABLE IF NOT EXISTS `ai_analysis_history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `createdAtMillis` INTEGER NOT NULL, `focusKey` TEXT NOT NULL, `modelUsed` TEXT NOT NULL, `headline` TEXT NOT NULL, `riskLevel` TEXT NOT NULL, `reportJson` TEXT NOT NULL)",
            )
            sqlite.execSQL(
                "CREATE TABLE IF NOT EXISTS `savings_assets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `assetType` TEXT NOT NULL, `quantity` REAL NOT NULL, `purchaseUnitPriceTry` REAL, `customUnitPriceTry` REAL, `locationOrCustody` TEXT NOT NULL, `notes` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL)",
            )
            sqlite.execSQL(
                "CREATE TABLE IF NOT EXISTS `vault_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `category` TEXT NOT NULL, `institution` TEXT NOT NULL, `encryptedPrimaryValue` TEXT NOT NULL, `encryptedSecondaryValue` TEXT NOT NULL, `maskedPreview` TEXT NOT NULL, `encryptedNotes` TEXT NOT NULL, `linkedDebtId` INTEGER, `linkedAnnualExpenseId` INTEGER, `isFavorite` INTEGER NOT NULL, `createdAtMillis` INTEGER NOT NULL, `updatedAtMillis` INTEGER NOT NULL, FOREIGN KEY(`linkedDebtId`) REFERENCES `debts`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL , FOREIGN KEY(`linkedAnnualExpenseId`) REFERENCES `annual_expenses`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
            )
            sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_vault_items_linkedDebtId` ON `vault_items` (`linkedDebtId`)")
            sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_vault_items_linkedAnnualExpenseId` ON `vault_items` (`linkedAnnualExpenseId`)")
            sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_vault_items_category` ON `vault_items` (`category`)")
            sqlite.execSQL(
                "CREATE TABLE IF NOT EXISTS `stock_portfolios` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `colorKey` TEXT NOT NULL, `description` TEXT NOT NULL, `sortOrder` INTEGER NOT NULL, `createdAtMillis` INTEGER NOT NULL)",
            )
            sqlite.execSQL(
                "CREATE TABLE IF NOT EXISTS `stock_transactions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `portfolioId` INTEGER NOT NULL, `symbol` TEXT NOT NULL, `displayCode` TEXT NOT NULL, `companyName` TEXT NOT NULL, `market` TEXT NOT NULL, `currency` TEXT NOT NULL, `type` TEXT NOT NULL, `quantity` REAL NOT NULL, `unitPrice` REAL NOT NULL, `commission` REAL NOT NULL, `splitMultiplier` REAL NOT NULL, `dividendTotalNet` REAL NOT NULL, `dividendPerShare` REAL NOT NULL, `transactionDateEpochDay` INTEGER NOT NULL, `notes` TEXT NOT NULL, `createdAtMillis` INTEGER NOT NULL, FOREIGN KEY(`portfolioId`) REFERENCES `stock_portfolios`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
            sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_transactions_portfolioId` ON `stock_transactions` (`portfolioId`)")
            sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_transactions_portfolioId_symbol` ON `stock_transactions` (`portfolioId`, `symbol`)")
            sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_transactions_transactionDateEpochDay` ON `stock_transactions` (`transactionDateEpochDay`)")
            sqlite.execSQL(
                "CREATE TABLE IF NOT EXISTS `stock_quote_cache` (`symbol` TEXT NOT NULL, `displayCode` TEXT NOT NULL, `companyName` TEXT NOT NULL, `market` TEXT NOT NULL, `currency` TEXT NOT NULL, `regularMarketPrice` REAL NOT NULL, `previousClose` REAL NOT NULL, `changePercent` REAL NOT NULL, `lastUpdatedMillis` INTEGER NOT NULL, `dailyHistoryJson` TEXT NOT NULL, `splitEventsJson` TEXT NOT NULL, `isManualOverride` INTEGER NOT NULL, PRIMARY KEY(`symbol`))",
            )
            sqlite.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
            sqlite.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '0c90850fe77cb7270bacaaf346008820')")
            sqlite.execSQL(
                "INSERT INTO `annual_expenses` (`id`, `title`, `category`, `recurrence`, `amount`, `nextDueDateEpochDay`, `warningDaysBefore`, `tags`, `notes`, `createdAtMillis`) VALUES (11, 'Kasko Poliçesi', 'KASKO', 'YEARLY', 18000.0, 20800, 30, 'arac', 'Eski kayıt', 1700000000000)",
            )
            sqlite.version = 11
        }

        val migratedDb = Room.databaseBuilder(context, VadePlanDatabase::class.java, dbName)
            .addMigrations(VadePlanDatabase.MIGRATION_11_12)
            .allowMainThreadQueries()
            .build()

        try {
            val dao = migratedDb.vadePlanDao()
            val list = dao.getAllAnnualExpensesOnce()
            assertEquals(1, list.size)
            assertEquals("Kasko Poliçesi", list.first().title)
            assertEquals(18000.0, list.first().amount, 0.001)
            assertEquals(1, list.first().installmentCount)
            assertEquals("", list.first().companyName)

            val newId = dao.insertAnnualExpense(
                AnnualExpenseEntity(
                    title = "Yeni DASK",
                    category = AnnualExpenseCategory.DASK,
                    recurrence = AnnualRecurrence.YEARLY,
                    amount = 2400.0,
                    nextDueDateEpochDay = 20900L,
                    warningDaysBefore = 60,
                    installmentCount = 4,
                    companyName = "Anadolu Sigorta",
                )
            )
            val saved = dao.getAllAnnualExpensesOnce().first { it.id == newId }
            assertEquals(4, saved.installmentCount)
            assertEquals("Anadolu Sigorta", saved.companyName)
        } finally {
            migratedDb.close()
            dbFile.delete()
        }
    }

    // -------------------------------------------------------------------------
    // 5. HostAllowlistInterceptor, ExchangeRateService (TCMB + Gold Spread +
    //    Yahoo Futures label), StockMarketService & StockCatalog
    // -------------------------------------------------------------------------
    @Test
    fun networkAllowlist_tcmbXml_goldSpread_yahooChartParsing_and_catalog() {
        val interceptor = HostAllowlistInterceptor()

        // New allowlisted HTTPS hosts succeed
        listOf(
            "https://query1.finance.yahoo.com/v8/finance/chart/THYAO.IS?range=1y&interval=1d",
            "https://query2.finance.yahoo.com/v1/finance/search?q=THYAO",
            "https://www.tcmb.gov.tr/kurlar/today.xml",
        ).forEach { url ->
            val resp = interceptor.intercept(FakeChain(Request.Builder().url(url).build()))
            assertEquals(200, resp.code)
        }

        // HTTP TCMB redirect/request MUST be blocked
        try {
            interceptor.intercept(FakeChain(Request.Builder().url("http://www.tcmb.gov.tr/kurlar/today.xml").build()))
            fail("Expected HTTP TCMB request to be blocked")
        } catch (_: IOException) {
            // expected
        }

        // TCMB XML parsing (ForexSelling + Tarih attribute)
        val sampleTcmbXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <Tarih_Date Tarih="21.12.2026" Date="12/21/2026" Bulten_No="2026/240">
                <Currency CrossOrder="0" Kod="USD" CurrencyCode="USD">
                    <ForexBuying>39.8500</ForexBuying>
                    <ForexSelling>39.9215</ForexSelling>
                </Currency>
                <Currency CrossOrder="9" Kod="EUR" CurrencyCode="EUR">
                    <ForexBuying>43.1000</ForexBuying>
                    <ForexSelling>43.2550</ForexSelling>
                </Currency>
            </Tarih_Date>
        """.trimIndent()
        val tcmbQuote = ExchangeRateService.parseTcmbXml(sampleTcmbXml)
        assertEquals(39.9215, tcmbQuote.usdToTry, 1e-6)
        assertEquals(43.2550, tcmbQuote.eurToTry, 1e-6)
        assertEquals("21.12.2026", tcmbQuote.dateLabel)
        assertEquals("TCMB Resmi (Satış)", tcmbQuote.sourceLabel)

        // Gold spread calculation & Futures label formatting
        assertEquals(4000.0, ExchangeRateService.applyGoldSpread(4000.0, 0.0), 1e-6)
        assertEquals(4100.0, ExchangeRateService.applyGoldSpread(4000.0, 2.5), 1e-6)
        assertEquals("Yahoo Vadeli (GC=F)", ExchangeRateService.formatGoldSourceWithSpread("Yahoo Vadeli (GC=F)", 0.0))
        assertTrue(
            ExchangeRateService.formatGoldSourceWithSpread("Yahoo Vadeli (GC=F)", 1.5)
                .contains("Vadeli (GC=F)"),
        )

        // StockMarketService: range="max" uses interval="1wk" (2 MB cap safety)
        assertEquals("1wk", StockMarketService.resolveIntervalForRange("max"))
        assertEquals("1d", StockMarketService.resolveIntervalForRange("1y"))

        // StockMarketService: Yahoo v8 chart JSON with events.splits
        val sampleYahooChart = """
            {
              "chart": {
                "result": [
                  {
                    "meta": {
                      "currency": "TRY",
                      "symbol": "THYAO.IS",
                      "exchangeName": "IST",
                      "shortName": "TURK HAVA YOLLARI",
                      "regularMarketPrice": 315.5,
                      "previousClose": 300.0
                    },
                    "timestamp": [1740000000, 1740086400],
                    "events": {
                      "splits": {
                        "1740000000": {
                          "date": 1740000000,
                          "numerator": 2,
                          "denominator": 1
                        }
                      }
                    },
                    "indicators": {
                      "quote": [
                        {
                          "close": [300.0, 315.5]
                        }
                      ]
                    }
                  }
                ],
                "error": null
              }
            }
        """.trimIndent()
        val parsedQuote = StockMarketService.parseYahooChartJson(sampleYahooChart, "THYAO.IS", 1_750_000_000_000L).getOrThrow()
        assertEquals("THYAO.IS", parsedQuote.symbol)
        assertEquals("THYAO", parsedQuote.displayCode)
        assertEquals(StockMarket.BIST, parsedQuote.market)
        assertEquals(StockCurrency.TRY, parsedQuote.currency)
        assertEquals(315.5, parsedQuote.regularMarketPrice, 1e-4)
        assertEquals(5.1667, parsedQuote.changePercent, 1e-3)
        val parsedHistory = StockMarketService.parseDailyHistoryJson(parsedQuote.dailyHistoryJson)
        assertEquals(2, parsedHistory.size)
        val parsedSplits = StockMarketService.parseSplitEventsJson(parsedQuote.splitEventsJson)
        assertEquals(1, parsedSplits.size)
        assertEquals(2.0, parsedSplits.first().multiplier, 1e-6)

        // Offline StockCatalog Turkish-aware search
        assertTrue(StockCatalog.searchLocal("Türk Hava").any { it.symbol == "THYAO.IS" })
        assertTrue(StockCatalog.searchLocal("nvidia").any { it.symbol == "NVDA" })
    }

    private class FakeChain(private val req: Request) : Interceptor.Chain {
        override fun request(): Request = req
        override fun proceed(request: Request): Response = Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body("{}".toResponseBody("application/json".toMediaType()))
            .build()

        override fun connection(): Connection? = null
        override fun call(): Call = throw UnsupportedOperationException()
        override fun connectTimeoutMillis(): Int = 10_000
        override fun withConnectTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this
        override fun readTimeoutMillis(): Int = 10_000
        override fun withReadTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this
        override fun writeTimeoutMillis(): Int = 10_000
        override fun withWriteTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this
    }
}
