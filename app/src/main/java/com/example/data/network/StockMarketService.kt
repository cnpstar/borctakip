package com.example.data.network

import com.example.data.model.StockChartPoint
import com.example.data.model.StockCurrency
import com.example.data.model.StockMarket
import com.example.data.model.StockQuoteCacheEntity
import com.example.data.model.StockSearchResult
import com.example.data.model.StockSplitEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class StockMarketService(
    baseClient: OkHttpClient = OkHttpClient(),
) {
    private val client = baseClient.newBuilder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val batchSemaphore = Semaphore(MAX_CONCURRENT_REQUESTS)

    /**
     * Searches Yahoo Finance (/v1/finance/search across query1 -> query2) and merges with the
     * bundled offline BIST + Global catalog. If Yahoo search returns empty or fails, probes
     * /v8/finance/chart/{CODE}.IS and /v8/finance/chart/{CODE} directly as fallback.
     */
    suspend fun searchSymbols(query: String): List<StockSearchResult> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        val localMatches = StockCatalog.searchLocal(clean)
        if (clean.length < 2) return@withContext localMatches

        val remoteMatches = fetchYahooSearch(clean).getOrElse { emptyList() }
        val probedMatches = if (remoteMatches.isEmpty()) {
            probeDirectTickerFallback(clean)
        } else {
            emptyList()
        }

        val combined = LinkedHashMap<String, StockSearchResult>()
        // Prioritize remote Yahoo hits, enriching Turkish company names from local catalog when matched
        val localBySymbol = localMatches.associateBy { it.symbol.uppercase() }
        (remoteMatches + probedMatches).forEach { hit ->
            val key = hit.symbol.uppercase()
            val local = localBySymbol[key]
            combined[key] = if (local != null && hit.companyName.isBlank()) {
                hit.copy(companyName = local.companyName)
            } else {
                hit
            }
        }
        localMatches.forEach { local ->
            combined.putIfAbsent(local.symbol.uppercase(), local)
        }
        combined.values.take(30)
    }

    /**
     * Fetches quote + split-adjusted daily/weekly close series + split events from Yahoo v8 chart API.
     * Automatically uses interval="1wk" for range="max" to keep payloads well below the 2 MB security cap.
     */
    suspend fun fetchQuoteAndHistory(
        symbol: String,
        range: String = "1y",
        interval: String? = null,
    ): Result<StockQuoteCacheEntity> = withContext(Dispatchers.IO) {
        val cleanSymbol = symbol.trim().uppercase()
        if (cleanSymbol.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Hisse sembolü boş olamaz."))
        }
        val resolvedInterval = resolveIntervalForRange(range, interval)
        executeYahooWithFallback { host ->
            HttpUrl.Builder()
                .scheme("https")
                .host(host)
                .addPathSegments("v8/finance/chart")
                .addPathSegment(cleanSymbol)
                .addQueryParameter("range", range)
                .addQueryParameter("interval", resolvedInterval)
                .addQueryParameter("events", "div,split")
                .build()
        }.mapCatching { body ->
            parseYahooChartJson(
                rawJson = body,
                fallbackSymbol = cleanSymbol,
                nowMillis = System.currentTimeMillis(),
            ).getOrThrow()
        }
    }

    /**
     * Refreshes multiple symbols with bounded concurrency (max 4 in-flight) and 5-minute TTL caching.
     * Symbols with manual price overrides are preserved unless overwriteManualOverrides is true.
     */
    suspend fun refreshQuotesBatch(
        symbols: Collection<String>,
        existingCache: Map<String, StockQuoteCacheEntity>,
        forceRefresh: Boolean = false,
        overwriteManualOverrides: Boolean = false,
        range: String = "1y",
        nowMillis: Long = System.currentTimeMillis(),
    ): List<StockQuoteCacheEntity> = coroutineScope {
        val uniqueSymbols = symbols
            .map { it.trim().uppercase() }
            .filter { it.isNotBlank() }
            .distinct()

        uniqueSymbols.map { sym ->
            async(Dispatchers.IO) {
                val cached = existingCache[sym]
                if (cached != null && cached.isManualOverride && !overwriteManualOverrides) {
                    return@async null
                }
                val isFresh = cached != null &&
                    (nowMillis - cached.lastUpdatedMillis) in 0L until CACHE_TTL_MILLIS &&
                    cached.dailyHistoryJson.isNotBlank()
                if (!forceRefresh && isFresh) {
                    return@async null
                }
                batchSemaphore.withPermit {
                    fetchQuoteAndHistory(symbol = sym, range = range).getOrNull()
                }
            }
        }.awaitAll().filterNotNull()
    }

    private suspend fun fetchYahooSearch(query: String): Result<List<StockSearchResult>> {
        return executeYahooWithFallback { host ->
            HttpUrl.Builder()
                .scheme("https")
                .host(host)
                .addPathSegments("v1/finance/search")
                .addQueryParameter("q", query)
                .addQueryParameter("quotesCount", "15")
                .addQueryParameter("newsCount", "0")
                .addQueryParameter("enableFuzzyQuery", "true")
                .build()
        }.mapCatching { body ->
            parseYahooSearchJson(body)
        }
    }

    private suspend fun probeDirectTickerFallback(rawQuery: String): List<StockSearchResult> {
        val candidate = rawQuery.trim().uppercase()
        if (!DIRECT_TICKER_REGEX.matches(candidate)) return emptyList()

        val probeSymbols = if (candidate.contains(".")) {
            listOf(candidate)
        } else {
            listOf("$candidate.IS", candidate)
        }
        val out = mutableListOf<StockSearchResult>()
        for (sym in probeSymbols) {
            val res = fetchQuoteAndHistory(symbol = sym, range = "5d", interval = "1d").getOrNull()
            if (res != null && res.regularMarketPrice > 0.0) {
                out.add(
                    StockSearchResult(
                        symbol = res.symbol,
                        displayCode = res.displayCode,
                        companyName = res.companyName.ifBlank { res.displayCode },
                        market = res.market,
                        currency = res.currency,
                        exchangeLabel = res.market.badgeTr,
                        isFromLocalCatalog = false,
                    ),
                )
            }
        }
        return out
    }

    private suspend fun executeYahooWithFallback(buildUrl: (host: String) -> HttpUrl): Result<String> {
        var lastError: Throwable? = null
        val hosts = listOf(YAHOO_HOST_PRIMARY, YAHOO_HOST_SECONDARY)
        for (host in hosts) {
            var attempt = 0
            while (attempt < MAX_ATTEMPTS_PER_HOST) {
                val url = buildUrl(host)
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", STABLE_BROWSER_USER_AGENT)
                    .header("Accept", "application/json, text/plain, */*")
                    .header("Accept-Language", "tr-TR,tr;q=0.9,en-US;q=0.8,en;q=0.7")
                    .build()
                try {
                    val result: Result<String> = client.newCall(request).execute().use { response ->
                        when {
                            response.isSuccessful -> {
                                val body = response.body?.string().orEmpty()
                                if (body.isNotBlank()) Result.success(body)
                                else Result.failure(IllegalStateException("Boş piyasa yanıtı"))
                            }
                            response.code == 429 -> {
                                Result.failure(RateLimitException("Yahoo HTTP 429"))
                            }
                            else -> {
                                Result.failure(IllegalStateException("HTTP ${response.code}"))
                            }
                        }
                    }
                    if (result.isSuccess) return result
                    val err = result.exceptionOrNull()
                    lastError = err
                    if (err is RateLimitException && attempt + 1 < MAX_ATTEMPTS_PER_HOST) {
                        delay(RATE_LIMIT_BACKOFF_MS[attempt.coerceAtMost(RATE_LIMIT_BACKOFF_MS.lastIndex)])
                        attempt++
                    } else {
                        break
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    lastError = t
                    break
                }
            }
        }
        return Result.failure(lastError ?: IllegalStateException("Piyasa verisi alınamadı."))
    }

    private class RateLimitException(message: String) : Exception(message)

    companion object {
        const val YAHOO_HOST_PRIMARY = "query1.finance.yahoo.com"
        const val YAHOO_HOST_SECONDARY = "query2.finance.yahoo.com"
        const val CACHE_TTL_MILLIS = 5L * 60L * 1000L // 5 minutes
        private const val MAX_CONCURRENT_REQUESTS = 4
        private const val MAX_ATTEMPTS_PER_HOST = 3
        private val RATE_LIMIT_BACKOFF_MS = longArrayOf(400L, 900L)
        private val DIRECT_TICKER_REGEX = Regex("^[A-Z0-9.-]{2,12}$")

        const val STABLE_BROWSER_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

        fun resolveIntervalForRange(range: String, explicitInterval: String? = null): String {
            if (!explicitInterval.isNullOrBlank()) return explicitInterval
            return when (range.lowercase()) {
                "max", "5y", "10y" -> "1wk"
                else -> "1d"
            }
        }

        fun parseYahooSearchJson(rawJson: String): List<StockSearchResult> {
            val root = JSONObject(rawJson)
            val quotes = root.optJSONArray("quotes") ?: return emptyList()
            val out = mutableListOf<StockSearchResult>()
            val seen = HashSet<String>()
            for (i in 0 until quotes.length()) {
                val q = quotes.optJSONObject(i) ?: continue
                val sym = q.optString("symbol", "").trim().uppercase()
                if (sym.isBlank() || !seen.add(sym)) continue
                val quoteType = q.optString("quoteType", "").uppercase()
                if (quoteType.isNotBlank() && quoteType !in ALLOWED_QUOTE_TYPES) continue

                val exchange = q.optString("exchange", "").uppercase()
                val exchDisp = q.optString("exchDisp", exchange)
                val market = inferMarket(sym, exchange)
                val currency = inferCurrency(q.optString("currency", ""), market, sym)
                val displayCode = if (sym.endsWith(".IS")) sym.removeSuffix(".IS") else sym
                val companyName = q.optString("shortname", "")
                    .ifBlank { q.optString("longname", "") }
                    .ifBlank { displayCode }

                out.add(
                    StockSearchResult(
                        symbol = sym,
                        displayCode = displayCode,
                        companyName = companyName,
                        market = market,
                        currency = currency,
                        exchangeLabel = exchDisp.ifBlank { market.badgeTr },
                        isFromLocalCatalog = false,
                    ),
                )
            }
            return out
        }

        fun parseYahooChartJson(
            rawJson: String,
            fallbackSymbol: String,
            nowMillis: Long = System.currentTimeMillis(),
        ): Result<StockQuoteCacheEntity> = runCatching {
            val root = JSONObject(rawJson)
            val chart = root.getJSONObject("chart")
            if (!chart.isNull("error")) {
                val errObj = chart.optJSONObject("error")
                val desc = errObj?.optString("description").orEmpty().ifBlank { "Sembol bulunamadı" }
                error(desc)
            }
            val results = chart.optJSONArray("result")
            require(results != null && results.length() > 0) { "Boş grafik verisi" }
            val result = results.getJSONObject(0)
            val meta = result.getJSONObject("meta")

            val canonicalSymbol = meta.optString("symbol", fallbackSymbol).trim().uppercase()
            val displayCode = if (canonicalSymbol.endsWith(".IS")) {
                canonicalSymbol.removeSuffix(".IS")
            } else {
                canonicalSymbol
            }
            val exchange = meta.optString("exchangeName", "").uppercase()
            val market = inferMarket(canonicalSymbol, exchange)
            val currency = inferCurrency(meta.optString("currency", ""), market, canonicalSymbol)
            val companyName = meta.optString("shortName", "")
                .ifBlank { meta.optString("longName", "") }
                .ifBlank {
                    StockCatalog.ALL_ITEMS.firstOrNull {
                        it.symbol.equals(canonicalSymbol, ignoreCase = true)
                    }?.companyName ?: displayCode
                }

            val timestamps = result.optJSONArray("timestamp")
            val closes = result.optJSONObject("indicators")
                ?.optJSONArray("quote")
                ?.optJSONObject(0)
                ?.optJSONArray("close")

            val historyByDay = LinkedHashMap<Long, Double>()
            if (timestamps != null && closes != null) {
                val count = minOf(timestamps.length(), closes.length())
                for (i in 0 until count) {
                    if (closes.isNull(i)) continue
                    val closeVal = closes.optDouble(i, Double.NaN)
                    val tsSec = timestamps.optLong(i, 0L)
                    if (!closeVal.isNaN() && closeVal > 0.0 && tsSec > 0L) {
                        val epochDay = tsSec / 86_400L
                        historyByDay[epochDay] = closeVal
                    }
                }
            }

            val splitEvents = mutableListOf<StockSplitEvent>()
            val splitsObj = result.optJSONObject("events")?.optJSONObject("splits")
            if (splitsObj != null) {
                val keys = splitsObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val ev = splitsObj.optJSONObject(key) ?: continue
                    val tsSec = ev.optLong("date", key.toLongOrNull() ?: 0L)
                    val num = ev.optDouble("numerator", Double.NaN)
                    val den = ev.optDouble("denominator", Double.NaN)
                    if (tsSec > 0L && !num.isNaN() && !den.isNaN() && num > 0.0 && den > 0.0) {
                        splitEvents.add(
                            StockSplitEvent(
                                epochDay = tsSec / 86_400L,
                                multiplier = num / den,
                            ),
                        )
                    }
                }
            }
            splitEvents.sortBy { it.epochDay }

            val regularPrice = meta.optDouble("regularMarketPrice", Double.NaN).takeIf {
                !it.isNaN() && it > 0.0
            } ?: historyByDay.values.lastOrNull()
                ?: error("Geçerli piyasa fiyatı bulunamadı")

            val prevClose = meta.optDouble("previousClose", Double.NaN).takeIf { !it.isNaN() && it > 0.0 }
                ?: meta.optDouble("chartPreviousClose", Double.NaN).takeIf { !it.isNaN() && it > 0.0 }
                ?: historyByDay.values.toList().let { list ->
                    if (list.size >= 2) list[list.size - 2] else regularPrice
                }

            val changePct = if (prevClose > 0.0) {
                ((regularPrice - prevClose) / prevClose) * 100.0
            } else {
                0.0
            }

            val historyJson = serializeDailyHistory(
                historyByDay.entries.map { StockChartPoint(it.key, it.value) },
            )
            val splitsJson = serializeSplitEvents(splitEvents)

            StockQuoteCacheEntity(
                symbol = canonicalSymbol,
                displayCode = displayCode,
                companyName = companyName,
                market = market,
                currency = currency,
                regularMarketPrice = regularPrice,
                previousClose = prevClose,
                changePercent = changePct,
                lastUpdatedMillis = nowMillis,
                dailyHistoryJson = historyJson,
                splitEventsJson = splitsJson,
                isManualOverride = false,
            )
        }

        fun serializeDailyHistory(points: List<StockChartPoint>): String {
            if (points.isEmpty()) return ""
            val arr = JSONArray()
            points.forEach { pt ->
                arr.put(JSONArray().put(pt.epochDay).put(pt.closePrice))
            }
            return arr.toString()
        }

        fun parseDailyHistoryJson(raw: String): List<StockChartPoint> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList(arr.length()) {
                    for (i in 0 until arr.length()) {
                        val pair = arr.optJSONArray(i) ?: continue
                        if (pair.length() < 2) continue
                        val day = pair.optLong(0, -1L)
                        val price = pair.optDouble(1, Double.NaN)
                        if (day >= 0L && !price.isNaN() && price > 0.0) {
                            add(StockChartPoint(day, price))
                        }
                    }
                }
            }.getOrDefault(emptyList())
        }

        fun serializeSplitEvents(events: List<StockSplitEvent>): String {
            if (events.isEmpty()) return ""
            val arr = JSONArray()
            events.forEach { ev ->
                arr.put(JSONArray().put(ev.epochDay).put(ev.multiplier))
            }
            return arr.toString()
        }

        fun parseSplitEventsJson(raw: String): List<StockSplitEvent> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                buildList(arr.length()) {
                    for (i in 0 until arr.length()) {
                        val pair = arr.optJSONArray(i) ?: continue
                        if (pair.length() < 2) continue
                        val day = pair.optLong(0, -1L)
                        val mult = pair.optDouble(1, Double.NaN)
                        if (day >= 0L && !mult.isNaN() && mult > 0.0) {
                            add(StockSplitEvent(day, mult))
                        }
                    }
                }
            }.getOrDefault(emptyList())
        }

        private val ALLOWED_QUOTE_TYPES = setOf("EQUITY", "ETF", "MUTUALFUND", "INDEX")
        private val US_EXCHANGES = setOf("NMS", "NYQ", "NGM", "NCM", "ASE", "PCX", "BTS", "NAS", "NYSE", "NASDAQ")

        private fun inferMarket(symbol: String, exchange: String): StockMarket = when {
            symbol.endsWith(".IS") || exchange == "IST" -> StockMarket.BIST
            exchange in US_EXCHANGES || !symbol.contains(".") -> StockMarket.US
            else -> StockMarket.GLOBAL
        }

        private fun inferCurrency(rawCurrency: String, market: StockMarket, symbol: String): StockCurrency {
            val upper = rawCurrency.trim().uppercase()
            return when {
                upper == "TRY" -> StockCurrency.TRY
                upper == "USD" -> StockCurrency.USD
                upper == "EUR" -> StockCurrency.EUR
                market == StockMarket.BIST || symbol.endsWith(".IS") -> StockCurrency.TRY
                symbol.endsWith(".DE") || symbol.endsWith(".AS") || symbol.endsWith(".PA") -> StockCurrency.EUR
                else -> StockCurrency.USD
            }
        }
    }
}
