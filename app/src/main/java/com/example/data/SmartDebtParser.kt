package com.example.data

import com.example.data.model.AnnualExpenseCategory
import com.example.data.model.DebtCategory
import com.example.data.model.IncomeCategory
import com.example.data.model.IncomeFrequency
import com.example.data.model.LedgerDirection
import com.example.data.model.PlanType
import java.util.Locale

enum class SmartEntryKind {
    DEBT,
    INCOME,
    PERSONAL_LEDGER,
    POLICY,
}

data class SmartParsedEntry(
    val kind: SmartEntryKind,
    val title: String,
    val institution: String = "",
    val amount: Double,
    val debtCategory: DebtCategory = DebtCategory.OTHER,
    val planType: PlanType = PlanType.SINGLE_DEADLINE,
    val installmentCount: Int = 1,
    val monthlyInterestRate: Double = 0.0,
    val includeKkdfBsmv: Boolean = false,
    val dueDateEpochDay: Long,
    val incomeCategory: IncomeCategory = IncomeCategory.SALARY,
    val incomeFrequency: IncomeFrequency = IncomeFrequency.ONE_TIME,
    val ledgerDirection: LedgerDirection = LedgerDirection.PAYABLE,
    val personName: String = "",
    val policyCategory: AnnualExpenseCategory = AnnualExpenseCategory.OTHER,
    val confidenceNoteTr: String = "",
)

object SmartDebtParser {
    private val trLocale = Locale.forLanguageTag("tr-TR")

    private data class BankPattern(val displayName: String, val aliasesFolded: List<String>)
    private data class SubscriptionPattern(val displayName: String, val aliasesFolded: List<String>)

    private val bankPatterns = listOf(
        BankPattern("Garanti BBVA", listOf("garanti bbva", "garanti", "bbva")),
        BankPattern("Yapı Kredi", listOf("yapi kredi", "yapikredi")),
        BankPattern("İş Bankası", listOf("is bankasi", "isbankasi", "is bank", "isbank")),
        BankPattern("Ziraat", listOf("ziraat bankasi", "ziraat bank", "ziraat")),
        BankPattern("VakıfBank", listOf("vakifbank", "vakif bankasi", "vakif bank", "vakif")),
        BankPattern("Halkbank", listOf("halkbank", "halk bankasi", "halk bank")),
        BankPattern("QNB", listOf("qnb finansbank", "finansbank", "qnb")),
        BankPattern("Enpara", listOf("enpara")),
        BankPattern("DenizBank", listOf("denizbank", "deniz bank")),
        BankPattern("Akbank", listOf("akbank")),
        BankPattern("Kuveyt Türk", listOf("kuveyt turk", "kuveytturk")),
        BankPattern("Fibabanka", listOf("fibabanka", "fiba banka", "fiba")),
        BankPattern("Papara", listOf("papara")),
        BankPattern("TEB", listOf("teb")),
        BankPattern("ING", listOf("ing bank", "ing")),
    )

    private val subscriptionPatterns = listOf(
        SubscriptionPattern("Netflix", listOf("netflix")),
        SubscriptionPattern("Spotify", listOf("spotify")),
        SubscriptionPattern("YouTube Premium", listOf("youtube premium", "youtube")),
        SubscriptionPattern("Amazon Prime", listOf("amazon prime", "prime")),
        SubscriptionPattern("Disney+", listOf("disney+", "disney plus", "disney")),
        SubscriptionPattern("iCloud", listOf("icloud")),
        SubscriptionPattern("Google One", listOf("google one")),
        SubscriptionPattern("Doğalgaz Faturası", listOf("dogalgaz", "igdas")),
        SubscriptionPattern("Elektrik Faturası", listOf("elektrik", "bedas")),
        SubscriptionPattern("Su Faturası", listOf("iski", "su faturasi")),
        SubscriptionPattern("İnternet Faturası", listOf("internet", "superonline", "kablonet")),
        SubscriptionPattern("Telefon Faturası", listOf("telefon", "turkcell", "vodafone", "turk telekom")),
        SubscriptionPattern("Kira", listOf("kira")),
        SubscriptionPattern("Aidat", listOf("aidat")),
        SubscriptionPattern("Abonelik", listOf("abonelik")),
    )

    private val monthNameMap = mapOf(
        "ocak" to 1, "oca" to 1,
        "subat" to 2, "sub" to 2,
        "mart" to 3, "mar" to 3,
        "nisan" to 4, "nis" to 4,
        "mayis" to 5, "may" to 5,
        "haziran" to 6, "haz" to 6,
        "temmuz" to 7, "tem" to 7,
        "agustos" to 8, "agu" to 8,
        "eylul" to 9, "eyl" to 9,
        "ekim" to 10, "eki" to 10,
        "kasim" to 11, "kas" to 11,
        "aralik" to 12, "ara" to 12,
    )

    private val reservedNonPersonWords = setOf(
        "garanti", "bbva", "akbank", "yapi", "kredi", "isbank", "isbankasi",
        "ziraat", "vakif", "vakifbank", "halkbank", "qnb", "finansbank", "enpara",
        "denizbank", "teb", "ing", "kuveyt", "fibabanka", "fiba", "papara",
        "banka", "bankaya", "bankadan", "bankasi", "kart", "karta", "karttan",
        "ekstre", "ekstreye", "taksit", "taksite", "taksitli", "ay", "aya", "aylik",
        "ayin", "her", "yarin", "bugun", "haftaya", "gun", "sonra", "faiz",
        "borc", "borcu", "alacak", "alacagim", "verdim", "aldim", "odeyecegim",
        "maas", "prim", "ikramiye", "freelance", "gelir", "kira", "aidat",
        "fatura", "faturaya", "abonelik", "netflix", "spotify", "youtube",
        "elektrik", "su", "dogalgaz", "internet", "telefon", "nakit", "avans",
        "kmh", "hesap", "hesaba", "hesaptan", "ek", "tl", "try", "lira", "bin",
        "milyon", "elden", "kendi", "diger",
    )

    private val interestRatePercentPrefixRegex = Regex(
        pattern = """%\s*(\d+(?:[.,]\d{1,3})?)""",
        options = setOf(RegexOption.IGNORE_CASE),
    )
    private val interestRateKeywordRegex = Regex(
        pattern = """(?:faiz(?:\s*orani)?)\s*%?\s*(\d+(?:[.,]\d{1,3})?)""",
        options = setOf(RegexOption.IGNORE_CASE),
    )
    private val interestRatePercentSuffixRegex = Regex(
        pattern = """(\d+(?:[.,]\d{1,3})?)\s*%""",
        options = setOf(RegexOption.IGNORE_CASE),
    )

    private val installmentRegex = Regex(
        pattern = """\b(\d{1,3})\s*(?:taksit(?:li)?|ay(?:lik|\s+vade(?:li)?)?|x)\b|\bx\s*(\d{1,3})\b""",
        options = setOf(RegexOption.IGNORE_CASE),
    )

    private val explicitFullDateRegex = Regex("""\b(\d{1,2})[./](\d{1,2})[./](\d{4})\b""")
    private val explicitShortDateRegex = Regex("""\b(\d{1,2})[./](\d{1,2})\b""")
    private val daysLaterRegex = Regex("""\b(\d{1,3})\s*gun\s*sonra\b""", RegexOption.IGNORE_CASE)
    private val ayinDayRegex = Regex(
        pattern = """(?:her\s+)?ayin\s+(\d{1,2})(?:\s*['’]?(?:s?[iu]|n?[iu]|s?[iu]nd[ea]|nd[ea]|d[ea]|t[ea]))?\b""",
        options = setOf(RegexOption.IGNORE_CASE),
    )
    private val daySuffixIndeRegex = Regex(
        pattern = """\b(\d{1,2})\s*['’]?(?:s?[iu]nd[ea]|nd[ea])\b""",
        options = setOf(RegexOption.IGNORE_CASE),
    )
    private val dayApostropheSuffixRegex = Regex(
        pattern = """\b(\d{1,2})\s*['’]\s*(?:s?[iu]|d[ea]|t[ea])\b""",
        options = setOf(RegexOption.IGNORE_CASE),
    )
    private val dayMonthNameRegex = Regex(
        pattern = """\b(\d{1,2})\s+(ocak|oca|subat|sub|mart|mar|nisan|nis|mayis|may|haziran|haz|temmuz|tem|agustos|agu|eylul|eyl|ekim|eki|kasim|kas|aralik|ara)\b""",
        options = setOf(RegexOption.IGNORE_CASE),
    )

    private val shorthandAmountRegex = Regex(
        pattern = """(?:₺\s*)?(\d{1,3}(?:[.,]\d{3})+|\d+(?:[.,]\d+)?)\s*(milyon|bin|m|k)\b(?:\s*(?:₺|tl|try|lira))?""",
        options = setOf(RegexOption.IGNORE_CASE),
    )
    private val regularAmountRegex = Regex(
        pattern = """(₺)?\s*(\d{1,3}(?:\.\d{3})+(?:,\d{1,2})?|\d{1,3}(?:,\d{3})+(?:\.\d{1,2})?|\d+(?:[.,]\d{1,2})?)\s*(₺|tl|try|lira)?""",
        options = setOf(RegexOption.IGNORE_CASE),
    )

    private val ledgerAblativeRegex = Regex(
        pattern = """\b([A-Za-zÇĞİÖŞÜçğıöşü]{2,})(?:['’](ten|tan|den|dan)|(ten|tan|den|dan))\b""",
    )
    private val ledgerDativeRegex = Regex(
        pattern = """\b([A-Za-zÇĞİÖŞÜçğıöşü]{2,})(?:['’](ye|ya|e|a)|(ye|ya|e|a))\b""",
    )

    fun parse(
        input: String,
        todayEpochDay: Long = DateUtils.todayEpochDay(),
    ): SmartParsedEntry? {
        val trimmed = input.trim()
        if (trimmed.isBlank()) return null

        val lowerTr = trimmed.lowercase(trLocale)
        val folded = foldAsciiTr(lowerTr)

        // Mutable masked version (ASCII-folded for matching, exact same length!) used to strip
        // non-monetary numbers (interest rate, installment count, due dates) before amount parsing.
        val amountBuffer = StringBuilder(folded)
        fun maskMatch(range: IntRange) {
            for (i in range.first..range.last) {
                if (i in amountBuffer.indices) amountBuffer[i] = ' '
            }
        }

        // 1. Interest rate extraction & masking
        val monthlyInterestRate = extractInterestRateAndMask(folded, ::maskMatch)

        // 2. Installment count extraction & masking
        val installmentCount = extractInstallmentCountAndMask(folded, ::maskMatch)

        // 3. Due date extraction & masking
        val (dueDateEpochDay, hasExplicitDueDate) = extractDueDateAndMask(
            folded = folded,
            todayEpochDay = todayEpochDay,
            mask = ::maskMatch,
        )

        // 4. Amount extraction (returns null if no valid positive amount found)
        val amount = extractAmount(amountBuffer.toString()) ?: return null
        if (!amount.isFinite() || amount <= 0.0) return null

        // 5. Institution detection
        val institution = detectBank(folded)

        // 6. Recurring / cue flags
        val policyCategory = when {
            containsAnyWord(folded, listOf("dask", "deprem sigortasi")) -> AnnualExpenseCategory.DASK
            containsAnyWord(folded, listOf("kasko")) -> AnnualExpenseCategory.KASKO
            containsAnyWord(folded, listOf("trafik sigortasi", "trafik policesi", "trafik")) -> AnnualExpenseCategory.TRAFFIC_INSURANCE
            containsAnyWord(folded, listOf("yangin sigortasi", "konut sigortasi", "yangin policesi", "yangin")) -> AnnualExpenseCategory.HOME_FIRE_INSURANCE
            else -> null
        }
        if (policyCategory != null) {
            val policyDue = if (hasExplicitDueDate) dueDateEpochDay else DateUtils.addMonths(todayEpochDay, 12)
            val noteParts = mutableListOf(
                policyCategory.shortTitleTr,
                if (installmentCount > 1) "$installmentCount taksit" else "Peşin",
                "Kanuni uyarı: ${policyCategory.legalRenewalWindowDays}g önce",
            )
            if (hasExplicitDueDate) {
                noteParts.add("Bitiş: ${DateUtils.formatDateDayMonth(policyDue)}")
            }
            return SmartParsedEntry(
                kind = SmartEntryKind.POLICY,
                title = policyCategory.titleTr,
                institution = institution,
                amount = amount,
                installmentCount = installmentCount.coerceIn(1, 24),
                dueDateEpochDay = policyDue,
                policyCategory = policyCategory,
                confidenceNoteTr = noteParts.joinToString(" • "),
            )
        }

        val hasRecurringCue = containsAnyWord(
            folded,
            listOf("her ay", "aylik", "abonelik", "duzenli", "otomatik odeme"),
        )
        val hasCashAdvanceCue = containsAnyWord(folded, listOf("nakit avans", "taksitli nakit"))
        val hasCardCue = containsAnyWord(
            folded,
            listOf("kredi karti", "kart", "ekstre", "axess", "maximum", "world", "bonus", "paraf", "cardfinans"),
        )
        val hasOverdraftCue = containsAnyWord(
            folded,
            listOf("kmh", "ek hesap", "eksi hesap", "kredili mevduat", "artipara", "avanta"),
        )
        val hasLoanCue = containsAnyWord(
            folded,
            listOf("kredi", "ihtiyac kredisi", "konut kredisi", "tasit kredisi", "ipotek", "refinans"),
        )
        val hasIncomeCue = !hasCashAdvanceCue && (
            containsAnyWord(
                folded,
                listOf("maas", "prim", "ikramiye", "freelance", "gelir", "kira geliri", "temettu", "ek is"),
            )
            )
        val hasPersonalLedgerCue = containsAnyWord(
            folded,
            listOf("alacak", "alacagim", "alacagi", "verdim", "aldim", "borc verdim", "borc aldim", "elden borc", "iade"),
        ) || (containsAnyWord(folded, listOf("borc", "borcu")) && institution.isBlank() && !hasCardCue && !hasLoanCue && !hasOverdraftCue && installmentCount == 1 && monthlyInterestRate == 0.0)

        // 7. Personal ledger detection
        val ledgerMatch = if (!hasIncomeCue && institution.isBlank() && !hasCardCue && !hasLoanCue && !hasOverdraftCue) {
            extractPersonalLedger(trimmed, folded, hasPersonalLedgerCue)
        } else {
            null
        }
        if (ledgerMatch != null) {
            val (personName, direction) = ledgerMatch
            val title = "$personName (${direction.shortTitleTr})"
            val noteParts = mutableListOf(
                "Kişisel defter",
                direction.titleTr,
                personName,
            )
            if (hasExplicitDueDate) {
                noteParts.add("Vade: ${DateUtils.formatDateDayMonth(dueDateEpochDay)}")
            }
            return SmartParsedEntry(
                kind = SmartEntryKind.PERSONAL_LEDGER,
                title = title,
                institution = "",
                amount = amount,
                dueDateEpochDay = dueDateEpochDay,
                ledgerDirection = direction,
                personName = personName,
                confidenceNoteTr = noteParts.joinToString(" • "),
            )
        }

        // 8. Income detection
        if (hasIncomeCue) {
            val incomeCategory = when {
                containsAnyWord(folded, listOf("kira geliri")) -> IncomeCategory.RENT
                containsAnyWord(folded, listOf("maas")) -> IncomeCategory.SALARY
                containsAnyWord(folded, listOf("prim", "ikramiye")) -> IncomeCategory.BONUS
                containsAnyWord(folded, listOf("freelance", "ek is")) -> IncomeCategory.FREELANCE
                containsAnyWord(folded, listOf("temettu", "yatirim")) -> IncomeCategory.INVESTMENT
                else -> IncomeCategory.OTHER
            }
            val isRecurringIncome = incomeCategory == IncomeCategory.SALARY ||
                incomeCategory == IncomeCategory.RENT ||
                hasRecurringCue
            val incomeFrequency = if (isRecurringIncome) {
                IncomeFrequency.MONTHLY_RECURRING
            } else {
                IncomeFrequency.ONE_TIME
            }
            val title = buildIncomeTitle(institution, incomeCategory)
            val noteParts = mutableListOf(
                "Gelir",
                incomeCategory.titleTr,
                incomeFrequency.titleTr,
            )
            if (hasExplicitDueDate) {
                noteParts.add("Tarih: ${DateUtils.formatDateDayMonth(dueDateEpochDay)}")
            }
            return SmartParsedEntry(
                kind = SmartEntryKind.INCOME,
                title = title,
                institution = institution,
                amount = amount,
                dueDateEpochDay = dueDateEpochDay,
                incomeCategory = incomeCategory,
                incomeFrequency = incomeFrequency,
                confidenceNoteTr = noteParts.joinToString(" • "),
            )
        }

        // 9. Debt classification
        val matchedSub = detectSubscription(folded)
        val debtCategory = when {
            hasCashAdvanceCue -> DebtCategory.CASH_ADVANCE
            hasOverdraftCue -> DebtCategory.OVERDRAFT
            hasCardCue -> DebtCategory.CREDIT_CARD
            hasLoanCue -> DebtCategory.LOAN
            matchedSub != null -> DebtCategory.SUBSCRIPTION_BILL
            hasRecurringCue -> DebtCategory.SUBSCRIPTION_BILL
            installmentCount > 1 && institution.isNotBlank() -> DebtCategory.LOAN
            monthlyInterestRate > 0.0 && institution.isNotBlank() -> DebtCategory.LOAN
            else -> DebtCategory.OTHER
        }

        val planType = when {
            installmentCount > 1 -> PlanType.INSTALLMENT
            debtCategory == DebtCategory.CREDIT_CARD -> PlanType.MONTHLY_RECURRING
            debtCategory == DebtCategory.SUBSCRIPTION_BILL -> PlanType.MONTHLY_RECURRING
            hasRecurringCue -> PlanType.MONTHLY_RECURRING
            else -> PlanType.SINGLE_DEADLINE
        }

        val title = buildDebtTitle(
            institution = institution,
            debtCategory = debtCategory,
            matchedSubscription = matchedSub,
            originalTrimmed = trimmed,
        )

        val noteParts = mutableListOf<String>()
        if (institution.isNotBlank()) noteParts.add(institution)
        noteParts.add(debtCategory.shortTitleTr)
        when (planType) {
            PlanType.INSTALLMENT -> noteParts.add("$installmentCount taksit")
            PlanType.MONTHLY_RECURRING -> noteParts.add("Aylık döngü")
            PlanType.SINGLE_DEADLINE -> noteParts.add("Tek ödeme")
        }
        if (monthlyInterestRate > 0.0) {
            val formattedRate = InterestCalculator.formatPercent(monthlyInterestRate)
            noteParts.add("$formattedRate faiz")
        }
        if (hasExplicitDueDate) {
            noteParts.add("Vade: ${DateUtils.formatDateDayMonth(dueDateEpochDay)}")
        }

        return SmartParsedEntry(
            kind = SmartEntryKind.DEBT,
            title = title,
            institution = institution,
            amount = amount,
            debtCategory = debtCategory,
            planType = planType,
            installmentCount = if (planType == PlanType.INSTALLMENT) installmentCount else 1,
            monthlyInterestRate = monthlyInterestRate,
            includeKkdfBsmv = false,
            dueDateEpochDay = dueDateEpochDay,
            confidenceNoteTr = noteParts.joinToString(" • "),
        )
    }

    private fun extractInterestRateAndMask(
        folded: String,
        mask: (IntRange) -> Unit,
    ): Double {
        interestRateKeywordRegex.find(folded)?.let { m ->
            val value = DateUtils.parseTurkishDecimal(m.groupValues[1])
            if (value != null && value >= 0.0 && value <= 100.0) {
                mask(m.range)
                return value
            }
        }
        interestRatePercentPrefixRegex.find(folded)?.let { m ->
            val value = DateUtils.parseTurkishDecimal(m.groupValues[1])
            if (value != null && value >= 0.0 && value <= 100.0) {
                mask(m.range)
                return value
            }
        }
        interestRatePercentSuffixRegex.find(folded)?.let { m ->
            val value = DateUtils.parseTurkishDecimal(m.groupValues[1])
            if (value != null && value >= 0.0 && value <= 100.0) {
                mask(m.range)
                return value
            }
        }
        return 0.0
    }

    private fun extractInstallmentCountAndMask(
        folded: String,
        mask: (IntRange) -> Unit,
    ): Int {
        val m = installmentRegex.find(folded) ?: return 1
        val raw = m.groupValues[1].ifBlank { m.groupValues[2] }
        val count = raw.toIntOrNull() ?: return 1
        if (count in 2..240) {
            mask(m.range)
            return count
        }
        if (count == 1) {
            mask(m.range)
        }
        return 1
    }

    private fun extractDueDateAndMask(
        folded: String,
        todayEpochDay: Long,
        mask: (IntRange) -> Unit,
    ): Pair<Long, Boolean> {
        val todayParts = DateUtils.toDateParts(todayEpochDay)

        explicitFullDateRegex.find(folded)?.let { m ->
            val day = m.groupValues[1].toIntOrNull()
            val month = m.groupValues[2].toIntOrNull()
            val year = m.groupValues[3].toIntOrNull()
            if (day != null && month != null && year != null && day in 1..31 && month in 1..12 && year in 2000..2100) {
                mask(m.range)
                return DateUtils.epochDayOf(year, month, day) to true
            }
        }

        daysLaterRegex.find(folded)?.let { m ->
            val days = m.groupValues[1].toLongOrNull()
            if (days != null && days in 0L..1095L) {
                mask(m.range)
                return (todayEpochDay + days) to true
            }
        }

        dayMonthNameRegex.find(folded)?.let { m ->
            val day = m.groupValues[1].toIntOrNull()
            val month = monthNameMap[m.groupValues[2].lowercase(Locale.ROOT)]
            if (day != null && month != null && day in 1..31) {
                mask(m.range)
                val candidate = DateUtils.epochDayOf(todayParts.year, month, day)
                val resolved = if (candidate < todayEpochDay) {
                    DateUtils.epochDayOf(todayParts.year + 1, month, day)
                } else {
                    candidate
                }
                return resolved to true
            }
        }

        ayinDayRegex.find(folded)?.let { m ->
            val day = m.groupValues[1].toIntOrNull()
            if (day != null && day in 1..31) {
                mask(m.range)
                return nextValidDayOfMonth(todayEpochDay, day) to true
            }
        }

        daySuffixIndeRegex.find(folded)?.let { m ->
            val day = m.groupValues[1].toIntOrNull()
            if (day != null && day in 1..31) {
                mask(m.range)
                return nextValidDayOfMonth(todayEpochDay, day) to true
            }
        }

        dayApostropheSuffixRegex.find(folded)?.let { m ->
            val day = m.groupValues[1].toIntOrNull()
            if (day != null && day in 1..31) {
                mask(m.range)
                return nextValidDayOfMonth(todayEpochDay, day) to true
            }
        }

        explicitShortDateRegex.find(folded)?.let { m ->
            val day = m.groupValues[1].toIntOrNull()
            val month = m.groupValues[2].toIntOrNull()
            if (day != null && month != null && day in 1..31 && month in 1..12) {
                // Avoid confusing decimal amounts like 2.5 or 1.50 with dates:
                // require separator '/' or explicit two-digit month <= 12 when not followed by "bin"/"k"/"m"
                val rawSep = m.value.firstOrNull { it == '.' || it == '/' }
                val suffixAfter = folded.substring((m.range.last + 1).coerceAtMost(folded.length))
                val followedByMultiplier = Regex("""^\s*(?:bin|milyon|k|m)\b""").containsMatchIn(suffixAfter)
                val monthToken = m.groupValues[2]
                if (!followedByMultiplier && (rawSep == '/' || monthToken.length == 2)) {
                    mask(m.range)
                    val candidate = DateUtils.epochDayOf(todayParts.year, month, day)
                    val resolved = if (candidate < todayEpochDay) {
                        DateUtils.epochDayOf(todayParts.year + 1, month, day)
                    } else {
                        candidate
                    }
                    return resolved to true
                }
            }
        }

        Regex("""\byarin\b""").find(folded)?.let { m ->
            mask(m.range)
            return (todayEpochDay + 1L) to true
        }
        Regex("""\bbugun\b""").find(folded)?.let { m ->
            mask(m.range)
            return todayEpochDay to true
        }
        Regex("""\b(?:gelecek\s+hafta|haftaya)\b""").find(folded)?.let { m ->
            mask(m.range)
            return (todayEpochDay + 7L) to true
        }

        return todayEpochDay to false
    }

    private fun nextValidDayOfMonth(todayEpochDay: Long, dayOfMonth: Int): Long {
        val parts = DateUtils.toDateParts(todayEpochDay)
        val safeDay = dayOfMonth.coerceIn(1, 31)
        val thisMonthEpoch = DateUtils.epochDayOf(parts.year, parts.month, safeDay)
        return if (thisMonthEpoch >= todayEpochDay) {
            thisMonthEpoch
        } else {
            val nextYm = YearMonthKey(parts.year, parts.month).plusMonths(1)
            DateUtils.epochDayOf(nextYm.year, nextYm.month, safeDay)
        }
    }

    private fun extractAmount(maskedFolded: String): Double? {
        // Prefer shorthand amounts like 60bin, 60k, 1,5m, 2.5bin
        val shorthandCandidates = shorthandAmountRegex.findAll(maskedFolded).mapNotNull { m ->
            val rawNum = m.groupValues[1]
            val unit = m.groupValues[2].lowercase(Locale.ROOT)
            val base = DateUtils.parseTurkishDecimal(rawNum) ?: return@mapNotNull null
            if (!base.isFinite() || base <= 0.0) return@mapNotNull null
            val mult = when (unit) {
                "bin", "k" -> 1_000.0
                "milyon", "m" -> 1_000_000.0
                else -> 1.0
            }
            base * mult
        }.toList()

        if (shorthandCandidates.isNotEmpty()) {
            return InterestCalculator.round2(shorthandCandidates.maxOrNull()!!)
        }

        data class AmountCandidate(val value: Double, val hasCurrencyHint: Boolean)

        val candidates = regularAmountRegex.findAll(maskedFolded).mapNotNull { m ->
            val prefixCurrency = m.groupValues[1].isNotBlank()
            val numStr = m.groupValues[2]
            val suffixCurrency = m.groupValues[3].isNotBlank()
            val parsed = DateUtils.parseTurkishDouble(numStr) ?: return@mapNotNull null
            if (!parsed.isFinite() || parsed <= 0.0) return@mapNotNull null
            AmountCandidate(parsed, prefixCurrency || suffixCurrency)
        }.toList()

        if (candidates.isEmpty()) return null
        val chosen = candidates.filter { it.hasCurrencyHint }.maxByOrNull { it.value }
            ?: candidates.maxByOrNull { it.value }
            ?: return null
        return InterestCalculator.round2(chosen.value)
    }

    private fun detectBank(folded: String): String {
        for (bank in bankPatterns) {
            for (alias in bank.aliasesFolded) {
                if (containsPhrase(folded, alias)) {
                    return bank.displayName
                }
            }
        }
        return ""
    }

    private fun detectSubscription(folded: String): SubscriptionPattern? {
        for (sub in subscriptionPatterns) {
            for (alias in sub.aliasesFolded) {
                if (containsPhrase(folded, alias)) {
                    return sub
                }
            }
        }
        return null
    }

    private fun extractPersonalLedger(
        originalTrimmed: String,
        folded: String,
        hasLedgerCue: Boolean,
    ): Pair<String, LedgerDirection>? {
        // First check ablative ("mehmet'ten ... alacak", "aliden ... aldım")
        for (m in ledgerAblativeRegex.findAll(originalTrimmed)) {
            val baseRaw = m.groupValues[1]
            val baseFolded = foldAsciiTr(baseRaw.lowercase(trLocale))
            val hasApostrophe = m.groupValues[2].isNotBlank()
            if (baseFolded in reservedNonPersonWords) continue
            if (detectBank(baseFolded).isNotBlank()) continue
            if (hasLedgerCue || (hasApostrophe && containsAnyWord(folded, listOf("alacak", "alacagim", "aldim", "borc")))) {
                val cleaned = if (!hasApostrophe && baseRaw.length <= 2) continue else capitalizeTr(baseRaw)
                return cleaned to LedgerDirection.RECEIVABLE
            }
        }

        // Next check dative ("ahmet'e ... borç", "ahmete ... verdim")
        for (m in ledgerDativeRegex.findAll(originalTrimmed)) {
            val baseRaw = m.groupValues[1]
            val suffix = m.groupValues[2].ifBlank { m.groupValues[3] }
            val hasApostrophe = m.groupValues[2].isNotBlank()
            val baseFolded = foldAsciiTr(baseRaw.lowercase(trLocale))
            if (baseFolded in reservedNonPersonWords) continue
            if (detectBank(baseFolded).isNotBlank()) continue
            // Without apostrophe, avoid stripping a single trailing vowel from 3-letter words like "kısa" or "sana"
            if (!hasApostrophe && suffix.length == 1 && baseRaw.length < 3) continue
            if (!hasApostrophe && baseFolded in setOf("san", "ban", "on", "bun", "sun", "kendin", "bur", "sur", "or")) continue
            if (hasLedgerCue || (hasApostrophe && containsAnyWord(folded, listOf("borc", "verdim", "odeyecegim", "iade")))) {
                return capitalizeTr(baseRaw) to LedgerDirection.PAYABLE
            }
        }

        return null
    }

    private fun buildIncomeTitle(institution: String, category: IncomeCategory): String {
        return if (institution.isNotBlank()) "$institution ${category.shortTitleTr}" else category.titleTr
    }

    private fun buildDebtTitle(
        institution: String,
        debtCategory: DebtCategory,
        matchedSubscription: SubscriptionPattern?,
        originalTrimmed: String,
    ): String {
        if (matchedSubscription != null && debtCategory == DebtCategory.SUBSCRIPTION_BILL) {
            return matchedSubscription.displayName
        }
        if (institution.isNotBlank()) {
            return when (debtCategory) {
                DebtCategory.LOAN -> "$institution Kredi"
                DebtCategory.CREDIT_CARD -> "$institution Kredi Kartı"
                DebtCategory.OVERDRAFT -> "$institution Ek Hesap (KMH)"
                DebtCategory.CASH_ADVANCE -> "$institution Nakit Avans"
                DebtCategory.SUBSCRIPTION_BILL -> "$institution Fatura"
                DebtCategory.OTHER -> "$institution Borç"
            }
        }
        val firstWords = originalTrimmed
            .split(Regex("""\s+"""))
            .filter { w ->
                val wf = foldAsciiTr(w.lowercase(trLocale))
                !w.any { it.isDigit() } &&
                    w != "₺" &&
                    wf !in setOf("tl", "try", "lira", "bin", "milyon", "her", "ay", "aylik", "ayin", "yarin", "bugun", "haftaya", "gun", "sonra", "taksit", "faiz")
            }
            .take(3)
            .joinToString(" ")
            .trim()
        return if (firstWords.isNotBlank()) {
            capitalizeTr(firstWords)
        } else {
            debtCategory.titleTr
        }
    }

    private fun containsAnyWord(foldedText: String, phrases: List<String>): Boolean =
        phrases.any { containsPhrase(foldedText, it) }

    private fun containsPhrase(foldedText: String, phraseFolded: String): Boolean {
        val pattern = Regex("""(?<![a-z0-9])${Regex.escape(phraseFolded)}(?![a-z0-9])""")
        return pattern.containsMatchIn(foldedText)
    }

    private fun capitalizeTr(value: String): String {
        val clean = value.trim()
        if (clean.isEmpty()) return ""
        return clean.lowercase(trLocale).replaceFirstChar { ch ->
            ch.titlecase(trLocale)
        }
    }

    private fun foldAsciiTr(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            sb.append(
                when (ch) {
                    'ı', 'İ', 'i', 'I' -> 'i'
                    'ş', 'Ş' -> 's'
                    'ğ', 'Ğ' -> 'g'
                    'ü', 'Ü' -> 'u'
                    'ö', 'Ö' -> 'o'
                    'ç', 'Ç' -> 'c'
                    else -> ch.lowercaseChar()
                },
            )
        }
        return sb.toString()
    }
}
