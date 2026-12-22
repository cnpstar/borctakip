package com.example.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.FinancialLabEngine
import com.example.data.model.DebtCategory
import com.example.data.model.DebtWithInstallments
import com.example.ui.components.LocalMotionPrefs
import com.example.ui.components.maskedCurrency
import com.example.ui.components.vadeTabTransition
import com.example.ui.components.vadeTapScale
import com.example.ui.theme.AmountBodyStyle
import com.example.ui.theme.AmountTitleStyle
import com.example.ui.theme.LocalVadeColors
import java.util.Locale

private enum class FinancialLabTab(val labelTr: String) {
    REFINANCE("Refinansman"),
    CARD_TRAP("Kart Asgari Tuzağı"),
    EARLY_PAYOFF("Erken Kapatma"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinancialLabSheet(
    activeDebts: List<DebtWithInstallments>,
    onDismiss: () -> Unit,
) {
    val motionPrefs = LocalMotionPrefs.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    val selectedTab = FinancialLabTab.entries.getOrElse(selectedTabIndex) { FinancialLabTab.REFINANCE }

    val nonArchivedDebts = remember(activeDebts) {
        activeDebts.filter { !it.debt.isArchived && it.remainingTotal > 0.0 }
    }

    BackHandler(onBack = onDismiss)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Science,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "Finansal Laboratuvar",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "KKDF (%15) + BSMV (%15) dahil gerçek simülasyon",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("financial_lab_close_btn"),
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Kapat")
                }
            }

            // Tab chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(FinancialLabTab.entries.indices.toList()) { idx ->
                    val tab = FinancialLabTab.entries[idx]
                    val interaction = remember { MutableInteractionSource() }
                    FilterChip(
                        selected = selectedTabIndex == idx,
                        onClick = { selectedTabIndex = idx },
                        label = { Text(tab.labelTr, maxLines = 1) },
                        interactionSource = interaction,
                        modifier = Modifier
                            .vadeTapScale(interaction)
                            .testTag("financial_lab_tab_${tab.name.lowercase(Locale.US)}"),
                    )
                }
            }

            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    vadeTabTransition(
                        targetIndex = targetState.ordinal,
                        initialIndex = initialState.ordinal,
                        animationsEnabled = motionPrefs.animationsEnabled,
                    )
                },
                label = "financialLabTabContent",
            ) { tab ->
                when (tab) {
                    FinancialLabTab.REFINANCE -> RefinanceLabContent(debts = nonArchivedDebts)
                    FinancialLabTab.CARD_TRAP -> CardTrapLabContent(
                        debts = nonArchivedDebts.filter { it.debt.category == DebtCategory.CREDIT_CARD }
                            .ifEmpty { nonArchivedDebts },
                    )
                    FinancialLabTab.EARLY_PAYOFF -> EarlyPayoffLabContent(debts = nonArchivedDebts)
                }
            }
        }
    }
}

@Composable
private fun DebtAutoFillRow(
    debts: List<DebtWithInstallments>,
    selectedDebtId: Long?,
    onSelect: (DebtWithInstallments) -> Unit,
) {
    if (debts.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Aktif borçtan otomatik doldur",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(debts, key = { it.debt.id }) { dwi ->
                val interaction = remember { MutableInteractionSource() }
                FilterChip(
                    selected = selectedDebtId == dwi.debt.id,
                    onClick = { onSelect(dwi) },
                    label = {
                        Text(
                            text = dwi.debt.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    interactionSource = interaction,
                    modifier = Modifier.vadeTapScale(interaction),
                )
            }
        }
    }
}

@Composable
private fun RefinanceLabContent(debts: List<DebtWithInstallments>) {
    val vade = LocalVadeColors.current
    var selectedDebtId by rememberSaveable { mutableStateOf<Long?>(null) }
    var principalText by rememberSaveable { mutableStateOf("100000") }
    var currentMonthsText by rememberSaveable { mutableStateOf("18") }
    var currentRateText by rememberSaveable { mutableStateOf("3,99") }
    var newRateText by rememberSaveable { mutableStateOf("2,89") }
    var newMonthsText by rememberSaveable { mutableStateOf("18") }
    var fileFeeText by rememberSaveable { mutableStateOf("1000") }
    var includeTax by rememberSaveable { mutableStateOf(true) }

    val principal = DateUtils.parseTurkishDouble(principalText) ?: 0.0
    val currentMonths = (currentMonthsText.trim().toIntOrNull() ?: 0).coerceIn(0, 360)
    val currentRate = DateUtils.parseTurkishDecimal(currentRateText) ?: 0.0
    val newRate = DateUtils.parseTurkishDecimal(newRateText) ?: 0.0
    val newMonths = (newMonthsText.trim().toIntOrNull() ?: currentMonths).coerceIn(0, 360)
    val fileFee = (DateUtils.parseTurkishDouble(fileFeeText) ?: 0.0).coerceAtLeast(0.0)

    val result = remember(principal, currentMonths, currentRate, newRate, newMonths, fileFee, includeTax) {
        if (principal > 0.0 && currentMonths > 0 && newMonths > 0) {
            FinancialLabEngine.evaluateRefinancing(
                remainingPrincipalTry = principal,
                remainingMonths = currentMonths,
                currentMonthlyRatePercent = currentRate,
                newMonthlyRatePercent = newRate,
                newTermMonths = newMonths,
                fileFeeTry = fileFee,
                includeKkdfBsmv = includeTax,
            )
        } else {
            null
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DebtAutoFillRow(
            debts = debts,
            selectedDebtId = selectedDebtId,
            onSelect = { dwi ->
                selectedDebtId = dwi.debt.id
                principalText = formatPlainNumber(dwi.remainingTotal)
                val unpaidCount = dwi.installments.count { !it.isPaid }.coerceAtLeast(1)
                currentMonthsText = unpaidCount.toString()
                newMonthsText = unpaidCount.toString()
                currentRateText = if (dwi.debt.monthlyInterestRate > 0.0) {
                    formatPlainRate(dwi.debt.monthlyInterestRate)
                } else {
                    "3,99"
                }
                includeTax = dwi.debt.includeKkdfBsmv
            },
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LabNumberField(
                value = principalText,
                onValueChange = { principalText = it; selectedDebtId = null },
                label = "Kalan Anapara (₺)",
                modifier = Modifier.weight(1.3f),
            )
            LabNumberField(
                value = currentMonthsText,
                onValueChange = { currentMonthsText = it.filter { ch -> ch.isDigit() } },
                label = "Kalan Ay",
                keyboardType = KeyboardType.Number,
                modifier = Modifier.weight(0.7f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LabNumberField(
                value = currentRateText,
                onValueChange = { currentRateText = it },
                label = "Mevcut Faiz (%/ay)",
                modifier = Modifier.weight(1f),
            )
            LabNumberField(
                value = newRateText,
                onValueChange = { newRateText = it },
                label = "Yeni Faiz (%/ay)",
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LabNumberField(
                value = newMonthsText,
                onValueChange = { newMonthsText = it.filter { ch -> ch.isDigit() } },
                label = "Yeni Vade (Ay)",
                keyboardType = KeyboardType.Number,
                modifier = Modifier.weight(1f),
            )
            LabNumberField(
                value = fileFeeText,
                onValueChange = { fileFeeText = it },
                label = "Dosya Masrafı (₺)",
                modifier = Modifier.weight(1f),
            )
        }

        KkdfSwitchRow(checked = includeTax, onCheckedChange = { includeTax = it })

        if (result != null) {
            val accentColor = if (result.isProfitable) vade.paid else vade.overdue
            val containerColor = if (result.isProfitable) vade.paidContainer else vade.overdueContainer
            val maxCost = maxOf(result.currentTotalRemainingCost, result.newTotalCostWithFees, 1.0)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, accentColor.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                VerdictBanner(
                    title = result.verdictTitleTr,
                    detail = result.verdictDetailTr,
                    containerColor = containerColor,
                    contentColor = accentColor,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    MetricBlock(
                        label = "Net Fark",
                        value = maskedCurrency(kotlin.math.abs(result.netSavingsTry), showDecimals = false),
                        valueColor = accentColor,
                        prefix = if (result.isProfitable) "Tasarruf: " else "Ek Maliyet: ",
                    )
                    MetricBlock(
                        label = "Yeni Aylık Taksit",
                        value = maskedCurrency(result.newMonthlyPayment, showDecimals = false),
                        alignment = Alignment.End,
                    )
                }

                ComparisonBar(
                    label = "Mevcut Toplam Maliyet",
                    amountText = maskedCurrency(result.currentTotalRemainingCost, showDecimals = false),
                    fraction = (result.currentTotalRemainingCost / maxCost).toFloat(),
                    barColor = MaterialTheme.colorScheme.outline,
                )
                ComparisonBar(
                    label = "Refinansman + Masraf",
                    amountText = maskedCurrency(result.newTotalCostWithFees, showDecimals = false),
                    fraction = (result.newTotalCostWithFees / maxCost).toFloat(),
                    barColor = accentColor,
                )
            }
        }
        KkdfTransparencyNote(includeTax = includeTax)
    }
}

@Composable
private fun CardTrapLabContent(debts: List<DebtWithInstallments>) {
    val vade = LocalVadeColors.current
    var selectedDebtId by rememberSaveable { mutableStateOf<Long?>(null) }
    var balanceText by rememberSaveable { mutableStateOf("40000") }
    var rateText by rememberSaveable { mutableStateOf("4,25") }
    var customRatioText by rememberSaveable { mutableStateOf("") }
    var includeTax by rememberSaveable { mutableStateOf(true) }

    val balance = DateUtils.parseTurkishDouble(balanceText) ?: 0.0
    val rate = DateUtils.parseTurkishDecimal(rateText) ?: 4.25
    val customRatio = if (customRatioText.isBlank()) {
        null
    } else {
        DateUtils.parseTurkishDecimal(customRatioText)?.coerceIn(5.0, 100.0)
    }

    val result = remember(balance, rate, customRatio, includeTax) {
        if (balance > 0.0) {
            FinancialLabEngine.simulateMinimumPaymentTrap(
                balanceTry = balance,
                monthlyContractRatePercent = rate,
                minimumRatioPercent = customRatio,
                includeKkdfBsmv = includeTax,
            )
        } else {
            null
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DebtAutoFillRow(
            debts = debts,
            selectedDebtId = selectedDebtId,
            onSelect = { dwi ->
                selectedDebtId = dwi.debt.id
                balanceText = formatPlainNumber(dwi.remainingTotal)
                if (dwi.debt.monthlyInterestRate > 0.0) {
                    rateText = formatPlainRate(dwi.debt.monthlyInterestRate)
                }
                includeTax = dwi.debt.includeKkdfBsmv
            },
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LabNumberField(
                value = balanceText,
                onValueChange = { balanceText = it; selectedDebtId = null },
                label = "Kart Bakiyesi (₺)",
                modifier = Modifier.weight(1.2f),
            )
            LabNumberField(
                value = rateText,
                onValueChange = { rateText = it },
                label = "Akdi Faiz (%/ay)",
                modifier = Modifier.weight(0.8f),
            )
        }
        LabNumberField(
            value = customRatioText,
            onValueChange = { customRatioText = it },
            label = "Asgari Oran % (boş = BDDK: <50B %20, ≥50B %40)",
            modifier = Modifier.fillMaxWidth(),
        )
        KkdfSwitchRow(checked = includeTax, onCheckedChange = { includeTax = it })

        if (result != null) {
            val years = result.monthsToPayOff / 12
            val remMonths = result.monthsToPayOff % 12
            val durationLabel = if (years > 0) "$years yıl $remMonths ay" else "$remMonths ay"
            val title = if (result.reachedCap) {
                "Süre 240+ ay tavanına ulaştı!"
            } else {
                "Sadece asgari ödeme ile $durationLabel sürer"
            }
            val multiplierStr = String.format(Locale.forLanguageTag("tr-TR"), "%.2fx", result.interestMultiplier)
            val maxVal = maxOf(result.totalPaidTry, result.initialDebt, 1.0)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, vade.overdue.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                VerdictBanner(
                    title = title,
                    detail = "Asgari oran %${result.minimumRatioPercent.toInt()} • Toplam ödeme başlangıç borcunun $multiplierStr katı.",
                    containerColor = vade.overdueContainer,
                    contentColor = vade.overdue,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    MetricBlock(
                        label = "İlk Ay Asgari",
                        value = maskedCurrency(result.firstMonthMinimumPayment, showDecimals = false),
                    )
                    MetricBlock(
                        label = "Faiz + Vergi Yükü",
                        value = maskedCurrency(result.totalInterestAndTaxTry, showDecimals = false),
                        valueColor = vade.overdue,
                        alignment = Alignment.End,
                    )
                }

                ComparisonBar(
                    label = "Başlangıç Kart Borcu",
                    amountText = maskedCurrency(result.initialDebt, showDecimals = false),
                    fraction = (result.initialDebt / maxVal).toFloat(),
                    barColor = MaterialTheme.colorScheme.primary,
                )
                ComparisonBar(
                    label = "Toplam Geri Ödeme",
                    amountText = maskedCurrency(result.totalPaidTry, showDecimals = false),
                    fraction = (result.totalPaidTry / maxVal).toFloat(),
                    barColor = vade.overdue,
                )
            }
        }
        KkdfTransparencyNote(includeTax = includeTax)
    }
}

@Composable
private fun EarlyPayoffLabContent(debts: List<DebtWithInstallments>) {
    val vade = LocalVadeColors.current
    var selectedDebtId by rememberSaveable { mutableStateOf<Long?>(null) }
    var principalText by rememberSaveable { mutableStateOf("120000") }
    var monthsText by rememberSaveable { mutableStateOf("24") }
    var rateText by rememberSaveable { mutableStateOf("3,49") }
    var lumpSumText by rememberSaveable { mutableStateOf("25000") }
    var includeTax by rememberSaveable { mutableStateOf(true) }

    val principal = DateUtils.parseTurkishDouble(principalText) ?: 0.0
    val months = (monthsText.trim().toIntOrNull() ?: 0).coerceIn(0, 360)
    val rate = DateUtils.parseTurkishDecimal(rateText) ?: 0.0
    val lumpSum = (DateUtils.parseTurkishDouble(lumpSumText) ?: 0.0).coerceAtLeast(0.0)

    val result = remember(principal, months, rate, lumpSum, includeTax) {
        if (principal > 0.0 && months > 0) {
            FinancialLabEngine.evaluateEarlyLumpSum(
                remainingPrincipalTry = principal,
                remainingMonths = months,
                monthlyRatePercent = rate,
                extraLumpSumTry = lumpSum,
                includeKkdfBsmv = includeTax,
            )
        } else {
            null
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DebtAutoFillRow(
            debts = debts,
            selectedDebtId = selectedDebtId,
            onSelect = { dwi ->
                selectedDebtId = dwi.debt.id
                principalText = formatPlainNumber(dwi.remainingTotal)
                monthsText = dwi.installments.count { !it.isPaid }.coerceAtLeast(1).toString()
                if (dwi.debt.monthlyInterestRate > 0.0) {
                    rateText = formatPlainRate(dwi.debt.monthlyInterestRate)
                }
                includeTax = dwi.debt.includeKkdfBsmv
            },
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LabNumberField(
                value = principalText,
                onValueChange = { principalText = it; selectedDebtId = null },
                label = "Kalan Anapara (₺)",
                modifier = Modifier.weight(1.3f),
            )
            LabNumberField(
                value = monthsText,
                onValueChange = { monthsText = it.filter { ch -> ch.isDigit() } },
                label = "Kalan Ay",
                keyboardType = KeyboardType.Number,
                modifier = Modifier.weight(0.7f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LabNumberField(
                value = rateText,
                onValueChange = { rateText = it },
                label = "Aylık Faiz (%/ay)",
                modifier = Modifier.weight(0.9f),
            )
            LabNumberField(
                value = lumpSumText,
                onValueChange = { lumpSumText = it },
                label = "Ekstra Peşin Ödeme (₺)",
                modifier = Modifier.weight(1.1f),
            )
        }

        KkdfSwitchRow(checked = includeTax, onCheckedChange = { includeTax = it })

        if (result != null) {
            val maxInt = maxOf(result.baselineInterestAndTax, result.acceleratedInterestAndTax, 1.0)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, vade.paid.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                VerdictBanner(
                    title = if (result.monthsSaved > 0) {
                        "${result.monthsSaved} ay erken kurtulursun!"
                    } else {
                        "Faiz yükün azalır"
                    },
                    detail = "${result.baselineMonths} ay yerine ${result.acceleratedMonths} ayda kapanış simüle edildi.",
                    containerColor = vade.paidContainer,
                    contentColor = vade.paid,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    MetricBlock(
                        label = "Faiz + Vergi Tasarrufu",
                        value = maskedCurrency(result.interestAndTaxSaved, showDecimals = false),
                        valueColor = vade.paid,
                    )
                    MetricBlock(
                        label = "Aynı Vadede Taksit",
                        value = maskedCurrency(result.newMonthlyPaymentSameTerm, showDecimals = false),
                        alignment = Alignment.End,
                    )
                }

                ComparisonBar(
                    label = "Mevcut Faiz + Vergi",
                    amountText = maskedCurrency(result.baselineInterestAndTax, showDecimals = false),
                    fraction = (result.baselineInterestAndTax / maxInt).toFloat(),
                    barColor = MaterialTheme.colorScheme.outline,
                )
                ComparisonBar(
                    label = "Peşin Sonrası Faiz + Vergi",
                    amountText = maskedCurrency(result.acceleratedInterestAndTax, showDecimals = false),
                    fraction = (result.acceleratedInterestAndTax / maxInt).toFloat(),
                    barColor = vade.paid,
                )
            }
        }
        KkdfTransparencyNote(includeTax = includeTax)
    }
}

@Composable
private fun LabNumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    keyboardType: KeyboardType = KeyboardType.Decimal,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        singleLine = true,
        modifier = modifier,
    )
}

@Composable
private fun KkdfSwitchRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "KKDF (%15) + BSMV (%15) Dahil",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Bireysel kredi ve kart faizine 1.30x vergi çarpanı uygular",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun VerdictBanner(
    title: String,
    detail: String,
    containerColor: Color,
    contentColor: Color,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(containerColor)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = contentColor,
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall,
            color = contentColor.copy(alpha = 0.9f),
        )
    }
}

@Composable
private fun MetricBlock(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    prefix: String = "",
    alignment: Alignment.Horizontal = Alignment.Start,
) {
    Column(horizontalAlignment = alignment) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "$prefix$value",
            style = AmountTitleStyle,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ComparisonBar(
    label: String,
    amountText: String,
    fraction: Float,
    barColor: Color,
) {
    val motionPrefs = LocalMotionPrefs.current
    val animated by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = if (motionPrefs.animationsEnabled) {
            tween(durationMillis = 420, easing = FastOutSlowInEasing)
        } else {
            tween(durationMillis = 0)
        },
        label = "labBar_$label",
    )
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = amountText,
                style = AmountBodyStyle,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        LinearProgressIndicator(
            progress = { animated },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape),
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            strokeCap = StrokeCap.Round,
        )
    }
}

@Composable
private fun KkdfTransparencyNote(includeTax: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Filled.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = if (includeTax) {
                "Bilgi: Hesaplamalara Türkiye bireysel tüketici kredisi/kart vergi oranı (%15 KKDF + %15 BSMV = 1.30x) dahildir. Sonuçlar bilgilendirme amaçlıdır."
            } else {
                "Bilgi: Vergisiz (saf akdi faiz) gösteriliyor. Bireysel kredilerde gerçek maliyet için KKDF+BSMV anahtarını açık tutun."
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun formatPlainNumber(value: Double): String {
    val rounded = kotlin.math.round(value * 100.0) / 100.0
    return if (rounded == rounded.toLong().toDouble()) {
        rounded.toLong().toString()
    } else {
        String.format(Locale.forLanguageTag("tr-TR"), "%.2f", rounded)
    }
}

private fun formatPlainRate(value: Double): String =
    String.format(Locale.forLanguageTag("tr-TR"), "%.2f", value)
