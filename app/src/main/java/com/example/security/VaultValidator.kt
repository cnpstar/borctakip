package com.example.security

import com.example.data.model.DecryptedVaultItem
import com.example.data.model.VaultCategory
import java.math.BigInteger
import java.util.Locale

data class IbanValidationResult(
    val normalized: String,
    val formatted: String,
    val isTurkishIban: Boolean,
    val isValid: Boolean,
    val warningMessageTr: String? = null,
)

object VaultValidator {

    const val SECURITY_BANNER_TR: String =
        "Bu kasa yalnızca IBAN, müşteri numarası, poliçe ve abone/tesisat numaraları içindir. Banka giriş şifresi, kart PIN'i veya CVV kesinlikle girmeyiniz."

    private val FORBIDDEN_EXACT_WORDS = setOf(
        "sifre",
        "sifrem",
        "sifresi",
        "parola",
        "parolam",
        "parolasi",
        "password",
        "passcode",
        "pin",
        "pinkod",
        "pinkodu",
        "cvv",
        "cvc",
        "cvv2",
        "cvc2",
    )

    private val FORBIDDEN_PHRASES = listOf(
        "guvenlik kodu",
        "kart sifresi",
        "mobil sifre",
        "internet bankaciligi sifresi",
        "giris sifresi",
        "pin kodu",
        "kart pin",
        "security code",
    )

    private val NON_ALNUM_REGEX = Regex("[^A-Za-z0-9]")
    private val TOKEN_SPLIT_REGEX = Regex("[^a-z0-9]+")
    private val MOD_97 = BigInteger.valueOf(97L)

    /**
     * Checks title/notes/labels for credential-like keywords ("şifre", "parola", "pin", "cvv", "cvc", etc.).
     * Uses normalized Turkish token boundaries so ordinary names like "Pınar" do not false-positive.
     */
    fun detectForbiddenSecretKeywords(vararg inputs: String): String? {
        val combinedNormalized = inputs
            .filter { it.isNotBlank() }
            .joinToString(" ") { normalizeTurkish(it) }
        if (combinedNormalized.isBlank()) return null

        val matchedPhrase = FORBIDDEN_PHRASES.firstOrNull { combinedNormalized.contains(it) }
        if (matchedPhrase != null) {
            return "Güvenlik uyarısı: \"$matchedPhrase\" ifadesi algılandı. Bu kasa banka şifresi, PIN veya CVV saklamak için tasarlanmamıştır."
        }

        val tokens = TOKEN_SPLIT_REGEX.split(combinedNormalized).filter { it.isNotBlank() }
        val matchedWord = tokens.firstOrNull { token ->
            token in FORBIDDEN_EXACT_WORDS ||
                token.startsWith("sifre") ||
                token.startsWith("parola")
        }
        if (matchedWord != null) {
            return "Güvenlik uyarısı: Şifre/PIN/CVV benzeri bir ifade algılandı. Lütfen yalnızca IBAN, müşteri no, poliçe veya abone numarası kaydedin."
        }
        return null
    }

    /**
     * Formats an IBAN cleanly into 4-character groups ("TRXX XXXX XXXX XXXX XXXX XXXX XX").
     */
    fun formatIban(raw: String): String {
        val clean = NON_ALNUM_REGEX.replace(raw.uppercase(Locale.US), "")
        if (clean.isEmpty()) return ""
        return clean.chunked(4).joinToString(" ")
    }

    /**
     * Validates TR IBAN strictly (26 chars, starts with TR, digits after TR, ISO 7064 Mod-97 == 1).
     * Foreign IBANs are allowed with soft Mod-97 check when >= 15 chars, never hard-blocked.
     */
    fun validateIban(raw: String): IbanValidationResult {
        val clean = NON_ALNUM_REGEX.replace(raw.uppercase(Locale.US), "")
        val formatted = formatIban(clean)
        if (clean.isEmpty()) {
            return IbanValidationResult(
                normalized = "",
                formatted = "",
                isTurkishIban = false,
                isValid = false,
                warningMessageTr = "IBAN numarası boş olamaz.",
            )
        }

        val isTr = clean.startsWith("TR")
        if (isTr) {
            if (clean.length != 26) {
                return IbanValidationResult(
                    normalized = clean,
                    formatted = formatted,
                    isTurkishIban = true,
                    isValid = false,
                    warningMessageTr = "TR IBAN tam 26 karakter olmalıdır (şu an ${clean.length} karakter).",
                )
            }
            val bodyDigitsOnly = clean.substring(2).all { it.isDigit() }
            if (!bodyDigitsOnly) {
                return IbanValidationResult(
                    normalized = clean,
                    formatted = formatted,
                    isTurkishIban = true,
                    isValid = false,
                    warningMessageTr = "TR IBAN 'TR' sonrası yalnızca rakamlardan oluşmalıdır.",
                )
            }
            val modOk = verifyIso7064Mod97(clean)
            return IbanValidationResult(
                normalized = clean,
                formatted = formatted,
                isTurkishIban = true,
                isValid = modOk,
                warningMessageTr = if (modOk) {
                    null
                } else {
                    "TR IBAN doğrulama rakamı (Mod-97) uyuşmuyor. Rakamları kontrol ediniz."
                },
            )
        }

        // Foreign / international IBAN: never block, run soft Mod-97 check if formatted like an IBAN
        val looksLikeForeignIban = clean.length in 15..34 &&
            clean[0].isLetter() && clean[1].isLetter() &&
            clean[2].isDigit() && clean[3].isDigit()
        if (looksLikeForeignIban) {
            val modOk = verifyIso7064Mod97(clean)
            return IbanValidationResult(
                normalized = clean,
                formatted = formatted,
                isTurkishIban = false,
                isValid = modOk,
                warningMessageTr = if (modOk) {
                    null
                } else {
                    "Yabancı IBAN Mod-97 kontrolü uyuşmuyor (yine de kaydedebilirsiniz)."
                },
            )
        }

        return IbanValidationResult(
            normalized = clean,
            formatted = formatted,
            isTurkishIban = false,
            isValid = false,
            warningMessageTr = "Geçersiz IBAN biçimi. IBAN 2 harf ülke kodu ve 2 kontrol rakamı ile başlamalı, en az 15 karakter olmalıdır.",
        )
    }

    /**
     * ISO 7064 Mod 97-10 IBAN checksum: move first 4 chars to end, convert A=10..Z=35, mod 97 == 1.
     */
    fun verifyIso7064Mod97(cleanUpperAlnum: String): Boolean {
        if (cleanUpperAlnum.length < 5) return false
        val checkDigits = cleanUpperAlnum.substring(2, 4)
        if (checkDigits == "00" || checkDigits == "01" || checkDigits == "99") return false
        val rearranged = cleanUpperAlnum.substring(4) + cleanUpperAlnum.substring(0, 4)
        val expanded = StringBuilder(rearranged.length * 2)
        for (ch in rearranged) {
            when {
                ch in '0'..'9' -> expanded.append(ch)
                ch in 'A'..'Z' -> expanded.append((ch - 'A' + 10).toString())
                else -> return false
            }
        }
        return runCatching {
            BigInteger(expanded.toString()).mod(MOD_97) == BigInteger.ONE
        }.getOrDefault(false)
    }

    /**
     * Produces a safe, non-sensitive masked preview stored alongside ciphertext for list display
     * without decrypting anything in memory until explicitly viewed or copied.
     */
    fun buildMaskedPreview(
        category: VaultCategory,
        rawPrimaryValue: String,
    ): String {
        val trimmed = rawPrimaryValue.trim()
        if (trimmed.isEmpty()) return "••••"
        val clean = NON_ALNUM_REGEX.replace(trimmed.uppercase(Locale.US), "")
        if (category == VaultCategory.IBAN_BANK && clean.length >= 10 && clean[0].isLetter() && clean[1].isLetter()) {
            val country = clean.substring(0, 2)
            val tail = clean.takeLast(4)
            return "$country•• •••• •••• $tail"
        }
        if (clean.length <= 4) {
            return "••••"
        }
        if (clean.length in 5..6) {
            return "•••• ${clean.takeLast(2)}"
        }
        val tail = clean.takeLast(4)
        return "•••• •••• $tail"
    }

    /**
     * Builds a clean, structured share message for IBAN or financial references.
     */
    fun buildShareText(item: DecryptedVaultItem): String = buildString {
        if (item.category == VaultCategory.IBAN_BANK) {
            if (item.secondaryValue.isNotBlank()) {
                appendLine("Hesap Sahibi / Bilgi: ${item.secondaryValue}")
            }
            if (item.institution.isNotBlank()) {
                appendLine("Banka: ${item.institution}")
            }
            val formattedIban = formatIban(item.primaryValue).ifBlank { item.primaryValue }
            append("IBAN: $formattedIban")
        } else {
            appendLine(item.title)
            if (item.institution.isNotBlank()) {
                appendLine("Kurum: ${item.institution}")
            }
            append("${item.category.primaryLabelTr}: ${item.primaryValue}")
            if (item.secondaryValue.isNotBlank()) {
                appendLine()
                append("${item.category.secondaryLabelTr}: ${item.secondaryValue}")
            }
        }
    }.trim()

    private fun normalizeTurkish(raw: String): String = raw
        .lowercase(Locale.forLanguageTag("tr-TR"))
        .replace('ı', 'i')
        .replace('İ', 'i')
        .replace('ğ', 'g')
        .replace('ü', 'u')
        .replace('ş', 's')
        .replace('ö', 'o')
        .replace('ç', 'c')
}
