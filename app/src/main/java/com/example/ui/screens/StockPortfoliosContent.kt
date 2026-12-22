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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CandlestickChart
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.PortfolioSummary
import com.example.data.StockHoldingSummary
import com.example.data.StockPortfolioCalculator
import com.example.data.model.ExchangeRateState
import com.example.data.model.PortfolioColor
import com.example.data.model.StockCurrency
import com.example.data.model.StockPortfolioEntity
import com.example.ui.VadePlanUiState
import com.example.ui.components.DisplayFormatters
import com.example.ui.components.LocalDisplayFormat
import com.example.ui.components.LocalPrivacyMode
import com.example.ui.components.PortfolioAllocationDonutCard
import com.example.ui.components.PortfolioPerformanceAndIncomeCard
import com.example.ui.components.SecondaryCurrencyTag
import com.example.ui.components.StatusPill
import com.example.ui.components.VadeDisplayFormat
import com.example.ui.components.maskedCurrency
import com.example.ui.components.vadePressScale
import com.example.ui.components.vadeTapScale
import com.example.ui.theme.AmountBodyStyle
import com.example.ui.theme.AmountDisplayStyle
import com.example.ui.theme.AmountTitleStyle
import com.example.ui.theme.LocalVadeColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AssetsSubTab(val labelTr: String) {
    METALS_FX("Maden & Döviz"),
    STOCKS("Hisse Portföyleri"),
}

const val STOCK_LEGAL_DISCLAIMER_TR =
    "Burada yer alan fiyat, grafik, temettü ve getiri verileri bilgilendirme ve kişisel takip amaçlıdır; 15 dk gecikmeli veya tahminî olabilir, yatırım tavsiyesi değildir."

@Composable
fun UnifiedNetAssetsHeroBanner(
    totalCombinedTry: Double,
    metalsFxTry: Double,
    stocksTry: Double,
    fx: ExchangeRateState,
    showStocksBreakdown: Boolean,
    modifier: Modifier = Modifier,
) {
    val vade = LocalVadeColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("unified_net_assets_banner"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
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
                        text = "Toplam Net Varlık Portföyü",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = maskedCurrency(totalCombinedTry),
                        style = AmountDisplayStyle,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    SecondaryCurrencyTag(amountTry = totalCombinedTry, fx = fx)
                }
                Icon(
                    imageVector = Icons.Filled.AccountBalance,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                    modifier = Modifier.size(32.dp),
                )
            }
            if (showStocksBreakdown) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text(
                                text = "Maden & Döviz",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = maskedCurrency(metalsFxTry),
                                style = AmountBodyStyle,
                                fontWeight = FontWeight.SemiBold,
                                color = vade.dueSoon,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text(
                                text = "Hisse Portföyleri",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = maskedCurrency(stocksTry),
                                style = AmountBodyStyle,
                                fontWeight = FontWeight.SemiBold,
                                color = vade.paid,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AssetsSubTabSwitcher(
    activeSubTab: AssetsSubTab,
    metalsCount: Int,
    stocksCount: Int,
    onSelectSubTab: (AssetsSubTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("assets_subtab_switcher"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AssetsSubTab.entries.forEach { tab ->
            val selected = activeSubTab == tab
            val count = if (tab == AssetsSubTab.METALS_FX) metalsCount else stocksCount
            val subTabInteraction = remember { MutableInteractionSource() }
            Surface(
                onClick = { onSelectSubTab(tab) },
                interactionSource = subTabInteraction,
                shape = MaterialTheme.shapes.medium,
                color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .vadeTapScale(subTabInteraction)
                    .testTag("assets_subtab_${tab.name.lowercase(Locale.US)}"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = if (tab == AssetsSubTab.METALS_FX) Icons.Filled.Diamond else Icons.Filled.CandlestickChart,
                        contentDescription = null,
                        tint = if (selected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${tab.labelTr} ($count)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

fun LazyListScope.stockPortfoliosSectionItems(
    uiState: VadePlanUiState,
    onSelectPortfolio: (Long?) -> Unit,
    onAddPortfolio: () -> Unit,
    onEditPortfolio: (StockPortfolioEntity) -> Unit,
    onAddStockTransaction: () -> Unit,
    onOpenStockDetail: (symbol: String, portfolioId: Long?) -> Unit,
    onRefreshStockQuotes: (forceFullHistory: Boolean) -> Unit,
) {
    val summary = uiState.activeStockPortfolioSummary
    val selectedPortfolioId = uiState.selectedStockPortfolioId
    val selectedPortfolio = selectedPortfolioId?.let { id ->
        uiState.stockPortfolios.firstOrNull { it.id == id }
    }
    val scopedTransactions = if (selectedPortfolioId == null) {
        uiState.stockTransactions
    } else {
        uiState.stockTransactions.filter { it.portfolioId == selectedPortfolioId }
    }

    val search = uiState.searchQuery.trim()
    val filteredHoldings = if (search.isBlank()) {
        summary.holdings
    } else {
        summary.holdings.filter {
            it.displayCode.contains(search, ignoreCase = true) ||
                it.companyName.contains(search, ignoreCase = true) ||
                it.symbol.contains(search, ignoreCase = true)
        }
    }
    val filteredClosed = if (search.isBlank()) {
        summary.closedHoldings
    } else {
        summary.closedHoldings.filter {
            it.displayCode.contains(search, ignoreCase = true) ||
                it.companyName.contains(search, ignoreCase = true)
        }
    }

    // Horizontal Portfolio Switcher Strip
    item(key = "stock_portfolio_strip") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .testTag("stock_portfolio_strip"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val allPortfolioInteraction = remember { MutableInteractionSource() }
            FilterChip(
                selected = selectedPortfolioId == null,
                onClick = { onSelectPortfolio(null) },
                label = { Text("Tüm Portföyler (${uiState.allStocksSummary.openHoldingCount})") },
                interactionSource = allPortfolioInteraction,
                modifier = Modifier
                    .vadeTapScale(allPortfolioInteraction)
                    .testTag("stock_portfolio_chip_all"),
            )
            uiState.stockPortfolios.forEach { portfolio ->
                val isSelected = selectedPortfolioId == portfolio.id
                val swatch = Color(PortfolioColor.fromKeySafe(portfolio.colorKey).lightHex)
                val chipInteraction = remember { MutableInteractionSource() }
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectPortfolio(portfolio.id) },
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(swatch),
                        )
                    },
                    trailingIcon = if (isSelected) {
                        {
                            IconButton(
                                onClick = { onEditPortfolio(portfolio) },
                                modifier = Modifier.testTag("edit_portfolio_btn_${portfolio.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "${portfolio.name} düzenle",
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    } else null,
                    label = { Text(portfolio.name) },
                    interactionSource = chipInteraction,
                    modifier = Modifier
                        .vadeTapScale(chipInteraction)
                        .testTag("stock_portfolio_chip_${portfolio.id}"),
                )
            }
            val addPortfolioInteraction = remember { MutableInteractionSource() }
            FilterChip(
                selected = false,
                onClick = onAddPortfolio,
                leadingIcon = {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = { Text("Yeni Portföy") },
                interactionSource = addPortfolioInteraction,
                modifier = Modifier
                    .vadeTapScale(addPortfolioInteraction)
                    .testTag("stock_add_portfolio_chip"),
            )
        }
    }

    if (uiState.stockPortfolios.isEmpty()) {
        item(key = "stock_onboarding_empty") {
            StockEmptyOnboardingCard(
                onCreatePortfolio = onAddPortfolio,
                onAddFirstStock = onAddStockTransaction,
            )
        }
    } else {
        // 1) Portföy Başlık & Değer Kartı
        item(key = "stock_section_1_header") {
            StockPortfolioHeaderCard(
                portfolio = selectedPortfolio,
                summary = summary,
                fx = uiState.exchangeRateState,
                isRefreshing = uiState.isRefreshingStockQuotes,
                lastUpdatedMillis = uiState.lastStockQuotesUpdatedMillis,
                onRefresh = { onRefreshStockQuotes(false) },
                onEditPortfolio = selectedPortfolio?.let { p -> { onEditPortfolio(p) } },
            )
        }

        // 2) Portföy Gelir & Performans Grafiği (2 Sekmeli)
        item(key = "stock_section_2_performance_chart") {
            PortfolioPerformanceAndIncomeCard(
                transactions = scopedTransactions,
                quotesBySymbol = uiState.stockQuotesBySymbol,
                fxRates = uiState.exchangeRateState,
                onRequestFullHistory = { onRefreshStockQuotes(true) },
            )
        }

        // 3) Özet Metrik Izgarası
        item(key = "stock_section_3_metrics_grid") {
            StockPortfolioMetricsGridCard(summary = summary)
        }

        // 4) Portföy Dağılım Grafiği (3 Sekmeli Etkileşimli Donut)
        item(key = "stock_section_4_allocation_donut") {
            PortfolioAllocationDonutCard(summary = summary)
        }

        // 5) Portföydeki Hisse Listesi
        item(key = "stock_section_5_holdings_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Portföydeki Hisseler (${filteredHoldings.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                OutlinedButton(
                    onClick = onAddStockTransaction,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("stock_inline_add_btn"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Hisse Ekle")
                }
            }
        }

        if (filteredHoldings.isEmpty()) {
            item(key = "stock_holdings_empty") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (search.isNotBlank()) "Aramaya uygun açık hisse bulunamadı"
                            else "Bu portföyde henüz açık hisse pozisyonu yok",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Button(
                            onClick = onAddStockTransaction,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("İlk Hisse İşlemini Ekle")
                        }
                    }
                }
            }
        } else {
            items(filteredHoldings, key = { "holding_${it.symbol}" }) { holding ->
                StockHoldingRowCard(
                    holding = holding,
                    onClick = { onOpenStockDetail(holding.symbol, selectedPortfolioId) },
                )
            }
        }

        // Collapsible Closed Positions section
        if (filteredClosed.isNotEmpty()) {
            item(key = "stock_closed_positions_block") {
                ClosedPositionsCollapsibleSection(
                    closedHoldings = filteredClosed,
                    onOpenDetail = { sym -> onOpenStockDetail(sym, selectedPortfolioId) },
                )
            }
        }
    }

    // 6) Sabit Sorumluluk Beyanı Kartı (Always pinned at bottom)
    item(key = "stock_section_6_disclaimer") {
        StockLegalDisclaimerCard()
    }
}

@Composable
private fun StockPortfolioHeaderCard(
    portfolio: StockPortfolioEntity?,
    summary: PortfolioSummary,
    fx: ExchangeRateState,
    isRefreshing: Boolean,
    lastUpdatedMillis: Long?,
    onRefresh: () -> Unit,
    onEditPortfolio: (() -> Unit)?,
) {
    val vade = LocalVadeColors.current
    val displayFormat = LocalDisplayFormat.current
    val privacyMode = displayFormat.privacyMode || LocalPrivacyMode.current
    val updatedFmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.forLanguageTag("tr-TR")) }
    val accent = portfolio?.let { Color(PortfolioColor.fromKeySafe(it.colorKey).lightHex) }
        ?: MaterialTheme.colorScheme.primary
    val usdEquiv = fx.usdToTry?.takeIf { it > 0.0 }?.let { summary.totalMarketValueTry / it }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stock_portfolio_header_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, accent.copy(alpha = 0.45f), MaterialTheme.shapes.large)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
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
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(accent),
                    )
                    Column {
                        Text(
                            text = portfolio?.name ?: "Tüm Hisse Portföyleri",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val desc = portfolio?.description?.takeIf { it.isNotBlank() }
                        if (desc != null) {
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onEditPortfolio != null) {
                        IconButton(onClick = onEditPortfolio) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Portföyü düzenle",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    IconButton(
                        onClick = onRefresh,
                        enabled = !isRefreshing,
                        modifier = Modifier.testTag("stock_refresh_quotes_btn"),
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Fiyatları yenile",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column {
                    Text(
                        text = maskedCurrency(summary.totalMarketValueTry),
                        style = AmountDisplayStyle,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (summary.hasForeignHoldings && usdEquiv != null) {
                        Text(
                            text = if (privacyMode) {
                                "≈ ${DisplayFormatters.formatMaskedPrefixValue(displayFormat.privacyMaskStyle, "$")}"
                            } else {
                                "≈ $${String.format(Locale.forLanguageTag("tr-TR"), "%,.2f", usdEquiv)} USD"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (summary.totalMarketValueTry > 0.0) {
                    val dailyUp = summary.dailyChangeTry >= 0.0
                    val dailyColor = if (dailyUp) vade.paid else vade.overdue
                    val sign = if (dailyUp) "+" else ""
                    StatusPill(
                        text = if (privacyMode) {
                            "Günlük ${DisplayFormatters.formatMaskedValue(displayFormat.privacyMaskStyle, "")}"
                        } else {
                            "Günlük $sign${String.format(Locale.forLanguageTag("tr-TR"), "%.2f", summary.dailyChangePercent)}%"
                        },
                        containerColor = if (dailyUp) vade.paidContainer else vade.overdueContainer,
                        contentColor = dailyColor,
                    )
                }
            }

            val validLastUpdated = lastUpdatedMillis?.takeIf { it > 0L }
            val updatedText = remember(validLastUpdated) {
                validLastUpdated?.let { millis ->
                    "Son güncelleme: ${updatedFmt.format(Date(millis))} • 15 dk gecikmeli olabilir"
                } ?: "Fiyatları çekmek için yenile simgesine dokunun • 15 dk gecikmeli olabilir"
            }

            Text(
                text = updatedText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StockPortfolioMetricsGridCard(summary: PortfolioSummary) {
    val vade = LocalVadeColors.current
    val displayFormat = LocalDisplayFormat.current
    val privacyMode = displayFormat.privacyMode || LocalPrivacyMode.current
    val maskedBare = DisplayFormatters.formatMaskedValue(displayFormat.privacyMaskStyle, "")
    val openUp = summary.totalUnrealizedPnLTry >= 0.0
    val realUp = summary.totalRealizedPnLTry >= 0.0
    val totUp = summary.totalReturnPercent >= 0.0
    val breakevenCost = (summary.totalCostBasisTry - summary.totalDividendsTry).coerceAtLeast(0.0)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stock_metrics_grid_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MetricTile(
                    label = "Toplam Maliyet",
                    value = maskedCurrency(summary.totalCostBasisTry),
                    subtitle = "${StockPortfolioCalculator.DIVIDEND_BREAKEVEN_LABEL_TR}: ${maskedCurrency(breakevenCost)}",
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                MetricTile(
                    label = "Güncel Piyasa Değeri",
                    value = maskedCurrency(summary.totalMarketValueTry),
                    subtitle = "${summary.openHoldingCount} açık hisse pozisyonu",
                    valueColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val openSign = if (openUp) "+" else ""
                val realSign = if (realUp) "+" else ""
                MetricTile(
                    label = "Kâr / Zarar (Açık)",
                    value = if (privacyMode) maskedBare else "$openSign${DateUtils.formatCurrency(summary.totalUnrealizedPnLTry, false)}",
                    subtitle = "Realize K/Z: ${if (privacyMode) maskedBare else "$realSign${DateUtils.formatCurrency(summary.totalRealizedPnLTry, false)}"}",
                    valueColor = if (openUp) vade.paid else vade.overdue,
                    modifier = Modifier.weight(1f),
                )
                val priceSign = if (summary.totalUnrealizedPnLPercent >= 0.0) "+" else ""
                val totSign = if (totUp) "+" else ""
                MetricTile(
                    label = "Toplam Getiri %",
                    value = if (privacyMode) maskedBare else "$totSign${String.format(Locale.forLanguageTag("tr-TR"), "%.1f", summary.totalReturnPercent)}%",
                    subtitle = "Fiyat getirisi: ${if (privacyMode) maskedBare else "$priceSign${String.format(Locale.forLanguageTag("tr-TR"), "%.1f", summary.totalUnrealizedPnLPercent)}%"} (Temettü dahil)",
                    valueColor = if (totUp) vade.paid else vade.overdue,
                    modifier = Modifier.weight(1f),
                )
            }
            // Dividend Income Highlight Row
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = vade.paidContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Payments,
                            contentDescription = null,
                            tint = vade.paid,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Toplam Temettü Geliri (Net)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = maskedCurrency(summary.totalDividendsTry),
                        style = AmountTitleStyle,
                        fontWeight = FontWeight.Bold,
                        color = vade.paid,
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    subtitle: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = AmountTitleStyle,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StockHoldingRowCard(
    holding: StockHoldingSummary,
    onClick: () -> Unit,
) {
    val vade = LocalVadeColors.current
    val displayFormat = LocalDisplayFormat.current
    val privacyMode = displayFormat.privacyMode || LocalPrivacyMode.current
    val maskedBare = DisplayFormatters.formatMaskedValue(displayFormat.privacyMaskStyle, "")
    val pnlUp = holding.unrealizedPnLNative >= 0.0
    val pnlColor = if (pnlUp) vade.paid else vade.overdue
    val dailyUp = holding.dailyChangePercent >= 0.0
    val rowInteraction = remember { MutableInteractionSource() }

    Surface(
        onClick = onClick,
        interactionSource = rowInteraction,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .vadeTapScale(rowInteraction, pressedScale = 0.98f)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
            .testTag("stock_holding_card_${holding.displayCode}"),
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
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = holding.displayCode,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        StatusPill(
                            text = holding.market.badgeTr,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        if (holding.isZeroCostStock) {
                            StatusPill(
                                text = "Sıfır Maliyet",
                                containerColor = vade.paidContainer,
                                contentColor = vade.paid,
                            )
                        }
                    }
                    Text(
                        text = holding.companyName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = maskedCurrency(holding.marketValueTry),
                        style = AmountTitleStyle,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val sign = if (pnlUp) "+" else ""
                    Text(
                        text = if (privacyMode) maskedBare else "$sign${formatStockNative(holding.unrealizedPnLNative, holding.currency)} ($sign${String.format(Locale.forLanguageTag("tr-TR"), "%.1f", holding.unrealizedPnLPercent)}%)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = pnlColor,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${formatSharesMasked(holding.currentShares, displayFormat, privacyMode)} lot · Ort: ${formatStockNativeMasked(holding.splitAdjustedAvgCost, holding.currency, displayFormat, privacyMode)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = formatStockNativeMasked(holding.currentPrice, holding.currency, displayFormat, privacyMode),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val dSign = if (dailyUp) "+" else ""
                    Icon(
                        imageVector = if (dailyUp) Icons.Filled.TrendingUp else Icons.Filled.TrendingDown,
                        contentDescription = null,
                        tint = if (dailyUp) vade.paid else vade.overdue,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = if (privacyMode) maskedBare else "$dSign${String.format(Locale.forLanguageTag("tr-TR"), "%.2f", holding.dailyChangePercent)}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (dailyUp) vade.paid else vade.overdue,
                    )
                }
            }

            if (holding.totalDividends > 0.0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatusPill(
                        text = "Temettü: ${formatStockNativeMasked(holding.totalDividends, holding.currency, displayFormat, privacyMode)}",
                        containerColor = vade.paidContainer.copy(alpha = 0.7f),
                        contentColor = vade.paid,
                    )
                    if (holding.cumulativeSplitFactor > 1.0001) {
                        StatusPill(
                            text = "Bölünme ${String.format(Locale.US, "%.2f", holding.cumulativeSplitFactor)}x",
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClosedPositionsCollapsibleSection(
    closedHoldings: List<StockHoldingSummary>,
    onOpenDetail: (String) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val vade = LocalVadeColors.current
    val displayFormat = LocalDisplayFormat.current
    val privacyMode = displayFormat.privacyMode || LocalPrivacyMode.current
    val maskedBare = DisplayFormatters.formatMaskedValue(displayFormat.privacyMaskStyle, "")

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .vadePressScale { expanded = !expanded }
                    .testTag("stock_closed_positions_toggle"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Kapalı Pozisyonlar (${closedHoldings.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Daralt" else "Genişlet",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (expanded) {
                closedHoldings.forEach { h ->
                    val realUp = h.realizedPnL >= 0.0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(MaterialTheme.shapes.small)
                            .vadePressScale { onOpenDetail(h.symbol) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${h.displayCode} · ${h.companyName}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Temettü: ${formatStockNativeMasked(h.totalDividends, h.currency, displayFormat, privacyMode)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        val sign = if (realUp) "+" else ""
                        Text(
                            text = if (privacyMode) maskedBare else "$sign${formatStockNative(h.realizedPnL, h.currency)}",
                            style = AmountBodyStyle,
                            fontWeight = FontWeight.SemiBold,
                            color = if (realUp) vade.paid else vade.overdue,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StockEmptyOnboardingCard(
    onCreatePortfolio: () -> Unit,
    onAddFirstStock: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stock_onboarding_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.CandlestickChart,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp),
            )
            Text(
                text = "BIST & Yabancı Hisse Portföyünüzü Kurun",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Temettü, büyüme veya ABD ETF stratejilerinizi ayrı portföylerde takip edin; bedelsiz bölünmeler ve temettü düşülmüş maliyetiniz otomatik hesaplansın.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onCreatePortfolio,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("stock_onboarding_new_portfolio_btn"),
                ) {
                    Text("Portföy Oluştur")
                }
                Button(
                    onClick = onAddFirstStock,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("stock_onboarding_add_stock_btn"),
                ) {
                    Text("Hisse Ekle")
                }
            }
        }
    }
}

@Composable
fun StockLegalDisclaimerCard(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("stock_legal_disclaimer_card"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Filled.Info,
                contentDescription = "Bilgilendirme",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = STOCK_LEGAL_DISCLAIMER_TR,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

internal fun formatStockNativeMasked(
    amount: Double,
    currency: StockCurrency,
    format: VadeDisplayFormat,
    privacyOverride: Boolean = false,
): String {
    if (format.privacyMode || privacyOverride) {
        val prefix = when (currency) {
            StockCurrency.TRY -> "₺"
            StockCurrency.USD -> "$"
            StockCurrency.EUR -> "€"
        }
        return DisplayFormatters.formatMaskedPrefixValue(format.privacyMaskStyle, prefix)
    }
    return formatStockNative(amount, currency)
}

internal fun formatSharesMasked(
    shares: Double,
    format: VadeDisplayFormat,
    privacyOverride: Boolean = false,
): String {
    if (format.privacyMode || privacyOverride) {
        return DisplayFormatters.formatMaskedValue(format.privacyMaskStyle, "")
    }
    return formatSharesLabel(shares)
}

internal fun formatStockNative(amount: Double, currency: StockCurrency): String {
    val trLocale = Locale.forLanguageTag("tr-TR")
    val formatted = String.format(trLocale, "%,.2f", amount)
    return when (currency) {
        StockCurrency.TRY -> "₺$formatted"
        StockCurrency.USD -> "$$formatted"
        StockCurrency.EUR -> "€$formatted"
    }
}

internal fun formatSharesLabel(shares: Double): String {
    val isWhole = kotlin.math.abs(shares - shares.toLong().toDouble()) < 1e-4
    return if (isWhole) {
        String.format(Locale.forLanguageTag("tr-TR"), "%,d", shares.toLong())
    } else {
        String.format(Locale.forLanguageTag("tr-TR"), "%,.2f", shares)
    }
}
