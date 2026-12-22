package com.example.data

import com.example.data.model.ExchangeRateState
import com.example.data.model.StockChartPoint
import com.example.data.model.StockCurrency
import com.example.data.model.StockMarket
import com.example.data.model.StockPortfolioEntity
import com.example.data.model.StockQuoteCacheEntity
import com.example.data.model.StockSplitEvent
import com.example.data.model.StockTransactionEntity
import com.example.data.model.StockTransactionType
import com.example.data.network.StockMarketService
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class AnnotatedStockTransaction(
    val transaction: StockTransactionEntity,
    val sharesBefore: Double,
    val sharesAfter: Double,
    val realizedPnLDelta: Double = 0.0,
    val bonusSharesDelta: Double = 0.0,
    val computedDividendNet: Double = 0.0,
)

data class StockHoldingSummary(
    val symbol: String,
    val displayCode: String,
    val companyName: String,
    val market: StockMarket,
    val currency: StockCurrency,
    val currentShares: Double,
    val rawPurchasedShares: Double,
    val totalBonusSharesAdded: Double,
    val cumulativeSplitFactor: Double,
    val activeCostBasis: Double,
    val rawAvgCost: Double,
    val splitAdjustedAvgCost: Double,
    val dividendAdjustedAvgCost: Double,
    val isZeroCostStock: Boolean,
    val totalDividends: Double,
    val realizedPnL: Double,
    val currentPrice: Double,
    val hasLiveQuote: Boolean,
    val dailyChangePercent: Double,
    val lastUpdatedMillis: Long,
    val isManualOverride: Boolean,
    val marketValueNative: Double,
    val unrealizedPnLNative: Double,
    val unrealizedPnLPercent: Double,
    val totalReturnNative: Double,
    val totalReturnPercent: Double,
    val fxRateToTry: Double,
    val marketValueTry: Double,
    val costBasisTry: Double,
    val unrealizedPnLTry: Double,
    val realizedPnLTry: Double,
    val totalDividendsTry: Double,
    val totalReturnTry: Double,
    val weightInPortfolioFraction: Double = 0.0,
    val transactions: List<AnnotatedStockTransaction> = emptyList(),
    val totalPurchasedCostBasis: Double = activeCostBasis,
) {
    val isClosedPosition: Boolean get() = currentShares <= SHARE_EPSILON
}

data class AllocationSlice(
    val key: String,
    val label: String,
    val valueTry: Double,
    val fraction: Double,
)

data class PortfolioSummary(
    val portfolio: StockPortfolioEntity? = null,
    val holdings: List<StockHoldingSummary> = emptyList(),
    val closedHoldings: List<StockHoldingSummary> = emptyList(),
    val totalMarketValueTry: Double = 0.0,
    val totalCostBasisTry: Double = 0.0,
    val totalUnrealizedPnLTry: Double = 0.0,
    val totalUnrealizedPnLPercent: Double = 0.0,
    val totalRealizedPnLTry: Double = 0.0,
    val totalDividendsTry: Double = 0.0,
    val totalReturnTry: Double = 0.0,
    val totalReturnPercent: Double = 0.0,
    val dailyChangeTry: Double = 0.0,
    val dailyChangePercent: Double = 0.0,
    val stockAllocations: List<AllocationSlice> = emptyList(),
    val marketAllocations: List<AllocationSlice> = emptyList(),
    val currencyAllocations: List<AllocationSlice> = emptyList(),
    val hasForeignHoldings: Boolean = false,
    val hasMissingFxRates: Boolean = false,
) {
    val openHoldingCount: Int get() = holdings.size
}

data class PortfolioPerformancePoint(
    val epochDay: Long,
    val marketValueTry: Double,
    val costBasisTry: Double,
)

data class PortfolioPerformanceSeries(
    val points: List<PortfolioPerformancePoint> = emptyList(),
    val usesCurrentFxRateForForeignHistory: Boolean = false,
    val fxNoteTr: String? = null,
)

data class PortfolioIncomePeriodPoint(
    val label: String,
    val yearMonthKey: Int,
    val dividendTry: Double,
    val realizedPnLTry: Double,
)

private const val SHARE_EPSILON = 1e-8

object StockPortfolioCalculator {

    const val DIVIDEND_BREAKEVEN_LABEL_TR = "Kümülatif temettü düşülmüş başabaş"
    const val FOREIGN_HISTORY_FX_NOTE_TR = "Güncel kur bazlı"

    fun resolveFxRateToTry(currency: StockCurrency, fxRates: ExchangeRateState?): Double = when (currency) {
        StockCurrency.TRY -> 1.0
        StockCurrency.USD -> fxRates?.usdToTry?.takeIf { it > 0.0 } ?: 1.0
        StockCurrency.EUR -> fxRates?.eurToTry?.takeIf { it > 0.0 } ?: 1.0
    }

    private fun isMissingFxRate(currency: StockCurrency, fxRates: ExchangeRateState?): Boolean = when (currency) {
        StockCurrency.TRY -> false
        StockCurrency.USD -> fxRates?.usdToTry == null || fxRates.usdToTry <= 0.0
        StockCurrency.EUR -> fxRates?.eurToTry == null || fxRates.eurToTry <= 0.0
    }

    /**
     * Deterministically replays a single symbol's transactions in chronological order
     * (transactionDateEpochDay, createdAtMillis, id). Editing or deleting any historical
     * transaction automatically yields exact recalculated shares, split-adjusted average cost,
     * dividend-adjusted breakeven cost, realized P&L, and total return.
     */
    fun calculateHolding(
        symbol: String,
        transactions: List<StockTransactionEntity>,
        quote: StockQuoteCacheEntity?,
        fxRates: ExchangeRateState?,
    ): StockHoldingSummary {
        val sorted = transactions.sortedWith(
            compareBy<StockTransactionEntity> { it.transactionDateEpochDay }
                .thenBy { it.createdAtMillis }
                .thenBy { it.id },
        )

        val latestMeta = sorted.lastOrNull()
        val displayCode = quote?.displayCode?.takeIf { it.isNotBlank() }
            ?: latestMeta?.displayCode?.takeIf { it.isNotBlank() }
            ?: symbol.substringBefore(".")
        val companyName = quote?.companyName?.takeIf { it.isNotBlank() }
            ?: sorted.lastOrNull { it.companyName.isNotBlank() }?.companyName
            ?: displayCode
        val market = latestMeta?.market ?: quote?.market ?: StockMarket.BIST
        val currency = latestMeta?.currency ?: quote?.currency ?: StockCurrency.TRY

        var currentShares = 0.0
        var activeCostBasis = 0.0
        var rawPurchasedShares = 0.0
        var rawPurchasedCost = 0.0
        var totalBonusSharesAdded = 0.0
        var cumulativeSplitFactor = 1.0
        var totalDividends = 0.0
        var realizedPnL = 0.0
        var lastExecutionPrice = 0.0
        var totalInvestedCapital = 0.0

        val annotated = mutableListOf<AnnotatedStockTransaction>()

        for (tx in sorted) {
            val beforeShares = currentShares
            var rowRealizedPnL = 0.0
            var rowBonusDelta = 0.0
            var rowDividendNet = 0.0

            when (tx.type) {
                StockTransactionType.BUY -> {
                    val qty = tx.quantity.coerceAtLeast(0.0)
                    val price = tx.unitPrice.coerceAtLeast(0.0)
                    val fee = tx.commission.coerceAtLeast(0.0)
                    if (qty > SHARE_EPSILON) {
                        val tradeCost = (qty * price) + fee
                        currentShares += qty
                        activeCostBasis += tradeCost
                        rawPurchasedShares += qty
                        rawPurchasedCost += tradeCost
                        totalInvestedCapital += tradeCost
                        if (price > 0.0) lastExecutionPrice = price
                    }
                }

                StockTransactionType.SELL -> {
                    val requestedQty = tx.quantity.coerceAtLeast(0.0)
                    val price = tx.unitPrice.coerceAtLeast(0.0)
                    val fee = tx.commission.coerceAtLeast(0.0)
                    if (requestedQty > SHARE_EPSILON && currentShares > SHARE_EPSILON) {
                        val sellQty = min(requestedQty, currentShares)
                        val avgCost = if (currentShares > SHARE_EPSILON) activeCostBasis / currentShares else 0.0
                        val soldBasis = avgCost * sellQty
                        val netProceeds = (sellQty * price) - fee
                        rowRealizedPnL = netProceeds - soldBasis
                        realizedPnL += rowRealizedPnL
                        activeCostBasis = max(0.0, activeCostBasis - soldBasis)
                        currentShares = max(0.0, currentShares - sellQty)
                        if (currentShares <= SHARE_EPSILON) {
                            currentShares = 0.0
                            activeCostBasis = 0.0
                        }
                        if (price > 0.0) lastExecutionPrice = price
                    }
                }

                StockTransactionType.SPLIT_BONUS -> {
                    val mult = tx.splitMultiplier
                    if (mult > 0.0 && abs(mult - 1.0) > 1e-9 && currentShares > SHARE_EPSILON) {
                        rowBonusDelta = currentShares * (mult - 1.0)
                        currentShares *= mult
                        totalBonusSharesAdded += rowBonusDelta
                        cumulativeSplitFactor *= mult
                        // activeCostBasis remains unchanged -> split-adjusted avg cost naturally scales by 1/mult
                    }
                }

                StockTransactionType.DIVIDEND -> {
                    val netDiv = when {
                        tx.dividendTotalNet > 0.0 -> tx.dividendTotalNet
                        tx.dividendPerShare > 0.0 && currentShares > SHARE_EPSILON ->
                            tx.dividendPerShare * currentShares
                        else -> 0.0
                    }
                    rowDividendNet = netDiv
                    totalDividends += netDiv
                }
            }

            annotated.add(
                AnnotatedStockTransaction(
                    transaction = tx,
                    sharesBefore = beforeShares,
                    sharesAfter = currentShares,
                    realizedPnLDelta = rowRealizedPnL,
                    bonusSharesDelta = rowBonusDelta,
                    computedDividendNet = rowDividendNet,
                ),
            )
        }

        val rawAvgCost = if (rawPurchasedShares > SHARE_EPSILON) {
            rawPurchasedCost / rawPurchasedShares
        } else {
            0.0
        }
        val splitAdjustedAvgCost = if (currentShares > SHARE_EPSILON) {
            activeCostBasis / currentShares
        } else {
            0.0
        }
        val dividendAdjustedAvgCost = if (currentShares > SHARE_EPSILON) {
            max(0.0, (activeCostBasis - totalDividends) / currentShares)
        } else {
            0.0
        }
        val isZeroCostStock = currentShares > SHARE_EPSILON &&
            activeCostBasis > 0.0 &&
            totalDividends >= activeCostBasis

        val hasLiveQuote = quote != null && quote.regularMarketPrice > 0.0
        val currentPrice = when {
            hasLiveQuote -> quote!!.regularMarketPrice
            splitAdjustedAvgCost > 0.0 -> splitAdjustedAvgCost
            else -> lastExecutionPrice
        }
        val marketValueNative = currentShares * currentPrice
        val unrealizedPnLNative = if (currentShares > SHARE_EPSILON) {
            marketValueNative - activeCostBasis
        } else {
            0.0
        }
        val unrealizedPnLPercent = if (activeCostBasis > 1e-6) {
            (unrealizedPnLNative / activeCostBasis) * 100.0
        } else {
            0.0
        }
        val totalReturnNative = unrealizedPnLNative + realizedPnL + totalDividends
        val returnDenominator = when {
            totalInvestedCapital > 1e-6 -> totalInvestedCapital
            activeCostBasis > 1e-6 -> activeCostBasis
            else -> 0.0
        }
        val totalReturnPercent = if (returnDenominator > 1e-6) {
            (totalReturnNative / returnDenominator) * 100.0
        } else {
            0.0
        }

        val fxRate = resolveFxRateToTry(currency, fxRates)
        return StockHoldingSummary(
            symbol = symbol.uppercase(),
            displayCode = displayCode,
            companyName = companyName,
            market = market,
            currency = currency,
            currentShares = currentShares,
            rawPurchasedShares = rawPurchasedShares,
            totalBonusSharesAdded = totalBonusSharesAdded,
            cumulativeSplitFactor = cumulativeSplitFactor,
            activeCostBasis = activeCostBasis,
            rawAvgCost = rawAvgCost,
            splitAdjustedAvgCost = splitAdjustedAvgCost,
            dividendAdjustedAvgCost = dividendAdjustedAvgCost,
            isZeroCostStock = isZeroCostStock,
            totalDividends = totalDividends,
            realizedPnL = realizedPnL,
            currentPrice = currentPrice,
            hasLiveQuote = hasLiveQuote,
            dailyChangePercent = quote?.changePercent ?: 0.0,
            lastUpdatedMillis = quote?.lastUpdatedMillis ?: 0L,
            isManualOverride = quote?.isManualOverride ?: false,
            marketValueNative = marketValueNative,
            unrealizedPnLNative = unrealizedPnLNative,
            unrealizedPnLPercent = unrealizedPnLPercent,
            totalReturnNative = totalReturnNative,
            totalReturnPercent = totalReturnPercent,
            fxRateToTry = fxRate,
            marketValueTry = marketValueNative * fxRate,
            costBasisTry = activeCostBasis * fxRate,
            unrealizedPnLTry = unrealizedPnLNative * fxRate,
            realizedPnLTry = realizedPnL * fxRate,
            totalDividendsTry = totalDividends * fxRate,
            totalReturnTry = totalReturnNative * fxRate,
            transactions = annotated,
            totalPurchasedCostBasis = totalInvestedCapital,
        )
    }

    fun calculatePortfolioSummary(
        portfolio: StockPortfolioEntity?,
        transactions: List<StockTransactionEntity>,
        quotesBySymbol: Map<String, StockQuoteCacheEntity>,
        fxRates: ExchangeRateState?,
    ): PortfolioSummary {
        if (transactions.isEmpty()) {
            return PortfolioSummary(portfolio = portfolio)
        }

        val grouped = transactions.groupBy { it.symbol.uppercase() }
        val allHoldings = grouped.map { (sym, txs) ->
            calculateHolding(
                symbol = sym,
                transactions = txs,
                quote = quotesBySymbol[sym],
                fxRates = fxRates,
            )
        }

        val openRaw = allHoldings.filter { !it.isClosedPosition }.sortedByDescending { it.marketValueTry }
        val closed = allHoldings.filter { it.isClosedPosition }.sortedByDescending { abs(it.totalReturnTry) }

        val totalMarketValueTry = openRaw.sumOf { it.marketValueTry }
        val totalCostBasisTry = openRaw.sumOf { it.costBasisTry }
        val totalUnrealizedPnLTry = openRaw.sumOf { it.unrealizedPnLTry }
        val totalUnrealizedPnLPercent = if (totalCostBasisTry > 1e-6) {
            (totalUnrealizedPnLTry / totalCostBasisTry) * 100.0
        } else {
            0.0
        }
        val totalRealizedPnLTry = allHoldings.sumOf { it.realizedPnLTry }
        val totalDividendsTry = allHoldings.sumOf { it.totalDividendsTry }
        val totalReturnTry = totalUnrealizedPnLTry + totalRealizedPnLTry + totalDividendsTry
        val totalPurchasedBasisTry = allHoldings.sumOf { it.totalPurchasedCostBasis * it.fxRateToTry }
        val totalInvestedBasisTry = when {
            totalPurchasedBasisTry > 1e-6 -> totalPurchasedBasisTry
            totalCostBasisTry > 1e-6 -> totalCostBasisTry
            else -> 0.0
        }
        val totalReturnPercent = if (totalInvestedBasisTry > 1e-6) {
            (totalReturnTry / totalInvestedBasisTry) * 100.0
        } else {
            0.0
        }

        val openWeighted = openRaw.map { h ->
            h.copy(
                weightInPortfolioFraction = if (totalMarketValueTry > 1e-6) {
                    h.marketValueTry / totalMarketValueTry
                } else {
                    0.0
                },
            )
        }

        // Daily change in TRY derived from each holding's quote previousClose / changePercent
        var dailyChangeTry = 0.0
        var prevTotalValueTry = 0.0
        for (h in openWeighted) {
            val quote = quotesBySymbol[h.symbol]
            if (quote != null && quote.previousClose > 0.0 && quote.regularMarketPrice > 0.0) {
                val prevValTry = h.currentShares * quote.previousClose * h.fxRateToTry
                dailyChangeTry += (h.marketValueTry - prevValTry)
                prevTotalValueTry += prevValTry
            } else if (abs(h.dailyChangePercent) > 1e-6) {
                val denom = 1.0 + (h.dailyChangePercent / 100.0)
                if (denom > 0.01) {
                    val prevValTry = h.marketValueTry / denom
                    dailyChangeTry += (h.marketValueTry - prevValTry)
                    prevTotalValueTry += prevValTry
                }
            }
        }
        val dailyChangePercent = if (prevTotalValueTry > 1e-6) {
            (dailyChangeTry / prevTotalValueTry) * 100.0
        } else {
            0.0
        }

        val stockSlices = openWeighted.map { h ->
            AllocationSlice(
                key = h.symbol,
                label = h.displayCode,
                valueTry = h.marketValueTry,
                fraction = h.weightInPortfolioFraction,
            )
        }

        val bistTry = openWeighted.filter { it.market == StockMarket.BIST }.sumOf { it.marketValueTry }
        val foreignTry = openWeighted.filter { it.market != StockMarket.BIST }.sumOf { it.marketValueTry }
        val marketSlices = buildList {
            if (bistTry > 0.0 && totalMarketValueTry > 1e-6) {
                add(AllocationSlice("BIST", "BIST", bistTry, bistTry / totalMarketValueTry))
            }
            if (foreignTry > 0.0 && totalMarketValueTry > 1e-6) {
                add(AllocationSlice("FOREIGN", "Yabancı", foreignTry, foreignTry / totalMarketValueTry))
            }
        }

        val currencySlices = StockCurrency.entries.mapNotNull { cur ->
            val v = openWeighted.filter { it.currency == cur }.sumOf { it.marketValueTry }
            if (v > 0.0 && totalMarketValueTry > 1e-6) {
                AllocationSlice(cur.code, cur.code, v, v / totalMarketValueTry)
            } else {
                null
            }
        }

        return PortfolioSummary(
            portfolio = portfolio,
            holdings = openWeighted,
            closedHoldings = closed,
            totalMarketValueTry = totalMarketValueTry,
            totalCostBasisTry = totalCostBasisTry,
            totalUnrealizedPnLTry = totalUnrealizedPnLTry,
            totalUnrealizedPnLPercent = totalUnrealizedPnLPercent,
            totalRealizedPnLTry = totalRealizedPnLTry,
            totalDividendsTry = totalDividendsTry,
            totalReturnTry = totalReturnTry,
            totalReturnPercent = totalReturnPercent,
            dailyChangeTry = dailyChangeTry,
            dailyChangePercent = dailyChangePercent,
            stockAllocations = stockSlices,
            marketAllocations = marketSlices,
            currencyAllocations = currencySlices,
            hasForeignHoldings = allHoldings.any { it.currency != StockCurrency.TRY },
            hasMissingFxRates = allHoldings.any { isMissingFxRate(it.currency, fxRates) },
        )
    }

    /**
     * Reconstructs historical portfolio market value vs cost basis in TRY without double-counting splits.
     *
     * Yahoo v8 chart closes (`events=div,split`) are already backward split-adjusted to today's share basis:
     *   yahooClose(d) = actualMarketPrice(d) / product(yahooSplits after d)
     * Therefore:
     *   - When Yahoo `splitEvents` are available for a symbol, we restore `actualMarketPrice(d)` by multiplying
     *     `yahooClose(d)` by `product(yahooSplits strictly after d)`, then multiply by the user's chronological
     *     unadjusted `sharesOnDay(d)`. Because user `SPLIT_BONUS` transactions are NOT multiplied on top of
     *     `yahooSplits`, splits are never double-counted.
     *   - When `splitEvents` are absent/empty for a symbol (e.g., cached/synthetic split-adjusted closes), we
     *     convert `sharesOnDay(d)` into today's split-adjusted share basis using future user `SPLIT_BONUS`
     *     multipliers strictly after `d`.
     */
    fun computePortfolioPerformanceSeries(
        transactions: List<StockTransactionEntity>,
        quotesBySymbol: Map<String, StockQuoteCacheEntity>,
        fxRates: ExchangeRateState?,
        rangeDays: Int? = 90,
        todayEpochDay: Long = DateUtils.todayEpochDay(),
    ): PortfolioPerformanceSeries {
        if (transactions.isEmpty()) return PortfolioPerformanceSeries()

        val sortedAll = transactions.sortedWith(
            compareBy<StockTransactionEntity> { it.transactionDateEpochDay }
                .thenBy { it.createdAtMillis }
                .thenBy { it.id },
        )
        val firstTxDay = sortedAll.first().transactionDateEpochDay
        val startDay = if (rangeDays != null) {
            max(firstTxDay, todayEpochDay - rangeDays.toLong())
        } else {
            firstTxDay
        }
        val endDay = max(todayEpochDay, sortedAll.last().transactionDateEpochDay)

        val txBySymbol = sortedAll.groupBy { it.symbol.uppercase() }
        val usesForeign = sortedAll.any { it.currency != StockCurrency.TRY }

        val historyBySymbol = mutableMapOf<String, List<StockChartPoint>>()
        val yahooSplitsBySymbol = mutableMapOf<String, List<StockSplitEvent>>()
        val candidateDays = sortedSetOf<Long>()

        for ((sym, txs) in txBySymbol) {
            val quote = quotesBySymbol[sym]
            val history = quote?.let { StockMarketService.parseDailyHistoryJson(it.dailyHistoryJson) }
                ?.sortedBy { it.epochDay }
                .orEmpty()
            val splits = quote?.let { StockMarketService.parseSplitEventsJson(it.splitEventsJson) }
                ?.sortedBy { it.epochDay }
                .orEmpty()
            historyBySymbol[sym] = history
            yahooSplitsBySymbol[sym] = splits
            history.forEach { pt ->
                if (pt.epochDay in startDay..endDay) candidateDays.add(pt.epochDay)
            }
            txs.forEach { tx ->
                if (tx.transactionDateEpochDay in startDay..endDay) candidateDays.add(tx.transactionDateEpochDay)
            }
        }
        candidateDays.add(endDay)
        if (candidateDays.isEmpty()) return PortfolioPerformanceSeries()

        val orderedDays = candidateDays.toList()
        val points = orderedDays.map { day ->
            var dayMarketTry = 0.0
            var dayCostTry = 0.0

            for ((sym, txs) in txBySymbol) {
                val state = replaySymbolUpToDay(txs, day)
                if (state.shares <= SHARE_EPSILON && state.costBasis <= 1e-6) continue

                val fxRate = resolveFxRateToTry(state.currency, fxRates)
                dayCostTry += state.costBasis * fxRate

                val history = historyBySymbol[sym].orEmpty()
                val yahooSplits = yahooSplitsBySymbol[sym].orEmpty()
                val quote = quotesBySymbol[sym]

                val rawCloseOnDay = findPriceOnOrBefore(history, day)
                val effectivePriceNative = when {
                    day >= todayEpochDay && quote != null && quote.regularMarketPrice > 0.0 ->
                        quote.regularMarketPrice
                    rawCloseOnDay != null && rawCloseOnDay > 0.0 -> {
                        if (yahooSplits.isNotEmpty()) {
                            // Un-adjust Yahoo's backward split-adjusted close using Yahoo's own split events
                            val yahooFutureFactor = yahooSplits
                                .filter { it.epochDay > day && it.multiplier > 0.0 }
                                .fold(1.0) { acc, ev -> acc * ev.multiplier }
                            rawCloseOnDay * yahooFutureFactor
                        } else {
                            // No Yahoo split events attached: reconcile with user's future SPLIT_BONUS events
                            val userFutureFactor = txs
                                .filter {
                                    it.type == StockTransactionType.SPLIT_BONUS &&
                                        it.transactionDateEpochDay > day &&
                                        it.splitMultiplier > 0.0
                                }
                                .fold(1.0) { acc, tx -> acc * tx.splitMultiplier }
                            rawCloseOnDay * userFutureFactor
                        }
                    }
                    state.lastUnitPrice > 0.0 -> state.lastUnitPrice
                    state.shares > SHARE_EPSILON -> state.costBasis / state.shares
                    else -> 0.0
                }
                dayMarketTry += state.shares * effectivePriceNative * fxRate
            }

            PortfolioPerformancePoint(
                epochDay = day,
                marketValueTry = dayMarketTry,
                costBasisTry = dayCostTry,
            )
        }

        return PortfolioPerformanceSeries(
            points = points,
            usesCurrentFxRateForForeignHistory = usesForeign,
            fxNoteTr = if (usesForeign) FOREIGN_HISTORY_FX_NOTE_TR else null,
        )
    }

    /**
     * Groups realized P&L and net dividends by month (YYYYMM) for income/dividend bar charts.
     */
    fun computeMonthlyIncomeSeries(
        transactions: List<StockTransactionEntity>,
        quotesBySymbol: Map<String, StockQuoteCacheEntity>,
        fxRates: ExchangeRateState?,
        maxMonths: Int = 12,
    ): List<PortfolioIncomePeriodPoint> {
        if (transactions.isEmpty()) return emptyList()
        val bySymbol = transactions.groupBy { it.symbol.uppercase() }
        val bucketDividends = mutableMapOf<Int, Double>()
        val bucketRealized = mutableMapOf<Int, Double>()

        for ((sym, txs) in bySymbol) {
            val holding = calculateHolding(sym, txs, quotesBySymbol[sym], fxRates)
            val fxRate = holding.fxRateToTry
            for (row in holding.transactions) {
                val parts = DateUtils.toDateParts(row.transaction.transactionDateEpochDay)
                val ym = parts.year * 100 + parts.month
                if (row.computedDividendNet > 0.0) {
                    bucketDividends[ym] = (bucketDividends[ym] ?: 0.0) + (row.computedDividendNet * fxRate)
                }
                if (abs(row.realizedPnLDelta) > 1e-6) {
                    bucketRealized[ym] = (bucketRealized[ym] ?: 0.0) + (row.realizedPnLDelta * fxRate)
                }
            }
        }

        val allKeys = (bucketDividends.keys + bucketRealized.keys).sorted().takeLast(maxMonths)
        val shortMonthsTr = arrayOf(
            "Oca", "Şub", "Mar", "Nis", "May", "Haz",
            "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara",
        )
        return allKeys.map { ym ->
            val year = ym / 100
            val month = ym % 100
            val label = "${shortMonthsTr[(month - 1).coerceIn(0, 11)]} ${year % 100}"
            PortfolioIncomePeriodPoint(
                label = label,
                yearMonthKey = ym,
                dividendTry = bucketDividends[ym] ?: 0.0,
                realizedPnLTry = bucketRealized[ym] ?: 0.0,
            )
        }
    }

    /**
     * Aggregates monthly income points into yearly buckets for the Monthly/Yearly chart toggle.
     */
    fun computeYearlyIncomeSeries(
        transactions: List<StockTransactionEntity>,
        quotesBySymbol: Map<String, StockQuoteCacheEntity>,
        fxRates: ExchangeRateState?,
        maxYears: Int = 8,
    ): List<PortfolioIncomePeriodPoint> {
        val monthly = computeMonthlyIncomeSeries(
            transactions = transactions,
            quotesBySymbol = quotesBySymbol,
            fxRates = fxRates,
            maxMonths = 240,
        )
        if (monthly.isEmpty()) return emptyList()
        return monthly
            .groupBy { it.yearMonthKey / 100 }
            .toSortedMap()
            .entries
            .toList()
            .takeLast(maxYears)
            .map { (year, items) ->
                PortfolioIncomePeriodPoint(
                    label = year.toString(),
                    yearMonthKey = year * 100,
                    dividendTry = items.sumOf { it.dividendTry },
                    realizedPnLTry = items.sumOf { it.realizedPnLTry },
                )
            }
    }

    private data class DayReplayState(
        val shares: Double,
        val costBasis: Double,
        val lastUnitPrice: Double,
        val currency: StockCurrency,
    )

    private fun replaySymbolUpToDay(
        sortedTxs: List<StockTransactionEntity>,
        upToEpochDay: Long,
    ): DayReplayState {
        var shares = 0.0
        var costBasis = 0.0
        var lastPrice = 0.0
        var currency = sortedTxs.lastOrNull()?.currency ?: StockCurrency.TRY

        for (tx in sortedTxs) {
            if (tx.transactionDateEpochDay > upToEpochDay) break
            currency = tx.currency
            when (tx.type) {
                StockTransactionType.BUY -> {
                    val qty = tx.quantity.coerceAtLeast(0.0)
                    val price = tx.unitPrice.coerceAtLeast(0.0)
                    val fee = tx.commission.coerceAtLeast(0.0)
                    if (qty > SHARE_EPSILON) {
                        shares += qty
                        costBasis += (qty * price) + fee
                        if (price > 0.0) lastPrice = price
                    }
                }
                StockTransactionType.SELL -> {
                    val requested = tx.quantity.coerceAtLeast(0.0)
                    if (requested > SHARE_EPSILON && shares > SHARE_EPSILON) {
                        val sellQty = min(requested, shares)
                        val avgCost = costBasis / shares
                        costBasis = max(0.0, costBasis - avgCost * sellQty)
                        shares = max(0.0, shares - sellQty)
                        if (shares <= SHARE_EPSILON) {
                            shares = 0.0
                            costBasis = 0.0
                        }
                        if (tx.unitPrice > 0.0) lastPrice = tx.unitPrice
                    }
                }
                StockTransactionType.SPLIT_BONUS -> {
                    val mult = tx.splitMultiplier
                    if (mult > 0.0 && shares > SHARE_EPSILON) {
                        shares *= mult
                    }
                }
                StockTransactionType.DIVIDEND -> Unit
            }
        }
        return DayReplayState(
            shares = shares,
            costBasis = costBasis,
            lastUnitPrice = lastPrice,
            currency = currency,
        )
    }

    private fun findPriceOnOrBefore(
        sortedHistory: List<StockChartPoint>,
        targetEpochDay: Long,
    ): Double? {
        if (sortedHistory.isEmpty()) return null
        var lo = 0
        var hi = sortedHistory.lastIndex
        var best = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (sortedHistory[mid].epochDay <= targetEpochDay) {
                best = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return if (best >= 0) sortedHistory[best].closePrice else null
    }
}
