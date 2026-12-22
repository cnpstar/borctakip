package com.example.security

import android.app.KeyguardManager
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Debug
import android.os.PersistableBundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.atomic.AtomicReference

enum class PostureStatus {
    PASS,
    RECOMMENDED,
    WARNING,
}

data class SecurityPostureCheck(
    val id: String,
    val titleTr: String,
    val detailTr: String,
    val status: PostureStatus,
    val points: Int,
    val maxPoints: Int,
) {
    val passed: Boolean get() = status == PostureStatus.PASS
}

data class SecurityPostureReport(
    val score: Int,
    val gradeLabelTr: String,
    val checks: List<SecurityPostureCheck>,
    val hasDeviceIntegrityWarning: Boolean,
    val integrityDetailTr: String?,
) {
    val passedCount: Int get() = checks.count { it.passed }
    val totalCount: Int get() = checks.size
    val levelLabelTr: String get() = gradeLabelTr
    val isRootOrDebugWarning: Boolean get() = hasDeviceIntegrityWarning
    val environmentNoteTr: String get() = integrityDetailTr.orEmpty()
}

object SecurityPostureAuditor {

    private val SU_BINARY_PATHS = listOf(
        "/system/app/Superuser.apk",
        "/sbin/su",
        "/system/bin/su",
        "/system/xbin/su",
        "/data/local/xbin/su",
        "/data/local/bin/su",
        "/system/sd/xbin/su",
        "/system/bin/failsafe/su",
        "/data/local/su",
        "/su/bin/su",
    )

    fun audit(
        context: Context,
        biometricLockEnabled: Boolean,
        screenshotProtectionEnabled: Boolean,
        privacyModeEnabled: Boolean,
        lastBackupTimestampMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
    ): SecurityPostureReport {
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isDeviceSecure = runCatching { keyguard?.isDeviceSecure == true }.getOrDefault(false)
        val integrityFindings = detectDeviceIntegritySignals()
        val hasIntegrityWarning = integrityFindings.isNotEmpty()

        val daysSinceBackup = if (lastBackupTimestampMillis > 0L && nowMillis >= lastBackupTimestampMillis) {
            ((nowMillis - lastBackupTimestampMillis) / 86_400_000L).toInt()
        } else {
            -1
        }
        val backupRecent = daysSinceBackup in 0..30

        val effectiveScreenshotProtection = screenshotProtectionEnabled || biometricLockEnabled || privacyModeEnabled

        val checks = listOf(
            SecurityPostureCheck(
                id = "device_screen_lock",
                titleTr = "Cihaz Ekran Kilidi",
                detailTr = if (isDeviceSecure) {
                    "PIN, desen veya biyometrik cihaz kilidi aktif."
                } else {
                    "Cihaz ekran kilidi kapalı; Android ayarlarından ekran kilidi tanımlamanız önerilir."
                },
                status = if (isDeviceSecure) PostureStatus.PASS else PostureStatus.WARNING,
                points = if (isDeviceSecure) 25 else 0,
                maxPoints = 25,
            ),
            SecurityPostureCheck(
                id = "app_biometric_lock",
                titleTr = "VadePlan Biyometrik Kilit",
                detailTr = if (biometricLockEnabled) {
                    "Uygulama açılışında kimlik doğrulama zorunlu."
                } else {
                    "Finansal verilerinizi korumak için uygulama içi biyometrik kilidi açın."
                },
                status = if (biometricLockEnabled) PostureStatus.PASS else PostureStatus.RECOMMENDED,
                points = if (biometricLockEnabled) 25 else 0,
                maxPoints = 25,
            ),
            SecurityPostureCheck(
                id = "screenshot_shield",
                titleTr = "Ekran Görüntüsü & Recents Koruması",
                detailTr = if (effectiveScreenshotProtection) {
                    "FLAG_SECURE ve arka plan gizlilik perdesi aktif."
                } else {
                    "Ekran görüntüsü ve son uygulamalar önizleme korumasını açmanız önerilir."
                },
                status = if (effectiveScreenshotProtection) PostureStatus.PASS else PostureStatus.RECOMMENDED,
                points = if (effectiveScreenshotProtection) 20 else 0,
                maxPoints = 20,
            ),
            SecurityPostureCheck(
                id = "device_integrity",
                titleTr = "Cihaz Bütünlük Denetimi",
                detailTr = if (!hasIntegrityWarning) {
                    "Root ikilisi, test-keys veya hata ayıklayıcı tespit edilmedi."
                } else {
                    "Güvenilmeyen / Rootlu veya Hata Ayıklama Ortamı Algılandı (${integrityFindings.joinToString(", ")})."
                },
                status = if (!hasIntegrityWarning) PostureStatus.PASS else PostureStatus.WARNING,
                points = if (!hasIntegrityWarning) 15 else 0,
                maxPoints = 15,
            ),
            SecurityPostureCheck(
                id = "encrypted_backup",
                titleTr = "Şifreli Yedekleme Durumu",
                detailTr = when {
                    daysSinceBackup == 0 -> "Bugün yedek alındı. Parolalı .vpbackup önerilir."
                    backupRecent -> "Son yedekleme $daysSinceBackup gün önce alındı."
                    daysSinceBackup > 30 -> "Son yedekleme $daysSinceBackup gün önce; güncel şifreli .vpbackup almanız önerilir."
                    else -> "Henüz yedek alınmadı. Verilerinizi parolalı .vpbackup ile yedekleyin."
                },
                status = if (backupRecent) PostureStatus.PASS else PostureStatus.RECOMMENDED,
                points = if (backupRecent) 15 else 0,
                maxPoints = 15,
            ),
        )

        val score = checks.sumOf { it.points }.coerceIn(0, 100)
        val grade = when {
            hasIntegrityWarning -> "Dikkat — Ortam Uyarısı"
            score >= 85 -> "Banka Seviyesi"
            score >= 65 -> "Güçlü"
            score >= 40 -> "Orta"
            else -> "Geliştirilebilir"
        }

        return SecurityPostureReport(
            score = score,
            gradeLabelTr = grade,
            checks = checks,
            hasDeviceIntegrityWarning = hasIntegrityWarning,
            integrityDetailTr = if (hasIntegrityWarning) {
                "Güvenilmeyen / Rootlu veya Hata Ayıklama Ortamı Algılandı (${integrityFindings.joinToString(", ")})."
            } else {
                null
            },
        )
    }

    private fun detectDeviceIntegritySignals(): List<String> {
        val signals = mutableListOf<String>()
        val hasSu = runCatching { SU_BINARY_PATHS.any { File(it).exists() } }.getOrDefault(false)
        if (hasSu) signals.add("su ikilisi")

        val buildTags = Build.TAGS.orEmpty()
        if (buildTags.contains("test-keys", ignoreCase = true)) {
            signals.add("test-keys")
        }

        val debuggerAttached = runCatching {
            Debug.isDebuggerConnected() || Debug.waitingForDebugger()
        }.getOrDefault(false)
        if (debuggerAttached) {
            signals.add("aktif debugger")
        }
        return signals
    }
}

object ClipboardHelper {

    const val DEFAULT_SENSITIVE_CLEAR_MS: Long = 30_000L

    private val pendingClearJob = AtomicReference<Job?>(null)

    fun copySensitiveText(
        context: Context,
        label: String,
        text: String,
    ): Boolean {
        return runCatching {
            val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return false
            val clip = ClipData.newPlainText(label, text)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                clip.description.extras = PersistableBundle().apply {
                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
            }
            manager.setPrimaryClip(clip)
            true
        }.getOrDefault(false)
    }

    /**
     * Copies sensitive financial text (IBAN, vault secret, policy number) with Android 13+
     * `EXTRA_IS_SENSITIVE` masking and schedules an automatic purge after [clearAfterMs].
     * Only clears the clipboard if the active clipboard text still matches [text].
     */
    fun copySensitiveTextWithAutoClear(
        context: Context,
        scope: CoroutineScope,
        label: String,
        text: String,
        clearAfterMs: Long = DEFAULT_SENSITIVE_CLEAR_MS,
    ): Boolean {
        val copied = copySensitiveText(context, label, text)
        if (!copied) return false
        val appContext = context.applicationContext
        val newJob = scope.launch {
            delay(clearAfterMs.coerceAtLeast(1_000L))
            clearIfMatches(appContext, text)
        }
        pendingClearJob.getAndSet(newJob)?.cancel()
        return true
    }

    fun clearIfMatches(context: Context, expectedText: String): Boolean {
        return runCatching {
            val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return false
            val currentClip = manager.primaryClip ?: return false
            if (currentClip.itemCount == 0) return false
            val currentText = currentClip.getItemAt(0)?.coerceToText(context)?.toString()
            if (currentText != expectedText) return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                manager.clearPrimaryClip()
            } else {
                manager.setPrimaryClip(ClipData.newPlainText("", ""))
            }
            true
        }.getOrDefault(false)
    }
}
