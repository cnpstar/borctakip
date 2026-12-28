package com.example.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.model.GoalCurrency
import com.example.data.model.SavingsGoalEntity
import com.example.ui.components.maskedAmount
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSavingsGoalSheet(
    editingGoal: SavingsGoalEntity? = null,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        currency: GoalCurrency,
        targetAmount: Double,
        currentAmount: Double,
        targetDateEpochDay: Long?,
        notes: String,
    ) -> Unit,
    onDelete: ((Long) -> Unit)? = null,
) {
    val accentColor = MaterialTheme.colorScheme.secondary
    val fieldShape = RoundedCornerShape(14.dp)

    val initialTargetStr = remember(editingGoal?.id) {
        editingGoal?.targetAmount?.let {
            if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString()
        }.orEmpty()
    }
    val initialCurrentStr = remember(editingGoal?.id) {
        editingGoal?.currentAmount?.let {
            if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString()
        } ?: "0"
    }

    var title by remember(editingGoal?.id) { mutableStateOf(editingGoal?.title.orEmpty()) }
    var currency by remember(editingGoal?.id) { mutableStateOf(editingGoal?.currency ?: GoalCurrency.TRY) }
    var targetText by remember(editingGoal?.id) { mutableStateOf(initialTargetStr) }
    var currentText by remember(editingGoal?.id) { mutableStateOf(initialCurrentStr) }
    var targetDateEpochDay by remember(editingGoal?.id) {
        mutableStateOf(editingGoal?.targetDateEpochDay)
    }
    var notes by remember(editingGoal?.id) { mutableStateOf(editingGoal?.notes.orEmpty()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    var titleError by remember { mutableStateOf<String?>(null) }
    var targetError by remember { mutableStateOf<String?>(null) }

    val hasUnsavedChanges = if (editingGoal == null) {
        title.isNotBlank() ||
            targetText.isNotBlank() ||
            (currentText.isNotBlank() && currentText != "0") ||
            targetDateEpochDay != null ||
            notes.isNotBlank()
    } else {
        title != editingGoal.title ||
            currency != editingGoal.currency ||
            targetText != initialTargetStr ||
            currentText != initialCurrentStr ||
            targetDateEpochDay != editingGoal.targetDateEpochDay ||
            notes != editingGoal.notes
    }

    val requestClose: () -> Unit = {
        if (hasUnsavedChanges) showDiscardDialog = true else onDismiss()
    }

    val sheetState = rememberGuardedModalSheetState(
        hasUnsavedChanges = hasUnsavedChanges,
        onRequestConfirmDiscard = { showDiscardDialog = true },
    )

    val parsedTarget = DateUtils.parseTurkishDouble(targetText) ?: 0.0
    val parsedCurrent = (DateUtils.parseTurkishDouble(currentText) ?: 0.0).coerceAtLeast(0.0)
    val progressRatio = if (parsedTarget > 0.0) (parsedCurrent / parsedTarget).toFloat().coerceIn(0f, 1f) else 0f
    val progressPercent = (progressRatio * 100f).toInt()
    val remainingToGoal = (parsedTarget - parsedCurrent).coerceAtLeast(0.0)

    val submitForm: () -> Unit = {
        var valid = true
        if (title.isBlank()) {
            titleError = "Lütfen hedef adını girin."
            valid = false
        }
        val target = DateUtils.parseTurkishDouble(targetText)
        if (target == null || target <= 0.0) {
            targetError = "Geçerli bir hedef tutarı girin."
            valid = false
        }
        val current = (DateUtils.parseTurkishDouble(currentText) ?: 0.0).coerceAtLeast(0.0)
        if (valid && target != null) {
            onSave(title, currency, target, current, targetDateEpochDay, notes)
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
                    title = if (editingGoal == null) "Yeni Birikim Hedefi" else "Hedefi Düzenle",
                    subtitle = "Acil durum fonu, tatil, ev veya araç hedefi",
                    icon = Icons.Filled.Savings,
                    accentColor = accentColor,
                    liveMetricLabel = "Hedef Tutar",
                    liveMetricValue = if (parsedTarget > 0.0) {
                        maskedAmount(parsedTarget, currency)
                    } else {
                        "Tutar belirleyin"
                    },
                    liveSecondaryTag = if (parsedTarget > 0.0) "%$progressPercent Tamamlandı" else currency.code,
                    closeTestTag = "goal_sheet_close_btn",
                    onRequestClose = requestClose,
                )

                // Section 1: Currency & Goal Identity
                FormSectionCard(
                    title = "Hedef ve Para Birimi",
                    subtitle = "Hedefin adını ve birikim birimini seçin",
                    icon = Icons.Filled.Flag,
                    accentColor = accentColor,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GoalCurrency.entries.forEach { cur ->
                            FilterChip(
                                selected = currency == cur,
                                onClick = { currency = cur },
                                label = { Text(cur.labelTr) },
                                modifier = Modifier.testTag("goal_currency_${cur.code.lowercase(Locale.US)}"),
                            )
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = {
                            title = it
                            titleError = null
                        },
                        label = { Text("Hedef Adı *") },
                        placeholder = { Text("Örn: Acil Durum Fonu, Tatil, Araba Peşinatı") },
                        singleLine = true,
                        isError = titleError != null,
                        supportingText = titleError?.let { msg -> { Text(msg) } },
                        shape = fieldShape,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("goal_title_input"),
                    )
                }

                // Section 2: Amounts & Live Progress Preview
                FormSectionCard(
                    title = "Hedef ve Mevcut Birikim",
                    subtitle = "İlerleme oranınız canlı olarak hesaplanır",
                    icon = Icons.Filled.TrackChanges,
                    accentColor = accentColor,
                ) {
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = {
                            targetText = it
                            targetError = null
                        },
                        label = { Text("Hedef Tutar (${currency.symbol}) *") },
                        placeholder = { Text("Örn: 50000") },
                        singleLine = true,
                        isError = targetError != null,
                        supportingText = targetError?.let { msg -> { Text(msg) } },
                        shape = fieldShape,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("goal_target_input"),
                    )

                    OutlinedTextField(
                        value = currentText,
                        onValueChange = { currentText = it },
                        label = { Text("Mevcut Birikim (${currency.symbol})") },
                        singleLine = true,
                        shape = fieldShape,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("goal_current_input"),
                    )

                    if (parsedTarget > 0.0) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = accentColor.copy(alpha = 0.08f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        width = 1.dp,
                                        color = accentColor.copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "İlerleme Durumu",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = accentColor,
                                    )
                                    Text(
                                        text = "%$progressPercent",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = accentColor,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { progressRatio },
                                    color = accentColor,
                                    trackColor = accentColor.copy(alpha = 0.16f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                )
                                Text(
                                    text = if (remainingToGoal > 0.0) {
                                        "Hedefe kalan: ${maskedAmount(remainingToGoal, currency)}"
                                    } else {
                                        "Hedefinize şimdiden ulaştınız!"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Section 3: Target Date & Notes
                FormSectionCard(
                    title = "Hedef Tarih ve Notlar",
                    subtitle = "Opsiyonel hedef bitiş günü ve kişisel notlar",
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
                                .testTag("goal_date_btn"),
                            shape = fieldShape,
                        ) {
                            Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = targetDateEpochDay?.let { "Hedef Tarih: ${DateUtils.formatDateShort(it)}" }
                                    ?: "Hedef Tarih Seç (Opsiyonel)",
                            )
                        }
                        if (targetDateEpochDay != null) {
                            TextButton(onClick = { targetDateEpochDay = null }) {
                                Text("Kaldır")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Not (Opsiyonel)") },
                        placeholder = { Text("Örn: Her ay maaştan düzenli aktarılacak...") },
                        minLines = 2,
                        maxLines = 3,
                        shape = fieldShape,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            SheetBottomSaveBar(
                primaryLabel = if (editingGoal == null) "Hedefi Kaydet" else "Güncelle",
                onPrimaryClick = submitForm,
                primaryTestTag = "save_goal_btn",
                accentColor = accentColor,
                onDeleteClick = if (editingGoal != null && onDelete != null) {
                    { showDeleteDialog = true }
                } else {
                    null
                },
                deleteLabel = "Sil",
                deleteTestTag = "delete_goal_btn",
            )
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = DateUtils.epochDayToUtcMillis(
                targetDateEpochDay ?: (DateUtils.todayEpochDay() + 180L),
            ),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            targetDateEpochDay = DateUtils.millisUtcToEpochDay(millis)
                        }
                        showDatePicker = false
                    },
                ) {
                    Text("Seç")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("İptal")
                }
            },
        ) {
            DatePicker(state = state)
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

    if (showDeleteDialog && editingGoal != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Hedefi Sil", fontWeight = FontWeight.Bold) },
            text = {
                Text("\"${editingGoal.title}\" birikim hedefini kalıcı olarak silmek istediğinize emin misiniz?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDelete(editingGoal.id)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.testTag("confirm_delete_goal_btn"),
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
