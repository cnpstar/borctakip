package com.example.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.DebtEditRequest
import com.example.data.DebtRestructuringEngine
import com.example.data.ScheduleRestructureMode
import com.example.data.model.AmountInputMode
import com.example.data.model.CustomTagItem
import com.example.data.model.DebtCategory
import com.example.data.model.DebtWithInstallments
import com.example.data.model.PersonalizationPreferences
import com.example.data.model.PlanType
import com.example.data.model.TagUtils
import com.example.ui.components.accentColor
import com.example.ui.components.icon
import com.example.ui.components.maskedCurrency
import com.example.ui.theme.LocalVadeColors
import java.util.Locale

private val REMINDER_DAY_OPTIONS = listOf(0, 1, 3, 5, 7)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditDebtSheet(
    debtWithInstallments: DebtWithInstallments,
    customTags: List<CustomTagItem> = emptyList(),
    favoriteInstitutions: List<String> = PersonalizationPreferences.DEFAULT_FAVORITE_INSTITUTIONS,
    onDismiss: () -> Unit,
    onSave: (Long, DebtEditRequest) -> Unit,
) {
    val debt = debtWithInstallments.debt
    val vade = LocalVadeColors.current
    val existingPaidCount = remember(debtWithInstallments) {
        debtWithInstallments.sortedInstallments.count { it.isPaid }
    }
    val existingUnpaid = remember(debtWithInstallments) {
        debtWithInstallments.sortedInstallments.filter { !it.isPaid }
    }
    val initialTags = remember(debt.id, debt.tags) { TagUtils.parseTags(debt.tags) }

    // Metadata state
    var title by remember(debt.id) { mutableStateOf(debt.title) }
    var institution by remember(debt.id) { mutableStateOf(debt.institution) }
    var category by remember(debt.id) { mutableStateOf(debt.category) }
    var planType by remember(debt.id) { mutableStateOf(debt.planType) }
    var reminderDays by remember(debt.id) { mutableIntStateOf(debt.reminderDaysBefore) }
    var isAutoPay by remember(debt.id) { mutableStateOf(debt.isAutoPay) }
    var tagsText by remember(debt.id) { mutableStateOf(initialTags.joinToString(", ")) }
    var notes by remember(debt.id) { mutableStateOf(debt.notes) }

    // Schedule restructuring state
    var updateSchedule by remember(debt.id) { mutableStateOf(false) }
    var preservePaidInstallments by remember(debt.id) { mutableStateOf(true) }
    var amountInputMode by remember(debt.id) { mutableStateOf(AmountInputMode.TOTAL_DEBT) }

    val defaultUnpaidCount = existingUnpaid.size.coerceAtLeast(1)
    val defaultRemainingAmount = existingUnpaid.sumOf { it.amount }.takeIf { it > 0.0 } ?: debt.totalAmount
    val defaultFirstUnpaidEpochDay = existingUnpaid.firstOrNull()?.dueDateEpochDay ?: debt.firstDueDateEpochDay

    var scheduleAmountText by remember(debt.id) { mutableStateOf(formatEditNumber(defaultRemainingAmount)) }
    var scheduleCountText by remember(debt.id) { mutableStateOf(defaultUnpaidCount.toString()) }
    var scheduleFirstDueEpochDay by remember(debt.id) { mutableLongStateOf(defaultFirstUnpaidEpochDay) }
    val initialPrincipalText = remember(debt.id) {
        if (debt.principalAmount > 0.0) formatEditNumber(debt.principalAmount) else ""
    }
    val initialRateText = remember(debt.id) {
        if (debt.monthlyInterestRate > 0.0) formatEditNumber(debt.monthlyInterestRate) else ""
    }
    val initialOriginalTermText = remember(debt.id) {
        if (debt.originalTermMonths > 0) debt.originalTermMonths.toString() else ""
    }
    val initialPriorPaidText = remember(debt.id) {
        if (debt.priorPaidInstallments > 0) debt.priorPaidInstallments.toString() else ""
    }
    var principalText by remember(debt.id) { mutableStateOf(initialPrincipalText) }
    var monthlyRateText by remember(debt.id) { mutableStateOf(initialRateText) }
    var includeKkdfBsmv by remember(debt.id) { mutableStateOf(debt.includeKkdfBsmv) }
    var originalTermText by remember(debt.id) { mutableStateOf(initialOriginalTermText) }
    var priorPaidText by remember(debt.id) { mutableStateOf(initialPriorPaidText) }

    var showDatePicker by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    val activeMode = when {
        !updateSchedule -> ScheduleRestructureMode.METADATA_ONLY
        preservePaidInstallments -> ScheduleRestructureMode.PRESERVE_PAID_REBUILD_UNPAID
        else -> ScheduleRestructureMode.FULL_REBUILD
    }

    val isPrincipalAsScheduleAmount = updateSchedule &&
        planType == PlanType.INSTALLMENT &&
        amountInputMode == AmountInputMode.PRINCIPAL_WITH_INTEREST

    val parsedScheduleAmount = DateUtils.parseTurkishDouble(scheduleAmountText) ?: 0.0
    val parsedScheduleCount = scheduleCountText.trim().toIntOrNull()?.coerceIn(1, 240) ?: 1
    val parsedMonthlyRate = DateUtils.parseTurkishDecimal(monthlyRateText)?.coerceAtLeast(0.0) ?: 0.0
    val parsedPrincipal = if (isPrincipalAsScheduleAmount) {
        parsedScheduleAmount.coerceAtLeast(0.0)
    } else {
        DateUtils.parseTurkishDouble(principalText)?.coerceAtLeast(0.0) ?: 0.0
    }
    val parsedOriginalTerm = originalTermText.trim().toIntOrNull()?.coerceAtLeast(0) ?: 0
    val parsedPriorPaid = priorPaidText.trim().toIntOrNull()?.coerceAtLeast(0) ?: 0

    val previewPlan = remember(
        debtWithInstallments,
        title,
        institution,
        category,
        planType,
        reminderDays,
        isAutoPay,
        tagsText,
        notes,
        activeMode,
        parsedScheduleAmount,
        amountInputMode,
        parsedScheduleCount,
        scheduleFirstDueEpochDay,
        parsedPrincipal,
        parsedMonthlyRate,
        includeKkdfBsmv,
        parsedOriginalTerm,
        parsedPriorPaid,
    ) {
        DebtRestructuringEngine.buildPlan(
            existing = debtWithInstallments,
            request = DebtEditRequest(
                title = title.ifBlank { debt.title },
                institution = institution,
                category = category,
                planType = planType,
                reminderDaysBefore = reminderDays,
                isAutoPay = isAutoPay,
                tags = parseTagInput(tagsText),
                notes = notes,
                renewalCategory = debt.renewalCategoryEnum,
                renewalDateEpochDay = debt.renewalDateEpochDay,
                renewalWarningDaysBefore = debt.renewalWarningDaysBefore,
                principalAmount = parsedPrincipal,
                monthlyInterestRate = parsedMonthlyRate,
                includeKkdfBsmv = includeKkdfBsmv,
                originalTermMonths = parsedOriginalTerm,
                priorPaidInstallments = parsedPriorPaid,
                restructureMode = activeMode,
                scheduleAmountValue = parsedScheduleAmount,
                amountInputMode = amountInputMode,
                scheduleInstallmentCount = parsedScheduleCount,
                scheduleFirstDueDateEpochDay = scheduleFirstDueEpochDay,
            ),
        )
    }

    val previewRemainingAmount = if (updateSchedule) {
        previewPlan.newUnpaidInstallments.sumOf { it.amount }
    } else {
        debtWithInstallments.remainingTotal
    }

    val hasUnsavedChanges = title != debt.title ||
        institution != debt.institution ||
        category != debt.category ||
        planType != debt.planType ||
        reminderDays != debt.reminderDaysBefore ||
        isAutoPay != debt.isAutoPay ||
        tagsText != initialTags.joinToString(", ") ||
        notes != debt.notes ||
        principalText != initialPrincipalText ||
        monthlyRateText != initialRateText ||
        includeKkdfBsmv != debt.includeKkdfBsmv ||
        originalTermText != initialOriginalTermText ||
        priorPaidText != initialPriorPaidText ||
        updateSchedule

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

    val accent = category.accentColor()

    ModalBottomSheet(
        onDismissRequest = requestClose,
        sheetState = sheetState,
        dragHandle = null,
    ) {
        BackHandler(enabled = hasUnsavedChanges) {
            showDiscardDialog = true
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SheetLiveHeroHeader(
                    title = "Borcu Düzenle",
                    subtitle = debt.title,
                    icon = Icons.Filled.Edit,
                    accentColor = accent,
                    liveMetricLabel = if (updateSchedule) "Yeni Kalan Ödeme Toplamı" else "Mevcut Kalan Borç",
                    liveMetricValue = maskedCurrency(previewRemainingAmount),
                    liveSecondaryTag = when (activeMode) {
                        ScheduleRestructureMode.METADATA_ONLY -> "Taksitler Korunur"
                        ScheduleRestructureMode.PRESERVE_PAID_REBUILD_UNPAID ->
                            "$existingPaidCount Ödenen Korunur · ${previewPlan.newUnpaidInstallments.size} Kalan"
                        ScheduleRestructureMode.FULL_REBUILD ->
                            "Tümü Yenilenir (${previewPlan.newUnpaidInstallments.size} taksit)"
                    },
                    closeTestTag = "edit_debt_close_btn",
                    onRequestClose = requestClose,
                )

                // Section 1: Basic Info
                FormSectionCard(
                    title = "Temel Bilgiler & Kategori",
                    subtitle = "Ad, kurum, kategori, etiketler ve hatırlatma",
                    icon = Icons.Filled.Edit,
                    accentColor = accent,
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = {
                            title = it
                            errorMessage = null
                        },
                        label = { Text("Borç / Kredi Adı") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_debt_title_input"),
                    )

                    OutlinedTextField(
                        value = institution,
                        onValueChange = { institution = it },
                        label = { Text("Banka / Kurum (İsteğe bağlı)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_debt_institution_input"),
                    )

                    if (favoriteInstitutions.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            favoriteInstitutions.forEach { bank ->
                                FilterChip(
                                    selected = institution.equals(bank, ignoreCase = true),
                                    onClick = { institution = bank },
                                    label = { Text(bank) },
                                )
                            }
                        }
                    }

                    Text(
                        text = "Kategori",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DebtCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat.shortTitleTr) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = cat.icon(),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                modifier = Modifier.testTag("edit_debt_cat_${cat.name.lowercase(Locale.US)}"),
                            )
                        }
                    }

                    OutlinedTextField(
                        value = tagsText,
                        onValueChange = { tagsText = it },
                        label = { Text("Etiketler (virgülle ayırın)") },
                        placeholder = { Text("Örn: ev, araç, eğitim") },
                        leadingIcon = { Icon(Icons.Filled.Tag, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_debt_tags_input"),
                    )

                    val quickTags = remember(customTags) {
                        val customMap = customTags.associateBy { it.name.lowercase(Locale.forLanguageTag("tr-TR")) }
                        val ordered = LinkedHashMap<String, CustomTagItem?>()
                        customTags.forEach { ordered[it.name] = it }
                        TagUtils.PRESET_TAGS.forEach { preset ->
                            val key = preset.lowercase(Locale.forLanguageTag("tr-TR"))
                            if (!customMap.containsKey(key)) {
                                ordered[preset] = null
                            }
                        }
                        ordered.entries.toList()
                    }
                    val currentParsedTags = parseTagInput(tagsText)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        quickTags.forEach { (tag, meta) ->
                            val active = currentParsedTags.any { it.equals(tag, ignoreCase = true) }
                            FilterChip(
                                selected = active,
                                onClick = {
                                    val updated = if (active) {
                                        currentParsedTags.filterNot { it.equals(tag, ignoreCase = true) }
                                    } else {
                                        currentParsedTags + tag
                                    }
                                    tagsText = updated.joinToString(", ")
                                },
                                leadingIcon = meta?.let { custom ->
                                    {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(Color(custom.color.lightHex)),
                                        )
                                    }
                                },
                                label = { Text("#$tag") },
                            )
                        }
                    }

                    Text(
                        text = "Hatırlatma (Son ödemeden kaç gün önce)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        REMINDER_DAY_OPTIONS.forEach { days ->
                            FilterChip(
                                selected = reminderDays == days,
                                onClick = { reminderDays = days },
                                label = { Text(if (days == 0) "Son gün" else "$days gün önce") },
                                leadingIcon = if (reminderDays == days) {
                                    {
                                        Icon(
                                            imageVector = Icons.Filled.Notifications,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                } else null,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Otomatik Ödeme Talimatı",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Hesaptan otomatik çekilen borçları ↻ simgesiyle işaretler",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = isAutoPay,
                            onCheckedChange = { isAutoPay = it },
                            modifier = Modifier.testTag("edit_debt_autopay_switch"),
                        )
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notlar") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_debt_notes_input"),
                    )
                }

                // Section 2: Interest, Principal & Schedule Restructuring
                FormSectionCard(
                    title = "Tutar, Vade & Taksit Planı",
                    subtitle = "Faiz / anapara bilgilerini güncelleyin veya taksit planını yeniden yapılandırın",
                    icon = Icons.Filled.Payments,
                    accentColor = MaterialTheme.colorScheme.primary,
                ) {
                    if (category != DebtCategory.SUBSCRIPTION_BILL) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (!isPrincipalAsScheduleAmount) {
                                OutlinedTextField(
                                    value = principalText,
                                    onValueChange = { principalText = it },
                                    label = { Text("Anapara (₺)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            OutlinedTextField(
                                value = monthlyRateText,
                                onValueChange = { monthlyRateText = it },
                                label = { Text("Aylık Faiz (%)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "KKDF + BSMV (%30 vergi) dahil et",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            Switch(
                                checked = includeKkdfBsmv,
                                onCheckedChange = { includeKkdfBsmv = it },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tutar, Vade veya Faiz Planını Güncelle",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = if (updateSchedule) {
                                    "Taksit planı yeni tutar ve vadeye göre yeniden hesaplanacak"
                                } else {
                                    "Kapalı: Mevcut taksit tutarları korunur; meta veriler, anapara ve faiz güncellenir"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = updateSchedule,
                            onCheckedChange = { enabled ->
                                updateSchedule = enabled
                                if (enabled && scheduleAmountText.isBlank()) {
                                    scheduleAmountText = formatEditNumber(defaultRemainingAmount)
                                }
                            },
                            modifier = Modifier.testTag("edit_debt_restructure_switch"),
                        )
                    }

                    AnimatedVisibility(visible = updateSchedule) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (existingPaidCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (preservePaidInstallments) {
                                        vade.paidContainer.copy(alpha = 0.55f)
                                    } else {
                                        vade.overdueContainer.copy(alpha = 0.65f)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .border(
                                                width = 1.dp,
                                                color = if (preservePaidInstallments) {
                                                    vade.paid.copy(alpha = 0.35f)
                                                } else {
                                                    vade.overdue.copy(alpha = 0.45f)
                                                },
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
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Ödenmiş $existingPaidCount taksiti koru (Önerilen)",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Text(
                                                    text = if (preservePaidInstallments) {
                                                        "Ödenen taksitlere dokunulmaz; yalnızca kalan ödenmemiş taksitler güncellenir."
                                                    } else {
                                                        "Dikkat: Ödenmiş $existingPaidCount taksit de silinip tüm plan sıfırdan oluşturulur!"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            Switch(
                                                checked = preservePaidInstallments,
                                                onCheckedChange = { preserve ->
                                                    preservePaidInstallments = preserve
                                                    if (preserve) {
                                                        scheduleAmountText = formatEditNumber(defaultRemainingAmount)
                                                        scheduleCountText = defaultUnpaidCount.toString()
                                                        scheduleFirstDueEpochDay = defaultFirstUnpaidEpochDay
                                                    } else {
                                                        scheduleAmountText = formatEditNumber(debt.totalAmount)
                                                        scheduleCountText = debt.installmentCount.coerceAtLeast(1).toString()
                                                        scheduleFirstDueEpochDay = debt.firstDueDateEpochDay
                                                    }
                                                },
                                                modifier = Modifier.testTag("edit_debt_preserve_paid_switch"),
                                            )
                                        }
                                        if (!preservePaidInstallments) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.WarningAmber,
                                                    contentDescription = null,
                                                    tint = vade.overdue,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Text(
                                                    text = "Ödeme geçmişi sıfırlanacaktır.",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = vade.overdue,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Text(
                                text = "Ödeme Planı Tipi",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PlanType.entries.forEach { pt ->
                                    FilterChip(
                                        selected = planType == pt,
                                        onClick = { planType = pt },
                                        label = { Text(pt.titleTr) },
                                        modifier = Modifier.testTag("edit_debt_plan_${pt.name.lowercase(Locale.US)}"),
                                    )
                                }
                            }

                            if (planType == PlanType.INSTALLMENT) {
                                Text(
                                    text = "Tutar Hesaplama Yöntemi",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    AmountInputMode.entries
                                        .filter { it != AmountInputMode.CUSTOM_SCHEDULE }
                                        .forEach { mode ->
                                            FilterChip(
                                                selected = amountInputMode == mode,
                                                onClick = { amountInputMode = mode },
                                                label = { Text(mode.titleTr) },
                                                modifier = Modifier.testTag("edit_debt_amt_mode_${mode.name.lowercase(Locale.US)}"),
                                            )
                                        }
                                }
                            }

                            val amountFieldLabel = when {
                                planType != PlanType.INSTALLMENT -> "Tutar (₺)"
                                amountInputMode == AmountInputMode.PRINCIPAL_WITH_INTEREST ->
                                    if (preservePaidInstallments && existingPaidCount > 0) "Kalan Anapara Tutarı (₺)" else "Çekilen Anapara Tutarı (₺)"
                                amountInputMode == AmountInputMode.PER_INSTALLMENT -> "Aylık Taksit Tutarı (₺)"
                                else ->
                                    if (preservePaidInstallments && existingPaidCount > 0) "Kalan Toplam Borç (₺)" else "Toplam Borç Tutarı (₺)"
                            }

                            OutlinedTextField(
                                value = scheduleAmountText,
                                onValueChange = {
                                    scheduleAmountText = it
                                    errorMessage = null
                                },
                                label = { Text(amountFieldLabel) },
                                suffix = { Text("₺") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("edit_debt_amount_input"),
                            )

                            if (planType != PlanType.SINGLE_DEADLINE) {
                                OutlinedTextField(
                                    value = scheduleCountText,
                                    onValueChange = {
                                        scheduleCountText = it.filter { ch -> ch.isDigit() }
                                        errorMessage = null
                                    },
                                    label = {
                                        Text(
                                            if (preservePaidInstallments && existingPaidCount > 0) {
                                                "Kalan Ödenmemiş Taksit Sayısı"
                                            } else {
                                                "Toplam Taksit / Dönem Sayısı"
                                            }
                                        )
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("edit_debt_count_input"),
                                )
                            }

                            if (planType == PlanType.INSTALLMENT) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    OutlinedTextField(
                                        value = originalTermText,
                                        onValueChange = { originalTermText = it.filter { ch -> ch.isDigit() } },
                                        label = { Text("Orijinal Toplam Vade") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                    OutlinedTextField(
                                        value = priorPaidText,
                                        onValueChange = { priorPaidText = it.filter { ch -> ch.isDigit() } },
                                        label = { Text("Uygulama Öncesi Ödenen") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showDatePicker = true }
                                    .testTag("edit_debt_first_date_btn"),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            width = 1.dp,
                                            color = MaterialTheme.colorScheme.outline,
                                            shape = RoundedCornerShape(14.dp),
                                        )
                                        .padding(horizontal = 14.dp, vertical = 14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text(
                                            text = if (preservePaidInstallments && existingPaidCount > 0) {
                                                "İlk Kalan Taksit Tarihi"
                                            } else {
                                                "İlk Ödeme Tarihi"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = DateUtils.formatDateShort(scheduleFirstDueEpochDay),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Filled.CalendarMonth,
                                        contentDescription = "Tarih seç",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }

                            if (previewPlan.newUnpaidInstallments.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Info,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        val firstNewAmt = previewPlan.newUnpaidInstallments.first().amount
                                        val lastNewAmt = previewPlan.newUnpaidInstallments.last().amount
                                        Text(
                                            text = "Önizleme: ${previewPlan.newUnpaidInstallments.size} yeni taksit " +
                                                "(ilk: ${maskedCurrency(firstNewAmt)}, son: ${maskedCurrency(lastNewAmt)}). " +
                                                "Kuruş farkı son taksite otomatik dengelenir.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("edit_debt_error_text"),
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
            }

            SheetBottomSaveBar(
                primaryLabel = "Değişiklikleri Kaydet",
                primaryTestTag = "edit_debt_save_btn",
                accentColor = accent,
                onPrimaryClick = {
                    val cleanTitle = title.trim()
                    if (cleanTitle.isEmpty()) {
                        errorMessage = "Lütfen borç veya kredi adını girin."
                        return@SheetBottomSaveBar
                    }
                    if (updateSchedule) {
                        val amt = DateUtils.parseTurkishDouble(scheduleAmountText)
                        if (amt == null || amt <= 0.0) {
                            errorMessage = "Lütfen geçerli bir tutar girin."
                            return@SheetBottomSaveBar
                        }
                        if (planType != PlanType.SINGLE_DEADLINE) {
                            val cnt = scheduleCountText.trim().toIntOrNull()
                            if (cnt == null || cnt < 1) {
                                errorMessage = "Taksit sayısı en az 1 olmalıdır."
                                return@SheetBottomSaveBar
                            }
                        }
                    }
                    onSave(
                        debt.id,
                        DebtEditRequest(
                            title = cleanTitle,
                            institution = institution.trim(),
                            category = category,
                            planType = planType,
                            reminderDaysBefore = reminderDays,
                            isAutoPay = isAutoPay,
                            tags = parseTagInput(tagsText),
                            notes = notes.trim(),
                            renewalCategory = debt.renewalCategoryEnum,
                            renewalDateEpochDay = debt.renewalDateEpochDay,
                            renewalWarningDaysBefore = debt.renewalWarningDaysBefore,
                            principalAmount = parsedPrincipal,
                            monthlyInterestRate = parsedMonthlyRate,
                            includeKkdfBsmv = includeKkdfBsmv,
                            originalTermMonths = parsedOriginalTerm,
                            priorPaidInstallments = parsedPriorPaid,
                            restructureMode = activeMode,
                            scheduleAmountValue = parsedScheduleAmount,
                            amountInputMode = amountInputMode,
                            scheduleInstallmentCount = parsedScheduleCount,
                            scheduleFirstDueDateEpochDay = scheduleFirstDueEpochDay,
                        ),
                    )
                },
            )
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateUtils.epochDayToUtcMillis(scheduleFirstDueEpochDay),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            scheduleFirstDueEpochDay = DateUtils.millisUtcToEpochDay(millis)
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
}

private fun parseTagInput(raw: String): List<String> =
    raw.split(",", ";", "#")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()

private fun formatEditNumber(value: Double): String {
    return if (kotlin.math.abs(value - value.toLong().toDouble()) < 0.0001) {
        value.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
    }
}
