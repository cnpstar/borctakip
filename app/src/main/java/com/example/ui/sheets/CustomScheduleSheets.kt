package com.example.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.Lock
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.MoneyMath
import com.example.data.model.DebtWithInstallments
import com.example.data.model.InstallmentEditPatch
import com.example.ui.components.accentColor
import com.example.ui.components.maskedCurrency
import com.example.ui.theme.AmountBodyStyle
import com.example.ui.theme.LocalVadeColors
import java.util.Locale

data class CustomInstallmentRowState(
    val amountText: String,
    val dueDateEpochDay: Long,
)

fun formatPlainTurkishDecimal(value: Double): String {
    if (value <= 0.0) return ""
    val rounded = MoneyMath.round2Double(value)
    return if (kotlin.math.abs(rounded - kotlin.math.round(rounded)) < 0.005) {
        kotlin.math.round(rounded).toLong().toString()
    } else {
        String.format(Locale.forLanguageTag("tr-TR"), "%.2f", rounded)
    }
}

/**
 * Interactive per-installment schedule editor embedded inside AddDebtSheet.
 * Supports editing every installment's amount and due date, applying a row's amount to all subsequent rows,
 * evenly distributing a base total, and monthly date alignment.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomScheduleEditorSection(
    rows: List<CustomInstallmentRowState>,
    principalAmount: Double,
    priorPaidCount: Int,
    accentColor: Color,
    validationError: String?,
    onRowAmountChange: (index: Int, newText: String) -> Unit,
    onRowDateChange: (index: Int, newEpochDay: Long) -> Unit,
    onApplyAmountToFollowing: (index: Int) -> Unit,
    onAlignDatesMonthly: () -> Unit,
    onDistributeEvenly: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val vade = LocalVadeColors.current
    val fieldShape = RoundedCornerShape(12.dp)
    var pickingDateForIndex by remember { mutableStateOf<Int?>(null) }
    var showAllRows by remember(rows.size) { mutableStateOf(rows.size <= 12) }

    val parsedAmounts = remember(rows) {
        rows.map { DateUtils.parseTurkishDouble(it.amountText) ?: 0.0 }
    }
    val totalPlanned = remember(parsedAmounts) {
        MoneyMath.round2Double(
            parsedAmounts.fold(MoneyMath.ZERO) { acc, amt -> MoneyMath.add(acc, MoneyMath.bd(amt)) },
        )
    }
    val firstDelta = remember(parsedAmounts) {
        if (parsedAmounts.size >= 2 && parsedAmounts[0] > 0.0 && parsedAmounts[1] > 0.0) {
            MoneyMath.round2Double(MoneyMath.sub(MoneyMath.bd(parsedAmounts[0]), MoneyMath.bd(parsedAmounts[1])))
        } else {
            0.0
        }
    }
    val costDiff = remember(totalPlanned, principalAmount) {
        if (principalAmount > 0.0 && totalPlanned > principalAmount) {
            MoneyMath.round2Double(MoneyMath.sub(MoneyMath.bd(totalPlanned), MoneyMath.bd(principalAmount)))
        } else {
            0.0
        }
    }

    val visibleCount = if (showAllRows || rows.size <= 12) rows.size else 12

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("custom_schedule_editor_section"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = if (validationError != null) MaterialTheme.colorScheme.error else accentColor.copy(alpha = 0.28f),
                    shape = RoundedCornerShape(16.dp),
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Taksit Tablosu (${rows.size} Taksit)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Her satırın tutar ve tarihini özelleştirebilirsiniz",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (kotlin.math.abs(firstDelta) > 0.01) {
                    val sign = if (firstDelta > 0.0) "+" else ""
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = vade.dueSoonContainer,
                    ) {
                        Text(
                            text = "1. fark: $sign${maskedCurrency(firstDelta)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = vade.dueSoon,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = false,
                    onClick = onAlignDatesMonthly,
                    label = { Text("Tarihleri Aylık Hizala") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.EventRepeat,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    modifier = Modifier.testTag("custom_schedule_align_dates_btn"),
                )
                FilterChip(
                    selected = false,
                    onClick = onDistributeEvenly,
                    label = { Text("Eşit Dağıt") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Functions,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    modifier = Modifier.testTag("custom_schedule_distribute_btn"),
                )
            }

            if (validationError != null) {
                Text(
                    text = validationError,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (idx in 0 until visibleCount) {
                    val row = rows[idx]
                    val displayNumber = priorPaidCount + idx + 1
                    val rowAmt = parsedAmounts.getOrElse(idx) { 0.0 }
                    val isRowError = validationError != null && rowAmt <= 0.0

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = if (isRowError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(12.dp),
                            ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (idx == 0) accentColor.copy(alpha = 0.16f)
                                            else MaterialTheme.colorScheme.surfaceVariant,
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "$displayNumber",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (idx == 0) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                OutlinedButton(
                                    onClick = { pickingDateForIndex = idx },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("custom_row_date_$idx"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CalendarMonth,
                                        contentDescription = "Taksit tarihini seç",
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = DateUtils.formatDateShort(row.dueDateEpochDay),
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }

                                Spacer(modifier = Modifier.weight(1f))

                                if (idx < rows.lastIndex) {
                                    IconButton(
                                        onClick = { onApplyAmountToFollowing(idx) },
                                        modifier = Modifier.testTag("custom_row_copy_down_$idx"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ContentCopy,
                                            contentDescription = "Bu tutarı sonrakilere uygula",
                                            tint = accentColor,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = row.amountText,
                                onValueChange = { onRowAmountChange(idx, it) },
                                label = {
                                    Text(
                                        if (idx == 0) "$displayNumber. Taksit (İlk Vade) (₺)"
                                        else "$displayNumber. Taksit Tutarı (₺)",
                                    )
                                },
                                placeholder = { Text("Örn: 30204,38") },
                                singleLine = true,
                                isError = isRowError,
                                shape = fieldShape,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("custom_row_amount_$idx"),
                            )
                        }
                    }
                }
            }

            if (rows.size > 12) {
                TextButton(
                    onClick = { showAllRows = !showAllRows },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_schedule_toggle_all_btn"),
                ) {
                    Text(
                        if (showAllRows) "İlk 12 taksite daralt"
                        else "Tüm ${rows.size} taksiti göster",
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Tablo Toplamı",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = maskedCurrency(totalPlanned),
                        style = AmountBodyStyle,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("custom_schedule_total_text"),
                    )
                }
                if (costDiff > 0.01) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Anapara Farkı (Faiz)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "+${maskedCurrency(costDiff)}",
                            style = AmountBodyStyle,
                            fontWeight = FontWeight.Bold,
                            color = vade.dueSoon,
                        )
                    }
                }
            }
        }
    }

    val activeDateIdx = pickingDateForIndex
    if (activeDateIdx != null && activeDateIdx in rows.indices) {
        val currentEpoch = rows[activeDateIdx].dueDateEpochDay
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateUtils.epochDayToUtcMillis(currentEpoch),
        )
        DatePickerDialog(
            onDismissRequest = { pickingDateForIndex = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            onRowDateChange(activeDateIdx, DateUtils.millisUtcToEpochDay(millis))
                        }
                        pickingDateForIndex = null
                    },
                ) { Text("Tamam") }
            },
            dismissButton = {
                TextButton(onClick = { pickingDateForIndex = null }) { Text("İptal") }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

/**
 * Full-featured modal bottom sheet for atomically bulk-editing all installments of an existing debt.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulkEditInstallmentsSheet(
    debtWithInstallments: DebtWithInstallments,
    onDismiss: () -> Unit,
    onSaveBatch: (List<InstallmentEditPatch>) -> Unit,
) {
    val debt = debtWithInstallments.debt
    val sorted = remember(debtWithInstallments) { debtWithInstallments.sortedInstallments }
    val vade = LocalVadeColors.current
    val accentColor = debt.category.accentColor()
    val fieldShape = RoundedCornerShape(12.dp)

    var allowEditPaid by remember { mutableStateOf(false) }
    var rows by remember(debt.id, sorted.size) {
        mutableStateOf(
            sorted.map { inst ->
                BulkEditableRow(
                    installmentId = inst.id,
                    displayNumber = debt.displayInstallmentNumber(inst),
                    isPaid = inst.isPaid,
                    isAmountPending = inst.isAmountPending,
                    originalAmount = inst.amount,
                    originalDueDate = inst.dueDateEpochDay,
                    amountText = if (inst.isAmountPending && inst.amount <= 0.0) "" else formatPlainTurkishDecimal(inst.amount),
                    dueDateEpochDay = inst.dueDateEpochDay,
                )
            },
        )
    }
    var pickingDateRowIndex by remember { mutableStateOf<Int?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val originalTotal = remember(sorted) {
        MoneyMath.round2Double(sorted.fold(MoneyMath.ZERO) { acc, i -> MoneyMath.add(acc, MoneyMath.bd(i.amount)) })
    }
    val newTotal = remember(rows) {
        MoneyMath.round2Double(
            rows.fold(MoneyMath.ZERO) { acc, row ->
                val parsed = DateUtils.parseTurkishDouble(row.amountText) ?: row.originalAmount
                MoneyMath.add(acc, MoneyMath.bd(parsed.coerceAtLeast(0.0)))
            },
        )
    }
    val totalDelta = remember(originalTotal, newTotal) {
        MoneyMath.round2Double(MoneyMath.sub(MoneyMath.bd(newTotal), MoneyMath.bd(originalTotal)))
    }

    val changedPatches = remember(rows, allowEditPaid) {
        rows.mapNotNull { row ->
            if (row.isPaid && !allowEditPaid) return@mapNotNull null
            val parsed = DateUtils.parseTurkishDouble(row.amountText) ?: return@mapNotNull null
            val rounded = MoneyMath.round2Double(parsed.coerceAtLeast(0.0))
            val amountChanged = kotlin.math.abs(rounded - row.originalAmount) > 0.005
            val dateChanged = row.dueDateEpochDay != row.originalDueDate
            if (amountChanged || dateChanged) {
                InstallmentEditPatch(
                    installmentId = row.installmentId,
                    amount = rounded,
                    dueDateEpochDay = row.dueDateEpochDay,
                    isAmountPending = if (rounded > 0.0) false else row.isAmountPending,
                )
            } else {
                null
            }
        }
    }

    val hasUnsavedChanges = changedPatches.isNotEmpty()
    val requestClose: () -> Unit = {
        if (hasUnsavedChanges) showDiscardDialog = true else onDismiss()
    }
    val sheetState = rememberGuardedModalSheetState(
        hasUnsavedChanges = hasUnsavedChanges,
        onRequestConfirmDiscard = { showDiscardDialog = true },
    )

    val submitBatch: () -> Unit = {
        val invalidRow = rows.firstOrNull { row ->
            val editable = !row.isPaid || allowEditPaid
            if (!editable) return@firstOrNull false
            val parsed = DateUtils.parseTurkishDouble(row.amountText)
            parsed == null || parsed < 0.0 || (!row.isAmountPending && parsed <= 0.0)
        }
        if (invalidRow != null) {
            validationError = "#${invalidRow.displayNumber}. taksit için geçerli bir tutar girin."
        } else {
            validationError = null
            if (changedPatches.isEmpty()) {
                onDismiss()
            } else {
                onSaveBatch(changedPatches)
            }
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

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .preventSheetScrollDismiss()
                .testTag("bulk_edit_installments_sheet"),
        ) {
            SheetDeliberateDragHandle(onRequestDismiss = requestClose)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SheetLiveHeroHeader(
                    title = "Taksitleri Toplu Düzenle",
                    subtitle = debt.title,
                    icon = Icons.Filled.EditCalendar,
                    accentColor = accentColor,
                    liveMetricLabel = "Yeni Toplam",
                    liveMetricValue = maskedCurrency(newTotal),
                    liveSecondaryTag = if (kotlin.math.abs(totalDelta) > 0.01) {
                        val sign = if (totalDelta > 0.0) "+" else ""
                        "Fark: $sign${maskedCurrency(totalDelta)}"
                    } else {
                        "${rows.size} Taksit"
                    },
                    closeTestTag = "bulk_edit_close_btn",
                    onRequestClose = requestClose,
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = false,
                        onClick = {
                            val firstEditableIdx = rows.indexOfFirst { !it.isPaid || allowEditPaid }
                            if (firstEditableIdx >= 0) {
                                val baseDate = rows[firstEditableIdx].dueDateEpochDay
                                var step = 0
                                rows = rows.mapIndexed { idx, row ->
                                    if (idx < firstEditableIdx || (row.isPaid && !allowEditPaid)) {
                                        row
                                    } else {
                                        val aligned = DateUtils.addMonths(baseDate, step)
                                        step++
                                        row.copy(dueDateEpochDay = aligned)
                                    }
                                }
                                validationError = null
                            }
                        },
                        label = { Text("Tarihleri Aylık Hizala") },
                        leadingIcon = {
                            Icon(Icons.Filled.EventRepeat, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.testTag("bulk_edit_align_dates_btn"),
                    )
                }

                if (rows.any { it.isPaid }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ödenmiş taksitleri de düzenle",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Kapalıyken geçmiş ödemeler yanlışlıkla değişmez",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = allowEditPaid,
                            onCheckedChange = { allowEditPaid = it },
                            modifier = Modifier.testTag("bulk_edit_allow_paid_switch"),
                        )
                    }
                }

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .testTag("bulk_edit_list"),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(
                    items = rows,
                    key = { _, item -> item.installmentId },
                ) { idx, row ->
                    val editable = !row.isPaid || allowEditPaid
                    val isModified = row.dueDateEpochDay != row.originalDueDate ||
                        kotlin.math.abs((DateUtils.parseTurkishDouble(row.amountText) ?: row.originalAmount) - row.originalAmount) > 0.005

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (!editable) {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = when {
                                    isModified -> accentColor.copy(alpha = 0.6f)
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                },
                                shape = RoundedCornerShape(14.dp),
                            ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (row.isPaid) vade.paidContainer else accentColor.copy(alpha = 0.14f),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "${row.displayNumber}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (row.isPaid) vade.paid else accentColor,
                                    )
                                }

                                if (editable) {
                                    OutlinedButton(
                                        onClick = { pickingDateRowIndex = idx },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("bulk_row_date_${row.installmentId}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.CalendarMonth,
                                            contentDescription = "Tarih seç",
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = DateUtils.formatDateShort(row.dueDateEpochDay),
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    }
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Lock,
                                            contentDescription = "Ödenmiş kilitli",
                                            tint = vade.paid,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "${DateUtils.formatDateShort(row.dueDateEpochDay)} · Ödendi",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = vade.paid,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.weight(1f))

                                if (editable && idx < rows.lastIndex) {
                                    IconButton(
                                        onClick = {
                                            val sourceText = row.amountText
                                            rows = rows.mapIndexed { targetIdx, target ->
                                                if (targetIdx > idx && (!target.isPaid || allowEditPaid)) {
                                                    target.copy(amountText = sourceText)
                                                } else {
                                                    target
                                                }
                                            }
                                            validationError = null
                                        },
                                        modifier = Modifier.testTag("bulk_row_copy_down_${row.installmentId}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ContentCopy,
                                            contentDescription = "Bu tutarı sonrakilere uygula",
                                            tint = accentColor,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }

                            if (editable) {
                                OutlinedTextField(
                                    value = row.amountText,
                                    onValueChange = { newText ->
                                        rows = rows.mapIndexed { i, item ->
                                            if (i == idx) item.copy(amountText = newText) else item
                                        }
                                        validationError = null
                                    },
                                    label = { Text("${row.displayNumber}. Taksit Tutarı (₺)") },
                                    singleLine = true,
                                    shape = fieldShape,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("bulk_row_amount_${row.installmentId}"),
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = maskedCurrency(row.originalAmount),
                                        style = AmountBodyStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = vade.paid,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            SheetBottomSaveBar(
                primaryLabel = if (changedPatches.isNotEmpty()) {
                    "${changedPatches.size} Taksiti Kaydet"
                } else {
                    "Değişiklikleri Kaydet"
                },
                onPrimaryClick = submitBatch,
                primaryTestTag = "bulk_edit_save_btn",
                accentColor = accentColor,
            )
        }
    }

    val activeIdx = pickingDateRowIndex
    if (activeIdx != null && activeIdx in rows.indices) {
        val currentEpoch = rows[activeIdx].dueDateEpochDay
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateUtils.epochDayToUtcMillis(currentEpoch),
        )
        DatePickerDialog(
            onDismissRequest = { pickingDateRowIndex = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val selectedDay = DateUtils.millisUtcToEpochDay(millis)
                            rows = rows.mapIndexed { i, item ->
                                if (i == activeIdx) item.copy(dueDateEpochDay = selectedDay) else item
                            }
                        }
                        pickingDateRowIndex = null
                    },
                ) { Text("Tamam") }
            },
            dismissButton = {
                TextButton(onClick = { pickingDateRowIndex = null }) { Text("İptal") }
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
}

private data class BulkEditableRow(
    val installmentId: Long,
    val displayNumber: Int,
    val isPaid: Boolean,
    val isAmountPending: Boolean,
    val originalAmount: Double,
    val originalDueDate: Long,
    val amountText: String,
    val dueDateEpochDay: Long,
)
