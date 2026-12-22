package com.example.security

import org.json.JSONObject
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.Arrays
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

enum class PasswordStrength(val labelTr: String, val score: Int, val progress: Float) {
    TOO_SHORT("Çok Kısa (En az 8 karakter)", 0, 0.15f),
    WEAK("Zayıf", 1, 0.35f),
    FAIR("Orta", 2, 0.60f),
    STRONG("Güçlü", 3, 0.85f),
    VERY_STRONG("Çok Güçlü", 4, 1.0f),
}

object EncryptedBackupManager {
    const val ENVELOPE_FORMAT = "VADEPLAN_ENCRYPTED_BACKUP"
    const val ENVELOPE_VERSION = 1
    const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
    const val KDF_ITERATIONS = 310_000
    const val MIN_KDF_ITERATIONS = 100_000
    const val MAX_KDF_ITERATIONS = 1_000_000
    const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
    const val MIN_PASSWORD_LENGTH = 8
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128

    fun evaluatePasswordStrength(password: String): PasswordStrength {
        if (password.length < MIN_PASSWORD_LENGTH) return PasswordStrength.TOO_SHORT
        var variety = 0
        if (password.any { it.isLowerCase() }) variety++
        if (password.any { it.isUpperCase() }) variety++
        if (password.any { it.isDigit() }) variety++
        if (password.any { !it.isLetterOrDigit() }) variety++
        val lengthBonus = if (password.length >= 12) 1 else 0
        val total = variety + lengthBonus
        return when {
            total <= 1 -> PasswordStrength.WEAK
            total == 2 -> PasswordStrength.FAIR
            total == 3 -> PasswordStrength.STRONG
            else -> PasswordStrength.VERY_STRONG
        }
    }

    fun isEncryptedBackup(rawText: String): Boolean = isEncryptedBackupEnvelope(rawText)

    fun encrypt(
        plainJson: String,
        passwordChars: CharArray,
        base64: Base64Codec = AndroidBase64Codec,
        iterations: Int = KDF_ITERATIONS,
    ): Result<String> = encryptJsonPayload(plainJson, passwordChars, base64, iterations)

    fun decrypt(
        envelopeText: String,
        passwordChars: CharArray,
        base64: Base64Codec = AndroidBase64Codec,
    ): Result<String> = decryptEnvelopeToJson(envelopeText, passwordChars, base64)

    fun isEncryptedBackupEnvelope(rawText: String): Boolean {
        val trimmed = rawText.trimStart()
        if (!trimmed.startsWith("{")) return false
        return runCatching {
            val obj = JSONObject(trimmed)
            obj.optString("format") == ENVELOPE_FORMAT
        }.getOrDefault(false)
    }

    fun encryptJsonPayload(
        plainJson: String,
        passwordChars: CharArray,
        base64: Base64Codec = AndroidBase64Codec,
        iterations: Int = KDF_ITERATIONS,
    ): Result<String> {
        if (passwordChars.size < MIN_PASSWORD_LENGTH) {
            return Result.failure(
                IllegalArgumentException("Yedekleme parolası en az $MIN_PASSWORD_LENGTH karakter olmalıdır."),
            )
        }
        val safeIterations = iterations.coerceIn(MIN_KDF_ITERATIONS, MAX_KDF_ITERATIONS)
        val workingPassword = passwordChars.copyOf()
        val salt = ByteArray(SALT_BYTES)
        val iv = ByteArray(IV_BYTES)
        var keyBytes: ByteArray? = null

        return try {
            val rng = SecureRandom()
            rng.nextBytes(salt)
            rng.nextBytes(iv)

            keyBytes = deriveAesKeyBytes(workingPassword, salt, safeIterations)
            val secretKey = SecretKeySpec(keyBytes, "AES")
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))

            val aad = buildAad(ENVELOPE_VERSION, safeIterations, salt)
            cipher.updateAAD(aad)
            val cipherBytes = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))

            val envelope = JSONObject().apply {
                put("format", ENVELOPE_FORMAT)
                put("version", ENVELOPE_VERSION)
                put("kdf", KDF_ALGORITHM)
                put("iterations", safeIterations)
                put("salt", base64.encode(salt))
                put("cipher", CIPHER_TRANSFORMATION)
                put("iv", base64.encode(iv))
                put("ciphertext", base64.encode(cipherBytes))
            }
            Result.success(envelope.toString(2))
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException("Şifreli yedek oluşturulurken hata oluştu: ${e.message ?: "Bilinmeyen hata"}"),
            )
        } finally {
            Arrays.fill(workingPassword, '\u0000')
            keyBytes?.let { Arrays.fill(it, 0) }
        }
    }

    fun decryptEnvelopeToJson(
        envelopeText: String,
        passwordChars: CharArray,
        base64: Base64Codec = AndroidBase64Codec,
    ): Result<String> {
        val workingPassword = passwordChars.copyOf()
        var keyBytes: ByteArray? = null
        var plainBytes: ByteArray? = null
        return try {
            if (workingPassword.isEmpty()) {
                return Result.failure(IllegalArgumentException("Lütfen yedekleme parolasını girin."))
            }
            val root = JSONObject(envelopeText)
            if (root.optString("format") != ENVELOPE_FORMAT) {
                return Result.failure(IllegalArgumentException("Geçerli bir şifreli VadePlan (.vpbackup) dosyası değil."))
            }
            val version = root.optInt("version", -1)
            if (version != ENVELOPE_VERSION) {
                return Result.failure(IllegalArgumentException("Desteklenmeyen şifreli yedek sürümü: v$version"))
            }
            val kdf = root.optString("kdf", "")
            val cipherName = root.optString("cipher", "")
            if (kdf != KDF_ALGORITHM || cipherName != CIPHER_TRANSFORMATION) {
                return Result.failure(IllegalArgumentException("Yedek dosyasının şifreleme parametreleri geçersiz veya değiştirilmiş."))
            }
            val iterations = root.optInt("iterations", 0)
            if (iterations !in MIN_KDF_ITERATIONS..MAX_KDF_ITERATIONS) {
                return Result.failure(IllegalArgumentException("Yedek dosyasının KDF iterasyon değeri geçersiz."))
            }

            val salt = base64.decode(root.getString("salt"))
            val iv = base64.decode(root.getString("iv"))
            val cipherBytes = base64.decode(root.getString("ciphertext"))
            if (salt.size != SALT_BYTES || iv.size != IV_BYTES || cipherBytes.size <= 16) {
                return Result.failure(IllegalArgumentException("Şifreli yedek dosyası bozuk veya eksik."))
            }

            keyBytes = deriveAesKeyBytes(workingPassword, salt, iterations)
            val secretKey = SecretKeySpec(keyBytes, "AES")
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))

            val aad = buildAad(version, iterations, salt)
            cipher.updateAAD(aad)
            plainBytes = cipher.doFinal(cipherBytes)
            Result.success(String(plainBytes, Charsets.UTF_8))
        } catch (_: AEADBadTagException) {
            Result.failure(
                SecurityException("Parola yanlış veya yedek dosyası bozulmuş/değiştirilmiş. Veritabanına hiçbir değişiklik yapılmadı."),
            )
        } catch (_: GeneralSecurityException) {
            Result.failure(
                SecurityException("Şifre çözme doğrulanamadı. Parolanızı ve dosyanın bütünlüğünü kontrol edin."),
            )
        } catch (_: IllegalArgumentException) {
            Result.failure(
                IllegalArgumentException("Şifreli yedek dosyası okunamadı veya geçersiz biçimde."),
            )
        } catch (e: Exception) {
            Result.failure(
                IllegalArgumentException(e.message ?: "Şifreli yedek çözülemedi."),
            )
        } finally {
            Arrays.fill(workingPassword, '\u0000')
            keyBytes?.let { Arrays.fill(it, 0) }
            plainBytes?.let { Arrays.fill(it, 0.toByte()) }
        }
    }

    private fun deriveAesKeyBytes(
        password: CharArray,
        salt: ByteArray,
        iterations: Int,
    ): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(KDF_ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun buildAad(version: Int, iterations: Int, salt: ByteArray): ByteArray {
        val header = "$ENVELOPE_FORMAT|v$version|$KDF_ALGORITHM|$iterations|$CIPHER_TRANSFORMATION".toByteArray(Charsets.UTF_8)
        return header + salt
    }
}
