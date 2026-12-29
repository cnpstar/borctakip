package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.PayoffStrategy
import com.example.data.model.AccentPalette
import com.example.data.model.AiResponseTone
import com.example.data.model.AppIconStyle
import com.example.data.model.AppThemeMode
import com.example.data.model.BillingCycleMode
import com.example.data.model.BiometricRelockTimeout
import com.example.data.model.CachedExchangeRates
import com.example.data.model.CustomTagItem
import com.example.data.model.DebtCategory
import com.example.data.model.ExtendedPreferences
import com.example.data.model.FontScaleOption
import com.example.data.model.HomeWidgetConfig
import com.example.data.model.HomeWidgetId
import com.example.data.model.ModuleVisibility
import com.example.data.model.NotificationChannelPrefs
import com.example.data.model.PersonalizationPreferences
import com.example.data.model.PrivacyMaskStyle
import com.example.data.model.QuietHoursPrefs
import com.example.data.model.ReminderSettings
import com.example.data.model.SecondaryReferenceCurrency
import com.example.data.model.SecurityPreferences
import com.example.data.model.StartupDestination
import com.example.data.model.UiDensity
import com.example.data.network.AiAdviceFocus
import com.example.security.CryptoVault
import com.example.security.SecretDecryptResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray

enum class GeminiRiskProfile(
    val key: String,
    val titleTr: String,
    val subtitleTr: String,
) {
    CONSERVATIVE(
        key = "TEMKINLI",
        titleTr = "Temkinli",
        subtitleTr = "Önce acil nakit tamponu ve düşük riskli güvenli plan",
    ),
    BALANCED(
        key = "DENGELI",
        titleTr = "Dengeli",
        subtitleTr = "Borç kapatma, nakit tamponu ve birikim dengesi",
    ),
    AGGRESSIVE_PAYOFF(
        key = "HIZLI_KAPATMA",
        titleTr = "Hızlı Borç Kapatma",
        subtitleTr = "Yüksek faizli borçlara maksimum erken ödeme odağı",
    );

    companion object {
        fun fromKeySafe(key: String): GeminiRiskProfile =
            entries.firstOrNull { it.key == key } ?: BALANCED
    }
}

data class GeminiPreferences(
    val apiKey: String = "",
    val modelName: String = DEFAULT_GEMINI_MODEL,
    val availableModels: List<String> = emptyList(),
    val cachedReportJson: String = "",
    val cachedReportTimestampMillis: Long = 0L,
    val cachedReportFocus: String = "",
    val userProfileNote: String = "",
    val riskProfile: GeminiRiskProfile = GeminiRiskProfile.BALANCED,
) {
    val hasApiKey: Boolean get() = apiKey.isNotBlank()
    val hasCustomProfile: Boolean get() = userProfileNote.isNotBlank() || riskProfile != GeminiRiskProfile.BALANCED

    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash"
    }
}

data class WebSyncPreferences(
    val appCode: String = "",
    val encryptedTotpSecret: String = "",
    val encryptedDeviceToken: String = "",
    val webAccessEnabled: Boolean = false,
    val linkedEmail: String = "",
    val lastSyncAtMillis: Long = 0L,
    val lastPullAtMillis: Long = 0L,
    val syncIdMapJson: String = "{}",
    val baseUrlOverride: String = "",
) {
    val isRegistered: Boolean
        get() = appCode.isNotBlank() && encryptedDeviceToken.isNotBlank()
}

private val Context.vadePlanDataStore by preferencesDataStore(name = "vadeplan_reminder_prefs")

class ReminderPreferences(
    private val context: Context,
    private val cryptoVault: CryptoVault = CryptoVault(),
) {
    private object Keys {
        val ENABLED = booleanPreferencesKey("reminders_enabled")
        val DEFAULT_DAYS_BEFORE = intPreferencesKey("default_days_before")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")

        val FX_USD_TRY = doublePreferencesKey("fx_usd_try")
        val FX_EUR_TRY = doublePreferencesKey("fx_eur_try")
        val FX_GOLD_GRAM_TRY = doublePreferencesKey("fx_gold_gram_try")
        val FX_SILVER_GRAM_TRY = doublePreferencesKey("fx_silver_gram_try")
        val FX_PLATINUM_GRAM_TRY = doublePreferencesKey("fx_platinum_gram_try")
        val FX_DATE = stringPreferencesKey("fx_date_label")
        val FX_SOURCE = stringPreferencesKey("fx_source_label")
        val FX_GOLD_SOURCE = stringPreferencesKey("fx_gold_source_label")

        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock_enabled")
        val PRIVACY_MODE = booleanPreferencesKey("privacy_mode_enabled")

        val THEME_MODE = stringPreferencesKey("app_theme_mode")
        val WEEKLY_DIGEST_ENABLED = booleanPreferencesKey("weekly_digest_enabled")
        val CUSTOM_PAYDAY_DAY = intPreferencesKey("custom_payday_of_month")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val DEMO_MODE_ACTIVE = booleanPreferencesKey("demo_mode_active")

        val GEMINI_API_KEY = stringPreferencesKey("gemini_user_api_key")
        val GEMINI_MODEL = stringPreferencesKey("gemini_selected_model")
        val GEMINI_AVAILABLE_MODELS = stringPreferencesKey("gemini_available_models_csv")
        val GEMINI_CACHED_REPORT = stringPreferencesKey("gemini_cached_report_json")
        val GEMINI_CACHED_TS = longPreferencesKey("gemini_cached_report_ts")
        val GEMINI_CACHED_FOCUS = stringPreferencesKey("gemini_cached_report_focus")
        val GEMINI_USER_PROFILE_NOTE = stringPreferencesKey("gemini_user_profile_note")
        val GEMINI_RISK_PROFILE = stringPreferencesKey("gemini_risk_profile")

        // Personalization Preferences (100% backward compatible defaults)
        val ACCENT_PALETTE = stringPreferencesKey("pref_accent_palette")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("pref_use_dynamic_color")
        val UI_DENSITY = stringPreferencesKey("pref_ui_density")
        val FONT_SCALE = stringPreferencesKey("pref_font_scale")
        val SHOW_DECIMALS = booleanPreferencesKey("pref_show_decimals")
        val SECONDARY_CURRENCY = stringPreferencesKey("pref_secondary_currency")

        val STARTUP_DESTINATION = stringPreferencesKey("pref_startup_destination")
        val DEFAULT_FINANCE_SEGMENT = stringPreferencesKey("pref_default_finance_segment")
        val LAST_VISITED_TAB = stringPreferencesKey("pref_last_visited_tab")
        val LAST_VISITED_SEGMENT = stringPreferencesKey("pref_last_visited_segment")
        val HOME_WIDGETS_JSON = stringPreferencesKey("pref_home_widgets_json")
        val SHOW_PERSONAL_LEDGER = booleanPreferencesKey("pref_mod_personal_ledger")
        val SHOW_SAVINGS_ASSETS = booleanPreferencesKey("pref_mod_savings_assets")
        val SHOW_ANNUAL_EXPENSES = booleanPreferencesKey("pref_mod_annual_expenses")
        val SHOW_AI_ADVISOR = booleanPreferencesKey("pref_mod_ai_advisor")
        val SHOW_VAULT = booleanPreferencesKey("pref_mod_vault")
        val SHOW_STOCK_PORTFOLIOS = booleanPreferencesKey("pref_mod_stock_portfolios")
        val GOLD_SPREAD_PERCENT = doublePreferencesKey("pref_gold_spread_percent")

        val BILLING_CYCLE_MODE = stringPreferencesKey("pref_billing_cycle_mode")
        val DTI_WARNING_PERCENT = intPreferencesKey("pref_dti_warning_pct")
        val DTI_CRITICAL_PERCENT = intPreferencesKey("pref_dti_critical_pct")
        val DEFAULT_SIM_STRATEGY = stringPreferencesKey("pref_default_sim_strategy")
        val DEFAULT_DEBT_CATEGORY = stringPreferencesKey("pref_default_debt_category")
        val CUSTOM_TAGS_JSON = stringPreferencesKey("pref_custom_tags_json")
        val FAVORITE_INSTITUTIONS_JSON = stringPreferencesKey("pref_favorite_institutions_json")

        val NOTIF_UPCOMING = booleanPreferencesKey("pref_notif_upcoming")
        val NOTIF_OVERDUE = booleanPreferencesKey("pref_notif_overdue")
        val NOTIF_POLICY = booleanPreferencesKey("pref_notif_policy")
        val NOTIF_PENDING_STATEMENT = booleanPreferencesKey("pref_notif_pending_statement")
        val QUIET_HOURS_ENABLED = booleanPreferencesKey("pref_quiet_hours_enabled")
        val QUIET_START_HOUR = intPreferencesKey("pref_quiet_start_hour")
        val QUIET_END_HOUR = intPreferencesKey("pref_quiet_end_hour")

        val BIOMETRIC_RELOCK_TIMEOUT = stringPreferencesKey("pref_biometric_relock_timeout")
        val PRIVACY_MASK_STYLE = stringPreferencesKey("pref_privacy_mask_style")
        val SCREENSHOT_PROTECTION = booleanPreferencesKey("pref_screenshot_protection")
        val LAST_BACKUP_TS = longPreferencesKey("pref_last_backup_ts")

        val AI_RESPONSE_TONE = stringPreferencesKey("pref_ai_response_tone")
        val DEFAULT_AI_FOCUS = stringPreferencesKey("pref_default_ai_focus")
        val PREF_ANIMATIONS_ENABLED = booleanPreferencesKey("pref_animations_enabled")
        val PREF_HAPTICS_ENABLED = booleanPreferencesKey("pref_haptics_enabled")
        val PREF_APP_ICON_STYLE = stringPreferencesKey("pref_app_icon_style")
        val PREF_CUSTOM_APP_NAME = stringPreferencesKey("pref_custom_app_name")
        val PREF_CUSTOM_APP_ICON_PATH = stringPreferencesKey("pref_custom_app_icon_path")

        // Web Access & Cloud Sync Preferences (secrets stored encrypted via SecretCipher)
        val WEB_SYNC_APP_CODE = stringPreferencesKey("web_sync_app_code")
        val WEB_SYNC_TOTP_SECRET_ENC = stringPreferencesKey("web_sync_totp_secret_enc")
        val WEB_SYNC_DEVICE_TOKEN_ENC = stringPreferencesKey("web_sync_device_token_enc")
        val WEB_SYNC_ENABLED = booleanPreferencesKey("web_sync_enabled")
        val WEB_SYNC_LINKED_EMAIL = stringPreferencesKey("web_sync_linked_email")
        val WEB_SYNC_LAST_SYNC_MS = longPreferencesKey("web_sync_last_sync_ms")
        val WEB_SYNC_LAST_PULL_MS = longPreferencesKey("web_sync_last_pull_ms")
        val WEB_SYNC_ID_MAP_JSON = stringPreferencesKey("web_sync_id_map_json")
        val WEB_SYNC_BASE_URL_OVERRIDE = stringPreferencesKey("web_sync_base_url_override")
    }

    val settingsFlow: Flow<ReminderSettings> = context.vadePlanDataStore.data.map { prefs ->
        ReminderSettings(
            enabled = prefs[Keys.ENABLED] ?: true,
            defaultDaysBefore = prefs[Keys.DEFAULT_DAYS_BEFORE] ?: 3,
            reminderHour = prefs[Keys.REMINDER_HOUR] ?: 9,
            reminderMinute = prefs[Keys.REMINDER_MINUTE] ?: 0,
        )
    }.distinctUntilChanged()

    val securityPrefsFlow: Flow<SecurityPreferences> = context.vadePlanDataStore.data.map { prefs ->
        SecurityPreferences(
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK] ?: false,
            privacyModeEnabled = prefs[Keys.PRIVACY_MODE] ?: false,
        )
    }.distinctUntilChanged()

    val extendedPrefsFlow: Flow<ExtendedPreferences> = context.vadePlanDataStore.data.map { prefs ->
        val rawPayday = prefs[Keys.CUSTOM_PAYDAY_DAY] ?: 0
        ExtendedPreferences(
            themeMode = AppThemeMode.fromNameSafe(prefs[Keys.THEME_MODE] ?: AppThemeMode.SYSTEM.name),
            weeklyDigestEnabled = prefs[Keys.WEEKLY_DIGEST_ENABLED] ?: true,
            customPaydayOfMonth = rawPayday.takeIf { it in 1..31 },
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            demoModeActive = prefs[Keys.DEMO_MODE_ACTIVE] ?: false,
        )
    }.distinctUntilChanged()

    val personalizationFlow: Flow<PersonalizationPreferences> = context.vadePlanDataStore.data.map { prefs ->
        val homeWidgets = runCatching {
            val raw = prefs[Keys.HOME_WIDGETS_JSON]
            if (raw.isNullOrBlank()) HomeWidgetId.DEFAULT_ORDER
            else PersonalizationPreferences.parseHomeWidgets(JSONArray(raw))
        }.getOrDefault(HomeWidgetId.DEFAULT_ORDER)

        val customTags = runCatching {
            val raw = prefs[Keys.CUSTOM_TAGS_JSON]
            if (raw.isNullOrBlank()) emptyList()
            else PersonalizationPreferences.parseCustomTags(JSONArray(raw))
        }.getOrDefault(emptyList())

        val favoriteInstitutions = runCatching {
            val raw = prefs[Keys.FAVORITE_INSTITUTIONS_JSON]
            if (raw == null) {
                PersonalizationPreferences.DEFAULT_FAVORITE_INSTITUTIONS
            } else {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val s = arr.optString(i, "").trim()
                        if (s.isNotBlank()) add(s)
                    }
                }
            }
        }.getOrDefault(PersonalizationPreferences.DEFAULT_FAVORITE_INSTITUTIONS)

        val warnPct = (prefs[Keys.DTI_WARNING_PERCENT] ?: 40).coerceIn(20, 75)
        val critPct = (prefs[Keys.DTI_CRITICAL_PERCENT] ?: 60).coerceIn(warnPct + 10, 95)
        val stratName = prefs[Keys.DEFAULT_SIM_STRATEGY] ?: PayoffStrategy.AVALANCHE.name
        val strategy = PayoffStrategy.entries.firstOrNull { it.name == stratName } ?: PayoffStrategy.AVALANCHE

        PersonalizationPreferences(
            themeMode = AppThemeMode.fromNameSafe(prefs[Keys.THEME_MODE] ?: AppThemeMode.SYSTEM.name),
            accentPalette = AccentPalette.fromNameSafe(prefs[Keys.ACCENT_PALETTE] ?: AccentPalette.PETROL_EMERALD.name),
            useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: false,
            uiDensity = UiDensity.fromNameSafe(prefs[Keys.UI_DENSITY] ?: UiDensity.STANDARD.name),
            fontScale = FontScaleOption.fromNameSafe(prefs[Keys.FONT_SCALE] ?: FontScaleOption.STANDARD.name),
            showDecimals = prefs[Keys.SHOW_DECIMALS] ?: true,
            secondaryCurrency = SecondaryReferenceCurrency.fromNameSafe(
                prefs[Keys.SECONDARY_CURRENCY] ?: SecondaryReferenceCurrency.NONE.name,
            ),
            startupDestination = StartupDestination.fromNameSafe(
                prefs[Keys.STARTUP_DESTINATION] ?: StartupDestination.HOME.name,
            ),
            defaultFinanceSegmentName = prefs[Keys.DEFAULT_FINANCE_SEGMENT] ?: "DEBTS",
            lastVisitedTabName = prefs[Keys.LAST_VISITED_TAB] ?: "HOME",
            lastVisitedSegmentName = prefs[Keys.LAST_VISITED_SEGMENT] ?: "DEBTS",
            homeWidgets = homeWidgets,
            moduleVisibility = ModuleVisibility(
                showPersonalLedger = prefs[Keys.SHOW_PERSONAL_LEDGER] ?: true,
                showSavingsAssets = prefs[Keys.SHOW_SAVINGS_ASSETS] ?: true,
                showAnnualExpenses = prefs[Keys.SHOW_ANNUAL_EXPENSES] ?: true,
                showAiAdvisor = prefs[Keys.SHOW_AI_ADVISOR] ?: true,
                showVault = prefs[Keys.SHOW_VAULT] ?: true,
                showStockPortfolios = prefs[Keys.SHOW_STOCK_PORTFOLIOS] ?: true,
            ),
            billingCycleMode = BillingCycleMode.fromNameSafe(
                prefs[Keys.BILLING_CYCLE_MODE] ?: BillingCycleMode.CALENDAR_MONTH.name,
            ),
            dtiWarningPercent = warnPct,
            dtiCriticalPercent = critPct,
            defaultSimulatorStrategy = strategy,
            defaultDebtCategory = DebtCategory.fromNameSafe(
                prefs[Keys.DEFAULT_DEBT_CATEGORY] ?: DebtCategory.LOAN.name,
            ),
            customTags = customTags,
            favoriteInstitutions = favoriteInstitutions,
            notificationChannels = NotificationChannelPrefs(
                upcomingDue = prefs[Keys.NOTIF_UPCOMING] ?: true,
                overdue = prefs[Keys.NOTIF_OVERDUE] ?: true,
                policyRenewals = prefs[Keys.NOTIF_POLICY] ?: true,
                pendingStatements = prefs[Keys.NOTIF_PENDING_STATEMENT] ?: true,
                weeklyDigestEnabled = prefs[Keys.WEEKLY_DIGEST_ENABLED] ?: true,
            ),
            quietHours = QuietHoursPrefs(
                enabled = prefs[Keys.QUIET_HOURS_ENABLED] ?: false,
                startHour = (prefs[Keys.QUIET_START_HOUR] ?: 22).coerceIn(0, 23),
                endHour = (prefs[Keys.QUIET_END_HOUR] ?: 8).coerceIn(0, 23),
            ),
            biometricRelockTimeout = BiometricRelockTimeout.fromNameSafe(
                prefs[Keys.BIOMETRIC_RELOCK_TIMEOUT] ?: BiometricRelockTimeout.IMMEDIATE.name,
            ),
            privacyMaskStyle = PrivacyMaskStyle.fromNameSafe(
                prefs[Keys.PRIVACY_MASK_STYLE] ?: PrivacyMaskStyle.DOTS.name,
            ),
            screenshotProtectionEnabled = prefs[Keys.SCREENSHOT_PROTECTION] ?: false,
            lastBackupTimestampMillis = prefs[Keys.LAST_BACKUP_TS] ?: 0L,
            aiResponseTone = AiResponseTone.fromKeySafe(
                prefs[Keys.AI_RESPONSE_TONE] ?: AiResponseTone.CONCISE.key,
            ),
            defaultAiFocus = AiAdviceFocus.fromKeySafe(
                prefs[Keys.DEFAULT_AI_FOCUS] ?: AiAdviceFocus.OVERALL.key,
            ),
            goldSpreadPercent = (prefs[Keys.GOLD_SPREAD_PERCENT] ?: 0.0).coerceIn(-10.0, 15.0),
            animationsEnabled = prefs[Keys.PREF_ANIMATIONS_ENABLED] ?: true,
            hapticsEnabled = prefs[Keys.PREF_HAPTICS_ENABLED] ?: true,
            customPaydayOfMonth = (prefs[Keys.CUSTOM_PAYDAY_DAY] ?: 0).takeIf { it in 1..31 },
            appIconStyle = AppIconStyle.fromKeySafe(prefs[Keys.PREF_APP_ICON_STYLE]),
            customAppName = prefs[Keys.PREF_CUSTOM_APP_NAME].orEmpty().trim().take(24),
            customAppIconPath = prefs[Keys.PREF_CUSTOM_APP_ICON_PATH].orEmpty(),
        )
    }.distinctUntilChanged()

    val cachedRatesFlow: Flow<CachedExchangeRates?> = context.vadePlanDataStore.data.map { prefs ->
        val usd = prefs[Keys.FX_USD_TRY]
        val eur = prefs[Keys.FX_EUR_TRY]
        val goldGram = prefs[Keys.FX_GOLD_GRAM_TRY]?.takeIf { it > 0.0 }
        val silverGram = prefs[Keys.FX_SILVER_GRAM_TRY]?.takeIf { it > 0.0 }
        val platinumGram = prefs[Keys.FX_PLATINUM_GRAM_TRY]?.takeIf { it > 0.0 }
        if (usd != null && eur != null && usd > 0.0 && eur > 0.0) {
            CachedExchangeRates(
                usdToTry = usd,
                eurToTry = eur,
                goldGramTry = goldGram,
                silverGramTry = silverGram,
                platinumGramTry = platinumGram,
                rateDateLabel = prefs[Keys.FX_DATE].orEmpty(),
                sourceLabel = prefs[Keys.FX_SOURCE].orEmpty(),
                goldSourceLabel = prefs[Keys.FX_GOLD_SOURCE].orEmpty(),
            )
        } else {
            null
        }
    }.distinctUntilChanged()

    suspend fun getSettingsOnce(): ReminderSettings = settingsFlow.first()

    suspend fun getExtendedPrefsOnce(): ExtendedPreferences = extendedPrefsFlow.first()

    suspend fun getPersonalizationOnce(): PersonalizationPreferences = personalizationFlow.first()

    suspend fun getCachedRatesOnce(): CachedExchangeRates? = cachedRatesFlow.first()

    suspend fun updateSettings(settings: ReminderSettings) {
        context.vadePlanDataStore.edit { prefs ->
            prefs[Keys.ENABLED] = settings.enabled
            prefs[Keys.DEFAULT_DAYS_BEFORE] = settings.defaultDaysBefore.coerceIn(0, 14)
            prefs[Keys.REMINDER_HOUR] = settings.reminderHour.coerceIn(0, 23)
            prefs[Keys.REMINDER_MINUTE] = settings.reminderMinute.coerceIn(0, 59)
        }
    }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        context.vadePlanDataStore.edit { prefs -> prefs[Keys.BIOMETRIC_LOCK] = enabled }
    }

    suspend fun setPrivacyModeEnabled(enabled: Boolean) {
        context.vadePlanDataStore.edit { prefs -> prefs[Keys.PRIVACY_MODE] = enabled }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.vadePlanDataStore.edit { prefs -> prefs[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentPalette(palette: AccentPalette) {
        context.vadePlanDataStore.edit { prefs -> prefs[Keys.ACCENT_PALETTE] = palette.name }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        context.vadePlanDataStore.edit { prefs -> prefs[Keys.USE_DYNAMIC_COLOR] = enabled }
    }

    suspend fun setUiDensity(density: UiDensity) {
        context.vadePlanDataStore.edit { prefs -> prefs[Keys.UI_DENSITY] = density.name }
    }

    suspend fun setFontScale(scale: FontScaleOption) {
        context.vadePlanDataStore.edit { prefs -> prefs[Keys.FONT_SCALE] = scale.name }
    }

    suspend fun setShowDecimals(show: Boolean) {
        context.vadePlanDataStore.edit { prefs -> prefs[Keys.SHOW_DECIMALS] = show }
    }

    suspend fun setSecondaryCurrency(currency: SecondaryReferenceCurrency) {
        context.vadePlanDataStore.edit { prefs -> prefs[Keys.SECONDARY_CURRENCY] = currency.name }
    }

    suspend fun setStartupDestination(destination: StartupDestination) {
        context.vadePlanDataStore.edit { prefs -> prefs[Keys.STARTUP_DESTINATION] = destination.name }
    }

    suspend fun setDefaultFinanceSegmentName(segmentName: String) {
        context.vadePlanDataStore.edit { prefs -> prefs[Keys.DEFAULT_FINANCE_SEGMENT] = segmentName }
    }

    suspend fun saveLastVisited(tabName: String, segmentName: String) {
        context.vadePlanDataStore.edit { prefs ->
            prefs[Keys.LAST_VISITED_TAB] = tabName
            prefs[Keys.LAST_VISITED_SEGMENT] = segmentName
        }
    }

    suspend fun setHomeWidgets(widgets: List<HomeWidgetConfig>) {
        val json = PersonalizationPreferences.serializeHomeWidgets(widgets).toString()
        context.vadePlanDataStore.edit { prefs -> prefs[Keys.HOME_WIDGETS_JSON] = json }
    }

    suspend fun setModuleVisibility(visibility: ModuleVisibility) {
        context.vadePlanDataStore.edit { prefs ->
            prefs[Keys.SHOW_PERSONAL_LEDGER] = visibility.showPersonalLedger
            prefs[Keys.SHOW_SAVINGS_ASSETS] = visibility.showSavingsAssets
            prefs[Keys.SHOW_ANNUAL_EXPENSES] = visibility.showAnnualExpenses
            prefs[Keys.SHOW_AI_ADVISOR] = visibility.showAiAdvisor
            prefs[Keys.SHOW_VAULT] = visibility.showVault
            prefs[Keys.SHOW_STOCK_PORTFOLIOS] = visibility.showStockPortfolios
        }
    }

    suspend fun setGoldSpreadPercent(spreadPercent: Double) {
        val clamped = spreadPercent.coerceIn(-10.0, 15.0)
        context.vadePlanDataStore.edit { prefs -> prefs[Keys.GOLD_SPREAD_PERCENT] = clamped }
    }

    suspend fun setAnimationsEnabled(enabled: Boolean) {
        context.vadePlanDataStore.edit { prefs -> prefs[Keys.PREF_ANIMATIONS_ENABLED] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.vadePlanDataStore.edit { prefs -> prefs[Keys.PREF_HAPTICS_ENABLED] = enabled }
    }

    suspend fun setBillingCycleMode(mode: BillingCycleMode) {
        context.vadePlanDataStore.edit { prefs -> prefs[Keys.BILLING_CYCLE_MODE] = mode.name }
    }

    suspend fun setDtiThresholds(warningPercent: Int, criticalPercent: Int) {
        val w = warningPercent.coerceIn(20, 75)
        val c = criticalPercent.coerceIn(w + 10, 95)
        context.vadePlanDataStore.edit { prefs ->
            prefs[Keys.DTI_WARNING_PERCENT] = w
            prefs[Keys.DTI_CRITICAL_PERCENT] = c
        }
    }

    suspend fun setDefaultSimulatorStrategy(strategy: PayoffStrategy) {
        context.vadePlanDataStore.edit { prefs -> prefs[Keys.DEFAULT_SIM_STRATEGY] = strategy.name }
    }

    suspend fun setDefaultDebtCategory(category: DebtCategory) {
        context.vadePlanDataStore.edit { prefs -> prefs[Keys.DEFAULT_DEBT_CATEGORY] = category.name }
    }

    suspend fun setCustomTags(tags: List<CustomTagItem>) {
        val json = PersonalizationPreferences.serializeCustomTags(tags).toString()
        context.vadePlanDataStore.edit { prefs -> prefs[Keys.CUSTOM_TAGS_JSON] = json }
    }

    suspend fun setFavoriteInstitutions(institutions: List<String>) {
        val arr = JSONArray()
        institutions.map { it.trim() }.filter { it.isNotBlank() }.distinctBy { it.lowercase() }
            .forEach { arr.put(it) }
        context.vadePlanDataStore.edit { prefs -> prefs[Keys.FAVORITE_INSTITUTIONS_JSON] = arr.toString() }
    }

    suspend fun setNotificationChannels(channels: NotificationChannelPrefs) {
        context.vadePlanDataStore.edit { prefs ->
            prefs[Keys.NOTIF_UPCOMING] = channels.upcomingDue
            prefs[Keys.NOTIF_OVERDUE] = channels.overdue
            prefs[Keys.NOTIF_POLICY] = channels.policyRenewals
            prefs[Keys.NOTIF_PENDING_STATEMENT] = channels.pendingStatements
            prefs[Keys.WEEKLY_DIGEST_ENABLED] = channels.weeklyDigestEnabled
        }
    }

    suspend fun setQuietHours(quietHours: QuietHoursPrefs) {
        context.vadePlanDataStore.edit { prefs ->
            prefs[Keys.QUIET_HOURS_ENABLED] = quietHours.enabled
            prefs[Keys.QUIET_START_HOUR] = quietHours.startHour.coerceIn(0, 23)
            prefs[Keys.QUIET_END_HOUR] = quietHours.endHour.coerceIn(0, 23)
        }
    }

    suspend fun setBiometricRelockTimeout(timeout: BiometricRelockTimeout) {
        context.vadePlanDataStore.edit { prefs -> prefs[Keys.BIOMETRIC_RELOCK_TIMEOUT] = timeout.name }
    }

    suspend fun setPrivacyMaskStyle(style: PrivacyMaskStyle) {
        context.vadePlanDataStore.edit { prefs -> prefs[Keys.PRIVACY_MASK_STYLE] = style.name }
    }

    suspend fun setScreenshotProtectionEnabled(enabled: Boolean) {
        context.vadePlanDataStore.edit { prefs -> prefs[Keys.SCREENSHOT_PROTECTION] = enabled }
    }

    suspend fun recordBackupTimestamp(timestampMillis: Long = System.currentTimeMillis()) {
        context.vadePlanDataStore.edit { prefs -> prefs[Keys.LAST_BACKUP_TS] = timestampMillis }
    }

    suspend fun setAiResponseTone(tone: AiResponseTone) {
        context.vadePlanDataStore.edit { prefs -> prefs[Keys.AI_RESPONSE_TONE] = tone.key }
    }

    suspend fun setDefaultAiFocus(focus: AiAdviceFocus) {
        context.vadePlanDataStore.edit { prefs -> prefs[Keys.DEFAULT_AI_FOCUS] = focus.key }
    }

    suspend fun setWeeklyDigestEnabled(enabled: Boolean) {
        context.vadePlanDataStore.edit { prefs -> prefs[Keys.WEEKLY_DIGEST_ENABLED] = enabled }
    }

    suspend fun setCustomPaydayOfMonth(day: Int?) {
        context.vadePlanDataStore.edit { prefs ->
            if (day == null || day !in 1..31) {
                prefs.remove(Keys.CUSTOM_PAYDAY_DAY)
            } else {
                prefs[Keys.CUSTOM_PAYDAY_DAY] = day
            }
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.vadePlanDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun setDemoModeActive(active: Boolean) {
        context.vadePlanDataStore.edit { prefs ->
            prefs[Keys.DEMO_MODE_ACTIVE] = active
        }
    }

    suspend fun setAppIconStyle(style: AppIconStyle) {
        context.vadePlanDataStore.edit { prefs ->
            prefs[Keys.PREF_APP_ICON_STYLE] = style.key
        }
    }

    suspend fun setCustomAppName(name: String) {
        val clean = name.trim().take(24)
        context.vadePlanDataStore.edit { prefs ->
            if (clean.isEmpty()) {
                prefs.remove(Keys.PREF_CUSTOM_APP_NAME)
            } else {
                prefs[Keys.PREF_CUSTOM_APP_NAME] = clean
            }
        }
    }

    suspend fun setCustomAppIconPath(path: String) {
        val clean = path.trim()
        context.vadePlanDataStore.edit { prefs ->
            if (clean.isEmpty()) {
                prefs.remove(Keys.PREF_CUSTOM_APP_ICON_PATH)
            } else {
                prefs[Keys.PREF_CUSTOM_APP_ICON_PATH] = clean
            }
        }
    }

    /**
     * Applies non-sensitive personalization preferences restored from a JSON v4 backup.
     * Security flags and API keys are intentionally NOT touched here.
     */
    suspend fun applyBackupPersonalization(p: PersonalizationPreferences) {
        val w = p.dtiWarningPercent.coerceIn(20, 75)
        val c = p.dtiCriticalPercent.coerceIn(w + 10, 95)
        val instArr = JSONArray().apply {
            p.favoriteInstitutions.map { it.trim() }.filter { it.isNotBlank() }
                .distinctBy { it.lowercase() }.forEach { put(it) }
        }
        context.vadePlanDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = p.themeMode.name
            prefs[Keys.ACCENT_PALETTE] = p.accentPalette.name
            prefs[Keys.USE_DYNAMIC_COLOR] = p.useDynamicColor
            prefs[Keys.UI_DENSITY] = p.uiDensity.name
            prefs[Keys.FONT_SCALE] = p.fontScale.name
            prefs[Keys.SHOW_DECIMALS] = p.showDecimals
            prefs[Keys.SECONDARY_CURRENCY] = p.secondaryCurrency.name

            prefs[Keys.STARTUP_DESTINATION] = p.startupDestination.name
            prefs[Keys.DEFAULT_FINANCE_SEGMENT] = p.defaultFinanceSegmentName
            prefs[Keys.HOME_WIDGETS_JSON] = PersonalizationPreferences.serializeHomeWidgets(p.homeWidgets).toString()
            prefs[Keys.SHOW_PERSONAL_LEDGER] = p.moduleVisibility.showPersonalLedger
            prefs[Keys.SHOW_SAVINGS_ASSETS] = p.moduleVisibility.showSavingsAssets
            prefs[Keys.SHOW_ANNUAL_EXPENSES] = p.moduleVisibility.showAnnualExpenses
            prefs[Keys.SHOW_AI_ADVISOR] = p.moduleVisibility.showAiAdvisor
            prefs[Keys.SHOW_VAULT] = p.moduleVisibility.showVault
            prefs[Keys.SHOW_STOCK_PORTFOLIOS] = p.moduleVisibility.showStockPortfolios

            prefs[Keys.BILLING_CYCLE_MODE] = p.billingCycleMode.name
            prefs[Keys.DTI_WARNING_PERCENT] = w
            prefs[Keys.DTI_CRITICAL_PERCENT] = c
            prefs[Keys.DEFAULT_SIM_STRATEGY] = p.defaultSimulatorStrategy.name
            prefs[Keys.DEFAULT_DEBT_CATEGORY] = p.defaultDebtCategory.name
            prefs[Keys.CUSTOM_TAGS_JSON] = PersonalizationPreferences.serializeCustomTags(p.customTags).toString()
            prefs[Keys.FAVORITE_INSTITUTIONS_JSON] = instArr.toString()

            prefs[Keys.NOTIF_UPCOMING] = p.notificationChannels.upcomingDue
            prefs[Keys.NOTIF_OVERDUE] = p.notificationChannels.overdue
            prefs[Keys.NOTIF_POLICY] = p.notificationChannels.policyRenewals
            prefs[Keys.NOTIF_PENDING_STATEMENT] = p.notificationChannels.pendingStatements
            prefs[Keys.WEEKLY_DIGEST_ENABLED] = p.notificationChannels.weeklyDigestEnabled
            prefs[Keys.QUIET_HOURS_ENABLED] = p.quietHours.enabled
            prefs[Keys.QUIET_START_HOUR] = p.quietHours.startHour.coerceIn(0, 23)
            prefs[Keys.QUIET_END_HOUR] = p.quietHours.endHour.coerceIn(0, 23)

            prefs[Keys.PRIVACY_MASK_STYLE] = p.privacyMaskStyle.name
            prefs[Keys.AI_RESPONSE_TONE] = p.aiResponseTone.key
            prefs[Keys.DEFAULT_AI_FOCUS] = p.defaultAiFocus.key
            prefs[Keys.GOLD_SPREAD_PERCENT] = p.goldSpreadPercent.coerceIn(-10.0, 15.0)
            prefs[Keys.PREF_ANIMATIONS_ENABLED] = p.animationsEnabled
            prefs[Keys.PREF_HAPTICS_ENABLED] = p.hapticsEnabled
            p.customPaydayOfMonth?.takeIf { it in 1..31 }?.let { day ->
                prefs[Keys.CUSTOM_PAYDAY_DAY] = day
            }
            prefs[Keys.PREF_APP_ICON_STYLE] = p.appIconStyle.key
            val cleanAppName = p.customAppName.trim().take(24)
            if (cleanAppName.isNotEmpty()) {
                prefs[Keys.PREF_CUSTOM_APP_NAME] = cleanAppName
            }
        }
    }

    val geminiPrefsFlow: Flow<GeminiPreferences> = context.vadePlanDataStore.data.map { prefs ->
        val rawModels = prefs[Keys.GEMINI_AVAILABLE_MODELS].orEmpty()
        val parsedModels = rawModels.split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
        val decryptedApiKey = decryptSecretOrEmpty(prefs[Keys.GEMINI_API_KEY])
        val decryptedProfileNote = decryptSecretOrEmpty(prefs[Keys.GEMINI_USER_PROFILE_NOTE]).trim()
        val decryptedCachedReport = decryptSecretOrEmpty(prefs[Keys.GEMINI_CACHED_REPORT])
        GeminiPreferences(
            apiKey = decryptedApiKey,
            modelName = prefs[Keys.GEMINI_MODEL]?.takeIf { it.isNotBlank() }
                ?: GeminiPreferences.DEFAULT_GEMINI_MODEL,
            availableModels = parsedModels,
            cachedReportJson = decryptedCachedReport,
            cachedReportTimestampMillis = prefs[Keys.GEMINI_CACHED_TS] ?: 0L,
            cachedReportFocus = prefs[Keys.GEMINI_CACHED_FOCUS].orEmpty(),
            userProfileNote = decryptedProfileNote,
            riskProfile = GeminiRiskProfile.fromKeySafe(prefs[Keys.GEMINI_RISK_PROFILE].orEmpty()),
        )
    }.distinctUntilChanged()

    private fun decryptSecretOrEmpty(raw: String?): String = when (val res = cryptoVault.decrypt(raw)) {
        is SecretDecryptResult.Success -> res.plainText
        SecretDecryptResult.Empty, SecretDecryptResult.Corrupted -> ""
    }

    /**
     * Migrates legacy plaintext GEMINI_API_KEY, GEMINI_USER_PROFILE_NOTE, and GEMINI_CACHED_REPORT
     * into hardware-backed Android Keystore AES-256-GCM ciphertext, and safely clears corrupted blobs.
     */
    suspend fun migrateOrRepairStoredApiKey() {
        val current = context.vadePlanDataStore.data.first()
        val secretKeys: List<Preferences.Key<String>> = listOf(
            Keys.GEMINI_API_KEY,
            Keys.GEMINI_USER_PROFILE_NOTE,
            Keys.GEMINI_CACHED_REPORT,
        )
        val toEncrypt = mutableListOf<Pair<Preferences.Key<String>, String>>()
        val toRemove = mutableListOf<Preferences.Key<String>>()

        secretKeys.forEach { key ->
            val raw = current[key]
            if (!raw.isNullOrBlank()) {
                when (val result = cryptoVault.decrypt(raw)) {
                    is SecretDecryptResult.Success -> {
                        if (result.needsMigration) {
                            val enc = runCatching { cryptoVault.encrypt(result.plainText) }.getOrNull()
                            if (!enc.isNullOrBlank()) {
                                toEncrypt.add(Pair(key, enc))
                            }
                        }
                    }
                    SecretDecryptResult.Corrupted -> toRemove.add(key)
                    SecretDecryptResult.Empty -> Unit
                }
            }
        }

        if (toEncrypt.isNotEmpty() || toRemove.isNotEmpty()) {
            context.vadePlanDataStore.edit { prefs ->
                toEncrypt.forEach { (k, v) -> prefs[k] = v }
                toRemove.forEach { k -> prefs.remove(k) }
            }
        }
    }

    suspend fun getGeminiPrefsOnce(): GeminiPreferences {
        migrateOrRepairStoredApiKey()
        return geminiPrefsFlow.first()
    }

    suspend fun saveGeminiApiKey(apiKey: String) {
        val clean = apiKey.trim()
        val encrypted = if (clean.isBlank()) {
            null
        } else {
            runCatching { cryptoVault.encrypt(clean) }.getOrNull()?.takeIf { it.isNotBlank() }
                ?: return
        }
        context.vadePlanDataStore.edit { prefs ->
            if (clean.isBlank()) {
                prefs.remove(Keys.GEMINI_API_KEY)
                prefs.remove(Keys.GEMINI_AVAILABLE_MODELS)
            } else {
                prefs[Keys.GEMINI_API_KEY] = encrypted!!
            }
        }
    }

    suspend fun saveGeminiModel(modelName: String) {
        val clean = modelName.trim().ifBlank { GeminiPreferences.DEFAULT_GEMINI_MODEL }
        context.vadePlanDataStore.edit { prefs ->
            prefs[Keys.GEMINI_MODEL] = clean
        }
    }

    suspend fun saveGeminiAvailableModels(models: List<String>) {
        val clean = models.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        context.vadePlanDataStore.edit { prefs ->
            if (clean.isEmpty()) {
                prefs.remove(Keys.GEMINI_AVAILABLE_MODELS)
            } else {
                prefs[Keys.GEMINI_AVAILABLE_MODELS] = clean.joinToString(",")
            }
        }
    }

    suspend fun saveCachedGeminiReport(rawJson: String, focusKey: String, timestampMillis: Long) {
        val clean = rawJson.trim()
        val encrypted = if (clean.isBlank()) {
            null
        } else {
            runCatching { cryptoVault.encrypt(clean) }.getOrNull()?.takeIf { it.isNotBlank() }
        }
        context.vadePlanDataStore.edit { prefs ->
            if (clean.isBlank() || encrypted == null) {
                prefs.remove(Keys.GEMINI_CACHED_REPORT)
                if (clean.isNotBlank()) {
                    prefs.remove(Keys.GEMINI_CACHED_FOCUS)
                    prefs.remove(Keys.GEMINI_CACHED_TS)
                    return@edit
                }
            } else {
                prefs[Keys.GEMINI_CACHED_REPORT] = encrypted
            }
            prefs[Keys.GEMINI_CACHED_FOCUS] = focusKey
            prefs[Keys.GEMINI_CACHED_TS] = timestampMillis
        }
    }

    suspend fun saveGeminiUserProfile(profileNote: String, riskProfile: GeminiRiskProfile) {
        val clean = profileNote.trim().take(500)
        val encrypted = if (clean.isBlank()) {
            null
        } else {
            runCatching { cryptoVault.encrypt(clean) }.getOrNull()?.takeIf { it.isNotBlank() }
        }
        context.vadePlanDataStore.edit { prefs ->
            if (clean.isBlank()) {
                prefs.remove(Keys.GEMINI_USER_PROFILE_NOTE)
            } else if (encrypted != null) {
                prefs[Keys.GEMINI_USER_PROFILE_NOTE] = encrypted
            }
            prefs[Keys.GEMINI_RISK_PROFILE] = riskProfile.key
        }
    }

    suspend fun clearCachedGeminiReport() {
        context.vadePlanDataStore.edit { prefs ->
            prefs.remove(Keys.GEMINI_CACHED_REPORT)
            prefs.remove(Keys.GEMINI_CACHED_FOCUS)
            prefs.remove(Keys.GEMINI_CACHED_TS)
        }
    }

    suspend fun saveCachedRates(rates: CachedExchangeRates) {
        context.vadePlanDataStore.edit { prefs ->
            prefs[Keys.FX_USD_TRY] = rates.usdToTry
            prefs[Keys.FX_EUR_TRY] = rates.eurToTry
            if (rates.goldGramTry != null && rates.goldGramTry > 0.0) {
                prefs[Keys.FX_GOLD_GRAM_TRY] = rates.goldGramTry
            } else {
                prefs.remove(Keys.FX_GOLD_GRAM_TRY)
            }
            if (rates.silverGramTry != null && rates.silverGramTry > 0.0) {
                prefs[Keys.FX_SILVER_GRAM_TRY] = rates.silverGramTry
            } else {
                prefs.remove(Keys.FX_SILVER_GRAM_TRY)
            }
            if (rates.platinumGramTry != null && rates.platinumGramTry > 0.0) {
                prefs[Keys.FX_PLATINUM_GRAM_TRY] = rates.platinumGramTry
            } else {
                prefs.remove(Keys.FX_PLATINUM_GRAM_TRY)
            }
            prefs[Keys.FX_DATE] = rates.rateDateLabel
            prefs[Keys.FX_SOURCE] = rates.sourceLabel
            if (rates.goldSourceLabel.isNotBlank()) {
                prefs[Keys.FX_GOLD_SOURCE] = rates.goldSourceLabel
            } else {
                prefs.remove(Keys.FX_GOLD_SOURCE)
            }
        }
    }

    val webSyncPrefsFlow: Flow<WebSyncPreferences> = context.vadePlanDataStore.data.map { prefs ->
        WebSyncPreferences(
            appCode = prefs[Keys.WEB_SYNC_APP_CODE].orEmpty().trim().uppercase(),
            encryptedTotpSecret = prefs[Keys.WEB_SYNC_TOTP_SECRET_ENC].orEmpty(),
            encryptedDeviceToken = prefs[Keys.WEB_SYNC_DEVICE_TOKEN_ENC].orEmpty(),
            webAccessEnabled = prefs[Keys.WEB_SYNC_ENABLED] ?: false,
            linkedEmail = prefs[Keys.WEB_SYNC_LINKED_EMAIL].orEmpty().trim(),
            lastSyncAtMillis = prefs[Keys.WEB_SYNC_LAST_SYNC_MS] ?: 0L,
            lastPullAtMillis = prefs[Keys.WEB_SYNC_LAST_PULL_MS] ?: 0L,
            syncIdMapJson = prefs[Keys.WEB_SYNC_ID_MAP_JSON]?.takeIf { it.isNotBlank() } ?: "{}",
            baseUrlOverride = prefs[Keys.WEB_SYNC_BASE_URL_OVERRIDE].orEmpty().trim(),
        )
    }.distinctUntilChanged()

    suspend fun getWebSyncPrefsOnce(): WebSyncPreferences = webSyncPrefsFlow.first()

    fun encryptSecretForStorage(plainText: String): String {
        val clean = plainText.trim()
        if (clean.isEmpty()) return ""
        return runCatching { cryptoVault.encrypt(clean) }.getOrNull().orEmpty()
    }

    fun decryptSecretFromStorage(stored: String?): String = decryptSecretOrEmpty(stored)

    suspend fun saveWebSyncIdentity(
        appCode: String,
        totpSecretPlain: String,
        deviceTokenPlain: String,
        webAccessEnabled: Boolean,
        linkedEmail: String = "",
    ) {
        val cleanCode = appCode.trim().uppercase()
        val encSecret = if (totpSecretPlain.isBlank()) "" else encryptSecretForStorage(totpSecretPlain)
        val encToken = if (deviceTokenPlain.isBlank()) "" else encryptSecretForStorage(deviceTokenPlain)
        context.vadePlanDataStore.edit { prefs ->
            prefs[Keys.WEB_SYNC_APP_CODE] = cleanCode
            if (encSecret.isNotBlank()) prefs[Keys.WEB_SYNC_TOTP_SECRET_ENC] = encSecret
            if (encToken.isNotBlank()) prefs[Keys.WEB_SYNC_DEVICE_TOKEN_ENC] = encToken
            prefs[Keys.WEB_SYNC_ENABLED] = webAccessEnabled
            prefs[Keys.WEB_SYNC_LINKED_EMAIL] = linkedEmail.trim()
        }
    }

    suspend fun updateWebSyncTotpSecret(totpSecretPlain: String) {
        val encSecret = encryptSecretForStorage(totpSecretPlain)
        if (encSecret.isBlank()) return
        context.vadePlanDataStore.edit { prefs ->
            prefs[Keys.WEB_SYNC_TOTP_SECRET_ENC] = encSecret
        }
    }

    suspend fun setWebAccessEnabled(enabled: Boolean) {
        context.vadePlanDataStore.edit { prefs ->
            prefs[Keys.WEB_SYNC_ENABLED] = enabled
        }
    }

    suspend fun setWebSyncLinkedEmail(email: String) {
        context.vadePlanDataStore.edit { prefs ->
            prefs[Keys.WEB_SYNC_LINKED_EMAIL] = email.trim()
        }
    }

    suspend fun recordWebSyncTimestamps(
        lastSyncAtMillis: Long? = null,
        lastPullAtMillis: Long? = null,
    ) {
        context.vadePlanDataStore.edit { prefs ->
            if (lastSyncAtMillis != null && lastSyncAtMillis > 0L) {
                prefs[Keys.WEB_SYNC_LAST_SYNC_MS] = lastSyncAtMillis
            }
            if (lastPullAtMillis != null && lastPullAtMillis > 0L) {
                prefs[Keys.WEB_SYNC_LAST_PULL_MS] = lastPullAtMillis
            }
        }
    }

    suspend fun saveSyncIdMapJson(json: String) {
        val clean = json.trim().ifBlank { "{}" }
        context.vadePlanDataStore.edit { prefs ->
            prefs[Keys.WEB_SYNC_ID_MAP_JSON] = clean
        }
    }

    suspend fun setWebSyncBaseUrlOverride(url: String) {
        val clean = url.trim().trimEnd('/')
        context.vadePlanDataStore.edit { prefs ->
            if (clean.isBlank()) {
                prefs.remove(Keys.WEB_SYNC_BASE_URL_OVERRIDE)
            } else {
                prefs[Keys.WEB_SYNC_BASE_URL_OVERRIDE] = clean
            }
        }
    }

    /**
     * Permanently wipes all DataStore preferences and resets the AndroidKeyStore vault key.
     * Used exclusively during authenticated Panic Wipe.
     */
    suspend fun clearAllPreferencesAndVault() {
        context.vadePlanDataStore.edit { it.clear() }
        cryptoVault.resetVaultKey()
    }
}
