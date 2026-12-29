package com.example.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.PayoffStrategy
import com.example.data.model.AccentPalette
import com.example.data.model.AiResponseTone
import com.example.data.model.AppIconStyle
import com.example.data.model.AppThemeMode
import com.example.data.model.BillingCycleMode
import com.example.data.model.BiometricRelockTimeout
import com.example.data.model.CustomTagColor
import com.example.data.model.DebtCategory
import com.example.data.model.FontScaleOption
import com.example.data.model.HomeWidgetId
import com.example.data.model.ModuleVisibility
import com.example.data.model.NotificationChannelPrefs
import com.example.data.model.PrivacyMaskStyle
import com.example.data.model.QuietHoursPrefs
import com.example.data.model.ReminderSettings
import com.example.data.model.SecondaryReferenceCurrency
import com.example.data.model.StartupDestination
import com.example.data.model.UiDensity
import com.example.data.network.AiAdviceFocus
import com.example.security.SecurityPostureAuditor
import com.example.ui.VadePlanUiState
import com.example.ui.WebSyncUiState
import com.example.ui.components.LocalMotionPrefs
import com.example.ui.components.StatusPill
import com.example.ui.components.vadeEntrance
import com.example.ui.components.vadeOverlayTransition
import com.example.ui.components.vadePressScale
import com.example.ui.screens.WebSyncContent
import com.example.ui.theme.LocalVadeColors
import java.util.Locale

enum class SettingsSection(
    val titleTr: String,
    val subtitleTr: String,
    val icon: ImageVector,
) {
    APPEARANCE(
        titleTr = "Görünüm & Tema",
        subtitleTr = "Tema modu, AMOLED, 6 renk paleti, yoğunluk, yazı boyutu ve kuruş",
        icon = Icons.Filled.Palette,
    ),
    HOME_MODULES(
        titleTr = "Ana Ekran & Modüller",
        subtitleTr = "Açılış ekranı, kart sırası, görünürlük ve modül yönetimi",
        icon = Icons.Filled.DashboardCustomize,
    ),
    FINANCE_RULES(
        titleTr = "Finansal Kurallar & Etiketler",
        subtitleTr = "Maaş dönemi, DTI eşikleri, özel etiketler ve favori kurumlar",
        icon = Icons.Filled.AccountBalance,
    ),
    NOTIFICATIONS(
        titleTr = "Bildirimler & Sessiz Saatler",
        subtitleTr = "Ödeme kanalları, gece sessiz saatleri, test ve haftalık özet",
        icon = Icons.Filled.Notifications,
    ),
    SECURITY(
        titleTr = "Güvenlik & Gizlilik Kalkanı",
        subtitleTr = "Güvenlik denetimi, biyometrik kilit, ekran koruması ve panik silme",
        icon = Icons.Filled.Security,
    ),
    AI_BACKUP(
        titleTr = "AI Danışman, Kurlar & Yedek",
        subtitleTr = "Gemini API anahtarı, üslup, canlı kurlar ve şifreli .vpbackup",
        icon = Icons.Filled.AutoAwesome,
    ),
    WEB_ACCESS(
        titleTr = "Web Erişimi & AUTH Kodu",
        subtitleTr = "Uygulamaya özel adres, 6 haneli 30 sn kod ve canlı eşitleme",
        icon = Icons.Filled.Devices,
    ),
    CONTACT_SUPPORT(
        titleTr = "Bize Ulaşın & Destek",
        subtitleTr = "Öneri, hata bildirimi ve destek için e-posta gönderin",
        icon = Icons.Filled.Email,
    ),
}

data class SettingsCallbacks(
    val onSelectThemeMode: (AppThemeMode) -> Unit,
    val onSelectAccentPalette: (AccentPalette) -> Unit,
    val onToggleDynamicColor: (Boolean) -> Unit,
    val onSelectUiDensity: (UiDensity) -> Unit,
    val onSelectFontScale: (FontScaleOption) -> Unit,
    val onToggleShowDecimals: (Boolean) -> Unit,
    val onSelectSecondaryCurrency: (SecondaryReferenceCurrency) -> Unit,
    val onSelectStartupDestination: (StartupDestination) -> Unit,
    val onSelectDefaultFinanceSegment: (String) -> Unit,
    val onToggleHomeWidget: (HomeWidgetId, Boolean) -> Unit,
    val onMoveHomeWidget: (HomeWidgetId, Int) -> Unit,
    val onResetHomeWidgets: () -> Unit,
    val onUpdateModuleVisibility: (ModuleVisibility) -> Unit,
    val onSelectBillingCycleMode: (BillingCycleMode) -> Unit,
    val onEditPayday: () -> Unit,
    val onUpdateDtiThresholds: (Int, Int) -> Unit,
    val onSelectDefaultSimulatorStrategy: (PayoffStrategy) -> Unit,
    val onSelectDefaultDebtCategory: (DebtCategory) -> Unit,
    val onAddCustomTag: (String, CustomTagColor) -> Unit,
    val onDeleteCustomTag: (String) -> Unit,
    val onAddFavoriteInstitution: (String) -> Unit,
    val onRemoveFavoriteInstitution: (String) -> Unit,
    val onResetFavoriteInstitutions: () -> Unit,
    val onRequestNotificationPermission: () -> Unit,
    val onUpdateReminderSettings: (ReminderSettings) -> Unit,
    val onUpdateNotificationChannels: (NotificationChannelPrefs) -> Unit,
    val onUpdateQuietHours: (QuietHoursPrefs) -> Unit,
    val onSendTestNotification: () -> Unit,
    val onRunCheckNow: () -> Unit,
    val onSendWeeklyDigestPreview: () -> Unit,
    val onToggleBiometricLock: (Boolean) -> Unit,
    val onSelectRelockTimeout: (BiometricRelockTimeout) -> Unit,
    val onToggleScreenshotProtection: (Boolean) -> Unit,
    val onTogglePrivacyMode: (Boolean) -> Unit,
    val onSelectPrivacyMaskStyle: (PrivacyMaskStyle) -> Unit,
    val onRequestPanicWipe: () -> Unit,
    val onSaveGeminiApiKey: (String) -> Unit,
    val onSelectGeminiModel: (String) -> Unit,
    val onTestGeminiConnection: (String) -> Unit,
    val onOpenGeminiGuide: () -> Unit,
    val onSelectAiResponseTone: (AiResponseTone) -> Unit,
    val onSelectDefaultAiFocus: (AiAdviceFocus) -> Unit,
    val onRefreshRates: () -> Unit,
    val onSelectGoldSpreadPercent: (Double) -> Unit,
    val onExportEncryptedBackup: () -> Unit,
    val onExportJsonBackup: () -> Unit,
    val onImportBackup: () -> Unit,
    val onExportCsv: () -> Unit,
    val onSendContactEmail: (String, String) -> Unit,
    val onToggleAnimations: (Boolean) -> Unit,
    val onToggleHaptics: (Boolean) -> Unit,
    val onReplayOnboarding: () -> Unit = {},
    val onToggleDemoPortfolio: (Boolean) -> Unit = {},
    val onSelectAppIconStyle: (AppIconStyle) -> Unit = {},
    val onPickCustomAppIcon: () -> Unit = {},
    val onClearCustomAppIcon: () -> Unit = {},
    val onUpdateCustomAppName: (String) -> Unit = {},
    val onPinCustomAppShortcut: () -> Unit = {},
)

private data class SettingsSearchEntry(
    val title: String,
    val subtitle: String,
    val section: SettingsSection,
    val keywords: String,
)

private val SETTINGS_SEARCH_INDEX = listOf(
    SettingsSearchEntry("Tema Modu (Açık, Koyu, AMOLED)", "Saf siyah AMOLED ve sistem teması", SettingsSection.APPEARANCE, "tema koyu dark light amoled siyah gece"),
    SettingsSearchEntry("Vurgu Renk Paleti (6 Kurumsal Palet)", "Petrol, Boğaz, Zümrüt, Bordo, Altın, Obsidyen", SettingsSection.APPEARANCE, "renk palet vurgu petrol lacivert zumrut bordo altin"),
    SettingsSearchEntry("Dinamik Renk (Material You)", "Android 12+ duvar kağıdı uyumlu renkler", SettingsSection.APPEARANCE, "dinamik material you duvar kagidi"),
    SettingsSearchEntry("Arayüz Yoğunluğu & Yazı Boyutu", "Kompakt, Standart, Ferah ve metin ölçeği", SettingsSection.APPEARANCE, "yogunluk kompakt ferah yazi font boyut olcek"),
    SettingsSearchEntry("Kuruş Gösterimi & İkincil Referans Kur", "Ondalık gizle/göster, USD, EUR veya Gram Altın karşılığı", SettingsSection.APPEARANCE, "kurus ondalik dolar euro altin referans kur tutar"),
    SettingsSearchEntry("Açılış Ekranı & Son Kaldığım Ekran", "Uygulama başlarken hangi sekme açılsın", SettingsSection.HOME_MODULES, "acilis baslangic sekme son kaldigim ekran"),
    SettingsSearchEntry("Ana Ekran Kart Sırası & Görünürlüğü", "Bileşenleri gizle veya yukarı/aşağı sırala", SettingsSection.HOME_MODULES, "ana ekran widget kart sira gizle hizli islem"),
    SettingsSearchEntry("Modül Yönetimi (Varlıklar, Hisse, Kasa, Kişiler, AI)", "Kullanılmayan modülleri verileri silmeden gizle", SettingsSection.HOME_MODULES, "modul varlik altin hisse portfoy bist kasa iban kisiler yillik gider ai gizle"),
    SettingsSearchEntry("Başlangıç Rehberi & Demo Modu", "Karşılama turunu tekrar izle veya örnek portföyü yükle/kaldır", SettingsSection.HOME_MODULES, "demo ornek portfoy rehber tanitim baslangic"),
    SettingsSearchEntry("Aylık Dönem & Maaş Günü Döngüsü", "Takvim ayı 1'i veya maaş gününe göre bütçe", SettingsSection.FINANCE_RULES, "maas gunu dongu aylik donem butce takvim"),
    SettingsSearchEntry("Borç / Gelir (DTI) Uyarı Eşikleri", "Kişisel uyarı ve kritik oran eşikleri", SettingsSection.FINANCE_RULES, "dti borc gelir orani esik uyari saglik"),
    SettingsSearchEntry("Varsayılan Simülatör & Yeni Borç Ayarları", "Çığ/Kartopu stratejisi, varsayılan kategori", SettingsSection.FINANCE_RULES, "simulator cig kartopu kategori varsayilan"),
    SettingsSearchEntry("Özel Renkli Etiketler & Favori Bankalar", "Hızlı seçim etiket ve banka listesini düzenle", SettingsSection.FINANCE_RULES, "etiket tag renk banka kurum favori"),
    SettingsSearchEntry("Bildirim Kanalları & Hatırlatma Saati", "Yaklaşan, geciken, poliçe, ekstre, haftalık özet", SettingsSection.NOTIFICATIONS, "bildirim kanal hatirlatma saat haftalik ozet police ekstre"),
    SettingsSearchEntry("Sessiz Saatler (Gece Erteleme)", "Belirlenen saatlerde bildirimleri otomatik ertele", SettingsSection.NOTIFICATIONS, "sessiz saat gece rahatsiz etme ertele"),
    SettingsSearchEntry("Canlı Güvenlik Durumu & Denetim Kartı", "Cihaz kilidi, ekran koruması, şifreli yedek denetimi", SettingsSection.SECURITY, "guvenlik denetim skor root debug sertlestirme"),
    SettingsSearchEntry("Biyometrik Kilit & Yeniden Kilitleme Süresi", "Parmak izi/yüz tanıma, Anında/30sn/1dk/5dk", SettingsSection.SECURITY, "biyometrik kilit parmak izi sure yeniden kilitle"),
    SettingsSearchEntry("Ekran Görüntüsü Koruması (FLAG_SECURE)", "Son kullanılanlar ve ekran görüntüsünü engelle", SettingsSection.SECURITY, "ekran goruntusu screenshot flag secure gizlilik"),
    SettingsSearchEntry("Gizlilik Modu & Maskeleme Stili", "•••• ₺, **** ₺ veya Gizli etiketi", SettingsSection.SECURITY, "gizlilik maskeleme tutar sakla nokta yildiz"),
    SettingsSearchEntry("Acil Durum Sıfırlama (Panik Silme)", "Tüm yerel verileri, anahtarları ve önbelleği sil", SettingsSection.SECURITY, "panik silme sifirla acil durum tum verileri sil"),
    SettingsSearchEntry("Gemini AI API Anahtarı & Üslup", "Keystore şifreli anahtar, model, yanıt üslubu", SettingsSection.AI_BACKUP, "gemini ai api anahtar model uslub odak rehber"),
    SettingsSearchEntry("Şifreli Yedekleme (.vpbackup) & CSV", "AES-256-GCM parolalı yedek, Kasa, Hisse, JSON, Excel", SettingsSection.AI_BACKUP, "yedek backup sifreli vpbackup json csv excel geri yukle kasa hisse"),
    SettingsSearchEntry("Canlı Döviz, Maden Kurları & Kuyumcu Makası", "USD, EUR, 24K Altın, Gümüş kurları ve serbest piyasa makası", SettingsSection.AI_BACKUP, "kur doviz altin gumus yenile kuyumcu makas serbest piyasa spot"),
    SettingsSearchEntry("Bize Ulaşın & Destek (E-posta)", "Öneri, hata bildirimi ve geri bildirim: akdoganalihan@gmail.com", SettingsSection.CONTACT_SUPPORT, "bize ulasin iletisim destek eposta mail geri bildirim oneri hata akdogan"),
    SettingsSearchEntry("Web Erişimi & 6 Haneli AUTH Kodu", "Uygulamaya özel web adresi, canlı senkronizasyon, 30 sn kod", SettingsSection.WEB_ACCESS, "web erisim auth totp kod senkron esitle tarayici cihaz bulut"),
    SettingsSearchEntry("Hareket & Dokunsal Efektler (60 FPS)", "Akıcı animasyonlar ve titreşim/haptic geri bildirimi", SettingsSection.APPEARANCE, "hareket animasyon 60 fps titresim haptic dokunsal efekt hiz"),
    SettingsSearchEntry("Uygulama İkonu & Gizli Kamuflaj", "6 hazır tasarım veya galeriden kendi seçtiğiniz özel ikon", SettingsSection.APPEARANCE, "ikon simge logo gizli hesap notlar ozel galeri degistir"),
    SettingsSearchEntry("Uygulama Adını Değiştir", "Uygulama içi, son uygulamalar, widget ve ana ekran kısayol adı", SettingsSection.APPEARANCE, "uygulama adi isim baslik kisayol degistir"),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsHubScreen(
    uiState: VadePlanUiState,
    biometricAvailable: Boolean,
    hasNotificationPermission: Boolean,
    snackbarHostState: SnackbarHostState,
    initialSection: SettingsSection? = null,
    callbacks: SettingsCallbacks,
    onClose: () -> Unit,
    webSyncState: WebSyncUiState = WebSyncUiState(),
    onEnableWebAccess: () -> Unit = {},
    onSyncWebNow: () -> Unit = {},
    onToggleWebAccess: (Boolean) -> Unit = {},
    onRotateWebTotpSecret: () -> Unit = {},
    onRevokeAllWebSessions: () -> Unit = {},
    onRefreshWebStatus: () -> Unit = {},
) {
    val context = LocalContext.current
    var activeSection by rememberSaveable(initialSection) { mutableStateOf(initialSection) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val securityReport = remember(
        uiState.securityPreferences,
        uiState.personalization.screenshotProtectionEnabled,
        uiState.personalization.lastBackupTimestampMillis,
    ) {
        SecurityPostureAuditor.audit(
            context = context,
            biometricLockEnabled = uiState.securityPreferences.biometricLockEnabled,
            screenshotProtectionEnabled = uiState.personalization.screenshotProtectionEnabled,
            privacyModeEnabled = uiState.securityPreferences.privacyModeEnabled,
            lastBackupTimestampMillis = uiState.personalization.lastBackupTimestampMillis,
        )
    }

    BackHandler(enabled = activeSection != null) {
        activeSection = null
    }
    BackHandler(enabled = activeSection == null) {
        onClose()
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_hub_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = activeSection?.titleTr ?: "Ayarlar & Kişiselleştirme",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (activeSection == null) {
                            Text(
                                text = "Görünüm, finans kuralları ve güvenlik merkezi",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (activeSection != null) activeSection = null else onClose()
                        },
                        modifier = Modifier.testTag("settings_hub_back_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Geri",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
            ) {
                val motionPrefs = LocalMotionPrefs.current
                AnimatedContent(
                    targetState = activeSection,
                    transitionSpec = { vadeOverlayTransition(motionPrefs.animationsEnabled) },
                    label = "settings_section_transition",
                ) { section ->
                    when (section) {
                        null -> SettingsHubOverview(
                            uiState = uiState,
                            webSyncState = webSyncState,
                            securityScoreLabel = "${securityReport.passedCount}/${securityReport.totalCount}",
                            searchQuery = searchQuery,
                            onSearchQueryChange = { searchQuery = it },
                            onOpenSection = { target -> activeSection = target },
                        )
                        SettingsSection.APPEARANCE -> SettingsAppearanceSection(
                            uiState = uiState,
                            callbacks = callbacks,
                        )
                        SettingsSection.HOME_MODULES -> SettingsHomeModulesSection(
                            uiState = uiState,
                            callbacks = callbacks,
                        )
                        SettingsSection.FINANCE_RULES -> SettingsFinanceRulesSection(
                            uiState = uiState,
                            callbacks = callbacks,
                        )
                        SettingsSection.NOTIFICATIONS -> SettingsNotificationsSection(
                            uiState = uiState,
                            hasNotificationPermission = hasNotificationPermission,
                            callbacks = callbacks,
                        )
                        SettingsSection.SECURITY -> SettingsSecuritySection(
                            uiState = uiState,
                            biometricAvailable = biometricAvailable,
                            securityReport = securityReport,
                            callbacks = callbacks,
                        )
                        SettingsSection.AI_BACKUP -> SettingsAiBackupSection(
                            uiState = uiState,
                            callbacks = callbacks,
                        )
                        SettingsSection.WEB_ACCESS -> WebSyncContent(
                            state = webSyncState,
                            snackbarHostState = snackbarHostState,
                            onEnableWebAccess = onEnableWebAccess,
                            onSyncNow = onSyncWebNow,
                            onToggleWebAccess = onToggleWebAccess,
                            onRotateTotpSecret = onRotateWebTotpSecret,
                            onRevokeAllSessions = onRevokeAllWebSessions,
                            onRefreshStatus = onRefreshWebStatus,
                        )
                        SettingsSection.CONTACT_SUPPORT -> SettingsContactSection(
                            uiState = uiState,
                            callbacks = callbacks,
                            snackbarHostState = snackbarHostState,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsHubOverview(
    uiState: VadePlanUiState,
    webSyncState: WebSyncUiState,
    securityScoreLabel: String,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onOpenSection: (SettingsSection) -> Unit,
) {
    val vade = LocalVadeColors.current
    val pers = uiState.personalization
    val normalizedQuery = remember(searchQuery) { normalizeTurkishSearch(searchQuery) }
    val searchResults = remember(normalizedQuery) {
        if (normalizedQuery.isBlank()) {
            emptyList()
        } else {
            SETTINGS_SEARCH_INDEX.filter { entry ->
                normalizeTurkishSearch(entry.title).contains(normalizedQuery) ||
                    normalizeTurkishSearch(entry.subtitle).contains(normalizedQuery) ||
                    normalizeTurkishSearch(entry.keywords).contains(normalizedQuery)
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_hub_overview_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "settings_search_field") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Ayar ara... (örn. AMOLED, maaş, şifreli, sessiz)") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Ayar ara") },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchQueryChange("") },
                            modifier = Modifier.testTag("settings_search_clear_btn"),
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Aramayı temizle")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_search_input"),
            )
        }

        if (normalizedQuery.isNotBlank()) {
            if (searchResults.isEmpty()) {
                item(key = "settings_search_empty") {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "\"$searchQuery\" ile eşleşen bir ayar bulunamadı.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp),
                        )
                    }
                }
            } else {
                items(
                    items = searchResults,
                    key = { "search_${it.title}" },
                ) { result ->
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.large)
                            .vadePressScale { onOpenSection(result.section) }
                            .testTag("settings_search_result_${result.section.name.lowercase(Locale.US)}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                    shape = MaterialTheme.shapes.large,
                                )
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = result.section.icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = result.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "${result.section.titleTr} · ${result.subtitle}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                imageVector = Icons.Filled.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        } else {
            items(
                items = SettingsSection.entries,
                key = { it.name },
            ) { section ->
                val (badgeText, badgeBg, badgeFg, accentColor) = when (section) {
                    SettingsSection.APPEARANCE -> QuadStyle(
                        text = "${uiState.extendedPreferences.themeMode.labelTr} · ${pers.accentPalette.titleTr.substringBefore(" ")}",
                        bg = MaterialTheme.colorScheme.primaryContainer,
                        fg = MaterialTheme.colorScheme.onPrimaryContainer,
                        accent = MaterialTheme.colorScheme.primary,
                    )
                    SettingsSection.HOME_MODULES -> QuadStyle(
                        text = "${pers.homeWidgets.count { it.visible }}/${pers.homeWidgets.size} kart",
                        bg = MaterialTheme.colorScheme.secondaryContainer,
                        fg = MaterialTheme.colorScheme.onSecondaryContainer,
                        accent = MaterialTheme.colorScheme.secondary,
                    )
                    SettingsSection.FINANCE_RULES -> QuadStyle(
                        text = if (pers.billingCycleMode == BillingCycleMode.PAYDAY_CYCLE) "Maaş Döngüsü" else "Takvim Ayı",
                        bg = vade.dueSoonContainer,
                        fg = vade.dueSoon,
                        accent = vade.dueSoon,
                    )
                    SettingsSection.NOTIFICATIONS -> QuadStyle(
                        text = if (pers.quietHours.enabled) "Sessiz ${pers.quietHours.formattedRange}" else if (uiState.reminderSettings.enabled) "Aktif" else "Kapalı",
                        bg = if (uiState.reminderSettings.enabled) vade.paidContainer else MaterialTheme.colorScheme.surfaceVariant,
                        fg = if (uiState.reminderSettings.enabled) vade.paid else MaterialTheme.colorScheme.onSurfaceVariant,
                        accent = vade.paid,
                    )
                    SettingsSection.SECURITY -> QuadStyle(
                        text = "Denetim $securityScoreLabel",
                        bg = if (uiState.securityPreferences.biometricLockEnabled) vade.paidContainer else vade.dueSoonContainer,
                        fg = if (uiState.securityPreferences.biometricLockEnabled) vade.paid else vade.dueSoon,
                        accent = vade.catCreditCard,
                    )
                    SettingsSection.AI_BACKUP -> QuadStyle(
                        text = if (uiState.geminiPreferences.hasApiKey) "Gemini Hazır" else "Yedek & AI",
                        bg = MaterialTheme.colorScheme.tertiaryContainer,
                        fg = MaterialTheme.colorScheme.onTertiaryContainer,
                        accent = MaterialTheme.colorScheme.tertiary,
                    )
                    SettingsSection.WEB_ACCESS -> QuadStyle(
                        text = when {
                            webSyncState.webAccessEnabled && webSyncState.liveConnected -> "Canlı Bağlı"
                            webSyncState.isRegistered && webSyncState.webAccessEnabled -> "Aktif"
                            webSyncState.isRegistered -> "Duraklatıldı"
                            else -> "Kurulmadı"
                        },
                        bg = if (webSyncState.webAccessEnabled && webSyncState.isRegistered) vade.paidContainer else MaterialTheme.colorScheme.surfaceVariant,
                        fg = if (webSyncState.webAccessEnabled && webSyncState.isRegistered) vade.paid else MaterialTheme.colorScheme.onSurfaceVariant,
                        accent = if (webSyncState.webAccessEnabled && webSyncState.isRegistered) vade.paid else MaterialTheme.colorScheme.primary,
                    )
                    SettingsSection.CONTACT_SUPPORT -> QuadStyle(
                        text = "E-posta",
                        bg = MaterialTheme.colorScheme.primaryContainer,
                        fg = MaterialTheme.colorScheme.onPrimaryContainer,
                        accent = MaterialTheme.colorScheme.primary,
                    )
                }

                SettingsCategoryCard(
                    section = section,
                    accentColor = accentColor,
                    badgeText = badgeText,
                    badgeBg = badgeBg,
                    badgeFg = badgeFg,
                    entranceIndex = section.ordinal,
                    onClick = { onOpenSection(section) },
                )
            }
        }
    }
}

private data class QuadStyle(
    val text: String,
    val bg: Color,
    val fg: Color,
    val accent: Color,
)

@Composable
private fun SettingsCategoryCard(
    section: SettingsSection,
    accentColor: Color,
    badgeText: String,
    badgeBg: Color,
    badgeFg: Color,
    entranceIndex: Int = 0,
    onClick: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .vadeEntrance(entranceIndex)
            .clip(MaterialTheme.shapes.extraLarge)
            .vadePressScale(onClick = onClick)
            .testTag("settings_category_${section.name.lowercase(Locale.US)}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.extraLarge,
                )
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = section.icon,
                    contentDescription = section.titleTr,
                    tint = accentColor,
                    modifier = Modifier.size(24.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = section.titleTr,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    StatusPill(
                        text = badgeText,
                        containerColor = badgeBg,
                        contentColor = badgeFg,
                    )
                }
                Text(
                    text = section.subtitleTr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun SettingsSectionCard(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.extraLarge,
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            content()
        }
    }
}

internal fun normalizeTurkishSearch(raw: String): String = raw
    .trim()
    .replace('İ', 'i')
    .replace('I', 'ı')
    .lowercase(Locale.ROOT)
    .replace("\u0307", "")
    .replace('ı', 'i')
    .replace('ğ', 'g')
    .replace('ü', 'u')
    .replace('ş', 's')
    .replace('ö', 'o')
    .replace('ç', 'c')
