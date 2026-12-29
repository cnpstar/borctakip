package com.example.data.network

object CloudSyncConfig {
    const val BASE_URL = "https://vadeplan-web-83295143232.europe-west2.run.app"

    fun normalizeBaseUrl(raw: String?): String {
        val candidate = raw?.trim().orEmpty().trimEnd('/')
        return if (candidate.startsWith("https://", ignoreCase = true)) {
            candidate
        } else {
            BASE_URL.trimEnd('/')
        }
    }

    fun webUrlForApp(appCode: String, baseUrlOverride: String? = null): String {
        val base = normalizeBaseUrl(baseUrlOverride)
        val cleanCode = appCode.trim().uppercase()
        return "$base/v/$cleanCode"
    }

    fun isAllowedSyncHost(host: String, configuredBaseUrl: String = BASE_URL): Boolean {
        val normalizedHost = host.trim().lowercase()
        if (normalizedHost.isBlank()) return false
        if (normalizedHost.endsWith(".run.app") || normalizedHost.endsWith(".cloud.run")) {
            return true
        }
        val configuredHost = runCatching {
            java.net.URI(normalizeBaseUrl(configuredBaseUrl)).host?.lowercase().orEmpty()
        }.getOrDefault("")
        return configuredHost.isNotBlank() && normalizedHost == configuredHost
    }
}
