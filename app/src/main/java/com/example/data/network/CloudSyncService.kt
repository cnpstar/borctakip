package com.example.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionSpec
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

data class DeviceRegisterResult(
    val appCode: String,
    val totpSecretBase32: String,
    val deviceToken: String,
    val webUrl: String,
    val webAccessEnabled: Boolean,
    val linkedEmail: String,
)

data class DeviceStatusResult(
    val appCode: String,
    val webAccessEnabled: Boolean,
    val linked: Boolean,
    val linkedEmail: String,
    val activeSessionCount: Int,
    val lastSyncAtMs: Long,
)

data class RotateTotpResult(
    val appCode: String,
    val totpSecretBase32: String,
)

data class SyncPushResult(
    val ok: Boolean,
    val pushed: Int,
    val serverTimeMs: Long,
)

data class SyncRecordEnvelope(
    val syncKey: String,
    val entityType: String,
    val payload: JSONObject,
    val deleted: Boolean,
    val source: String,
    val updatedAtMs: Long,
)

data class SyncPullResult(
    val records: List<SyncRecordEnvelope>,
    val preferences: JSONObject?,
    val serverTimeMs: Long,
)

class CloudSyncService(
    private val baseClient: OkHttpClient = buildDefaultClient(),
    private val streamClient: OkHttpClient = buildStreamClient(),
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun registerDevice(
        baseUrl: String = CloudSyncConfig.BASE_URL,
        existingAppCode: String? = null,
        existingDeviceToken: String? = null,
        deviceName: String = "VadePlan Android",
    ): Result<DeviceRegisterResult> = withContext(Dispatchers.IO) {
        runCatching {
            val body = JSONObject().apply {
                put("deviceName", deviceName.take(80))
                if (!existingAppCode.isNullOrBlank()) {
                    put("appCode", existingAppCode.trim().uppercase())
                }
                if (!existingDeviceToken.isNullOrBlank()) {
                    put("existingDeviceToken", existingDeviceToken.trim())
                }
            }
            val request = Request.Builder()
                .url(endpointUrl(baseUrl, "/api/devices/register"))
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()
            val json = executeJson(request)
            val appCode = json.optString("appCode").trim().uppercase()
            if (appCode.isBlank()) throw IOException("Sunucudan uygulama kodu alınamadı.")
            DeviceRegisterResult(
                appCode = appCode,
                totpSecretBase32 = json.optString("totpSecretBase32").trim(),
                deviceToken = json.optString("deviceToken").trim(),
                webUrl = json.optString("webUrl").ifBlank { CloudSyncConfig.webUrlForApp(appCode, baseUrl) },
                webAccessEnabled = json.optBoolean("webAccessEnabled", true),
                linkedEmail = json.optString("linkedEmail").trim(),
            )
        }
    }

    suspend fun fetchStatus(
        baseUrl: String = CloudSyncConfig.BASE_URL,
        appCode: String,
        deviceToken: String,
    ): Result<DeviceStatusResult> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(endpointUrl(baseUrl, "/api/devices/status"))
                .header(HEADER_APP_CODE, appCode.trim().uppercase())
                .header(HEADER_DEVICE_TOKEN, deviceToken.trim())
                .get()
                .build()
            val json = executeJson(request)
            DeviceStatusResult(
                appCode = json.optString("appCode", appCode).trim().uppercase(),
                webAccessEnabled = json.optBoolean("webAccessEnabled", false),
                linked = json.optBoolean("linked", false),
                linkedEmail = json.optString("linkedEmail").trim(),
                activeSessionCount = json.optInt("activeSessionCount", 0),
                lastSyncAtMs = json.optLong("lastSyncAtMs", 0L),
            )
        }
    }

    suspend fun rotateTotp(
        baseUrl: String = CloudSyncConfig.BASE_URL,
        appCode: String,
        deviceToken: String,
    ): Result<RotateTotpResult> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(endpointUrl(baseUrl, "/api/devices/rotate-totp"))
                .header(HEADER_APP_CODE, appCode.trim().uppercase())
                .header(HEADER_DEVICE_TOKEN, deviceToken.trim())
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            val json = executeJson(request)
            val secret = json.optString("totpSecretBase32").trim()
            if (secret.isBlank()) throw IOException("Yeni AUTH anahtarı alınamadı.")
            RotateTotpResult(
                appCode = json.optString("appCode", appCode).trim().uppercase(),
                totpSecretBase32 = secret,
            )
        }
    }

    suspend fun revokeSessions(
        baseUrl: String = CloudSyncConfig.BASE_URL,
        appCode: String,
        deviceToken: String,
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(endpointUrl(baseUrl, "/api/devices/revoke-sessions"))
                .header(HEADER_APP_CODE, appCode.trim().uppercase())
                .header(HEADER_DEVICE_TOKEN, deviceToken.trim())
                .post("{}".toRequestBody(jsonMediaType))
                .build()
            val json = executeJson(request)
            json.optBoolean("revoked", json.optBoolean("ok", true))
        }
    }

    suspend fun toggleAccess(
        baseUrl: String = CloudSyncConfig.BASE_URL,
        appCode: String,
        deviceToken: String,
        enabled: Boolean,
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val body = JSONObject().put("enabled", enabled)
            val request = Request.Builder()
                .url(endpointUrl(baseUrl, "/api/devices/toggle-access"))
                .header(HEADER_APP_CODE, appCode.trim().uppercase())
                .header(HEADER_DEVICE_TOKEN, deviceToken.trim())
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()
            val json = executeJson(request)
            json.optBoolean("webAccessEnabled", enabled)
        }
    }

    suspend fun pushRecords(
        baseUrl: String = CloudSyncConfig.BASE_URL,
        appCode: String,
        deviceToken: String,
        recordsJsonArray: JSONArray,
        preferencesJson: JSONObject? = null,
    ): Result<SyncPushResult> = withContext(Dispatchers.IO) {
        runCatching {
            val body = JSONObject().apply {
                put("records", recordsJsonArray)
                if (preferencesJson != null) {
                    put("preferences", preferencesJson)
                }
            }
            val request = Request.Builder()
                .url(endpointUrl(baseUrl, "/api/sync/push"))
                .header(HEADER_APP_CODE, appCode.trim().uppercase())
                .header(HEADER_DEVICE_TOKEN, deviceToken.trim())
                .post(body.toString().toRequestBody(jsonMediaType))
                .build()
            val json = executeJson(request)
            SyncPushResult(
                ok = json.optBoolean("ok", true),
                pushed = json.optInt("pushed", recordsJsonArray.length()),
                serverTimeMs = json.optLong("serverTimeMs", System.currentTimeMillis()),
            )
        }
    }

    suspend fun pullSince(
        baseUrl: String = CloudSyncConfig.BASE_URL,
        appCode: String,
        deviceToken: String,
        sinceMs: Long,
    ): Result<SyncPullResult> = withContext(Dispatchers.IO) {
        runCatching {
            val base = endpointUrl(baseUrl, "/api/sync/pull")
            val url = base.toHttpUrlOrNull()
                ?.newBuilder()
                ?.addQueryParameter("since", sinceMs.coerceAtLeast(0L).toString())
                ?.build()
                ?: throw IOException("Geçersiz senkronizasyon adresi.")
            val request = Request.Builder()
                .url(url)
                .header(HEADER_APP_CODE, appCode.trim().uppercase())
                .header(HEADER_DEVICE_TOKEN, deviceToken.trim())
                .get()
                .build()
            val json = executeJson(request)
            val arr = json.optJSONArray("records") ?: JSONArray()
            val records = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    parseEnvelope(obj)?.let(::add)
                }
            }
            SyncPullResult(
                records = records,
                preferences = json.optJSONObject("preferences"),
                serverTimeMs = json.optLong("serverTimeMs", System.currentTimeMillis()),
            )
        }
    }

    /**
     * Opens a Server-Sent Events stream on a background IO thread.
     * Returns a cancel lambda that closes the HTTP call and stops reading immediately.
     */
    fun openEventStream(
        baseUrl: String = CloudSyncConfig.BASE_URL,
        appCode: String,
        deviceToken: String,
        onRecord: (JSONObject) -> Unit,
        onPreferences: (JSONObject) -> Unit,
        onState: (Boolean) -> Unit,
    ): () -> Unit {
        val cancelled = AtomicBoolean(false)
        val request = Request.Builder()
            .url(endpointUrl(baseUrl, "/api/sync/stream"))
            .header(HEADER_APP_CODE, appCode.trim().uppercase())
            .header(HEADER_DEVICE_TOKEN, deviceToken.trim())
            .header("Accept", "text/event-stream")
            .header("Cache-Control", "no-cache")
            .get()
            .build()

        val call = streamClient.newCall(request)
        val worker = thread(name = "vadeplan-sse-stream", isDaemon = true) {
            try {
                call.execute().use { response ->
                    if (!response.isSuccessful) {
                        onState(false)
                        return@use
                    }
                    val stream = response.body?.byteStream() ?: run {
                        onState(false)
                        return@use
                    }
                    onState(true)
                    BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
                        var currentEvent = ""
                        val dataBuffer = StringBuilder()

                        fun dispatchIfReady() {
                            if (dataBuffer.isNotEmpty()) {
                                val rawData = dataBuffer.toString().trim()
                                dataBuffer.setLength(0)
                                runCatching {
                                    val json = JSONObject(rawData)
                                    when (currentEvent) {
                                        "record" -> onRecord(json)
                                        "preferences" -> onPreferences(json)
                                    }
                                }
                            }
                            currentEvent = ""
                        }

                        while (!cancelled.get()) {
                            val line = reader.readLine() ?: break
                            when {
                                line.isEmpty() -> dispatchIfReady()
                                line.startsWith(":") -> Unit // heartbeat / connected comment
                                line.startsWith("event:") -> currentEvent = line.removePrefix("event:").trim()
                                line.startsWith("data:") -> {
                                    if (dataBuffer.isNotEmpty()) dataBuffer.append('\n')
                                    dataBuffer.append(line.removePrefix("data:").trimStart())
                                }
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                // Handled by caller's reconnect loop
            } finally {
                onState(false)
            }
        }

        return {
            cancelled.set(true)
            runCatching { call.cancel() }
            runCatching { worker.interrupt() }
        }
    }

    private fun executeJson(request: Request): JSONObject {
        baseClient.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val errMsg = runCatching { JSONObject(text).optString("error") }
                    .getOrDefault("")
                    .ifBlank { "Sunucu hatası (${response.code})" }
                throw IOException(errMsg)
            }
            return if (text.isBlank()) JSONObject() else JSONObject(text)
        }
    }

    private fun endpointUrl(baseUrl: String, path: String): String {
        val base = CloudSyncConfig.normalizeBaseUrl(baseUrl)
        val cleanPath = if (path.startsWith("/")) path else "/$path"
        return "$base$cleanPath"
    }

    companion object {
        const val HEADER_APP_CODE = "X-App-Code"
        const val HEADER_DEVICE_TOKEN = "X-Device-Token"

        fun parseEnvelope(obj: JSONObject): SyncRecordEnvelope? {
            val syncKey = obj.optString("syncKey").trim()
            val entityType = obj.optString("entityType").trim().uppercase()
            if (syncKey.isBlank() || entityType.isBlank()) return null
            val payload = obj.optJSONObject("payload") ?: JSONObject()
            return SyncRecordEnvelope(
                syncKey = syncKey,
                entityType = entityType,
                payload = payload,
                deleted = obj.optBoolean("deleted", false),
                source = obj.optString("source").trim().lowercase(),
                updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis()),
            )
        }

        private class CloudSyncHostInterceptor : Interceptor {
            override fun intercept(chain: Interceptor.Chain): okhttp3.Response {
                val req = chain.request()
                val url = req.url
                if (!url.isHttps) {
                    throw IOException("Güvenli olmayan (HTTP) senkronizasyon bağlantısı engellendi.")
                }
                if (!CloudSyncConfig.isAllowedSyncHost(url.host)) {
                    throw IOException("İzin verilmeyen senkronizasyon sunucusu: ${url.host}")
                }
                return chain.proceed(req)
            }
        }

        fun buildDefaultClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS))
                .followSslRedirects(false)
                .followRedirects(false)
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(25, TimeUnit.SECONDS)
                .writeTimeout(25, TimeUnit.SECONDS)
                .addInterceptor(CloudSyncHostInterceptor())
                .addNetworkInterceptor(CloudSyncHostInterceptor())
                .addInterceptor(ResponseSizeLimitInterceptor(maxBytes = 4L * 1024L * 1024L))
                .build()
        }

        fun buildStreamClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS))
                .followSslRedirects(false)
                .followRedirects(false)
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(0, TimeUnit.SECONDS) // Keep SSE stream alive indefinitely
                .addInterceptor(CloudSyncHostInterceptor())
                .addNetworkInterceptor(CloudSyncHostInterceptor())
                .build()
        }
    }
}
