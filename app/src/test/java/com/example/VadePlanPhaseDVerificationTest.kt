package com.example

import com.example.data.DateUtils
import com.example.data.StockPortfolioCalculator
import com.example.data.model.ExchangeRateState
import com.example.data.model.StockCurrency
import com.example.data.model.StockMarket
import com.example.data.model.StockPortfolioEntity
import com.example.data.model.StockQuoteCacheEntity
import com.example.data.model.StockTransactionEntity
import com.example.data.model.StockTransactionType
import com.example.data.model.VaultCategory
import com.example.data.model.VaultItemEntity
import com.example.ui.VadePlanUiState
import com.example.ui.VadePlanViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VadePlanPhaseDVerificationTest {

    private val fx = ExchangeRateState(
        usdToTry = 38.0,
        eurToTry = 41.0,
        goldGramTry = 3600.0,
    )

    @Test
    fun aiFinancialSnapshot_includesAggregateStockTotals_andStrictlyExcludesAllVaultData() {
        val portfolio = StockPortfolioEntity(id = 1L, name = "Temettü Portföyü")
        val txs = listOf(
            StockTransactionEntity(
                id = 1L,
                portfolioId = 1L,
                symbol = "THYAO.IS",
                displayCode = "THYAO",
                companyName = "Türk Hava Yolları",
                market = StockMarket.BIST,
                currency = StockCurrency.TRY,
                type = StockTransactionType.BUY,
                quantity = 100.0,
                unitPrice = 250.0,
                transactionDateEpochDay = DateUtils.epochDayOf(2025, 1, 10),
            ),
            StockTransactionEntity(
                id = 2L,
                portfolioId = 1L,
                symbol = "THYAO.IS",
                displayCode = "THYAO",
                companyName = "Türk Hava Yolları",
                market = StockMarket.BIST,
                currency = StockCurrency.TRY,
                type = StockTransactionType.DIVIDEND,
                dividendTotalNet = 1500.0,
                transactionDateEpochDay = DateUtils.epochDayOf(2025, 4, 15),
            ),
            StockTransactionEntity(
                id = 3L,
                portfolioId = 1L,
                symbol = "AAPL",
                displayCode = "AAPL",
                companyName = "Apple Inc.",
                market = StockMarket.US,
                currency = StockCurrency.USD,
                type = StockTransactionType.BUY,
                quantity = 5.0,
                unitPrice = 200.0,
                transactionDateEpochDay = DateUtils.epochDayOf(2025, 2, 1),
            ),
        )
        val quotes = mapOf(
            "THYAO.IS" to StockQuoteCacheEntity(
                symbol = "THYAO.IS",
                displayCode = "THYAO",
                market = StockMarket.BIST,
                currency = StockCurrency.TRY,
                regularMarketPrice = 300.0,
            ),
            "AAPL" to StockQuoteCacheEntity(
                symbol = "AAPL",
                displayCode = "AAPL",
                market = StockMarket.US,
                currency = StockCurrency.USD,
                regularMarketPrice = 220.0,
            ),
        )
        val stockSummary = StockPortfolioCalculator.calculatePortfolioSummary(
            portfolio = null,
            transactions = txs,
            quotesBySymbol = quotes,
            fxRates = fx,
        )

        val sensitiveVaultItem = VaultItemEntity(
            id = 99L,
            title = "GIZLI_MAAS_IBAN_BASLIK",
            category = VaultCategory.IBAN_BANK,
            institution = "GIZLI_BANKA_ADI",
            encryptedPrimaryValue = "ENC_TR330006100519786457841326",
            encryptedSecondaryValue = "ENC_MUSTERI_99887766",
            encryptedNotes = "ENC_OZEL_KASA_NOTU",
            maskedPreview = "TR33 •••• •••• 1326",
        )

        val state = VadePlanUiState(
            isLoading = false,
            exchangeRateState = fx,
            stockPortfolios = listOf(portfolio),
            stockTransactions = txs,
            stockQuotesBySymbol = quotes,
            allStocksSummary = stockSummary,
            activeStockPortfolioSummary = stockSummary,
            totalAssetsValueTry = 20_000.0,
            totalCombinedNetAssetsTry = 20_000.0 + stockSummary.totalMarketValueTry,
            vaultItems = listOf(sensitiveVaultItem),
        )

        val snapshot = VadePlanViewModel.buildFinancialSnapshot(state)

        // Aggregate stock totals MUST be included
        assertTrue(snapshot.contains("Hisse Senedi Portföyleri Özeti"))
        assertTrue(snapshot.contains("Toplam Net Varlık Portföyü"))
        assertTrue(snapshot.contains("BIST %"))
        assertTrue(snapshot.contains("Yabancı %"))
        assertTrue(snapshot.contains("Toplam Temettü"))

        // Vault data MUST NEVER leak into AI snapshot
        assertFalse(snapshot.contains("GIZLI_MAAS_IBAN_BASLIK"))
        assertFalse(snapshot.contains("GIZLI_BANKA_ADI"))
        assertFalse(snapshot.contains("TR330006100519786457841326"))
        assertFalse(snapshot.contains("TR33 •••• •••• 1326"))
        assertFalse(snapshot.contains("MUSTERI_99887766"))
        assertFalse(snapshot.contains("OZEL_KASA_NOTU"))
    }

    @Test
    fun computeYearlyIncomeSeries_aggregatesDividendsAndRealizedPnLByYear() {
        val txs = listOf(
            StockTransactionEntity(
                id = 1L,
                portfolioId = 1L,
                symbol = "EREGL.IS",
                displayCode = "EREGL",
                market = StockMarket.BIST,
                currency = StockCurrency.TRY,
                type = StockTransactionType.BUY,
                quantity = 100.0,
                unitPrice = 40.0,
                transactionDateEpochDay = DateUtils.epochDayOf(2024, 1, 15),
            ),
            StockTransactionEntity(
                id = 2L,
                portfolioId = 1L,
                symbol = "EREGL.IS",
                displayCode = "EREGL",
                market = StockMarket.BIST,
                currency = StockCurrency.TRY,
                type = StockTransactionType.DIVIDEND,
                dividendTotalNet = 500.0,
                transactionDateEpochDay = DateUtils.epochDayOf(2024, 5, 10),
            ),
            StockTransactionEntity(
                id = 3L,
                portfolioId = 1L,
                symbol = "EREGL.IS",
                displayCode = "EREGL",
                market = StockMarket.BIST,
                currency = StockCurrency.TRY,
                type = StockTransactionType.SELL,
                quantity = 50.0,
                unitPrice = 50.0,
                transactionDateEpochDay = DateUtils.epochDayOf(2024, 11, 20),
            ),
            StockTransactionEntity(
                id = 4L,
                portfolioId = 1L,
                symbol = "EREGL.IS",
                displayCode = "EREGL",
                market = StockMarket.BIST,
                currency = StockCurrency.TRY,
                type = StockTransactionType.DIVIDEND,
                dividendTotalNet = 750.0,
                transactionDateEpochDay = DateUtils.epochDayOf(2025, 5, 12),
            ),
        )

        val yearly = StockPortfolioCalculator.computeYearlyIncomeSeries(
            transactions = txs,
            quotesBySymbol = emptyMap(),
            fxRates = fx,
        )

        assertEquals(2, yearly.size)
        assertEquals("2024", yearly[0].label)
        assertEquals(500.0, yearly[0].dividendTry, 0.01)
        assertEquals(500.0, yearly[0].realizedPnLTry, 0.01) // 50 * (50 - 40)

        assertEquals("2025", yearly[1].label)
        assertEquals(750.0, yearly[1].dividendTry, 0.01)
        assertEquals(0.0, yearly[1].realizedPnLTry, 0.01)
    }

    @Test
    fun portfolioAllocations_sumToOneAcrossAllThreeDimensions() {
        val txs = listOf(
            StockTransactionEntity(
                id = 1L,
                portfolioId = 1L,
                symbol = "THYAO.IS",
                displayCode = "THYAO",
                market = StockMarket.BIST,
                currency = StockCurrency.TRY,
                type = StockTransactionType.BUY,
                quantity = 100.0,
                unitPrice = 300.0,
                transactionDateEpochDay = DateUtils.epochDayOf(2025, 1, 5),
            ),
            StockTransactionEntity(
                id = 2L,
                portfolioId = 1L,
                symbol = "VOO",
                displayCode = "VOO",
                market = StockMarket.US,
                currency = StockCurrency.USD,
                type = StockTransactionType.BUY,
                quantity = 2.0,
                unitPrice = 500.0,
                transactionDateEpochDay = DateUtils.epochDayOf(2025, 1, 6),
            ),
            StockTransactionEntity(
                id = 3L,
                portfolioId = 1L,
                symbol = "VWCE.DE",
                displayCode = "VWCE",
                market = StockMarket.GLOBAL,
                currency = StockCurrency.EUR,
                type = StockTransactionType.BUY,
                quantity = 5.0,
                unitPrice = 120.0,
                transactionDateEpochDay = DateUtils.epochDayOf(2025, 1, 7),
            ),
        )
        val summary = StockPortfolioCalculator.calculatePortfolioSummary(
            portfolio = null,
            transactions = txs,
            quotesBySymbol = emptyMap(),
            fxRates = fx,
        )

        assertEquals(1.0, summary.stockAllocations.sumOf { it.fraction }, 1e-6)
        assertEquals(1.0, summary.marketAllocations.sumOf { it.fraction }, 1e-6)
        assertEquals(1.0, summary.currencyAllocations.sumOf { it.fraction }, 1e-6)
        assertTrue(summary.hasForeignHoldings)
    }

    @Test
    fun holdingCalculation_flagsZeroCostStock_whenCumulativeDividendsExceedCost() {
        val txs = listOf(
            StockTransactionEntity(
                id = 1L,
                portfolioId = 1L,
                symbol = "FROTO.IS",
                displayCode = "FROTO",
                market = StockMarket.BIST,
                currency = StockCurrency.TRY,
                type = StockTransactionType.BUY,
                quantity = 10.0,
                unitPrice = 100.0,
                transactionDateEpochDay = DateUtils.epochDayOf(2020, 1, 10),
            ),
            StockTransactionEntity(
                id = 2L,
                portfolioId = 1L,
                symbol = "FROTO.IS",
                displayCode = "FROTO",
                market = StockMarket.BIST,
                currency = StockCurrency.TRY,
                type = StockTransactionType.DIVIDEND,
                dividendTotalNet = 1200.0,
                transactionDateEpochDay = DateUtils.epochDayOf(2025, 4, 1),
            ),
        )
        val holding = StockPortfolioCalculator.calculateHolding("FROTO.IS", txs, null, fx)
        assertTrue(holding.isZeroCostStock)
        assertEquals(0.0, holding.dividendAdjustedAvgCost, 1e-6)
    }
}
