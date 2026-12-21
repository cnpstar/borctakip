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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.InterestCalculator
import com.example.data.model.AmountInputMode
import com.example.data.model.AnnualExpenseCategory
import com.example.data.model.CreditCardStatementMode
import com.example.data.model.CustomTagItem
import com.example.data.model.DebtCategory
import com.example.data.model.KkdfDefaultMode
import com.example.data.model.PersonalizationPreferences
import com.example.data.model.PlanType
import com.example.data.model.TagUtils
import com.example.ui.components.accentColor
import com.example.ui.components.icon
import com.example.ui.theme.AmountBodyStyle
import com.example.ui.theme.LocalVadeColors
import java.util.Locale

private fun DebtCategory.prefersPrincipalWithInterest(): Boolean =
    this == DebtCategory.LOAN || this == DebtCategory.OVERDRAFT || this == DebtCategory.CASH_ADVANCE

private fun resolveKkdfDefault(mode: KkdfDefaultMode, category: DebtCategory): Boolean =
    when (mode) {
        KkdfDefaultMode.ALWAYS_ON -> category != DebtCategory.SUBSCRIPTION_BILL
        KkdfDefaultMode.ALWAYS_OFF -> false
        KkdfDefaultMode.AUTO_BY_CATEGORY -> InterestCalculator.defaultIncludeKkdfBsmv(category)
    }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddDebtSheet(
    initialCategory: DebtCategory,
    defaultReminderDays: Int,
    kkdfDefaultMode: KkdfDefaultMode = KkdfDefaultMode.AUTO_BY_CATEGORY,
    customTags: List<CustomTagItem> = emptyList(),
    favoriteInstitutions: List<String> = PersonalizationPreferences.DEFAULT_FAVORITE_INSTITUTIONS,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        institution: String,
        category: DebtCategory,
        planType: PlanType,
        amountValue: Double,
        amountInputMode: AmountInputMode,
        installmentCount: Int,
        firstDueDateEpochDay: Long,
        reminderDaysBefore: Int,
        tags: List<String>,
        notes: String,
        renewalCategory: AnnualExpenseCategory?,
        renewalDateEpochDay: Long?,
        renewalWarningDaysBefore: Int,
        principalAmount: Double,
        monthlyInterestRate: Double,
        includeKkdfBsmv: Boolean,
        originalTermMonths: Int,
        priorPaidInstallments: Int,
        creditCardStatementMode: CreditCardStatementMode,
        isAutoPay: Boolean,
    ) -> Unit,
) {
    val vade = LocalVadeColors.current
    val fieldShape = RoundedCornerShape(14.dp)

    var selectedCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    var selectedPlanType by remember(initialCategory) { mutableStateOf(initialCategory.defaultPlanType) }
    var creditCardStatementMode by remember { mutableStateOf(CreditCardStatementMode.PENDING_STATEMENT) }
    var title by remember { mutableStateOf("") }
    var institution by remember { mutableStateOf("") }
    var principalText by remember { mutableStateOf("") }
    var installmentAmountText by remember { mutableStateOf("") }
    var totalDebtAmountText by remember { mutableStateOf("") }
    var singleOrRecurringAmountText by remember { mutableStateOf("") }
    var amountMode by remember(initialCategory) {
        mutableStateOf(
            if (initialCategory.prefersPrincipalWithInterest()) {
                AmountInputMode.PRINCIPAL_WITH_INTEREST
            } else {
                AmountInputMode.PER_INSTALLMENT
            }
        )
    }
    var installmentCountText by remember(initialCategory) {
        mutableStateOf(
            when (initialCategory.defaultPlanType) {
                PlanType.INSTALLMENT -> "12"
                PlanType.MONTHLY_RECURRING -> "1"
                PlanType.SINGLE_DEADLINE -> "1"
            }
        )
    }
    var remainingCountText by remember { mutableStateOf("") }
    var monthlyInterestRateText by remember { mutableStateOf("") }
    var userEditedRate by remember { mutableStateOf(false) }
    var rateAutoSolved by remember { mutableStateOf(false) }
    var includeKkdfBsmv by remember(initialCategory, kkdfDefaultMode) {
        mutableStateOf(resolveKkdfDefault(kkdfDefaultMode, initialCategory))
    }

    var firstDueDateEpochDay by remember { mutableLongStateOf(DateUtils.todayEpochDay() + 7L) }
    var reminderDays by remember(defaultReminderDays) { mutableIntStateOf(defaultReminderDays) }
    var isAutoPay by remember { mutableStateOf(false) }
    var trackPolicyRenewal by remember { mutableStateOf(false) }
    var renewalCategory by remember { mutableStateOf(AnnualExpenseCategory.TRAFFIC_INSURANCE) }
    var renewalDateEpochDay by remember { mutableLongStateOf(DateUtils.addMonths(DateUtils.todayEpochDay() + 7L, 12)) }
    var renewalWarningDays by remember { mutableIntStateOf(AnnualExpenseCategory.TRAFFIC_INSURANCE.legalRenewalWindowDays) }
    var showRenewalDatePicker by remember { mutableStateOf(false) }
    var selectedTags by remember { mutableStateOf<List<String>>(emptyList()) }
    var customTagInput by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    var titleError by remember { mutableStateOf<String?>(null) }
    var amountError by remember { mutableStateOf<String?>(null) }
    var countError by remember { mutableStateOf<String?>(null) }
    var remainingError by remember { mutableStateOf<String?>(null) }

    val hasUnsavedChanges = title.isNotBlank() ||
        institution.isNotBlank() ||
        principalText.isNotBlank() ||
        installmentAmountText.isNotBlank() ||
        totalDebtAmountText.isNotBlank() ||
        singleOrRecurringAmountText.isNotBlank() ||
        monthlyInterestRateText.isNotBlank() ||
        remainingCountText.isNotBlank() ||
        notes.isNotBlank() ||
        customTagInput.isNotBlank() ||
        selectedTags.isNotEmpty() ||
        trackPolicyRenewal

    val requestClose: () -> Unit = {
        if (hasUnsavedChanges) showDiscardDialog = true else onDismiss()
    }

    val sheetState = rememberGuardedModalSheetState(
        hasUnsavedChanges = hasUnsavedChanges,
        onRequestConfirmDiscard = { showDiscardDialog = true },
    )

    val activeAmountText = when {
        selectedPlanType != PlanType.INSTALLMENT -> singleOrRecurringAmountText
        amountMode == AmountInputMode.PRINCIPAL_WITH_INTEREST -> principalText
        amountMode == AmountInputMode.PER_INSTALLMENT -> installmentAmountText
        else -> totalDebtAmountText
    }
    val parsedAmount = activeAmountText.replace(",", ".").trim().toDoubleOrNull() ?: 0.0
    val parsedPrincipalInput = principalText.replace(",", ".").trim().toDoubleOrNull() ?: 0.0
    val parsedTotalTerm = when (selectedPlanType) {
        PlanType.INSTALLMENT -> installmentCountText.trim().toIntOrNull()?.coerceIn(1, 240) ?: 1
        else -> 1
    }
    val parsedRemainingTerm = if (selectedPlanType == PlanType.INSTALLMENT && remainingCountText.isNotBlank()) {
        (remainingCountText.trim().toIntOrNull() ?: parsedTotalTerm).coerceIn(1, parsedTotalTerm)
    } else {
        parsedTotalTerm
    }
    val priorPaidCount = if (selectedPlanType == PlanType.INSTALLMENT) {
        (parsedTotalTerm - parsedRemainingTerm).coerceAtLeast(0)
    } else {
        0
    }
    val parsedMonthlyRate = monthlyInterestRateText.replace(",", ".").trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

    // Auto-solve nominal monthly interest rate in "Hazır Taksit" mode when principal + totalTerm + installment are given
    LaunchedEffect(
        selectedPlanType,
        amountMode,
        parsedPrincipalInput,
        parsedAmount,
        parsedTotalTerm,
        includeKkdfBsmv,
        userEditedRate,
    ) {
        if (selectedPlanType == PlanType.INSTALLMENT &&
            amountMode == AmountInputMode.PER_INSTALLMENT &&
            !userEditedRate &&
            parsedPrincipalInput > 0.0 &&
            parsedAmount > 0.0 &&
            parsedTotalTerm >= 1
        ) {
            val solved = InterestCalculator.solveMonthlyInterestRatePercent(
                principalAmount = parsedPrincipalInput,
                monthlyInstallment = parsedAmount,
                totalTermMonths = parsedTotalTerm,
                includeKkdfBsmv = includeKkdfBsmv,
            )
            if (solved != null) {
                monthlyInterestRateText = String.format(Locale.US, "%.2f", solved)
                rateAutoSolved = true
            }
        }
    }

    val forwardLoanSummary = remember(
        selectedPlanType,
        amountMode,
        parsedAmount,
        parsedMonthlyRate,
        parsedTotalTerm,
        parsedRemainingTerm,
        includeKkdfBsmv,
    ) {
        if (selectedPlanType == PlanType.INSTALLMENT &&
            amountMode == AmountInputMode.PRINCIPAL_WITH_INTEREST &&
            parsedAmount > 0.0
        ) {
            InterestCalculator.calculateForwardLoan(
                principalAmount = parsedAmount,
                monthlyInterestRatePercent = parsedMonthlyRate,
                totalTermMonths = parsedTotalTerm,
                remainingTermMonths = parsedRemainingTerm,
                includeKkdfBsmv = includeKkdfBsmv,
            )
        } else {
            null
        }
    }

    val reverseLoanSummary = remember(
        selectedPlanType,
        amountMode,
        parsedPrincipalInput,
        parsedMonthlyRate,
        parsedTotalTerm,
        parsedRemainingTerm,
        includeKkdfBsmv,
    ) {
        if (selectedPlanType == PlanType.INSTALLMENT &&
            amountMode != AmountInputMode.PRINCIPAL_WITH_INTEREST &&
            parsedPrincipalInput > 0.0 &&
            parsedMonthlyRate > 0.0
        ) {
            InterestCalculator.calculateForwardLoan(
                principalAmount = parsedPrincipalInput,
                monthlyInterestRatePercent = parsedMonthlyRate,
                totalTermMonths = parsedTotalTerm,
                remainingTermMonths = parsedRemainingTerm,
                includeKkdfBsmv = includeKkdfBsmv,
            )
        } else {
            null
        }
    }

    val revolvingPreview = remember(
        selectedCategory,
        selectedPlanType,
        parsedAmount,
        parsedMonthlyRate,
        includeKkdfBsmv,
    ) {
        if (selectedCategory != DebtCategory.SUBSCRIPTION_BILL &&
            selectedPlanType != PlanType.INSTALLMENT &&
            parsedAmount > 0.0 &&
            parsedMonthlyRate > 0.0
        ) {
            InterestCalculator.calculateRevolvingPreview(
                balance = parsedAmount,
                monthlyInterestRatePercent = parsedMonthlyRate,
                includeKkdfBsmv = includeKkdfBsmv,
            )
        } else {
            null
        }
    }

    val isCreditCardRecurring = selectedCategory == DebtCategory.CREDIT_CARD &&
        selectedPlanType == PlanType.MONTHLY_RECURRING
    val isCreditCardPendingMode = isCreditCardRecurring &&
        creditCardStatementMode == CreditCardStatementMode.PENDING_STATEMENT

    val effectiveMonthlyRate = InterestCalculator.effectiveMonthlyRatePercent(parsedMonthlyRate, includeKkdfBsmv)

    val previewPerMonth = when {
        isCreditCardPendingMode -> 0.0
        forwardLoanSummary != null -> forwardLoanSummary.monthlyInstallment
        selectedPlanType == PlanType.INSTALLMENT && amountMode == AmountInputMode.TOTAL_DEBT && parsedRemainingTerm > 0 ->
            parsedAmount / parsedRemainingTerm
        else -> parsedAmount
    }
    val previewTotal = when {
        isCreditCardPendingMode -> 0.0
        selectedPlanType == PlanType.MONTHLY_RECURRING -> parsedAmount
        forwardLoanSummary != null -> forwardLoanSummary.remainingRepayment
        selectedPlanType == PlanType.SINGLE_DEADLINE -> parsedAmount
        selectedPlanType == PlanType.INSTALLMENT && amountMode == AmountInputMode.TOTAL_DEBT -> parsedAmount
        else -> parsedAmount * parsedRemainingTerm
    }
    val previewMaturity = DateUtils.addMonths(firstDueDateEpochDay, (parsedRemainingTerm - 1).coerceAtLeast(0))

    val accentColor = selectedCategory.accentColor()
    val heroMetricLabel = when {
        isCreditCardPendingMode -> "Ekstre Durumu"
        selectedPlanType == PlanType.INSTALLMENT -> "Aylık Taksit"
        selectedPlanType == PlanType.SINGLE_DEADLINE -> "Tek Ödeme Tutarı"
        selectedCategory == DebtCategory.OVERDRAFT -> "Kullanılan Bakiye"
        else -> "Aylık Dönem Tutarı"
    }
    val heroMetricValue = when {
        isCreditCardPendingMode -> "Ekstre Bekleniyor"
        previewPerMonth > 0.0 -> DateUtils.formatCurrency(previewPerMonth)
        else -> "Tutar girin"
    }
    val heroSecondaryTag = when {
        selectedPlanType == PlanType.INSTALLMENT -> if (priorPaidCount > 0) {
            "$parsedRemainingTerm/$parsedTotalTerm Taksit"
        } else {
            "$parsedTotalTerm Ay Vade"
        }
        selectedPlanType == PlanType.MONTHLY_RECURRING -> "Süresiz Takip"
        else -> "Tek Ödeme"
    }

    val submitForm: () -> Unit = {
        var valid = true
        if (title.isBlank()) {
            titleError = "Lütfen borç veya kredi adını girin."
            valid = false
        }
        val amt = if (isCreditCardPendingMode) {
            0.0
        } else {
            activeAmountText.replace(",", ".").trim().toDoubleOrNull()
        }
        if (!isCreditCardPendingMode && (amt == null || amt <= 0.0)) {
            amountError = "Lütfen geçerli bir tutar girin."
            valid = false
        }
        val totalTerm = if (selectedPlanType == PlanType.INSTALLMENT) {
            installmentCountText.trim().toIntOrNull() ?: 0
        } else {
            1
        }
        if (selectedPlanType == PlanType.INSTALLMENT && totalTerm < 1) {
            countError = "Taksit sayısı en az 1 olmalıdır."
            valid = false
        }
        val remainingTerm = if (selectedPlanType == PlanType.INSTALLMENT && remainingCountText.isNotBlank()) {
            val rem = remainingCountText.trim().toIntOrNull() ?: 0
            if (rem < 1 || (totalTerm >= 1 && rem > totalTerm)) {
                remainingError = "1 ile $totalTerm arasında olmalıdır."
                valid = false
            }
            rem
        } else {
            totalTerm
        }
        if (valid && amt != null) {
            val combinedTags = selectedTags + TagUtils.parseTags(customTagInput)
            val principalToSave = when {
                isCreditCardPendingMode -> 0.0
                selectedCategory == DebtCategory.SUBSCRIPTION_BILL -> 0.0
                selectedPlanType == PlanType.INSTALLMENT && amountMode == AmountInputMode.PRINCIPAL_WITH_INTEREST -> amt
                else -> parsedPrincipalInput
            }
            val priorPaidToSave = if (selectedPlanType == PlanType.INSTALLMENT) {
                (totalTerm - remainingTerm).coerceAtLeast(0)
            } else {
                0
            }
            val rateToSave = if (selectedCategory == DebtCategory.SUBSCRIPTION_BILL) 0.0 else parsedMonthlyRate
            val kkdfToSave = if (selectedCategory == DebtCategory.SUBSCRIPTION_BILL) false else includeKkdfBsmv
            onSave(
                title,
                institution,
                selectedCategory,
                selectedPlanType,
                amt,
                amountMode,
                remainingTerm,
                firstDueDateEpochDay,
                reminderDays,
                combinedTags,
                notes,
                if (trackPolicyRenewal) renewalCategory else null,
                if (trackPolicyRenewal) renewalDateEpochDay else null,
                if (trackPolicyRenewal) renewalWarningDays else 0,
                principalToSave,
                rateToSave,
                kkdfToSave,
                totalTerm,
                priorPaidToSave,
                creditCardStatementMode,
                isAutoPay,
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = requestClose,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        BackHandler(enabled = hasUnsavedChanges) {
            showDiscardDialog = true
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SheetLiveHeroHeader(
                    title = "Yeni Ödeme Planı",
                    subtitle = "${selectedCategory.titleTr} • ${selectedPlanType.titleTr}",
                    icon = selectedCategory.icon(),
                    accentColor = accentColor,
                    liveMetricLabel = heroMetricLabel,
                    liveMetricValue = heroMetricValue,
                    liveSecondaryTag = heroSecondaryTag,
                    closeTestTag = "add_debt_close_btn",
                    onRequestClose = requestClose,
                )

                // Section 1: Category, Plan Type & Identity
                FormSectionCard(
                    title = "Tür ve Temel Bilgiler",
                    subtitle = "Kredi, taksitli ek hesap, kart veya düzenli fatura",
                    icon = Icons.Filled.AccountBalance,
                    accentColor = accentColor,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Borç Türü",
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
                                    selected = selectedCategory == cat,
                                    onClick = {
                                        selectedCategory = cat
                                        selectedPlanType = cat.defaultPlanType
                                        if (cat == DebtCategory.CREDIT_CARD) {
                                            creditCardStatementMode = CreditCardStatementMode.PENDING_STATEMENT
                                            amountError = null
                                        }
                                        if (cat == DebtCategory.SUBSCRIPTION_BILL) {
                                            monthlyInterestRateText = ""
                                            userEditedRate = false
                                            rateAutoSolved = false
                                        }
                                        includeKkdfBsmv = resolveKkdfDefault(kkdfDefaultMode, cat)
                                        amountMode = if (cat.prefersPrincipalWithInterest()) {
                                            AmountInputMode.PRINCIPAL_WITH_INTEREST
                                        } else {
                                            AmountInputMode.PER_INSTALLMENT
                                        }
                                        installmentCountText = when (cat.defaultPlanType) {
                                            PlanType.INSTALLMENT -> "12"
                                            else -> "1"
                                        }
                                        remainingCountText = ""
                                    },
                                    label = { Text(cat.shortTitleTr) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = cat.icon(),
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                    modifier = Modifier.testTag("sheet_cat_${cat.name.lowercase()}"),
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                    selected = selectedPlanType == pt,
                                    onClick = {
                                        selectedPlanType = pt
                                        if (pt != PlanType.INSTALLMENT) {
                                            installmentCountText = "1"
                                            remainingCountText = ""
                                        } else if ((installmentCountText.toIntOrNull() ?: 0) <= 1) {
                                            installmentCountText = "12"
                                        }
                                    },
                                    label = { Text(pt.titleTr) },
                                    modifier = Modifier.testTag("sheet_plan_${pt.name.lowercase()}"),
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
                        label = { Text("Borç / Kredi Adı *") },
                        placeholder = {
                            Text(
                                when (selectedCategory) {
                                    DebtCategory.LOAN -> "Örn: İhtiyaç Kredisi, Araç Kredisi"
                                    DebtCategory.OVERDRAFT -> "Örn: Garanti Taksitli Ek Hesap (KMH)"
                                    DebtCategory.CASH_ADVANCE -> "Örn: Taksitli Nakit Avans"
                                    DebtCategory.CREDIT_CARD -> "Örn: Bonus Kredi Kartı"
                                    DebtCategory.SUBSCRIPTION_BILL -> "Örn: Ev İnterneti, Aidat, Elektrik"
                                    DebtCategory.OTHER -> "Örn: Elden Borç, Senet"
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
                            .testTag("debt_title_input"),
                    )

                    OutlinedTextField(
                        value = institution,
                        onValueChange = { institution = it },
                        label = { Text("Banka / Kurum veya Kişi (Opsiyonel)") },
                        placeholder = { Text("Örn: İş Bankası, Akbank, Ziraat") },
                        singleLine = true,
                        shape = fieldShape,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("debt_institution_input"),
                    )

                    if (favoriteInstitutions.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            favoriteInstitutions.forEach { bank ->
                                val selected = institution.equals(bank, ignoreCase = true)
                                FilterChip(
                                    selected = selected,
                                    onClick = { institution = bank },
                                    label = { Text(bank) },
                                )
                            }
                        }
                    }
                }

                // Section 2: Amount & Term Calculation
                FormSectionCard(
                    title = if (selectedPlanType == PlanType.INSTALLMENT) "Tutar ve Vade Hesabı" else "Tutar Bilgisi",
                    subtitle = if (selectedCategory == DebtCategory.OVERDRAFT && selectedPlanType == PlanType.INSTALLMENT) {
                        "Taksitli Ek Hesap: toplam vade, kalan vade ve faiz ile otomatik hesap"
                    } else if (selectedPlanType == PlanType.INSTALLMENT) {
                        "Toplam vade ve kalan taksit sayısına göre ödeme planı oluştur"
                    } else {
                        "Ödeme tutarı ve dönem takibi"
                    },
                    icon = Icons.Filled.Payments,
                    accentColor = accentColor,
                ) {
                    if (selectedPlanType == PlanType.INSTALLMENT) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Hesaplama Yöntemi",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                AmountInputMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = amountMode == mode,
                                        onClick = {
                                            amountMode = mode
                                            amountError = null
                                            if (mode == AmountInputMode.PER_INSTALLMENT) {
                                                userEditedRate = false
                                            }
                                        },
                                        label = { Text(mode.titleTr) },
                                        modifier = Modifier.testTag("amount_mode_${mode.name.lowercase()}"),
                                    )
                                }
                            }
                        }
                    }

                    // Always keep Çekilen Ana Para pinned at the top for all Installment calculation modes
                    if (selectedPlanType == PlanType.INSTALLMENT) {
                        val isPrincipalPrimary = amountMode == AmountInputMode.PRINCIPAL_WITH_INTEREST
                        OutlinedTextField(
                            value = principalText,
                            onValueChange = {
                                principalText = it
                                if (isPrincipalPrimary) {
                                    amountError = null
                                }
                                if (amountMode == AmountInputMode.PER_INSTALLMENT) {
                                    userEditedRate = false
                                }
                            },
                            label = {
                                Text(
                                    if (isPrincipalPrimary) {
                                        "Çekilen Ana Para (₺) *"
                                    } else {
                                        "Çekilen Ana Para (₺) — Otomatik faiz hesabı için"
                                    }
                                )
                            },
                            placeholder = { Text("Örn: 100000") },
                            singleLine = true,
                            isError = isPrincipalPrimary && amountError != null,
                            supportingText = if (isPrincipalPrimary) {
                                amountError?.let { msg -> { Text(msg) } }
                            } else {
                                null
                            },
                            shape = fieldShape,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag(if (isPrincipalPrimary) "debt_amount_input" else "debt_principal_input"),
                        )
                    }

                    if (isCreditCardRecurring) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Ekstre Tutarı Durumu",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CreditCardStatementMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = creditCardStatementMode == mode,
                                        onClick = {
                                            creditCardStatementMode = mode
                                            amountError = null
                                        },
                                        label = { Text(mode.titleTr) },
                                        modifier = Modifier.testTag("cc_mode_${mode.name.lowercase()}"),
                                    )
                                }
                            }

                            if (isCreditCardPendingMode) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = vade.dueSoonContainer.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("cc_pending_info_card"),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(
                                                width = 1.dp,
                                                color = vade.dueSoon.copy(alpha = 0.35f),
                                                shape = RoundedCornerShape(14.dp),
                                            )
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ReceiptLong,
                                            contentDescription = null,
                                            tint = vade.dueSoon,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Text(
                                            text = "Tutar belli olmadan kaydedebilirsiniz. Kartınız 'Ekstre Bekleniyor' olarak eklenir; ekstre kesildiğinde gerçek tutarı girersiniz. Her ödeme sonrası sonraki ay otomatik açılır.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Separate input for Hazır Taksit / Toplam Tutar (when installment) or Single / Recurring amount
                    val showSecondaryAmountField = when {
                        isCreditCardPendingMode -> false
                        selectedPlanType == PlanType.INSTALLMENT && amountMode == AmountInputMode.PRINCIPAL_WITH_INTEREST -> false
                        else -> true
                    }
                    if (showSecondaryAmountField) {
                        val fieldValue = when {
                            selectedPlanType != PlanType.INSTALLMENT -> singleOrRecurringAmountText
                            amountMode == AmountInputMode.PER_INSTALLMENT -> installmentAmountText
                            else -> totalDebtAmountText
                        }
                        OutlinedTextField(
                            value = fieldValue,
                            onValueChange = { newVal ->
                                when {
                                    selectedPlanType != PlanType.INSTALLMENT -> singleOrRecurringAmountText = newVal
                                    amountMode == AmountInputMode.PER_INSTALLMENT -> {
                                        installmentAmountText = newVal
                                        userEditedRate = false
                                    }
                                    else -> totalDebtAmountText = newVal
                                }
                                amountError = null
                            },
                            label = {
                                Text(
                                    when {
                                        isCreditCardRecurring -> "Bu Ayın Kesilen Ekstre Tutarı (₺) *"
                                        selectedPlanType == PlanType.SINGLE_DEADLINE -> "Ödenecek Tutar (₺) *"
                                        selectedCategory == DebtCategory.OVERDRAFT && selectedPlanType == PlanType.MONTHLY_RECURRING ->
                                            "Kullanılan Ek Hesap Bakiyesi (₺) *"
                                        selectedCategory == DebtCategory.SUBSCRIPTION_BILL && selectedPlanType == PlanType.MONTHLY_RECURRING ->
                                            "Aylık Fatura / Abonelik Tutarı (₺) *"
                                        selectedPlanType == PlanType.MONTHLY_RECURRING -> "Aylık Dönem Tutarı (₺) *"
                                        amountMode == AmountInputMode.PER_INSTALLMENT -> "Aylık Taksit Tutarı (₺) *"
                                        priorPaidCount > 0 -> "Kalan Toplam Ödeme Tutarı (₺) *"
                                        else -> "Toplam Geri Ödeme Tutarı (₺) *"
                                    }
                                )
                            },
                            placeholder = { Text("Örn: 7500") },
                            singleLine = true,
                            isError = amountError != null,
                            supportingText = amountError?.let { msg -> { Text(msg) } }
                                ?: when {
                                    isCreditCardRecurring -> {
                                        { Text("Bu ay bu tutarla kaydedilir; ödediğinizde sonraki ay otomatik 'Ekstre Bekleniyor' olarak açılır.") }
                                    }
                                    selectedCategory == DebtCategory.SUBSCRIPTION_BILL && selectedPlanType == PlanType.MONTHLY_RECURRING -> {
                                        { Text("Her ödeme tamamlandığında sonraki ayın faturası otomatik eklenir.") }
                                    }
                                    selectedCategory == DebtCategory.OVERDRAFT && selectedPlanType == PlanType.MONTHLY_RECURRING -> {
                                        { Text("Güncel kullandığınız bakiye tutarını girin; yeni dönem isterseniz detaydan ekleyebilirsiniz.") }
                                    }
                                    else -> null
                                },
                            shape = fieldShape,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("debt_amount_input"),
                        )
                    }

                    if (selectedPlanType == PlanType.INSTALLMENT) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Toplam Vade / Taksit Sayısı (Ay)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf(3, 6, 12, 24, 36).forEach { preset ->
                                    FilterChip(
                                        selected = installmentCountText == preset.toString(),
                                        onClick = {
                                            installmentCountText = preset.toString()
                                            countError = null
                                            if (amountMode == AmountInputMode.PER_INSTALLMENT) {
                                                userEditedRate = false
                                            }
                                        },
                                        label = { Text("$preset Ay") },
                                        modifier = Modifier.testTag("vade_preset_$preset"),
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                OutlinedTextField(
                                    value = installmentCountText,
                                    onValueChange = {
                                        installmentCountText = it.filter { ch -> ch.isDigit() }
                                        countError = null
                                        if (amountMode == AmountInputMode.PER_INSTALLMENT) {
                                            userEditedRate = false
                                        }
                                    },
                                    label = { Text("Toplam Vade") },
                                    singleLine = true,
                                    isError = countError != null,
                                    supportingText = countError?.let { msg -> { Text(msg) } },
                                    shape = fieldShape,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("debt_installment_count_input"),
                                )

                                OutlinedTextField(
                                    value = remainingCountText,
                                    onValueChange = {
                                        remainingCountText = it.filter { ch -> ch.isDigit() }
                                        remainingError = null
                                    },
                                    label = { Text("Kalan Vade") },
                                    placeholder = { Text("$parsedTotalTerm") },
                                    singleLine = true,
                                    isError = remainingError != null,
                                    supportingText = remainingError?.let { msg -> { Text(msg) } }
                                        ?: if (priorPaidCount > 0) {
                                            { Text("$priorPaidCount taksit ödenmiş") }
                                        } else {
                                            null
                                        },
                                    shape = fieldShape,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("debt_remaining_count_input"),
                                )
                            }
                        }
                    }
                }

                // Section 3: Interest & Optional KKDF + BSMV (hidden for bills/subscriptions)
                if (selectedCategory != DebtCategory.SUBSCRIPTION_BILL) {
                    FormSectionCard(
                        title = "Faiz ve Vergi",
                        subtitle = when {
                            selectedPlanType == PlanType.INSTALLMENT && amountMode == AmountInputMode.PER_INSTALLMENT ->
                                "Ana para + vade + taksitten faizi otomatik bulur"
                            selectedPlanType == PlanType.INSTALLMENT && amountMode == AmountInputMode.PRINCIPAL_WITH_INTEREST ->
                                "Aylık faiz oranını girin; taksit tutarı anında hesaplanır"
                            else ->
                                "Ek hesap veya kredi kartı aylık faiz oranı (opsiyonel)"
                        },
                        icon = Icons.Filled.Percent,
                        accentColor = accentColor,
                    ) {
                        OutlinedTextField(
                            value = monthlyInterestRateText,
                            onValueChange = {
                                monthlyInterestRateText = it
                                userEditedRate = true
                                rateAutoSolved = false
                            },
                            label = { Text("Aylık Faiz Oranı (%)") },
                            placeholder = { Text("Örn: 3,99 (faizsiz ise boş bırakın)") },
                            singleLine = true,
                            shape = fieldShape,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            supportingText = {
                                Text(
                                    when {
                                        rateAutoSolved ->
                                            "Taksitten otomatik hesaplandı. Yanlışsa elle düzeltebilirsiniz."
                                        parsedMonthlyRate > 0.0 && includeKkdfBsmv ->
                                            "Vergiler dahil efektif aylık oran: ${InterestCalculator.formatPercent(effectiveMonthlyRate)}"
                                        parsedMonthlyRate > 0.0 ->
                                            "Aylık faiz oranı: ${InterestCalculator.formatPercent(parsedMonthlyRate)}"
                                        else ->
                                            "Faizsiz borçlar için boş bırakabilirsiniz."
                                    }
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("debt_interest_rate_input"),
                        )

                        if (selectedPlanType == PlanType.INSTALLMENT &&
                            amountMode == AmountInputMode.PER_INSTALLMENT &&
                            parsedPrincipalInput > 0.0 &&
                            parsedAmount > 0.0
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val solved = InterestCalculator.solveMonthlyInterestRatePercent(
                                        principalAmount = parsedPrincipalInput,
                                        monthlyInstallment = parsedAmount,
                                        totalTermMonths = parsedTotalTerm,
                                        includeKkdfBsmv = includeKkdfBsmv,
                                    )
                                    if (solved != null) {
                                        monthlyInterestRateText = String.format(Locale.US, "%.2f", solved)
                                        userEditedRate = false
                                        rateAutoSolved = true
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("solve_interest_from_installment_btn"),
                                shape = fieldShape,
                            ) {
                                Icon(Icons.Filled.Calculate, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Taksitten Faizi Otomatik Bul")
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { includeKkdfBsmv = !includeKkdfBsmv }
                                .testTag("debt_kkdf_bsmv_checkbox_row"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = includeKkdfBsmv,
                                onCheckedChange = { includeKkdfBsmv = it },
                                modifier = Modifier.testTag("debt_kkdf_bsmv_checkbox"),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "KKDF + BSMV vergilerini ekle (Opsiyonel)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        AnimatedVisibility(visible = includeKkdfBsmv) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "KKDF (%15) + BSMV (%15) aktif",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                    Text(
                                        text = if (parsedMonthlyRate > 0.0) {
                                            "Faiz üzerine toplam %30 vergi eklenir · Efektif aylık oran: ${InterestCalculator.formatPercent(effectiveMonthlyRate)}"
                                        } else {
                                            "İhtiyaç, taşıt ve KMH faizlerine %15 KKDF + %15 BSMV eklenir."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                            }
                        }
                    }
                }

                // Section 4: Date, Cost Breakdown & Reminder
                FormSectionCard(
                    title = "Tarih, Özet ve Hatırlatma",
                    subtitle = "Vade günü, canlı maliyet kırılımı ve erken bildirim",
                    icon = Icons.Filled.CalendarMonth,
                    accentColor = accentColor,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = when (selectedPlanType) {
                                PlanType.SINGLE_DEADLINE -> "Son Ödeme Tarihi (Deadline)"
                                PlanType.INSTALLMENT -> if (priorPaidCount > 0) "Sıradaki Kalan Taksit Tarihi" else "İlk Taksit Son Ödeme Tarihi"
                                PlanType.MONTHLY_RECURRING -> if (selectedCategory == DebtCategory.CREDIT_CARD) {
                                    "İlk Son Ödeme Tarihi"
                                } else {
                                    "Sıradaki Son Ödeme Tarihi"
                                }
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("debt_date_picker_btn"),
                            shape = fieldShape,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CalendarMonth,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = DateUtils.formatDateShort(firstDueDateEpochDay),
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                    }

                    if (parsedAmount > 0.0 || isCreditCardPendingMode) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = accentColor.copy(alpha = 0.08f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("add_debt_preview_card"),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        width = 1.dp,
                                        color = accentColor.copy(alpha = 0.24f),
                                        shape = RoundedCornerShape(16.dp),
                                    )
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "Plan ve Maliyet Özeti",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor,
                                )
                                Text(
                                    text = when {
                                        isCreditCardPendingMode ->
                                            "Aylık sürekli kredi kartı takibi • Ekstre Bekleniyor"
                                        isCreditCardRecurring && creditCardStatementMode == CreditCardStatementMode.CURRENT_KNOWN ->
                                            "Bu ayki ekstre: ${DateUtils.formatCurrency(parsedAmount)} • Ödendikçe sonraki ay açılır"
                                        selectedPlanType == PlanType.MONTHLY_RECURRING && selectedCategory == DebtCategory.OVERDRAFT ->
                                            "Aktif Ek Hesap bakiyesi: ${DateUtils.formatCurrency(parsedAmount)}"
                                        selectedPlanType == PlanType.MONTHLY_RECURRING && selectedCategory == DebtCategory.SUBSCRIPTION_BILL ->
                                            "Aylık düzenli ödeme: ${DateUtils.formatCurrency(parsedAmount)} • Ödendikçe sonraki ay eklenir"
                                        selectedPlanType == PlanType.MONTHLY_RECURRING ->
                                            "Aylık sürekli dönem: ${DateUtils.formatCurrency(parsedAmount)}"
                                        selectedPlanType == PlanType.SINGLE_DEADLINE ->
                                            "Tek ödeme: ${DateUtils.formatCurrency(previewTotal)} • Son tarih: ${DateUtils.formatDateShort(firstDueDateEpochDay)}"
                                        else ->
                                            "$parsedRemainingTerm taksit × ${DateUtils.formatCurrency(previewPerMonth)} = ${DateUtils.formatCurrency(previewTotal)}"
                                    },
                                    style = AmountBodyStyle,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )

                                if (priorPaidCount > 0) {
                                    val previewPriorPaidAmount = previewPerMonth * priorPaidCount
                                    Text(
                                        text = if (previewPriorPaidAmount > 0.0) {
                                            "Toplam $parsedTotalTerm ay vadeden önceki $priorPaidCount taksit (≈ ${DateUtils.formatCurrency(previewPriorPaidAmount, false)}) ödenmiş sayılır; yalnızca kalan $parsedRemainingTerm taksit eklenecek."
                                        } else {
                                            "Toplam $parsedTotalTerm ay vadeden önceki $priorPaidCount taksit ödenmiş sayılır; yalnızca kalan $parsedRemainingTerm taksit eklenecek."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accentColor,
                                    )
                                }

                                val activeLoanPreview = forwardLoanSummary ?: reverseLoanSummary
                                if (activeLoanPreview != null && activeLoanPreview.totalCostAllTerms > 0.01) {
                                    HorizontalDivider(color = accentColor.copy(alpha = 0.16f))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column {
                                            Text(
                                                text = "Ana Para",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                text = DateUtils.formatCurrency(activeLoanPreview.principalAmount, false),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = "Toplam Faiz",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                text = DateUtils.formatCurrency(activeLoanPreview.totalNetInterestAllTerms, false),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = vade.dueSoon,
                                            )
                                        }
                                        if (includeKkdfBsmv && activeLoanPreview.totalTaxAllTerms > 0.01) {
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = "KKDF + BSMV",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                Text(
                                                    text = DateUtils.formatCurrency(activeLoanPreview.totalTaxAllTerms, false),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = vade.overdue,
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "Tüm vade toplam geri ödeme: ${DateUtils.formatCurrency(activeLoanPreview.totalRepaymentAllTerms, false)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else if (revolvingPreview != null) {
                                    HorizontalDivider(color = accentColor.copy(alpha = 0.16f))
                                    Text(
                                        text = if (includeKkdfBsmv) {
                                            "Aylık tahmini faiz+vergi yükü: ${DateUtils.formatCurrency(revolvingPreview.monthlyTotalCost)} (Günlük ≈ ${DateUtils.formatCurrency(revolvingPreview.dailyTotalCost)})"
                                        } else {
                                            "Aylık tahmini faiz yükü: ${DateUtils.formatCurrency(revolvingPreview.monthlyNetInterest)} (Günlük ≈ ${DateUtils.formatCurrency(revolvingPreview.dailyTotalCost)})"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = vade.dueSoon,
                                    )
                                }

                                if (selectedPlanType == PlanType.INSTALLMENT) {
                                    Text(
                                        text = "Vade Bitiş Tarihi: ${DateUtils.formatDateShort(previewMaturity)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else if (selectedPlanType == PlanType.MONTHLY_RECURRING) {
                                    Text(
                                        text = "İlk Son Ödeme: ${DateUtils.formatDateShort(firstDueDateEpochDay)} · Süresiz takip",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Hatırlatma Bildirimi",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listOf(0 to "Aynı gün", 1 to "1 gün önce", 3 to "3 gün önce", 5 to "5 gün önce", 7 to "7 gün önce")
                                .forEach { (days, label) ->
                                    FilterChip(
                                        selected = reminderDays == days,
                                        onClick = { reminderDays = days },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag("reminder_days_$days"),
                                    )
                                }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Otomatik Ödeme Talimatı",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Bankadan otomatik çekilen ödemeleri ↻ simgesiyle işaretler",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = isAutoPay,
                                onCheckedChange = { isAutoPay = it },
                                modifier = Modifier.testTag("add_debt_autopay_switch"),
                            )
                        }
                    }
                }

                // Section 5: Policy Renewal, Tags & Notes
                FormSectionCard(
                    title = "Poliçe, Etiket ve Notlar",
                    subtitle = "Opsiyonel yenileme uyarısı ve maliyet gruplama",
                    icon = Icons.Filled.LocalOffer,
                    accentColor = accentColor,
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = 1.dp,
                                    color = if (trackPolicyRenewal) {
                                        accentColor.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.VerifiedUser,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Column {
                                        Text(
                                            text = "Poliçe / Yenileme Uyarısı Ekle",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "Kasko, trafik, DASK veya konut yenileme zamanı gelince uyarır",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Switch(
                                    checked = trackPolicyRenewal,
                                    onCheckedChange = { enabled ->
                                        trackPolicyRenewal = enabled
                                        if (enabled) {
                                            renewalDateEpochDay = DateUtils.addMonths(firstDueDateEpochDay, 12)
                                            if (selectedTags.isEmpty()) {
                                                selectedTags = listOf(renewalCategory.defaultTag)
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("debt_policy_renewal_switch"),
                                )
                            }

                            AnimatedVisibility(visible = trackPolicyRenewal) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    val policyTypes = listOf(
                                        AnnualExpenseCategory.TRAFFIC_INSURANCE,
                                        AnnualExpenseCategory.KASKO,
                                        AnnualExpenseCategory.DASK,
                                        AnnualExpenseCategory.HOME_FIRE_INSURANCE,
                                        AnnualExpenseCategory.INSPECTION,
                                        AnnualExpenseCategory.OTHER,
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        policyTypes.forEach { pType ->
                                            FilterChip(
                                                selected = renewalCategory == pType,
                                                onClick = {
                                                    renewalCategory = pType
                                                    renewalWarningDays = pType.legalRenewalWindowDays
                                                    if (selectedTags.isEmpty()) {
                                                        selectedTags = listOf(pType.defaultTag)
                                                    }
                                                },
                                                label = { Text("${pType.shortTitleTr} (${pType.legalRenewalWindowDays}g)") },
                                                modifier = Modifier.testTag("debt_policy_type_${pType.name.lowercase()}"),
                                            )
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.Top,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Gavel,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = renewalCategory.renewalRuleSummaryTr,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            )
                                        }
                                    }

                                    OutlinedButton(
                                        onClick = { showRenewalDatePicker = true },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("debt_renewal_date_btn"),
                                        shape = fieldShape,
                                    ) {
                                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Poliçe Bitiş Tarihi: ${DateUtils.formatDateShort(renewalDateEpochDay)}")
                                    }

                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        listOf(7, 10, 14, 15, 30, 60).forEach { days ->
                                            FilterChip(
                                                selected = renewalWarningDays == days,
                                                onClick = { renewalWarningDays = days },
                                                label = {
                                                    Text(
                                                        if (days == renewalCategory.legalRenewalWindowDays) "$days gün (Yasal)"
                                                        else "$days gün önce"
                                                    )
                                                },
                                                modifier = Modifier.testTag("debt_renewal_warn_$days"),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val mergedTags = remember(customTags) {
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

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        mergedTags.forEach { (tag, customMeta) ->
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
                                leadingIcon = customMeta?.let { meta ->
                                    {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(Color(meta.color.lightHex)),
                                        )
                                    }
                                },
                                label = { Text("#$tag") },
                                modifier = Modifier.testTag("debt_tag_${tag.lowercase()}"),
                            )
                        }
                    }

                    OutlinedTextField(
                        value = customTagInput,
                        onValueChange = { customTagInput = it },
                        label = { Text("Özel Etiket (Virgülle ayırabilirsiniz)") },
                        placeholder = { Text("Örn: Ofis, Tatil") },
                        singleLine = true,
                        shape = fieldShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("debt_custom_tag_input"),
                    )

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notlar (Opsiyonel)") },
                        placeholder = { Text("IBAN, sözleşme no veya hesap kesim günü notu...") },
                        minLines = 2,
                        maxLines = 3,
                        shape = fieldShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("debt_notes_input"),
                    )
                }
            }

            SheetBottomSaveBar(
                primaryLabel = "Ödeme Planını Kaydet",
                onPrimaryClick = submitForm,
                primaryTestTag = "save_debt_button",
                accentColor = accentColor,
            )
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateUtils.epochDayToUtcMillis(firstDueDateEpochDay),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            firstDueDateEpochDay = DateUtils.millisUtcToEpochDay(millis)
                        }
                        showDatePicker = false
                    },
                    modifier = Modifier.testTag("date_picker_confirm_btn"),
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

    if (showRenewalDatePicker) {
        val renewalPickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateUtils.epochDayToUtcMillis(renewalDateEpochDay),
        )
        DatePickerDialog(
            onDismissRequest = { showRenewalDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        renewalPickerState.selectedDateMillis?.let { millis ->
                            renewalDateEpochDay = DateUtils.millisUtcToEpochDay(millis)
                        }
                        showRenewalDatePicker = false
                    },
                    modifier = Modifier.testTag("renewal_date_picker_confirm_btn"),
                ) {
                    Text("Seç")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenewalDatePicker = false }) {
                    Text("İptal")
                }
            },
        ) {
            DatePicker(state = renewalPickerState)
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
