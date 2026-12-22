package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.model.IncomeCategory
import com.example.data.model.IncomeEntity
import com.example.data.model.IncomeFrequency
import com.example.ui.VadePlanUiState
import com.example.ui.components.DisplayFormatters
import com.example.ui.components.LocalDisplayFormat
import com.example.ui.components.LocalPrivacyMode
import com.example.ui.components.StatusPill
import com.example.ui.components.maskedCurrency
import com.example.ui.components.maskedEur
import com.example.ui.components.maskedGoldGrams
import com.example.ui.components.maskedQuarterGold
import com.example.ui.components.maskedUsd
import com.example.ui.components.vadePressScale
import com.example.ui.components.vadeTapScale
import com.example.ui.sheets.icon
import com.example.ui.theme.AmountBodyStyle
import com.example.ui.theme.AmountTitleStyle
import com.example.ui.theme.LocalVadeColors
import java.util.Locale

fun LazyListScope.incomeSectionItems(
    uiState: VadePlanUiState,
    onSelectIncomeCategory: (IncomeCategory?) -> Unit,
    onRefreshRates: () -> Unit,
    onAddIncome: (IncomeCategory) -> Unit,
    onEditIncome: (IncomeEntity) -> Unit,
    onToggleIncomeActive: (Long, Boolean) -> Unit,
) {
    item(key = "salary_fx_card") {
        SalaryExchangeCard(
            uiState = uiState,
            onRefreshRates = onRefreshRates,
            onAddSalary = { onAddIncome(IncomeCategory.SALARY) },
        )
    }

    item(key = "income_category_filters") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = uiState.selectedIncomeCategoryFilter == null,
                onClick = { onSelectIncomeCategory(null) },
                label = { Text("Tümü (${uiState.incomes.size})") },
                modifier = Modifier.testTag("filter_income_all"),
            )
            IncomeCategory.entries.forEach { cat ->
                val count = uiState.incomes.count { it.category == cat }
                val chipInteraction = remember { MutableInteractionSource() }
                FilterChip(
                    selected = uiState.selectedIncomeCategoryFilter == cat,
                    onClick = { onSelectIncomeCategory(cat) },
                    label = { Text("${cat.shortTitleTr} ($count)") },
                    leadingIcon = {
                        Icon(
                            imageVector = cat.icon(),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    interactionSource = chipInteraction,
                    modifier = Modifier
                        .vadeTapScale(chipInteraction)
                        .testTag("filter_income_${cat.name.lowercase(Locale.US)}"),
                )
            }
        }
    }

    item(key = "income_monthly_summary_strip") {
        val vade = LocalVadeColors.current
        Surface(
            modifier = Modifier.fillMaxWidth(),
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
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "${DateUtils.formatMonthYear(uiState.currentMonth)} Toplam Gelir",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = maskedCurrency(uiState.currentMonthIncomeTotal),
                        style = AmountTitleStyle,
                        fontWeight = FontWeight.Bold,
                        color = vade.paid,
                        modifier = Modifier.testTag("income_month_total_text"),
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Aylık Net Kalan",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = maskedCurrency(uiState.currentMonthNetBalance, showDecimals = false),
                        style = AmountBodyStyle,
                        fontWeight = FontWeight.Bold,
                        color = if (uiState.currentMonthNetBalance >= 0.0) vade.paid else vade.overdue,
                    )
                }
            }
        }
    }

    if (uiState.filteredIncomes.isEmpty()) {
        item(key = "incomes_empty") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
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
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AccountBalanceWallet,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(44.dp),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Henüz gelir kaydı eklenmedi",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Maaş, kira geliri veya ek gelirlerinizi ekleyerek aylık net kalan bakiyenizi ve maaşınızın güncel döviz karşılığını takip edin.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onAddIncome(IncomeCategory.SALARY) },
                            modifier = Modifier.testTag("incomes_empty_add_salary_btn"),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Maaş Ekle")
                        }
                        TextButton(
                            onClick = { onAddIncome(IncomeCategory.RENT) },
                            modifier = Modifier.testTag("incomes_empty_add_rent_btn"),
                        ) {
                            Text("Kira Geliri Ekle")
                        }
                    }
                }
            }
        }
    } else {
        items(
            items = uiState.filteredIncomes,
            key = { "income_${it.id}" },
        ) { income ->
            IncomeRowCard(
                income = income,
                onClick = { onEditIncome(income) },
                onToggleActive = { active -> onToggleIncomeActive(income.id, active) },
            )
        }
    }
}

@Composable
fun SalaryExchangeCard(
    uiState: VadePlanUiState,
    onRefreshRates: () -> Unit,
    onAddSalary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fx = uiState.exchangeRateState
    val vade = LocalVadeColors.current
    val gradient = Brush.linearGradient(
        colors = listOf(vade.heroStart, vade.heroEnd),
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(gradient)
            .drawBehind {
                drawCircle(
                    color = Color.White.copy(alpha = 0.06f),
                    radius = size.minDimension * 0.6f,
                    center = Offset(size.width * 0.9f, size.height * 0.15f),
                )
            }
            .padding(18.dp)
            .testTag("salary_fx_card"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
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
                        imageVector = Icons.Filled.CurrencyExchange,
                        contentDescription = null,
                        tint = Color(0xFFFAD384),
                        modifier = Modifier.size(20.dp),
                    )
                    Column {
                        Text(
                            text = "Maaş — Canlı Döviz & Altın",
                            style = MaterialTheme.typography.titleSmall,
                            color = vade.heroText,
                        )
                        val meta = buildString {
                            if (fx.rateDateLabel.isNotBlank()) append(fx.rateDateLabel)
                            if (fx.sourceLabel.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append(fx.sourceLabel)
                            }
                            if (fx.goldSourceLabel.isNotBlank()) {
                                if (isNotEmpty()) append(" · ")
                                append(fx.goldSourceLabel)
                            }
                            if (fx.isFromCache && isNotEmpty()) append(" (Önbellek)")
                        }
                        if (meta.isNotBlank()) {
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = vade.heroSubtext,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onRefreshRates,
                    enabled = !fx.isLoading,
                    modifier = Modifier.testTag("refresh_fx_rates_btn"),
                ) {
                    if (fx.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = vade.heroText,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Kurları yenile",
                            tint = vade.heroText,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (uiState.currentMonthSalaryTotal > 0.0) {
                Text(
                    text = "Aylık Maaş: ${maskedCurrency(uiState.currentMonthSalaryTotal)}",
                    style = AmountBodyStyle,
                    color = vade.heroSubtext,
                )
                Spacer(modifier = Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CurrencyEquivalentTile(
                            code = "USD",
                            equivalent = uiState.salaryInUsd?.let { maskedUsd(it) } ?: "—",
                            unitRate = fx.usdToTry?.let { "1 USD = ${DateUtils.formatRate(it)}" } ?: "Kur yükleniyor",
                            modifier = Modifier
                                .weight(1f)
                                .testTag("salary_usd_tile"),
                        )
                        CurrencyEquivalentTile(
                            code = "EUR",
                            equivalent = uiState.salaryInEur?.let { maskedEur(it) } ?: "—",
                            unitRate = fx.eurToTry?.let { "1 EUR = ${DateUtils.formatRate(it)}" } ?: "Kur yükleniyor",
                            modifier = Modifier
                                .weight(1f)
                                .testTag("salary_eur_tile"),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CurrencyEquivalentTile(
                            code = "GRAM ALTIN",
                            equivalent = uiState.salaryInGoldGrams?.let { maskedGoldGrams(it) } ?: "—",
                            unitRate = fx.goldGramTry?.let {
                                "1 Gr = ${DateUtils.formatCurrency(it, showDecimals = false)}"
                            } ?: if (fx.isLoading) "Canlı altın yükleniyor" else "Altın kuru alınamadı",
                            modifier = Modifier
                                .weight(1f)
                                .testTag("salary_gold_gram_tile"),
                        )
                        CurrencyEquivalentTile(
                            code = "ÇEYREK ALTIN",
                            equivalent = uiState.salaryInQuarterGold?.let { maskedQuarterGold(it) } ?: "—",
                            unitRate = fx.goldQuarterTry?.let {
                                "1 Çeyrek = ${DateUtils.formatCurrency(it, showDecimals = false)}"
                            } ?: if (fx.isLoading) "Canlı altın yükleniyor" else "Altın kuru alınamadı",
                            modifier = Modifier
                                .weight(1f)
                                .testTag("salary_gold_quarter_tile"),
                        )
                    }
                }
            } else {
                // Show live USD/EUR/Gold reference rates + CTA to add salary
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CurrencyEquivalentTile(
                            code = "1 USD",
                            equivalent = fx.usdToTry?.let { DateUtils.formatRate(it) } ?: "—",
                            unitRate = "Amerikan Doları",
                            modifier = Modifier.weight(1f),
                        )
                        CurrencyEquivalentTile(
                            code = "1 EUR",
                            equivalent = fx.eurToTry?.let { DateUtils.formatRate(it) } ?: "—",
                            unitRate = "Euro",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CurrencyEquivalentTile(
                            code = "1 GR ALTIN",
                            equivalent = fx.goldGramTry?.let { DateUtils.formatCurrency(it, false) } ?: "—",
                            unitRate = "Canlı Gram Altın",
                            modifier = Modifier.weight(1f),
                        )
                        CurrencyEquivalentTile(
                            code = "1 ÇEYREK",
                            equivalent = fx.goldQuarterTry?.let { DateUtils.formatCurrency(it, false) } ?: "—",
                            unitRate = "Canlı Çeyrek Altın",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = onAddSalary,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White.copy(alpha = 0.18f),
                        contentColor = vade.heroText,
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fx_card_add_salary_btn"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Maaşını Ekle, Döviz & Altın Karşılığını Gör")
                }
            }

            fx.errorMessage?.let { err ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = err,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFFD8A8),
                )
            }
        }
    }
}

@Composable
private fun CurrencyEquivalentTile(
    code: String,
    equivalent: String,
    unitRate: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.13f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = code,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = Color(0xFFFAD384),
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = equivalent,
            style = AmountTitleStyle,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = unitRate,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFD2EBE9),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun IncomeRowCard(
    income: IncomeEntity,
    onClick: () -> Unit,
    onToggleActive: (Boolean) -> Unit,
) {
    val vade = LocalVadeColors.current
    val accent = if (income.isActive) vade.paid else MaterialTheme.colorScheme.outline

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .vadePressScale(onClick = onClick)
            .testTag("income_card_${income.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.large,
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = income.category.icon(),
                    contentDescription = income.category.titleTr,
                    tint = accent,
                    modifier = Modifier.size(22.dp),
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = income.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (income.isActive) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatusPill(
                        text = income.frequency.titleTr,
                        containerColor = if (income.frequency == IncomeFrequency.MONTHLY_RECURRING) {
                            vade.paidContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        contentColor = if (income.frequency == IncomeFrequency.MONTHLY_RECURRING) {
                            vade.paid
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Text(
                        text = if (income.source.isNotBlank()) income.source else DateUtils.formatDateShort(income.dateEpochDay),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                val displayFormat = LocalDisplayFormat.current
                val isPrivacy = displayFormat.privacyMode || LocalPrivacyMode.current
                Text(
                    text = if (isPrivacy) {
                        DisplayFormatters.formatMaskedValue(displayFormat.privacyMaskStyle, "₺")
                    } else {
                        "+${DateUtils.formatCurrency(income.amount, showDecimals = false)}"
                    },
                    style = AmountBodyStyle,
                    fontWeight = FontWeight.Bold,
                    color = if (income.isActive) vade.paid else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (income.frequency == IncomeFrequency.MONTHLY_RECURRING) {
                    Switch(
                        checked = income.isActive,
                        onCheckedChange = onToggleActive,
                        modifier = Modifier.testTag("income_active_switch_${income.id}"),
                    )
                } else {
                    Text(
                        text = DateUtils.formatDateDayMonth(income.dateEpochDay),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
