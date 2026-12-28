package com.example.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.model.PortfolioColor
import com.example.data.model.StockCurrency
import com.example.data.model.StockMarket
import com.example.data.model.StockPortfolioEntity
import com.example.data.model.StockSearchResult
import com.example.data.model.StockTransactionEntity
import com.example.data.model.StockTransactionType
import com.example.data.network.StockCatalog
import com.example.ui.components.LocalMotionPrefs
import com.example.ui.components.StatusPill
import com.example.ui.components.vadePressScale
import com.example.ui.components.vadeTapScale
import kotlinx.coroutines.delay
import java.util.Locale

private fun parseDecimal(raw: String): Double? = DateUtils.parseTurkishDecimal(raw)

private fun parseCurrencyAmount(raw: String): Double? = DateUtils.parseTurkishDouble(raw)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditStockPortfolioSheet(
    existing: StockPortfolioEntity?,
    onDismiss: () -> Unit,
    onSave: (name: String, colorKey: String, description: String) -> Unit,
    onDelete: ((Long) -> Unit)? = null,
) {
    val motionPrefs = LocalMotionPrefs.current
    val haptic = LocalHapticFeedback.current
    var name by remember(existing?.id) { mutableStateOf(existing?.name ?: "") }
    var colorKey by remember(existing?.id) { mutableStateOf(existing?.colorKey ?: PortfolioColor.TEAL.key) }
    var description by remember(existing?.id) { mutableStateOf(existing?.description ?: "") }
    var confirmDelete by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val hasUnsavedChanges = if (existing == null) {
        name.isNotBlank() || description.isNotBlank() || colorKey != PortfolioColor.TEAL.key
    } else {
        name != existing.name || colorKey != existing.colorKey || description != existing.description
    }
    val requestClose: () -> Unit = {
        if (hasUnsavedChanges) showDiscardDialog = true else onDismiss()
    }
    val sheetState = rememberGuardedModalSheetState(
        hasUnsavedChanges = hasUnsavedChanges,
        onRequestConfirmDiscard = { showDiscardDialog = true },
    )

    ModalBottomSheet(
        onDismissRequest = requestClose,
        sheetState = sheetState,
        dragHandle = null,
    ) {
        BackHandler(enabled = hasUnsavedChanges) {
            showDiscardDialog = true
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            SheetDeliberateDragHandle(onRequestDismiss = requestClose)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .preventSheetScrollDismiss()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding()
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
            Text(
                text = if (existing == null) "Yeni Hisse Portföyü" else "Portföyü Düzenle",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Portföy Adı") },
                placeholder = { Text("Örn: Temettü Portföyüm, ABD Büyüme, Çocuk Eğitim") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("stock_portfolio_name_input"),
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Portföy Rengi",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PortfolioColor.entries.forEach { pc ->
                        val selected = pc.key.equals(colorKey, ignoreCase = true)
                        val swatchColor = Color(pc.lightHex)
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .vadePressScale(pressedScale = 0.9f) { colorKey = pc.key }
                                .testTag("portfolio_color_${pc.key.lowercase(Locale.US)}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (selected) 38.dp else 32.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .then(
                                        if (selected) Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        else Modifier
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = pc.labelTr,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Açıklama (İsteğe bağlı)") },
                placeholder = { Text("Strateji veya hedef notu") },
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("stock_portfolio_desc_input"),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (existing != null && onDelete != null) {
                    OutlinedButton(
                        onClick = { confirmDelete = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("stock_portfolio_delete_btn"),
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sil")
                    }
                }
                val saveInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = {
                        if (motionPrefs.hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onSave(name.trim(), colorKey, description.trim())
                    },
                    enabled = name.trim().isNotEmpty(),
                    interactionSource = saveInteraction,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .vadeTapScale(saveInteraction, pressedScale = 0.96f)
                        .testTag("stock_portfolio_save_btn"),
                ) {
                    Text(if (existing == null) "Portföy Oluştur" else "Değişiklikleri Kaydet")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    if (showDiscardDialog) {
        UnsavedChangesConfirmDialog(
            onStay = { showDiscardDialog = false },
            onDiscard = {
                showDiscardDialog = false
                onDismiss()
            },
        )
    }

    if (confirmDelete && existing != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Portföyü Sil") },
            text = {
                Text("\"${existing.name}\" portföyü ve içindeki tüm hisse işlemleri kalıcı olarak silinecek. Emin misiniz?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        onDelete(existing.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Sil")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("İptal") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockSymbolSearchSheet(
    onSearchRemote: suspend (String) -> List<StockSearchResult>,
    onSelectStock: (StockSearchResult) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var remoteResults by remember { mutableStateOf<List<StockSearchResult>>(emptyList()) }
    var isSearchingRemote by remember { mutableStateOf(false) }
    var showManualEntry by remember { mutableStateOf(false) }

    // Manual entry fields
    var manualCode by remember { mutableStateOf("") }
    var manualName by remember { mutableStateOf("") }
    var manualMarket by remember { mutableStateOf(StockMarket.BIST) }
    var manualCurrency by remember { mutableStateOf(StockCurrency.TRY) }

    val localResults = remember(query) { StockCatalog.searchLocal(query, limit = 16) }

    LaunchedEffect(query) {
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            remoteResults = emptyList()
            isSearchingRemote = false
            return@LaunchedEffect
        }
        delay(350L)
        isSearchingRemote = true
        remoteResults = runCatching { onSearchRemote(trimmed) }.getOrDefault(emptyList())
        isSearchingRemote = false
    }

    val mergedResults = remember(localResults, remoteResults) {
        (localResults + remoteResults).distinctBy { it.symbol.uppercase(Locale.US) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            SheetDeliberateDragHandle(onRequestDismiss = onDismiss)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .preventSheetScrollDismiss()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding()
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            Text(
                text = "Hisse / ETF Ara & Seç",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("THYAO, ASELS, AAPL, VOO veya şirket adı...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Ara") },
                trailingIcon = {
                    if (isSearchingRemote) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Temizle")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("stock_symbol_search_input"),
            )

            OutlinedButton(
                onClick = {
                    showManualEntry = !showManualEntry
                    if (showManualEntry && manualCode.isBlank() && query.isNotBlank()) {
                        manualCode = query.trim().uppercase(Locale.US)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("stock_manual_toggle_btn"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (showManualEntry) "Arama Listesine Dön" else "Listede Yoksa Manuel Sembol Ekle")
            }

            if (showManualEntry) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = manualCode,
                            onValueChange = { manualCode = it.uppercase(Locale.US) },
                            label = { Text("Hisse Kodu (Örn: THYAO veya NVDA)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            modifier = Modifier.fillMaxWidth().testTag("stock_manual_code_input"),
                        )
                        OutlinedTextField(
                            value = manualName,
                            onValueChange = { manualName = it },
                            label = { Text("Şirket / ETF Adı (İsteğe bağlı)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StockMarket.entries.forEach { m ->
                                FilterChip(
                                    selected = manualMarket == m,
                                    onClick = {
                                        manualMarket = m
                                        manualCurrency = when (m) {
                                            StockMarket.BIST -> StockCurrency.TRY
                                            StockMarket.US -> StockCurrency.USD
                                            StockMarket.GLOBAL -> StockCurrency.EUR
                                        }
                                    },
                                    label = { Text(m.badgeTr) },
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StockCurrency.entries.forEach { c ->
                                FilterChip(
                                    selected = manualCurrency == c,
                                    onClick = { manualCurrency = c },
                                    label = { Text("${c.code} (${c.symbol})") },
                                )
                            }
                        }
                        Button(
                            onClick = {
                                val raw = manualCode.trim().uppercase(Locale.US)
                                val display = raw.removeSuffix(".IS")
                                val canonical = if (manualMarket == StockMarket.BIST && !raw.endsWith(".IS")) "$display.IS" else raw
                                onSelectStock(
                                    StockSearchResult(
                                        symbol = canonical,
                                        displayCode = display,
                                        companyName = manualName.trim().ifBlank { display },
                                        market = manualMarket,
                                        currency = manualCurrency,
                                        exchangeLabel = manualMarket.badgeTr,
                                    ),
                                )
                            },
                            enabled = manualCode.trim().length >= 1,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("stock_manual_confirm_btn"),
                        ) {
                            Text("Bu Sembolle Devam Et")
                        }
                    }
                }
            } else {
                Text(
                    text = if (query.isBlank()) "Popüler BIST & ABD Hisseleri" else "Arama Sonuçları (${mergedResults.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    mergedResults.take(20).forEach { item ->
                        val rowInteraction = remember { MutableInteractionSource() }
                        Surface(
                            onClick = { onSelectStock(item) },
                            interactionSource = rowInteraction,
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .vadeTapScale(rowInteraction, pressedScale = 0.975f)
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant,
                                    MaterialTheme.shapes.medium,
                                )
                                .testTag("stock_search_item_${item.displayCode}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = item.displayCode,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        StatusPill(
                                            text = item.market.badgeTr,
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                    }
                                    Text(
                                        text = item.companyName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = item.currency.code,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditStockTransactionSheet(
    existingTx: StockTransactionEntity?,
    targetStock: StockSearchResult,
    portfolios: List<StockPortfolioEntity>,
    initialPortfolioId: Long?,
    initialType: StockTransactionType = StockTransactionType.BUY,
    maxAvailableShares: Double = 0.0,
    suggestedUnitPrice: Double = 0.0,
    onDismiss: () -> Unit,
    onSave: (
        portfolioId: Long,
        type: StockTransactionType,
        quantity: Double,
        unitPrice: Double,
        commission: Double,
        splitMultiplier: Double,
        dividendTotalNet: Double,
        dividendPerShare: Double,
        dateEpochDay: Long,
        notes: String,
        dripBuyPrice: Double?,
    ) -> Unit,
    onDelete: ((Long) -> Unit)? = null,
) {
    val isEditing = existingTx != null
    val motionPrefs = LocalMotionPrefs.current
    val haptic = LocalHapticFeedback.current

    val initialPortfolio = remember(existingTx?.id, initialPortfolioId, portfolios) {
        existingTx?.portfolioId
            ?: initialPortfolioId
            ?: portfolios.firstOrNull()?.id
            ?: 0L
    }
    val initialQtyText = remember(existingTx?.id) {
        existingTx?.quantity?.takeIf { it > 0.0 }?.let { formatTrimmedNumber(it) } ?: ""
    }
    val initialUnitPriceText = remember(existingTx?.id) {
        existingTx?.unitPrice?.takeIf { it > 0.0 }?.let { formatTrimmedNumber(it) }
            ?: suggestedUnitPrice.takeIf { it > 0.0 && !isEditing }?.let { formatTrimmedNumber(it) }
            ?: ""
    }
    val initialCommissionText = remember(existingTx?.id) {
        existingTx?.commission?.takeIf { it > 0.0 }?.let { formatTrimmedNumber(it) } ?: ""
    }
    val initialDividendText = remember(existingTx?.id) {
        when {
            existingTx == null -> ""
            existingTx.dividendTotalNet > 0.0 -> formatTrimmedNumber(existingTx.dividendTotalNet)
            existingTx.dividendPerShare > 0.0 -> formatTrimmedNumber(existingTx.dividendPerShare)
            else -> ""
        }
    }
    val initialDateDay = remember(existingTx?.id) {
        existingTx?.transactionDateEpochDay ?: DateUtils.todayEpochDay()
    }
    val initialIsReverseSplit = existingTx?.type == StockTransactionType.SPLIT_BONUS &&
        existingTx.splitMultiplier > 0.0 &&
        existingTx.splitMultiplier < 1.0

    var selectedPortfolioId by remember(existingTx?.id, initialPortfolioId, portfolios) {
        mutableStateOf(initialPortfolio)
    }
    var txType by remember(existingTx?.id, initialType) {
        mutableStateOf(existingTx?.type ?: initialType)
    }
    var quantityText by remember(existingTx?.id) { mutableStateOf(initialQtyText) }
    var unitPriceText by remember(existingTx?.id) { mutableStateOf(initialUnitPriceText) }
    var commissionText by remember(existingTx?.id) { mutableStateOf(initialCommissionText) }

    // Dividend fields
    var dividendIsTotalMode by remember(existingTx?.id) {
        mutableStateOf(existingTx == null || existingTx.dividendTotalNet > 0.0 || existingTx.dividendPerShare <= 0.0)
    }
    var dividendAmountText by remember(existingTx?.id) { mutableStateOf(initialDividendText) }
    var enableDripReinvest by remember(existingTx?.id) { mutableStateOf(false) }
    var dripPriceText by remember(existingTx?.id) {
        mutableStateOf(suggestedUnitPrice.takeIf { it > 0.0 }?.let { formatTrimmedNumber(it) } ?: "")
    }

    // Split / Bonus fields (default to Ratio mode when editing a reverse split < 1.0)
    var splitIsPercentMode by remember(existingTx?.id) { mutableStateOf(!initialIsReverseSplit) }
    val initialSplitPercentText = remember(existingTx?.id) {
        existingTx?.takeIf { it.type == StockTransactionType.SPLIT_BONUS && it.splitMultiplier > 1.0 }
            ?.let { formatTrimmedNumber((it.splitMultiplier - 1.0) * 100.0) }
            ?: ""
    }
    val initialSplitFromText = remember(existingTx?.id) {
        if (initialIsReverseSplit) {
            val inv = 1.0 / existingTx.splitMultiplier
            if (kotlin.math.abs(inv - kotlin.math.round(inv)) < 0.01) {
                kotlin.math.round(inv).toLong().toString()
            } else {
                "1"
            }
        } else {
            "1"
        }
    }
    val initialSplitToText = remember(existingTx?.id) {
        existingTx?.takeIf { it.type == StockTransactionType.SPLIT_BONUS && it.splitMultiplier > 0.0 }
            ?.let { tx ->
                if (initialIsReverseSplit) {
                    val inv = 1.0 / tx.splitMultiplier
                    if (kotlin.math.abs(inv - kotlin.math.round(inv)) < 0.01) "1"
                    else formatTrimmedNumber(tx.splitMultiplier)
                } else {
                    formatTrimmedNumber(tx.splitMultiplier)
                }
            }
            ?: ""
    }
    var splitPercentText by remember(existingTx?.id) { mutableStateOf(initialSplitPercentText) }
    var splitFromText by remember(existingTx?.id) { mutableStateOf(initialSplitFromText) }
    var splitToText by remember(existingTx?.id) { mutableStateOf(initialSplitToText) }

    var dateEpochDay by remember(existingTx?.id) { mutableLongStateOf(initialDateDay) }
    var showDatePicker by remember { mutableStateOf(false) }
    var notes by remember(existingTx?.id) { mutableStateOf(existingTx?.notes ?: "") }
    var confirmDelete by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val hasUnsavedChanges = if (existingTx == null) {
        quantityText.isNotBlank() ||
            (unitPriceText.isNotBlank() && unitPriceText != initialUnitPriceText) ||
            commissionText.isNotBlank() ||
            dividendAmountText.isNotBlank() ||
            splitPercentText.isNotBlank() ||
            splitToText.isNotBlank() ||
            notes.isNotBlank() ||
            enableDripReinvest ||
            dateEpochDay != initialDateDay
    } else {
        selectedPortfolioId != existingTx.portfolioId ||
            txType != existingTx.type ||
            quantityText != initialQtyText ||
            unitPriceText != initialUnitPriceText ||
            commissionText != initialCommissionText ||
            dividendAmountText != initialDividendText ||
            splitPercentText != initialSplitPercentText ||
            splitFromText != initialSplitFromText ||
            splitToText != initialSplitToText ||
            dateEpochDay != initialDateDay ||
            notes != existingTx.notes
    }
    val requestClose: () -> Unit = {
        if (hasUnsavedChanges) showDiscardDialog = true else onDismiss()
    }
    val sheetState = rememberGuardedModalSheetState(
        hasUnsavedChanges = hasUnsavedChanges,
        onRequestConfirmDiscard = { showDiscardDialog = true },
    )

    val parsedQty = parseDecimal(quantityText) ?: 0.0
    val parsedPrice = parseCurrencyAmount(unitPriceText) ?: 0.0
    val parsedFee = (parseCurrencyAmount(commissionText) ?: 0.0).coerceAtLeast(0.0)
    val parsedDiv = if (dividendIsTotalMode) {
        parseCurrencyAmount(dividendAmountText) ?: 0.0
    } else {
        parseDecimal(dividendAmountText) ?: 0.0
    }
    val parsedDripPrice = parseCurrencyAmount(dripPriceText)?.takeIf { it > 0.0 }

    val computedSplitMultiplier: Double = if (splitIsPercentMode) {
        val pct = parseDecimal(splitPercentText) ?: 0.0
        if (pct > 0.0) 1.0 + (pct / 100.0) else 0.0
    } else {
        val from = parseDecimal(splitFromText) ?: 0.0
        val to = parseDecimal(splitToText) ?: 0.0
        if (from > 0.0 && to > 0.0) to / from else 0.0
    }

    val effectiveMaxSellShares = if (isEditing && existingTx.type == StockTransactionType.SELL) {
        maxAvailableShares + existingTx.quantity
    } else {
        maxAvailableShares
    }
    val oversellError = txType == StockTransactionType.SELL &&
        parsedQty > effectiveMaxSellShares + 1e-6

    val canSave = selectedPortfolioId > 0L && when (txType) {
        StockTransactionType.BUY -> parsedQty > 0.0 && parsedPrice > 0.0
        StockTransactionType.SELL -> parsedQty > 0.0 && parsedPrice > 0.0 && !oversellError
        StockTransactionType.DIVIDEND -> parsedDiv > 0.0 && (!enableDripReinvest || parsedDripPrice != null)
        StockTransactionType.SPLIT_BONUS -> computedSplitMultiplier > 0.0 && kotlin.math.abs(computedSplitMultiplier - 1.0) > 1e-6
    }

    ModalBottomSheet(
        onDismissRequest = requestClose,
        sheetState = sheetState,
        dragHandle = null,
    ) {
        BackHandler(enabled = hasUnsavedChanges) {
            showDiscardDialog = true
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            SheetDeliberateDragHandle(onRequestDismiss = requestClose)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .preventSheetScrollDismiss()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding()
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "${targetStock.displayCode} — ${if (isEditing) "İşlemi Düzenle" else "İşlem Ekle"}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                StatusPill(
                    text = "${targetStock.market.badgeTr} · ${targetStock.currency.code}",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }

            // Portfolio Picker (when adding new and multiple portfolios exist)
            if (!isEditing && portfolios.size > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Portföy",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        portfolios.forEach { p ->
                            FilterChip(
                                selected = selectedPortfolioId == p.id,
                                onClick = { selectedPortfolioId = p.id },
                                label = { Text(p.name) },
                            )
                        }
                    }
                }
            }

            // 4 Transaction Type Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StockTransactionType.entries.forEach { type ->
                    FilterChip(
                        selected = txType == type,
                        onClick = { txType = type },
                        label = { Text(type.titleTr) },
                        modifier = Modifier.testTag("tx_type_${type.name.lowercase(Locale.US)}"),
                    )
                }
            }

            when (txType) {
                StockTransactionType.BUY, StockTransactionType.SELL -> {
                    OutlinedTextField(
                        value = quantityText,
                        onValueChange = { quantityText = it },
                        label = { Text("Lot / Adet") },
                        supportingText = if (oversellError) {
                            {
                                Text(
                                    if (effectiveMaxSellShares <= 0.0) {
                                        "Bu hissede satılabilir lot bulunmuyor."
                                    } else {
                                        "Mevcut lot sayısından (${formatTrimmedNumber(effectiveMaxSellShares)}) fazla satılamaz."
                                    }
                                )
                            }
                        } else if (txType == StockTransactionType.SELL && effectiveMaxSellShares > 0.0) {
                            { Text("Mevcut satılabilir lot: ${formatTrimmedNumber(effectiveMaxSellShares)}") }
                        } else null,
                        isError = oversellError,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("stock_tx_quantity_input"),
                    )

                    OutlinedTextField(
                        value = unitPriceText,
                        onValueChange = { unitPriceText = it },
                        label = { Text("Birim Fiyat (${targetStock.currency.symbol})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("stock_tx_price_input"),
                    )

                    OutlinedTextField(
                        value = commissionText,
                        onValueChange = { commissionText = it },
                        label = { Text("Komisyon (${targetStock.currency.symbol}, İsteğe bağlı)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                StockTransactionType.DIVIDEND -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = dividendIsTotalMode,
                            onClick = { dividendIsTotalMode = true },
                            label = { Text("Toplam Net (${targetStock.currency.symbol})") },
                        )
                        FilterChip(
                            selected = !dividendIsTotalMode,
                            onClick = { dividendIsTotalMode = false },
                            label = { Text("Hisse Başı Net") },
                        )
                    }

                    OutlinedTextField(
                        value = dividendAmountText,
                        onValueChange = { dividendAmountText = it },
                        label = {
                            Text(
                                if (dividendIsTotalMode) "Net Toplam Temettü (${targetStock.currency.symbol})"
                                else "Hisse Başı Net Temettü (${targetStock.currency.symbol})"
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("stock_tx_dividend_input"),
                    )

                    if (!isEditing) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { enableDripReinvest = !enableDripReinvest },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = enableDripReinvest,
                                onCheckedChange = { enableDripReinvest = it },
                            )
                            Text(
                                text = "Temettü ile ek alış (DRIP) kaydı oluştur",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        if (enableDripReinvest) {
                            OutlinedTextField(
                                value = dripPriceText,
                                onValueChange = { dripPriceText = it },
                                label = { Text("DRIP Alış Birim Fiyatı (${targetStock.currency.symbol})") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                StockTransactionType.SPLIT_BONUS -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = splitIsPercentMode,
                            onClick = { splitIsPercentMode = true },
                            label = { Text("% Bedelsiz (Örn: 250%)") },
                        )
                        FilterChip(
                            selected = !splitIsPercentMode,
                            onClick = { splitIsPercentMode = false },
                            label = { Text("Oran (X → Y)") },
                        )
                    }

                    if (splitIsPercentMode) {
                        OutlinedTextField(
                            value = splitPercentText,
                            onValueChange = { splitPercentText = it },
                            label = { Text("Bedelsiz Yüzdesi (%)") },
                            placeholder = { Text("Örn: 100 (=2x), 250 (=3.5x)") },
                            supportingText = if (computedSplitMultiplier > 1.0) {
                                { Text("Lot çarpanı: ${formatTrimmedNumber(computedSplitMultiplier)}x") }
                            } else null,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("stock_tx_split_percent_input"),
                        )
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = splitFromText,
                                onValueChange = { splitFromText = it },
                                label = { Text("Eski (X)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = splitToText,
                                onValueChange = { splitToText = it },
                                label = { Text("Yeni (Y)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Date Picker Row
            OutlinedButton(
                onClick = { showDatePicker = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("stock_tx_date_btn"),
            ) {
                Icon(Icons.Filled.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("İşlem Tarihi: ${DateUtils.formatDateShort(dateEpochDay)}")
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Not (İsteğe bağlı)") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (isEditing && onDelete != null) {
                    OutlinedButton(
                        onClick = { confirmDelete = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("stock_tx_delete_btn"),
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sil")
                    }
                }
                val saveInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = {
                        if (motionPrefs.hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onSave(
                            selectedPortfolioId,
                            txType,
                            if (txType == StockTransactionType.BUY || txType == StockTransactionType.SELL) parsedQty else 0.0,
                            if (txType == StockTransactionType.BUY || txType == StockTransactionType.SELL) parsedPrice else 0.0,
                            if (txType == StockTransactionType.BUY || txType == StockTransactionType.SELL) parsedFee else 0.0,
                            if (txType == StockTransactionType.SPLIT_BONUS) computedSplitMultiplier else 1.0,
                            if (txType == StockTransactionType.DIVIDEND && dividendIsTotalMode) parsedDiv else 0.0,
                            if (txType == StockTransactionType.DIVIDEND && !dividendIsTotalMode) parsedDiv else 0.0,
                            dateEpochDay,
                            notes.trim(),
                            if (txType == StockTransactionType.DIVIDEND && enableDripReinvest) parsedDripPrice else null,
                        )
                    },
                    enabled = canSave,
                    interactionSource = saveInteraction,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .vadeTapScale(saveInteraction, pressedScale = 0.96f)
                        .testTag("stock_tx_save_btn"),
                ) {
                    Text(if (isEditing) "İşlemi Güncelle" else "İşlemi Kaydet")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateUtils.epochDayToUtcMillis(dateEpochDay),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            dateEpochDay = DateUtils.millisUtcToEpochDay(millis)
                        }
                        showDatePicker = false
                    },
                ) { Text("Tamam") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("İptal") }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showDiscardDialog) {
        UnsavedChangesConfirmDialog(
            onStay = { showDiscardDialog = false },
            onDiscard = {
                showDiscardDialog = false
                onDismiss()
            },
        )
    }

    if (confirmDelete && existingTx != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("İşlemi Sil") },
            text = { Text("Bu işlem silindiğinde tüm maliyet ve lot geçmişi otomatik yeniden hesaplanacaktır. Silmek istiyor musunuz?") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        onDelete(existingTx.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Sil") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("İptal") }
            },
        )
    }
}

@Composable
fun ManualStockPriceDialog(
    displayCode: String,
    currency: StockCurrency,
    currentPrice: Double,
    isCurrentlyManualOverride: Boolean,
    onDismiss: () -> Unit,
    onSaveManualPrice: (Double) -> Unit,
    onClearManualOverride: () -> Unit,
) {
    var priceText by remember(currentPrice) {
        mutableStateOf(if (currentPrice > 0.0) formatTrimmedNumber(currentPrice) else "")
    }
    val parsed = parseCurrencyAmount(priceText)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("$displayCode — Manuel Fiyat Girişi") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Canlı veri alınamadığında veya özel fiyat kullanmak istediğinizde güncel birim fiyatı (${currency.code}) elle belirleyebilirsiniz.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("Güncel Fiyat (${currency.symbol})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_stock_price_input"),
                )
                if (isCurrentlyManualOverride) {
                    HorizontalDivider()
                    OutlinedButton(
                        onClick = onClearManualOverride,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("clear_manual_stock_price_btn"),
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Canlı Fiyata Dön")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { parsed?.let(onSaveManualPrice) },
                enabled = parsed != null && parsed > 0.0,
                modifier = Modifier.testTag("save_manual_stock_price_btn"),
            ) { Text("Kaydet") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        },
    )
}

internal fun formatTrimmedNumber(value: Double): String {
    val formatted = String.format(Locale.US, "%.4f", value)
    return formatted.trimEnd('0').trimEnd('.')
}
