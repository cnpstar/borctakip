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
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LaptopMac
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Work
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.FinanceAnalyticsEngine
import com.example.data.model.ExchangeRateState
import com.example.data.model.IncomeCategory
import com.example.data.model.IncomeEntity
import com.example.data.model.IncomeFrequency
import com.example.ui.components.maskedCurrency
import com.example.ui.components.maskedEur
import com.example.ui.components.maskedGoldGrams
import com.example.ui.components.maskedQuarterGold
import com.example.ui.components.maskedUsd
import com.example.ui.theme.AmountBodyStyle
import com.example.ui.theme.LocalVadeColors
import java.util.Locale

fun IncomeCategory.icon(): ImageVector = when (this) {
    IncomeCategory.SALARY -> Icons.Filled.Work
    IncomeCategory.RENT -> Icons.Filled.Home
    IncomeCategory.FREELANCE -> Icons.Filled.LaptopMac
    IncomeCategory.INVESTMENT -> Icons.Filled.TrendingUp
    IncomeCategory.BONUS -> Icons.Filled.CardGiftcard
    IncomeCategory.OTHER -> Icons.Filled.AttachMoney
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddIncomeSheet(
    initialCategory: IncomeCategory,
    editingIncome: IncomeEntity? = null,
    exchangeRateState: ExchangeRateState,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        source: String,
        category: IncomeCategory,
        frequency: IncomeFrequency,
        amount: Double,
        dateEpochDay: Long,
        notes: String,
    ) -> Unit,
    onDelete: ((Long) -> Unit)? = null,
) {
    val vade = LocalVadeColors.current
    val accentColor = vade.paid
    val fieldShape = RoundedCornerShape(14.dp)

    val initialAmountStr = remember(editingIncome?.id) {
        editingIncome?.amount?.let { amt ->
            if (amt == amt.toLong().toDouble()) amt.toLong().toString() else amt.toString()
        }.orEmpty()
    }
    val initialDateDay = remember(editingIncome?.id) {
        editingIncome?.dateEpochDay ?: DateUtils.todayEpochDay()
    }

    var selectedCategory by remember(editingIncome?.id, initialCategory) {
        mutableStateOf(editingIncome?.category ?: initialCategory)
    }
    var selectedFrequency by remember(editingIncome?.id, initialCategory) {
        mutableStateOf(editingIncome?.frequency ?: initialCategory.defaultFrequency)
    }
    var title by remember(editingIncome?.id) {
        mutableStateOf(editingIncome?.title.orEmpty())
    }
    var source by remember(editingIncome?.id) {
        mutableStateOf(editingIncome?.source.orEmpty())
    }
    var amountText by remember(editingIncome?.id) {
        mutableStateOf(initialAmountStr)
    }
    var dateEpochDay by remember(editingIncome?.id) {
        mutableLongStateOf(initialDateDay)
    }
    var notes by remember(editingIncome?.id) {
        mutableStateOf(editingIncome?.notes.orEmpty())
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    var titleError by remember { mutableStateOf<String?>(null) }
    var amountError by remember { mutableStateOf<String?>(null) }

    val hasUnsavedChanges = if (editingIncome == null) {
        title.isNotBlank() || source.isNotBlank() || amountText.isNotBlank() || notes.isNotBlank()
    } else {
        title != editingIncome.title ||
            source != editingIncome.source ||
            selectedCategory != editingIncome.category ||
            selectedFrequency != editingIncome.frequency ||
            amountText != initialAmountStr ||
            dateEpochDay != initialDateDay ||
            notes != editingIncome.notes
    }

    val requestClose: () -> Unit = {
        if (hasUnsavedChanges) showDiscardDialog = true else onDismiss()
    }

    val sheetState = rememberGuardedModalSheetState(
        hasUnsavedChanges = hasUnsavedChanges,
        onRequestConfirmDiscard = { showDiscardDialog = true },
    )

    val parsedAmount = DateUtils.parseTurkishDouble(amountText) ?: 0.0

    val submitForm: () -> Unit = {
        var valid = true
        if (title.isBlank()) {
            titleError = "Lütfen gelir adını girin."
            valid = false
        }
        val amt = DateUtils.parseTurkishDouble(amountText)
        if (amt == null || amt <= 0.0) {
            amountError = "Lütfen geçerli bir tutar girin."
            valid = false
        }
        if (valid && amt != null) {
            onSave(
                title,
                source,
                selectedCategory,
                selectedFrequency,
                amt,
                dateEpochDay,
                notes,
            )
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
                    title = if (editingIncome == null) "Yeni Gelir Ekle" else "Geliri Düzenle",
                    subtitle = "Maaş, kira, ek iş veya tek seferlik gelirleriniz",
                    icon = selectedCategory.icon(),
                    accentColor = accentColor,
                    liveMetricLabel = if (selectedFrequency == IncomeFrequency.MONTHLY_RECURRING) {
                        "Aylık Düzenli Gelir"
                    } else {
                        "Tek Seferlik Gelir"
                    },
                    liveMetricValue = if (parsedAmount > 0.0) {
                        maskedCurrency(parsedAmount, false)
                    } else {
                        "₺0"
                    },
                    liveSecondaryTag = selectedCategory.shortTitleTr,
                    closeTestTag = "add_income_close_btn",
                    onRequestClose = requestClose,
                )

                // Section 1: Category & Frequency
                FormSectionCard(
                    title = "Gelir Türü ve Sıklık",
                    subtitle = selectedFrequency.subtitleTr,
                    icon = Icons.Filled.Category,
                    accentColor = accentColor,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IncomeCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = {
                                    selectedCategory = cat
                                    if (editingIncome == null) {
                                        selectedFrequency = cat.defaultFrequency
                                    }
                                },
                                label = { Text(cat.shortTitleTr) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = cat.icon(),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                modifier = Modifier.testTag("income_cat_${cat.name.lowercase(Locale.US)}"),
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IncomeFrequency.entries.forEach { freq ->
                            FilterChip(
                                selected = selectedFrequency == freq,
                                onClick = { selectedFrequency = freq },
                                label = { Text(freq.titleTr) },
                                modifier = Modifier.testTag("income_freq_${freq.name.lowercase(Locale.US)}"),
                            )
                        }
                    }
                }

                // Section 2: Title, Source & Amount + Live FX/Gold
                FormSectionCard(
                    title = "Gelir Detayı ve Tutar",
                    subtitle = "Gelir adı, kaynak ve net tutar",
                    icon = Icons.Filled.AccountBalanceWallet,
                    accentColor = accentColor,
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = {
                            title = it
                            titleError = null
                        },
                        label = { Text("Gelir Adı *") },
                        placeholder = {
                            Text(
                                when (selectedCategory) {
                                    IncomeCategory.SALARY -> "Örn: Aylık Maaş"
                                    IncomeCategory.RENT -> "Örn: Kadıköy Daire Kirası"
                                    IncomeCategory.FREELANCE -> "Örn: Tasarım / Danışmanlık Projesi"
                                    IncomeCategory.INVESTMENT -> "Örn: Temettü / Mevduat Getirisi"
                                    IncomeCategory.BONUS -> "Örn: Yıl Sonu Primi"
                                    IncomeCategory.OTHER -> "Örn: Ek Gelir"
                                }
                            )
                        },
                        singleLine = true,
                        isError = titleError != null,
                        supportingText = titleError?.let { msg -> { Text(msg) } },
                        shape = fieldShape,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("income_title_input"),
                    )

                    OutlinedTextField(
                        value = source,
                        onValueChange = { source = it },
                        label = { Text("Kaynak / Kurum veya Kiracı (Opsiyonel)") },
                        placeholder = { Text("Örn: Şirket Adı, Kiracı Adı") },
                        singleLine = true,
                        shape = fieldShape,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("income_source_input"),
                    )

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = {
                            amountText = it
                            amountError = null
                        },
                        label = { Text("Tutar (₺) *") },
                        placeholder = { Text("Örn: 65000") },
                        singleLine = true,
                        isError = amountError != null,
                        supportingText = amountError?.let { msg -> { Text(msg) } },
                        shape = fieldShape,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("income_amount_input"),
                    )

                    if (parsedAmount > 0.0 && (exchangeRateState.hasRates || exchangeRateState.hasGoldRate)) {
                        val usdVal = exchangeRateState.usdToTry?.takeIf { it > 0.0 }?.let { parsedAmount / it }
                        val eurVal = exchangeRateState.eurToTry?.takeIf { it > 0.0 }?.let { parsedAmount / it }
                        val goldGrams = exchangeRateState.goldGramTry?.takeIf { it > 0.0 }?.let { parsedAmount / it }
                        val goldQuarters = exchangeRateState.goldQuarterTry?.takeIf { it > 0.0 }?.let { parsedAmount / it }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = vade.paidContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        width = 1.dp,
                                        color = accentColor.copy(alpha = 0.25f),
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "Güncel Döviz & Altın Karşılığı",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor,
                                )
                                if (usdVal != null && eurVal != null) {
                                    Text(
                                        text = "${maskedUsd(usdVal)}  •  ${maskedEur(eurVal)}",
                                        style = AmountBodyStyle,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                if (goldGrams != null && goldQuarters != null) {
                                    Text(
                                        text = "${maskedGoldGrams(goldGrams)} Altın  •  ${maskedQuarterGold(goldQuarters)} Altın",
                                        style = AmountBodyStyle,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                            }
                        }
                    }
                }

                // Section 3: Date & Notes
                FormSectionCard(
                    title = "Tarih ve Notlar",
                    subtitle = if (selectedFrequency == IncomeFrequency.MONTHLY_RECURRING) {
                        "Her ay yatış günü ve açıklama"
                    } else {
                        "Gelir tarihi ve ek notlar"
                    },
                    icon = Icons.Filled.CalendarMonth,
                    accentColor = accentColor,
                ) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("income_date_picker_btn"),
                        shape = fieldShape,
                    ) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (selectedFrequency == IncomeFrequency.MONTHLY_RECURRING) {
                                "Yatış Tarihi: ${DateUtils.formatDateShort(dateEpochDay)}"
                            } else {
                                "Gelir Tarihi: ${DateUtils.formatDateShort(dateEpochDay)}"
                            },
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notlar (Opsiyonel)") },
                        placeholder = { Text("Örn: Prim dahil net tutar, yan haklar...") },
                        minLines = 2,
                        maxLines = 3,
                        shape = fieldShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("income_notes_input"),
                    )
                }
            }

            SheetBottomSaveBar(
                primaryLabel = if (editingIncome == null) "Geliri Kaydet" else "Değişiklikleri Kaydet",
                onPrimaryClick = submitForm,
                primaryTestTag = "save_income_btn",
                accentColor = accentColor,
                onDeleteClick = if (editingIncome != null && onDelete != null) {
                    { showDeleteDialog = true }
                } else {
                    null
                },
                deleteLabel = "Sil",
                deleteTestTag = "delete_income_btn",
            )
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

    if (showDeleteDialog && editingIncome != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Geliri Sil", fontWeight = FontWeight.Bold) },
            text = {
                Text("\"${editingIncome.title}\" gelir kaydını kalıcı olarak silmek istediğinize emin misiniz?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDelete(editingIncome.id)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.testTag("confirm_delete_income_btn"),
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
