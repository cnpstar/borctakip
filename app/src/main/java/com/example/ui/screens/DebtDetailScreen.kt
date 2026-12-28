package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.mutableIntStateOf
import com.example.data.DateUtils
import com.example.data.InterestCalculator
import com.example.data.model.AnnualExpenseCategory
import com.example.data.model.DebtCategory
import com.example.data.model.DebtWithInstallments
import com.example.data.model.ExchangeRateState
import com.example.data.model.InstallmentEditPatch
import com.example.data.model.InstallmentEntity
import com.example.data.model.VaultItemEntity
import com.example.ui.components.EditArchivedRatesDialog
import com.example.ui.sheets.BulkEditInstallmentsSheet
import com.example.ui.components.HistoricalRateComparisonSection
import com.example.ui.components.PolicyRenewalMiniBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.accentColor
import com.example.ui.components.icon
import com.example.ui.components.maskedCurrency
import com.example.ui.components.vadeEntrance
import com.example.ui.components.vadePressScale
import com.example.ui.components.vadeTapScale
import com.example.ui.theme.AmountBodyStyle
import com.example.ui.theme.AmountTitleStyle
import com.example.ui.theme.LocalVadeColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtDetailScreen(
    debtWithInstallments: DebtWithInstallments,
    exchangeRateState: ExchangeRateState,
    onBack: () -> Unit,
    onEditDebt: () -> Unit,
    onToggleInstallmentPaid: (Long, Boolean) -> Unit,
    onUpdateInstallment: (Long, Double, Long, Boolean) -> Unit,
    onUpdateInstallmentsBatch: (Long, List<InstallmentEditPatch>) -> Unit = { _, _ -> },
    onUpdateDebtRenewal: (Long, AnnualExpenseCategory?, Long?, Int) -> Unit,
    onUpdateDebtInterest: (Long, Double, Double, Boolean, Int, Int) -> Unit,
    onUpdateDebtArchiveRates: (Long, Long?, Double?, Double?, Double?, Double?) -> Unit,
    onSetDebtArchived: (Long, Boolean) -> Unit,
    onAddNextRecurringCycle: (Long) -> Unit,
    onDeleteDebt: (Long) -> Unit,
    linkedVaultItems: List<VaultItemEntity> = emptyList(),
    showVaultModule: Boolean = true,
    onCopyVaultItem: (VaultItemEntity) -> Unit = {},
    onLinkNewVaultItem: (Long) -> Unit = {},
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState? = null,
) {
    BackHandler(onBack = onBack)

    val debt = debtWithInstallments.debt
    val installments = debtWithInstallments.sortedInstallments
    val vade = LocalVadeColors.current
    val catColor = debt.category.accentColor()
    val costBreakdown = remember(debtWithInstallments) {
        InterestCalculator.computeDebtCostBreakdown(debtWithInstallments)
    }

    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    var showEditRenewalDialog by rememberSaveable { mutableStateOf(false) }
    var showEditInterestDialog by rememberSaveable { mutableStateOf(false) }
    var showEditArchiveRatesDialog by rememberSaveable { mutableStateOf(false) }
    var showBulkEditSheet by rememberSaveable { mutableStateOf(false) }
    var editingInstallmentId by rememberSaveable { mutableStateOf<Long?>(null) }
    val editingInstallment = remember(editingInstallmentId, installments) {
        editingInstallmentId?.let { id -> installments.firstOrNull { it.id == id } }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            if (snackbarHostState != null) {
                SnackbarHost(hostState = snackbarHostState)
            }
        },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = debt.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = debt.category.titleTr,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("detail_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Geri dön",
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onEditDebt,
                        modifier = Modifier.testTag("detail_edit_debt_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Borcu düzenle",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("detail_delete_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Borcu sil",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .testTag("debt_detail_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "detail_overview") {
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .vadeEntrance(0),
                    ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                shape = MaterialTheme.shapes.extraLarge,
                            )
                            .padding(18.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(catColor.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = debt.category.icon(),
                                    contentDescription = debt.category.titleTr,
                                    tint = catColor,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (debt.institution.isNotBlank()) debt.institution else debt.planType.titleTr,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = when {
                                        debtWithInstallments.isArchived ->
                                            "Arşivlendi · Kapanış: ${DateUtils.formatDateShort(debtWithInstallments.effectiveArchivedDateEpochDay)}"
                                        debt.isOpenEndedRecurring ->
                                            "Aylık Döngü · Sürekli Takip"
                                        else ->
                                            "Vade Bitişi: ${DateUtils.formatDateShort(debt.maturityDateEpochDay)}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (debtWithInstallments.isArchived) {
                                StatusPill(
                                    text = "Arşivde",
                                    containerColor = vade.paidContainer,
                                    contentColor = vade.paid,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = if (debt.isOpenEndedRecurring) "Aktif Dönem Borcu" else "Kalan Borç",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = maskedCurrency(debtWithInstallments.remainingTotal),
                                    style = AmountTitleStyle,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (debt.isOpenEndedRecurring) "Toplam Ödenen" else "Ödenen / Toplam",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = if (debt.isOpenEndedRecurring) {
                                        maskedCurrency(debtWithInstallments.paidTotal, false)
                                    } else {
                                        "${maskedCurrency(debtWithInstallments.paidTotal, false)} / ${maskedCurrency(debtWithInstallments.totalPlanned, false)}"
                                    },
                                    style = AmountBodyStyle,
                                    color = vade.paid,
                                )
                            }
                        }

                        if (!debt.isOpenEndedRecurring) {
                            Spacer(modifier = Modifier.height(12.dp))

                            LinearProgressIndicator(
                                progress = { debtWithInstallments.progressFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape),
                                color = catColor,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                strokeCap = StrokeCap.Round,
                            )

                            if (debtWithInstallments.priorPaidCount > 0) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Önceden ödenen ${debtWithInstallments.priorPaidCount} taksit (${maskedCurrency(debtWithInstallments.priorPaidAmount, false)}) dahildir",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = vade.paid,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StatusPill(
                                text = if (debt.isOpenEndedRecurring) {
                                    "${debtWithInstallments.paidCount} dönem ödendi"
                                } else {
                                    "${debtWithInstallments.paidCount}/${debtWithInstallments.totalInstallmentCount} taksit ödendi"
                                },
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (debtWithInstallments.hasPendingStatements) {
                                StatusPill(
                                    text = "${debtWithInstallments.pendingStatementCount} ekstre bekliyor",
                                    containerColor = vade.dueSoonContainer,
                                    contentColor = vade.dueSoon,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Notifications,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = if (debt.reminderDaysBefore == 0) {
                                        "Son gün hatırlat"
                                    } else {
                                        "${debt.reminderDaysBefore} gün önce hatırlat"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (debt.notes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = debt.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        val editBtnInteraction = remember { MutableInteractionSource() }
                        OutlinedButton(
                            onClick = onEditDebt,
                            interactionSource = editBtnInteraction,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .vadeTapScale(editBtnInteraction)
                                .testTag("detail_edit_debt_card_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Borcu Düzenle (Ad, Tutar, Vade, Etiket)",
                                fontWeight = FontWeight.SemiBold,
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (costBreakdown.hasInterestData) {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("detail_interest_breakdown_box"),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Percent,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Text(
                                                text = "Faiz & Maliyet Dağılımı",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        TextButton(
                                            onClick = { showEditInterestDialog = true },
                                            modifier = Modifier.testTag("detail_edit_interest_btn"),
                                        ) {
                                            Text("Düzenle")
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        StatusPill(
                                            text = "Aylık ${InterestCalculator.formatPercent(costBreakdown.monthlyInterestRatePercent)}",
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                        StatusPill(
                                            text = "Efektif ${InterestCalculator.formatPercent(costBreakdown.effectiveMonthlyRatePercent)}",
                                            containerColor = vade.dueSoonContainer,
                                            contentColor = vade.dueSoon,
                                        )
                                        StatusPill(
                                            text = if (costBreakdown.includeKkdfBsmv) "KKDF+BSMV Dahil" else "Vergisiz",
                                            containerColor = MaterialTheme.colorScheme.surface,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        if (costBreakdown.isCustomOrIrregularSchedule) {
                                            StatusPill(
                                                text = "Özel / Kırık Vade",
                                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                            )
                                        }
                                    }

                                    // 3-segment proportional bar: Principal / Net Interest / KKDF+BSMV Tax
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(10.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                    ) {
                                        val pWeight = costBreakdown.principalFraction.coerceAtLeast(0.01f)
                                        val iWeight = costBreakdown.netInterestFraction
                                        val tWeight = costBreakdown.taxFraction
                                        Box(
                                            modifier = Modifier
                                                .weight(pWeight)
                                                .height(10.dp)
                                                .background(MaterialTheme.colorScheme.primary),
                                        )
                                        if (iWeight > 0.005f) {
                                            Box(
                                                modifier = Modifier
                                                    .weight(iWeight)
                                                    .height(10.dp)
                                                    .background(vade.dueSoon),
                                            )
                                        }
                                        if (tWeight > 0.005f) {
                                            Box(
                                                modifier = Modifier
                                                    .weight(tWeight)
                                                    .height(10.dp)
                                                    .background(vade.overdue),
                                            )
                                        }
                                    }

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
                                                text = maskedCurrency(costBreakdown.principalTotal, false),
                                                style = AmountBodyStyle,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = "Net Faiz",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                text = maskedCurrency(costBreakdown.netInterestTotal, false),
                                                style = AmountBodyStyle,
                                                fontWeight = FontWeight.Bold,
                                                color = vade.dueSoon,
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "KKDF + BSMV",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                text = maskedCurrency(costBreakdown.totalTax, false),
                                                style = AmountBodyStyle,
                                                fontWeight = FontWeight.Bold,
                                                color = vade.overdue,
                                            )
                                        }
                                    }

                                    if (costBreakdown.isCustomOrIrregularSchedule && kotlin.math.abs(costBreakdown.firstInstallmentDelta) > 0.50) {
                                        val sign = if (costBreakdown.firstInstallmentDelta > 0.0) "+" else ""
                                        Text(
                                            text = "Gerçek taksit toplamı: ${maskedCurrency(costBreakdown.grandTotal)} · 1. taksit farkı: $sign${maskedCurrency(costBreakdown.firstInstallmentDelta)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = vade.dueSoon,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }

                                    if (costBreakdown.priorPaidInstallments > 0) {
                                        Text(
                                            text = "Önceki ${costBreakdown.priorPaidInstallments} taksit hariç kalan dağılım (Toplam vade: ${costBreakdown.originalTermMonths} ay)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        } else if (debt.category != DebtCategory.SUBSCRIPTION_BILL) {
                            OutlinedButton(
                                onClick = { showEditInterestDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("detail_add_interest_btn"),
                                shape = MaterialTheme.shapes.medium,
                            ) {
                                Icon(Icons.Filled.Percent, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Faiz & Maliyet Bilgisi Ekle")
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        if (debt.hasPolicyRenewal) {
                            val today = DateUtils.todayEpochDay()
                            val renewalCat = debt.renewalCategoryEnum ?: AnnualExpenseCategory.OTHER
                            val renewalDate = debt.renewalDateEpochDay!!
                            val inWindow = debt.isRenewalWindowActive(today)

                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = if (inWindow) vade.dueSoonContainer.copy(alpha = 0.55f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("detail_policy_renewal_box"),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.VerifiedUser,
                                                contentDescription = null,
                                                tint = if (inWindow) vade.dueSoon else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Text(
                                                text = renewalCat.titleTr,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        PolicyRenewalMiniBadge(
                                            debt = debt,
                                            todayEpochDay = today,
                                            showUpcomingDate = true,
                                        )
                                    }
                                    Text(
                                        text = "Poliçe Bitiş: ${DateUtils.formatDateShort(renewalDate)} · Uyarı: ${debt.effectiveRenewalWarningDays} gün önce",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = renewalCat.renewalRuleSummaryTr,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                val nextYear = DateUtils.addMonths(renewalDate, 12)
                                                onUpdateDebtRenewal(
                                                    debt.id,
                                                    renewalCat,
                                                    nextYear,
                                                    debt.effectiveRenewalWarningDays,
                                                )
                                            },
                                            modifier = Modifier.testTag("detail_renew_plus_year_btn"),
                                        ) {
                                            Text("Yenilendi (+1 Yıl)", style = MaterialTheme.typography.labelMedium)
                                        }
                                        TextButton(
                                            onClick = { showEditRenewalDialog = true },
                                            modifier = Modifier.testTag("detail_edit_renewal_btn"),
                                        ) {
                                            Text("Düzenle")
                                        }
                                    }
                                }
                            }
                        } else {
                            OutlinedButton(
                                onClick = { showEditRenewalDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("detail_add_renewal_btn"),
                                shape = MaterialTheme.shapes.medium,
                            ) {
                                Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Poliçe / Yenileme Uyarısı Ekle")
                            }
                        }

                        if (debtWithInstallments.isArchived) {
                            Spacer(modifier = Modifier.height(10.dp))
                            HistoricalRateComparisonSection(
                                debtWithInstallments = debtWithInstallments,
                                liveFx = exchangeRateState,
                                onEditRates = { showEditArchiveRatesDialog = true },
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { onSetDebtArchived(debt.id, false) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("detail_unarchive_btn"),
                                shape = MaterialTheme.shapes.medium,
                            ) {
                                Icon(Icons.Filled.Unarchive, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Aktif Borçlara Geri Al")
                            }
                        } else if (!debt.isOpenEndedRecurring) {
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = { onSetDebtArchived(debt.id, true) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("detail_archive_btn"),
                                shape = MaterialTheme.shapes.medium,
                            ) {
                                Icon(Icons.Filled.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Kredi Arşivine Taşı")
                            }
                        }

                        if (showVaultModule) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("detail_linked_vault_section"),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Lock,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Text(
                                                text = "Bağlı Kasa Bilgileri (${linkedVaultItems.size})",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        TextButton(
                                            onClick = { onLinkNewVaultItem(debt.id) },
                                            modifier = Modifier.testTag("detail_link_vault_btn"),
                                        ) {
                                            Text("+ Kasa Bilgisi Bağla")
                                        }
                                    }

                                    if (linkedVaultItems.isEmpty()) {
                                        Text(
                                            text = "Bu borç/fatura için IBAN, müşteri veya abone numarası bağlayıp tek dokunuşla kopyalayabilirsiniz.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        linkedVaultItems.forEach { vItem ->
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .border(
                                                        1.dp,
                                                        MaterialTheme.colorScheme.outlineVariant,
                                                        RoundedCornerShape(10.dp),
                                                    )
                                                    .testTag("detail_vault_card_${vItem.id}"),
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = vItem.title,
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                        Text(
                                                            text = "${vItem.category.shortTitleTr} · ${vItem.maskedPreview}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = { onCopyVaultItem(vItem) },
                                                        modifier = Modifier.testTag("detail_vault_copy_${vItem.id}"),
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.ContentCopy,
                                                            contentDescription = "${vItem.title} panoya kopyala",
                                                            tint = MaterialTheme.colorScheme.primary,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "plan_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                debt.isOpenEndedRecurring && debt.category == DebtCategory.CREDIT_CARD ->
                                    "Ekstre & Ödeme Dönemleri"
                                debt.isOpenEndedRecurring -> "Aylık Dönemler"
                                else -> "Ödeme Planı ve Vadeler"
                            },
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Tutar düzenlemek için kalem simgesine dokunun",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (debt.isOpenEndedRecurring) {
                        TextButton(
                            onClick = { onAddNextRecurringCycle(debt.id) },
                            modifier = Modifier.testTag("detail_add_next_cycle_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Yeni Dönem")
                        }
                    } else if (installments.size >= 2) {
                        TextButton(
                            onClick = { showBulkEditSheet = true },
                            modifier = Modifier.testTag("detail_bulk_edit_installments_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EditCalendar,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Toplu Düzenle")
                        }
                    }
                }
            }

            items(
                items = installments,
                key = { "detail_inst_${it.id}" },
            ) { inst ->
                val today = DateUtils.todayEpochDay()
                val diff = DateUtils.daysUntil(inst.dueDateEpochDay, today)
                val isOverdue = !inst.isPaid && diff < 0
                val isDueSoon = !inst.isPaid && diff in 0L..3L

                val badgeBg = when {
                    inst.isPaid -> vade.paidContainer
                    isOverdue -> vade.overdueContainer
                    isDueSoon -> vade.dueSoonContainer
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
                val badgeFg = when {
                    inst.isPaid -> vade.paid
                    isOverdue -> vade.overdue
                    isDueSoon -> vade.dueSoon
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .vadePressScale { editingInstallmentId = inst.id },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = if (isOverdue) vade.overdue.copy(alpha = 0.35f)
                                else MaterialTheme.colorScheme.outlineVariant,
                                shape = MaterialTheme.shapes.medium,
                            )
                            .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (inst.isPaid) vade.paidContainer else MaterialTheme.colorScheme.surfaceVariant,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${debt.displayInstallmentNumber(inst)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (inst.isPaid) vade.paid else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = DateUtils.formatDateShort(inst.dueDateEpochDay),
                                style = MaterialTheme.typography.titleSmall,
                                textDecoration = if (inst.isPaid) TextDecoration.LineThrough else TextDecoration.None,
                                color = if (inst.isPaid) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            StatusPill(
                                text = DateUtils.formatRelativeDue(inst.dueDateEpochDay, inst.isPaid, today),
                                containerColor = badgeBg,
                                contentColor = badgeFg,
                            )
                            val amortRow = costBreakdown.installmentBreakdowns[inst.id]
                            if (amortRow != null && (amortRow.netInterestPart > 0.0 || amortRow.totalTaxPart > 0.0)) {
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = if (amortRow.totalTaxPart > 0.0) {
                                        "Anapara ${maskedCurrency(amortRow.principalPart, false)} · Faiz ${maskedCurrency(amortRow.netInterestPart, false)} · Vergi ${maskedCurrency(amortRow.totalTaxPart, false)}"
                                    } else {
                                        "Anapara ${maskedCurrency(amortRow.principalPart, false)} · Faiz ${maskedCurrency(amortRow.netInterestPart, false)}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        val isPendingStatement = !inst.isPaid && inst.isAmountPending
                        if (isPendingStatement) {
                            StatusPill(
                                text = "Ekstre Bekleniyor",
                                containerColor = vade.dueSoonContainer,
                                contentColor = vade.dueSoon,
                            )
                        } else {
                            Text(
                                text = maskedCurrency(inst.amount),
                                style = AmountBodyStyle,
                                fontWeight = FontWeight.Bold,
                                color = if (inst.isPaid) vade.paid else MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        IconButton(
                            onClick = { editingInstallmentId = inst.id },
                            modifier = Modifier.testTag("edit_inst_btn_${inst.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = if (isPendingStatement) "Ekstre tutarı gir" else "Taksiti düzenle",
                                tint = if (isPendingStatement) vade.dueSoon else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        IconButton(
                            onClick = {
                                if (isPendingStatement) {
                                    editingInstallmentId = inst.id
                                } else {
                                    onToggleInstallmentPaid(inst.id, !inst.isPaid)
                                }
                            },
                            modifier = Modifier.testTag("detail_toggle_paid_${inst.id}"),
                        ) {
                            Icon(
                                imageVector = if (inst.isPaid) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                contentDescription = when {
                                    isPendingStatement -> "Ekstre tutarı girip öde"
                                    inst.isPaid -> "Ödemeyi geri al"
                                    else -> "Ödendi işaretle"
                                },
                                tint = if (inst.isPaid) vade.paid else MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }
            }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Borç Planını Sil") },
            text = {
                Text("\"${debt.title}\" borcu ve tüm ödeme planı kalıcı olarak silinecek. Devam etmek istiyor musunuz?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteDebt(debt.id)
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_debt_btn"),
                ) {
                    Text("Sil")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("İptal")
                }
            },
        )
    }

    editingInstallment?.let { inst ->
        EditInstallmentDialog(
            installment = inst,
            displayNumber = debt.displayInstallmentNumber(inst),
            onDismiss = { editingInstallmentId = null },
            onSave = { newAmount, newDueDate, markPaid ->
                onUpdateInstallment(inst.id, newAmount, newDueDate, markPaid)
                editingInstallmentId = null
            },
        )
    }

    if (showBulkEditSheet) {
        BulkEditInstallmentsSheet(
            debtWithInstallments = debtWithInstallments,
            onDismiss = { showBulkEditSheet = false },
            onSaveBatch = { patches ->
                onUpdateInstallmentsBatch(debt.id, patches)
                showBulkEditSheet = false
            },
        )
    }

    if (showEditArchiveRatesDialog) {
        EditArchivedRatesDialog(
            debtWithInstallments = debtWithInstallments,
            liveFx = exchangeRateState,
            onDismiss = { showEditArchiveRatesDialog = false },
            onSave = { closingDate, usd, eur, goldGram, goldQuarter ->
                onUpdateDebtArchiveRates(
                    debt.id,
                    closingDate,
                    usd,
                    eur,
                    goldGram,
                    goldQuarter,
                )
                showEditArchiveRatesDialog = false
            },
        )
    }

    if (showEditRenewalDialog) {
        EditDebtRenewalDialog(
            initialCategory = debt.renewalCategoryEnum ?: AnnualExpenseCategory.TRAFFIC_INSURANCE,
            initialDateEpochDay = debt.renewalDateEpochDay ?: DateUtils.addMonths(debt.firstDueDateEpochDay, 12),
            initialWarningDays = if (debt.hasPolicyRenewal) debt.effectiveRenewalWarningDays else AnnualExpenseCategory.TRAFFIC_INSURANCE.legalRenewalWindowDays,
            hasExisting = debt.hasPolicyRenewal,
            onDismiss = { showEditRenewalDialog = false },
            onSave = { cat, date, warnDays ->
                onUpdateDebtRenewal(debt.id, cat, date, warnDays)
                showEditRenewalDialog = false
            },
            onRemove = {
                onUpdateDebtRenewal(debt.id, null, null, 0)
                showEditRenewalDialog = false
            },
        )
    }

    if (showEditInterestDialog) {
        val avgInstallment = if (installments.isNotEmpty()) {
            debtWithInstallments.trackedTotalPlanned / installments.size
        } else {
            debt.totalAmount
        }
        EditDebtInterestDialog(
            initialPrincipal = debt.principalAmount,
            initialMonthlyRate = debt.monthlyInterestRate,
            initialIncludeTax = debt.includeKkdfBsmv,
            initialOriginalTerm = if (debt.originalTermMonths > 0) debt.originalTermMonths else installments.size.coerceAtLeast(1),
            initialPriorPaid = debt.priorPaidInstallments,
            avgInstallmentAmount = avgInstallment,
            hasExisting = costBreakdown.hasInterestData,
            onDismiss = { showEditInterestDialog = false },
            onSave = { principal, rate, includeTax, origTerm, priorPaid ->
                onUpdateDebtInterest(debt.id, principal, rate, includeTax, origTerm, priorPaid)
                showEditInterestDialog = false
            },
            onClear = {
                onUpdateDebtInterest(debt.id, 0.0, 0.0, debt.includeKkdfBsmv, installments.size, 0)
                showEditInterestDialog = false
            },
        )
    }
}

@Composable
private fun EditDebtInterestDialog(
    initialPrincipal: Double,
    initialMonthlyRate: Double,
    initialIncludeTax: Boolean,
    initialOriginalTerm: Int,
    initialPriorPaid: Int,
    avgInstallmentAmount: Double,
    hasExisting: Boolean,
    onDismiss: () -> Unit,
    onSave: (Double, Double, Boolean, Int, Int) -> Unit,
    onClear: () -> Unit,
) {
    var principalText by remember {
        mutableStateOf(
            if (initialPrincipal > 0.0) {
                if (initialPrincipal == initialPrincipal.toLong().toDouble()) {
                    initialPrincipal.toLong().toString()
                } else {
                    String.format(Locale.US, "%.2f", initialPrincipal)
                }
            } else {
                ""
            }
        )
    }
    var rateText by remember {
        mutableStateOf(
            if (initialMonthlyRate > 0.0) String.format(Locale.US, "%.2f", initialMonthlyRate) else ""
        )
    }
    var originalTermText by remember { mutableStateOf(initialOriginalTerm.coerceAtLeast(1).toString()) }
    var priorPaidText by remember { mutableStateOf(if (initialPriorPaid > 0) initialPriorPaid.toString() else "") }
    var includeTax by remember { mutableStateOf(initialIncludeTax) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    val parsedPrincipal = principalText.replace(",", ".").trim().toDoubleOrNull() ?: 0.0
    val parsedTerm = originalTermText.trim().toIntOrNull()?.coerceIn(1, 360) ?: initialOriginalTerm.coerceAtLeast(1)
    val parsedPrior = priorPaidText.trim().toIntOrNull()?.coerceIn(0, (parsedTerm - 1).coerceAtLeast(0)) ?: 0
    val parsedRate = rateText.replace(",", ".").trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val effRate = InterestCalculator.effectiveMonthlyRatePercent(parsedRate, includeTax)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (hasExisting) "Faiz & Maliyet Düzenle" else "Faiz & Maliyet Bilgisi Ekle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = principalText,
                    onValueChange = { principalText = it },
                    label = { Text("Çekilen Ana Para (₺)") },
                    placeholder = { Text("Örn: 100000") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_interest_principal_input"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = originalTermText,
                        onValueChange = { originalTermText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Toplam Vade") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_interest_term_input"),
                    )
                    OutlinedTextField(
                        value = priorPaidText,
                        onValueChange = { priorPaidText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Önceki Ödenen") },
                        placeholder = { Text("0") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_interest_prior_input"),
                    )
                }

                OutlinedTextField(
                    value = rateText,
                    onValueChange = {
                        rateText = it
                        infoMessage = null
                    },
                    label = { Text("Aylık Faiz Oranı (%)") },
                    placeholder = { Text("Örn: 3,99") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    supportingText = {
                        Text(
                            infoMessage ?: if (parsedRate > 0.0) {
                                "Efektif aylık: ${InterestCalculator.formatPercent(effRate)}"
                            } else {
                                "Ana parayı girip taksitten otomatik hesaplatabilirsiniz."
                            }
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_interest_rate_input"),
                )

                if (parsedPrincipal > 0.0 && avgInstallmentAmount > 0.0) {
                    OutlinedButton(
                        onClick = {
                            val solved = InterestCalculator.solveMonthlyInterestRatePercent(
                                principalAmount = parsedPrincipal,
                                monthlyInstallment = avgInstallmentAmount,
                                totalTermMonths = parsedTerm,
                                includeKkdfBsmv = includeTax,
                            )
                            if (solved != null) {
                                rateText = String.format(Locale.US, "%.2f", solved)
                                infoMessage = "Ortalama taksitten (${DateUtils.formatCurrency(avgInstallmentAmount, false)}) otomatik bulundu. İsterseniz değiştirebilirsiniz."
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_interest_auto_solve_btn"),
                    ) {
                        Icon(Icons.Filled.Calculate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Taksitten Faizi Otomatik Bul")
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { includeTax = !includeTax }
                        .testTag("edit_interest_tax_checkbox_row"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = includeTax,
                        onCheckedChange = { includeTax = it },
                        modifier = Modifier.testTag("edit_interest_tax_switch"),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "KKDF + BSMV vergilerini ekle",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                }

                AnimatedVisibility(visible = includeTax) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "KKDF (%15) + BSMV (%15) dahil · Efektif aylık: ${InterestCalculator.formatPercent(effRate)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }

                if (hasExisting) {
                    TextButton(
                        onClick = onClear,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Text("Faiz Bilgisini Temizle")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(parsedPrincipal, parsedRate, includeTax, parsedTerm, parsedPrior) },
                modifier = Modifier.testTag("save_edit_interest_btn"),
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EditDebtRenewalDialog(
    initialCategory: AnnualExpenseCategory,
    initialDateEpochDay: Long,
    initialWarningDays: Int,
    hasExisting: Boolean,
    onDismiss: () -> Unit,
    onSave: (AnnualExpenseCategory, Long, Int) -> Unit,
    onRemove: () -> Unit,
) {
    var selectedCat by remember { mutableStateOf(initialCategory) }
    var selectedDate by remember { mutableLongStateOf(initialDateEpochDay) }
    var warningDays by remember { mutableIntStateOf(initialWarningDays) }
    var showDatePicker by remember { mutableStateOf(false) }

    val policyTypes = listOf(
        AnnualExpenseCategory.TRAFFIC_INSURANCE,
        AnnualExpenseCategory.KASKO,
        AnnualExpenseCategory.DASK,
        AnnualExpenseCategory.HOME_FIRE_INSURANCE,
        AnnualExpenseCategory.INSPECTION,
        AnnualExpenseCategory.OTHER,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (hasExisting) "Poliçe Yenilemeyi Düzenle" else "Poliçe Yenileme Ekle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    policyTypes.forEach { cat ->
                        FilterChip(
                            selected = selectedCat == cat,
                            onClick = {
                                selectedCat = cat
                                warningDays = cat.legalRenewalWindowDays
                            },
                            label = { Text("${cat.shortTitleTr} (${cat.legalRenewalWindowDays}g)") },
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Gavel,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = selectedCat.renewalRuleSummaryTr,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Bitiş: ${DateUtils.formatDateShort(selectedDate)}")
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(7, 10, 14, 15, 30, 60).forEach { days ->
                        FilterChip(
                            selected = warningDays == days,
                            onClick = { warningDays = days },
                            label = { Text("${days}g önce") },
                        )
                    }
                }

                if (hasExisting) {
                    TextButton(
                        onClick = onRemove,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Text("Poliçe Uyarısını Kaldır")
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(selectedCat, selectedDate, warningDays) }) {
                Text("Kaydet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal")
            }
        },
    )

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateUtils.epochDayToUtcMillis(selectedDate),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            selectedDate = DateUtils.millisUtcToEpochDay(millis)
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditInstallmentDialog(
    installment: InstallmentEntity,
    displayNumber: Int = installment.installmentNumber,
    onDismiss: () -> Unit,
    onSave: (Double, Long, Boolean) -> Unit,
) {
    val isPending = !installment.isPaid && installment.isAmountPending
    var amountText by remember(installment.id) {
        mutableStateOf(
            if (isPending || installment.amount <= 0.0) {
                ""
            } else if (installment.amount == installment.amount.toLong().toDouble()) {
                installment.amount.toLong().toString()
            } else {
                installment.amount.toString()
            }
        )
    }
    var dueDateEpochDay by remember(installment.id) { mutableLongStateOf(installment.dueDateEpochDay) }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isPending) "$displayNumber. Ekstre Tutarı Gir"
                else "$displayNumber. Taksiti Düzenle"
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        errorText = null
                    },
                    label = { Text(if (isPending) "Kesilen Ekstre Tutarı (₺)" else "Tutar (₺)") },
                    placeholder = { if (isPending) Text("Örn: 12450") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = errorText != null,
                    supportingText = errorText?.let { msg -> { Text(msg) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_inst_amount_input"),
                )

                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("edit_inst_date_btn"),
                ) {
                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Son Ödeme: ${DateUtils.formatDateShort(dueDateEpochDay)}")
                }

                if (isPending) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val parsed = amountText.replace(",", ".").trim().toDoubleOrNull()
                                if (parsed == null || parsed <= 0.0) {
                                    errorText = "Geçerli bir tutar girin."
                                } else {
                                    onSave(parsed, dueDateEpochDay, true)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_and_pay_inst_btn"),
                        ) {
                            Text("Kaydet ve Ödendi İşaretle")
                        }
                        OutlinedButton(
                            onClick = {
                                val parsed = amountText.replace(",", ".").trim().toDoubleOrNull()
                                if (parsed == null || parsed <= 0.0) {
                                    errorText = "Geçerli bir tutar girin."
                                } else {
                                    onSave(parsed, dueDateEpochDay, false)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_edit_inst_btn"),
                        ) {
                            Text("Sadece Tutarı Kaydet")
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!isPending) {
                Button(
                    onClick = {
                        val parsed = amountText.replace(",", ".").trim().toDoubleOrNull()
                        if (parsed == null || parsed <= 0.0) {
                            errorText = "Geçerli bir tutar girin."
                        } else {
                            onSave(parsed, dueDateEpochDay, false)
                        }
                    },
                    modifier = Modifier.testTag("save_edit_inst_btn"),
                ) {
                    Text("Kaydet")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal")
            }
        },
    )

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateUtils.epochDayToUtcMillis(dueDateEpochDay),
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
}
