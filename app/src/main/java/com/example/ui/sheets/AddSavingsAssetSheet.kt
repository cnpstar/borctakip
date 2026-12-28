package com.example.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.model.ExchangeRateState
import com.example.data.model.SavingsAssetEntity
import com.example.data.model.SavingsAssetGroup
import com.example.data.model.SavingsAssetType
import com.example.data.model.SavingsAssetValuation
import com.example.ui.components.DisplayFormatters
import com.example.ui.components.LocalDisplayFormat
import com.example.ui.components.LocalPrivacyMode
import com.example.ui.components.maskedCurrency
import com.example.ui.screens.icon
import com.example.ui.theme.LocalVadeColors
import java.util.Locale

private val CUSTODY_SUGGESTIONS = listOf("Fiziki / Ev", "Banka Altın Hesabı", "Kiralık Kasa", "Yatırım Hesabı")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSavingsAssetSheet(
    editingAsset: SavingsAssetEntity? = null,
    initialAssetType: SavingsAssetType = SavingsAssetType.GOLD_24K,
    fx: ExchangeRateState,
    onDismiss: () -> Unit,
    onSave: (SavingsAssetEntity) -> Unit,
    onDelete: ((Long) -> Unit)? = null,
) {
    val isEditing = editingAsset != null
    val vade = LocalVadeColors.current
    val initialType = editingAsset?.assetType ?: initialAssetType
    val fmt = LocalDisplayFormat.current
    val privacy = fmt.privacyMode || LocalPrivacyMode.current

    var selectedGroup by remember(editingAsset?.id, initialAssetType) { mutableStateOf(initialType.group) }
    var selectedType by remember(editingAsset?.id, initialAssetType) { mutableStateOf(initialType) }
    var title by remember(editingAsset?.id, initialAssetType) { mutableStateOf(editingAsset?.title ?: initialType.titleTr) }
    var titleWasManuallyEdited by remember(editingAsset?.id, initialAssetType) { mutableStateOf(isEditing) }
    var quantityText by remember(editingAsset?.id) {
        mutableStateOf(
            editingAsset?.quantity?.let { formatEditableNumber(it) } ?: ""
        )
    }
    var purchaseUnitPriceText by remember(editingAsset?.id) {
        mutableStateOf(
            editingAsset?.purchaseUnitPriceTry?.let { formatEditableNumber(it) } ?: ""
        )
    }
    var customUnitPriceText by remember(editingAsset?.id) {
        mutableStateOf(
            editingAsset?.customUnitPriceTry?.let { formatEditableNumber(it) } ?: ""
        )
    }
    var custody by remember(editingAsset?.id) { mutableStateOf(editingAsset?.locationOrCustody ?: "") }
    var notes by remember(editingAsset?.id) { mutableStateOf(editingAsset?.notes ?: "") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val parsedQuantity = DateUtils.parseTurkishDecimal(quantityText)
    val parsedPurchaseUnit = DateUtils.parseTurkishDouble(purchaseUnitPriceText)?.takeIf { it > 0.0 }
    val parsedCustomUnit = DateUtils.parseTurkishDouble(customUnitPriceText)?.takeIf { it > 0.0 }
    val marketUnit = SavingsAssetValuation.marketUnitPriceTry(selectedType, fx)
    val effectiveUnit = parsedCustomUnit ?: marketUnit
    val liveValueTry = if (parsedQuantity != null && parsedQuantity > 0.0 && effectiveUnit != null) {
        parsedQuantity * effectiveUnit
    } else {
        null
    }
    val liveProfitLossTry = if (liveValueTry != null && parsedQuantity != null && parsedPurchaseUnit != null) {
        liveValueTry - (parsedQuantity * parsedPurchaseUnit)
    } else {
        null
    }

    val hasUnsavedChanges = if (editingAsset == null) {
        quantityText.isNotBlank() ||
            purchaseUnitPriceText.isNotBlank() ||
            customUnitPriceText.isNotBlank() ||
            custody.isNotBlank() ||
            notes.isNotBlank() ||
            titleWasManuallyEdited
    } else {
        title != editingAsset.title ||
            selectedType != editingAsset.assetType ||
            quantityText != formatEditableNumber(editingAsset.quantity) ||
            purchaseUnitPriceText != (editingAsset.purchaseUnitPriceTry?.let { formatEditableNumber(it) } ?: "") ||
            customUnitPriceText != (editingAsset.customUnitPriceTry?.let { formatEditableNumber(it) } ?: "") ||
            custody != editingAsset.locationOrCustody ||
            notes != editingAsset.notes
    }

    val sheetState = rememberGuardedModalSheetState(
        hasUnsavedChanges = hasUnsavedChanges,
        onRequestConfirmDiscard = { showDiscardDialog = true },
    )

    val requestClose: () -> Unit = {
        if (hasUnsavedChanges) {
            showDiscardDialog = true
        } else {
            onDismiss()
        }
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
                    .weight(1f, fill = false)
                    .preventSheetScrollDismiss()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SheetLiveHeroHeader(
                    title = if (isEditing) "Varlığı Düzenle" else "Yeni Varlık / Birikim Ekle",
                    subtitle = "Altın, mücevher, gümüş, platin veya döviz portföyü",
                    icon = Icons.Filled.Diamond,
                    accentColor = vade.dueSoon,
                    liveMetricLabel = when {
                        parsedCustomUnit != null -> "Canlı Değer (Özel Birim Fiyat)"
                        selectedType.isSpotDerived -> "Tahmini Değer (Spot Piyasa Türevi)"
                        else -> "Canlı Portföy Değeri"
                    },
                    liveMetricValue = liveValueTry?.let { maskedCurrency(it) } ?: "—",
                    liveSecondaryTag = liveProfitLossTry?.let { pl ->
                        if (privacy) {
                            "K/Z: ${DisplayFormatters.formatMaskedValue(fmt.privacyMaskStyle, "₺")}"
                        } else {
                            val sign = if (pl >= 0.0) "+" else ""
                            "K/Z: $sign${DateUtils.formatCurrency(pl, showDecimals = false)}"
                        }
                    } ?: effectiveUnit?.let { unit ->
                        "1 ${selectedType.unitLabelTr} ≈ ${maskedCurrency(unit, showDecimals = unit < 200.0)}"
                    },
                    closeTestTag = "add_asset_close_btn",
                    onRequestClose = requestClose,
                )

                // Section 1: Asset Group & Type
                FormSectionCard(
                    title = "Varlık Türü & Ayar",
                    subtitle = "Önce kategori, ardından kesin ayar veya sikke seçin",
                    icon = Icons.Filled.Diamond,
                    accentColor = vade.dueSoon,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SavingsAssetGroup.entries.forEach { group ->
                            FilterChip(
                                selected = selectedGroup == group,
                                onClick = {
                                    selectedGroup = group
                                    val firstOfGroup = SavingsAssetType.entries.first { it.group == group }
                                    selectedType = firstOfGroup
                                    if (!titleWasManuallyEdited) {
                                        title = firstOfGroup.titleTr
                                    }
                                    errorMessage = null
                                },
                                label = { Text(group.titleTr) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = group.icon(),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                modifier = Modifier.testTag("asset_group_chip_${group.name.lowercase(Locale.US)}"),
                            )
                        }
                    }

                    val typesInGroup = remember(selectedGroup) {
                        SavingsAssetType.entries.filter { it.group == selectedGroup }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        typesInGroup.forEach { type ->
                            FilterChip(
                                selected = selectedType == type,
                                onClick = {
                                    selectedType = type
                                    if (!titleWasManuallyEdited) {
                                        title = type.titleTr
                                    }
                                    errorMessage = null
                                },
                                label = { Text(type.shortTitleTr) },
                                modifier = Modifier.testTag("asset_type_chip_${type.name.lowercase(Locale.US)}"),
                            )
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = {
                            title = it
                            titleWasManuallyEdited = true
                            errorMessage = null
                        },
                        label = { Text("Varlık Adı") },
                        placeholder = { Text("Örn: 50 gr 24K Altın, Düğün Bileziği") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("asset_title_input"),
                    )
                }

                // Section 2: Quantity & Pricing
                FormSectionCard(
                    title = "Miktar & Değerleme",
                    subtitle = if (selectedType.requiresCustomUnitPrice) {
                        "Mücevher / pırlanta için tahmini birim TL değerini girin"
                    } else {
                        "Canlı kur otomatik hesaplanır; istersen kuyumcu birim fiyatını elle girebilirsin"
                    },
                    icon = Icons.Filled.Calculate,
                    accentColor = MaterialTheme.colorScheme.primary,
                ) {
                    OutlinedTextField(
                        value = quantityText,
                        onValueChange = {
                            quantityText = it
                            errorMessage = null
                        },
                        label = { Text("Miktar (${selectedType.unitLabelTr})") },
                        placeholder = { Text("Örn: 50") },
                        suffix = { Text(selectedType.unitLabelTr) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("asset_quantity_input"),
                    )

                    OutlinedTextField(
                        value = purchaseUnitPriceText,
                        onValueChange = { purchaseUnitPriceText = it },
                        label = { Text("Alış Birim Fiyatı (₺) — İsteğe bağlı") },
                        placeholder = { Text("Kâr / zarar hesabı için alış fiyatı") },
                        suffix = { Text("₺") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("asset_purchase_price_input"),
                    )

                    OutlinedTextField(
                        value = customUnitPriceText,
                        onValueChange = {
                            customUnitPriceText = it
                            errorMessage = null
                        },
                        label = {
                            Text(
                                if (selectedType.requiresCustomUnitPrice) {
                                    "Güncel Birim Değer (₺) — Zorunlu"
                                } else {
                                    "Özel Güncel Birim Fiyatı (₺) — İsteğe bağlı"
                                }
                            )
                        },
                        placeholder = {
                            Text(
                                marketUnit?.let {
                                    "Boş bırakılırsa spot kur (~${maskedCurrency(it, showDecimals = it < 200.0)}) kullanılır"
                                } ?: "Kuyumcu veya piyasa birim fiyatı"
                            )
                        },
                        suffix = { Text("₺") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("asset_custom_price_input"),
                    )

                    if (parsedCustomUnit == null && selectedType.isSpotDerived) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = vade.dueSoonContainer.copy(alpha = 0.65f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("add_asset_spot_disclaimer"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .border(
                                        width = 1.dp,
                                        color = vade.dueSoon.copy(alpha = 0.35f),
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Info,
                                    contentDescription = null,
                                    tint = vade.dueSoon,
                                    modifier = Modifier
                                        .padding(top = 1.dp)
                                        .size(16.dp),
                                )
                                Text(
                                    text = SavingsAssetValuation.SPOT_SPREAD_DISCLAIMER_TR,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                // Section 3: Custody & Notes
                FormSectionCard(
                    title = "Saklama Yeri & Notlar",
                    subtitle = "İsteğe bağlı konum ve detaylar",
                    icon = Icons.Filled.AccountBalance,
                    accentColor = vade.paid,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CUSTODY_SUGGESTIONS.forEach { suggestion ->
                            FilterChip(
                                selected = custody == suggestion,
                                onClick = {
                                    custody = if (custody == suggestion) "" else suggestion
                                },
                                label = { Text(suggestion) },
                            )
                        }
                    }

                    OutlinedTextField(
                        value = custody,
                        onValueChange = { custody = it },
                        label = { Text("Saklama Yeri / Kurum") },
                        placeholder = { Text("Örn: Ziraat Altın Hesabı, Ev Kasası") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("asset_custody_input"),
                    )

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notlar") },
                        placeholder = { Text("Örn: Düğün takıları, 2024 birikimi") },
                        leadingIcon = {
                            Icon(Icons.Filled.Notes, contentDescription = null)
                        },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("asset_notes_input"),
                    )
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("add_asset_error_text"),
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
            }

            SheetBottomSaveBar(
                primaryLabel = if (isEditing) "Varlığı Güncelle" else "Varlığı Kaydet",
                primaryTestTag = "save_asset_button",
                accentColor = vade.dueSoon,
                onDeleteClick = if (isEditing && onDelete != null) {
                    { showDeleteDialog = true }
                } else {
                    null
                },
                deleteTestTag = "delete_asset_button",
                onPrimaryClick = {
                    val cleanTitle = title.trim().ifBlank { selectedType.titleTr }
                    val qty = DateUtils.parseTurkishDecimal(quantityText)
                    if (qty == null || qty <= 0.0) {
                        errorMessage = "Lütfen geçerli bir miktar girin (örn: 50)."
                        return@SheetBottomSaveBar
                    }
                    if (selectedType.requiresCustomUnitPrice && parsedCustomUnit == null) {
                        errorMessage = "Mücevher / Pırlanta için güncel birim değer (₺) girmelisiniz."
                        return@SheetBottomSaveBar
                    }
                    val entity = SavingsAssetEntity(
                        id = editingAsset?.id ?: 0L,
                        title = cleanTitle,
                        assetType = selectedType,
                        quantity = qty,
                        purchaseUnitPriceTry = parsedPurchaseUnit,
                        customUnitPriceTry = parsedCustomUnit,
                        locationOrCustody = custody.trim(),
                        notes = notes.trim(),
                        createdAtMillis = editingAsset?.createdAtMillis ?: System.currentTimeMillis(),
                    )
                    onSave(entity)
                },
            )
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

    if (showDeleteDialog && editingAsset != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Varlığı Sil", fontWeight = FontWeight.Bold) },
            text = {
                Text("\"${editingAsset.title}\" kaydını portföyünüzden kalıcı olarak silmek istediğinize emin misiniz?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDelete(editingAsset.id)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.testTag("confirm_delete_asset_btn"),
                ) {
                    Text("Evet, Sil")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Vazgeç")
                }
            },
        )
    }
}

private fun formatEditableNumber(value: Double): String {
    return if (kotlin.math.abs(value - value.toLong().toDouble()) < 0.0001) {
        value.toLong().toString()
    } else {
        String.format(Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')
    }
}
