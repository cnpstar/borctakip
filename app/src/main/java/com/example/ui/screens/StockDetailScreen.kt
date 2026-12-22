package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.PriceChange
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AnnotatedStockTransaction
import com.example.data.DateUtils
import com.example.data.StockHoldingSummary
import com.example.data.StockPortfolioCalculator
import com.example.data.model.StockTransactionEntity
import com.example.data.model.StockTransactionType
import com.example.ui.components.DisplayFormatters
import com.example.ui.components.LocalDisplayFormat
import com.example.ui.components.LocalPrivacyMode
import com.example.ui.components.StatusPill
import com.example.ui.components.maskedCurrency
import com.example.ui.components.vadeEntrance
import com.example.ui.components.vadeTapScale
import com.example.ui.theme.AmountBodyStyle
import com.example.ui.theme.AmountDisplayStyle
import com.example.ui.theme.AmountTitleStyle
import com.example.ui.theme.LocalVadeColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockDetailScreen(
    holding: StockHoldingSummary,
    portfolioName: String,
    isRefreshing: Boolean,
    snackbarHostState: SnackbarHostState,
    onRefreshPrice: () -> Unit,
    onOpenManualPriceOverride: () -> Unit,
    onQuickAction: (StockTransactionType) -> Unit,
    onEditTransaction: (StockTransactionEntity) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val vade = LocalVadeColors.current
    val displayFormat = LocalDisplayFormat.current
    val privacyMode = displayFormat.privacyMode || LocalPrivacyMode.current
    val maskedBare = DisplayFormatters.formatMaskedValue(displayFormat.privacyMaskStyle, "")
    val dailyUp = holding.dailyChangePercent >= 0.0
    val soldShares = remember(holding.transactions) {
        holding.transactions
            .filter { it.transaction.type == StockTransactionType.SELL }
            .sumOf { it.transaction.quantity }
    }
    val reversedTransactions = remember(holding.transactions) {
        holding.transactions.reversed()
    }
    val yieldOnCostPct = if (holding.activeCostBasis > 1e-6) {
        (holding.totalDividends / holding.activeCostBasis) * 100.0
    } else 0.0

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("stock_detail_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = holding.displayCode,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            StatusPill(
                                text = "${holding.market.badgeTr} · ${holding.currency.code}",
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                        Text(
                            text = "${holding.companyName} • $portfolioName",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("stock_detail_back_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Geri",
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onOpenManualPriceOverride,
                        modifier = Modifier.testTag("stock_detail_manual_price_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PriceChange,
                            contentDescription = "Manuel fiyat girişi",
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    IconButton(
                        onClick = onRefreshPrice,
                        enabled = !isRefreshing,
                        modifier = Modifier.testTag("stock_detail_refresh_btn"),
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Fiyatı yenile",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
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
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Top Live Price & Position Value Card
                item(key = "detail_price_card") {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        text = if (holding.isManualOverride) "Manuel Birim Fiyat" else "Güncel Birim Fiyat",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = formatStockNativeMasked(holding.currentPrice, holding.currency, displayFormat, privacyMode),
                                        style = AmountDisplayStyle,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    if (holding.isManualOverride) {
                                        StatusPill(
                                            text = "Manuel Fiyat",
                                            containerColor = vade.dueSoonContainer,
                                            contentColor = vade.dueSoon,
                                        )
                                    } else {
                                        val dSign = if (dailyUp) "+" else ""
                                        StatusPill(
                                            text = if (privacyMode) maskedBare
                                            else "$dSign${String.format(Locale.forLanguageTag("tr-TR"), "%.2f", holding.dailyChangePercent)}%",
                                            containerColor = if (dailyUp) vade.paidContainer else vade.overdueContainer,
                                            contentColor = if (dailyUp) vade.paid else vade.overdue,
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Pozisyon: ${maskedCurrency(holding.marketValueTry)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }

                // 3 Distinct Cost Cards
                item(key = "detail_three_cost_cards") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Maliyet Analizi",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CostSummaryCard(
                                title = "1. Ham Alım Ort.",
                                value = formatStockNativeMasked(holding.rawAvgCost, holding.currency, displayFormat, privacyMode),
                                subtitle = "Bölünme öncesi alış",
                                modifier = Modifier
                                    .weight(1f)
                                    .vadeEntrance(1),
                            )
                            CostSummaryCard(
                                title = "2. Bölünme Sonrası",
                                value = formatStockNativeMasked(holding.splitAdjustedAvgCost, holding.currency, displayFormat, privacyMode),
                                subtitle = "Aktif lot maliyeti",
                                highlightColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .weight(1f)
                                    .vadeEntrance(2),
                            )
                        }
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = if (holding.isZeroCostStock) vade.paidContainer.copy(alpha = 0.6f)
                            else MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (holding.isZeroCostStock) vade.paid else MaterialTheme.colorScheme.outlineVariant,
                                    MaterialTheme.shapes.large,
                                )
                                .testTag("stock_detail_breakeven_card"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "3. ${StockPortfolioCalculator.DIVIDEND_BREAKEVEN_LABEL_TR}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Alınan kümülatif net temettüler toplam maliyetten düşülerek hesaplanır.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatStockNativeMasked(holding.dividendAdjustedAvgCost, holding.currency, displayFormat, privacyMode),
                                        style = AmountTitleStyle,
                                        fontWeight = FontWeight.Bold,
                                        color = if (holding.isZeroCostStock) vade.paid else MaterialTheme.colorScheme.primary,
                                    )
                                    if (holding.isZeroCostStock) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        StatusPill(
                                            text = "Sıfır Maliyet / Bedava Hisse",
                                            containerColor = vade.paid,
                                            contentColor = Color.White,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Detail Metrics Card (Lots, Dividends, Split Effect, Open/Realized/Total Return)
                item(key = "detail_metrics_card") {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            DetailRow(
                                label = "Lot Dökümü",
                                value = if (privacyMode) {
                                    "$maskedBare lot"
                                } else {
                                    "Alınan ${formatSharesLabel(holding.rawPurchasedShares)} + Bedelsiz ${formatSharesLabel(holding.totalBonusSharesAdded)} − Satılan ${formatSharesLabel(soldShares)} = ${formatSharesLabel(holding.currentShares)}"
                                },
                            )
                            DetailRow(
                                label = "Bedelsiz / Bölünme Etkisi",
                                value = if (privacyMode) {
                                    "${String.format(Locale.US, "%.2f", holding.cumulativeSplitFactor)}x çarpan"
                                } else {
                                    "${String.format(Locale.US, "%.2f", holding.cumulativeSplitFactor)}x çarpan (+${formatSharesLabel(holding.totalBonusSharesAdded)} lot)"
                                },
                            )
                            DetailRow(
                                label = "Toplam Temettü (Net)",
                                value = if (privacyMode) maskedBare
                                else "${formatStockNative(holding.totalDividends, holding.currency)} (Maliyet verimi %${String.format(Locale.forLanguageTag("tr-TR"), "%.1f", yieldOnCostPct)})",
                                valueColor = vade.paid,
                            )
                            val openSign = if (holding.unrealizedPnLNative >= 0.0) "+" else ""
                            DetailRow(
                                label = "Açık Kâr / Zarar",
                                value = if (privacyMode) maskedBare
                                else "$openSign${formatStockNative(holding.unrealizedPnLNative, holding.currency)} ($openSign${String.format(Locale.forLanguageTag("tr-TR"), "%.1f", holding.unrealizedPnLPercent)}%)",
                                valueColor = if (holding.unrealizedPnLNative >= 0.0) vade.paid else vade.overdue,
                            )
                            val realSign = if (holding.realizedPnL >= 0.0) "+" else ""
                            DetailRow(
                                label = "Realize Kâr / Zarar",
                                value = if (privacyMode) maskedBare
                                else "$realSign${formatStockNative(holding.realizedPnL, holding.currency)}",
                                valueColor = if (holding.realizedPnL >= 0.0) vade.paid else vade.overdue,
                            )
                            val totSign = if (holding.totalReturnNative >= 0.0) "+" else ""
                            DetailRow(
                                label = "Temettü Dahil Toplam Net Kazanç",
                                value = if (privacyMode) maskedBare
                                else "$totSign${formatStockNative(holding.totalReturnNative, holding.currency)} ($totSign${String.format(Locale.forLanguageTag("tr-TR"), "%.1f", holding.totalReturnPercent)}%)",
                                valueColor = if (holding.totalReturnNative >= 0.0) vade.paid else vade.overdue,
                                bold = true,
                            )
                        }
                    }
                }

                // 4 Quick Action Buttons
                item(key = "detail_quick_actions") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Hızlı İşlemler",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            QuickActionChipButton(
                                label = "+ Alış",
                                icon = Icons.Filled.Add,
                                tint = MaterialTheme.colorScheme.primary,
                                onClick = { onQuickAction(StockTransactionType.BUY) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("stock_detail_action_buy"),
                            )
                            QuickActionChipButton(
                                label = "− Satış",
                                icon = Icons.Filled.Remove,
                                tint = vade.overdue,
                                onClick = { onQuickAction(StockTransactionType.SELL) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("stock_detail_action_sell"),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            QuickActionChipButton(
                                label = "+ Temettü",
                                icon = Icons.Filled.Payments,
                                tint = vade.paid,
                                onClick = { onQuickAction(StockTransactionType.DIVIDEND) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("stock_detail_action_dividend"),
                            )
                            QuickActionChipButton(
                                label = "% Bedelsiz / Bölünme",
                                icon = Icons.Filled.Percent,
                                tint = vade.dueSoon,
                                onClick = { onQuickAction(StockTransactionType.SPLIT_BONUS) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("stock_detail_action_split"),
                            )
                        }
                    }
                }

                // Chronological Transaction History (newest first for readability, tap to edit/delete)
                item(key = "detail_tx_header") {
                    Text(
                        text = "İşlem Geçmişi (${holding.transactions.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }

                items(
                    items = reversedTransactions,
                    key = { "tx_${it.transaction.id}" },
                ) { row ->
                    StockTransactionHistoryRow(
                        row = row,
                        onClick = { onEditTransaction(row.transaction) },
                    )
                }

                // Fixed Legal Disclaimer
                item(key = "detail_legal_disclaimer") {
                    StockLegalDisclaimerCard()
                }
            }
        }
    }
}

@Composable
private fun CostSummaryCard(
    title: String,
    value: String,
    subtitle: String,
    highlightColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = AmountTitleStyle,
                fontWeight = FontWeight.Bold,
                color = highlightColor,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    bold: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.45f),
        )
        Text(
            text = value,
            style = if (bold) AmountBodyStyle else MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = valueColor,
            modifier = Modifier.weight(0.55f),
        )
    }
}

@Composable
private fun QuickActionChipButton(
    label: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    OutlinedButton(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier
            .heightIn(min = 48.dp)
            .vadeTapScale(interactionSource),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun StockTransactionHistoryRow(
    row: AnnotatedStockTransaction,
    onClick: () -> Unit,
) {
    val tx = row.transaction
    val vade = LocalVadeColors.current
    val displayFormat = LocalDisplayFormat.current
    val privacyMode = displayFormat.privacyMode || LocalPrivacyMode.current
    val maskedBare = DisplayFormatters.formatMaskedValue(displayFormat.privacyMaskStyle, "")
    val rowInteraction = remember { MutableInteractionSource() }

    val (badgeBg, badgeFg) = when (tx.type) {
        StockTransactionType.BUY -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        StockTransactionType.SELL -> vade.overdueContainer to vade.overdue
        StockTransactionType.DIVIDEND -> vade.paidContainer to vade.paid
        StockTransactionType.SPLIT_BONUS -> vade.dueSoonContainer to vade.dueSoon
    }

    val summaryText = when (tx.type) {
        StockTransactionType.BUY ->
            "${formatSharesMasked(tx.quantity, displayFormat, privacyMode)} lot @ ${formatStockNativeMasked(tx.unitPrice, tx.currency, displayFormat, privacyMode)}"
        StockTransactionType.SELL -> {
            val rSign = if (row.realizedPnLDelta >= 0.0) "+" else ""
            val pnlText = if (privacyMode) maskedBare else "$rSign${formatStockNative(row.realizedPnLDelta, tx.currency)}"
            "${formatSharesMasked(tx.quantity, displayFormat, privacyMode)} lot @ ${formatStockNativeMasked(tx.unitPrice, tx.currency, displayFormat, privacyMode)} · K/Z: $pnlText"
        }
        StockTransactionType.DIVIDEND ->
            "Net ${formatStockNativeMasked(row.computedDividendNet, tx.currency, displayFormat, privacyMode)}"
        StockTransactionType.SPLIT_BONUS -> {
            val pct = (tx.splitMultiplier - 1.0) * 100.0
            val bonusText = if (privacyMode) maskedBare else "+${formatSharesLabel(row.bonusSharesDelta)} lot"
            "${String.format(Locale.US, "%.2f", tx.splitMultiplier)}x (${if (pct > 0) "+%${pct.toInt()} bedelsiz" else "ters bölünme"}) · $bonusText"
        }
    }

    Surface(
        onClick = onClick,
        interactionSource = rowInteraction,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .vadeTapScale(rowInteraction, pressedScale = 0.98f)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
            .testTag("stock_tx_row_${tx.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatusPill(
                        text = tx.type.shortTitleTr,
                        containerColor = badgeBg,
                        contentColor = badgeFg,
                    )
                    Text(
                        text = DateUtils.formatDateShort(tx.transactionDateEpochDay),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                if (tx.notes.isNotBlank()) {
                    Text(
                        text = tx.notes,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(
                imageVector = Icons.Filled.Edit,
                contentDescription = "İşlemi düzenle",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
