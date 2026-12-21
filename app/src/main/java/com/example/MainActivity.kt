package com.example

import android.Manifest
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PersistableBundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.BackupPayload
import com.example.data.DateUtils
import com.example.data.StockPortfolioCalculator
import com.example.data.model.AppThemeMode
import com.example.data.model.BiometricRelockTimeout
import com.example.data.model.DebtCategory
import com.example.data.model.IncomeCategory
import com.example.data.model.InstallmentWithDebt
import com.example.data.model.LedgerDirection
import com.example.data.model.PortfolioColor
import com.example.data.model.SavingsAssetGroup
import com.example.data.model.SavingsAssetType
import com.example.data.model.StartupDestination
import com.example.data.model.StockCurrency
import com.example.data.model.StockMarket
import com.example.data.model.StockSearchResult
import com.example.data.model.StockTransactionType
import com.example.data.model.VaultCategory
import com.example.data.model.VaultItemEntity
import com.example.data.repository.ArchiveTransition
import com.example.notifications.ReminderNotificationHelper
import com.example.security.BiometricAuthHelper
import com.example.security.BiometricLockController
import com.example.security.EncryptedBackupManager
import com.example.security.VaultValidator
import com.example.ui.VadePlanUiState
import com.example.ui.VadePlanViewModel
import com.example.ui.components.BackupRestoreConfirmDialog
import com.example.ui.components.EncryptedExportPasswordDialog
import com.example.ui.components.EncryptedImportPasswordDialog
import com.example.ui.components.EnterStatementAmountDialog
import com.example.ui.components.GeminiSetupGuideDialog
import com.example.ui.components.LocalDisplayFormat
import com.example.ui.components.LocalPrivacyMode
import com.example.ui.components.PanicWipeConfirmDialog
import com.example.ui.components.VadeDisplayFormat
import com.example.ui.screens.AssetsSubTab
import com.example.ui.screens.DebtDetailScreen
import com.example.ui.screens.DebtsScreen
import com.example.ui.screens.FinanceSegment
import com.example.ui.screens.GoalsSimulatorScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.StockDetailScreen
import com.example.ui.screens.VaultHubScreen
import com.example.ui.screens.settings.SettingsCallbacks
import com.example.ui.screens.settings.SettingsHubScreen
import com.example.ui.screens.settings.SettingsSection
import com.example.ui.sheets.AddAnnualExpenseSheet
import com.example.ui.sheets.AddDebtSheet
import com.example.ui.sheets.AddEditStockPortfolioSheet
import com.example.ui.sheets.AddEditStockTransactionSheet
import com.example.ui.sheets.AddEditVaultItemSheet
import com.example.ui.sheets.AddIncomeSheet
import com.example.ui.sheets.AddPersonalLedgerSheet
import com.example.ui.sheets.AddSavingsAssetSheet
import com.example.ui.sheets.AddSavingsGoalSheet
import com.example.ui.sheets.EditDebtSheet
import com.example.ui.sheets.ManualStockPriceDialog
import com.example.ui.sheets.StockSymbolSearchSheet
import com.example.ui.theme.LocalVadeColors
import com.example.ui.theme.VadePlanTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.Arrays
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

private const val MAX_BACKUP_IMPORT_BYTES = 10L * 1024L * 1024L

enum class VadeTab(
    val routeId: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME("home", R.string.nav_home, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    DEBTS("debts", R.string.nav_debts, Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    SCHEDULE("schedule", R.string.nav_schedule, Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
    GOALS("goals", R.string.nav_goals, Icons.Filled.Savings, Icons.Outlined.Savings),
    REPORTS("reports", R.string.nav_reports, Icons.Filled.Assessment, Icons.Outlined.Assessment),
}

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Tapjacking / overlay touch hijacking protection
        window.decorView.rootView.filterTouchesWhenObscured = true
        ReminderNotificationHelper.ensureChannelCreated(this)

        val container = VadePlanApplication.container(applicationContext)
        val vmFactory = VadePlanViewModel.Factory(
            repository = container.debtRepository,
            appContext = applicationContext,
            geminiService = container.geminiFinancialService,
        )

        setContent {
            val viewModel: VadePlanViewModel = viewModel(factory = vmFactory)
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val darkTheme = when (uiState.extendedPreferences.themeMode) {
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK, AppThemeMode.AMOLED -> true
            }
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                )
                onDispose {}
            }
            VadePlanTheme(
                themeMode = uiState.extendedPreferences.themeMode,
                accentPalette = uiState.personalization.accentPalette,
                useDynamicColor = uiState.personalization.useDynamicColor,
                uiDensity = uiState.personalization.uiDensity,
                fontScale = uiState.personalization.fontScale,
            ) {
                VadePlanApp(
                    viewModel = viewModel,
                    uiState = uiState,
                    activity = this,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VadePlanApp(
    viewModel: VadePlanViewModel,
    uiState: VadePlanUiState,
    activity: FragmentActivity,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val biometricAvailable = remember(context) { BiometricAuthHelper.canAuthenticate(context) }
    val lockController = remember { BiometricLockController() }
    var isUnlocked by rememberSaveable { mutableStateOf(false) }
    var biometricError by remember { mutableStateOf<String?>(null) }
    var cooldownSecondsLeft by remember { mutableIntStateOf(0) }
    var isAppInBackground by remember { mutableStateOf(false) }
    val bypassNextLockOnce = remember { AtomicBoolean(false) }

    var appliedStartupDestination by rememberSaveable { mutableStateOf(false) }
    var currentTab by rememberSaveable { mutableStateOf(VadeTab.HOME) }
    var financeSegment by rememberSaveable { mutableStateOf(FinanceSegment.DEBTS) }
    var selectedDebtId by rememberSaveable { mutableStateOf<Long?>(null) }

    var showAddDebtSheet by rememberSaveable { mutableStateOf(false) }
    var addSheetInitialCategory by rememberSaveable { mutableStateOf(DebtCategory.LOAN) }
    var editingDebtId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pendingStatementInstallmentId by rememberSaveable { mutableStateOf<Long?>(null) }

    var showAddIncomeSheet by rememberSaveable { mutableStateOf(false) }
    var addIncomeInitialCategory by rememberSaveable { mutableStateOf(IncomeCategory.SALARY) }
    var editingIncomeId by rememberSaveable { mutableStateOf<Long?>(null) }

    var showAddAssetSheet by rememberSaveable { mutableStateOf(false) }
    var addAssetInitialType by rememberSaveable { mutableStateOf(SavingsAssetType.GOLD_24K) }
    var editingAssetId by rememberSaveable { mutableStateOf<Long?>(null) }

    var showAddLedgerSheet by rememberSaveable { mutableStateOf(false) }
    var addLedgerInitialDirection by rememberSaveable { mutableStateOf(LedgerDirection.RECEIVABLE) }
    var editingLedgerId by rememberSaveable { mutableStateOf<Long?>(null) }

    var showAddAnnualSheet by rememberSaveable { mutableStateOf(false) }
    var editingAnnualExpenseId by rememberSaveable { mutableStateOf<Long?>(null) }

    var showAddGoalSheet by rememberSaveable { mutableStateOf(false) }
    var editingGoalId by rememberSaveable { mutableStateOf<Long?>(null) }

    var showSettingsHub by rememberSaveable { mutableStateOf(false) }
    var settingsInitialSection by rememberSaveable { mutableStateOf<SettingsSection?>(null) }
    var showVaultHub by rememberSaveable { mutableStateOf(false) }
    var showAddVaultSheet by rememberSaveable { mutableStateOf(false) }
    var editingVaultItemId by rememberSaveable { mutableStateOf<Long?>(null) }
    var vaultInitialCategoryName by rememberSaveable { mutableStateOf(VaultCategory.IBAN_BANK.name) }
    var vaultPrelinkDebtId by rememberSaveable { mutableStateOf<Long?>(null) }
    var vaultPrelinkAnnualId by rememberSaveable { mutableStateOf<Long?>(null) }

    // Faz C/D Stock Portfolio states
    var assetsSubTab by rememberSaveable { mutableStateOf(AssetsSubTab.METALS_FX) }
    var selectedStockSymbol by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedStockDetailPortfolioId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showAddEditPortfolioSheet by rememberSaveable { mutableStateOf(false) }
    var editingPortfolioId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showStockSearchSheet by rememberSaveable { mutableStateOf(false) }
    var showAddEditStockTxSheet by rememberSaveable { mutableStateOf(false) }
    var editingStockTxId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pendingStockTxInitialTypeName by rememberSaveable { mutableStateOf(StockTransactionType.BUY.name) }
    var pendingStockTargetSymbol by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingStockTargetDisplay by rememberSaveable { mutableStateOf("") }
    var pendingStockTargetName by rememberSaveable { mutableStateOf("") }
    var pendingStockTargetMarketName by rememberSaveable { mutableStateOf(StockMarket.BIST.name) }
    var pendingStockTargetCurrencyName by rememberSaveable { mutableStateOf(StockCurrency.TRY.name) }
    var showManualStockPriceDialog by rememberSaveable { mutableStateOf(false) }

    var showGeminiGuideDialog by rememberSaveable { mutableStateOf(false) }
    var showPaydayDialog by rememberSaveable { mutableStateOf(false) }

    // Encrypted backup & Panic Wipe dialog states
    var showEncryptedExportDialog by remember { mutableStateOf(false) }
    val pendingExportPasswordRef = remember { AtomicReference<CharArray?>(null) }
    var pendingEncryptedRawImport by remember { mutableStateOf<String?>(null) }
    var isDecryptingImport by remember { mutableStateOf(false) }
    var decryptImportError by remember { mutableStateOf<String?>(null) }
    var pendingRestorePayload by remember { mutableStateOf<Pair<BackupPayload, Boolean>?>(null) }
    var showPanicWipeDialog by remember { mutableStateOf(false) }

    var hasNotificationPermission by remember {
        mutableStateOf(ReminderNotificationHelper.hasNotificationPermission(context))
    }

    val biometricLockEnabledState = rememberUpdatedState(uiState.securityPreferences.biometricLockEnabled)
    val relockTimeoutState = rememberUpdatedState(uiState.personalization.biometricRelockTimeout)
    val shouldSecureScreen = uiState.securityPreferences.biometricLockEnabled ||
        uiState.securityPreferences.privacyModeEnabled ||
        uiState.personalization.screenshotProtectionEnabled

    DisposableEffect(activity, shouldSecureScreen) {
        if (shouldSecureScreen) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {}
    }

    DisposableEffect(lifecycleOwner, activity, context) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    if (!activity.isChangingConfigurations && !bypassNextLockOnce.get()) {
                        isAppInBackground = true
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    if (!activity.isChangingConfigurations && !bypassNextLockOnce.get()) {
                        isAppInBackground = true
                        if (biometricLockEnabledState.value) {
                            lockController.onAppBackgrounded(SystemClock.elapsedRealtime())
                            if (relockTimeoutState.value == BiometricRelockTimeout.IMMEDIATE) {
                                isUnlocked = false
                            }
                        }
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    isAppInBackground = false
                    val bypassed = bypassNextLockOnce.getAndSet(false)
                    hasNotificationPermission =
                        ReminderNotificationHelper.hasNotificationPermission(context)
                    if (bypassed) {
                        lockController.clearBackgroundMark()
                    } else if (
                        biometricLockEnabledState.value &&
                        isUnlocked &&
                        lockController.shouldRelockOnResume(
                            nowElapsedMs = SystemClock.elapsedRealtime(),
                            timeout = relockTimeoutState.value,
                            biometricLockEnabled = true,
                        )
                    ) {
                        isUnlocked = false
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(cooldownSecondsLeft) {
        if (cooldownSecondsLeft > 0) {
            delay(1000L)
            val remMs = lockController.remainingCooldownMillis(SystemClock.elapsedRealtime())
            cooldownSecondsLeft = ((remMs + 999L) / 1000L).toInt().coerceAtLeast(0)
            if (cooldownSecondsLeft == 0) {
                biometricError = null
            }
        }
    }

    // Apply personalized StartupDestination once on cold start after DataStore loads
    LaunchedEffect(uiState.isLoading) {
        if (!uiState.isLoading && !appliedStartupDestination) {
            val prefs = uiState.personalization
            val modules = prefs.moduleVisibility
            fun resolveSafeSegment(raw: String): FinanceSegment {
                val parsed = FinanceSegment.entries.firstOrNull { it.name == raw } ?: FinanceSegment.DEBTS
                return when (parsed) {
                    FinanceSegment.ASSETS -> if (modules.showSavingsAssets) FinanceSegment.ASSETS else FinanceSegment.DEBTS
                    FinanceSegment.PEOPLE -> if (modules.showPersonalLedger) FinanceSegment.PEOPLE else FinanceSegment.DEBTS
                    else -> parsed
                }
            }
            when (prefs.startupDestination) {
                StartupDestination.HOME -> currentTab = VadeTab.HOME
                StartupDestination.DEBTS -> {
                    currentTab = VadeTab.DEBTS
                    financeSegment = resolveSafeSegment(prefs.defaultFinanceSegmentName)
                }
                StartupDestination.INCOMES -> {
                    currentTab = VadeTab.DEBTS
                    financeSegment = FinanceSegment.INCOMES
                }
                StartupDestination.ASSETS -> {
                    currentTab = VadeTab.DEBTS
                    financeSegment = if (modules.showSavingsAssets) FinanceSegment.ASSETS else FinanceSegment.DEBTS
                }
                StartupDestination.PEOPLE -> {
                    currentTab = VadeTab.DEBTS
                    financeSegment = if (modules.showPersonalLedger) FinanceSegment.PEOPLE else FinanceSegment.DEBTS
                }
                StartupDestination.SCHEDULE -> currentTab = VadeTab.SCHEDULE
                StartupDestination.GOALS -> currentTab = VadeTab.GOALS
                StartupDestination.REPORTS -> currentTab = VadeTab.REPORTS
                StartupDestination.LAST_VISITED -> {
                    currentTab = VadeTab.entries.firstOrNull { it.routeId.equals(prefs.lastVisitedTabName, ignoreCase = true) || it.name.equals(prefs.lastVisitedTabName, ignoreCase = true) } ?: VadeTab.HOME
                    financeSegment = resolveSafeSegment(prefs.lastVisitedSegmentName)
                }
            }
            appliedStartupDestination = true
        }
    }

    // Persist last visited tab/segment for StartupDestination.LAST_VISITED
    LaunchedEffect(currentTab, financeSegment, appliedStartupDestination) {
        if (appliedStartupDestination) {
            viewModel.saveLastVisited(currentTab.routeId, financeSegment.name)
        }
    }

    // Guard active FinanceSegment, Vault overlay, and Stock Portfolios when user hides modules
    val modules = uiState.personalization.moduleVisibility
    LaunchedEffect(
        modules.showSavingsAssets,
        modules.showPersonalLedger,
        modules.showVault,
        modules.showStockPortfolios,
        financeSegment,
        showVaultHub,
        assetsSubTab,
    ) {
        if (financeSegment == FinanceSegment.ASSETS && !modules.showSavingsAssets) {
            financeSegment = FinanceSegment.DEBTS
        } else if (financeSegment == FinanceSegment.PEOPLE && !modules.showPersonalLedger) {
            financeSegment = FinanceSegment.DEBTS
        }
        if (showVaultHub && !modules.showVault) {
            showVaultHub = false
        }
        if (!modules.showStockPortfolios) {
            if (assetsSubTab == AssetsSubTab.STOCKS) assetsSubTab = AssetsSubTab.METALS_FX
            if (selectedStockSymbol != null) selectedStockSymbol = null
        }
    }

    // Silently refresh stale stock quotes (>5 min TTL) when opening Stock Portfolios sub-tab
    LaunchedEffect(currentTab, financeSegment, assetsSubTab, modules.showStockPortfolios) {
        if (
            currentTab == VadeTab.DEBTS &&
            financeSegment == FinanceSegment.ASSETS &&
            assetsSubTab == AssetsSubTab.STOCKS &&
            modules.showStockPortfolios &&
            uiState.stockTransactions.isNotEmpty()
        ) {
            viewModel.refreshAllStockQuotes(forceRefresh = false)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotificationPermission = granted || ReminderNotificationHelper.hasNotificationPermission(context)
        scope.launch {
            snackbarHostState.showSnackbar(
                if (hasNotificationPermission) {
                    "Ödeme hatırlatma bildirimleri etkinleştirildi."
                } else {
                    "Bildirim izni verilmedi. Ayarlardan istediğiniz zaman açabilirsiniz."
                }
            )
        }
    }

    val exportEncryptedLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri ->
        val chars = pendingExportPasswordRef.getAndSet(null)
        if (uri != null && chars != null) {
            scope.launch {
                val result = runCatching {
                    val encrypted = viewModel.generateEncryptedBackup(chars).getOrThrow()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                            out.write(encrypted.toByteArray(Charsets.UTF_8))
                        } ?: error("Dosya açılamadı.")
                    }
                }
                snackbarHostState.showSnackbar(
                    if (result.isSuccess) "Şifreli yedek (.vpbackup) başarıyla kaydedildi."
                    else result.exceptionOrNull()?.message ?: "Şifreli yedek kaydedilirken bir hata oluştu."
                )
            }
        } else if (chars != null) {
            Arrays.fill(chars, '\u0000')
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val success = runCatching {
                    val payload = viewModel.generateBackupJson()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                            out.write(payload.toByteArray(Charsets.UTF_8))
                        } ?: error("Dosya açılamadı.")
                    }
                }.isSuccess
                snackbarHostState.showSnackbar(
                    if (success) "Yedek dosyası (JSON) başarıyla kaydedildi."
                    else "Yedek dosyası kaydedilirken bir hata oluştu."
                )
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val readResult = runCatching {
                    withContext(Dispatchers.IO) {
                        readBoundedUtf8Text(context, uri, MAX_BACKUP_IMPORT_BYTES)
                    }
                }
                readResult.fold(
                    onSuccess = { raw ->
                        if (EncryptedBackupManager.isEncryptedBackup(raw)) {
                            decryptImportError = null
                            isDecryptingImport = false
                            pendingEncryptedRawImport = raw
                        } else {
                            viewModel.parseBackupPayload(raw).fold(
                                onSuccess = { parsed ->
                                    pendingRestorePayload = parsed to false
                                },
                                onFailure = { err ->
                                    snackbarHostState.showSnackbar(
                                        err.message ?: "Geçersiz yedek dosyası."
                                    )
                                },
                            )
                        }
                    },
                    onFailure = { err ->
                        snackbarHostState.showSnackbar(
                            err.message ?: "Yedek dosyası okunamadı."
                        )
                    },
                )
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val success = runCatching {
                    val payload = viewModel.generateCsvExport()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                            out.write(payload.toByteArray(Charsets.UTF_8))
                        } ?: error("Dosya açılamadı.")
                    }
                }.isSuccess
                snackbarHostState.showSnackbar(
                    if (success) "Excel (CSV) tablosu başarıyla dışa aktarıldı."
                    else "CSV dışa aktarma sırasında bir hata oluştu."
                )
            }
        }
    }

    val requestNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            bypassNextLockOnce.set(true)
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            hasNotificationPermission = ReminderNotificationHelper.hasNotificationPermission(context)
        }
    }

    if (uiState.isLoading) {
        LoadingProtectionOverlay()
        return
    }

    val mustLock = uiState.securityPreferences.biometricLockEnabled &&
        !isUnlocked &&
        biometricAvailable

    if (mustLock) {
        BiometricLockOverlay(
            errorMessage = biometricError,
            cooldownSeconds = cooldownSecondsLeft,
            onAuthenticate = {
                val now = SystemClock.elapsedRealtime()
                if (lockController.isInCooldown(now)) {
                    val remMs = lockController.remainingCooldownMillis(now)
                    cooldownSecondsLeft = ((remMs + 999L) / 1000L).toInt().coerceAtLeast(1)
                    biometricError = "Çok fazla başarısız deneme. $cooldownSecondsLeft sn bekleyin."
                    return@BiometricLockOverlay
                }
                biometricError = null
                bypassNextLockOnce.set(true)
                BiometricAuthHelper.authenticate(
                    activity = activity,
                    onSuccess = {
                        lockController.recordAuthSuccess()
                        cooldownSecondsLeft = 0
                        isUnlocked = true
                        biometricError = null
                    },
                    onError = { msg ->
                        biometricError = msg
                    },
                    onAuthFailedAttempt = {
                        val cd = lockController.recordAuthFailure(SystemClock.elapsedRealtime())
                        if (cd > 0L) {
                            cooldownSecondsLeft = ((cd + 999L) / 1000L).toInt().coerceAtLeast(1)
                            biometricError = "Çok fazla başarısız deneme. $cooldownSecondsLeft sn bekleyin."
                        }
                    },
                )
            },
        )
        return
    }

    CompositionLocalProvider(
        LocalPrivacyMode provides uiState.securityPreferences.privacyModeEnabled,
        LocalDisplayFormat provides VadeDisplayFormat(
            privacyMode = uiState.securityPreferences.privacyModeEnabled,
            privacyMaskStyle = uiState.personalization.privacyMaskStyle,
            showDecimals = uiState.personalization.showDecimals,
            secondaryCurrency = uiState.personalization.secondaryCurrency,
        ),
    ) {
        val selectedDebt = selectedDebtId?.let { id ->
            uiState.debts.firstOrNull { it.debt.id == id }
        }
        val editingDebtTarget = editingDebtId?.let { id ->
            uiState.debts.firstOrNull { it.debt.id == id }
        }
        val pendingStatementTarget = pendingStatementInstallmentId?.let { instId ->
            uiState.debts.asSequence()
                .flatMap { dwi -> dwi.installments.asSequence().map { InstallmentWithDebt(it, dwi.debt) } }
                .firstOrNull { it.installment.id == instId }
        }
        val editingIncome = editingIncomeId?.let { id ->
            uiState.incomes.firstOrNull { it.id == id }
        }
        val editingAsset = editingAssetId?.let { id ->
            uiState.savingsAssets.firstOrNull { it.id == id }
        }
        val editingLedger = editingLedgerId?.let { id ->
            uiState.personalLedger.firstOrNull { it.id == id }
        }
        val editingAnnualExpense = editingAnnualExpenseId?.let { id ->
            uiState.annualExpenses.firstOrNull { it.id == id }
        }
        val editingGoal = editingGoalId?.let { id ->
            uiState.savingsGoals.firstOrNull { it.id == id }
        }
        val editingVaultItem = editingVaultItemId?.let { id ->
            uiState.vaultItems.firstOrNull { it.id == id }
        }
        val editingPortfolio = editingPortfolioId?.let { id ->
            uiState.stockPortfolios.firstOrNull { it.id == id }
        }
        val editingStockTx = editingStockTxId?.let { id ->
            uiState.stockTransactions.firstOrNull { it.id == id }
        }
        val selectedStockHolding = remember(
            selectedStockSymbol,
            selectedStockDetailPortfolioId,
            uiState.stockTransactions,
            uiState.stockQuotesBySymbol,
            uiState.exchangeRateState,
        ) {
            val sym = selectedStockSymbol ?: return@remember null
            val scopedTxs = uiState.stockTransactions.filter { tx ->
                tx.symbol.equals(sym, ignoreCase = true) &&
                    (selectedStockDetailPortfolioId == null || tx.portfolioId == selectedStockDetailPortfolioId)
            }
            if (scopedTxs.isEmpty()) return@remember null
            StockPortfolioCalculator.calculateHolding(
                symbol = sym.uppercase(),
                transactions = scopedTxs,
                quote = uiState.stockQuotesBySymbol[sym.uppercase()],
                fxRates = uiState.exchangeRateState,
            )
        }

        val copyVaultItem: (VaultItemEntity) -> Unit = { entity ->
            scope.launch {
                val dec = viewModel.decryptVaultItem(entity)
                if (dec.primaryValue.isNotBlank()) {
                    copySensitiveToClipboard(context, dec.title, dec.primaryValue)
                    snackbarHostState.showSnackbar("\"${dec.title}\" panoya kopyalandı.")
                } else {
                    snackbarHostState.showSnackbar("Bu kayıt çözülemedi veya boş.")
                }
            }
        }

        val shareVaultItem: (VaultItemEntity) -> Unit = { entity ->
            scope.launch {
                val dec = viewModel.decryptVaultItem(entity)
                val text = VaultValidator.buildShareText(dec)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, dec.title)
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                bypassNextLockOnce.set(true)
                context.startActivity(Intent.createChooser(shareIntent, "Finansal Bilgiyi Paylaş"))
            }
        }

        BackHandler(enabled = !showSettingsHub && !showVaultHub && selectedStockHolding != null) {
            selectedStockSymbol = null
        }
        BackHandler(enabled = !showSettingsHub && !showVaultHub && selectedStockHolding == null && selectedDebt != null) {
            selectedDebtId = null
        }
        BackHandler(enabled = !showSettingsHub && !showVaultHub && selectedStockHolding == null && selectedDebt == null && currentTab != VadeTab.HOME) {
            currentTab = VadeTab.HOME
        }

        Box(modifier = Modifier.fillMaxSize()) {
        if (showSettingsHub) {
            SettingsHubScreen(
                uiState = uiState,
                biometricAvailable = biometricAvailable,
                hasNotificationPermission = hasNotificationPermission,
                snackbarHostState = snackbarHostState,
                initialSection = settingsInitialSection,
                callbacks = SettingsCallbacks(
                    onSelectThemeMode = viewModel::setThemeMode,
                    onSelectAccentPalette = viewModel::setAccentPalette,
                    onToggleDynamicColor = viewModel::setUseDynamicColor,
                    onSelectUiDensity = viewModel::setUiDensity,
                    onSelectFontScale = viewModel::setFontScale,
                    onToggleShowDecimals = viewModel::setShowDecimals,
                    onSelectSecondaryCurrency = viewModel::setSecondaryReferenceCurrency,
                    onSelectStartupDestination = viewModel::setStartupDestination,
                    onSelectDefaultFinanceSegment = viewModel::setDefaultFinanceSegment,
                    onToggleHomeWidget = viewModel::toggleHomeWidgetVisibility,
                    onMoveHomeWidget = viewModel::moveHomeWidget,
                    onResetHomeWidgets = {
                        viewModel.resetHomeWidgets()
                        scope.launch {
                            snackbarHostState.showSnackbar("Ana Ekran kart sırası varsayılana döndürüldü.")
                        }
                    },
                    onUpdateModuleVisibility = viewModel::updateModuleVisibility,
                    onSelectBillingCycleMode = viewModel::setBillingCycleMode,
                    onEditPayday = { showPaydayDialog = true },
                    onUpdateDtiThresholds = viewModel::setDtiThresholds,
                    onSelectDefaultSimulatorStrategy = viewModel::setDefaultSimulatorStrategy,
                    onSelectDefaultDebtCategory = viewModel::setDefaultDebtCategory,
                    onSelectKkdfDefaultMode = viewModel::setKkdfDefaultMode,
                    onAddCustomTag = viewModel::addCustomTag,
                    onDeleteCustomTag = viewModel::deleteCustomTag,
                    onAddFavoriteInstitution = viewModel::addFavoriteInstitution,
                    onRemoveFavoriteInstitution = viewModel::removeFavoriteInstitution,
                    onResetFavoriteInstitutions = {
                        viewModel.resetFavoriteInstitutions()
                        scope.launch {
                            snackbarHostState.showSnackbar("Favori bankalar varsayılana sıfırlandı.")
                        }
                    },
                    onRequestNotificationPermission = requestNotifications,
                    onUpdateReminderSettings = viewModel::updateReminderSettings,
                    onUpdateNotificationChannels = viewModel::updateNotificationChannels,
                    onUpdateQuietHours = viewModel::updateQuietHours,
                    onSendTestNotification = {
                        val sent = viewModel.sendTestNotification()
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (sent) context.getString(R.string.notif_test_sent)
                                else context.getString(R.string.notif_permission_needed)
                            )
                        }
                        if (!sent) requestNotifications()
                    },
                    onRunCheckNow = {
                        if (hasNotificationPermission) {
                            viewModel.triggerImmediateReminderCheck()
                            scope.launch {
                                snackbarHostState.showSnackbar("Yaklaşan ve geciken ödemeler kontrol ediliyor...")
                            }
                        } else {
                            requestNotifications()
                        }
                    },
                    onSendWeeklyDigestPreview = {
                        val sent = viewModel.sendWeeklyDigestPreview()
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (sent) "Haftalık özet bildirimi gönderildi!"
                                else context.getString(R.string.notif_permission_needed)
                            )
                        }
                        if (!sent) requestNotifications()
                    },
                    onToggleBiometricLock = { enabled ->
                        if (enabled && biometricAvailable) {
                            bypassNextLockOnce.set(true)
                            BiometricAuthHelper.authenticate(
                                activity = activity,
                                title = "Uygulama Kilidini Etkinleştir",
                                subtitle = "Kilidi açmak için kimliğinizi doğrulayın",
                                onSuccess = {
                                    lockController.recordAuthSuccess()
                                    isUnlocked = true
                                    viewModel.setBiometricLockEnabled(true)
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Biyometrik kilit etkinleştirildi.")
                                    }
                                },
                                onError = { msg ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                },
                            )
                        } else {
                            viewModel.setBiometricLockEnabled(false)
                            scope.launch {
                                snackbarHostState.showSnackbar("Uygulama kilidi kapatıldı.")
                            }
                        }
                    },
                    onSelectRelockTimeout = viewModel::setBiometricRelockTimeout,
                    onToggleScreenshotProtection = viewModel::setScreenshotProtectionEnabled,
                    onTogglePrivacyMode = viewModel::setPrivacyModeEnabled,
                    onSelectPrivacyMaskStyle = viewModel::setPrivacyMaskStyle,
                    onRequestPanicWipe = { showPanicWipeDialog = true },
                    onSaveGeminiApiKey = { key ->
                        viewModel.saveGeminiApiKey(key)
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (key.isBlank()) "Gemini API anahtarı temizlendi."
                                else "Gemini API anahtarı Keystore ile şifrelenerek kaydedildi."
                            )
                        }
                    },
                    onSelectGeminiModel = { model ->
                        viewModel.saveGeminiModel(model)
                        scope.launch {
                            snackbarHostState.showSnackbar("Gemini modeli seçildi: $model")
                        }
                    },
                    onTestGeminiConnection = viewModel::testGeminiConnection,
                    onOpenGeminiGuide = { showGeminiGuideDialog = true },
                    onSelectAiResponseTone = viewModel::setAiResponseTone,
                    onSelectDefaultAiFocus = viewModel::setDefaultAiFocus,
                    onRefreshRates = viewModel::refreshExchangeRates,
                    onSelectGoldSpreadPercent = viewModel::setGoldSpreadPercent,
                    onExportEncryptedBackup = { showEncryptedExportDialog = true },
                    onExportJsonBackup = {
                        val today = DateUtils.toDateParts(DateUtils.todayEpochDay())
                        val stamp = "%04d%02d%02d".format(today.year, today.month, today.day)
                        bypassNextLockOnce.set(true)
                        exportJsonLauncher.launch("vadeplan_yedek_$stamp.json")
                    },
                    onImportBackup = {
                        bypassNextLockOnce.set(true)
                        importBackupLauncher.launch(
                            arrayOf("application/octet-stream", "application/json", "text/plain", "*/*")
                        )
                    },
                    onExportCsv = {
                        val today = DateUtils.toDateParts(DateUtils.todayEpochDay())
                        val stamp = "%04d%02d%02d".format(today.year, today.month, today.day)
                        bypassNextLockOnce.set(true)
                        exportCsvLauncher.launch("vadeplan_odemeler_$stamp.csv")
                    },
                ),
                onClose = {
                    showSettingsHub = false
                    settingsInitialSection = null
                },
            )
        } else if (showVaultHub) {
            VaultHubScreen(
                uiState = uiState,
                snackbarHostState = snackbarHostState,
                onDecryptItem = viewModel::decryptVaultItem,
                onCopyItem = copyVaultItem,
                onShareItem = shareVaultItem,
                onToggleFavorite = viewModel::setVaultItemFavorite,
                onAddVaultItem = { category ->
                    editingVaultItemId = null
                    vaultInitialCategoryName = (category ?: VaultCategory.IBAN_BANK).name
                    vaultPrelinkDebtId = null
                    vaultPrelinkAnnualId = null
                    showAddVaultSheet = true
                },
                onEditVaultItem = { entity ->
                    editingVaultItemId = entity.id
                    vaultInitialCategoryName = entity.category.name
                    vaultPrelinkDebtId = entity.linkedDebtId
                    vaultPrelinkAnnualId = entity.linkedAnnualExpenseId
                    showAddVaultSheet = true
                },
                onOpenLinkedDebt = { debtId ->
                    showVaultHub = false
                    selectedDebtId = debtId
                },
                onBack = { showVaultHub = false },
            )
        } else if (selectedStockHolding != null) {
            val detailPortfolioName = selectedStockDetailPortfolioId?.let { pid ->
                uiState.stockPortfolios.firstOrNull { it.id == pid }?.name
            } ?: "Tüm Portföyler"
            StockDetailScreen(
                holding = selectedStockHolding,
                portfolioName = detailPortfolioName,
                isRefreshing = uiState.isRefreshingStockQuotes,
                snackbarHostState = snackbarHostState,
                onRefreshPrice = {
                    viewModel.refreshSingleStockQuote(
                        symbol = selectedStockHolding.symbol,
                        overwriteManualOverride = false,
                    ) { ok ->
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (ok) "${selectedStockHolding.displayCode} fiyatı güncellendi."
                                else "${selectedStockHolding.displayCode} canlı fiyatı alınamadı."
                            )
                        }
                    }
                },
                onOpenManualPriceOverride = {
                    showManualStockPriceDialog = true
                },
                onQuickAction = { actionType ->
                    editingStockTxId = null
                    pendingStockTxInitialTypeName = actionType.name
                    pendingStockTargetSymbol = selectedStockHolding.symbol
                    pendingStockTargetDisplay = selectedStockHolding.displayCode
                    pendingStockTargetName = selectedStockHolding.companyName
                    pendingStockTargetMarketName = selectedStockHolding.market.name
                    pendingStockTargetCurrencyName = selectedStockHolding.currency.name
                    showAddEditStockTxSheet = true
                },
                onEditTransaction = { tx ->
                    editingStockTxId = tx.id
                    pendingStockTxInitialTypeName = tx.type.name
                    pendingStockTargetSymbol = tx.symbol
                    pendingStockTargetDisplay = tx.displayCode
                    pendingStockTargetName = tx.companyName
                    pendingStockTargetMarketName = tx.market.name
                    pendingStockTargetCurrencyName = tx.currency.name
                    showAddEditStockTxSheet = true
                },
                onBack = {
                    selectedStockSymbol = null
                    selectedStockDetailPortfolioId = null
                },
            )
        } else if (selectedDebt != null) {
            DebtDetailScreen(
                debtWithInstallments = selectedDebt,
                exchangeRateState = uiState.exchangeRateState,
                linkedVaultItems = uiState.vaultItemsByDebtId[selectedDebt.debt.id].orEmpty(),
                showVaultModule = modules.showVault,
                onCopyVaultItem = copyVaultItem,
                onLinkNewVaultItem = {
                    editingVaultItemId = null
                    vaultInitialCategoryName = VaultCategory.IBAN_BANK.name
                    vaultPrelinkDebtId = selectedDebt.debt.id
                    vaultPrelinkAnnualId = null
                    showAddVaultSheet = true
                },
                onBack = { selectedDebtId = null },
                onEditDebt = { editingDebtId = selectedDebt.debt.id },
                onToggleInstallmentPaid = { instId, markPaid ->
                    viewModel.toggleInstallmentPaid(instId, markPaid) { outcome ->
                        scope.launch {
                            val msg = when (outcome.transition) {
                                ArchiveTransition.AUTO_ARCHIVED ->
                                    "\"${outcome.debtTitle}\" tamamlandı ve Kredi Arşivi'ne taşındı!"
                                ArchiveTransition.AUTO_RESTORED ->
                                    "\"${outcome.debtTitle}\" tekrar aktif borçlara alındı."
                                ArchiveTransition.NONE ->
                                    if (markPaid) "Ödeme tamamlandı olarak işaretlendi." else "Ödeme bekleyen olarak geri alındı."
                            }
                            snackbarHostState.showSnackbar(msg)
                        }
                    }
                },
                onUpdateInstallment = { instId, newAmt, newDate, markPaid ->
                    viewModel.updateInstallment(instId, newAmt, newDate, markPaid) { outcome ->
                        scope.launch {
                            val msg = when (outcome.transition) {
                                ArchiveTransition.AUTO_ARCHIVED ->
                                    "\"${outcome.debtTitle}\" tamamlandı ve Kredi Arşivi'ne taşındı!"
                                ArchiveTransition.AUTO_RESTORED ->
                                    "\"${outcome.debtTitle}\" tekrar aktif borçlara alındı."
                                ArchiveTransition.NONE ->
                                    if (markPaid) "Ekstre tutarı kaydedildi ve ödendi işaretlendi!"
                                    else "Tutar güncellendi: ${DateUtils.formatCurrency(newAmt)}"
                            }
                            snackbarHostState.showSnackbar(msg)
                        }
                    }
                },
                onUpdateDebtRenewal = { debtId, cat, date, warnDays ->
                    viewModel.updateDebtRenewal(debtId, cat, date, warnDays) {
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (cat != null && date != null) {
                                    "Poliçe yenileme tarihi güncellendi: ${DateUtils.formatDateShort(date)}"
                                } else {
                                    "Poliçe yenileme uyarısı kaldırıldı."
                                }
                            )
                        }
                    }
                },
                onUpdateDebtInterest = { debtId, principal, rate, includeTax, origTerm, priorPaid ->
                    viewModel.updateDebtInterest(debtId, principal, rate, includeTax, origTerm, priorPaid) {
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (rate > 0.0) "Faiz ve maliyet bilgisi güncellendi."
                                else "Faiz bilgisi temizlendi."
                            )
                        }
                    }
                },
                onUpdateDebtArchiveRates = { debtId, closingDate, usd, eur, goldGram, goldQuarter ->
                    viewModel.updateDebtArchiveRates(
                        debtId = debtId,
                        archivedAtEpochDay = closingDate,
                        usdRate = usd,
                        eurRate = eur,
                        goldGramRate = goldGram,
                        goldQuarterRate = goldQuarter,
                    ) {
                        scope.launch {
                            snackbarHostState.showSnackbar("Arşiv kapanış tarihi ve kurları güncellendi.")
                        }
                    }
                },
                onSetDebtArchived = { debtId, archived ->
                    viewModel.setDebtArchived(debtId, archived) {
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (archived) "Kredi arşive taşındı ve kapanış kurları kaydedildi."
                                else "Kredi tekrar aktif borçlara alındı."
                            )
                        }
                    }
                },
                onAddNextRecurringCycle = { debtId ->
                    viewModel.addNextRecurringCycle(debtId) {
                        scope.launch {
                            snackbarHostState.showSnackbar("Yeni aylık dönem eklendi.")
                        }
                    }
                },
                onDeleteDebt = { debtId ->
                    viewModel.deleteDebt(debtId)
                    selectedDebtId = null
                },
                snackbarHostState = snackbarHostState,
            )
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 600.dp

                Row(modifier = Modifier.fillMaxSize()) {
                    if (useNavRail) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight(),
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            VadeTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes),
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(tab.labelRes),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    modifier = Modifier.testTag("nav_rail_${tab.routeId}"),
                                )
                            }
                        }
                    }

                    Scaffold(
                        modifier = Modifier.weight(1f),
                        containerColor = MaterialTheme.colorScheme.background,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                        topBar = {
                            val privacyOn = uiState.securityPreferences.privacyModeEnabled
                            TopAppBar(
                                title = {
                                    Column {
                                        Text(
                                            text = when (currentTab) {
                                                VadeTab.HOME -> stringResource(R.string.app_name)
                                                VadeTab.DEBTS -> stringResource(R.string.nav_debts)
                                                VadeTab.SCHEDULE -> "Ödeme Takvimi"
                                                VadeTab.GOALS -> "Hedefler & Simülatör"
                                                VadeTab.REPORTS -> "Aylık Raporlar"
                                            },
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (currentTab == VadeTab.HOME) {
                                            Text(
                                                text = stringResource(R.string.home_subtitle),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                },
                                actions = {
                                    if (modules.showVault) {
                                        IconButton(
                                            onClick = { showVaultHub = true },
                                            modifier = Modifier.testTag("topbar_vault_btn"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Lock,
                                                contentDescription = "Finansal Bilgi & IBAN Kasası",
                                                tint = MaterialTheme.colorScheme.secondary,
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { viewModel.togglePrivacyMode() },
                                        modifier = Modifier.testTag("topbar_privacy_toggle_btn"),
                                    ) {
                                        Icon(
                                            imageVector = if (privacyOn) {
                                                Icons.Filled.VisibilityOff
                                            } else {
                                                Icons.Filled.Visibility
                                            },
                                            contentDescription = if (privacyOn) {
                                                "Gizlilik modunu kapat"
                                            } else {
                                                "Gizlilik modunu aç"
                                            },
                                            tint = if (privacyOn) {
                                                MaterialTheme.colorScheme.tertiary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            hasNotificationPermission =
                                                ReminderNotificationHelper.hasNotificationPermission(context)
                                            settingsInitialSection = null
                                            showSettingsHub = true
                                        },
                                        modifier = Modifier.testTag("topbar_reminder_settings_btn"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Settings,
                                            contentDescription = stringResource(R.string.action_reminder_settings),
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.background,
                                ),
                            )
                        },
                        bottomBar = {
                            if (!useNavRail) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                ) {
                                    VadeTab.entries.forEach { tab ->
                                        val selected = currentTab == tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { currentTab = tab },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = stringResource(tab.labelRes),
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = stringResource(tab.labelRes),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            },
                                            modifier = Modifier.testTag("nav_bar_${tab.routeId}"),
                                        )
                                    }
                                }
                            }
                        },
                        floatingActionButton = {
                            if (currentTab == VadeTab.HOME || currentTab == VadeTab.DEBTS || currentTab == VadeTab.GOALS) {
                                val vade = LocalVadeColors.current
                                val isGoalMode = currentTab == VadeTab.GOALS
                                val isIncomeMode = currentTab == VadeTab.DEBTS && financeSegment == FinanceSegment.INCOMES
                                val isAssetMode = currentTab == VadeTab.DEBTS && financeSegment == FinanceSegment.ASSETS
                                val isStockMode = isAssetMode && modules.showStockPortfolios && assetsSubTab == AssetsSubTab.STOCKS
                                val isPeopleMode = currentTab == VadeTab.DEBTS && financeSegment == FinanceSegment.PEOPLE
                                ExtendedFloatingActionButton(
                                    onClick = {
                                        when {
                                            isGoalMode -> {
                                                editingGoalId = null
                                                showAddGoalSheet = true
                                            }
                                            isIncomeMode -> {
                                                editingIncomeId = null
                                                addIncomeInitialCategory =
                                                    uiState.selectedIncomeCategoryFilter ?: IncomeCategory.SALARY
                                                showAddIncomeSheet = true
                                            }
                                            isStockMode -> {
                                                showStockSearchSheet = true
                                            }
                                            isAssetMode -> {
                                                editingAssetId = null
                                                addAssetInitialType = when (uiState.selectedAssetGroupFilter) {
                                                    SavingsAssetGroup.GOLD, null -> SavingsAssetType.GOLD_24K
                                                    SavingsAssetGroup.JEWELRY -> SavingsAssetType.GOLD_18K
                                                    SavingsAssetGroup.METALS -> SavingsAssetType.SILVER_GRAM
                                                    SavingsAssetGroup.FX_CASH -> SavingsAssetType.USD
                                                }
                                                showAddAssetSheet = true
                                            }
                                            isPeopleMode -> {
                                                editingLedgerId = null
                                                addLedgerInitialDirection = LedgerDirection.RECEIVABLE
                                                showAddLedgerSheet = true
                                            }
                                            else -> {
                                                addSheetInitialCategory =
                                                    uiState.selectedCategoryFilter ?: uiState.personalization.defaultDebtCategory
                                                showAddDebtSheet = true
                                            }
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Filled.Add,
                                            contentDescription = null,
                                        )
                                    },
                                    text = {
                                        Text(
                                            when {
                                                isGoalMode -> "Hedef Ekle"
                                                isIncomeMode -> stringResource(R.string.action_add_income)
                                                isStockMode -> "Hisse Ekle"
                                                isAssetMode -> stringResource(R.string.action_add_asset)
                                                isPeopleMode -> "Kişi Ekle"
                                                else -> stringResource(R.string.action_add_debt)
                                            }
                                        )
                                    },
                                    containerColor = when {
                                        isStockMode -> MaterialTheme.colorScheme.primary
                                        isAssetMode -> vade.dueSoon
                                        isPeopleMode -> vade.catCreditCard
                                        isGoalMode || isIncomeMode -> MaterialTheme.colorScheme.secondary
                                        else -> MaterialTheme.colorScheme.primary
                                    },
                                    contentColor = when {
                                        isStockMode -> MaterialTheme.colorScheme.onPrimary
                                        isAssetMode -> MaterialTheme.colorScheme.onTertiary
                                        isPeopleMode -> androidx.compose.ui.graphics.Color.White
                                        isGoalMode || isIncomeMode -> MaterialTheme.colorScheme.onSecondary
                                        else -> MaterialTheme.colorScheme.onPrimary
                                    },
                                    modifier = Modifier.testTag(
                                        when {
                                            isGoalMode -> "fab_add_goal"
                                            isIncomeMode -> "fab_add_income"
                                            isStockMode -> "fab_add_stock"
                                            isAssetMode -> "fab_add_asset"
                                            isPeopleMode -> "fab_add_ledger"
                                            else -> "fab_add_debt"
                                        }
                                    ),
                                )
                            }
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
                                when (currentTab) {
                                    VadeTab.HOME -> HomeScreen(
                                        uiState = uiState,
                                        hasNotificationPermission = hasNotificationPermission,
                                        onRequestNotificationPermission = requestNotifications,
                                        onToggleInstallmentPaid = { id, markPaid ->
                                            viewModel.toggleInstallmentPaid(id, markPaid) { outcome ->
                                                scope.launch {
                                                    val msg = when (outcome.transition) {
                                                        ArchiveTransition.AUTO_ARCHIVED ->
                                                            "\"${outcome.debtTitle}\" tamamlandı ve Kredi Arşivi'ne taşındı!"
                                                        ArchiveTransition.AUTO_RESTORED ->
                                                            "\"${outcome.debtTitle}\" tekrar aktif borçlara alındı."
                                                        ArchiveTransition.NONE ->
                                                            if (markPaid) "Ödeme tamamlandı!" else "Ödeme geri alındı."
                                                    }
                                                    snackbarHostState.showSnackbar(msg)
                                                }
                                            }
                                        },
                                        onEnterStatementAmount = { item ->
                                            pendingStatementInstallmentId = item.installment.id
                                        },
                                        onOpenDebtDetail = { debtId -> selectedDebtId = debtId },
                                        onAddDebtWithCategory = { category ->
                                            addSheetInitialCategory = category
                                            showAddDebtSheet = true
                                        },
                                        onAddIncomeWithCategory = { category ->
                                            editingIncomeId = null
                                            addIncomeInitialCategory = category
                                            showAddIncomeSheet = true
                                        },
                                        onOpenIncomesSection = {
                                            financeSegment = FinanceSegment.INCOMES
                                            currentTab = VadeTab.DEBTS
                                        },
                                        onOpenGoalsSection = {
                                            currentTab = VadeTab.GOALS
                                        },
                                        onEditPayday = { showPaydayDialog = true },
                                        onViewReports = { currentTab = VadeTab.REPORTS },
                                        onQuickAddAsset = {
                                            editingAssetId = null
                                            addAssetInitialType = SavingsAssetType.GOLD_24K
                                            showAddAssetSheet = true
                                        },
                                        onQuickAddPerson = {
                                            editingLedgerId = null
                                            addLedgerInitialDirection = LedgerDirection.RECEIVABLE
                                            showAddLedgerSheet = true
                                        },
                                        onOpenVault = { showVaultHub = true },
                                    )

                                    VadeTab.DEBTS -> DebtsScreen(
                                        uiState = uiState,
                                        activeSegment = financeSegment,
                                        onSelectSegment = { financeSegment = it },
                                        onUpdateSearchQuery = viewModel::setSearchQuery,
                                        onSelectCategory = viewModel::selectCategoryFilter,
                                        onSelectTag = viewModel::selectTag,
                                        onSelectIncomeCategory = viewModel::selectIncomeCategoryFilter,
                                        onSelectAssetGroup = viewModel::selectAssetGroupFilter,
                                        onSelectLedgerFilter = viewModel::selectLedgerFilter,
                                        onOpenDebtDetail = { debtId -> selectedDebtId = debtId },
                                        onAddDebt = { category ->
                                            addSheetInitialCategory = category
                                            showAddDebtSheet = true
                                        },
                                        onAddIncome = { category ->
                                            editingIncomeId = null
                                            addIncomeInitialCategory = category
                                            showAddIncomeSheet = true
                                        },
                                        onEditIncome = { income ->
                                            editingIncomeId = income.id
                                            addIncomeInitialCategory = income.category
                                            showAddIncomeSheet = true
                                        },
                                        onToggleIncomeActive = { id, active ->
                                            viewModel.setIncomeActive(id, active)
                                        },
                                        onAddSavingsAsset = { assetType ->
                                            editingAssetId = null
                                            addAssetInitialType = assetType
                                            showAddAssetSheet = true
                                        },
                                        onEditSavingsAsset = { asset ->
                                            editingAssetId = asset.id
                                            addAssetInitialType = asset.assetType
                                            showAddAssetSheet = true
                                        },
                                        onRefreshRates = viewModel::refreshExchangeRates,
                                        onUpdateDebtArchiveRates = { debtId, closingDate, usd, eur, goldGram, goldQuarter ->
                                            viewModel.updateDebtArchiveRates(
                                                debtId = debtId,
                                                archivedAtEpochDay = closingDate,
                                                usdRate = usd,
                                                eurRate = eur,
                                                goldGramRate = goldGram,
                                                goldQuarterRate = goldQuarter,
                                            ) {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("Kredi arşivi kapanış kurları güncellendi.")
                                                }
                                            }
                                        },
                                        onAddPersonalLedger = { direction ->
                                            editingLedgerId = null
                                            addLedgerInitialDirection = direction
                                            showAddLedgerSheet = true
                                        },
                                        onEditPersonalLedger = { entry ->
                                            editingLedgerId = entry.id
                                            addLedgerInitialDirection = entry.direction
                                            showAddLedgerSheet = true
                                        },
                                        onTogglePersonalLedgerSettled = { entry, settled ->
                                            viewModel.togglePersonalLedgerSettled(entry.id, settled)
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    if (settled) "${entry.personName} kaydı kapatıldı."
                                                    else "${entry.personName} kaydı yeniden açıldı."
                                                )
                                            }
                                        },
                                        onSharePersonalLedgerReminder = { entry ->
                                            val msg = viewModel.buildPersonalLedgerShareMessage(entry)
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, msg)
                                            }
                                            bypassNextLockOnce.set(true)
                                            context.startActivity(
                                                Intent.createChooser(shareIntent, "Hatırlatma Mesajı Gönder")
                                            )
                                        },
                                        assetsSubTab = assetsSubTab,
                                        onSelectAssetsSubTab = { assetsSubTab = it },
                                        onSelectStockPortfolio = viewModel::selectStockPortfolio,
                                        onAddStockPortfolio = {
                                            editingPortfolioId = null
                                            showAddEditPortfolioSheet = true
                                        },
                                        onEditStockPortfolio = { portfolio ->
                                            editingPortfolioId = portfolio.id
                                            showAddEditPortfolioSheet = true
                                        },
                                        onAddStockTransaction = {
                                            showStockSearchSheet = true
                                        },
                                        onOpenStockDetail = { symbol, portfolioId ->
                                            selectedStockSymbol = symbol
                                            selectedStockDetailPortfolioId = portfolioId
                                        },
                                        onRefreshStockQuotes = { forceFullHistory ->
                                            viewModel.refreshAllStockQuotes(
                                                forceRefresh = true,
                                                range = if (forceFullHistory) "max" else "1y",
                                            ) { count ->
                                                if (!forceFullHistory) {
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar(
                                                            if (count > 0) "$count hissenin fiyatı güncellendi."
                                                            else "Güncel fiyatlar alınamadı veya portföy boş."
                                                        )
                                                    }
                                                }
                                            }
                                        },
                                    )

                                    VadeTab.SCHEDULE -> ScheduleScreen(
                                        uiState = uiState,
                                        onShiftMonth = viewModel::shiftScheduleMonth,
                                        onSetMonth = viewModel::setScheduleMonth,
                                        onSelectFilter = viewModel::selectScheduleFilter,
                                        onToggleSelectedDay = viewModel::toggleScheduleSelectedDay,
                                        onToggleInstallmentPaid = { id, markPaid ->
                                            viewModel.toggleInstallmentPaid(id, markPaid) { outcome ->
                                                if (outcome.transition == ArchiveTransition.AUTO_ARCHIVED) {
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar(
                                                            "\"${outcome.debtTitle}\" tamamlandı ve Kredi Arşivi'ne taşındı!"
                                                        )
                                                    }
                                                } else if (outcome.transition == ArchiveTransition.AUTO_RESTORED) {
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar(
                                                            "\"${outcome.debtTitle}\" tekrar aktif borçlara alındı."
                                                        )
                                                    }
                                                }
                                            }
                                        },
                                        onEnterStatementAmount = { item ->
                                            pendingStatementInstallmentId = item.installment.id
                                        },
                                        onOpenDebtDetail = { debtId -> selectedDebtId = debtId },
                                    )

                                    VadeTab.GOALS -> GoalsSimulatorScreen(
                                        uiState = uiState,
                                        onSetExtraPayment = viewModel::setSimulatorExtraPayment,
                                        onSetStrategy = viewModel::setSimulatorStrategy,
                                        onAddGoal = {
                                            editingGoalId = null
                                            showAddGoalSheet = true
                                        },
                                        onEditGoal = { goal ->
                                            editingGoalId = goal.id
                                            showAddGoalSheet = true
                                        },
                                        onContributeGoal = { goal, delta ->
                                            viewModel.addContributionToGoal(goal, delta)
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    "\"${goal.title}\" hedefine birikim eklendi."
                                                )
                                            }
                                        },
                                        onAddAnnualExpense = {
                                            editingAnnualExpenseId = null
                                            showAddAnnualSheet = true
                                        },
                                        onEditAnnualExpense = { expense ->
                                            editingAnnualExpenseId = expense.id
                                            showAddAnnualSheet = true
                                        },
                                        onMarkAnnualExpensePaid = { expense ->
                                            viewModel.markAnnualExpensePaid(expense) { prevDue, nextDue ->
                                                scope.launch {
                                                    val res = snackbarHostState.showSnackbar(
                                                        message = "\"${expense.title}\" ödendi! Sonraki vade: ${DateUtils.formatDateShort(nextDue)}",
                                                        actionLabel = "Geri Al",
                                                        duration = SnackbarDuration.Long,
                                                    )
                                                    if (res == SnackbarResult.ActionPerformed) {
                                                        viewModel.restoreAnnualExpenseDueDate(expense.id, prevDue)
                                                    }
                                                }
                                            }
                                        },
                                        onCopyVaultItem = copyVaultItem,
                                        onLinkVaultToAnnualExpense = { expense ->
                                            editingVaultItemId = null
                                            vaultInitialCategoryName = VaultCategory.INSURANCE_POLICY.name
                                            vaultPrelinkDebtId = null
                                            vaultPrelinkAnnualId = expense.id
                                            showAddVaultSheet = true
                                        },
                                    )

                                    VadeTab.REPORTS -> ReportsScreen(
                                        uiState = uiState,
                                        onShiftReportMonth = viewModel::shiftReportMonth,
                                        onSelectReportMonth = viewModel::setReportMonth,
                                        onShareReport = { report ->
                                            val summary = viewModel.buildShareableMonthlySummary(report)
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_SUBJECT, "VadePlan Aylık Özet Raporu")
                                                putExtra(Intent.EXTRA_TEXT, summary)
                                            }
                                            bypassNextLockOnce.set(true)
                                            context.startActivity(
                                                Intent.createChooser(shareIntent, "Aylık Özet Raporunu Paylaş")
                                            )
                                        },
                                        onOpenDebtDetail = { debtId -> selectedDebtId = debtId },
                                        onOpenIncomes = {
                                            financeSegment = FinanceSegment.INCOMES
                                            currentTab = VadeTab.DEBTS
                                        },
                                        onSelectAiFocus = viewModel::selectAiFocus,
                                        onSelectGeminiModel = { model ->
                                            viewModel.saveGeminiModel(model)
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Varsayılan Gemini modeli: $model")
                                            }
                                        },
                                        onSaveGeminiUserProfile = { note, riskProfile ->
                                            viewModel.saveGeminiUserProfile(note, riskProfile)
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Kişisel finansal profil kaydedildi.")
                                            }
                                        },
                                        onGenerateAiAnalysis = { viewModel.generateAiFinancialAnalysis() },
                                        onDeleteAiAnalysis = { entryId ->
                                            viewModel.deleteAiAnalysisHistory(entryId)
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Analiz geçmişten silindi.")
                                            }
                                        },
                                        onOpenAiSettings = {
                                            hasNotificationPermission =
                                                ReminderNotificationHelper.hasNotificationPermission(context)
                                            settingsInitialSection = SettingsSection.AI_BACKUP
                                            showSettingsHub = true
                                        },
                                        onOpenGeminiGuide = {
                                            showGeminiGuideDialog = true
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isAppInBackground && shouldSecureScreen) {
            RecentsPrivacyCurtain()
        }
        } // end root Box

        if (showAddDebtSheet) {
            AddDebtSheet(
                initialCategory = addSheetInitialCategory,
                defaultReminderDays = uiState.reminderSettings.defaultDaysBefore,
                kkdfDefaultMode = uiState.personalization.kkdfDefaultMode,
                customTags = uiState.personalization.customTags,
                favoriteInstitutions = uiState.personalization.favoriteInstitutions,
                onDismiss = { showAddDebtSheet = false },
                onSave = { title, institution, category, planType, amount, mode, count, firstDue, remDays, tags, notes, renewalCat, renewalDate, renewalWarnDays, principal, monthlyRate, includeTax, origTerm, priorPaid, ccStatementMode, isAutoPay ->
                    viewModel.addDebt(
                        title = title,
                        institution = institution,
                        category = category,
                        planType = planType,
                        amountValue = amount,
                        amountInputMode = mode,
                        installmentCount = count,
                        firstDueDateEpochDay = firstDue,
                        reminderDaysBefore = remDays,
                        tags = tags,
                        notes = notes,
                        renewalCategory = renewalCat,
                        renewalDateEpochDay = renewalDate,
                        renewalWarningDaysBefore = renewalWarnDays,
                        principalAmount = principal,
                        monthlyInterestRate = monthlyRate,
                        includeKkdfBsmv = includeTax,
                        originalTermMonths = origTerm,
                        priorPaidInstallments = priorPaid,
                        creditCardStatementMode = ccStatementMode,
                        isAutoPay = isAutoPay,
                    ) {
                        showAddDebtSheet = false
                        scope.launch {
                            snackbarHostState.showSnackbar("\"$title\" ödeme planı oluşturuldu.")
                        }
                    }
                },
            )
        }

        pendingStatementTarget?.let { target ->
            EnterStatementAmountDialog(
                item = target,
                onDismiss = { pendingStatementInstallmentId = null },
                onSave = { amt, dueDate, markPaid ->
                    viewModel.updateInstallment(target.installment.id, amt, dueDate, markPaid) { outcome ->
                        scope.launch {
                            val msg = when (outcome.transition) {
                                ArchiveTransition.AUTO_ARCHIVED ->
                                    "\"${outcome.debtTitle}\" tamamlandı ve Kredi Arşivi'ne taşındı!"
                                ArchiveTransition.AUTO_RESTORED ->
                                    "\"${outcome.debtTitle}\" tekrar aktif borçlara alındı."
                                ArchiveTransition.NONE ->
                                    if (markPaid) "${target.debt.title} ekstresi (${DateUtils.formatCurrency(amt)}) ödendi işaretlendi!"
                                    else "${target.debt.title} ekstre tutarı kaydedildi: ${DateUtils.formatCurrency(amt)}"
                            }
                            snackbarHostState.showSnackbar(msg)
                        }
                    }
                    pendingStatementInstallmentId = null
                },
            )
        }

        if (showAddIncomeSheet) {
            AddIncomeSheet(
                initialCategory = addIncomeInitialCategory,
                editingIncome = editingIncome,
                exchangeRateState = uiState.exchangeRateState,
                onDismiss = {
                    showAddIncomeSheet = false
                    editingIncomeId = null
                },
                onSave = { title, source, category, frequency, amount, dateEpochDay, notes ->
                    val existing = editingIncome
                    if (existing == null) {
                        viewModel.addIncome(
                            title = title,
                            source = source,
                            category = category,
                            frequency = frequency,
                            amount = amount,
                            dateEpochDay = dateEpochDay,
                            notes = notes,
                        ) {
                            showAddIncomeSheet = false
                            scope.launch {
                                snackbarHostState.showSnackbar("\"$title\" geliri eklendi.")
                            }
                        }
                    } else {
                        viewModel.updateIncome(
                            existing = existing,
                            title = title,
                            source = source,
                            category = category,
                            frequency = frequency,
                            amount = amount,
                            dateEpochDay = dateEpochDay,
                            notes = notes,
                        ) {
                            showAddIncomeSheet = false
                            editingIncomeId = null
                            scope.launch {
                                snackbarHostState.showSnackbar("\"$title\" güncellendi.")
                            }
                        }
                    }
                },
                onDelete = { incomeId ->
                    viewModel.deleteIncome(incomeId)
                    showAddIncomeSheet = false
                    editingIncomeId = null
                    scope.launch {
                        snackbarHostState.showSnackbar("Gelir kaydı silindi.")
                    }
                },
            )
        }

        if (showAddGoalSheet) {
            AddSavingsGoalSheet(
                editingGoal = editingGoal,
                onDismiss = {
                    showAddGoalSheet = false
                    editingGoalId = null
                },
                onSave = { title, currency, targetAmount, currentAmount, targetDate, notes ->
                    val existing = editingGoal
                    if (existing == null) {
                        viewModel.addSavingsGoal(
                            title = title,
                            currency = currency,
                            targetAmount = targetAmount,
                            currentAmount = currentAmount,
                            targetDateEpochDay = targetDate,
                            notes = notes,
                        ) {
                            showAddGoalSheet = false
                            scope.launch {
                                snackbarHostState.showSnackbar("\"$title\" birikim hedefi oluşturuldu.")
                            }
                        }
                    } else {
                        viewModel.updateSavingsGoal(
                            existing = existing,
                            title = title,
                            currency = currency,
                            targetAmount = targetAmount,
                            currentAmount = currentAmount,
                            targetDateEpochDay = targetDate,
                            notes = notes,
                        ) {
                            showAddGoalSheet = false
                            editingGoalId = null
                            scope.launch {
                                snackbarHostState.showSnackbar("\"$title\" hedefi güncellendi.")
                            }
                        }
                    }
                },
                onDelete = { goalId ->
                    viewModel.deleteSavingsGoal(goalId)
                    showAddGoalSheet = false
                    editingGoalId = null
                    scope.launch {
                        snackbarHostState.showSnackbar("Birikim hedefi silindi.")
                    }
                },
            )
        }

        if (showAddLedgerSheet) {
            AddPersonalLedgerSheet(
                initialDirection = addLedgerInitialDirection,
                editingEntry = editingLedger,
                exchangeRateState = uiState.exchangeRateState,
                onDismiss = {
                    showAddLedgerSheet = false
                    editingLedgerId = null
                },
                onSave = { personName, direction, currency, amount, dueDate, notes ->
                    val existing = editingLedger
                    if (existing == null) {
                        viewModel.addPersonalLedger(
                            personName = personName,
                            direction = direction,
                            currency = currency,
                            amount = amount,
                            dueDateEpochDay = dueDate,
                            notes = notes,
                        ) {
                            showAddLedgerSheet = false
                            scope.launch {
                                snackbarHostState.showSnackbar("\"$personName\" kaydı eklendi.")
                            }
                        }
                    } else {
                        viewModel.updatePersonalLedger(
                            existing = existing,
                            personName = personName,
                            direction = direction,
                            currency = currency,
                            amount = amount,
                            dueDateEpochDay = dueDate,
                            notes = notes,
                        ) {
                            showAddLedgerSheet = false
                            editingLedgerId = null
                            scope.launch {
                                snackbarHostState.showSnackbar("\"$personName\" kaydı güncellendi.")
                            }
                        }
                    }
                },
                onDelete = { entryId ->
                    viewModel.deletePersonalLedger(entryId)
                    showAddLedgerSheet = false
                    editingLedgerId = null
                    scope.launch {
                        snackbarHostState.showSnackbar("Kişisel kayıt silindi.")
                    }
                },
            )
        }

        if (showAddAnnualSheet) {
            AddAnnualExpenseSheet(
                editingExpense = editingAnnualExpense,
                onDismiss = {
                    showAddAnnualSheet = false
                    editingAnnualExpenseId = null
                },
                onSave = { title, category, recurrence, amount, nextDue, warnDays, tags, notes ->
                    val existing = editingAnnualExpense
                    if (existing == null) {
                        viewModel.addAnnualExpense(
                            title = title,
                            category = category,
                            recurrence = recurrence,
                            amount = amount,
                            nextDueDateEpochDay = nextDue,
                            warningDaysBefore = warnDays,
                            tags = tags,
                            notes = notes,
                        ) {
                            showAddAnnualSheet = false
                            scope.launch {
                                snackbarHostState.showSnackbar("\"$title\" yıllık gideri eklendi.")
                            }
                        }
                    } else {
                        viewModel.updateAnnualExpense(
                            existing = existing,
                            title = title,
                            category = category,
                            recurrence = recurrence,
                            amount = amount,
                            nextDueDateEpochDay = nextDue,
                            warningDaysBefore = warnDays,
                            tags = tags,
                            notes = notes,
                        ) {
                            showAddAnnualSheet = false
                            editingAnnualExpenseId = null
                            scope.launch {
                                snackbarHostState.showSnackbar("\"$title\" güncellendi.")
                            }
                        }
                    }
                },
                onDelete = { expenseId ->
                    viewModel.deleteAnnualExpense(expenseId)
                    showAddAnnualSheet = false
                    editingAnnualExpenseId = null
                    scope.launch {
                        snackbarHostState.showSnackbar("Yıllık gider silindi.")
                    }
                },
            )
        }

        if (showEncryptedExportDialog) {
            EncryptedExportPasswordDialog(
                onDismiss = { showEncryptedExportDialog = false },
                onConfirmPassword = { chars ->
                    showEncryptedExportDialog = false
                    pendingExportPasswordRef.getAndSet(chars)?.let { old -> Arrays.fill(old, '\u0000') }
                    val today = DateUtils.toDateParts(DateUtils.todayEpochDay())
                    val stamp = "%04d%02d%02d".format(today.year, today.month, today.day)
                    bypassNextLockOnce.set(true)
                    exportEncryptedLauncher.launch("vadeplan_sifreli_yedek_$stamp.vpbackup")
                },
            )
        }

        pendingEncryptedRawImport?.let { rawEncrypted ->
            EncryptedImportPasswordDialog(
                isDecrypting = isDecryptingImport,
                errorMessage = decryptImportError,
                onDismiss = {
                    if (!isDecryptingImport) {
                        pendingEncryptedRawImport = null
                        decryptImportError = null
                    }
                },
                onSubmitPassword = { chars ->
                    isDecryptingImport = true
                    decryptImportError = null
                    scope.launch {
                        val res = viewModel.decryptAndParseBackup(rawEncrypted, chars)
                        isDecryptingImport = false
                        res.fold(
                            onSuccess = { parsed ->
                                pendingEncryptedRawImport = null
                                decryptImportError = null
                                pendingRestorePayload = parsed to true
                            },
                            onFailure = { err ->
                                decryptImportError = err.message ?: "Parola hatalı veya dosya bozuk."
                            },
                        )
                    }
                },
            )
        }

        pendingRestorePayload?.let { (payload, isEncryptedSource) ->
            BackupRestoreConfirmDialog(
                payload = payload,
                isEncryptedSource = isEncryptedSource,
                onDismiss = { pendingRestorePayload = null },
                onConfirmRestore = { applyPersonalization ->
                    pendingRestorePayload = null
                    scope.launch {
                        viewModel.applyBackupPayload(payload, applyPersonalization).fold(
                            onSuccess = { count ->
                                val suffix = if (applyPersonalization && payload.personalization != null) {
                                    " ve kişiselleştirme uygulandı"
                                } else ""
                                snackbarHostState.showSnackbar("Yedek geri yüklendi ($count kayıt$suffix).")
                            },
                            onFailure = { err ->
                                snackbarHostState.showSnackbar(err.message ?: "Geri yükleme başarısız.")
                            },
                        )
                    }
                },
            )
        }

        if (showPanicWipeDialog) {
            PanicWipeConfirmDialog(
                onDismiss = { showPanicWipeDialog = false },
                onConfirmWipe = {
                    showPanicWipeDialog = false
                    val executeWipe: () -> Unit = {
                        viewModel.panicWipeAllData {
                            showSettingsHub = false
                            showVaultHub = false
                            selectedStockSymbol = null
                            selectedStockDetailPortfolioId = null
                            assetsSubTab = AssetsSubTab.METALS_FX
                            settingsInitialSection = null
                            selectedDebtId = null
                            currentTab = VadeTab.HOME
                            financeSegment = FinanceSegment.DEBTS
                            isUnlocked = false
                            scope.launch {
                                snackbarHostState.showSnackbar("Tüm yerel veriler, anahtarlar ve önbellek kalıcı olarak silindi.")
                            }
                        }
                    }
                    if (biometricAvailable) {
                        bypassNextLockOnce.set(true)
                        BiometricAuthHelper.authenticate(
                            activity = activity,
                            title = "Panik Silmeyi Onayla",
                            subtitle = "Tüm verileri kalıcı olarak silmek için kimliğinizi doğrulayın",
                            onSuccess = executeWipe,
                            onError = { msg ->
                                scope.launch {
                                    snackbarHostState.showSnackbar("Doğrulama iptal edildi: $msg")
                                }
                            },
                        )
                    } else {
                        executeWipe()
                    }
                },
            )
        }

        if (showAddAssetSheet) {
            AddSavingsAssetSheet(
                editingAsset = editingAsset,
                initialAssetType = addAssetInitialType,
                fx = uiState.exchangeRateState,
                onDismiss = {
                    showAddAssetSheet = false
                    editingAssetId = null
                },
                onSave = { asset ->
                    val existing = editingAsset
                    if (existing == null || asset.id == 0L) {
                        viewModel.addSavingsAsset(
                            title = asset.title,
                            assetType = asset.assetType,
                            quantity = asset.quantity,
                            purchaseUnitPriceTry = asset.purchaseUnitPriceTry,
                            customUnitPriceTry = asset.customUnitPriceTry,
                            locationOrCustody = asset.locationOrCustody,
                            notes = asset.notes,
                        ) {
                            showAddAssetSheet = false
                            editingAssetId = null
                            scope.launch {
                                snackbarHostState.showSnackbar("\"${asset.title}\" portföye eklendi.")
                            }
                        }
                    } else {
                        viewModel.updateSavingsAsset(
                            existing = existing,
                            title = asset.title,
                            assetType = asset.assetType,
                            quantity = asset.quantity,
                            purchaseUnitPriceTry = asset.purchaseUnitPriceTry,
                            customUnitPriceTry = asset.customUnitPriceTry,
                            locationOrCustody = asset.locationOrCustody,
                            notes = asset.notes,
                        ) {
                            showAddAssetSheet = false
                            editingAssetId = null
                            scope.launch {
                                snackbarHostState.showSnackbar("\"${asset.title}\" güncellendi.")
                            }
                        }
                    }
                },
                onDelete = { assetId ->
                    viewModel.deleteSavingsAsset(assetId)
                    showAddAssetSheet = false
                    editingAssetId = null
                    scope.launch {
                        snackbarHostState.showSnackbar("Varlık kaydı silindi.")
                    }
                },
            )
        }

        editingDebtTarget?.let { target ->
            EditDebtSheet(
                debtWithInstallments = target,
                customTags = uiState.personalization.customTags,
                favoriteInstitutions = uiState.personalization.favoriteInstitutions,
                onDismiss = { editingDebtId = null },
                onSave = { debtId, editRequest ->
                    viewModel.updateDebtWithSchedule(debtId, editRequest) {
                        editingDebtId = null
                        scope.launch {
                            snackbarHostState.showSnackbar("\"${editRequest.title}\" güncellendi.")
                        }
                    }
                },
            )
        }

        if (showGeminiGuideDialog) {
            GeminiSetupGuideDialog(
                onDismiss = { showGeminiGuideDialog = false },
                onOpenKeySettings = {
                    hasNotificationPermission =
                        ReminderNotificationHelper.hasNotificationPermission(context)
                    settingsInitialSection = SettingsSection.AI_BACKUP
                    showSettingsHub = true
                },
            )
        }

        if (showPaydayDialog) {
            PaydayPickerDialog(
                currentPayday = uiState.paydayBuffer.paydayOfMonth,
                hasCustomOverride = uiState.extendedPreferences.customPaydayOfMonth != null,
                onDismiss = { showPaydayDialog = false },
                onSave = { selectedDay ->
                    viewModel.setCustomPaydayOfMonth(selectedDay)
                    showPaydayDialog = false
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            if (selectedDay == null) "Maaş günü gelir kaydından otomatik alınacak."
                            else "Maaş günü ayın $selectedDay. günü olarak kaydedildi."
                        )
                    }
                },
            )
        }

        if (showAddVaultSheet) {
            val initialCat = VaultCategory.entries.firstOrNull { it.name == vaultInitialCategoryName }
                ?: VaultCategory.IBAN_BANK
            AddEditVaultItemSheet(
                existingEntity = editingVaultItem,
                initialCategory = initialCat,
                initialLinkedDebtId = vaultPrelinkDebtId,
                initialLinkedAnnualExpenseId = vaultPrelinkAnnualId,
                debts = uiState.activeDebts,
                annualExpenses = uiState.annualExpenses,
                favoriteInstitutions = uiState.personalization.favoriteInstitutions,
                onDecryptExisting = viewModel::decryptVaultItem,
                onDismiss = {
                    showAddVaultSheet = false
                    editingVaultItemId = null
                    vaultPrelinkDebtId = null
                    vaultPrelinkAnnualId = null
                },
                onSave = { title, category, institution, primaryValue, secondaryValue, notes, linkedDebtId, linkedAnnualExpenseId, isFavorite ->
                    val existing = editingVaultItem
                    if (existing == null) {
                        viewModel.addVaultItem(
                            title = title,
                            category = category,
                            institution = institution,
                            primaryValue = primaryValue,
                            secondaryValue = secondaryValue,
                            notes = notes,
                            linkedDebtId = linkedDebtId,
                            linkedAnnualExpenseId = linkedAnnualExpenseId,
                            isFavorite = isFavorite,
                        ) {
                            showAddVaultSheet = false
                            vaultPrelinkDebtId = null
                            vaultPrelinkAnnualId = null
                            scope.launch {
                                snackbarHostState.showSnackbar("\"$title\" şifrelenerek kasaya eklendi.")
                            }
                        }
                    } else {
                        viewModel.updateVaultItem(
                            existing = existing,
                            title = title,
                            category = category,
                            institution = institution,
                            primaryValue = primaryValue,
                            secondaryValue = secondaryValue,
                            notes = notes,
                            linkedDebtId = linkedDebtId,
                            linkedAnnualExpenseId = linkedAnnualExpenseId,
                            isFavorite = isFavorite,
                        ) {
                            showAddVaultSheet = false
                            editingVaultItemId = null
                            vaultPrelinkDebtId = null
                            vaultPrelinkAnnualId = null
                            scope.launch {
                                snackbarHostState.showSnackbar("\"$title\" güncellendi.")
                            }
                        }
                    }
                },
                onDelete = { id ->
                    viewModel.deleteVaultItem(id) {
                        showAddVaultSheet = false
                        editingVaultItemId = null
                        scope.launch {
                            snackbarHostState.showSnackbar("Kasa kaydı silindi.")
                        }
                    }
                },
            )
        }

        if (showAddEditPortfolioSheet) {
            AddEditStockPortfolioSheet(
                existing = editingPortfolio,
                onDismiss = {
                    showAddEditPortfolioSheet = false
                    editingPortfolioId = null
                },
                onSave = { name, colorKey, description ->
                    val existing = editingPortfolio
                    if (existing == null) {
                        viewModel.addStockPortfolio(name, colorKey, description) {
                            showAddEditPortfolioSheet = false
                            scope.launch {
                                snackbarHostState.showSnackbar("\"$name\" portföyü oluşturuldu.")
                            }
                        }
                    } else {
                        viewModel.updateStockPortfolio(existing, name, colorKey, description) {
                            showAddEditPortfolioSheet = false
                            editingPortfolioId = null
                            scope.launch {
                                snackbarHostState.showSnackbar("\"$name\" portföyü güncellendi.")
                            }
                        }
                    }
                },
                onDelete = { portfolioId ->
                    viewModel.deleteStockPortfolio(portfolioId) {
                        showAddEditPortfolioSheet = false
                        editingPortfolioId = null
                        if (selectedStockDetailPortfolioId == portfolioId) {
                            selectedStockSymbol = null
                            selectedStockDetailPortfolioId = null
                        }
                        scope.launch {
                            snackbarHostState.showSnackbar("Portföy silindi.")
                        }
                    }
                },
            )
        }

        if (showStockSearchSheet) {
            StockSymbolSearchSheet(
                onSearchRemote = viewModel::searchStockSymbols,
                onSelectStock = { selected ->
                    showStockSearchSheet = false
                    val openTxSheet: () -> Unit = {
                        editingStockTxId = null
                        pendingStockTxInitialTypeName = StockTransactionType.BUY.name
                        pendingStockTargetSymbol = selected.symbol
                        pendingStockTargetDisplay = selected.displayCode
                        pendingStockTargetName = selected.companyName
                        pendingStockTargetMarketName = selected.market.name
                        pendingStockTargetCurrencyName = selected.currency.name
                        showAddEditStockTxSheet = true
                    }
                    if (uiState.stockPortfolios.isEmpty()) {
                        viewModel.addStockPortfolio(
                            name = "Ana Hisse Portföyüm",
                            colorKey = PortfolioColor.TEAL.key,
                            description = "",
                            selectAfterCreate = true,
                        ) {
                            openTxSheet()
                        }
                    } else {
                        openTxSheet()
                    }
                },
                onDismiss = { showStockSearchSheet = false },
            )
        }

        if (showAddEditStockTxSheet && pendingStockTargetSymbol != null) {
            val targetSym = pendingStockTargetSymbol!!
            val targetStock = StockSearchResult(
                symbol = targetSym,
                displayCode = pendingStockTargetDisplay.ifBlank { targetSym.substringBefore(".") },
                companyName = pendingStockTargetName.ifBlank { pendingStockTargetDisplay },
                market = StockMarket.fromNameSafe(pendingStockTargetMarketName),
                currency = StockCurrency.fromNameSafe(pendingStockTargetCurrencyName),
            )
            val initType = StockTransactionType.fromNameSafe(pendingStockTxInitialTypeName)
            val preferredPortfolioId = editingStockTx?.portfolioId
                ?: selectedStockDetailPortfolioId
                ?: uiState.selectedStockPortfolioId
                ?: uiState.stockPortfolios.firstOrNull()?.id
            val availableSharesForSymbol = remember(targetSym, preferredPortfolioId, uiState.stockTransactions) {
                val scoped = uiState.stockTransactions.filter { tx ->
                    tx.symbol.equals(targetSym, ignoreCase = true) &&
                        (preferredPortfolioId == null || tx.portfolioId == preferredPortfolioId)
                }
                if (scoped.isEmpty()) 0.0
                else StockPortfolioCalculator.calculateHolding(targetSym, scoped, null, uiState.exchangeRateState).currentShares
            }
            val suggestedPrice = uiState.stockQuotesBySymbol[targetSym.uppercase()]?.regularMarketPrice ?: 0.0

            AddEditStockTransactionSheet(
                existingTx = editingStockTx,
                targetStock = targetStock,
                portfolios = uiState.stockPortfolios,
                initialPortfolioId = preferredPortfolioId,
                initialType = initType,
                maxAvailableShares = availableSharesForSymbol,
                suggestedUnitPrice = suggestedPrice,
                onDismiss = {
                    showAddEditStockTxSheet = false
                    editingStockTxId = null
                },
                onSave = { portfolioId, type, qty, price, fee, splitMult, divTotal, divPerShare, dateEpoch, notes, dripPrice ->
                    val existing = editingStockTx
                    if (existing == null) {
                        viewModel.addStockTransaction(
                            portfolioId = portfolioId,
                            symbol = targetStock.symbol,
                            displayCode = targetStock.displayCode,
                            companyName = targetStock.companyName,
                            market = targetStock.market,
                            currency = targetStock.currency,
                            type = type,
                            quantity = qty,
                            unitPrice = price,
                            commission = fee,
                            splitMultiplier = splitMult,
                            dividendTotalNet = divTotal,
                            dividendPerShare = divPerShare,
                            transactionDateEpochDay = dateEpoch,
                            notes = notes,
                        ) {
                            // Optional DRIP auto-reinvestment BUY transaction
                            if (type == StockTransactionType.DIVIDEND && dripPrice != null && dripPrice > 0.0) {
                                val effectiveDiv = if (divTotal > 0.0) divTotal else divPerShare * availableSharesForSymbol
                                val dripQty = if (effectiveDiv > 0.0) effectiveDiv / dripPrice else 0.0
                                if (dripQty > 1e-6) {
                                    viewModel.addStockTransaction(
                                        portfolioId = portfolioId,
                                        symbol = targetStock.symbol,
                                        displayCode = targetStock.displayCode,
                                        companyName = targetStock.companyName,
                                        market = targetStock.market,
                                        currency = targetStock.currency,
                                        type = StockTransactionType.BUY,
                                        quantity = dripQty,
                                        unitPrice = dripPrice,
                                        commission = 0.0,
                                        transactionDateEpochDay = dateEpoch,
                                        notes = "Temettü yeniden yatırımı (DRIP)",
                                    )
                                }
                            }
                            showAddEditStockTxSheet = false
                            scope.launch {
                                snackbarHostState.showSnackbar("${targetStock.displayCode} ${type.titleTr.lowercase()} işlemi kaydedildi.")
                            }
                        }
                    } else {
                        viewModel.updateStockTransaction(
                            existing = existing,
                            type = type,
                            quantity = qty,
                            unitPrice = price,
                            commission = fee,
                            splitMultiplier = splitMult,
                            dividendTotalNet = divTotal,
                            dividendPerShare = divPerShare,
                            transactionDateEpochDay = dateEpoch,
                            notes = notes,
                        ) {
                            showAddEditStockTxSheet = false
                            editingStockTxId = null
                            scope.launch {
                                snackbarHostState.showSnackbar("${targetStock.displayCode} işlemi güncellendi.")
                            }
                        }
                    }
                },
                onDelete = { txId ->
                    viewModel.deleteStockTransaction(txId) {
                        showAddEditStockTxSheet = false
                        editingStockTxId = null
                        scope.launch {
                            snackbarHostState.showSnackbar("Hisse işlemi silindi.")
                        }
                    }
                },
            )
        }

        if (showManualStockPriceDialog && selectedStockHolding != null) {
            ManualStockPriceDialog(
                displayCode = selectedStockHolding.displayCode,
                currency = selectedStockHolding.currency,
                currentPrice = selectedStockHolding.currentPrice,
                isCurrentlyManualOverride = selectedStockHolding.isManualOverride,
                onDismiss = { showManualStockPriceDialog = false },
                onSaveManualPrice = { manualPrice ->
                    viewModel.setManualStockPriceOverride(
                        symbol = selectedStockHolding.symbol,
                        displayCode = selectedStockHolding.displayCode,
                        companyName = selectedStockHolding.companyName,
                        market = selectedStockHolding.market,
                        currency = selectedStockHolding.currency,
                        manualPrice = manualPrice,
                    ) {
                        showManualStockPriceDialog = false
                        scope.launch {
                            snackbarHostState.showSnackbar("${selectedStockHolding.displayCode} manuel fiyatı kaydedildi.")
                        }
                    }
                },
                onClearManualOverride = {
                    viewModel.clearManualStockPriceOverride(selectedStockHolding.symbol) { ok ->
                        showManualStockPriceDialog = false
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (ok) "${selectedStockHolding.displayCode} canlı fiyata döndürüldü."
                                else "Manuel fiyat kaldırıldı, canlı fiyat bekleniyor."
                            )
                        }
                    }
                },
            )
        }
    }
}

private fun copySensitiveToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    val clip = ClipData.newPlainText(label, text).apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
    }
    clipboard.setPrimaryClip(clip)
}

private fun readBoundedUtf8Text(
    context: Context,
    uri: Uri,
    maxBytes: Long,
): String {
    context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
        if (afd.length > maxBytes) {
            error("Yedek dosyası çok büyük (en fazla 10 MB desteklenir).")
        }
    }
    val input = context.contentResolver.openInputStream(uri)
        ?: error("Yedek dosyası okunamadı.")
    input.use { stream ->
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = stream.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                error("Yedek dosyası çok büyük (en fazla 10 MB desteklenir).")
            }
            out.write(buf, 0, read)
        }
        return out.toString(Charsets.UTF_8.name())
    }
}

@Composable
private fun LoadingProtectionOverlay() {
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("loading_protection_screen"),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "Güvenli yükleme",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp),
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(14.dp))
            CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                strokeWidth = 3.dp,
            )
        }
    }
}

@Composable
private fun RecentsPrivacyCurtain() {
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("recents_privacy_curtain"),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Security,
                    contentDescription = "Gizlilik kalkanı",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(38.dp),
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Finansal verileriniz gizlilik kalkanı ile korunuyor.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun BiometricLockOverlay(
    errorMessage: String?,
    cooldownSeconds: Int,
    onAuthenticate: () -> Unit,
) {
    LaunchedEffect(Unit) {
        if (cooldownSeconds == 0) {
            onAuthenticate()
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("biometric_lock_screen"),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "Uygulama kilitli",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp),
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Finansal verileriniz donanım kripto kilidi ile korunuyor. Devam etmek için parmak izi, yüz tanıma veya cihaz şifrenizle doğrulayın.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 320.dp),
            )

            if (!errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            Button(
                onClick = onAuthenticate,
                enabled = cooldownSeconds <= 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 280.dp)
                    .height(52.dp)
                    .testTag("biometric_unlock_btn"),
                shape = MaterialTheme.shapes.medium,
            ) {
                Icon(
                    imageVector = Icons.Filled.Fingerprint,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (cooldownSeconds > 0) "Bekleyin (${cooldownSeconds} sn)" else "Kilidi Aç",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaydayPickerDialog(
    currentPayday: Int,
    hasCustomOverride: Boolean,
    onDismiss: () -> Unit,
    onSave: (Int?) -> Unit,
) {
    var dayInputText by rememberSaveable {
        mutableStateOf(currentPayday.coerceIn(1, 31).toString())
    }
    val parsedDay = dayInputText.toIntOrNull()?.takeIf { it in 1..31 }
    val isInputError = dayInputText.isNotEmpty() && parsedDay == null
    val popularDays = listOf(1, 5, 10, 15, 20, 25, 28, 30)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Maaş Günü Ayarı") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Maaş gününüze kadar elde tutmanız gereken nakit tamponu bu güne göre hesaplanır.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    popularDays.forEach { day ->
                        FilterChip(
                            selected = parsedDay == day,
                            onClick = { dayInputText = day.toString() },
                            label = { Text("Ayın $day'i") },
                            modifier = Modifier.testTag("payday_chip_$day"),
                        )
                    }
                }
                OutlinedTextField(
                    value = dayInputText,
                    onValueChange = { raw ->
                        dayInputText = raw.filter { it.isDigit() }.take(2)
                    },
                    label = { Text("Özel Gün (1 - 31)") },
                    isError = isInputError,
                    supportingText = if (isInputError) {
                        { Text("1 ile 31 arasında bir gün girin") }
                    } else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("payday_custom_input"),
                )
                if (hasCustomOverride) {
                    TextButton(
                        onClick = { onSave(null) },
                        modifier = Modifier.testTag("payday_reset_auto_btn"),
                    ) {
                        Text("Gelir kaydındaki maaş gününü otomatik kullan")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { parsedDay?.let(onSave) },
                enabled = parsedDay != null,
                modifier = Modifier.testTag("payday_dialog_save_btn"),
            ) {
                Text("Kaydet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal")
            }
        },
    )
}

