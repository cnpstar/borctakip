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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.FinanceAnalyticsEngine
import com.example.data.model.ExchangeRateState
import com.example.data.model.LedgerCurrency
import com.example.data.model.LedgerDirection
import com.example.data.model.PersonalLedgerEntity
import com.example.ui.components.maskedCurrency
import com.example.ui.components.maskedEur
import com.example.ui.components.maskedGoldGrams
import com.example.ui.components.maskedQuarterGold
import com.example.ui.components.maskedUsd
import com.example.ui.theme.AmountBodyStyle
import com.example.ui.theme.LocalVadeColors
import java.util.Locale

@Composable
private fun formatMaskedLedgerHeroAmount(amount: Double, currency: LedgerCurrency): String = when (currency) {
    LedgerCurrency.TRY -> maskedCurrency(amount, false)
    LedgerCurrency.USD -> maskedUsd(amount)
    LedgerCurrency.EUR -> maskedEur(amount)
    LedgerCurrency.GOLD_GRAM -> maskedGoldGrams(amount)
    LedgerCurrency.GOLD_QUARTER -> maskedQuarterGold(amount)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPersonalLedgerSheet(
    initialDirection: LedgerDirection = LedgerDirection.RECEIVABLE,
    editingEntry: PersonalLedgerEntity? = null,
    exchangeRateState: ExchangeRateState,
    onDismiss: () -> Unit,
    onSave: (
        personName: String,
        direction: LedgerDirection,
        currency: LedgerCurrency,
        amount: Double,
        dueDateEpochDay: Long?,
        notes: String,
    ) -> Unit,
    onDelete: ((Long) -> Unit)? = null,
) {
    val vade = LocalVadeColors.current
    val fieldShape = RoundedCornerShape(14.dp)

    val initialAmountStr = remember(editingEntry?.id) {
        editingEntry?.amount?.let {
            if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString()
        }.orEmpty()
    }

    var direction by remember(editingEntry?.id, initialDirection) {
        mutableStateOf(editingEntry?.direction ?: initialDirection)
    }
    var personName by remember(editingEntry?.id) { mutableStateOf(editingEntry?.personName.orEmpty()) }
    var currency by remember(editingEntry?.id) { mutableStateOf(editingEntry?.currency ?: LedgerCurrency.TRY) }
    var amountText by remember(editingEntry?.id) { mutableStateOf(initialAmountStr) }
    var dueDateEpochDay by remember(editingEntry?.id) { mutableStateOf(editingEntry?.dueDateEpochDay) }
    var notes by remember(editingEntry?.id) { mutableStateOf(editingEntry?.notes.orEmpty()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    var nameError by remember { mutableStateOf<String?>(null) }
    var amountError by remember { mutableStateOf<String?>(null) }

    val hasUnsavedChanges = if (editingEntry == null) {
        personName.isNotBlank() ||
            amountText.isNotBlank() ||
            dueDateEpochDay != null ||
            notes.isNotBlank()
    } else {
        personName != editingEntry.personName ||
            direction != editingEntry.direction ||
            currency != editingEntry.currency ||
            amountText != initialAmountStr ||
            dueDateEpochDay != editingEntry.dueDateEpochDay ||
            notes != editingEntry.notes
    }

    val requestClose: () -> Unit = {
        if (hasUnsavedChanges) showDiscardDialog = true else onDismiss()
    }

    val sheetState = rememberGuardedModalSheetState(
        hasUnsavedChanges = hasUnsavedChanges,
        onRequestConfirmDiscard = { showDiscardDialog = true },
    )

    val accentColor = if (direction == LedgerDirection.RECEIVABLE) vade.paid else vade.overdue
    val isGoldUnit = currency == LedgerCurrency.GOLD_GRAM || currency == LedgerCurrency.GOLD_QUARTER
    val parseLedgerAmount: (String) -> Double? = { raw ->
        if (isGoldUnit) DateUtils.parseTurkishDecimal(raw) else DateUtils.parseTurkishDouble(raw)
    }
    val parsedAmount = parseLedgerAmount(amountText) ?: 0.0
    val previewTry = if (parsedAmount > 0.0 && currency != LedgerCurrency.TRY) {
        FinanceAnalyticsEngine.convertLedgerToTry(
            entry = PersonalLedgerEntity(
                personName = personName,
                direction = direction,
                currency = currency,
                amount = parsedAmount,
            ),
            fx = exchangeRateState,
        )
    } else {
        null
    }

    val submitForm: () -> Unit = {
        var valid = true
        if (personName.isBlank()) {
            nameError = "Lütfen kişi adını girin."
            valid = false
        }
        val amt = parseLedgerAmount(amountText)
        if (amt == null || amt <= 0.0) {
            amountError = "Lütfen geçerli bir miktar girin."
            valid = false
        }
        if (valid && amt != null) {
            onSave(personName, direction, currency, amt, dueDateEpochDay, notes)
        }
    }

    ModalBottomSheet(
        onDismissRequest = requestClose,
        sheetState = sheetState,
        dragHandle = null,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        BackHandler(enabled = hasUnsavedChanges) {
            showDiscardDialog = true
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            SheetDeliberateDragHandle(onRequestDismiss = requestClose)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .preventSheetScrollDismiss()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SheetLiveHeroHeader(
                    title = if (editingEntry == null) "Yeni Kişi Borç / Alacak" else "Kaydı Düzenle",
                    subtitle = "TL, USD, EUR, Gram veya Çeyrek Altın takibi",
                    icon = Icons.Filled.People,
                    accentColor = accentColor,
                    liveMetricLabel = if (direction == LedgerDirection.RECEIVABLE) "Alacak Miktarı" else "Borç Miktarı",
                    liveMetricValue = if (parsedAmount > 0.0) {
                        formatMaskedLedgerHeroAmount(parsedAmount, currency)
                    } else {
                        "Miktar girin"
                    },
                    liveSecondaryTag = previewTry?.let { "≈ ${maskedCurrency(it, false)}" } ?: direction.titleTr,
                    closeTestTag = "add_ledger_close_btn",
                    onRequestClose = requestClose,
                )

                // Section 1: Direction & Person
                FormSectionCard(
                    title = "İşlem Yönü ve Kişi",
                    subtitle = "Alacaklı veya borçlu olduğunuz kişiyi girin",
                    icon = Icons.Filled.SwapHoriz,
                    accentColor = accentColor,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LedgerDirection.entries.forEach { dir ->
                            FilterChip(
                                selected = direction == dir,
                                onClick = { direction = dir },
                                label = { Text(dir.titleTr) },
                                modifier = Modifier.testTag("ledger_dir_${dir.name.lowercase(Locale.US)}"),
                            )
                        }
                    }

                    OutlinedTextField(
                        value = personName,
                        onValueChange = {
                            personName = it
                            nameError = null
                        },
                        label = { Text("Kişi Adı *") },
                        placeholder = { Text("Örn: Ahmet, Elif, Babam") },
                        singleLine = true,
                        isError = nameError != null,
                        supportingText = nameError?.let { msg -> { Text(msg) } },
                        shape = fieldShape,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ledger_person_input"),
                    )
                }

                // Section 2: Unit & Amount
                FormSectionCard(
                    title = "Birim ve Miktar",
                    subtitle = "Döviz ve altın birimleri anlık TL karşılığı ile hesaplanır",
                    icon = Icons.Filled.CurrencyExchange,
                    accentColor = accentColor,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LedgerCurrency.entries.forEach { cur ->
                            FilterChip(
                                selected = currency == cur,
                                onClick = { currency = cur },
                                label = { Text(cur.shortLabelTr) },
                                modifier = Modifier.testTag("ledger_cur_${cur.name.lowercase(Locale.US)}"),
                            )
                        }
                    }

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = {
                            amountText = it
                            amountError = null
                        },
                        label = { Text("Miktar (${currency.shortLabelTr}) *") },
                        placeholder = {
                            Text(
                                when (currency) {
                                    LedgerCurrency.GOLD_QUARTER -> "Örn: 2"
                                    LedgerCurrency.GOLD_GRAM -> "Örn: 5"
                                    else -> "Örn: 3500"
                                }
                            )
                        },
                        singleLine = true,
                        isError = amountError != null,
                        supportingText = amountError?.let { msg -> { Text(msg) } },
                        shape = fieldShape,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ledger_amount_input"),
                    )

                    if (previewTry != null) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = accentColor.copy(alpha = 0.08f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        width = 1.dp,
                                        color = accentColor.copy(alpha = 0.24f),
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Güncel TL Karşılığı",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor,
                                )
                                Text(
                                    text = "≈ ${maskedCurrency(previewTry, false)}",
                                    style = AmountBodyStyle,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                // Section 3: Due Date & Notes
                FormSectionCard(
                    title = "Vade Tarihi ve Notlar",
                    subtitle = "Opsiyonel söz verilen tarih ve açıklama",
                    icon = Icons.Filled.CalendarMonth,
                    accentColor = accentColor,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("ledger_due_date_btn"),
                            shape = fieldShape,
                        ) {
                            Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = dueDateEpochDay?.let { "Vade: ${DateUtils.formatDateShort(it)}" }
                                    ?: "Vade Tarihi Ekle (Opsiyonel)",
                            )
                        }
                        if (dueDateEpochDay != null) {
                            TextButton(onClick = { dueDateEpochDay = null }) {
                                Text("Kaldır")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notlar (Opsiyonel)") },
                        placeholder = { Text("Örn: Düğün takısı, tatil ortak harcama...") },
                        minLines = 2,
                        maxLines = 3,
                        shape = fieldShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ledger_notes_input"),
                    )
                }
            }

            SheetBottomSaveBar(
                primaryLabel = if (editingEntry == null) "Kaydı Ekle" else "Değişiklikleri Kaydet",
                onPrimaryClick = submitForm,
                primaryTestTag = "save_ledger_btn",
                accentColor = accentColor,
                onDeleteClick = if (editingEntry != null && onDelete != null) {
                    { showDeleteDialog = true }
                } else {
                    null
                },
                deleteLabel = "Sil",
                deleteTestTag = "delete_ledger_btn",
            )
        }
    }

    if (showDatePicker) {
        val initial = dueDateEpochDay ?: (DateUtils.todayEpochDay() + 14L)
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateUtils.epochDayToUtcMillis(initial),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            dueDateEpochDay = DateUtils.millisUtcToEpochDay(millis)
                        }
                        showDatePicker = false
                    },
                ) { Text("Seç") }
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

    if (showDeleteDialog && editingEntry != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Kaydı Sil", fontWeight = FontWeight.Bold) },
            text = {
                Text("\"${editingEntry.personName}\" kaydını kalıcı olarak silmek istediğinize emin misiniz?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDelete(editingEntry.id)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.testTag("confirm_delete_ledger_btn"),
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
