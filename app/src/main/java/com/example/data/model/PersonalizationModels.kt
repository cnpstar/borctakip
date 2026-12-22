package com.example.data.model

import androidx.compose.runtime.Immutable
import com.example.data.PayoffStrategy
import com.example.data.network.AiAdviceFocus
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale

enum class AccentPalette(
    val titleTr: String,
    val subtitleTr: String,
    val previewPrimaryHex: Long,
    val previewSecondaryHex: Long,
) {
    PETROL_EMERALD(
        titleTr = "Petrol & Zümrüt",
        subtitleTr = "VadePlan imzası",
        previewPrimaryHex = 0xFF0E4D4F,
        previewSecondaryHex = 0xFF158062,
    ),
    BOSPHORUS_NAVY(
        titleTr = "Boğaz Laciverti",
        subtitleTr = "Kurumsal bankacılık",
        previewPrimaryHex = 0xFF1B3A6B,
        previewSecondaryHex = 0xFF2E6CA4,
    ),
    EMERALD_VAULT(
        titleTr = "Zümrüt Kasa",
        subtitleTr = "Varlık & birikim",
        previewPrimaryHex = 0xFF145A3E,
        previewSecondaryHex = 0xFF0E8A72,
    ),
    BURGUNDY_RESERVE(
        titleTr = "Bordo Rezerv",
        subtitleTr = "Özel bankacılık",
        previewPrimaryHex = 0xFF7B1E3A,
        previewSecondaryHex = 0xFFB05B1E,
    ),
    AMBER_GOLD(
        titleTr = "Altın Kehribar",
        subtitleTr = "Altın & emtia",
        previewPrimaryHex = 0xFF7A4300,
        previewSecondaryHex = 0xFFC67D0B,
    ),
    OBSIDIAN_GRAPHITE(
        titleTr = "Obsidyen Grafit",
        subtitleTr = "Minimal monokrom",
        previewPrimaryHex = 0xFF2F3B46,
        previewSecondaryHex = 0xFF4D6273,
    );

    companion object {
        fun fromNameSafe(name: String): AccentPalette =
            entries.firstOrNull { it.name == name } ?: PETROL_EMERALD
    }
}

enum class UiDensity(val labelTr: String, val subtitleTr: String) {
    COMPACT("Kompakt", "Daha fazla bilgi"),
    STANDARD("Standart", "Dengeli görünüm"),
    SPACIOUS("Ferah", "Geniş boşluklar");

    companion object {
        fun fromNameSafe(name: String): UiDensity =
            entries.firstOrNull { it.name == name } ?: STANDARD
    }
}

enum class FontScaleOption(val labelTr: String, val scale: Float) {
    SMALL("%90", 0.90f),
    STANDARD("%100", 1.00f),
    LARGE("%112", 1.12f),
    EXTRA_LARGE("%125", 1.25f);

    companion object {
        fun fromNameSafe(name: String): FontScaleOption =
            entries.firstOrNull { it.name == name } ?: STANDARD
    }
}

enum class SecondaryReferenceCurrency(val labelTr: String, val shortLabelTr: String) {
    NONE("Kapalı", "Kapalı"),
    USD("USD ($)", "USD"),
    EUR("EUR (€)", "EUR"),
    GOLD_GRAM("Gram Altın", "Gr Altın");

    companion object {
        fun fromNameSafe(name: String): SecondaryReferenceCurrency =
            entries.firstOrNull { it.name == name } ?: NONE
    }
}

enum class StartupDestination(val labelTr: String, val shortLabelTr: String) {
    LAST_VISITED("Son Kaldığım Ekran", "Son Ekran"),
    HOME("Özet (Ana Ekran)", "Özet"),
    DEBTS("Borçlar", "Borçlar"),
    INCOMES("Gelirler", "Gelirler"),
    ASSETS("Varlıklar", "Varlıklar"),
    PEOPLE("Kişiler", "Kişiler"),
    SCHEDULE("Takvim", "Takvim"),
    GOALS("Hedefler & Simülatör", "Hedefler"),
    REPORTS("Raporlar", "Raporlar");

    companion object {
        fun fromNameSafe(name: String): StartupDestination =
            entries.firstOrNull { it.name == name } ?: HOME
    }
}

enum class HomeWidgetId(val titleTr: String, val subtitleTr: String) {
    QUICK_ACTIONS("Hızlı İşlemler", "Tek dokunuşla borç, gelir, varlık veya kişi ekle"),
    INCOME_FX_STRIP("Gelir & Canlı Kur Bandı", "Aylık gelir ve canlı USD/EUR/Altın karşılığı"),
    POLICY_RENEWALS("Yaklaşan Poliçeler", "Sigorta, muayene ve yıllık yenileme uyarıları"),
    PAYDAY_BUFFER("Maaş Tamponu", "Sonraki maaşa kadar gereken nakit tamponu"),
    HEALTH_SCORE("Finansal Sağlık Skoru", "Ödeme disiplini, DTI oranı ve seri rozeti"),
    AI_SHORTCUT("AI Finans Danışmanı", "Gemini analiz özeti ve hızlı erişim kartı"),
    UPCOMING_PAYMENTS("Geciken & Yaklaşan Ödemeler", "Vadesi geçen ve sıradaki taksit listesi");

    companion object {
        fun fromNameSafe(name: String): HomeWidgetId? =
            entries.firstOrNull { it.name == name }

        val DEFAULT_ORDER: List<HomeWidgetConfig> = listOf(
            HomeWidgetConfig(INCOME_FX_STRIP, true),
            HomeWidgetConfig(POLICY_RENEWALS, true),
            HomeWidgetConfig(PAYDAY_BUFFER, true),
            HomeWidgetConfig(HEALTH_SCORE, true),
            HomeWidgetConfig(AI_SHORTCUT, true),
            HomeWidgetConfig(QUICK_ACTIONS, true),
            HomeWidgetConfig(UPCOMING_PAYMENTS, true),
        )
    }
}

@Immutable
data class HomeWidgetConfig(
    val id: HomeWidgetId,
    val visible: Boolean = true,
)

@Immutable
data class ModuleVisibility(
    val showPersonalLedger: Boolean = true,
    val showSavingsAssets: Boolean = true,
    val showAnnualExpenses: Boolean = true,
    val showAiAdvisor: Boolean = true,
    val showVault: Boolean = true,
    val showStockPortfolios: Boolean = true,
)

enum class BillingCycleMode(val labelTr: String, val subtitleTr: String) {
    CALENDAR_MONTH("Takvim Ayı (1'i)", "Her ayın 1'i ile son günü arası"),
    PAYDAY_CYCLE("Maaş Gününe Göre", "Maaş gününden bir sonraki maaş gününe kadar");

    companion object {
        fun fromNameSafe(name: String): BillingCycleMode =
            entries.firstOrNull { it.name == name } ?: CALENDAR_MONTH
    }
}

enum class KkdfDefaultMode(val labelTr: String, val subtitleTr: String) {
    AUTO_BY_CATEGORY("Kategoriye Göre", "Kredi/KMH/Kartta açık, abonelikte kapalı"),
    ALWAYS_ON("Her Zaman Açık", "Yeni borçlarda %15 KKDF + %15 BSMV açık başlar"),
    ALWAYS_OFF("Her Zaman Kapalı", "Yeni borçlarda vergi hesabı kapalı başlar");

    companion object {
        fun fromNameSafe(name: String): KkdfDefaultMode =
            entries.firstOrNull { it.name == name } ?: AUTO_BY_CATEGORY
    }
}

enum class CustomTagColor(
    val key: String,
    val labelTr: String,
    val lightHex: Long,
    val darkHex: Long,
) {
    TEAL("TEAL", "Petrol", 0xFF0E6B6D, 0xFF66D1D4),
    EMERALD("EMERALD", "Zümrüt", 0xFF158062, 0xFF68DFBA),
    NAVY("NAVY", "Lacivert", 0xFF285296, 0xFF8CB4FF),
    AMBER("AMBER", "Kehribar", 0xFFB8700E, 0xFFF5BF61),
    CORAL("CORAL", "Mercan", 0xFFC63838, 0xFFFF8A84),
    PLUM("PLUM", "Mürdüm", 0xFF7B2D7A, 0xFFE39CE2),
    INDIGO("INDIGO", "İndigo", 0xFF454B9E, 0xFFA4ABFF),
    SLATE("SLATE", "Grafit", 0xFF4B5C5E, 0xFFA2B4B6);

    companion object {
        fun fromKeySafe(key: String): CustomTagColor =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: TEAL
    }
}

@Immutable
data class CustomTagItem(
    val name: String,
    val colorKey: String = CustomTagColor.TEAL.key,
) {
    val color: CustomTagColor get() = CustomTagColor.fromKeySafe(colorKey)
}

@Immutable
data class NotificationChannelPrefs(
    val upcomingDue: Boolean = true,
    val overdue: Boolean = true,
    val policyRenewals: Boolean = true,
    val pendingStatements: Boolean = true,
    val weeklyDigestEnabled: Boolean = true,
)

@Immutable
data class QuietHoursPrefs(
    val enabled: Boolean = false,
    val startHour: Int = 22,
    val endHour: Int = 8,
) {
    val formattedRange: String
        get() = String.format(Locale.US, "%02d:00 – %02d:00", startHour.coerceIn(0, 23), endHour.coerceIn(0, 23))
    fun isInQuietHours(hourOfDay: Int): Boolean {
        if (!enabled) return false
        val h = hourOfDay.coerceIn(0, 23)
        val start = startHour.coerceIn(0, 23)
        val end = endHour.coerceIn(0, 23)
        if (start == end) return false
        return if (start < end) {
            h in start until end
        } else {
            // Wraps past midnight (e.g., 22:00 -> 08:00)
            h >= start || h < end
        }
    }

    fun computeDelayUntilQuietEndMillis(nowMillis: Long, bufferMinutes: Int = 5): Long {
        val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val start = startHour.coerceIn(0, 23)
        val end = endHour.coerceIn(0, 23)
        val currentHour = now.get(Calendar.HOUR_OF_DAY)

        val target = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, end)
            set(Calendar.MINUTE, bufferMinutes.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (start > end && currentHour >= start) {
            target.add(Calendar.DAY_OF_YEAR, 1)
        } else if (!target.after(now)) {
            target.add(Calendar.DAY_OF_YEAR, 1)
        }
        return (target.timeInMillis - nowMillis).coerceAtLeast(60_000L)
    }
}

enum class BiometricRelockTimeout(
    val labelTr: String,
    val timeoutMillis: Long,
) {
    IMMEDIATE("Anında", 0L),
    SECONDS_30("30 sn", 30_000L),
    MINUTE_1("1 dk", 60_000L),
    MINUTES_5("5 dk", 300_000L);

    companion object {
        fun fromNameSafe(name: String): BiometricRelockTimeout =
            entries.firstOrNull { it.name == name } ?: IMMEDIATE
    }
}

enum class PrivacyMaskStyle(
    val labelTr: String,
    val token: String,
    val previewTr: String,
) {
    DOTS("Noktalı", "••••", "•••• ₺"),
    ASTERISKS("Yıldızlı", "***", "*** ₺"),
    LABEL("Gizli Etiket", "Gizli", "Gizli");

    companion object {
        fun fromNameSafe(name: String): PrivacyMaskStyle =
            entries.firstOrNull { it.name == name } ?: DOTS
    }
}

enum class AiResponseTone(
    val key: String,
    val labelTr: String,
    val subtitleTr: String,
) {
    CONCISE(
        key = "KISA_NET",
        labelTr = "Kısa & Net",
        subtitleTr = "Özlü, madde başı doğrudan aksiyon odaklı yanıt",
    ),
    DETAILED(
        key = "DETAYLI",
        labelTr = "Detaylı Analiz",
        subtitleTr = "Rakam, gerekçe ve alternatif senaryolu derin analiz",
    ),
    STRICT_COACH(
        key = "SIKI_KOC",
        labelTr = "Sıkı Tasarruf Koçu",
        subtitleTr = "Disiplinli, gereksiz harcamalara karşı net uyarılar",
    );

    companion object {
        fun fromKeySafe(key: String): AiResponseTone =
            entries.firstOrNull { it.key == key || it.name == key } ?: CONCISE
    }
}

enum class AppIconStyle(
    val key: String,
    val titleTr: String,
    val subtitleTr: String,
    val aliasClassName: String?,
    val isStealth: Boolean = false,
) {
    DEFAULT("default", "VadePlan Klasik", "Petrol & altın kalkan", "com.example.LauncherDefault"),
    OBSIDIAN_GOLD("obsidian", "Obsidyen & Altın", "Lüks siyah kasa", "com.example.LauncherObsidian"),
    EMERALD_VAULT("emerald", "Zümrüt Kasa", "Canlı zümrüt vurgu", "com.example.LauncherEmerald"),
    BOSPHORUS_NAVY("navy", "Boğaz Laciverti", "Kurumsal finans", "com.example.LauncherNavy"),
    STEALTH_CALC("stealth_calc", "Gizli Hesap", "Hesap makinesi kamuflajı", "com.example.LauncherCalc", isStealth = true),
    STEALTH_NOTES("stealth_notes", "Gizli Notlar", "Not defteri kamuflajı", "com.example.LauncherNotes", isStealth = true),
    CUSTOM_GALLERY("custom_gallery", "Özel İkon (Galeri)", "Kendi seçtiğiniz görsel", null);

    companion object {
        fun fromKeySafe(key: String?): AppIconStyle =
            entries.firstOrNull { it.key == key || it.name == key } ?: DEFAULT
    }
}

@Immutable
data class PersonalizationPreferences(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val accentPalette: AccentPalette = AccentPalette.PETROL_EMERALD,
    val useDynamicColor: Boolean = false,
    val uiDensity: UiDensity = UiDensity.STANDARD,
    val fontScale: FontScaleOption = FontScaleOption.STANDARD,
    val showDecimals: Boolean = true,
    val secondaryCurrency: SecondaryReferenceCurrency = SecondaryReferenceCurrency.NONE,

    val startupDestination: StartupDestination = StartupDestination.HOME,
    val defaultFinanceSegmentName: String = "DEBTS",
    val lastVisitedTabName: String = "HOME",
    val lastVisitedSegmentName: String = "DEBTS",
    val homeWidgets: List<HomeWidgetConfig> = HomeWidgetId.DEFAULT_ORDER,
    val moduleVisibility: ModuleVisibility = ModuleVisibility(),

    val billingCycleMode: BillingCycleMode = BillingCycleMode.CALENDAR_MONTH,
    val dtiWarningPercent: Int = 40,
    val dtiCriticalPercent: Int = 60,
    val defaultSimulatorStrategy: PayoffStrategy = PayoffStrategy.AVALANCHE,
    val defaultDebtCategory: DebtCategory = DebtCategory.LOAN,
    val kkdfDefaultMode: KkdfDefaultMode = KkdfDefaultMode.AUTO_BY_CATEGORY,
    val customTags: List<CustomTagItem> = emptyList(),
    val favoriteInstitutions: List<String> = DEFAULT_FAVORITE_INSTITUTIONS,

    val notificationChannels: NotificationChannelPrefs = NotificationChannelPrefs(),
    val quietHours: QuietHoursPrefs = QuietHoursPrefs(),

    val biometricRelockTimeout: BiometricRelockTimeout = BiometricRelockTimeout.IMMEDIATE,
    val privacyMaskStyle: PrivacyMaskStyle = PrivacyMaskStyle.DOTS,
    val screenshotProtectionEnabled: Boolean = false,
    val lastBackupTimestampMillis: Long = 0L,

    val aiResponseTone: AiResponseTone = AiResponseTone.CONCISE,
    val defaultAiFocus: AiAdviceFocus = AiAdviceFocus.OVERALL,
    val goldSpreadPercent: Double = 0.0,
    val animationsEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val customPaydayOfMonth: Int? = null,
    val appIconStyle: AppIconStyle = AppIconStyle.DEFAULT,
    val customAppName: String = "",
    val customAppIconPath: String = "",
) {
    val effectiveAppName: String
        get() = customAppName.trim().ifBlank {
            when (appIconStyle) {
                AppIconStyle.STEALTH_CALC -> "Hesaplarım"
                AppIconStyle.STEALTH_NOTES -> "Notlarım"
                else -> "VadePlan"
            }
        }
    fun isHomeWidgetVisible(id: HomeWidgetId): Boolean {
        val cfg = homeWidgets.firstOrNull { it.id == id }
        val baseVisible = cfg?.visible ?: true
        if (!baseVisible) return false
        return when (id) {
            HomeWidgetId.AI_SHORTCUT -> moduleVisibility.showAiAdvisor
            HomeWidgetId.POLICY_RENEWALS -> moduleVisibility.showAnnualExpenses
            else -> true
        }
    }

    fun resolveKkdfForCategory(category: DebtCategory): Boolean = when (kkdfDefaultMode) {
        KkdfDefaultMode.AUTO_BY_CATEGORY ->
            com.example.data.InterestCalculator.defaultIncludeKkdfBsmv(category)
        KkdfDefaultMode.ALWAYS_ON -> true
        KkdfDefaultMode.ALWAYS_OFF -> false
    }

    fun customTagColorOrNull(tagName: String): CustomTagColor? {
        val needle = tagName.trim().removePrefix("#").lowercase()
        return customTags.firstOrNull { it.name.lowercase() == needle }?.color
    }

    /**
     * Serializes ONLY non-sensitive personalization preferences for JSON v4 backup.
     * Security flags (biometricLock, biometricRelockTimeout, screenshotProtection, API key)
     * are strictly excluded.
     */
    fun toBackupJson(): JSONObject = JSONObject().apply {
        put("themeMode", themeMode.name)
        put("accentPalette", accentPalette.name)
        put("useDynamicColor", useDynamicColor)
        put("uiDensity", uiDensity.name)
        put("fontScale", fontScale.name)
        put("showDecimals", showDecimals)
        put("secondaryCurrency", secondaryCurrency.name)

        put("startupDestination", startupDestination.name)
        put("defaultFinanceSegmentName", defaultFinanceSegmentName)
        put("homeWidgets", serializeHomeWidgets(homeWidgets))
        put(
            "moduleVisibility",
            JSONObject().apply {
                put("showPersonalLedger", moduleVisibility.showPersonalLedger)
                put("showSavingsAssets", moduleVisibility.showSavingsAssets)
                put("showAnnualExpenses", moduleVisibility.showAnnualExpenses)
                put("showAiAdvisor", moduleVisibility.showAiAdvisor)
                put("showVault", moduleVisibility.showVault)
                put("showStockPortfolios", moduleVisibility.showStockPortfolios)
            },
        )

        put("billingCycleMode", billingCycleMode.name)
        put("dtiWarningPercent", dtiWarningPercent)
        put("dtiCriticalPercent", dtiCriticalPercent)
        put("defaultSimulatorStrategy", defaultSimulatorStrategy.name)
        put("defaultDebtCategory", defaultDebtCategory.name)
        put("kkdfDefaultMode", kkdfDefaultMode.name)
        put("customTags", serializeCustomTags(customTags))
        put("favoriteInstitutions", JSONArray().apply { favoriteInstitutions.forEach { put(it) } })

        put(
            "notificationChannels",
            JSONObject().apply {
                put("upcomingDue", notificationChannels.upcomingDue)
                put("overdue", notificationChannels.overdue)
                put("policyRenewals", notificationChannels.policyRenewals)
                put("pendingStatements", notificationChannels.pendingStatements)
                put("weeklyDigestEnabled", notificationChannels.weeklyDigestEnabled)
            },
        )
        put(
            "quietHours",
            JSONObject().apply {
                put("enabled", quietHours.enabled)
                put("startHour", quietHours.startHour)
                put("endHour", quietHours.endHour)
            },
        )
        put("privacyMaskStyle", privacyMaskStyle.name)
        put("aiResponseTone", aiResponseTone.key)
        put("defaultAiFocus", defaultAiFocus.key)
        put("goldSpreadPercent", goldSpreadPercent)
        put("animationsEnabled", animationsEnabled)
        put("hapticsEnabled", hapticsEnabled)
        if (customPaydayOfMonth != null && customPaydayOfMonth in 1..31) {
            put("customPaydayOfMonth", customPaydayOfMonth)
        }
        put("appIconStyle", appIconStyle.key)
        if (customAppName.isNotBlank()) {
            put("customAppName", customAppName.trim().take(24))
        }
    }

    companion object {
        val DEFAULT_FAVORITE_INSTITUTIONS: List<String> = listOf(
            "Garanti BBVA",
            "İş Bankası",
            "Yapı Kredi",
            "Akbank",
            "Ziraat Bankası",
            "QNB",
            "Enpara",
            "VakıfBank",
        )

        fun normalizeHomeWidgets(raw: List<HomeWidgetConfig>): List<HomeWidgetConfig> {
            val seen = LinkedHashSet<HomeWidgetId>()
            val out = mutableListOf<HomeWidgetConfig>()
            raw.forEach { cfg ->
                if (seen.add(cfg.id)) {
                    out.add(cfg)
                }
            }
            HomeWidgetId.DEFAULT_ORDER.forEach { def ->
                if (seen.add(def.id)) {
                    out.add(def)
                }
            }
            return out
        }

        fun serializeHomeWidgets(widgets: List<HomeWidgetConfig>): JSONArray = JSONArray().apply {
            normalizeHomeWidgets(widgets).forEach { w ->
                put(
                    JSONObject().apply {
                        put("id", w.id.name)
                        put("visible", w.visible)
                    },
                )
            }
        }

        fun parseHomeWidgets(arr: JSONArray?): List<HomeWidgetConfig> {
            if (arr == null || arr.length() == 0) return HomeWidgetId.DEFAULT_ORDER
            val parsed = mutableListOf<HomeWidgetConfig>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = HomeWidgetId.fromNameSafe(obj.optString("id", "")) ?: continue
                parsed.add(HomeWidgetConfig(id = id, visible = obj.optBoolean("visible", true)))
            }
            return normalizeHomeWidgets(parsed)
        }

        fun serializeCustomTags(tags: List<CustomTagItem>): JSONArray = JSONArray().apply {
            tags.forEach { tag ->
                put(
                    JSONObject().apply {
                        put("name", tag.name)
                        put("colorKey", tag.colorKey)
                    },
                )
            }
        }

        fun parseCustomTags(arr: JSONArray?): List<CustomTagItem> {
            if (arr == null || arr.length() == 0) return emptyList()
            val out = mutableListOf<CustomTagItem>()
            val seen = HashSet<String>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val cleanName = obj.optString("name", "").trim().removePrefix("#").trim()
                if (cleanName.isNotBlank() && seen.add(cleanName.lowercase())) {
                    val colorKey = CustomTagColor.fromKeySafe(obj.optString("colorKey", "")).key
                    out.add(CustomTagItem(name = cleanName, colorKey = colorKey))
                }
            }
            return out
        }

        fun fromBackupJson(obj: JSONObject): PersonalizationPreferences {
            val warnRaw = obj.optInt("dtiWarningPercent", 40).coerceIn(20, 75)
            val critRaw = obj.optInt("dtiCriticalPercent", 60).coerceIn(warnRaw + 10, 95)
            val mvObj = obj.optJSONObject("moduleVisibility")
            val ncObj = obj.optJSONObject("notificationChannels")
            val qhObj = obj.optJSONObject("quietHours")
            val instArr = obj.optJSONArray("favoriteInstitutions")
            val institutions = if (instArr != null) {
                buildList {
                    val seen = HashSet<String>()
                    for (i in 0 until instArr.length()) {
                        val s = instArr.optString(i, "").trim()
                        if (s.isNotBlank() && seen.add(s.lowercase())) add(s)
                    }
                }
            } else {
                DEFAULT_FAVORITE_INSTITUTIONS
            }
            val stratName = obj.optString("defaultSimulatorStrategy", PayoffStrategy.AVALANCHE.name)
            val strategy = PayoffStrategy.entries.firstOrNull { it.name == stratName } ?: PayoffStrategy.AVALANCHE

            return PersonalizationPreferences(
                themeMode = AppThemeMode.fromNameSafe(obj.optString("themeMode", AppThemeMode.SYSTEM.name)),
                accentPalette = AccentPalette.fromNameSafe(obj.optString("accentPalette", AccentPalette.PETROL_EMERALD.name)),
                useDynamicColor = obj.optBoolean("useDynamicColor", false),
                uiDensity = UiDensity.fromNameSafe(obj.optString("uiDensity", UiDensity.STANDARD.name)),
                fontScale = FontScaleOption.fromNameSafe(obj.optString("fontScale", FontScaleOption.STANDARD.name)),
                showDecimals = obj.optBoolean("showDecimals", true),
                secondaryCurrency = SecondaryReferenceCurrency.fromNameSafe(
                    obj.optString("secondaryCurrency", SecondaryReferenceCurrency.NONE.name),
                ),
                startupDestination = StartupDestination.fromNameSafe(
                    obj.optString("startupDestination", StartupDestination.HOME.name),
                ),
                defaultFinanceSegmentName = obj.optString("defaultFinanceSegmentName", "DEBTS"),
                homeWidgets = parseHomeWidgets(obj.optJSONArray("homeWidgets")),
                moduleVisibility = ModuleVisibility(
                    showPersonalLedger = mvObj?.optBoolean("showPersonalLedger", true) ?: true,
                    showSavingsAssets = mvObj?.optBoolean("showSavingsAssets", true) ?: true,
                    showAnnualExpenses = mvObj?.optBoolean("showAnnualExpenses", true) ?: true,
                    showAiAdvisor = mvObj?.optBoolean("showAiAdvisor", true) ?: true,
                    showVault = mvObj?.optBoolean("showVault", true) ?: true,
                    showStockPortfolios = mvObj?.optBoolean("showStockPortfolios", true) ?: true,
                ),
                billingCycleMode = BillingCycleMode.fromNameSafe(
                    obj.optString("billingCycleMode", BillingCycleMode.CALENDAR_MONTH.name),
                ),
                dtiWarningPercent = warnRaw,
                dtiCriticalPercent = critRaw,
                defaultSimulatorStrategy = strategy,
                defaultDebtCategory = DebtCategory.fromNameSafe(
                    obj.optString("defaultDebtCategory", DebtCategory.LOAN.name),
                ),
                kkdfDefaultMode = KkdfDefaultMode.fromNameSafe(
                    obj.optString("kkdfDefaultMode", KkdfDefaultMode.AUTO_BY_CATEGORY.name),
                ),
                customTags = parseCustomTags(obj.optJSONArray("customTags")),
                favoriteInstitutions = institutions,
                notificationChannels = NotificationChannelPrefs(
                    upcomingDue = ncObj?.optBoolean("upcomingDue", true) ?: true,
                    overdue = ncObj?.optBoolean("overdue", true) ?: true,
                    policyRenewals = ncObj?.optBoolean("policyRenewals", true) ?: true,
                    pendingStatements = ncObj?.optBoolean("pendingStatements", true) ?: true,
                    weeklyDigestEnabled = ncObj?.optBoolean("weeklyDigestEnabled", true) ?: true,
                ),
                quietHours = QuietHoursPrefs(
                    enabled = qhObj?.optBoolean("enabled", false) ?: false,
                    startHour = qhObj?.optInt("startHour", 22)?.coerceIn(0, 23) ?: 22,
                    endHour = qhObj?.optInt("endHour", 8)?.coerceIn(0, 23) ?: 8,
                ),
                privacyMaskStyle = PrivacyMaskStyle.fromNameSafe(
                    obj.optString("privacyMaskStyle", PrivacyMaskStyle.DOTS.name),
                ),
                aiResponseTone = AiResponseTone.fromKeySafe(
                    obj.optString("aiResponseTone", AiResponseTone.CONCISE.key),
                ),
                defaultAiFocus = AiAdviceFocus.fromKeySafe(
                    obj.optString("defaultAiFocus", AiAdviceFocus.OVERALL.key),
                ),
                goldSpreadPercent = obj.optDouble("goldSpreadPercent", 0.0).let {
                    if (it.isNaN()) 0.0 else it.coerceIn(-10.0, 15.0)
                },
                animationsEnabled = obj.optBoolean("animationsEnabled", true),
                hapticsEnabled = obj.optBoolean("hapticsEnabled", true),
                customPaydayOfMonth = if (obj.has("customPaydayOfMonth") && !obj.isNull("customPaydayOfMonth")) {
                    obj.optInt("customPaydayOfMonth").takeIf { it in 1..31 }
                } else {
                    null
                },
                appIconStyle = AppIconStyle.fromKeySafe(obj.optString("appIconStyle", AppIconStyle.DEFAULT.key)),
                customAppName = obj.optString("customAppName", "").trim().take(24),
            )
        }
    }
}
