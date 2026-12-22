package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.PayoffStrategy
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Lock
import com.example.data.model.AnnualExpenseEntity
import com.example.data.model.ExchangeRateState
import com.example.data.model.GoalCurrency
import com.example.data.model.SavingsGoalEntity
import com.example.data.model.TagUtils
import com.example.data.model.VaultItemEntity
import com.example.ui.VadePlanUiState
import com.example.ui.components.AnimatedCurrencyText
import com.example.ui.components.FinancialMilestonesCard
import com.example.ui.components.LocalDisplayFormat
import com.example.ui.components.LocalPrivacyMode
import com.example.ui.components.StatusPill
import com.example.ui.components.maskedAmount
import com.example.ui.components.maskedCurrency
import com.example.ui.components.vadeEntrance
import com.example.ui.components.vadePressScale
import com.example.ui.components.vadeTapScale
import com.example.ui.theme.AmountBodyStyle
import com.example.ui.theme.AmountDisplayStyle
import com.example.ui.theme.AmountTitleStyle
import com.example.ui.theme.LocalVadeColors
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun GoalsSimulatorScreen(
    uiState: VadePlanUiState,
    onSetExtraPayment: (Double) -> Unit,
    onSetStrategy: (PayoffStrategy) -> Unit,
    onAddGoal: () -> Unit,
    onEditGoal: (SavingsGoalEntity) -> Unit,
    onContributeGoal: (SavingsGoalEntity, Double) -> Unit,
    onAddAnnualExpense: () -> Unit,
    onEditAnnualExpense: (AnnualExpenseEntity) -> Unit,
    onMarkAnnualExpensePaid: (AnnualExpenseEntity) -> Unit,
    onCopyVaultItem: (VaultItemEntity) -> Unit = {},
    onLinkVaultToAnnualExpense: (AnnualExpenseEntity) -> Unit = {},
    onOpenFinancialLab: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var contributingGoalId by rememberSaveable { mutableStateOf<Long?>(null) }
    val contributingGoal = remember(contributingGoalId, uiState.savingsGoals) {
        contributingGoalId?.let { id -> uiState.savingsGoals.firstOrNull { it.id == id } }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("goals_simulator_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "debt_free_countdown_card") {
            DebtFreeCountdownCard(uiState = uiState)
        }

        item(key = "payoff_simulator_card") {
            PayoffSimulatorCard(
                uiState = uiState,
                onSetExtraPayment = onSetExtraPayment,
                onSetStrategy = onSetStrategy,
            )
        }

        item(key = "financial_lab_entry_card") {
            FinancialLabEntryCard(onClick = onOpenFinancialLab)
        }

        item(key = "goals_milestones_card") {
            FinancialMilestonesCard(summary = uiState.milestones)
        }

        // Annual & Periodic Surprise Expenses + Monthly Reserve Section
        if (uiState.personalization.moduleVisibility.showAnnualExpenses) {
            item(key = "annual_expenses_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EventRepeat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = "Yıllık Giderler & Poliçeler (${uiState.annualExpenses.size})",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    TextButton(
                        onClick = onAddAnnualExpense,
                        modifier = Modifier.testTag("add_annual_expense_header_btn"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Ekle")
                    }
                }
            }

            item(key = "annual_reserve_summary_card") {
                AnnualReserveSummaryCard(
                    yearlyTotal = uiState.annualYearlyTotal,
                    monthlyReserve = uiState.annualMonthlyReserveTotal,
                    count = uiState.annualExpenses.size,
                    onAdd = onAddAnnualExpense,
                )
            }

            if (uiState.annualExpenses.isNotEmpty()) {
                items(
                    items = uiState.annualExpenses,
                    key = { "annual_${it.id}" },
                ) { expense ->
                    AnnualExpenseRowCard(
                        expense = expense,
                        linkedVaultItems = uiState.vaultItemsByAnnualExpenseId[expense.id].orEmpty(),
                        showVaultModule = uiState.personalization.moduleVisibility.showVault,
                        onClick = { onEditAnnualExpense(expense) },
                        onMarkPaid = { onMarkAnnualExpensePaid(expense) },
                        onCopyVaultItem = onCopyVaultItem,
                        onLinkVault = { onLinkVaultToAnnualExpense(expense) },
                    )
                }
            }
        }

        item(key = "savings_goals_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Savings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = "Birikim Hedefleri (${uiState.savingsGoals.size})",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                TextButton(
                    onClick = onAddGoal,
                    modifier = Modifier.testTag("add_goal_header_btn"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Yeni Hedef")
                }
            }
        }

        if (uiState.savingsGoals.isEmpty()) {
            item(key = "savings_empty_card") {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                shape = MaterialTheme.shapes.extraLarge,
                            )
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Flag,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(40.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "İlk birikim hedefinizi belirleyin",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Acil durum fonu, tatil veya yatırım için TL, USD ya da EUR cinsinden hedef oluşturup canlı kurla ilerlemenizi takip edin.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onAddGoal,
                            modifier = Modifier.testTag("empty_add_goal_btn"),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Birikim Hedefi Ekle")
                        }
                    }
                }
            }
        } else {
            items(
                items = uiState.savingsGoals,
                key = { "goal_${it.id}" },
            ) { goal ->
                SavingsGoalCard(
                    goal = goal,
                    fx = uiState.exchangeRateState,
                    onClick = { onEditGoal(goal) },
                    onQuickContribute = { contributingGoalId = goal.id },
                )
            }
        }
    }

    contributingGoal?.let { goal ->
        GoalContributionDialog(
            goal = goal,
            onDismiss = { contributingGoalId = null },
            onConfirm = { delta ->
                onContributeGoal(goal, delta)
                contributingGoalId = null
            },
        )
    }
}

@Composable
private fun DebtFreeCountdownCard(
    uiState: VadePlanUiState,
) {
    val vade = LocalVadeColors.current
    val sim = uiState.simulationResult
    val gradient = Brush.linearGradient(colors = listOf(vade.heroStart, vade.heroEnd))

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .vadeEntrance(0)
            .clip(MaterialTheme.shapes.extraLarge)
            .background(gradient)
            .drawBehind {
                drawCircle(
                    color = Color.White.copy(alpha = 0.06f),
                    radius = size.minDimension * 0.65f,
                    center = Offset(size.width * 0.9f, size.height * 0.15f),
                )
            }
            .padding(20.dp)
            .testTag("debt_free_countdown_card"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = Color(0xFFFAD384),
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Borçsuz Tarih Geri Sayımı",
                    style = MaterialTheme.typography.titleSmall,
                    color = vade.heroSubtext,
                )
            }

            if (uiState.debtFreeDateEpochDay == null) {
                Text(
                    text = "Tebrikler, aktif borcunuz yok!",
                    style = MaterialTheme.typography.headlineSmall,
                    color = vade.heroText,
                )
                Text(
                    text = "Artık tüm enerjinizi aşağıdan birikim hedeflerinize odaklayabilirsiniz.",
                    style = MaterialTheme.typography.bodySmall,
                    color = vade.heroSubtext,
                )
            } else {
                val targetMonth = sim.simulatedDebtFreeMonth ?: DateUtils.yearMonthOf(uiState.debtFreeDateEpochDay)
                Text(
                    text = DateUtils.formatMonthYear(targetMonth),
                    style = AmountDisplayStyle,
                    color = vade.heroText,
                    modifier = Modifier.testTag("debt_free_target_month"),
                )

                val subtitle = if (sim.monthsSaved > 0) {
                    "Ekstra ödemeyle ${sim.monthsSaved} ay erken borçsuz kalıyorsunuz! (${sim.simulatedMonthsRemaining} ay kaldı)"
                } else {
                    "Mevcut planla borçsuz güne ${uiState.debtFreeDaysRemaining} gün (${sim.baselineMonthsRemaining} ay) kaldı."
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (sim.monthsSaved > 0) Color(0xFF8EF0D0) else vade.heroSubtext,
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "Kalan Toplam Borç",
                            style = MaterialTheme.typography.labelSmall,
                            color = vade.heroSubtext,
                        )
                        Text(
                            text = maskedCurrency(uiState.totalActiveRemainingBalance, showDecimals = false),
                            style = AmountBodyStyle,
                            fontWeight = FontWeight.Bold,
                            color = vade.heroText,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Son Taksit Tarihi",
                            style = MaterialTheme.typography.labelSmall,
                            color = vade.heroSubtext,
                        )
                        Text(
                            text = DateUtils.formatDateShort(uiState.debtFreeDateEpochDay),
                            style = AmountBodyStyle,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFAD384),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PayoffSimulatorCard(
    uiState: VadePlanUiState,
    onSetExtraPayment: (Double) -> Unit,
    onSetStrategy: (PayoffStrategy) -> Unit,
) {
    val sim = uiState.simulationResult
    val vade = LocalVadeColors.current
    val maxSlider = max(25_000f, (uiState.currentMonthNetBalance.coerceAtLeast(0.0) * 1.2).toFloat())
        .coerceAtMost(200_000f)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("payoff_simulator_card"),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Speed,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Column {
                    Text(
                        text = "Erken Ödeme Simülatörü",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Aylık ekstra ödeme ile borçların ne kadar kısalacağını test edin",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (sim.totalRemainingDebt <= 0.0) {
                Text(
                    text = "Simülasyon için aktif borç planı eklemeniz yeterlidir.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                // Strategy selector
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    PayoffStrategy.entries.forEach { strat ->
                        val chipInteraction = remember { MutableInteractionSource() }
                        FilterChip(
                            selected = sim.strategy == strat,
                            onClick = { onSetStrategy(strat) },
                            label = { Text(strat.titleTr) },
                            interactionSource = chipInteraction,
                            modifier = Modifier
                                .vadeTapScale(chipInteraction)
                                .testTag("sim_strategy_${strat.name.lowercase(Locale.US)}"),
                        )
                    }
                }
                Text(
                    text = sim.strategy.descTr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                // Extra payment slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Aylık Ekstra Ödeme",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    val isPrivacy = LocalDisplayFormat.current.privacyMode || LocalPrivacyMode.current
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!isPrivacy && sim.monthlyExtraPayment > 0.0) {
                            Text(
                                text = "+",
                                style = AmountTitleStyle,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        AnimatedCurrencyText(
                            amount = sim.monthlyExtraPayment,
                            style = AmountTitleStyle,
                            color = MaterialTheme.colorScheme.primary,
                            showDecimals = false,
                            modifier = Modifier.testTag("sim_extra_amount_text"),
                        )
                    }
                }

                Slider(
                    value = sim.monthlyExtraPayment.toFloat().coerceIn(0f, maxSlider),
                    onValueChange = { raw ->
                        val stepped = ((raw / 500f).roundToInt() * 500).toDouble()
                        onSetExtraPayment(stepped)
                    },
                    valueRange = 0f..maxSlider,
                    modifier = Modifier.testTag("sim_extra_slider"),
                )

                // Quick shortcuts including Net Balance synergy!
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AssistChip(
                        onClick = { onSetExtraPayment(0.0) },
                        label = { Text("Sıfırla") },
                    )
                    listOf(2_000.0, 5_000.0, 10_000.0).forEach { amt ->
                        AssistChip(
                            onClick = { onSetExtraPayment(amt) },
                            label = { Text("+${DateUtils.formatCompactCurrency(amt)}") },
                        )
                    }
                    if (uiState.currentMonthNetBalance >= 1_000.0) {
                        val thirtyPct = ((uiState.currentMonthNetBalance * 0.30) / 500.0).roundToInt() * 500.0
                        if (thirtyPct >= 500.0) {
                            AssistChip(
                                onClick = { onSetExtraPayment(thirtyPct) },
                                label = { Text("Net Kalan %30") },
                                modifier = Modifier.testTag("sim_net_shortcut_chip"),
                            )
                        }
                    }
                }

                // Result highlight strip
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = if (sim.monthsSaved > 0) vade.paidContainer.copy(alpha = 0.7f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = if (sim.monthsSaved > 0) "Kazanılan Süre" else "Standart Süre",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = if (sim.monthsSaved > 0) {
                                        "${sim.monthsSaved} ay daha erken!"
                                    } else {
                                        "${sim.baselineMonthsRemaining} ay"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (sim.monthsSaved > 0) vade.paid else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Yeni Bitiş",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = sim.simulatedDebtFreeMonth?.let { DateUtils.formatMonthYear(it) } ?: "—",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        if (sim.estimatedInterestSaved > 1.0) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sim_interest_savings_row"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Tahmini Faiz + Vergi Tasarrufu",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                val isPrivacy = LocalDisplayFormat.current.privacyMode || LocalPrivacyMode.current
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (!isPrivacy) {
                                        Text(
                                            text = "+",
                                            style = AmountBodyStyle,
                                            fontWeight = FontWeight.Bold,
                                            color = vade.paid,
                                        )
                                    }
                                    AnimatedCurrencyText(
                                        amount = sim.estimatedInterestSaved,
                                        style = AmountBodyStyle,
                                        color = vade.paid,
                                        showDecimals = false,
                                    )
                                }
                            }
                        }
                    }
                }

                // Top payoff order list
                if (sim.debtOutcomes.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Önerilen Kapatma Sırası",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        sim.debtOutcomes.take(5).forEachIndexed { idx, outcome ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "${idx + 1}. ${outcome.title}",
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (outcome.monthlyInterestRate > 0.0) {
                                        Text(
                                            text = "${com.example.data.InterestCalculator.formatPercent(outcome.monthlyInterestRate)}/ay",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = vade.dueSoon,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = buildString {
                                        append("${outcome.simulatedMonths} ay")
                                        if (outcome.monthsSaved > 0) append(" (-${outcome.monthsSaved})")
                                        if (outcome.estimatedInterestSaved > 10.0) {
                                            append(" · ${maskedCurrency(outcome.estimatedInterestSaved, false)}")
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (outcome.monthsSaved > 0) vade.paid else MaterialTheme.colorScheme.onSurfaceVariant,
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
private fun FinancialLabEntryCard(
    onClick: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .vadePressScale(onClick = onClick)
            .testTag("goals_financial_lab_card"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f),
                    shape = MaterialTheme.shapes.extraLarge,
                )
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Calculate,
                    contentDescription = "Finansal Laboratuvar",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(24.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Finansal Laboratuvar",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Refinansman Kârlılığı • Kart Asgari Tuzağı • Erken Kapatma",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
            )
        }
    }
}

@Composable
private fun SavingsGoalCard(
    goal: SavingsGoalEntity,
    fx: ExchangeRateState,
    onClick: () -> Unit,
    onQuickContribute: () -> Unit,
) {
    val vade = LocalVadeColors.current
    val pct = (goal.progressFraction * 100).toInt()
    val completed = goal.progressFraction >= 1f

    val tlEquivalent: Double? = when (goal.currency) {
        GoalCurrency.TRY -> null
        GoalCurrency.USD -> fx.usdToTry?.let { goal.targetAmount * it }
        GoalCurrency.EUR -> fx.eurToTry?.let { goal.targetAmount * it }
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .vadePressScale(onClick = onClick)
            .testTag("savings_goal_card_${goal.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.large,
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = goal.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        StatusPill(
                            text = goal.currency.code,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    goal.targetDateEpochDay?.let { targetDay ->
                        Text(
                            text = "Hedef tarih: ${DateUtils.formatDateShort(targetDay)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                OutlinedButton(
                    onClick = onQuickContribute,
                    modifier = Modifier.testTag("goal_contribute_btn_${goal.id}"),
                ) {
                    Text("+ Ekle", style = MaterialTheme.typography.labelMedium)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = "${maskedAmount(goal.currentAmount, goal.currency)} / ${maskedAmount(goal.targetAmount, goal.currency)}",
                    style = AmountBodyStyle,
                    fontWeight = FontWeight.Bold,
                    color = if (completed) vade.paid else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "%$pct",
                    style = AmountBodyStyle,
                    fontWeight = FontWeight.Bold,
                    color = vade.paid,
                )
            }

            LinearProgressIndicator(
                progress = { goal.progressFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                color = vade.paid,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round,
            )

            if (tlEquivalent != null) {
                Text(
                    text = "Güncel kurla hedef karşılığı: ≈ ${maskedCurrency(tlEquivalent, showDecimals = false)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun GoalContributionDialog(
    goal: SavingsGoalEntity,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${goal.title} — Birikim Ekle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Mevcut birikim: ${maskedAmount(goal.currentAmount, goal.currency)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        error = null
                    },
                    label = { Text("Eklenecek Tutar (${goal.currency.symbol})") },
                    placeholder = { Text("Örn: 2500") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("goal_contrib_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val value = text.replace(",", ".").trim().toDoubleOrNull()
                    if (value == null || value == 0.0) {
                        error = "Geçerli bir tutar girin."
                    } else {
                        onConfirm(value)
                    }
                },
                modifier = Modifier.testTag("goal_contrib_save_btn"),
            ) {
                Text("Ekle")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal")
            }
        },
    )
}

@Composable
private fun AnnualReserveSummaryCard(
    yearlyTotal: Double,
    monthlyReserve: Double,
    count: Int,
    onAdd: () -> Unit,
) {
    val vade = LocalVadeColors.current
    Surface(
        modifier = Modifier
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
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.extraLarge,
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (count == 0) {
                Text(
                    text = "Trafik (14g), Kasko (30g), DASK (60g), Konut/Yangın (30g), Araç Muayene ve MTV kayıtlarınızı ekleyin. Yasal en erken yenileme penceresi açıldığında otomatik uyarı alın ve aylık yedek tutarınızı görün.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = onAdd,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("empty_add_annual_expense_btn"),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("İlk Yıllık Gideri Ekle")
                }
            } else {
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
                                color = MaterialTheme.colorScheme.tertiary,
                                showDecimals = false,
                                modifier = Modifier.testTag("annual_monthly_reserve_text"),
                            )
                            Text(
                                text = " / ay",
                                style = AmountTitleStyle,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Yıllık Toplam",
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
                Text(
                    text = "$count dönemsel gider sürpriz olmadan aylık bütçenize yayıldı.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AnnualExpenseRowCard(
    expense: AnnualExpenseEntity,
    linkedVaultItems: List<VaultItemEntity>,
    showVaultModule: Boolean,
    onClick: () -> Unit,
    onMarkPaid: () -> Unit,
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
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = expense.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${expense.category.titleTr} • ${expense.recurrence.titleTr}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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
                        text = "Yedek: ${maskedCurrency(expense.monthlyReserveAmount, showDecimals = false)}/ay",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }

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
                            "Bitiş: ${DateUtils.formatDateShort(expense.nextDueDateEpochDay)} · ${expense.effectiveWarningDays} günlük erken yenileme penceresinde"
                        } else {
                            "Uyarı: ${expense.effectiveWarningDays}g önce · Yenileme $daysUntilOpens gün sonra açılır"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (inRenewalWindow) vade.dueSoon else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                OutlinedButton(
                    onClick = onMarkPaid,
                    modifier = Modifier.testTag("annual_mark_paid_btn_${expense.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Yenilendi", style = MaterialTheme.typography.labelMedium)
                }
            }

            if (showVaultModule) {
                Spacer(modifier = Modifier.height(8.dp))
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
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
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
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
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

