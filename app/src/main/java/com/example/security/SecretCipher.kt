package com.example.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

sealed interface SecretDecryptResult {
    data class Success(
        val plainText: String,
        val needsMigration: Boolean = false,
    ) : SecretDecryptResult

    data object Empty : SecretDecryptResult

    data object Corrupted : SecretDecryptResult
}

interface SecretKeyProvider {
    fun getOrCreateKey(): SecretKey
    fun resetKey()
}

interface Base64Codec {
    fun encode(bytes: ByteArray): String
    fun decode(value: String): ByteArray
}

object AndroidBase64Codec : Base64Codec {
    override fun encode(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)
    override fun decode(value: String): ByteArray = Base64.decode(value, Base64.NO_WRAP)
}

class AndroidKeyStoreKeyProvider(
    private val keyAlias: String = DEFAULT_KEY_ALIAS,
) : SecretKeyProvider {

    override fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing
        return generateKey()
    }

    override fun resetKey() {
        runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(keyAlias)) {
                keyStore.deleteEntry(keyAlias)
            }
        }
    }

    private fun generateKey(): SecretKey {
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val DEFAULT_KEY_ALIAS = "vadeplan_gemini_api_key_v1"
    }
}

class SecretCipher(
    private val keyProvider: SecretKeyProvider = AndroidKeyStoreKeyProvider(),
    private val base64: Base64Codec = AndroidBase64Codec,
) {
    fun encrypt(plainText: String): String {
        val clean = plainText.trim()
        if (clean.isEmpty()) return ""
        return try {
            encryptInternal(clean)
        } catch (_: GeneralSecurityException) {
            keyProvider.resetKey()
            encryptInternal(clean)
        }
    }

    private fun encryptInternal(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keyProvider.getOrCreateKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val payload = ByteArray(iv.size + encrypted.size)
        System.arraycopy(iv, 0, payload, 0, iv.size)
        System.arraycopy(encrypted, 0, payload, iv.size, encrypted.size)
        return ENCRYPTED_PREFIX + base64.encode(payload)
    }

    fun decrypt(storedValue: String?): SecretDecryptResult {
        val raw = storedValue?.trim().orEmpty()
        if (raw.isEmpty()) return SecretDecryptResult.Empty

        if (!raw.startsWith(ENCRYPTED_PREFIX)) {
            return SecretDecryptResult.Success(plainText = raw, needsMigration = true)
        }

        val encoded = raw.removePrefix(ENCRYPTED_PREFIX)
        return try {
            val payload = base64.decode(encoded)
            if (payload.size <= GCM_IV_LENGTH_BYTES) {
                return SecretDecryptResult.Corrupted
            }
            val iv = payload.copyOfRange(0, GCM_IV_LENGTH_BYTES)
            val cipherBytes = payload.copyOfRange(GCM_IV_LENGTH_BYTES, payload.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                keyProvider.getOrCreateKey(),
                GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv),
            )
            val plainBytes = cipher.doFinal(cipherBytes)
            val plain = String(plainBytes, Charsets.UTF_8).trim()
            if (plain.isEmpty()) {
                SecretDecryptResult.Empty
            } else {
                SecretDecryptResult.Success(plainText = plain, needsMigration = false)
            }
        } catch (_: AEADBadTagException) {
            keyProvider.resetKey()
            SecretDecryptResult.Corrupted
        } catch (_: GeneralSecurityException) {
            keyProvider.resetKey()
            SecretDecryptResult.Corrupted
        } catch (_: IllegalArgumentException) {
            SecretDecryptResult.Corrupted
        } catch (_: Exception) {
            SecretDecryptResult.Corrupted
        }
    }

    fun resetVaultKey() {
        keyProvider.resetKey()
    }

    companion object {
        const val ENCRYPTED_PREFIX = "enc_v1:"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH_BYTES = 12
        private const val GCM_TAG_LENGTH_BITS = 128
    }
}

typealias CryptoVault = SecretCipher
