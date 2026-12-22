package com.example.data.network

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

enum class AiAdviceFocus(
    val key: String,
    val titleTr: String,
    val subtitleTr: String,
) {
    OVERALL(
        key = "OVERALL",
        titleTr = "Genel Analiz",
        subtitleTr = "Borç önceliği, faiz yükü ve nakit dengesi",
    ),
    DEBT_PAYOFF(
        key = "DEBT_PAYOFF",
        titleTr = "Borç Kapatma",
        subtitleTr = "Yüksek faizden kurtulma ve erken ödeme planı",
    ),
    CASHFLOW_RENEWALS(
        key = "CASHFLOW_RENEWALS",
        titleTr = "Nakit & Poliçeler",
        subtitleTr = "Maaş tamponu, sigorta yenileme ve birikim",
    );

    companion object {
        fun fromKeySafe(key: String): AiAdviceFocus =
            entries.firstOrNull { it.key == key } ?: OVERALL
    }
}

data class AiPriorityAction(
    val title: String,
    val detail: String,
    val impact: String,
)

data class AiFinancialReport(
    val headline: String,
    val riskLevel: String,
    val executiveSummary: String,
    val progressFromPastAnalyses: String = "",
    val priorityActions: List<AiPriorityAction>,
    val cashflowAndPolicyWarnings: List<String>,
    val savingsAndGoldTips: List<String>,
    val modelUsed: String = "",
    val fallbackFromModel: String = "",
    val primaryModelWasNotFound: Boolean = false,
    val focus: AiAdviceFocus = AiAdviceFocus.OVERALL,
    val generatedAtMillis: Long = System.currentTimeMillis(),
) {
    fun looksLikeRawJsonLeak(): Boolean {
        val text = "$headline $executiveSummary"
        return text.contains("\"headline\"") ||
            text.contains("\"riskLevel\"") ||
            text.contains("\"executiveSummary\"") ||
            text.contains("\"priorityActions\"") ||
            executiveSummary.trimStart().startsWith("{")
    }

    fun toStorageJson(): String {
        val root = JSONObject().apply {
            put("headline", headline)
            put("riskLevel", riskLevel)
            put("executiveSummary", executiveSummary)
            put("progressFromPastAnalyses", progressFromPastAnalyses)
            put("modelUsed", modelUsed)
            put("fallbackFromModel", fallbackFromModel)
            put("primaryModelWasNotFound", primaryModelWasNotFound)
            put("focus", focus.key)
            put("generatedAtMillis", generatedAtMillis)
            put(
                "priorityActions",
                JSONArray().apply {
                    priorityActions.forEach { act ->
                        put(
                            JSONObject().apply {
                                put("title", act.title)
                                put("detail", act.detail)
                                put("impact", act.impact)
                            }
                        )
                    }
                }
            )
            put(
                "cashflowAndPolicyWarnings",
                JSONArray().apply { cashflowAndPolicyWarnings.forEach { put(it) } }
            )
            put(
                "savingsAndGoldTips",
                JSONArray().apply { savingsAndGoldTips.forEach { put(it) } }
            )
        }
        return root.toString()
    }

    companion object {
        fun fromStorageJson(raw: String): AiFinancialReport? {
            if (raw.isBlank()) return null
            return runCatching {
                val obj = JSONObject(raw)
                val actionsArr = obj.optJSONArray("priorityActions") ?: JSONArray()
                val actions = buildList {
                    for (i in 0 until actionsArr.length()) {
                        val a = actionsArr.optJSONObject(i) ?: continue
                        val t = a.optString("title").trim()
                        val d = a.optString("detail").trim()
                        val imp = a.optString("impact").trim()
                        if (t.isNotBlank() || d.isNotBlank()) {
                            add(AiPriorityAction(title = t, detail = d, impact = imp))
                        }
                    }
                }
                val warningsArr = obj.optJSONArray("cashflowAndPolicyWarnings") ?: JSONArray()
                val warnings = buildList {
                    for (i in 0 until warningsArr.length()) {
                        val s = warningsArr.optString(i).trim()
                        if (s.isNotBlank()) add(s)
                    }
                }
                val tipsArr = obj.optJSONArray("savingsAndGoldTips") ?: JSONArray()
                val tips = buildList {
                    for (i in 0 until tipsArr.length()) {
                        val s = tipsArr.optString(i).trim()
                        if (s.isNotBlank()) add(s)
                    }
                }
                val report = AiFinancialReport(
                    headline = obj.optString("headline", "Kişisel Finansal Analiz").trim(),
                    riskLevel = obj.optString("riskLevel", "ORTA").uppercase(),
                    executiveSummary = obj.optString("executiveSummary", "").trim(),
                    progressFromPastAnalyses = obj.optString("progressFromPastAnalyses", "").trim(),
                    priorityActions = actions,
                    cashflowAndPolicyWarnings = warnings,
                    savingsAndGoldTips = tips,
                    modelUsed = obj.optString("modelUsed", ""),
                    fallbackFromModel = obj.optString("fallbackFromModel", ""),
                    primaryModelWasNotFound = obj.optBoolean("primaryModelWasNotFound", false),
                    focus = AiAdviceFocus.fromKeySafe(obj.optString("focus", "")),
                    generatedAtMillis = obj.optLong("generatedAtMillis", System.currentTimeMillis()),
                )
                if (report.looksLikeRawJsonLeak()) null else report
            }.getOrNull()
        }
    }
}

data class GeminiConnectionTestResult(
    val availableModels: List<String>,
    val recommendedModel: String,
)

private sealed interface SingleCallOutcome {
    data class Success(val report: AiFinancialReport) : SingleCallOutcome
    data class RetryableFailure(
        val shortReasonTr: String,
        val userMessageTr: String,
        val httpCode: Int? = null,
        val isNotFound: Boolean = false,
        val isOverloaded503: Boolean = false,
    ) : SingleCallOutcome
    data class FatalFailure(val userMessageTr: String) : SingleCallOutcome
}

class GeminiFinancialService(
    baseClient: OkHttpClient = OkHttpClient(),
) {
    private val client: OkHttpClient = baseClient.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(95, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .callTimeout(110, TimeUnit.SECONDS)
        .build()
    private val baseUrl = "https://generativelanguage.googleapis.com/v1beta"
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun testConnectionAndListModels(apiKey: String): Result<GeminiConnectionTestResult> =
        withContext(Dispatchers.IO) {
            val cleanKey = apiKey.trim()
            if (cleanKey.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Lütfen önce Gemini API anahtarınızı girin."))
            }
            try {
                val request = Request.Builder()
                    .url("$baseUrl/models")
                    .header("x-goog-api-key", cleanKey)
                    .get()
                    .build()

                client.newCall(request).execute().use { response ->
                    val bodyText = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            IOException(mapHttpErrorToTurkish(response.code, bodyText, cleanKey))
                        )
                    }

                    val root = JSONObject(bodyText)
                    val arr = root.optJSONArray("models") ?: JSONArray()
                    val filtered = mutableListOf<String>()
                    for (i in 0 until arr.length()) {
                        val m = arr.optJSONObject(i) ?: continue
                        val fullName = m.optString("name", "")
                        val shortName = fullName.removePrefix("models/")
                        if (!shortName.startsWith("gemini-")) continue
                        val lower = shortName.lowercase()
                        if (lower.contains("embedding") ||
                            lower.contains("imagen") ||
                            lower.contains("veo") ||
                            lower.contains("tts") ||
                            lower.contains("audio") ||
                            lower.contains("live") ||
                            lower.contains("robotics") ||
                            lower.contains("computer-use") ||
                            lower.contains("deep-research")
                        ) continue

                        val methods = m.optJSONArray("supportedGenerationMethods") ?: continue
                        var supportsGenerate = false
                        for (j in 0 until methods.length()) {
                            if (methods.optString(j) == "generateContent") {
                                supportsGenerate = true
                                break
                            }
                        }
                        if (supportsGenerate) {
                            filtered.add(shortName)
                        }
                    }

                    val prioritized = sortModelsByStability(filtered)
                    if (prioritized.isEmpty()) {
                        return@withContext Result.failure(
                            IOException("Bağlantı kuruldu ancak bu anahtarda metin üretebilen Gemini modeli bulunamadı.")
                        )
                    }
                    Result.success(
                        GeminiConnectionTestResult(
                            availableModels = prioritized.take(10),
                            recommendedModel = prioritized.first(),
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(IOException(mapExceptionToTurkish(e, cleanKey)))
            }
        }

    suspend fun generateFinancialAdvice(
        apiKey: String,
        preferredModel: String,
        focus: AiAdviceFocus,
        financialSnapshotText: String,
        userProfileContext: String = "",
        pastAnalysesContext: String = "",
        knownModels: List<String> = emptyList(),
        responseTone: com.example.data.model.AiResponseTone = com.example.data.model.AiResponseTone.CONCISE,
        onStatusUpdate: (String) -> Unit = {},
    ): Result<AiFinancialReport> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("Gemini API anahtarı tanımlı değil. Ayarlar ekranından anahtarınızı girin.")
            )
        }

        val initialModel = preferredModel.trim().ifBlank { "gemini-2.5-flash" }
        val candidates = ArrayDeque<String>()
        val queuedSet = LinkedHashSet<String>()

        fun enqueue(model: String) {
            val clean = model.trim()
            if (clean.isNotBlank() && VALID_MODEL_NAME_REGEX.matches(clean) && queuedSet.add(clean)) {
                candidates.addLast(clean)
            }
        }

        enqueue(initialModel)
        sortModelsByStability(knownModels).forEach { enqueue(it) }
        STABLE_FALLBACK_MODELS.forEach { enqueue(it) }

        val triedModels = mutableListOf<String>()
        var primaryWasNotFound = false
        var lastErrorMessage = "Gemini analizi oluşturulamadı."
        var prevShortReason = ""
        var discoveredLive = false
        val maxModelsToTry = 4

        while (candidates.isNotEmpty() && triedModels.size < maxModelsToTry) {
            val model = candidates.removeFirst()
            val isPrimary = triedModels.isEmpty()
            triedModels.add(model)

            if (isPrimary) {
                onStatusUpdate("$model analiz hazırlıyor...")
            } else {
                onStatusUpdate("$initialModel $prevShortReason — yedek model ($model) deneniyor...")
            }

            var usedResponseSchema = true
            var outcome = callGenerateContent(
                apiKey = cleanKey,
                modelName = model,
                focus = focus,
                financialSnapshotText = financialSnapshotText,
                userProfileContext = userProfileContext,
                pastAnalysesContext = pastAnalysesContext,
                responseTone = responseTone,
                useResponseSchema = usedResponseSchema,
            )

            // If schema parameter itself caused 400 on a legacy model, retry once without responseSchema
            if (outcome is SingleCallOutcome.RetryableFailure &&
                outcome.httpCode == 400
            ) {
                usedResponseSchema = false
                outcome = callGenerateContent(
                    apiKey = cleanKey,
                    modelName = model,
                    focus = focus,
                    financialSnapshotText = financialSnapshotText,
                    userProfileContext = userProfileContext,
                    pastAnalysesContext = pastAnalysesContext,
                    responseTone = responseTone,
                    useResponseSchema = false,
                )
            }

            // Single short backoff retry on primary model if temporarily overloaded (HTTP 503)
            if (isPrimary && outcome is SingleCallOutcome.RetryableFailure && outcome.isOverloaded503) {
                onStatusUpdate("$model yoğun (503), kısa bekleme sonrası tekrar deneniyor...")
                delay(1500L)
                outcome = callGenerateContent(
                    apiKey = cleanKey,
                    modelName = model,
                    focus = focus,
                    financialSnapshotText = financialSnapshotText,
                    userProfileContext = userProfileContext,
                    pastAnalysesContext = pastAnalysesContext,
                    responseTone = responseTone,
                    useResponseSchema = usedResponseSchema,
                )
            }

            when (outcome) {
                is SingleCallOutcome.Success -> {
                    val finalReport = outcome.report.copy(
                        modelUsed = model,
                        fallbackFromModel = if (model != initialModel) initialModel else "",
                        primaryModelWasNotFound = primaryWasNotFound,
                    )
                    return@withContext Result.success(finalReport)
                }

                is SingleCallOutcome.FatalFailure -> {
                    return@withContext Result.failure(IOException(outcome.userMessageTr))
                }

                is SingleCallOutcome.RetryableFailure -> {
                    if (isPrimary && outcome.isNotFound) {
                        primaryWasNotFound = true
                    }
                    lastErrorMessage = outcome.userMessageTr
                    prevShortReason = outcome.shortReasonTr

                    if (!discoveredLive && (knownModels.isEmpty() || outcome.isNotFound)) {
                        discoveredLive = true
                        onStatusUpdate("Hesabınızdaki aktif kararlı modeller kontrol ediliyor...")
                        val liveModels = testConnectionAndListModels(cleanKey).getOrNull()?.availableModels.orEmpty()
                        if (liveModels.isNotEmpty()) {
                            val remaining = candidates.toList()
                            candidates.clear()
                            val reordered = LinkedHashSet<String>()
                            liveModels.filter { it !in triedModels }.forEach { reordered.add(it) }
                            remaining.filter { it !in triedModels }.forEach { reordered.add(it) }
                            reordered.forEach { candidates.addLast(it) }
                        }
                    }
                }
            }
        }

        val triedSummary = triedModels.joinToString(", ")
        Result.failure(
            IOException(
                "Seçili model ve yedek kararlı modeller şu an yanıt veremedi ($triedSummary). Son durum: $lastErrorMessage"
            )
        )
    }

    private fun buildResponseSchemaJson(): JSONObject = JSONObject().apply {
        put("type", "OBJECT")
        put(
            "properties",
            JSONObject().apply {
                put("headline", JSONObject().put("type", "STRING"))
                put(
                    "riskLevel",
                    JSONObject()
                        .put("type", "STRING")
                        .put("enum", JSONArray().put("DUSUK").put("ORTA").put("YUKSEK"))
                )
                put("executiveSummary", JSONObject().put("type", "STRING"))
                put("progressFromPastAnalyses", JSONObject().put("type", "STRING"))
                put(
                    "priorityActions",
                    JSONObject()
                        .put("type", "ARRAY")
                        .put(
                            "items",
                            JSONObject()
                                .put("type", "OBJECT")
                                .put(
                                    "properties",
                                    JSONObject()
                                        .put("title", JSONObject().put("type", "STRING"))
                                        .put("detail", JSONObject().put("type", "STRING"))
                                        .put("impact", JSONObject().put("type", "STRING"))
                                )
                                .put("required", JSONArray().put("title").put("detail").put("impact"))
                        )
                )
                put(
                    "cashflowAndPolicyWarnings",
                    JSONObject()
                        .put("type", "ARRAY")
                        .put("items", JSONObject().put("type", "STRING"))
                )
                put(
                    "savingsAndGoldTips",
                    JSONObject()
                        .put("type", "ARRAY")
                        .put("items", JSONObject().put("type", "STRING"))
                )
            }
        )
        put(
            "required",
            JSONArray()
                .put("headline")
                .put("riskLevel")
                .put("executiveSummary")
                .put("progressFromPastAnalyses")
                .put("priorityActions")
                .put("cashflowAndPolicyWarnings")
                .put("savingsAndGoldTips")
        )
    }

    private fun callGenerateContent(
        apiKey: String,
        modelName: String,
        focus: AiAdviceFocus,
        financialSnapshotText: String,
        userProfileContext: String,
        pastAnalysesContext: String,
        responseTone: com.example.data.model.AiResponseTone,
        useResponseSchema: Boolean,
    ): SingleCallOutcome {
        if (!VALID_MODEL_NAME_REGEX.matches(modelName)) {
            return SingleCallOutcome.RetryableFailure(
                shortReasonTr = "geçersiz model adına sahip",
                userMessageTr = "Model adı geçersiz biçimde.",
            )
        }
        return try {
            val hasPastAnalyses = pastAnalysesContext.isNotBlank()
            val hasUserProfile = userProfileContext.isNotBlank()
            val toneInstruction = when (responseTone) {
                com.example.data.model.AiResponseTone.CONCISE ->
                    "ÜSLUP (Kısa & Net): Cümlelerin özlü, gereksiz dolgu sözcüklerinden arınmış ve doğrudan aksiyon odaklı olsun."
                com.example.data.model.AiResponseTone.DETAILED ->
                    "ÜSLUP (Detaylı Analiz): Her öneride sayısal gerekçe, tahmini tasarruf/etki ve kısa vadeli alternatif senaryoyu açıklayıcı biçimde sun."
                com.example.data.model.AiResponseTone.STRICT_COACH ->
                    "ÜSLUP (Sıkı Tasarruf Koçu): Disiplinli, dürüst ve net ol; yüksek faizli borç, gecikme veya zayıf nakit yastığı konusunda yumuşatmadan doğrudan uyar ve somut kemer sıkma hedefi koy."
            }
            val systemPrompt = buildString {
                appendLine("Sen Türkiye finansal koşullarına (TL, KKDF %15 + BSMV %15 vergili kredi/KMH faizleri, enflasyon, gram altın/gümüş/döviz varlıkları, Kasko/Trafik/DASK yenileme dönemleri) hakim, samimi ama net konuşan bir kişisel finans danışmanısın.")
                appendLine(toneInstruction)
                appendLine("Yalnızca verilen gerçek finansal özete, kullanıcının varlıklarına ve kişisel tercihlerine dayan; uydurma borç veya tutar üretme. Tüm tutarları TL (₺) olarak net yaz.")
                if (hasUserProfile) {
                    appendLine("Kullanıcının kişisel finansal profiline, hedeflerine ve risk tercihine birebir uyum sağlayarak kişiselleştirilmiş öneriler üret.")
                }
                appendLine("Çıktını KESİNLİKLE geçerli, eksiksiz tek bir JSON nesnesi olarak döndür. Markdown, kod bloğu veya açıklama ekleme.")
                appendLine("Alan kuralları:")
                appendLine("- headline: Kısa, net ve vurucu Türkçe başlık (maksimum 9 kelime).")
                appendLine("- riskLevel: Yalnızca DUSUK, ORTA veya YUKSEK.")
                appendLine("- executiveSummary: 2-3 cümlelik sade, anlaşılır Türkçe genel değerlendirme.")
                if (hasPastAnalyses) {
                    appendLine("- progressFromPastAnalyses: Verilen son geçmiş analizlerle bugünkü tabloyu kıyasla; borçlarda, nakit dengesinde veya riskte iyileşme/gerileme ve tekrarlayan sorunları 2-3 net Türkçe cümleyle yaz.")
                } else {
                    appendLine("- progressFromPastAnalyses: Geçmiş analiz olmadığı için boş string (\"\") bırak.")
                }
                appendLine("- priorityActions: 3 adet somut öncelikli adım (title, detail, impact). Her detail 1-2 kısa cümle olsun.")
                appendLine("- cashflowAndPolicyWarnings: 2-3 kısa madde (nakit akışı, maaş tamponu veya yaklaşan poliçe uyarısı).")
                appendLine("- savingsAndGoldTips: 2-3 kısa madde (aylık birikim, nakit tampon veya altın/gümüş/döviz varlık dağılımı önerisi).")
                appendLine("Dil yüzde yüz doğal Türkçe olsun; İngilizce teknik terim veya alan adı kullanma.")
            }

            val focusInstruction = when (focus) {
                AiAdviceFocus.OVERALL ->
                    "Odak: Genel finansal sağlık, en maliyetli borç önceliği, varlık-borç dengesi, aylık nakit dengesi ve yaklaşan yıllık giderler."
                AiAdviceFocus.DEBT_PAYOFF ->
                    "Odak: Borç kapatma stratejisi. Efektif aylık faizi (KKDF+BSMV dahil) en yüksek borçları, KMH/nakit avans maliyetlerini ve erken kapatma sıralamasını özellikle analiz et."
                AiAdviceFocus.CASHFLOW_RENEWALS ->
                    "Odak: Aylık nakit akışı, maaş gününe kadar kalan nakit tamponu, yaklaşan Kasko/Trafik/DASK/muayene yenilemeleri ve düzenli birikim/altın-gümüş portföy dengesi."
            }

            val userPrompt = buildString {
                appendLine(focusInstruction)
                if (hasUserProfile) {
                    appendLine()
                    appendLine("Kullanıcının Kişisel Profili ve Tercihleri:")
                    appendLine(userProfileContext)
                }
                appendLine()
                appendLine("Güncel Kişisel Finansal Özet:")
                appendLine(financialSnapshotText)
                if (hasPastAnalyses) {
                    appendLine()
                    appendLine("Önceki Analiz Geçmişi (Gelişimi ve Değişimi Kıyasla):")
                    appendLine(pastAnalysesContext)
                }
            }

            val payload = JSONObject().apply {
                put(
                    "systemInstruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", systemPrompt))
                    )
                )
                put(
                    "contents",
                    JSONArray().put(
                        JSONObject()
                            .put("role", "user")
                            .put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
                    )
                )
                put(
                    "generationConfig",
                    JSONObject().apply {
                        put("temperature", 0.3)
                        put("maxOutputTokens", 6144)
                        put("responseMimeType", "application/json")
                        if (useResponseSchema) {
                            put("responseSchema", buildResponseSchemaJson())
                        }
                    }
                )
            }

            val request = Request.Builder()
                .url("$baseUrl/models/$modelName:generateContent")
                .header("x-goog-api-key", apiKey)
                .header("Content-Type", "application/json")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val bodyText = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val code = response.code
                    val msgTr = mapHttpErrorToTurkish(code, bodyText, apiKey)
                    return when {
                        code == 401 || code == 403 -> SingleCallOutcome.FatalFailure(msgTr)
                        code == 400 && isInvalidApiKeyError(bodyText) -> SingleCallOutcome.FatalFailure(msgTr)
                        code == 404 -> SingleCallOutcome.RetryableFailure(
                            shortReasonTr = "bulunamadı (404)",
                            userMessageTr = msgTr,
                            httpCode = code,
                            isNotFound = true,
                        )
                        code == 503 -> SingleCallOutcome.RetryableFailure(
                            shortReasonTr = "yoğun (503)",
                            userMessageTr = msgTr,
                            httpCode = code,
                            isOverloaded503 = true,
                        )
                        code == 429 -> SingleCallOutcome.RetryableFailure(
                            shortReasonTr = "kota sınırında (429)",
                            userMessageTr = msgTr,
                            httpCode = code,
                        )
                        code in 500..599 -> SingleCallOutcome.RetryableFailure(
                            shortReasonTr = "sunucu hatası ($code)",
                            userMessageTr = msgTr,
                            httpCode = code,
                        )
                        else -> SingleCallOutcome.RetryableFailure(
                            shortReasonTr = "hata verdi ($code)",
                            userMessageTr = msgTr,
                            httpCode = code,
                        )
                    }
                }

                val root = JSONObject(bodyText)
                val firstCandidate = root.optJSONArray("candidates")?.optJSONObject(0)
                val parts = firstCandidate?.optJSONObject("content")?.optJSONArray("parts")
                val rawText = parts?.let { arr ->
                    buildString {
                        for (i in 0 until arr.length()) {
                            val part = arr.optJSONObject(i) ?: continue
                            // Skip internal reasoning/thought blocks from Gemini 2.5 / 3 models
                            if (part.optBoolean("thought", false)) continue
                            val t = part.optString("text", "")
                            if (t.isNotBlank()) append(t)
                        }
                    }
                }.orEmpty().trim()

                if (rawText.isBlank()) {
                    return SingleCallOutcome.RetryableFailure(
                        shortReasonTr = "boş yanıt verdi",
                        userMessageTr = "Gemini boş bir yanıt döndürdü.",
                    )
                }

                val parsed = parseStructuredAdvice(
                    rawText = rawText,
                    modelUsed = modelName,
                    focus = focus,
                )

                if (parsed == null || parsed.looksLikeRawJsonLeak()) {
                    return SingleCallOutcome.RetryableFailure(
                        shortReasonTr = "eksik yanıt döndürdü",
                        userMessageTr = "Model yanıtı eksik veya geçersiz biçimde döndü. Yedek kararlı model deneniyor.",
                    )
                }

                SingleCallOutcome.Success(parsed)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SocketTimeoutException) {
            SingleCallOutcome.RetryableFailure(
                shortReasonTr = "zaman aşımına uğradı",
                userMessageTr = "Model yanıt süresi doldu (zaman aşımı).",
            )
        } catch (e: InterruptedIOException) {
            SingleCallOutcome.RetryableFailure(
                shortReasonTr = "zaman aşımına uğradı",
                userMessageTr = "Bağlantı zaman aşımına uğradı.",
            )
        } catch (e: UnknownHostException) {
            SingleCallOutcome.FatalFailure("İnternet bağlantısı bulunamadı. Bağlantınızı kontrol edip tekrar deneyin.")
        } catch (e: Exception) {
            SingleCallOutcome.RetryableFailure(
                shortReasonTr = "bağlantı hatası verdi",
                userMessageTr = mapExceptionToTurkish(e, apiKey),
            )
        }
    }

    private fun parseStructuredAdvice(
        rawText: String,
        modelUsed: String,
        focus: AiAdviceFocus,
    ): AiFinancialReport? {
        val cleaned = rawText
            .replace(Regex("^```(?:json|JSON)?\\s*"), "")
            .replace(Regex("\\s*```$"), "")
            .trim()

        val jsonStart = cleaned.indexOf('{')
        val jsonEnd = cleaned.lastIndexOf('}')
        val candidateJson = if (jsonStart in 0 until jsonEnd) {
            cleaned.substring(jsonStart, jsonEnd + 1)
        } else {
            cleaned
        }

        // Primary strict JSON parse
        val strictParsed = runCatching {
            val obj = JSONObject(candidateJson)
            buildReportFromJsonObject(obj, modelUsed, focus)
        }.getOrNull()

        if (strictParsed != null && !strictParsed.looksLikeRawJsonLeak()) {
            return strictParsed
        }

        // Secondary resilient partial-JSON recovery (if trailing token cut off at the very end)
        val recovered = recoverFromPartialJson(cleaned, modelUsed, focus)
        if (recovered != null && !recovered.looksLikeRawJsonLeak()) {
            return recovered
        }

        // Never dump raw JSON keys into executiveSummary — return null so caller retries/falls back cleanly
        return null
    }

    private fun buildReportFromJsonObject(
        obj: JSONObject,
        modelUsed: String,
        focus: AiAdviceFocus,
    ): AiFinancialReport? {
        val headline = obj.optString("headline").trim()
        val summary = obj.optString("executiveSummary").trim()
        if (headline.isBlank() && summary.isBlank()) return null

        val progress = obj.optString("progressFromPastAnalyses").trim()
        val actionsArr = obj.optJSONArray("priorityActions") ?: JSONArray()
        val actions = buildList {
            for (i in 0 until actionsArr.length()) {
                val a = actionsArr.optJSONObject(i) ?: continue
                val t = a.optString("title").trim()
                val d = a.optString("detail").trim()
                val imp = a.optString("impact").trim()
                if (t.isNotBlank() || d.isNotBlank()) {
                    add(
                        AiPriorityAction(
                            title = t.ifBlank { "Öneri ${i + 1}" },
                            detail = d,
                            impact = imp,
                        )
                    )
                }
            }
        }
        val warningsArr = obj.optJSONArray("cashflowAndPolicyWarnings") ?: JSONArray()
        val warnings = buildList {
            for (i in 0 until warningsArr.length()) {
                val s = warningsArr.optString(i).trim()
                if (s.isNotBlank()) add(s)
            }
        }
        val tipsArr = obj.optJSONArray("savingsAndGoldTips") ?: JSONArray()
        val tips = buildList {
            for (i in 0 until tipsArr.length()) {
                val s = tipsArr.optString(i).trim()
                if (s.isNotBlank()) add(s)
            }
        }
        return AiFinancialReport(
            headline = headline.ifBlank { "Kişisel Finansal Analiz" },
            riskLevel = normalizeRiskLevel(obj.optString("riskLevel", "ORTA")),
            executiveSummary = summary,
            progressFromPastAnalyses = progress,
            priorityActions = actions,
            cashflowAndPolicyWarnings = warnings,
            savingsAndGoldTips = tips,
            modelUsed = modelUsed,
            focus = focus,
            generatedAtMillis = System.currentTimeMillis(),
        )
    }

    private fun recoverFromPartialJson(
        raw: String,
        modelUsed: String,
        focus: AiAdviceFocus,
    ): AiFinancialReport? {
        fun extractStringField(key: String): String {
            val regex = Regex("\"$key\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"")
            val match = regex.find(raw) ?: return ""
            return unescapeJsonString(match.groupValues[1]).trim()
        }

        val headline = extractStringField("headline")
        val summary = extractStringField("executiveSummary")
        if (headline.isBlank() || summary.isBlank()) return null

        val risk = normalizeRiskLevel(extractStringField("riskLevel"))
        val progress = extractStringField("progressFromPastAnalyses")

        val actionRegex = Regex(
            "\"title\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"[\\s\\S]*?\"detail\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"(?:[\\s\\S]*?\"impact\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\")?"
        )
        val actions = actionRegex.findAll(raw).mapNotNull { m ->
            val t = unescapeJsonString(m.groupValues[1]).trim()
            val d = unescapeJsonString(m.groupValues[2]).trim()
            val imp = unescapeJsonString(m.groupValues.getOrElse(3) { "" }).trim()
            if (t.isNotBlank() && d.isNotBlank()) AiPriorityAction(t, d, imp) else null
        }.take(4).toList()

        fun extractStringArray(key: String): List<String> {
            val arrRegex = Regex("\"$key\"\\s*:\\s*\\[([\\s\\S]*?)(?:\\]|$)")
            val body = arrRegex.find(raw)?.groupValues?.get(1) ?: return emptyList()
            val itemRegex = Regex("\"((?:\\\\.|[^\"\\\\])*)\"")
            return itemRegex.findAll(body)
                .map { unescapeJsonString(it.groupValues[1]).trim() }
                .filter { it.isNotBlank() && !it.startsWith("{") }
                .toList()
        }

        return AiFinancialReport(
            headline = headline,
            riskLevel = risk,
            executiveSummary = summary,
            progressFromPastAnalyses = progress,
            priorityActions = actions,
            cashflowAndPolicyWarnings = extractStringArray("cashflowAndPolicyWarnings"),
            savingsAndGoldTips = extractStringArray("savingsAndGoldTips"),
            modelUsed = modelUsed,
            focus = focus,
            generatedAtMillis = System.currentTimeMillis(),
        )
    }

    private fun unescapeJsonString(input: String): String {
        if (!input.contains('\\')) return input
        val sb = StringBuilder(input.length)
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            if (ch == '\\' && i + 1 < input.length) {
                when (val next = input[i + 1]) {
                    '\\' -> { sb.append('\\'); i += 2 }
                    '/' -> { sb.append('/'); i += 2 }
                    '"' -> { sb.append('"'); i += 2 }
                    'n' -> { sb.append('\n'); i += 2 }
                    'r' -> { sb.append('\r'); i += 2 }
                    't' -> { sb.append('\t'); i += 2 }
                    'b' -> { sb.append('\b'); i += 2 }
                    'f' -> { sb.append('\u000C'); i += 2 }
                    'u' -> {
                        if (i + 5 < input.length) {
                            val hex = input.substring(i + 2, i + 6)
                            val codePoint = hex.toIntOrNull(16)
                            if (codePoint != null) {
                                sb.append(codePoint.toChar())
                                i += 6
                            } else {
                                sb.append(ch)
                                i += 1
                            }
                        } else {
                            sb.append(ch)
                            i += 1
                        }
                    }
                    else -> {
                        sb.append(next)
                        i += 2
                    }
                }
            } else {
                sb.append(ch)
                i += 1
            }
        }
        return sb.toString()
    }

    private fun normalizeRiskLevel(raw: String): String {
        val up = raw.trim().uppercase()
        return when {
            up.contains("YUKSEK") || up.contains("YÜKSEK") || up.contains("HIGH") -> "YUKSEK"
            up.contains("DUSUK") || up.contains("DÜŞÜK") || up.contains("LOW") -> "DUSUK"
            else -> "ORTA"
        }
    }

    private fun isInvalidApiKeyError(bodyText: String): Boolean {
        val lower = bodyText.lowercase()
        return lower.contains("api_key_invalid") ||
            lower.contains("api key not valid") ||
            lower.contains("invalid api key")
    }

    private fun mapExceptionToTurkish(e: Exception, apiKey: String = ""): String = when (e) {
        is SocketTimeoutException, is InterruptedIOException ->
            "Sunucu yanıt süresi doldu (zaman aşımı). Daha hızlı bir kararlı Flash modeli seçip tekrar deneyebilirsiniz."
        is UnknownHostException ->
            "İnternet bağlantısı kurulamadı. Ağ bağlantınızı kontrol edip tekrar deneyin."
        else -> sanitizeSensitiveText(e.message.orEmpty(), apiKey).takeIf { it.isNotBlank() }
            ?: "Gemini sunucusuna bağlanılamadı. İnternet bağlantınızı kontrol edin."
    }

    private fun mapHttpErrorToTurkish(code: Int, bodyText: String, apiKey: String = ""): String {
        val rawApiMsg = runCatching {
            JSONObject(bodyText).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("")
        val safeApiMsg = sanitizeSensitiveText(rawApiMsg, apiKey)

        return when (code) {
            400 -> if (isInvalidApiKeyError(bodyText)) {
                "Gemini API anahtarı geçersiz görünüyor. Google AI Studio'dan aldığınız anahtarı kontrol edip tekrar kaydedin."
            } else {
                "İstek reddedildi (400): ${safeApiMsg.ifBlank { "Parametre hatası." }}"
            }
            401, 403 -> "API anahtarı yetkisiz veya erişim reddedildi (HTTP $code). Google AI Studio anahtarınızı ve izinlerini kontrol edin."
            404 -> "Seçili Gemini modeli bu anahtarda bulunamadı (404)."
            429 -> "Ücretsiz Gemini kullanım kotasına veya hız sınırına ulaşıldı (HTTP 429). 30-60 saniye bekleyip tekrar deneyebilir ya da Ayarlar'dan daha yüksek kotalı bir Flash modeline geçebilirsiniz."
            503 -> "Gemini sunucusu şu an yoğun (HTTP 503). Kısa süre sonra tekrar deneyin."
            in 500..599 -> "Gemini sunucusu geçici olarak yanıt veremedi (HTTP $code)."
            else -> "Gemini API hatası (HTTP $code): ${safeApiMsg.ifBlank { "Beklenmeyen yanıt." }}"
        }
    }

    companion object {
        const val AI_STUDIO_API_KEY_URL = "https://aistudio.google.com/apikey"

        private val API_KEY_PATTERN = Regex("AIza[0-9A-Za-z\\-_]{20,}")
        private val VALID_MODEL_NAME_REGEX = Regex("^[a-zA-Z0-9._-]{1,80}$")

        fun sanitizeSensitiveText(input: String, apiKey: String = ""): String {
            if (input.isBlank()) return ""
            var cleaned = input
            val trimmedKey = apiKey.trim()
            if (trimmedKey.length >= 8) {
                cleaned = cleaned.replace(trimmedKey, "***")
            }
            cleaned = API_KEY_PATTERN.replace(cleaned, "***")
            return cleaned.trim()
        }

        val STABLE_FALLBACK_MODELS: List<String> = listOf(
            "gemini-2.5-flash",
            "gemini-2.5-flash-lite",
            "gemini-2.0-flash",
        )

        fun isPreviewOrExperimentalModel(name: String): Boolean {
            val lower = name.lowercase()
            return lower.contains("preview") ||
                lower.contains("exp") ||
                lower.contains("thinking") ||
                lower.contains("latest")
        }

        fun sortModelsByStability(models: List<String>): List<String> =
            models.map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .sortedWith(compareBy<String> { modelPriorityRank(it) }.thenByDescending { it })

        fun modelPriorityRank(name: String): Int {
            val lower = name.lowercase()
            val isPreview = isPreviewOrExperimentalModel(lower)
            return when {
                lower == "gemini-2.5-flash" -> 0
                lower == "gemini-2.5-flash-lite" -> 1
                lower == "gemini-2.0-flash" -> 2
                !isPreview && lower.contains("flash") && !lower.contains("lite") && !lower.contains("1.5") -> 3
                !isPreview && lower.contains("flash-lite") && !lower.contains("1.5") -> 4
                !isPreview && lower.contains("pro") && !lower.contains("1.5") -> 5
                isPreview && lower.contains("flash") && !lower.contains("lite") -> 10
                isPreview && lower.contains("flash-lite") -> 11
                isPreview && lower.contains("pro") -> 12
                else -> 20
            }
        }
    }
}
