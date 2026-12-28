package com.example.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.MoneyMath
import com.example.data.model.AnnualExpenseCategory
import com.example.data.model.AnnualExpenseEntity
import com.example.data.model.AnnualRecurrence
import com.example.data.model.TagUtils
import com.example.ui.components.maskedCurrency
import com.example.ui.screens.policyIcon
import com.example.ui.theme.AmountBodyStyle
import com.example.ui.theme.LocalVadeColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddAnnualExpenseSheet(
    editingExpense: AnnualExpenseEntity? = null,
    initialCategory: AnnualExpenseCategory = AnnualExpenseCategory.TRAFFIC_INSURANCE,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        category: AnnualExpenseCategory,
        recurrence: AnnualRecurrence,
        amount: Double,
        installmentCount: Int,
        companyName: String,
        nextDueDateEpochDay: Long,
        warningDaysBefore: Int,
        tags: List<String>,
        notes: String,
        syncInstallmentsToDebts: Boolean,
        firstInstallmentDueDateEpochDay: Long,
    ) -> Unit,
    onDelete: ((Long) -> Unit)? = null,
) {
    val vade = LocalVadeColors.current
    val accentColor = MaterialTheme.colorScheme.tertiary
    val fieldShape = RoundedCornerShape(14.dp)

    val initialCat = editingExpense?.category ?: initialCategory
    val initialAmountStr = remember(editingExpense?.id) {
        editingExpense?.amount?.let {
            if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString()
        }.orEmpty()
    }
    val initialDateDay = remember(editingExpense?.id) {
        editingExpense?.nextDueDateEpochDay ?: DateUtils.addMonths(DateUtils.todayEpochDay(), 12)
    }
    val initialInstallments = remember(editingExpense?.id) {
        editingExpense?.safeInstallmentCount ?: 1
    }
    val initialCompany = remember(editingExpense?.id) {
        editingExpense?.companyName.orEmpty()
    }

    var category by remember(editingExpense?.id, initialCategory) { mutableStateOf(initialCat) }
    var recurrence by remember(editingExpense?.id, initialCategory) {
        mutableStateOf(editingExpense?.recurrence ?: initialCat.defaultRecurrence)
    }
    var title by remember(editingExpense?.id, initialCategory) {
        mutableStateOf(editingExpense?.title ?: initialCat.titleTr)
    }
    var companyName by remember(editingExpense?.id) { mutableStateOf(initialCompany) }
    var amountText by remember(editingExpense?.id) { mutableStateOf(initialAmountStr) }
    var installmentCount by remember(editingExpense?.id) { mutableIntStateOf(initialInstallments) }
    var customInstallmentText by remember(editingExpense?.id) {
        mutableStateOf(
            if (initialInstallments !in listOf(1, 2, 3, 4, 6, 9, 12)) {
                initialInstallments.toString()
            } else {
                ""
            }
        )
    }
    var syncInstallmentsToDebts by remember(editingExpense?.id) { mutableStateOf(false) }
    var firstInstallmentDueDateEpochDay by remember(editingExpense?.id) {
        mutableLongStateOf(DateUtils.todayEpochDay() + 30L)
    }
    var nextDueDateEpochDay by remember(editingExpense?.id) { mutableLongStateOf(initialDateDay) }
    var warningDaysBefore by remember(editingExpense?.id, initialCategory) {
        mutableIntStateOf(editingExpense?.effectiveWarningDays ?: initialCat.legalRenewalWindowDays)
    }
    val initialTags = remember(editingExpense?.id, initialCategory) {
        if (editingExpense != null) {
            TagUtils.parseTags(editingExpense.tags)
        } else {
            listOf(initialCat.defaultTag)
        }
    }
    var selectedTags by remember(editingExpense?.id, initialCategory) { mutableStateOf(initialTags) }
    var customTagInput by remember { mutableStateOf("") }
    var notes by remember(editingExpense?.id) { mutableStateOf(editingExpense?.notes.orEmpty()) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showFirstInstDatePicker by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    var titleError by remember { mutableStateOf<String?>(null) }
    var amountError by remember { mutableStateOf<String?>(null) }

    val hasUnsavedChanges = if (editingExpense == null) {
        amountText.isNotBlank() ||
            companyName.isNotBlank() ||
            installmentCount != 1 ||
            notes.isNotBlank() ||
            customTagInput.isNotBlank() ||
            selectedTags != listOf(category.defaultTag) ||
            title != category.titleTr
    } else {
        title != editingExpense.title ||
            category != editingExpense.category ||
            recurrence != editingExpense.recurrence ||
            amountText != initialAmountStr ||
            installmentCount != initialInstallments ||
            companyName != initialCompany ||
            nextDueDateEpochDay != initialDateDay ||
            warningDaysBefore != editingExpense.effectiveWarningDays ||
            selectedTags != initialTags ||
            notes != editingExpense.notes ||
            customTagInput.isNotBlank()
    }

    val requestClose: () -> Unit = {
        if (hasUnsavedChanges) showDiscardDialog = true else onDismiss()
    }

    val sheetState = rememberGuardedModalSheetState(
        hasUnsavedChanges = hasUnsavedChanges,
        onRequestConfirmDiscard = { showDiscardDialog = true },
    )

    val parsedAmount = DateUtils.parseTurkishDouble(amountText) ?: 0.0
    val safeInst = installmentCount.coerceIn(1, 24)
    val perInstallment = if (parsedAmount > 0.0 && safeInst > 1) {
        MoneyMath.round2Double(MoneyMath.div(MoneyMath.bd(parsedAmount), MoneyMath.bd(safeInst.toDouble())))
    } else {
        parsedAmount
    }
    val previewAnnual = parsedAmount * recurrence.cyclesPerYear
    val previewMonthlyReserve = previewAnnual / 12.0
    val daysRemaining = DateUtils.daysUntil(nextDueDateEpochDay, DateUtils.todayEpochDay())
    val reminderTriggerDate = nextDueDateEpochDay - warningDaysBefore.toLong()

    val submitForm: () -> Unit = {
        var valid = true
        if (title.isBlank()) {
            titleError = "Lütfen poliçe / gider başlığını girin."
            valid = false
        }
        val amt = DateUtils.parseTurkishDouble(amountText)
        if (amt == null || amt <= 0.0) {
            amountError = "Lütfen geçerli bir poliçe tutarı girin."
            valid = false
        }
        if (valid && amt != null) {
            val extraTags = TagUtils.parseTags(customTagInput)
            onSave(
                title,
                category,
                recurrence,
                amt,
                safeInst,
                companyName.trim(),
                nextDueDateEpochDay,
                warningDaysBefore,
                selectedTags + extraTags,
                notes,
                editingExpense == null && syncInstallmentsToDebts && safeInst > 1,
                firstInstallmentDueDateEpochDay,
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
                    title = if (editingExpense == null) "Yeni Poliçe / Sigorta" else "Poliçeyi Düzenle",
                    subtitle = "Trafik, Kasko, DASK, Yangın ve yasal yenileme takibi",
                    icon = category.policyIcon(),
                    accentColor = accentColor,
                    liveMetricLabel = if (safeInst > 1) "Taksit Başına Ödeme" else "Aylık Yenileme Yedeği",
                    liveMetricValue = when {
                        parsedAmount <= 0.0 -> "Tutar girin"
                        safeInst > 1 -> "$safeInst × ${maskedCurrency(perInstallment, false)}"
                        else -> "${maskedCurrency(previewMonthlyReserve, false)} / ay"
                    },
                    liveSecondaryTag = "${category.shortTitleTr} · ${warningDaysBefore}g uyarı",
                    closeTestTag = "add_annual_close_btn",
                    onRequestClose = requestClose,
                )

                // Section 1: Product Type, Statutory Rule & Company
                FormSectionCard(
                    title = "Ürün Tipi ve Kanuni Kural",
                    subtitle = "Bitişten önceki yasal yenileme süresi otomatik ayarlanır",
                    icon = Icons.Filled.VerifiedUser,
                    accentColor = accentColor,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnnualExpenseCategory.CORE_INSURANCE_CATEGORIES.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                pair.forEach { cat ->
                                    val isSelected = category == cat
                                    Surface(
                                        onClick = {
                                            category = cat
                                            recurrence = cat.defaultRecurrence
                                            warningDaysBefore = cat.legalRenewalWindowDays
                                            if (editingExpense == null) {
                                                title = cat.titleTr
                                                selectedTags = listOf(cat.defaultTag)
                                            }
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (isSelected) {
                                            accentColor.copy(alpha = 0.16f)
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(14.dp))
                                            .border(
                                                width = if (isSelected) 1.5.dp else 1.dp,
                                                color = if (isSelected) accentColor else MaterialTheme.colorScheme.outlineVariant,
                                                shape = RoundedCornerShape(14.dp),
                                            )
                                            .testTag("annual_cat_${cat.name.lowercase(Locale.US)}"),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(
                                                imageVector = cat.policyIcon(),
                                                contentDescription = null,
                                                tint = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Column {
                                                Text(
                                                    text = cat.shortTitleTr,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                                    color = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "${cat.legalRenewalWindowDays} gün önce",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Text(
                        text = "Diğer Yıllık Giderler",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AnnualExpenseCategory.OTHER_ANNUAL_CATEGORIES.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = {
                                    category = cat
                                    recurrence = cat.defaultRecurrence
                                    warningDaysBefore = cat.legalRenewalWindowDays
                                    if (editingExpense == null) {
                                        title = cat.titleTr
                                        selectedTags = listOf(cat.defaultTag)
                                    }
                                },
                                label = { Text("${cat.shortTitleTr} (${cat.legalRenewalWindowDays}g)") },
                                modifier = Modifier.testTag("annual_cat_${cat.name.lowercase(Locale.US)}"),
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("annual_legal_rule_banner"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.28f),
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Gavel,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Kanuni Erken Yenileme Süresi: ${category.legalRenewalWindowDays} gün önce",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Text(
                                    text = category.renewalRuleSummaryTr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = {
                            title = it
                            titleError = null
                        },
                        label = { Text("Poliçe / Gider Başlığı *") },
                        singleLine = true,
                        isError = titleError != null,
                        supportingText = titleError?.let { msg -> { Text(msg) } },
                        shape = fieldShape,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("annual_title_input"),
                    )

                    OutlinedTextField(
                        value = companyName,
                        onValueChange = { companyName = it },
                        label = { Text("Sigorta Şirketi / Acente (Opsiyonel)") },
                        placeholder = { Text("Örn: Anadolu Sigorta, Allianz, Aksigorta") },
                        singleLine = true,
                        shape = fieldShape,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("annual_company_input"),
                    )
                }

                // Section 2: Policy Cost & Installment Count
                FormSectionCard(
                    title = "Poliçe Tutarı ve Taksit Sayısı",
                    subtitle = "Ne kadara ve kaç taksitle yaptırdığınız",
                    icon = Icons.Filled.Payments,
                    accentColor = accentColor,
                ) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = {
                            amountText = it
                            amountError = null
                        },
                        label = {
                            Text(
                                if (recurrence == AnnualRecurrence.SEMI_ANNUAL) {
                                    "Dönemlik Toplam Tutar (6 Aylık ₺) *"
                                } else {
                                    "Toplam Poliçe Tutarı (₺) *"
                                }
                            )
                        },
                        placeholder = { Text("Örn: 18000") },
                        singleLine = true,
                        isError = amountError != null,
                        supportingText = amountError?.let { msg -> { Text(msg) } },
                        shape = fieldShape,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("annual_amount_input"),
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Kaç Taksitle Yaptırdınız?",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val presetInstallments = listOf(1, 2, 3, 4, 6, 9, 12)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            presetInstallments.forEach { count ->
                                FilterChip(
                                    selected = installmentCount == count && customInstallmentText.isBlank(),
                                    onClick = {
                                        installmentCount = count
                                        customInstallmentText = ""
                                    },
                                    label = { Text(if (count == 1) "Peşin (1)" else "$count Taksit") },
                                    modifier = Modifier.testTag("annual_inst_$count"),
                                )
                            }
                        }
                        OutlinedTextField(
                            value = customInstallmentText,
                            onValueChange = { raw ->
                                val digits = raw.filter { it.isDigit() }.take(2)
                                customInstallmentText = digits
                                val parsed = digits.toIntOrNull()
                                if (parsed != null && parsed in 1..24) {
                                    installmentCount = parsed
                                }
                            },
                            label = { Text("Özel Taksit Sayısı (1–24, opsiyonel)") },
                            placeholder = { Text("Örn: 8") },
                            singleLine = true,
                            shape = fieldShape,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("annual_inst_custom_input"),
                        )
                    }

                    if (parsedAmount > 0.0) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = accentColor.copy(alpha = 0.09f),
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
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = if (safeInst > 1) {
                                        "$safeInst Taksit Özeti"
                                    } else {
                                        "Peşin Ödeme Özeti"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor,
                                )
                                Text(
                                    text = if (safeInst > 1) {
                                        "Taksit başına: ${maskedCurrency(perInstallment, false)} (Toplam ${maskedCurrency(parsedAmount, false)})"
                                    } else {
                                        "Toplam tutar: ${maskedCurrency(parsedAmount, false)}"
                                    },
                                    style = AmountBodyStyle,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Gelecek yenileme için aylık yedek: ${maskedCurrency(previewMonthlyReserve, false)} / ay (Yıllık: ${maskedCurrency(previewAnnual, false)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = editingExpense == null && safeInst > 1) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(
                                    width = 1.dp,
                                    color = if (syncInstallmentsToDebts) accentColor.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Taksitleri Borçlar / Takvime de Ekle",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "$safeInst aylık taksit ödemesini otomatik olarak Borçlar sekmesine oluşturur",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Switch(
                                    checked = syncInstallmentsToDebts,
                                    onCheckedChange = { syncInstallmentsToDebts = it },
                                    modifier = Modifier.testTag("annual_sync_debt_switch"),
                                )
                            }
                            if (syncInstallmentsToDebts) {
                                OutlinedButton(
                                    onClick = { showFirstInstDatePicker = true },
                                    shape = fieldShape,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("İlk Taksit Tarihi: ${DateUtils.formatDateShort(firstInstallmentDueDateEpochDay)}")
                                }
                            }
                        }
                    }
                }

                // Section 3: Policy Expiry Date & Statutory Reminder
                FormSectionCard(
                    title = "Poliçe Bitiş Tarihi ve Hatırlatıcı",
                    subtitle = "Kanuni yenileme süresi gelince otomatik bildirim",
                    icon = Icons.Filled.NotificationsActive,
                    accentColor = accentColor,
                ) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("annual_date_btn"),
                        shape = fieldShape,
                    ) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Poliçe Bitiş Tarihi: ${DateUtils.formatDateShort(nextDueDateEpochDay)}")
                    }

                    Text(
                        text = when {
                            daysRemaining < 0 -> "Süresi ${-daysRemaining} gün geçmiş"
                            daysRemaining == 0L -> "Poliçe bugün sona eriyor!"
                            else -> "Bitişe $daysRemaining gün kaldı · Hatırlatma başlangıcı: ${DateUtils.formatDateShort(reminderTriggerDate)}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (daysRemaining <= warningDaysBefore) vade.dueSoon else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium,
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Bitişten Kaç Gün Önce Hatırlatılsın?",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val windowOptions = listOf(7, 14, 15, 30, 45, 60)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            windowOptions.forEach { days ->
                                val isLegalDefault = days == category.legalRenewalWindowDays
                                FilterChip(
                                    selected = warningDaysBefore == days,
                                    onClick = { warningDaysBefore = days },
                                    label = {
                                        Text(if (isLegalDefault) "$days gün (Kanuni)" else "$days gün")
                                    },
                                    modifier = Modifier.testTag("annual_warn_days_$days"),
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnnualRecurrence.entries.forEach { rec ->
                            FilterChip(
                                selected = recurrence == rec,
                                onClick = { recurrence = rec },
                                label = { Text(rec.titleTr) },
                                modifier = Modifier.testTag("annual_rec_${rec.name.lowercase(Locale.US)}"),
                            )
                        }
                    }
                }

                // Section 4: Tags & Notes
                FormSectionCard(
                    title = "Etiketler ve Notlar",
                    subtitle = "Plaka, poliçe no veya maliyet grubu (#Araba, #Ev vb.)",
                    icon = Icons.Filled.LocalOffer,
                    accentColor = accentColor,
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        TagUtils.PRESET_TAGS.forEach { tag ->
                            val active = selectedTags.any { it.equals(tag, ignoreCase = true) }
                            FilterChip(
                                selected = active,
                                onClick = {
                                    selectedTags = if (active) {
                                        selectedTags.filterNot { it.equals(tag, ignoreCase = true) }
                                    } else {
                                        selectedTags + tag
                                    }
                                },
                                label = { Text("#$tag") },
                            )
                        }
                    }

                    OutlinedTextField(
                        value = customTagInput,
                        onValueChange = { customTagInput = it },
                        label = { Text("Özel Etiket (Opsiyonel)") },
                        placeholder = { Text("Örn: Yazlık, Motor") },
                        singleLine = true,
                        shape = fieldShape,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notlar (Opsiyonel)") },
                        placeholder = { Text("Poliçe no, plaka, acente telefonu vb.") },
                        minLines = 2,
                        maxLines = 3,
                        shape = fieldShape,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            SheetBottomSaveBar(
                primaryLabel = if (editingExpense == null) "Poliçeyi Kaydet" else "Poliçeyi Güncelle",
                onPrimaryClick = submitForm,
                primaryTestTag = "save_annual_btn",
                accentColor = accentColor,
                onDeleteClick = if (editingExpense != null && onDelete != null) {
                    { showDeleteDialog = true }
                } else {
                    null
                },
                deleteLabel = "Sil",
                deleteTestTag = "delete_annual_btn",
            )
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateUtils.epochDayToUtcMillis(nextDueDateEpochDay),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            nextDueDateEpochDay = DateUtils.millisUtcToEpochDay(millis)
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

    if (showFirstInstDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateUtils.epochDayToUtcMillis(firstInstallmentDueDateEpochDay),
        )
        DatePickerDialog(
            onDismissRequest = { showFirstInstDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            firstInstallmentDueDateEpochDay = DateUtils.millisUtcToEpochDay(millis)
                        }
                        showFirstInstDatePicker = false
                    },
                ) { Text("Seç") }
            },
            dismissButton = {
                TextButton(onClick = { showFirstInstDatePicker = false }) { Text("İptal") }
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

    if (showDeleteDialog && editingExpense != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Poliçeyi Sil", fontWeight = FontWeight.Bold) },
            text = {
                Text("\"${editingExpense.title}\" kaydını kalıcı olarak silmek istediğinize emin misiniz?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDelete(editingExpense.id)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.testTag("confirm_delete_annual_btn"),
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
