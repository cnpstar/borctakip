package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.model.DebtWithInstallments
import com.example.data.model.ExchangeRateState
import com.example.data.model.LedgerCurrency
import com.example.ui.theme.AmountBodyStyle
import com.example.ui.theme.AmountTitleStyle
import com.example.ui.theme.LocalVadeColors
import java.util.Locale
import kotlin.math.abs

enum class ArchiveRateAsset(
    val shortLabel: String,
    val fullLabel: String,
    val unitPrefix: String,
) {
    USD("USD", "Amerikan Doları", "1 USD"),
    EUR("EUR", "Euro", "1 EUR"),
    GOLD_GRAM("Gram Altın", "Gram Altın", "1 Gr"),
    GOLD_QUARTER("Çeyrek", "Çeyrek Altın", "1 Çeyrek"),
}

@Composable
fun DebtExchangeCard(
    remainingDebtAmount: Double,
    amountLabel: String,
    fx: ExchangeRateState,
    onRefreshRates: () -> Unit,
    onAddDebt: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val vade = LocalVadeColors.current
    val gradient = Brush.linearGradient(
        colors = listOf(vade.heroStart, vade.heroEnd),
    )

    val debtInUsd = fx.usdToTry?.takeIf { it > 0.0 }?.let { rate ->
        if (remainingDebtAmount > 0.0) remainingDebtAmount / rate else null
    }
    val debtInEur = fx.eurToTry?.takeIf { it > 0.0 }?.let { rate ->
        if (remainingDebtAmount > 0.0) remainingDebtAmount / rate else null
    }
    val debtInGoldGrams = fx.goldGramTry?.takeIf { it > 0.0 }?.let { rate ->
        if (remainingDebtAmount > 0.0) remainingDebtAmount / rate else null
    }
    val debtInQuarterGold = fx.goldQuarterTry?.takeIf { it > 0.0 }?.let { rate ->
        if (remainingDebtAmount > 0.0) remainingDebtAmount / rate else null
    }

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
            .testTag("debt_fx_card"),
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
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Filled.CurrencyExchange,
                        contentDescription = null,
                        tint = Color(0xFFFAD384),
                        modifier = Modifier.size(20.dp),
                    )
                    Column {
                        Text(
                            text = "Borç — Canlı Döviz & Altın",
                            style = MaterialTheme.typography.titleSmall,
                            color = vade.heroText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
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
                    modifier = Modifier.testTag("refresh_debt_fx_rates_btn"),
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

            if (remainingDebtAmount > 0.0) {
                Text(
                    text = "$amountLabel: ${maskedCurrency(remainingDebtAmount)}",
                    style = AmountBodyStyle,
                    color = vade.heroSubtext,
                )
                Spacer(modifier = Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        DebtCurrencyEquivalentTile(
                            code = "USD",
                            equivalent = debtInUsd?.let { maskedUsd(it) } ?: "—",
                            unitRate = fx.usdToTry?.let { "1 USD = ${DateUtils.formatRate(it)}" } ?: "Kur yükleniyor",
                            modifier = Modifier
                                .weight(1f)
                                .testTag("debt_usd_tile"),
                        )
                        DebtCurrencyEquivalentTile(
                            code = "EUR",
                            equivalent = debtInEur?.let { maskedEur(it) } ?: "—",
                            unitRate = fx.eurToTry?.let { "1 EUR = ${DateUtils.formatRate(it)}" } ?: "Kur yükleniyor",
                            modifier = Modifier
                                .weight(1f)
                                .testTag("debt_eur_tile"),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        DebtCurrencyEquivalentTile(
                            code = "GRAM ALTIN",
                            equivalent = debtInGoldGrams?.let { maskedGoldGrams(it) } ?: "—",
                            unitRate = fx.goldGramTry?.let {
                                "1 Gr = ${DateUtils.formatCurrency(it, showDecimals = false)}"
                            } ?: if (fx.isLoading) "Canlı altın yükleniyor" else "Altın kuru alınamadı",
                            modifier = Modifier
                                .weight(1f)
                                .testTag("debt_gold_gram_tile"),
                        )
                        DebtCurrencyEquivalentTile(
                            code = "ÇEYREK ALTIN",
                            equivalent = debtInQuarterGold?.let { maskedQuarterGold(it) } ?: "—",
                            unitRate = fx.goldQuarterTry?.let {
                                "1 Çeyrek = ${DateUtils.formatCurrency(it, showDecimals = false)}"
                            } ?: if (fx.isLoading) "Canlı altın yükleniyor" else "Altın kuru alınamadı",
                            modifier = Modifier
                                .weight(1f)
                                .testTag("debt_gold_quarter_tile"),
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        DebtCurrencyEquivalentTile(
                            code = "1 USD",
                            equivalent = fx.usdToTry?.let { DateUtils.formatRate(it) } ?: "—",
                            unitRate = "Amerikan Doları",
                            modifier = Modifier.weight(1f),
                        )
                        DebtCurrencyEquivalentTile(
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
                        DebtCurrencyEquivalentTile(
                            code = "1 GR ALTIN",
                            equivalent = fx.goldGramTry?.let { DateUtils.formatCurrency(it, false) } ?: "—",
                            unitRate = "Canlı Gram Altın",
                            modifier = Modifier.weight(1f),
                        )
                        DebtCurrencyEquivalentTile(
                            code = "1 ÇEYREK",
                            equivalent = fx.goldQuarterTry?.let { DateUtils.formatCurrency(it, false) } ?: "—",
                            unitRate = "Canlı Çeyrek Altın",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = onAddDebt,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White.copy(alpha = 0.18f),
                        contentColor = vade.heroText,
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fx_card_add_debt_btn"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Aktif Borç Yok · Yeni Borç Ekle")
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
private fun DebtCurrencyEquivalentTile(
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
fun CreditArchiveSectionHeader(
    archivedCount: Int,
    totalArchivedPaid: Double,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val vade = LocalVadeColors.current
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "archiveArrowRotation",
    )

    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (archivedCount > 0) vade.paidContainer.copy(alpha = 0.42f) else MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .vadePressScale(pressedScale = 0.975f, onClick = onToggleExpanded)
            .testTag("credit_archive_header"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = if (archivedCount > 0) vade.paid.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.large,
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(vade.paid.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Inventory2,
                    contentDescription = "Kredi Arşivi",
                    tint = vade.paid,
                    modifier = Modifier.size(22.dp),
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Kredi Arşivi",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    StatusPill(
                        text = "$archivedCount kayıt",
                        containerColor = vade.paidContainer,
                        contentColor = vade.paid,
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (archivedCount > 0) {
                        "Toplam ödenen: ${maskedCurrency(totalArchivedPaid, false)} · O gün vs bugün kur kıyası"
                    } else {
                        "Tüm taksitleri biten krediler otomatik burada saklanır"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Icon(
                imageVector = Icons.Filled.ExpandMore,
                contentDescription = if (expanded) "Kredi arşivini daralt" else "Kredi arşivini aç",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(24.dp)
                    .rotate(arrowRotation),
            )
        }
    }
}

@Composable
fun ArchivedDebtCard(
    debtWithInstallments: DebtWithInstallments,
    liveFx: ExchangeRateState,
    onOpenDetail: () -> Unit,
    onEditRates: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val debt = debtWithInstallments.debt
    val vade = LocalVadeColors.current
    val catColor = debt.category.accentColor()
    val paidAmount = if (debtWithInstallments.paidTotal > 0.0) {
        debtWithInstallments.paidTotal
    } else {
        debtWithInstallments.totalPlanned
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .vadePressScale(pressedScale = 0.97f, onClick = onOpenDetail)
            .testTag("archived_debt_card_${debt.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = vade.paid.copy(alpha = 0.35f),
                    shape = MaterialTheme.shapes.large,
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(vade.paidContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = debt.category.icon(),
                        contentDescription = debt.category.titleTr,
                        tint = vade.paid,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = debt.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            if (debt.institution.isNotBlank()) {
                                append(debt.institution)
                                append(" · ")
                            }
                            append(debt.category.shortTitleTr)
                            if (debtWithInstallments.totalInstallmentCount > 1) {
                                append(" · ${debtWithInstallments.paidCount}/${debtWithInstallments.totalInstallmentCount} taksit")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                StatusPill(
                    text = "Tamamlandı",
                    containerColor = vade.paidContainer,
                    contentColor = vade.paid,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column {
                    Text(
                        text = "Toplam Ödenen",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = maskedCurrency(paidAmount, false),
                        style = AmountTitleStyle,
                        fontWeight = FontWeight.Bold,
                        color = vade.paid,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Kapanış Tarihi",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = DateUtils.formatDateShort(debtWithInstallments.effectiveArchivedDateEpochDay),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = catColor,
                    )
                }
            }

            HistoricalRateComparisonSection(
                debtWithInstallments = debtWithInstallments,
                liveFx = liveFx,
                onEditRates = onEditRates,
            )
        }
    }
}

@Composable
fun HistoricalRateComparisonSection(
    debtWithInstallments: DebtWithInstallments,
    liveFx: ExchangeRateState,
    onEditRates: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val debt = debtWithInstallments.debt
    val vade = LocalVadeColors.current
    val paidBasis = if (debtWithInstallments.paidTotal > 0.0) {
        debtWithInstallments.paidTotal
    } else {
        debtWithInstallments.totalPlanned
    }
    val closingDateLabel = DateUtils.formatDateShort(debtWithInstallments.effectiveArchivedDateEpochDay)

    var selectedAsset by remember(debt.id) {
        val defaultAsset = when {
            (debt.archivedUsdRate ?: 0.0) > 0.0 -> ArchiveRateAsset.USD
            (debt.archivedEurRate ?: 0.0) > 0.0 -> ArchiveRateAsset.EUR
            (debt.archivedGoldGramRate ?: 0.0) > 0.0 -> ArchiveRateAsset.GOLD_GRAM
            (debt.archivedGoldQuarterRate ?: 0.0) > 0.0 -> ArchiveRateAsset.GOLD_QUARTER
            else -> ArchiveRateAsset.USD
        }
        mutableStateOf(defaultAsset)
    }

    fun archivedRateFor(asset: ArchiveRateAsset): Double? = when (asset) {
        ArchiveRateAsset.USD -> debt.archivedUsdRate?.takeIf { it > 0.0 }
        ArchiveRateAsset.EUR -> debt.archivedEurRate?.takeIf { it > 0.0 }
        ArchiveRateAsset.GOLD_GRAM -> debt.archivedGoldGramRate?.takeIf { it > 0.0 }
        ArchiveRateAsset.GOLD_QUARTER -> debt.archivedGoldQuarterRate?.takeIf { it > 0.0 }
    }

    fun liveRateFor(asset: ArchiveRateAsset): Double? = when (asset) {
        ArchiveRateAsset.USD -> liveFx.usdToTry?.takeIf { it > 0.0 }
        ArchiveRateAsset.EUR -> liveFx.eurToTry?.takeIf { it > 0.0 }
        ArchiveRateAsset.GOLD_GRAM -> liveFx.goldGramTry?.takeIf { it > 0.0 }
        ArchiveRateAsset.GOLD_QUARTER -> liveFx.goldQuarterTry?.takeIf { it > 0.0 }
    }

    val closingRate = archivedRateFor(selectedAsset)
    val currentRate = liveRateFor(selectedAsset)

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("archive_fx_comparison_${debt.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Filled.TrendingUp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "O Gün vs Bugün Kur Kıyaslaması",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(
                    onClick = onEditRates,
                    modifier = Modifier.testTag("edit_archive_rates_btn_${debt.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Kurları Düzenle")
                }
            }

            val motionPrefs = LocalMotionPrefs.current
            val haptic = LocalHapticFeedback.current
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ArchiveRateAsset.entries.forEach { asset ->
                    val arch = archivedRateFor(asset)
                    val cur = liveRateFor(asset)
                    val pctSuffix = if (arch != null && cur != null && arch > 0.0) {
                        val pct = ((cur - arch) / arch) * 100.0
                        val sign = if (pct >= 0) "+" else ""
                        " $sign${pct.toInt()}%"
                    } else {
                        ""
                    }
                    val chipInteraction = remember { MutableInteractionSource() }
                    FilterChip(
                        selected = selectedAsset == asset,
                        onClick = {
                            if (motionPrefs.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            selectedAsset = asset
                        },
                        interactionSource = chipInteraction,
                        label = {
                            Text(
                                text = "${asset.shortLabel}$pctSuffix",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                            )
                        },
                        modifier = Modifier
                            .vadeTapScale(chipInteraction, pressedScale = 0.93f)
                            .testTag("archive_asset_chip_${debt.id}_${asset.name.lowercase(Locale.US)}"),
                    )
                }
            }

            if (closingRate != null && closingRate > 0.0) {
                val showRateDecimals = selectedAsset == ArchiveRateAsset.USD || selectedAsset == ArchiveRateAsset.EUR
                val closingRateText = DateUtils.formatCurrency(closingRate, showDecimals = showRateDecimals)
                val currentRateText = currentRate?.let { DateUtils.formatCurrency(it, showDecimals = showRateDecimals) } ?: "—"
                val pctChange = currentRate?.let { ((it - closingRate) / closingRate) * 100.0 }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Kapanış ($closingDateLabel)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "${selectedAsset.unitPrefix} = $closingRateText",
                            style = AmountBodyStyle,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(horizontal = 6.dp)
                            .size(18.dp),
                    )

                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = "Bugün Canlı",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = currentRateText,
                            style = AmountBodyStyle,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                if (pctChange != null) {
                    val sign = if (pctChange >= 0) "+" else ""
                    val pctLabel = String.format(Locale.forLanguageTag("tr-TR"), "%s%%%.1f", sign, pctChange)
                    val isIncrease = pctChange >= 0.0
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${selectedAsset.fullLabel} kur değişimi",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        StatusPill(
                            text = pctLabel,
                            containerColor = if (isIncrease) vade.dueSoonContainer else vade.paidContainer,
                            contentColor = if (isIncrease) vade.dueSoon else vade.paid,
                        )
                    }
                }

                if (paidBasis > 0.0) {
                    val equivalentAtClosing = paidBasis / closingRate
                    val todayValueOfClosingEquivalent = currentRate?.let { equivalentAtClosing * it }
                    val todayEquivalentOfSameTry = currentRate?.let { paidBasis / it }
                    val tryDiff = todayValueOfClosingEquivalent?.let { it - paidBasis }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "O Gün Karşılığı",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = formatMaskedAssetAmount(equivalentAtClosing, selectedAsset),
                                    style = AmountBodyStyle,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                todayValueOfClosingEquivalent?.let { todayVal ->
                                    Text(
                                        text = "Bugün değeri: ${maskedCurrency(todayVal, false)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "Aynı TL Bugün",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = todayEquivalentOfSameTry?.let {
                                        formatMaskedAssetAmount(it, selectedAsset)
                                    } ?: "—",
                                    style = AmountBodyStyle,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                tryDiff?.let { diff ->
                                    val fmt = LocalDisplayFormat.current
                                    val privacy = fmt.privacyMode || LocalPrivacyMode.current
                                    val prefix = if (diff >= 0.0) "+" else "-"
                                    val diffText = if (privacy) {
                                        DisplayFormatters.formatMaskedValue(fmt.privacyMaskStyle, "₺")
                                    } else {
                                        "$prefix${DateUtils.formatCurrency(abs(diff), showDecimals = false)}"
                                    }
                                    Text(
                                        text = "Kur farkı: $diffText",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (diff >= 0.0) vade.dueSoon else vade.paid,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = "${selectedAsset.fullLabel} için kapanış kuru kayıtlı değil. \"Kurları Düzenle\" ile kapanış günündeki kuru girerek bugünkü kurla kıyaslayabilirsiniz.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun formatMaskedAssetAmount(amount: Double, asset: ArchiveRateAsset): String = when (asset) {
    ArchiveRateAsset.USD -> maskedUsd(amount)
    ArchiveRateAsset.EUR -> maskedEur(amount)
    ArchiveRateAsset.GOLD_GRAM -> maskedGoldGrams(amount)
    ArchiveRateAsset.GOLD_QUARTER -> maskedQuarterGold(amount)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditArchivedRatesDialog(
    debtWithInstallments: DebtWithInstallments,
    liveFx: ExchangeRateState,
    onDismiss: () -> Unit,
    onSave: (
        archivedAtEpochDay: Long?,
        usdRate: Double?,
        eurRate: Double?,
        goldGramRate: Double?,
        goldQuarterRate: Double?,
    ) -> Unit,
) {
    val debt = debtWithInstallments.debt
    var selectedDateEpoch by remember(debt.id) {
        mutableLongStateOf(debtWithInstallments.effectiveArchivedDateEpochDay)
    }
    var showDatePicker by remember { mutableStateOf(false) }

    fun formatEditableRate(value: Double?): String = value?.takeIf { it > 0.0 }?.let {
        if (abs(it - it.toLong()) < 0.005) it.toLong().toString()
        else String.format(Locale.US, "%.2f", it)
    }.orEmpty()

    var usdText by remember(debt.id) { mutableStateOf(formatEditableRate(debt.archivedUsdRate)) }
    var eurText by remember(debt.id) { mutableStateOf(formatEditableRate(debt.archivedEurRate)) }
    var goldGramText by remember(debt.id) { mutableStateOf(formatEditableRate(debt.archivedGoldGramRate)) }
    var goldQuarterText by remember(debt.id) { mutableStateOf(formatEditableRate(debt.archivedGoldQuarterRate)) }

    fun parseRate(raw: String): Double? = DateUtils.parseTurkishDouble(raw)?.takeIf { it > 0.0 }

    val parsedUsd = parseRate(usdText)
    val liveUsd = liveFx.usdToTry?.takeIf { it > 0.0 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "Kapanış Tarihi ve Kurları",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = debt.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_archive_date_btn"),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Kapanış Tarihi: ${DateUtils.formatDateShort(selectedDateEpoch)}")
                }

                if (liveFx.hasRates || liveFx.hasGoldRate) {
                    TextButton(
                        onClick = {
                            liveFx.usdToTry?.let { usdText = formatEditableRate(it) }
                            liveFx.eurToTry?.let { eurText = formatEditableRate(it) }
                            liveFx.goldGramTry?.let { goldGramText = formatEditableRate(it) }
                            liveFx.goldQuarterTry?.let { goldQuarterText = formatEditableRate(it) }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("fill_live_archive_rates_btn"),
                    ) {
                        Icon(Icons.Filled.CurrencyExchange, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Güncel Canlı Kurları Doldur")
                    }
                }

                OutlinedTextField(
                    value = usdText,
                    onValueChange = { usdText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                    label = { Text("Kapanış USD Kuru (₺)") },
                    placeholder = { Text("Örn. 20.00") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_archive_usd_input"),
                )

                OutlinedTextField(
                    value = eurText,
                    onValueChange = { eurText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                    label = { Text("Kapanış EUR Kuru (₺)") },
                    placeholder = { Text("Örn. 22.50") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_archive_eur_input"),
                )

                OutlinedTextField(
                    value = goldGramText,
                    onValueChange = { input ->
                        val cleaned = input.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }
                        goldGramText = cleaned
                    },
                    label = { Text("Kapanış Gram Altın (₺)") },
                    placeholder = { Text("Örn. 1850") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_archive_gold_gram_input"),
                )

                OutlinedTextField(
                    value = goldQuarterText,
                    onValueChange = { goldQuarterText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                    label = { Text("Kapanış Çeyrek Altın (₺)") },
                    placeholder = {
                        val autoQuarter = parseRate(goldGramText)?.let { it * LedgerCurrency.QUARTER_GOLD_GRAMS }
                        Text(
                            if (autoQuarter != null) {
                                "Boş bırakılırsa ≈ ${DateUtils.formatCurrency(autoQuarter, false)}"
                            } else {
                                "Örn. 3050"
                            }
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_archive_gold_quarter_input"),
                )

                if (parsedUsd != null && liveUsd != null) {
                    val pct = ((liveUsd - parsedUsd) / parsedUsd) * 100.0
                    val sign = if (pct >= 0) "+" else ""
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "USD: ${DateUtils.formatRate(parsedUsd)} → ${DateUtils.formatRate(liveUsd)} ($sign${pct.toInt()}%)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val gram = parseRate(goldGramText)
                    val quarter = parseRate(goldQuarterText) ?: gram?.let { it * LedgerCurrency.QUARTER_GOLD_GRAMS }
                    onSave(
                        selectedDateEpoch,
                        parseRate(usdText),
                        parseRate(eurText),
                        gram,
                        quarter,
                    )
                },
                modifier = Modifier.testTag("save_archive_rates_btn"),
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

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateUtils.epochDayToUtcMillis(selectedDateEpoch),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            selectedDateEpoch = DateUtils.millisUtcToEpochDay(millis)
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
