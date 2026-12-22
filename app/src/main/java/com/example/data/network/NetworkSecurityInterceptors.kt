package com.example.data.network

import okhttp3.Interceptor
import okhttp3.MediaType
import okhttp3.Response
import okhttp3.ResponseBody
import okio.Buffer
import okio.BufferedSource
import okio.ForwardingSource
import okio.buffer
import java.io.IOException

/**
 * Enforces HTTPS-only egress to VadePlan's explicitly allowlisted API hosts.
 * Blocks cleartext HTTP and any unexpected host or open redirect target.
 */
class HostAllowlistInterceptor(
    private val allowedHosts: Set<String> = DEFAULT_ALLOWED_HOSTS,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val url = request.url
        if (!url.isHttps) {
            throw IOException("Güvenli olmayan (HTTP) ağ bağlantısı engellendi.")
        }
        val normalizedHost = url.host.lowercase()
        if (normalizedHost !in allowedHosts) {
            throw IOException("İzin verilmeyen sunucuya bağlantı engellendi: $normalizedHost")
        }
        return chain.proceed(request)
    }

    companion object {
        val DEFAULT_ALLOWED_HOSTS: Set<String> = setOf(
            "generativelanguage.googleapis.com",
            "api.frankfurter.dev",
            "open.er-api.com",
            "api.gold-api.com",
            "xaus.com",
            "cdn.jsdelivr.net",
            "query1.finance.yahoo.com",
            "query2.finance.yahoo.com",
            "www.tcmb.gov.tr",
        )
    }
}

/**
 * Caps HTTP response payloads to protect against OOM / memory-exhaustion responses.
 */
class ResponseSizeLimitInterceptor(
    private val maxBytes: Long = DEFAULT_MAX_RESPONSE_BYTES,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        val body = response.body ?: return response
        val declaredLength = body.contentLength()
        if (declaredLength > maxBytes) {
            body.close()
            throw IOException("Sunucu yanıtı güvenlik boyut sınırını aşıyor (maks ${maxBytes / (1024 * 1024)} MB).")
        }
        val limitedBody = BoundedResponseBody(body, maxBytes)
        return response.newBuilder().body(limitedBody).build()
    }

    private class BoundedResponseBody(
        private val delegate: ResponseBody,
        private val maxBytes: Long,
    ) : ResponseBody() {
        private val boundedSource: BufferedSource by lazy {
            val countingSource = object : ForwardingSource(delegate.source()) {
                private var totalRead = 0L

                override fun read(sink: Buffer, byteCount: Long): Long {
                    val read = super.read(sink, byteCount)
                    if (read > 0L) {
                        totalRead += read
                        if (totalRead > maxBytes) {
                            throw IOException("Sunucu yanıtı güvenlik boyut sınırını aştı.")
                        }
                    }
                    return read
                }
            }
            countingSource.buffer()
        }

        override fun contentType(): MediaType? = delegate.contentType()
        override fun contentLength(): Long = delegate.contentLength()
        override fun source(): BufferedSource = boundedSource
    }

    companion object {
        const val DEFAULT_MAX_RESPONSE_BYTES: Long = 2L * 1024L * 1024L // 2 MB
    }
}
