package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.model.AnnualExpenseCategory
import com.example.data.model.AnnualExpenseEntity
import com.example.data.model.TagUtils
import com.example.data.model.VaultItemEntity
import com.example.ui.VadePlanUiState
import com.example.ui.components.AnimatedCurrencyText
import com.example.ui.components.StatusPill
import com.example.ui.components.maskedCurrency
import com.example.ui.components.vadeEntrance
import com.example.ui.components.vadePressScale
import com.example.ui.theme.AmountBodyStyle
import com.example.ui.theme.AmountTitleStyle
import com.example.ui.theme.LocalVadeColors
import java.util.Locale

internal fun AnnualExpenseCategory.policyIcon(): ImageVector = when (this) {
    AnnualExpenseCategory.TRAFFIC_INSURANCE -> Icons.Filled.DirectionsCar
    AnnualExpenseCategory.KASKO -> Icons.Filled.VerifiedUser
    AnnualExpenseCategory.DASK -> Icons.Filled.Home
    AnnualExpenseCategory.HOME_FIRE_INSURANCE -> Icons.Filled.LocalFireDepartment
    AnnualExpenseCategory.INSPECTION -> Icons.Filled.DirectionsCar
    AnnualExpenseCategory.MTV -> Icons.Filled.ReceiptLong
    AnnualExpenseCategory.ANNUAL_SUBSCRIPTION -> Icons.Filled.Autorenew
    AnnualExpenseCategory.OTHER -> Icons.Filled.VerifiedUser
}

fun LazyListScope.policiesSectionItems(
    uiState: VadePlanUiState,
    onSelectCategory: (AnnualExpenseCategory?) -> Unit,
    onAddPolicy: (AnnualExpenseCategory) -> Unit,
    onEditPolicy: (AnnualExpenseEntity) -> Unit,
    onRenewPolicy: (AnnualExpenseEntity) -> Unit,
    onCopyVaultItem: (VaultItemEntity) -> Unit,
    onLinkVaultToPolicy: (AnnualExpenseEntity) -> Unit,
    onOpenNotificationSettings: () -> Unit,
) {
    val today = DateUtils.todayEpochDay()
    val allPolicies = uiState.annualExpenses
    val filteredPolicies = uiState.filteredAnnualExpenses
    val urgentCount = allPolicies.count { it.isInRenewalWindow(today) }
    val policyRemindersEnabled = uiState.reminderSettings.enabled &&
        uiState.personalization.notificationChannels.policyRenewals

    item(key = "policies_summary_hero") {
        PoliciesSummaryHeroCard(
            yearlyTotal = uiState.annualYearlyTotal,
            monthlyReserve = uiState.annualMonthlyReserveTotal,
            totalCount = allPolicies.size,
            urgentCount = urgentCount,
            remindersActive = policyRemindersEnabled,
            onAddPolicy = { onAddPolicy(uiState.selectedPolicyCategoryFilter ?: AnnualExpenseCategory.TRAFFIC_INSURANCE) },
            onOpenNotificationSettings = onOpenNotificationSettings,
            modifier = Modifier.vadeEntrance(0),
        )
    }

    if (allPolicies.isEmpty()) {
        item(key = "policies_quick_start") {
            PoliciesEmptyQuickStartCard(
                onSelectTemplate = onAddPolicy,
            )
        }
        return
    }

    item(key = "policies_category_filters") {
        val otherPresent = allPolicies
            .map { it.category }
            .distinct()
            .filter { it !in AnnualExpenseCategory.CORE_INSURANCE_CATEGORIES }
        val filterCategories = AnnualExpenseCategory.CORE_INSURANCE_CATEGORIES + otherPresent
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = uiState.selectedPolicyCategoryFilter == null,
                onClick = { onSelectCategory(null) },
                label = { Text("Tümü (${allPolicies.size})") },
                modifier = Modifier.testTag("policy_filter_all"),
            )
            filterCategories.forEach { cat ->
                val catCount = allPolicies.count { it.category == cat }
                FilterChip(
                    selected = uiState.selectedPolicyCategoryFilter == cat,
                    onClick = {
                        onSelectCategory(if (uiState.selectedPolicyCategoryFilter == cat) null else cat)
                    },
                    label = { Text(if (catCount > 0) "${cat.shortTitleTr} ($catCount)" else cat.shortTitleTr) },
                    modifier = Modifier.testTag("policy_filter_${cat.name.lowercase(Locale.US)}"),
                )
            }
        }
    }

    if (filteredPolicies.isEmpty()) {
        item(key = "policies_filter_empty") {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            shape = MaterialTheme.shapes.large,
                        )
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Aramaya veya filtreye uygun poliçe yok",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Yeni poliçe ekleyebilir veya filtreyi temizleyebilirsiniz.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    } else {
        val vaultByAnnualId = uiState.vaultItems.groupBy { it.linkedAnnualExpenseId }
        val showVault = uiState.personalization.moduleVisibility.showVault
        items(
            items = filteredPolicies,
            key = { "policy_${it.id}" },
        ) { expense ->
            PolicyRowCard(
                expense = expense,
                linkedVaultItems = vaultByAnnualId[expense.id].orEmpty(),
                showVaultModule = showVault,
                onClick = { onEditPolicy(expense) },
                onRenew = { onRenewPolicy(expense) },
                onCopyVaultItem = onCopyVaultItem,
                onLinkVault = { onLinkVaultToPolicy(expense) },
            )
        }
    }
}

@Composable
private fun PoliciesSummaryHeroCard(
    yearlyTotal: Double,
    monthlyReserve: Double,
    totalCount: Int,
    urgentCount: Int,
    remindersActive: Boolean,
    onAddPolicy: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val vade = LocalVadeColors.current
    val accent = MaterialTheme.colorScheme.tertiary
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("annual_reserve_summary_card"),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = if (urgentCount > 0) vade.dueSoon.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.extraLarge,
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "Sigorta & Poliçeler",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (totalCount == 0) {
                                "DASK, Kasko, Trafik ve Konut/Yangın takibi"
                            } else {
                                "$totalCount aktif poliçe"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (urgentCount > 0) {
                    StatusPill(
                        text = "$urgentCount Yenileme Açık",
                        containerColor = vade.dueSoonContainer,
                        contentColor = vade.dueSoon,
                    )
                }
            }

            if (totalCount > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Aylık Kenara Ayır (Yedek)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AnimatedCurrencyText(
                                amount = monthlyReserve,
                                style = AmountTitleStyle,
                                color = accent,
                                showDecimals = false,
                                modifier = Modifier.testTag("annual_monthly_reserve_text"),
                            )
                            Text(
                                text = " / ay",
                                style = AmountTitleStyle,
                                fontWeight = FontWeight.Bold,
                                color = accent,
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Yıllık Toplam Poliçe",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        AnimatedCurrencyText(
                            amount = yearlyTotal,
                            style = AmountBodyStyle,
                            color = vade.dueSoon,
                            showDecimals = false,
                        )
                    }
                }
            }

            // Statutory reminder status strip
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (remindersActive) {
                    vade.paidContainer.copy(alpha = 0.55f)
                } else {
                    vade.dueSoonContainer.copy(alpha = 0.6f)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .then(if (!remindersActive) Modifier.clickable { onOpenNotificationSettings() } else Modifier)
                    .testTag("policy_reminder_status_strip"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (remindersActive) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
                        contentDescription = null,
                        tint = if (remindersActive) vade.paid else vade.dueSoon,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (remindersActive) {
                            "Kanuni hatırlatıcılar aktif: Trafik 14g · Kasko 30g · DASK 60g · Yangın 30g"
                        } else {
                            "Poliçe yenileme bildirimleri kapalı. Açmak için dokunun."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (remindersActive) vade.paid else vade.dueSoon,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (totalCount == 0) {
                Button(
                    onClick = onAddPolicy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("empty_add_annual_expense_btn"),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("İlk Poliçeyi Ekle")
                }
            }
        }
    }
}

@Composable
private fun PoliciesEmptyQuickStartCard(
    onSelectTemplate: (AnnualExpenseCategory) -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.large,
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Hızlı Poliçe Ekle",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Ürün tipini seçin; kanuni erken yenileme hatırlatıcısı otomatik ayarlanır.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AnnualExpenseCategory.CORE_INSURANCE_CATEGORIES.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pair.forEach { cat ->
                            OutlinedButton(
                                onClick = { onSelectTemplate(cat) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("empty_policy_quick_${cat.name.lowercase(Locale.US)}"),
                            ) {
                                Icon(
                                    imageVector = cat.policyIcon(),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${cat.shortTitleTr} (${cat.legalRenewalWindowDays}g)",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PolicyRowCard(
    expense: AnnualExpenseEntity,
    linkedVaultItems: List<VaultItemEntity>,
    showVaultModule: Boolean,
    onClick: () -> Unit,
    onRenew: () -> Unit,
    onCopyVaultItem: (VaultItemEntity) -> Unit,
    onLinkVault: () -> Unit,
) {
    val vade = LocalVadeColors.current
    val today = DateUtils.todayEpochDay()
    val daysUntil = DateUtils.daysUntil(expense.nextDueDateEpochDay, today)
    val isOverdue = daysUntil < 0
    val inRenewalWindow = !isOverdue && expense.isInRenewalWindow(today)
    val daysUntilOpens = expense.daysUntilRenewalOpens(today)
    val parsedTags = TagUtils.parseTags(expense.tags)
    val progress = expense.cycleProgressFraction(today)
    val reminderDate = expense.reminderTriggerEpochDay()
    val barColor: Color = when {
        isOverdue -> vade.overdue
        inRenewalWindow -> vade.dueSoon
        else -> MaterialTheme.colorScheme.primary
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .vadePressScale(onClick = onClick)
            .testTag("annual_expense_card_${expense.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = when {
                        isOverdue -> vade.overdue.copy(alpha = 0.45f)
                        inRenewalWindow -> vade.dueSoon.copy(alpha = 0.45f)
                        else -> MaterialTheme.colorScheme.outlineVariant
                    },
                    shape = MaterialTheme.shapes.large,
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(barColor.copy(alpha = 0.13f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = expense.category.policyIcon(),
                            contentDescription = expense.category.shortTitleTr,
                            tint = barColor,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = expense.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val subtitleParts = buildList {
                            add(expense.category.shortTitleTr)
                            if (expense.companyName.isNotBlank()) add(expense.companyName)
                            add(expense.recurrence.titleTr)
                        }
                        Text(
                            text = subtitleParts.joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = maskedCurrency(expense.amount, showDecimals = false),
                        style = AmountBodyStyle,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (expense.safeInstallmentCount > 1) {
                            "${expense.safeInstallmentCount} Taksit · ${maskedCurrency(expense.perInstallmentAmount, showDecimals = false)}/taksit"
                        } else {
                            "Peşin"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Yedek: ${maskedCurrency(expense.monthlyReserveAmount, showDecimals = false)}/ay",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }

            // 365-day (or semi-annual) expiry progress bar
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                color = barColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StatusPill(
                            text = when {
                                isOverdue -> "Süresi ${-daysUntil}g geçti"
                                daysUntil == 0L -> "Yenileme son günü!"
                                inRenewalWindow -> "Yenileme açıldı · ${daysUntil}g"
                                else -> "${DateUtils.formatDateShort(expense.nextDueDateEpochDay)} (${daysUntil}g)"
                            },
                            containerColor = when {
                                isOverdue -> vade.overdueContainer
                                inRenewalWindow -> vade.dueSoonContainer
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            },
                            contentColor = when {
                                isOverdue -> vade.overdue
                                inRenewalWindow -> vade.dueSoon
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        parsedTags.take(1).forEach { tag ->
                            StatusPill(
                                text = "#$tag",
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Text(
                        text = if (isOverdue || inRenewalWindow) {
                            "Bitiş: ${DateUtils.formatDateShort(expense.nextDueDateEpochDay)} · Kanuni ${expense.effectiveWarningDays}g penceresinde"
                        } else {
                            "Hatırlatma: ${DateUtils.formatDateShort(reminderDate)} (${expense.effectiveWarningDays}g önce · ${daysUntilOpens}g kaldı)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (inRenewalWindow) vade.dueSoon else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                OutlinedButton(
                    onClick = onRenew,
                    modifier = Modifier.testTag("annual_mark_paid_btn_${expense.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Autorenew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Yenilendi", style = MaterialTheme.typography.labelMedium)
                }
            }

            if (showVaultModule) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    linkedVaultItems.forEach { vaultItem ->
                        Surface(
                            onClick = { onCopyVaultItem(vaultItem) },
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.testTag("annual_vault_copy_${vaultItem.id}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "${vaultItem.title}: ${vaultItem.maskedPreview}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = "Kopyala",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                    Surface(
                        onClick = onLinkVault,
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.testTag("annual_vault_link_${expense.id}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = if (linkedVaultItems.isEmpty()) "+ Kasa Bağla" else "+ Ekle",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RenewPolicyDialog(
    policy: AnnualExpenseEntity,
    onDismiss: () -> Unit,
    onConfirm: (
        newDueDateEpochDay: Long,
        newAmount: Double,
        newInstallmentCount: Int,
        newCompanyName: String,
    ) -> Unit,
) {
    val defaultNextDue = remember(policy.id, policy.nextDueDateEpochDay, policy.recurrence) {
        val anchorDay = DateUtils.toDateParts(policy.nextDueDateEpochDay).day
        DateUtils.addMonthsAnchored(
            anchorDay = anchorDay,
            fromEpochDay = policy.nextDueDateEpochDay,
            monthsToAdd = policy.recurrence.monthsPerCycle,
        )
    }
    var newDueDate by remember(policy.id) { mutableLongStateOf(defaultNextDue) }
    var amountText by remember(policy.id) {
        mutableStateOf(
            if (policy.amount == policy.amount.toLong().toDouble()) {
                policy.amount.toLong().toString()
            } else {
                policy.amount.toString()
            }
        )
    }
    var installmentCount by remember(policy.id) { mutableIntStateOf(policy.safeInstallmentCount) }
    var companyName by remember(policy.id) { mutableStateOf(policy.companyName) }
    var showDatePicker by remember { mutableStateOf(false) }
    var amountError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Poliçeyi Yenile",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${policy.title} için yeni dönem bilgilerini güncelleyebilirsiniz.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("renew_policy_date_btn"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Yeni Bitiş: ${DateUtils.formatDateShort(newDueDate)}")
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        amountError = null
                    },
                    label = { Text("Yeni Toplam Tutar (₺)") },
                    singleLine = true,
                    isError = amountError != null,
                    supportingText = amountError?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("renew_policy_amount_input"),
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Taksit Sayısı",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf(1, 2, 3, 4, 6, 9, 12).forEach { count ->
                            FilterChip(
                                selected = installmentCount == count,
                                onClick = { installmentCount = count },
                                label = { Text(if (count == 1) "Peşin" else "$count") },
                                modifier = Modifier.testTag("renew_policy_inst_$count"),
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = companyName,
                    onValueChange = { companyName = it },
                    label = { Text("Sigorta Şirketi (Opsiyonel)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = DateUtils.parseTurkishDouble(amountText)
                    if (amt == null || amt <= 0.0) {
                        amountError = "Geçerli bir tutar girin."
                    } else {
                        onConfirm(newDueDate, amt, installmentCount, companyName.trim())
                    }
                },
                modifier = Modifier.testTag("renew_policy_confirm_btn"),
            ) {
                Text("Yenile ve Kaydet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Vazgeç")
            }
        },
    )

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateUtils.epochDayToUtcMillis(newDueDate),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            newDueDate = DateUtils.millisUtcToEpochDay(millis)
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
