package com.example.data.network

import com.example.data.model.CachedExchangeRates
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

class ExchangeRateService(
    baseClient: OkHttpClient = OkHttpClient(),
) {
    private val client = baseClient.newBuilder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    internal data class FxQuote(
        val usdToTry: Double,
        val eurToTry: Double,
        val dateLabel: String,
        val sourceLabel: String,
    )

    internal data class MetalQuote(
        val metalToUsd: Double? = null,
        val metalToTry: Double? = null,
        val sourceLabel: String,
    )

    suspend fun fetchLiveTryRates(
        previousCached: CachedExchangeRates? = null,
        goldSpreadPercent: Double = 0.0,
    ): Result<CachedExchangeRates> = withContext(Dispatchers.IO) {
        try {
            val result = coroutineScope {
                val fxDeferred = async {
                    fetchFromYahooIntraday()
                        .recoverCatching { fetchFromTcmbXml().getOrThrow() }
                        .recoverCatching { fetchFromFrankfurter().getOrThrow() }
                        .recoverCatching { fetchFromOpenErApi().getOrThrow() }
                }
                val goldDeferred = async {
                    fetchMetalFromGoldApi("XAU", minUsd = 100.0, label = "Gold-API (XAU)")
                        .recoverCatching {
                            fetchMetalFromYahooFutures(
                                symbol = "GC=F",
                                minUsd = 100.0,
                                label = "Yahoo Vadeli (GC=F)",
                            ).getOrThrow()
                        }
                        .recoverCatching { fetchGoldFromXaus().getOrThrow() }
                        .recoverCatching {
                            fetchMetalFromFawazCdn("xau", minUsd = 100.0, minTry = 1_000.0, label = "Open Currency (XAU)")
                                .getOrThrow()
                        }
                }
                val silverDeferred = async {
                    fetchMetalFromGoldApi("XAG", minUsd = 1.0, label = "Gold-API (XAG)")
                        .recoverCatching {
                            fetchMetalFromYahooFutures(
                                symbol = "SI=F",
                                minUsd = 1.0,
                                label = "Yahoo Vadeli (SI=F)",
                            ).getOrThrow()
                        }
                        .recoverCatching {
                            fetchMetalFromFawazCdn("xag", minUsd = 1.0, minTry = 10.0, label = "Open Currency (XAG)")
                                .getOrThrow()
                        }
                }
                val platinumDeferred = async {
                    fetchMetalFromGoldApi("XPT", minUsd = 100.0, label = "Gold-API (XPT)")
                        .recoverCatching {
                            fetchMetalFromYahooFutures(
                                symbol = "PL=F",
                                minUsd = 100.0,
                                label = "Yahoo Vadeli (PL=F)",
                            ).getOrThrow()
                        }
                        .recoverCatching {
                            fetchMetalFromFawazCdn("xpt", minUsd = 100.0, minTry = 1_000.0, label = "Open Currency (XPT)")
                                .getOrThrow()
                        }
                }

                val fxResult = fxDeferred.await()
                val goldResult = goldDeferred.await()
                val silverResult = silverDeferred.await()
                val platinumResult = platinumDeferred.await()

                val fx = fxResult.getOrNull()
                val gold = goldResult.getOrNull()
                val silver = silverResult.getOrNull()
                val platinum = platinumResult.getOrNull()

                if (fx == null && gold == null && silver == null && platinum == null) {
                    throw fxResult.exceptionOrNull()
                        ?: goldResult.exceptionOrNull()
                        ?: IllegalStateException("Canlı kur verisi alınamadı.")
                }

                val resolvedUsd = fx?.usdToTry ?: previousCached?.usdToTry
                    ?: error("Döviz kuru alınamadı.")
                val resolvedEur = fx?.eurToTry ?: previousCached?.eurToTry
                    ?: error("Döviz kuru alınamadı.")

                val clampedSpread = goldSpreadPercent.coerceIn(MIN_SPREAD_PERCENT, MAX_SPREAD_PERCENT)

                fun resolveGramTry(
                    quote: MetalQuote?,
                    fallback: Double?,
                    applySpread: Boolean = false,
                ): Double? {
                    val rawGram = when {
                        quote?.metalToTry != null && quote.metalToTry > 0.0 ->
                            quote.metalToTry / TROY_OUNCE_GRAMS
                        quote?.metalToUsd != null && quote.metalToUsd > 0.0 ->
                            (quote.metalToUsd * resolvedUsd) / TROY_OUNCE_GRAMS
                        else -> null
                    }
                    val adjusted = if (applySpread) {
                        rawGram?.let { applyGoldSpread(it, clampedSpread) }
                    } else {
                        rawGram
                    }
                    return adjusted ?: fallback
                }

                val computedGoldGramTry = resolveGramTry(gold, previousCached?.goldGramTry, applySpread = true)
                val computedSilverGramTry = resolveGramTry(silver, previousCached?.silverGramTry, applySpread = false)
                val computedPlatinumGramTry = resolveGramTry(platinum, previousCached?.platinumGramTry, applySpread = false)

                val baseGoldSource = when {
                    gold != null -> gold.sourceLabel
                    else -> previousCached?.goldSourceLabel.orEmpty()
                }
                val resolvedGoldSource = formatGoldSourceWithSpread(baseGoldSource, clampedSpread)

                CachedExchangeRates(
                    usdToTry = resolvedUsd,
                    eurToTry = resolvedEur,
                    goldGramTry = computedGoldGramTry,
                    silverGramTry = computedSilverGramTry,
                    platinumGramTry = computedPlatinumGramTry,
                    rateDateLabel = fx?.dateLabel ?: previousCached?.rateDateLabel.orEmpty(),
                    sourceLabel = fx?.sourceLabel ?: previousCached?.sourceLabel.orEmpty(),
                    goldSourceLabel = resolvedGoldSource,
                )
            }
            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private fun fetchFromYahooIntraday(): Result<FxQuote> = runCatching {
        val usdQuote = fetchYahooSinglePrice("USDTRY=X", minPrice = 1.0).getOrThrow()
        val eurQuote = fetchYahooSinglePrice("EURTRY=X", minPrice = 1.0).getOrThrow()
        FxQuote(
            usdToTry = usdQuote.first,
            eurToTry = eurQuote.first,
            dateLabel = usdQuote.second.ifBlank { eurQuote.second },
            sourceLabel = "Yahoo Finance (Gün İçi)",
        )
    }

    private fun fetchMetalFromYahooFutures(
        symbol: String,
        minUsd: Double,
        label: String,
    ): Result<MetalQuote> = runCatching {
        val (priceUsd, _) = fetchYahooSinglePrice(symbol, minPrice = minUsd).getOrThrow()
        MetalQuote(
            metalToUsd = priceUsd,
            sourceLabel = label,
        )
    }

    private fun fetchYahooSinglePrice(symbol: String, minPrice: Double): Result<Pair<Double, String>> {
        var lastError: Throwable? = null
        val hosts = listOf(StockMarketService.YAHOO_HOST_PRIMARY, StockMarketService.YAHOO_HOST_SECONDARY)
        for (host in hosts) {
            val request = Request.Builder()
                .url("https://$host/v8/finance/chart/$symbol?range=1d&interval=5m")
                .header("User-Agent", StockMarketService.STABLE_BROWSER_USER_AGENT)
                .header("Accept", "application/json")
                .build()
            try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        lastError = IllegalStateException("Yahoo HTTP ${response.code}")
                    } else {
                        val body = response.body?.string().orEmpty()
                        val parsed = parseYahooChartPrice(body, minPrice)
                        if (parsed.isSuccess) return parsed
                        lastError = parsed.exceptionOrNull()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                lastError = t
            }
        }
        return Result.failure(lastError ?: IllegalStateException("Yahoo verisi alınamadı: $symbol"))
    }

    private fun fetchFromTcmbXml(): Result<FxQuote> = runCatching {
        val request = Request.Builder()
            .url("https://www.tcmb.gov.tr/kurlar/today.xml")
            .header("User-Agent", StockMarketService.STABLE_BROWSER_USER_AGENT)
            .header("Accept", "application/xml, text/xml, */*")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.request.url.isHttps) {
                throw IOException("TCMB isteği güvenli olmayan HTTP yönlendirmesi yaptığı için engellendi.")
            }
            if (!response.isSuccessful) {
                error("TCMB HTTP ${response.code}")
            }
            val xml = response.body?.string().orEmpty()
            parseTcmbXml(xml)
        }
    }

    private fun fetchFromFrankfurter(): Result<FxQuote> = runCatching {
        val request = Request.Builder()
            .url("https://api.frankfurter.dev/v1/latest?base=EUR&symbols=USD,TRY")
            .header("Accept", "application/json")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("HTTP ${response.code}")
            }
            val body = response.body?.string().orEmpty()
            val json = JSONObject(body)
            val dateStr = json.optString("date", "")
            val rates = json.getJSONObject("rates")
            val eurToTry = rates.getDouble("TRY")
            val eurToUsd = rates.getDouble("USD")
            require(eurToTry > 0.0 && eurToUsd > 0.0) { "Geçersiz kur verisi" }
            val usdToTry = eurToTry / eurToUsd

            FxQuote(
                usdToTry = usdToTry,
                eurToTry = eurToTry,
                dateLabel = dateStr,
                sourceLabel = "ECB / Frankfurter",
            )
        }
    }

    private fun fetchFromOpenErApi(): Result<FxQuote> = runCatching {
        val request = Request.Builder()
            .url("https://open.er-api.com/v6/latest/USD")
            .header("Accept", "application/json")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("HTTP ${response.code}")
            }
            val body = response.body?.string().orEmpty()
            val json = JSONObject(body)
            if (json.optString("result") != "success") {
                error("Kur servisi yanıt vermedi")
            }
            val rates = json.getJSONObject("rates")
            val usdToTry = rates.getDouble("TRY")
            val usdToEur = rates.getDouble("EUR")
            require(usdToTry > 0.0 && usdToEur > 0.0) { "Geçersiz kur verisi" }
            val eurToTry = usdToTry / usdToEur
            val rawDate = json.optString("time_last_update_utc", "").take(16)

            FxQuote(
                usdToTry = usdToTry,
                eurToTry = eurToTry,
                dateLabel = rawDate,
                sourceLabel = "ExchangeRate-API",
            )
        }
    }

    private fun fetchMetalFromGoldApi(
        symbol: String,
        minUsd: Double,
        label: String,
    ): Result<MetalQuote> = runCatching {
        val request = Request.Builder()
            .url("https://api.gold-api.com/price/$symbol")
            .header("Accept", "application/json")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("HTTP ${response.code}")
            }
            val body = response.body?.string().orEmpty()
            val json = JSONObject(body)
            val priceUsd = json.optDouble("price", Double.NaN)
            require(!priceUsd.isNaN() && priceUsd > minUsd) { "Geçersiz $symbol fiyatı" }
            MetalQuote(
                metalToUsd = priceUsd,
                sourceLabel = label,
            )
        }
    }

    private fun fetchGoldFromXaus(): Result<MetalQuote> = runCatching {
        val request = Request.Builder()
            .url("https://xaus.com/api/v1/spot?compact=1")
            .header("Accept", "application/json")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("HTTP ${response.code}")
            }
            val body = response.body?.string().orEmpty()
            val json = JSONObject(body)
            val spotUsd = json.optDouble("spot_usd_oz", Double.NaN).let { primary ->
                if (!primary.isNaN() && primary > 100.0) primary
                else json.optJSONObject("xau")?.optDouble("price", Double.NaN) ?: Double.NaN
            }
            require(!spotUsd.isNaN() && spotUsd > 100.0) { "Geçersiz XAUS spot fiyatı" }
            MetalQuote(
                metalToUsd = spotUsd,
                sourceLabel = "XAUS Spot",
            )
        }
    }

    private fun fetchMetalFromFawazCdn(
        symbolLower: String,
        minUsd: Double,
        minTry: Double,
        label: String,
    ): Result<MetalQuote> = runCatching {
        val request = Request.Builder()
            .url("https://cdn.jsdelivr.net/npm/@fawazahmed0/currency-api@latest/v1/currencies/$symbolLower.json")
            .header("Accept", "application/json")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("HTTP ${response.code}")
            }
            val body = response.body?.string().orEmpty()
            val json = JSONObject(body)
            val metal = json.getJSONObject(symbolLower)
            val metalTry = metal.optDouble("try", Double.NaN).takeIf { !it.isNaN() && it > minTry }
            val metalUsd = metal.optDouble("usd", Double.NaN).takeIf { !it.isNaN() && it > minUsd }
            require(metalTry != null || metalUsd != null) { "Geçersiz $symbolLower CDN verisi" }
            MetalQuote(
                metalToUsd = metalUsd,
                metalToTry = metalTry,
                sourceLabel = label,
            )
        }
    }

    companion object {
        const val TROY_OUNCE_GRAMS = 31.1034768
        const val MIN_SPREAD_PERCENT = -10.0
        const val MAX_SPREAD_PERCENT = 15.0

        private val TCMB_DATE_REGEX = Regex("""Tarih\s*=\s*"([^"]+)"""")
        private val TCMB_CURRENCY_BLOCK_REGEX = Regex(
            """<Currency\b[^>]*CurrencyCode\s*=\s*"([A-Z]{3})"[^>]*>(.*?)</Currency>""",
            setOf(RegexOption.DOT_MATCHES_ALL),
        )
        private val TCMB_FOREX_SELLING_REGEX = Regex("""<ForexSelling>\s*([0-9.,]+)\s*</ForexSelling>""")
        private val TCMB_FOREX_BUYING_REGEX = Regex("""<ForexBuying>\s*([0-9.,]+)\s*</ForexBuying>""")

        fun applyGoldSpread(baseGramTry: Double, spreadPercent: Double): Double {
            val clamped = spreadPercent.coerceIn(MIN_SPREAD_PERCENT, MAX_SPREAD_PERCENT)
            return baseGramTry * (1.0 + (clamped / 100.0))
        }

        fun formatGoldSourceWithSpread(baseSource: String, spreadPercent: Double): String {
            if (baseSource.isBlank()) return ""
            val clamped = spreadPercent.coerceIn(MIN_SPREAD_PERCENT, MAX_SPREAD_PERCENT)
            if (abs(clamped) < 0.01) return baseSource
            val sign = if (clamped > 0.0) "+" else ""
            val formatted = String.format(Locale.forLanguageTag("tr-TR"), "%.1f", clamped)
            return "$baseSource · Makas %$sign$formatted"
        }

        internal fun parseYahooChartPrice(rawJson: String, minPrice: Double): Result<Pair<Double, String>> = runCatching {
            val root = JSONObject(rawJson)
            val chart = root.getJSONObject("chart")
            val result = chart.getJSONArray("result").getJSONObject(0)
            val meta = result.getJSONObject("meta")
            val price = meta.optDouble("regularMarketPrice", Double.NaN).takeIf { !it.isNaN() && it > minPrice }
                ?: meta.optDouble("previousClose", Double.NaN).takeIf { !it.isNaN() && it > minPrice }
                ?: error("Geçersiz Yahoo fiyatı")
            val marketTimeSec = meta.optLong("regularMarketTime", 0L)
            val dateLabel = if (marketTimeSec > 0L) {
                val epochDay = com.example.data.DateUtils.millisLocalToEpochDay(marketTimeSec * 1_000L)
                com.example.data.DateUtils.formatDateShort(epochDay)
            } else {
                ""
            }
            price to dateLabel
        }

        /**
         * Parses TCMB today.xml using ForexSelling (with ForexBuying fallback) and the root Tarih attribute.
         */
        internal fun parseTcmbXml(xml: String): FxQuote {
            val dateLabel = TCMB_DATE_REGEX.find(xml)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            var usdRate: Double? = null
            var eurRate: Double? = null

            TCMB_CURRENCY_BLOCK_REGEX.findAll(xml).forEach { match ->
                val code = match.groupValues[1]
                val block = match.groupValues[2]
                if (code == "USD" || code == "EUR") {
                    val rawVal = TCMB_FOREX_SELLING_REGEX.find(block)?.groupValues?.getOrNull(1)
                        ?: TCMB_FOREX_BUYING_REGEX.find(block)?.groupValues?.getOrNull(1)
                    val parsed = rawVal?.replace(",", ".")?.toDoubleOrNull()
                    if (parsed != null && parsed > 0.0) {
                        if (code == "USD") usdRate = parsed else eurRate = parsed
                    }
                }
            }

            val usd = usdRate ?: error("TCMB XML içinde USD ForexSelling bulunamadı")
            val eur = eurRate ?: error("TCMB XML içinde EUR ForexSelling bulunamadı")
            return FxQuote(
                usdToTry = usd,
                eurToTry = eur,
                dateLabel = dateLabel,
                sourceLabel = "TCMB Resmi (Satış)",
            )
        }
    }
}
