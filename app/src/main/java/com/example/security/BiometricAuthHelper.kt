package com.example.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.data.model.BiometricRelockTimeout
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Pure-Kotlin controller for biometric re-lock timeout and progressive brute-force cooldown.
 * Uses monotonic elapsedRealtime timestamps so clock adjustments cannot bypass lockouts.
 */
class BiometricLockController {
    var failedAttempts: Int = 0
        private set
    var lockoutUntilElapsedMs: Long = 0L
        private set
    var lastBackgroundElapsedMs: Long? = null
        private set

    fun onAppBackgrounded(nowElapsedMs: Long) {
        if (lastBackgroundElapsedMs == null) {
            lastBackgroundElapsedMs = nowElapsedMs
        }
    }

    fun shouldRelockOnResume(
        nowElapsedMs: Long,
        timeout: BiometricRelockTimeout,
        biometricLockEnabled: Boolean,
    ): Boolean {
        val bgAt = lastBackgroundElapsedMs
        lastBackgroundElapsedMs = null
        if (!biometricLockEnabled || bgAt == null) return false
        if (timeout == BiometricRelockTimeout.IMMEDIATE) return true
        val elapsed = (nowElapsedMs - bgAt).coerceAtLeast(0L)
        return elapsed >= timeout.timeoutMillis
    }

    fun clearBackgroundMark() {
        lastBackgroundElapsedMs = null
    }

    fun remainingCooldownMillis(nowElapsedMs: Long): Long =
        (lockoutUntilElapsedMs - nowElapsedMs).coerceAtLeast(0L)

    fun isInCooldown(nowElapsedMs: Long): Boolean = remainingCooldownMillis(nowElapsedMs) > 0L

    fun recordAuthFailure(nowElapsedMs: Long): Long {
        failedAttempts++
        if (failedAttempts < MAX_FREE_ATTEMPTS) return 0L
        val over = failedAttempts - MAX_FREE_ATTEMPTS
        val cooldownMs = when (over) {
            0 -> 30_000L
            1 -> 60_000L
            else -> 120_000L
        }
        lockoutUntilElapsedMs = nowElapsedMs + cooldownMs
        return cooldownMs
    }

    fun recordAuthSuccess() {
        failedAttempts = 0
        lockoutUntilElapsedMs = 0L
        lastBackgroundElapsedMs = null
    }

    fun restoreState(attempts: Int, lockoutUntil: Long, bgAt: Long?) {
        failedAttempts = attempts.coerceAtLeast(0)
        lockoutUntilElapsedMs = lockoutUntil.coerceAtLeast(0L)
        lastBackgroundElapsedMs = bgAt
    }

    companion object {
        const val MAX_FREE_ATTEMPTS = 5
    }
}

object BiometricAuthHelper {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val BIOMETRIC_KEY_ALIAS = "vadeplan_biometric_crypto_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    private const val FALLBACK_AUTHENTICATORS =
        BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL

    private const val STRONG_BIOMETRIC_AUTHENTICATOR =
        BiometricManager.Authenticators.BIOMETRIC_STRONG

    fun canAuthenticate(context: Context): Boolean {
        val manager = BiometricManager.from(context)
        return manager.canAuthenticate(FALLBACK_AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS ||
            manager.canAuthenticate(STRONG_BIOMETRIC_AUTHENTICATOR) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun canUseStrongCryptoBiometric(context: Context): Boolean {
        val manager = BiometricManager.from(context)
        return manager.canAuthenticate(STRONG_BIOMETRIC_AUTHENTICATOR) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun resetBiometricKey() {
        runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(BIOMETRIC_KEY_ALIAS)) {
                keyStore.deleteEntry(BIOMETRIC_KEY_ALIAS)
            }
        }
    }

    private fun buildCryptoObjectOrNull(): BiometricPrompt.CryptoObject? {
        return try {
            val cipher = initBiometricCipher()
            BiometricPrompt.CryptoObject(cipher)
        } catch (_: KeyPermanentlyInvalidatedException) {
            resetBiometricKey()
            runCatching { BiometricPrompt.CryptoObject(initBiometricCipher()) }.getOrNull()
        } catch (_: Exception) {
            null
        }
    }

    private fun initBiometricCipher(): Cipher {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val secretKey = (keyStore.getKey(BIOMETRIC_KEY_ALIAS, null) as? SecretKey)
            ?: generateBiometricKey()
        return Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, secretKey)
        }
    }

    private fun generateBiometricKey(): SecretKey {
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val builder = KeyGenParameterSpec.Builder(
            BIOMETRIC_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            builder.setInvalidatedByBiometricEnrollment(true)
        }
        generator.init(builder.build())
        return generator.generateKey()
    }

    fun authenticate(
        activity: FragmentActivity,
        title: String = "VadePlan Kilidini Aç",
        subtitle: String = "Finansal verilerinize erişmek için doğrulayın",
        allowDeviceCredentialFallback: Boolean = true,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
        onAuthFailedAttempt: () -> Unit = {},
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val useStrongCrypto = canUseStrongCryptoBiometric(activity)
        val cryptoObject = if (useStrongCrypto) buildCryptoObjectOrNull() else null

        if (cryptoObject != null) {
            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    val verified = runCatching {
                        val c = result.cryptoObject?.cipher
                        if (c != null) {
                            c.doFinal("vadeplan_unlock_probe".toByteArray(Charsets.UTF_8))
                            true
                        } else {
                            false
                        }
                    }.getOrDefault(false)
                    if (verified) {
                        onSuccess()
                    } else {
                        onAuthFailedAttempt()
                        onError("Donanım kripto doğrulaması tamamlanamadı.")
                    }
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    onAuthFailedAttempt()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    if (errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON && allowDeviceCredentialFallback) {
                        authenticateWithDeviceCredentialFallback(
                            activity = activity,
                            title = title,
                            subtitle = subtitle,
                            onSuccess = onSuccess,
                            onError = onError,
                            onAuthFailedAttempt = onAuthFailedAttempt,
                        )
                    } else {
                        if (errorCode == BiometricPrompt.ERROR_LOCKOUT ||
                            errorCode == BiometricPrompt.ERROR_LOCKOUT_PERMANENT
                        ) {
                            onAuthFailedAttempt()
                        }
                        onError(errString.toString())
                    }
                }
            }

            val prompt = BiometricPrompt(activity, executor, callback)
            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setNegativeButtonText(if (allowDeviceCredentialFallback) "Cihaz PIN / Desen Kullan" else "İptal")
                .setAllowedAuthenticators(STRONG_BIOMETRIC_AUTHENTICATOR)
                .build()

            try {
                prompt.authenticate(promptInfo, cryptoObject)
                return
            } catch (_: Exception) {
                if (!allowDeviceCredentialFallback) {
                    onError("Güçlü biyometrik doğrulama kullanılamıyor.")
                    return
                }
            }
        }

        if (!allowDeviceCredentialFallback) {
            onError("Güçlü biyometrik doğrulama kullanılamıyor.")
            return
        }

        authenticateWithDeviceCredentialFallback(
            activity = activity,
            title = title,
            subtitle = subtitle,
            onSuccess = onSuccess,
            onError = onError,
            onAuthFailedAttempt = onAuthFailedAttempt,
        )
    }

    private fun authenticateWithDeviceCredentialFallback(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
        onAuthFailedAttempt: () -> Unit,
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                onAuthFailedAttempt()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                if (errorCode == BiometricPrompt.ERROR_LOCKOUT ||
                    errorCode == BiometricPrompt.ERROR_LOCKOUT_PERMANENT
                ) {
                    onAuthFailedAttempt()
                }
                onError(errString.toString())
            }
        }

        val prompt = BiometricPrompt(activity, executor, callback)
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(FALLBACK_AUTHENTICATORS)
            .build()

        prompt.authenticate(promptInfo)
    }
}
