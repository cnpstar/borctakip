package com.example.security

import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.pow

/**
 * Pure Kotlin/JVM RFC 6238 TOTP generator (HMAC-SHA1, 30s step, 6 digits).
 * Matches VadePlan's web backend verifier identically.
 */
object TotpGenerator {
    private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    private const val HMAC_ALGORITHM = "HmacSHA1"
    private val secureRandom = SecureRandom()

    fun base32Encode(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val out = StringBuilder((bytes.size * 8 + 4) / 5)
        var buffer = 0
        var bitsLeft = 0
        for (b in bytes) {
            buffer = (buffer shl 8) or (b.toInt() and 0xFF)
            bitsLeft += 8
            while (bitsLeft >= 5) {
                val index = (buffer shr (bitsLeft - 5)) and 0x1F
                out.append(BASE32_ALPHABET[index])
                bitsLeft -= 5
            }
        }
        if (bitsLeft > 0) {
            val index = (buffer shl (5 - bitsLeft)) and 0x1F
            out.append(BASE32_ALPHABET[index])
        }
        return out.toString()
    }

    fun base32Decode(encoded: String): ByteArray {
        val clean = encoded
            .uppercase()
            .replace("=", "")
            .replace("\\s+".toRegex(), "")
        if (clean.isEmpty()) return ByteArray(0)

        val out = ByteArray((clean.length * 5) / 8)
        var buffer = 0
        var bitsLeft = 0
        var pos = 0

        for (ch in clean) {
            val value = BASE32_ALPHABET.indexOf(ch)
            require(value >= 0) { "Geçersiz Base32 karakteri: $ch" }
            buffer = (buffer shl 5) or value
            bitsLeft += 5
            if (bitsLeft >= 8) {
                out[pos++] = ((buffer shr (bitsLeft - 8)) and 0xFF).toByte()
                bitsLeft -= 8
            }
        }
        return if (pos == out.size) out else out.copyOf(pos)
    }

    fun generateSecretBase32(byteCount: Int = 20): String {
        require(byteCount in 10..64) { "Secret byteCount must be in 10..64" }
        val bytes = ByteArray(byteCount)
        secureRandom.nextBytes(bytes)
        return base32Encode(bytes)
    }

    fun generateCode(
        secretBase32: String,
        epochMillis: Long = System.currentTimeMillis(),
        periodSeconds: Int = 30,
        digits: Int = 6,
    ): String {
        require(periodSeconds > 0) { "periodSeconds must be positive" }
        require(digits in 6..8) { "digits must be in 6..8" }

        val keyBytes = base32Decode(secretBase32)
        require(keyBytes.isNotEmpty()) { "TOTP secret boş olamaz" }

        val epochSeconds = Math.floorDiv(epochMillis, 1000L)
        val counter = Math.floorDiv(epochSeconds, periodSeconds.toLong())
        val counterBytes = ByteBuffer.allocate(8).putLong(counter).array()

        val mac = Mac.getInstance(HMAC_ALGORITHM)
        mac.init(SecretKeySpec(keyBytes, HMAC_ALGORITHM))
        val hmac = mac.doFinal(counterBytes)

        val offset = hmac.last().toInt() and 0x0F
        val binary = ((hmac[offset].toInt() and 0x7F) shl 24) or
            ((hmac[offset + 1].toInt() and 0xFF) shl 16) or
            ((hmac[offset + 2].toInt() and 0xFF) shl 8) or
            (hmac[offset + 3].toInt() and 0xFF)

        val modulus = 10.0.pow(digits.toDouble()).toInt()
        val otp = binary % modulus
        return otp.toString().padStart(digits, '0')
    }

    fun remainingSeconds(
        epochMillis: Long = System.currentTimeMillis(),
        periodSeconds: Int = 30,
    ): Int {
        require(periodSeconds > 0) { "periodSeconds must be positive" }
        val epochSeconds = Math.floorDiv(epochMillis, 1000L)
        val elapsed = Math.floorMod(epochSeconds, periodSeconds.toLong()).toInt()
        return periodSeconds - elapsed
    }

    fun formatCodeSpaced(code: String): String {
        val digitsOnly = code.filter { it.isDigit() }
        return if (digitsOnly.length == 6) {
            "${digitsOnly.substring(0, 3)} ${digitsOnly.substring(3, 6)}"
        } else {
            digitsOnly
        }
    }
}
