package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class LedgerDirection(val titleTr: String, val shortTitleTr: String) {
    RECEIVABLE("Alacağım Var", "Alacak"),
    PAYABLE("Borcum Var", "Borç");

    companion object {
        fun fromNameSafe(name: String): LedgerDirection =
            entries.firstOrNull { it.name == name } ?: RECEIVABLE
    }
}

enum class LedgerCurrency(
    val code: String,
    val labelTr: String,
    val shortLabelTr: String,
    val symbol: String,
) {
    TRY("TRY", "Türk Lirası (₺)", "TL", "₺"),
    USD("USD", "ABD Doları ($)", "USD", "$"),
    EUR("EUR", "Euro (€)", "EUR", "€"),
    GOLD_GRAM("GAU", "Gram Altın", "Gr Altın", "gr"),
    GOLD_QUARTER("QAU", "Çeyrek Altın", "Çeyrek", "çeyrek");

    companion object {
        const val QUARTER_GOLD_GRAMS: Double = 1.605

        fun fromNameSafe(name: String): LedgerCurrency =
            entries.firstOrNull { it.name == name } ?: TRY
    }
}

@Entity(tableName = "personal_ledger")
data class PersonalLedgerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val personName: String,
    val direction: LedgerDirection = LedgerDirection.RECEIVABLE,
    val currency: LedgerCurrency = LedgerCurrency.TRY,
    val amount: Double,
    val dueDateEpochDay: Long? = null,
    val isSettled: Boolean = false,
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
)

enum class AnnualExpenseCategory(
    val titleTr: String,
    val shortTitleTr: String,
    val defaultRecurrence: AnnualRecurrence,
    val defaultTag: String,
    val legalRenewalWindowDays: Int,
    val renewalRuleSummaryTr: String,
) {
    TRAFFIC_INSURANCE(
        titleTr = "Zorunlu Trafik Sigortası",
        shortTitleTr = "Trafik",
        defaultRecurrence = AnnualRecurrence.YEARLY,
        defaultTag = "Araba",
        legalRenewalWindowDays = 14,
        renewalRuleSummaryTr = "SEDDK/SBM kuralına göre bitişten en erken 14 gün önce yenilenebilir. Süre aşımında araç sigortasız kalır ve her 30 günde +%5 (azami +%50) gecikme sürprimi uygulanır.",
    ),
    KASKO(
        titleTr = "Kasko Sigortası",
        shortTitleTr = "Kasko",
        defaultRecurrence = AnnualRecurrence.YEARLY,
        defaultTag = "Araba",
        legalRenewalWindowDays = 30,
        renewalRuleSummaryTr = "Poliçe bitişinden en erken 30 gün önce gün kaybı olmadan (bitiş saati 12:00 itibarıyla) yenilenebilir; gecikmede hasarsızlık indirimi riske girer.",
    ),
    DASK(
        titleTr = "DASK (Zorunlu Deprem)",
        shortTitleTr = "DASK",
        defaultRecurrence = AnnualRecurrence.YEARLY,
        defaultTag = "Ev",
        legalRenewalWindowDays = 60,
        renewalRuleSummaryTr = "Resmî DASK tarifesine göre bitişten en erken 60 gün önce yenilenebilir. Süresi içinde yenilemede %20 indirim ve kesintisiz teminat korunur.",
    ),
    HOME_FIRE_INSURANCE(
        titleTr = "Konut / Yangın Sigortası",
        shortTitleTr = "Konut/Yangın",
        defaultRecurrence = AnnualRecurrence.YEARLY,
        defaultTag = "Ev",
        legalRenewalWindowDays = 30,
        renewalRuleSummaryTr = "Konut ve yangın sigortaları bitişten en erken 30 gün önce teminat bedelleri güncellenerek kesintisiz yenilenebilir.",
    ),
    INSPECTION(
        titleTr = "Araç Muayenesi (TÜVTÜRK)",
        shortTitleTr = "Muayene",
        defaultRecurrence = AnnualRecurrence.YEARLY,
        defaultTag = "Araba",
        legalRenewalWindowDays = 30,
        renewalRuleSummaryTr = "TÜVTÜRK randevu takvimi geçerlilik bitimine yaklaşık 30 gün kala açılır; olası ağır kusur tamiri için erken randevu önerilir.",
    ),
    MTV(
        titleTr = "MTV (Motorlu Taşıtlar)",
        shortTitleTr = "MTV",
        defaultRecurrence = AnnualRecurrence.SEMI_ANNUAL,
        defaultTag = "Araba",
        legalRenewalWindowDays = 30,
        renewalRuleSummaryTr = "Yılda 2 taksit halinde 1–31 Ocak ve 1–31 Temmuz dönemlerinde 30 günlük süre boyunca ödenir.",
    ),
    ANNUAL_SUBSCRIPTION(
        titleTr = "Yıllık Abonelik",
        shortTitleTr = "Abonelik",
        defaultRecurrence = AnnualRecurrence.YEARLY,
        defaultTag = "Teknoloji",
        legalRenewalWindowDays = 15,
        renewalRuleSummaryTr = "Otomatik yenileme çekiminden 15 gün önce plan ve fiyat kontrolü için uyarı açılır.",
    ),
    OTHER(
        titleTr = "Diğer Yıllık Gider",
        shortTitleTr = "Diğer",
        defaultRecurrence = AnnualRecurrence.YEARLY,
        defaultTag = "Ev",
        legalRenewalWindowDays = 15,
        renewalRuleSummaryTr = "Ödeme veya sözleşme yenileme tarihinden 15 gün önce erken uyarı verir.",
    );

    companion object {
        val CORE_INSURANCE_CATEGORIES: List<AnnualExpenseCategory> = listOf(
            TRAFFIC_INSURANCE,
            KASKO,
            DASK,
            HOME_FIRE_INSURANCE,
        )

        val OTHER_ANNUAL_CATEGORIES: List<AnnualExpenseCategory> = listOf(
            INSPECTION,
            MTV,
            ANNUAL_SUBSCRIPTION,
            OTHER,
        )

        fun fromNameSafe(name: String): AnnualExpenseCategory =
            entries.firstOrNull { it.name == name } ?: OTHER
    }
}

enum class AnnualRecurrence(
    val titleTr: String,
    val monthsPerCycle: Int,
    val cyclesPerYear: Int,
) {
    YEARLY("Yılda 1 Kez", 12, 1),
    SEMI_ANNUAL("6 Ayda 1 (Yılda 2)", 6, 2);

    companion object {
        fun fromNameSafe(name: String): AnnualRecurrence =
            entries.firstOrNull { it.name == name } ?: YEARLY
    }
}

@Entity(tableName = "annual_expenses")
data class AnnualExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val category: AnnualExpenseCategory = AnnualExpenseCategory.OTHER,
    val recurrence: AnnualRecurrence = AnnualRecurrence.YEARLY,
    val amount: Double,
    val nextDueDateEpochDay: Long,
    val warningDaysBefore: Int = 0,
    val tags: String = "",
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val installmentCount: Int = 1,
    val companyName: String = "",
) {
    val safeInstallmentCount: Int
        get() = installmentCount.coerceIn(1, 24)

    val perInstallmentAmount: Double
        get() = if (safeInstallmentCount > 1) {
            com.example.data.MoneyMath.round2Double(
                com.example.data.MoneyMath.div(
                    com.example.data.MoneyMath.bd(amount),
                    com.example.data.MoneyMath.bd(safeInstallmentCount.toDouble()),
                )
            )
        } else {
            amount
        }

    val paymentPlanSummaryTr: String
        get() = if (safeInstallmentCount <= 1) "Peşin" else "$safeInstallmentCount Taksit"

    val annualTotalAmount: Double
        get() = amount * recurrence.cyclesPerYear

    val monthlyReserveAmount: Double
        get() = annualTotalAmount / 12.0

    val effectiveWarningDays: Int
        get() = if (warningDaysBefore > 0) warningDaysBefore else category.legalRenewalWindowDays

    fun reminderTriggerEpochDay(): Long = nextDueDateEpochDay - effectiveWarningDays.toLong()

    fun isInRenewalWindow(todayEpochDay: Long): Boolean {
        return (nextDueDateEpochDay - todayEpochDay) <= effectiveWarningDays.toLong()
    }

    fun daysUntilRenewalOpens(todayEpochDay: Long): Long {
        return (nextDueDateEpochDay - todayEpochDay - effectiveWarningDays.toLong()).coerceAtLeast(0L)
    }

    fun cycleProgressFraction(todayEpochDay: Long): Float {
        val cycleDays = (recurrence.monthsPerCycle * 30L).coerceAtLeast(1L)
        val remainingDays = nextDueDateEpochDay - todayEpochDay
        val elapsedDays = cycleDays - remainingDays
        return (elapsedDays.toFloat() / cycleDays.toFloat()).coerceIn(0f, 1f)
    }
}

enum class RenewalAlertSource {
    ANNUAL_EXPENSE,
    DEBT_POLICY,
}

data class RenewalAlertItem(
    val source: RenewalAlertSource,
    val sourceId: Long,
    val title: String,
    val category: AnnualExpenseCategory,
    val dueDateEpochDay: Long,
    val warningDaysBefore: Int,
    val daysRemaining: Long,
    val amount: Double?,
    val installmentCount: Int = 1,
) {
    val isOverdue: Boolean get() = daysRemaining < 0L
    val isDueToday: Boolean get() = daysRemaining == 0L
}

enum class AppThemeMode(val labelTr: String) {
    SYSTEM("Sistem"),
    LIGHT("Açık"),
    DARK("Koyu"),
    AMOLED("AMOLED");

    companion object {
        fun fromNameSafe(name: String): AppThemeMode =
            entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

data class ExtendedPreferences(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val weeklyDigestEnabled: Boolean = true,
    val customPaydayOfMonth: Int? = null,
    val onboardingCompleted: Boolean = false,
    val demoModeActive: Boolean = false,
)

object TagUtils {
    val PRESET_TAGS: List<String> = listOf(
        "Ev",
        "Araba",
        "Eğitim",
        "Sağlık",
        "İş",
        "Aile",
        "Teknoloji",
    )

    fun parseTags(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return raw.split(",")
            .map { it.trim().removePrefix("#").trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
    }

    fun serializeTags(tags: Collection<String>): String {
        return tags.map { it.trim().removePrefix("#").trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .joinToString(",")
    }

    fun hasTag(raw: String, targetTag: String): Boolean {
        val needle = targetTag.trim().removePrefix("#").lowercase()
        if (needle.isBlank()) return true
        return parseTags(raw).any { it.lowercase() == needle }
    }
}
