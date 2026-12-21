package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DateUtils
import com.example.data.model.DebtCategory
import com.example.ui.VadePlanUiState
import com.example.ui.components.InstallmentRowCard
import com.example.ui.components.LocalPrivacyMode
import com.example.ui.components.icon
import com.example.ui.components.maskedCompactCurrency
import com.example.ui.components.maskedCurrency
import com.example.ui.components.maskedEur
import com.example.ui.components.maskedGoldGrams
import com.example.ui.components.maskedQuarterGold
import com.example.ui.components.maskedUsd
import com.example.ui.theme.AmountBodyStyle
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material3.OutlinedButton
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.TrendingUp
import com.example.data.FinancialHealthReport
import com.example.data.PaydayBufferSummary
import com.example.data.model.HomeWidgetId
import com.example.data.model.IncomeCategory
import com.example.data.model.InstallmentWithDebt
import com.example.data.model.ModuleVisibility
import com.example.data.model.RenewalAlertItem
import com.example.data.model.RenewalAlertSource
import com.example.ui.AiAdvisorUiState
import com.example.ui.components.SecondaryCurrencyTag
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmountDisplayStyle
import com.example.ui.theme.LocalVadeColors
import com.example.ui.theme.LocalVadeSpacing

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    uiState: VadePlanUiState,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onToggleInstallmentPaid: (Long, Boolean) -> Unit,
    onEnterStatementAmount: (InstallmentWithDebt) -> Unit,
    onOpenDebtDetail: (Long) -> Unit,
    onAddDebtWithCategory: (DebtCategory) -> Unit,
    onAddIncomeWithCategory: (IncomeCategory) -> Unit,
    onOpenIncomesSection: () -> Unit,
    onOpenGoalsSection: () -> Unit,
    onEditPayday: () -> Unit,
    onViewReports: () -> Unit,
    onQuickAddAsset: () -> Unit = {},
    onQuickAddPerson: () -> Unit = {},
    onOpenVault: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val vade = LocalVadeColors.current
    val spacing = LocalVadeSpacing.current
    val modules = uiState.personalization.moduleVisibility

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(spacing.sectionGap),
    ) {
        item(key = "hero_card") {
            MonthlyHeroCard(
                uiState = uiState,
                onViewReports = onViewReports,
            )
        }

        uiState.personalization.homeWidgets.filter { it.visible }.forEach { widget ->
            when (widget.id) {
                HomeWidgetId.INCOME_FX_STRIP -> {
                    if (uiState.currentMonthIncomeTotal > 0.0 || uiState.currentMonthSalaryTotal > 0.0) {
                        item(key = "home_income_fx_strip") {
                            HomeIncomeAndFxStrip(
                                uiState = uiState,
                                onOpenIncomes = onOpenIncomesSection,
                            )
                        }
                    }
                }
                HomeWidgetId.POLICY_RENEWALS -> {
                    if (modules.showAnnualExpenses && uiState.activeRenewalAlerts.isNotEmpty()) {
                        item(key = "home_policy_renewal_alerts") {
                            PolicyRenewalAlertsCard(
                                alerts = uiState.activeRenewalAlerts,
                                onOpenAlert = { alert ->
                                    when (alert.source) {
                                        RenewalAlertSource.ANNUAL_EXPENSE -> onOpenGoalsSection()
                                        RenewalAlertSource.DEBT_POLICY -> onOpenDebtDetail(alert.sourceId)
                                    }
                                },
                                onOpenGoals = onOpenGoalsSection,
                            )
                        }
                    }
                }
                HomeWidgetId.PAYDAY_BUFFER -> {
                    if (uiState.debts.isNotEmpty() || uiState.annualExpenses.isNotEmpty() || uiState.paydayBuffer.hasSalaryOrCustomPayday) {
                        item(key = "payday_buffer_card") {
                            PaydayBufferCard(
                                buffer = uiState.paydayBuffer,
                                onEditPayday = onEditPayday,
                            )
                        }
                    }
                }
                HomeWidgetId.HEALTH_SCORE -> {
                    if (uiState.debts.isNotEmpty() || uiState.incomes.isNotEmpty()) {
                        item(key = "health_score_mini_card") {
                            HealthScoreMiniCard(
                                health = uiState.financialHealth,
                                onOpenReports = onViewReports,
                            )
                        }
                    }
                }
                HomeWidgetId.AI_SHORTCUT -> {
                    if (modules.showAiAdvisor) {
                        item(key = "home_ai_advisor_shortcut") {
                            AiAdvisorShortcutCard(
                                uiState = uiState,
                                onOpenReports = onViewReports,
                            )
                        }
                    }
                }
                HomeWidgetId.QUICK_ACTIONS -> {
                    item(key = "home_quick_actions") {
                        HomeQuickActionsCard(
                            modules = modules,
                            onAddDebt = { onAddDebtWithCategory(uiState.personalization.defaultDebtCategory) },
                            onAddIncome = { onAddIncomeWithCategory(IncomeCategory.SALARY) },
                            onAddAsset = onQuickAddAsset,
                            onAddPerson = onQuickAddPerson,
                            onOpenVault = onOpenVault,
                        )
                    }
                }
                HomeWidgetId.UPCOMING_PAYMENTS -> {
                    if (uiState.debts.isNotEmpty()) {
                        if (uiState.overdueItems.isNotEmpty()) {
                            item(key = "overdue_header") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.WarningAmber,
                                        contentDescription = "Geciken ödemeler uyarısı",
                                        tint = vade.overdue,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = "${stringResource(R.string.home_overdue_title)} (${uiState.overdueItems.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = vade.overdue,
                                    )
                                }
                            }

                            items(
                                items = uiState.overdueItems,
                                key = { "overdue_${it.installment.id}" },
                            ) { item ->
                                InstallmentRowCard(
                                    item = item,
                                    onTogglePaid = { markPaid ->
                                        onToggleInstallmentPaid(item.installment.id, markPaid)
                                    },
                                    onClick = { onOpenDebtDetail(item.debt.id) },
                                    onEnterStatementAmount = { onEnterStatementAmount(item) },
                                )
                            }
                        }

                        item(key = "upcoming_header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.home_upcoming_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                Text(
                                    text = "${uiState.upcomingItems.size} bekleyen",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (uiState.upcomingItems.isEmpty()) {
                            item(key = "all_paid_card") {
                                Surface(
                                    shape = MaterialTheme.shapes.large,
                                    color = vade.paidContainer.copy(alpha = 0.65f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.NotificationsActive,
                                            contentDescription = null,
                                            tint = vade.paid,
                                        )
                                        Column {
                                            Text(
                                                text = "Yaklaşan bekleyen ödemeniz yok",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = "Tüm planlanmış ödemelerinizi tamamladınız.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            items(
                                items = uiState.upcomingItems.take(12),
                                key = { "upcoming_${it.installment.id}" },
                            ) { item ->
                                InstallmentRowCard(
                                    item = item,
                                    onTogglePaid = { markPaid ->
                                        onToggleInstallmentPaid(item.installment.id, markPaid)
                                    },
                                    onClick = { onOpenDebtDetail(item.debt.id) },
                                    onEnterStatementAmount = { onEnterStatementAmount(item) },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!hasNotificationPermission) {
            item(key = "notif_permission_banner") {
                NotificationPermissionBanner(
                    onRequestPermission = onRequestNotificationPermission,
                )
            }
        }

        if (uiState.debts.isEmpty() && !uiState.isLoading) {
            item(key = "empty_state") {
                HomeEmptyStateCard(
                    onAddDebtWithCategory = onAddDebtWithCategory,
                    onAddSalary = { onAddIncomeWithCategory(IncomeCategory.SALARY) },
                )
            }
        } else {

            item(key = "quick_categories") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.home_quick_start),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        DebtCategory.entries.forEach { category ->
                            AssistChip(
                                onClick = { onAddDebtWithCategory(category) },
                                label = { Text(category.shortTitleTr) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = category.icon(),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                                modifier = Modifier.testTag("quick_add_${category.name.lowercase()}"),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlyHeroCard(
    uiState: VadePlanUiState,
    onViewReports: () -> Unit,
) {
    val vade = LocalVadeColors.current
    val gradient = Brush.linearGradient(
        colors = listOf(vade.heroStart, vade.heroEnd),
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(gradient)
            .drawBehind {
                drawCircle(
                    color = Color.White.copy(alpha = 0.06f),
                    radius = size.minDimension * 0.65f,
                    center = Offset(size.width * 0.92f, size.height * 0.12f),
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.04f),
                    radius = size.minDimension * 0.48f,
                    center = Offset(size.width * 0.12f, size.height * 0.95f),
                )
            }
            .padding(20.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = Color.White.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(
                        text = uiState.currentBillingPeriod.labelTr,
                        style = MaterialTheme.typography.labelMedium,
                        color = vade.heroText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }

                TextButton(
                    onClick = onViewReports,
                    colors = ButtonDefaults.textButtonColors(contentColor = vade.heroText),
                    modifier = Modifier.testTag("hero_reports_button"),
                ) {
                    Text(
                        text = "Aylık Rapor →",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = stringResource(R.string.home_this_month_remaining),
                style = MaterialTheme.typography.bodyMedium,
                color = vade.heroSubtext,
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = maskedCurrency(uiState.currentMonthRemaining),
                style = AmountDisplayStyle,
                color = vade.heroText,
                modifier = Modifier.testTag("hero_remaining_amount"),
            )

            SecondaryCurrencyTag(
                amountTry = uiState.currentMonthRemaining,
                fx = uiState.exchangeRateState,
                textColor = vade.heroSubtext,
            )

            if (uiState.currentMonthPendingStatementsCount > 0) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    color = Color.White.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = "+${uiState.currentMonthPendingStatementsCount} kredi kartı ekstresi bekleniyor",
                        style = MaterialTheme.typography.labelSmall,
                        color = vade.heroText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            LinearProgressIndicator(
                progress = { uiState.currentMonthProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                color = Color(0xFF68DFBA),
                trackColor = Color.White.copy(alpha = 0.18f),
                strokeCap = StrokeCap.Round,
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                HeroMetricColumn(
                    label = stringResource(R.string.home_paid_label),
                    value = maskedCurrency(uiState.currentMonthPaid, showDecimals = false),
                    textColor = Color(0xFF8EF0D0),
                    subColor = vade.heroSubtext,
                )
                HeroMetricColumn(
                    label = stringResource(R.string.home_total_label),
                    value = maskedCurrency(uiState.currentMonthTotal, showDecimals = false),
                    textColor = vade.heroText,
                    subColor = vade.heroSubtext,
                )
                HeroMetricColumn(
                    label = "Tüm Kalan",
                    value = maskedCompactCurrency(uiState.totalActiveRemainingBalance),
                    textColor = Color(0xFFFAD384),
                    subColor = vade.heroSubtext,
                    alignEnd = true,
                )
            }
        }
    }
}

@Composable
private fun HeroMetricColumn(
    label: String,
    value: String,
    textColor: Color,
    subColor: Color,
    alignEnd: Boolean = false,
) {
    Column(
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = subColor,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = AmountBodyStyle,
            fontWeight = FontWeight.Bold,
            color = textColor,
        )
    }
}

@Composable
private fun NotificationPermissionBanner(
    onRequestPermission: () -> Unit,
) {
    val vade = LocalVadeColors.current
    AnimatedVisibility(visible = true) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = vade.dueSoonContainer,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.NotificationsOff,
                    contentDescription = "Bildirimler kapalı",
                    tint = vade.dueSoon,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.notif_banner_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.notif_banner_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = onRequestPermission,
                    modifier = Modifier.testTag("banner_allow_notifications_btn"),
                ) {
                    Text(
                        text = "İzin Ver",
                        fontWeight = FontWeight.Bold,
                        color = vade.dueSoon,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeIncomeAndFxStrip(
    uiState: VadePlanUiState,
    onOpenIncomes: () -> Unit,
) {
    val vade = LocalVadeColors.current
    val isPositive = uiState.currentMonthNetBalance >= 0.0

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onOpenIncomes)
            .testTag("home_income_fx_strip_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Bu Ay Gelir",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = maskedCurrency(uiState.currentMonthIncomeTotal, showDecimals = false),
                        style = AmountBodyStyle,
                        fontWeight = FontWeight.Bold,
                        color = vade.paid,
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Aylık Net Kalan",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = if (LocalPrivacyMode.current) {
                            maskedCurrency(uiState.currentMonthNetBalance, showDecimals = false)
                        } else {
                            (if (isPositive) "+" else "") +
                                maskedCurrency(uiState.currentMonthNetBalance, showDecimals = false)
                        },
                        style = AmountBodyStyle,
                        fontWeight = FontWeight.Bold,
                        color = if (isPositive) vade.paid else vade.overdue,
                        modifier = Modifier.testTag("home_net_balance_text"),
                    )
                    SecondaryCurrencyTag(
                        amountTry = uiState.currentMonthNetBalance,
                        fx = uiState.exchangeRateState,
                    )
                }
            }

            if (uiState.currentMonthSalaryTotal > 0.0 && (uiState.exchangeRateState.hasRates || uiState.exchangeRateState.hasGoldRate)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (uiState.exchangeRateState.hasRates) {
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
                                        imageVector = Icons.Filled.CurrencyExchange,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "Maaş Kuru",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = "${uiState.salaryInUsd?.let { maskedUsd(it) } ?: "—"}  •  ${uiState.salaryInEur?.let { maskedEur(it) } ?: "—"}",
                                    style = AmountBodyStyle,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }

                        if (uiState.exchangeRateState.hasGoldRate) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Altın Karşılığı",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "${uiState.salaryInGoldGrams?.let { maskedGoldGrams(it) } ?: "—"}  •  ${uiState.salaryInQuarterGold?.let { maskedQuarterGold(it) } ?: "—"}",
                                    style = AmountBodyStyle,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.testTag("home_salary_gold_text"),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeEmptyStateCard(
    onAddDebtWithCategory: (DebtCategory) -> Unit,
    onAddSalary: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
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
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_finance_calm_1797535004465),
                contentDescription = "VadePlan ödeme takibi illüstrasyonu",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(MaterialTheme.shapes.large),
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.home_empty_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = stringResource(R.string.home_empty_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = { onAddDebtWithCategory(DebtCategory.LOAN) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("empty_add_first_debt_btn"),
                shape = MaterialTheme.shapes.medium,
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "İlk Ödeme Planını Oluştur",
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = onAddSalary,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("empty_add_salary_btn"),
                shape = MaterialTheme.shapes.medium,
            ) {
                Icon(
                    imageVector = Icons.Filled.CurrencyExchange,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Maaş / Gelir Ekle (USD & EUR Kur Takibi)",
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                DebtCategory.entries.forEach { cat ->
                    AssistChip(
                        onClick = { onAddDebtWithCategory(cat) },
                        label = { Text(cat.shortTitleTr) },
                        leadingIcon = {
                            Icon(
                                imageVector = cat.icon(),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        modifier = Modifier.testTag("empty_cat_${cat.name.lowercase()}"),
                    )
                }
            }
        }
    }
}

@Composable
private fun PaydayBufferCard(
    buffer: PaydayBufferSummary,
    onEditPayday: () -> Unit,
) {
    val vade = LocalVadeColors.current
    val hasRequiredAmount = buffer.requiredBufferAmount > 0.0
    val pendingCount = buffer.itemsBeforePayday.count { it.isAmountPending }
    val hasPendingItems = pendingCount > 0
    val hasAnyUpcoming = buffer.itemsBeforePayday.isNotEmpty()

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("payday_buffer_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = if (hasAnyUpcoming) vade.dueSoon.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.large,
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = if (hasAnyUpcoming) vade.dueSoon else vade.paid,
                        modifier = Modifier.size(20.dp),
                    )
                    Column {
                        Text(
                            text = "Maaş Günü Nakit Tamponu",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${DateUtils.formatDateDayMonth(buffer.nextPaydayEpochDay)} maaşına ${buffer.daysUntilPayday} gün kaldı",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                AssistChip(
                    onClick = onEditPayday,
                    label = { Text("Ayın ${buffer.paydayOfMonth}'i") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.EditCalendar,
                            contentDescription = "Maaş gününü düzenle",
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    modifier = Modifier.testTag("edit_payday_chip"),
                )
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (hasAnyUpcoming) vade.dueSoonContainer.copy(alpha = 0.55f)
                else vade.paidContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when {
                                hasRequiredAmount && hasPendingItems ->
                                    "Maaş gününe kadar elde tutmanız gereken nakit (+$pendingCount ekstre bekliyor)"
                                hasRequiredAmount ->
                                    "Maaş gününe kadar elde tutmanız gereken nakit"
                                hasPendingItems ->
                                    "Maaş gününe kadar kesilecek ekstre bekliyor"
                                else ->
                                    "Maaş gününe kadar bekleyen ödeme yok!"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (hasAnyUpcoming) {
                            Text(
                                text = "${buffer.itemsBeforePayday.size} ödeme bekliyor",
                                style = MaterialTheme.typography.labelSmall,
                                color = vade.dueSoon,
                            )
                        }
                    }
                    Text(
                        text = if (!hasRequiredAmount && hasPendingItems) {
                            "Ekstre bekliyor"
                        } else {
                            maskedCurrency(buffer.requiredBufferAmount, showDecimals = false)
                        },
                        style = AmountBodyStyle,
                        fontWeight = FontWeight.Bold,
                        color = if (hasAnyUpcoming) vade.dueSoon else vade.paid,
                        modifier = Modifier.testTag("payday_buffer_amount_text"),
                    )
                }
            }

            if (buffer.itemsBeforePayday.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    buffer.itemsBeforePayday.take(3).forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "• ${item.title} (${DateUtils.formatDateDayMonth(item.dueDateEpochDay)})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (item.isAmountPending) {
                                    "Ekstre bekliyor"
                                } else {
                                    maskedCurrency(item.amount, showDecimals = false)
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (item.isAmountPending) vade.dueSoon else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    if (buffer.itemsBeforePayday.size > 3) {
                        Text(
                            text = "+${buffer.itemsBeforePayday.size - 3} ödeme daha",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HealthScoreMiniCard(
    health: FinancialHealthReport,
    onOpenReports: () -> Unit,
) {
    val vade = LocalVadeColors.current
    val scoreColor = when {
        health.score >= 75 -> vade.paid
        health.score >= 50 -> vade.dueSoon
        else -> vade.overdue
    }
    val scoreContainer = when {
        health.score >= 75 -> vade.paidContainer
        health.score >= 50 -> vade.dueSoonContainer
        else -> vade.overdueContainer
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onOpenReports)
            .testTag("home_health_score_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.large,
                )
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(scoreContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "${health.score}",
                        style = AmountBodyStyle,
                        fontWeight = FontWeight.Bold,
                        color = scoreColor,
                    )
                }
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.HealthAndSafety,
                            contentDescription = null,
                            tint = scoreColor,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Finansal Sağlık",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        StatusPill(
                            text = health.gradeLabelTr,
                            containerColor = scoreContainer,
                            contentColor = scoreColor,
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocalFireDepartment,
                            contentDescription = null,
                            tint = vade.dueSoon,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (health.onTimeStreak > 0) {
                                "${health.onTimeStreak} zamanında ödeme serisi • Detay →"
                            } else {
                                "Detaylı skor ve öneriler için dokunun →"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiAdvisorShortcutCard(
    uiState: VadePlanUiState,
    onOpenReports: () -> Unit,
) {
    val vade = LocalVadeColors.current
    val cachedReport = when (val s = uiState.aiAdvisorState) {
        is AiAdvisorUiState.Ready -> s.report
        is AiAdvisorUiState.Loading -> s.previousReport
        is AiAdvisorUiState.Error -> s.previousReport
        else -> null
    }
    val hasKey = uiState.geminiPreferences.hasApiKey

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onOpenReports)
            .testTag("home_ai_advisor_shortcut_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                    shape = MaterialTheme.shapes.large,
                )
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = "Gemini AI Danışman",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = cachedReport?.headline ?: "Gemini AI Finans Danışmanı",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (cachedReport != null) {
                        val (riskText, riskBg, riskFg) = when (cachedReport.riskLevel.uppercase()) {
                            "DUSUK" -> Triple("Düşük", vade.paidContainer, vade.paid)
                            "YUKSEK" -> Triple("Yüksek", vade.overdueContainer, vade.overdue)
                            else -> Triple("Orta", vade.dueSoonContainer, vade.dueSoon)
                        }
                        StatusPill(
                            text = riskText,
                            containerColor = riskBg,
                            contentColor = riskFg,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = when {
                        cachedReport != null -> "Son kişisel analiz hazır • Raporlar'da gör →"
                        hasKey -> "Borç kapatma ve nakit analizi oluştur →"
                        else -> "Kendi Gemini API anahtarınızla kişisel öneriler alın →"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PolicyRenewalAlertsCard(
    alerts: List<RenewalAlertItem>,
    onOpenAlert: (RenewalAlertItem) -> Unit,
    onOpenGoals: () -> Unit,
) {
    val vade = LocalVadeColors.current
    val hasOverdue = alerts.any { it.isOverdue || it.isDueToday }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_policy_renewal_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = if (hasOverdue) vade.overdue.copy(alpha = 0.5f) else vade.dueSoon.copy(alpha = 0.5f),
                    shape = MaterialTheme.shapes.large,
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        tint = if (hasOverdue) vade.overdue else vade.dueSoon,
                        modifier = Modifier.size(20.dp),
                    )
                    Column {
                        Text(
                            text = "Poliçe & Yenileme Uyarıları (${alerts.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Yasal erken yenileme penceresi açılan kayıtlar",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                TextButton(
                    onClick = onOpenGoals,
                    modifier = Modifier.testTag("home_renewal_all_btn"),
                ) {
                    Text("Tümü →")
                }
            }

            alerts.take(4).forEach { alert ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (alert.isOverdue || alert.isDueToday) {
                        vade.overdueContainer.copy(alpha = 0.5f)
                    } else {
                        vade.dueSoonContainer.copy(alpha = 0.55f)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenAlert(alert) }
                        .testTag("home_renewal_item_${alert.source.name.lowercase()}_${alert.sourceId}"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = alert.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${alert.category.shortTitleTr} · Bitiş: ${DateUtils.formatDateShort(alert.dueDateEpochDay)} (${alert.warningDaysBefore}g pencere)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusPill(
                            text = when {
                                alert.isOverdue -> "${-alert.daysRemaining}g geçti"
                                alert.isDueToday -> "Bugün!"
                                else -> "${alert.daysRemaining} gün"
                            },
                            containerColor = if (alert.isOverdue || alert.isDueToday) vade.overdueContainer else vade.dueSoonContainer,
                            contentColor = if (alert.isOverdue || alert.isDueToday) vade.overdue else vade.dueSoon,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeQuickActionsCard(
    modules: ModuleVisibility,
    onAddDebt: () -> Unit,
    onAddIncome: () -> Unit,
    onAddAsset: () -> Unit,
    onAddPerson: () -> Unit,
    onOpenVault: () -> Unit,
) {
    val vade = LocalVadeColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_quick_actions_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.large,
                )
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            QuickActionTile(
                label = "Borç",
                icon = Icons.Filled.AccountBalanceWallet,
                tint = MaterialTheme.colorScheme.primary,
                onClick = onAddDebt,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_action_debt"),
            )
            QuickActionTile(
                label = "Gelir",
                icon = Icons.Filled.TrendingUp,
                tint = vade.paid,
                onClick = onAddIncome,
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_action_income"),
            )
            if (modules.showSavingsAssets) {
                QuickActionTile(
                    label = "Varlık",
                    icon = Icons.Filled.Diamond,
                    tint = vade.dueSoon,
                    onClick = onAddAsset,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_action_asset"),
                )
            }
            if (modules.showVault) {
                QuickActionTile(
                    label = "Kasa",
                    icon = Icons.Filled.Lock,
                    tint = MaterialTheme.colorScheme.tertiary,
                    onClick = onOpenVault,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_action_vault"),
                )
            }
            if (modules.showPersonalLedger) {
                QuickActionTile(
                    label = "Kişi",
                    icon = Icons.Filled.People,
                    tint = vade.catCreditCard,
                    onClick = onAddPerson,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_action_person"),
                )
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(tint.copy(alpha = 0.10f))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}


