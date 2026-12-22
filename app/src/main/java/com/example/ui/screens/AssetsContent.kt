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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.EvaluatedSavingsAsset
import com.example.data.model.ExchangeRateState
import com.example.data.model.SavingsAssetEntity
import com.example.data.model.SavingsAssetGroup
import com.example.data.model.SavingsAssetType
import com.example.data.model.SavingsAssetValuation
import com.example.ui.VadePlanUiState
import com.example.ui.components.DisplayFormatters
import com.example.ui.components.LocalDisplayFormat
import com.example.ui.components.LocalPrivacyMode
import com.example.ui.components.SecondaryCurrencyTag
import com.example.ui.components.maskedCurrency
import com.example.ui.components.vadePressScale
import com.example.ui.components.vadeTapScale
import com.example.ui.theme.AmountBodyStyle
import com.example.ui.theme.AmountDisplayStyle
import com.example.ui.theme.AmountTitleStyle
import com.example.ui.theme.LocalVadeColors
import java.util.Locale

fun LazyListScope.assetsSectionItems(
    uiState: VadePlanUiState,
    onSelectAssetGroup: (SavingsAssetGroup?) -> Unit,
    onRefreshRates: () -> Unit,
    onAddAsset: (SavingsAssetType) -> Unit,
    onEditAsset: (SavingsAssetEntity) -> Unit,
) {
    item(key = "assets_hero_card") {
        AssetsPortfolioHeroCard(
            totalValueTry = uiState.totalAssetsValueTry,
            totalCostTry = uiState.totalAssetsCostTry,
            totalProfitLossTry = uiState.totalAssetsProfitLossTry,
            assetCount = uiState.savingsAssets.size,
            fx = uiState.exchangeRateState,
            onRefreshRates = onRefreshRates,
            onAddAsset = {
                val defaultType = when (uiState.selectedAssetGroupFilter) {
                    SavingsAssetGroup.GOLD, null -> SavingsAssetType.GOLD_24K
                    SavingsAssetGroup.JEWELRY -> SavingsAssetType.GOLD_18K
                    SavingsAssetGroup.METALS -> SavingsAssetType.SILVER_GRAM
                    SavingsAssetGroup.FX_CASH -> SavingsAssetType.USD
                }
                onAddAsset(defaultType)
            },
        )
    }

    item(key = "assets_group_filters") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = uiState.selectedAssetGroupFilter == null,
                onClick = { onSelectAssetGroup(null) },
                label = { Text("Tümü (${uiState.savingsAssets.size})") },
                modifier = Modifier.testTag("filter_asset_group_all"),
            )
            SavingsAssetGroup.entries.forEach { group ->
                val count = uiState.savingsAssets.count { it.assetType.group == group }
                val chipInteraction = remember { MutableInteractionSource() }
                FilterChip(
                    selected = uiState.selectedAssetGroupFilter == group,
                    onClick = { onSelectAssetGroup(group) },
                    label = { Text("${group.titleTr} ($count)") },
                    leadingIcon = {
                        Icon(
                            imageVector = group.icon(),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    interactionSource = chipInteraction,
                    modifier = Modifier
                        .vadeTapScale(chipInteraction)
                        .testTag("filter_asset_group_${group.name.lowercase(Locale.US)}"),
                )
            }
        }
    }

    if (uiState.filteredSavingsAssets.isEmpty()) {
        item(key = "assets_empty_state") {
            AssetsEmptyCard(
                hasFilter = uiState.selectedAssetGroupFilter != null || uiState.searchQuery.isNotBlank(),
                onQuickAdd = onAddAsset,
            )
        }
    } else {
        val filteredValueTry = uiState.filteredSavingsAssets.sumOf { it.currentValueTry ?: 0.0 }
        item(key = "assets_filtered_strip") {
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
                            text = uiState.selectedAssetGroupFilter?.titleTr ?: "Tüm Birikim & Varlıklar",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = maskedCurrency(filteredValueTry),
                            style = AmountTitleStyle,
                            fontWeight = FontWeight.Bold,
                            color = vade.dueSoon,
                        )
                    }
                    Text(
                        text = "${uiState.filteredSavingsAssets.size} kalem",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        items(
            items = uiState.filteredSavingsAssets,
            key = { "asset_${it.asset.id}" },
        ) { evaluated ->
            SavingsAssetRowCard(
                evaluated = evaluated,
                onClick = { onEditAsset(evaluated.asset) },
            )
        }
    }
}

@Composable
private fun AssetsPortfolioHeroCard(
    totalValueTry: Double,
    totalCostTry: Double,
    totalProfitLossTry: Double?,
    assetCount: Int,
    fx: ExchangeRateState,
    onRefreshRates: () -> Unit,
    onAddAsset: () -> Unit,
) {
    val displayFormat = LocalDisplayFormat.current
    val privacyMode = displayFormat.privacyMode || LocalPrivacyMode.current
    val gradient = Brush.linearGradient(
        colors = listOf(Color(0xFF4A2E08), Color(0xFF8C5A10)),
    )

    val plPercent = if (totalProfitLossTry != null && totalCostTry > 0.0) {
        (totalProfitLossTry / totalCostTry) * 100.0
    } else {
        null
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(gradient)
            .drawBehind {
                drawCircle(
                    color = Color(0xFFFAD384).copy(alpha = 0.12f),
                    radius = size.minDimension * 0.65f,
                    center = Offset(size.width * 0.9f, size.height * 0.12f),
                )
            }
            .padding(18.dp)
            .testTag("assets_portfolio_hero_card"),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
                        imageVector = Icons.Filled.Diamond,
                        contentDescription = null,
                        tint = Color(0xFFFDE19B),
                        modifier = Modifier.size(22.dp),
                    )
                    Column {
                        Text(
                            text = "Birikim & Değerli Maden Portföyü",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val meta = buildString {
                            if (fx.rateDateLabel.isNotBlank()) append(fx.rateDateLabel)
                            if (fx.goldSourceLabel.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append(fx.goldSourceLabel)
                            }
                            if (fx.isFromCache && isNotEmpty()) append(" (Önbellek)")
                        }
                        if (meta.isNotBlank()) {
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFF8E6BE),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onRefreshRates,
                    enabled = !fx.isLoading,
                    modifier = Modifier.testTag("refresh_assets_rates_btn"),
                ) {
                    if (fx.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Color.White,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Canlı maden kurlarını yenile",
                            tint = Color.White,
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Toplam Tahmini Varlık Değeri ($assetCount kalem)",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFF8E6BE),
                )
                Text(
                    text = maskedCurrency(totalValueTry),
                    style = AmountDisplayStyle,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                SecondaryCurrencyTag(
                    amountTry = totalValueTry,
                    fx = fx,
                    textColor = Color(0xFFF8E6BE),
                )

                if (totalProfitLossTry != null) {
                    val isProfit = totalProfitLossTry >= 0.0
                    val badgeBg = if (isProfit) Color(0xFF1F6E43) else Color(0xFF8F2424)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = badgeBg.copy(alpha = 0.85f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (isProfit) Icons.Filled.TrendingUp else Icons.Filled.TrendingDown,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(15.dp),
                            )
                            val sign = if (isProfit) "+" else ""
                            val plLabel = if (privacyMode) {
                                "Kâr/Zarar: ${DisplayFormatters.formatMaskedValue(displayFormat.privacyMaskStyle, "")}"
                            } else {
                                val pctText = plPercent?.let {
                                    String.format(Locale.forLanguageTag("tr-TR"), " (%s%.1f%%)", sign, it)
                                }.orEmpty()
                                "Kâr/Zarar: $sign${maskedCurrency(totalProfitLossTry, showDecimals = false)}$pctText"
                            }
                            Text(
                                text = plLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                            )
                        }
                    }
                }
            }

            // Live reference spot rates strip: 24K, 22K, Çeyrek, Gümüş
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SpotRateChip(
                    label = "24K Has (gr)",
                    value = fx.goldGramTry?.let { maskedCurrency(it, showDecimals = false) } ?: "—",
                )
                SpotRateChip(
                    label = "22K (gr)",
                    value = fx.gold22KGramTry?.let { maskedCurrency(it, showDecimals = false) } ?: "—",
                )
                SpotRateChip(
                    label = "Çeyrek",
                    value = fx.goldQuarterTry?.let { maskedCurrency(it, showDecimals = false) } ?: "—",
                )
                SpotRateChip(
                    label = "Gümüş (gr)",
                    value = fx.silverGramTry?.let { maskedCurrency(it, showDecimals = true) } ?: "—",
                )
                if (fx.platinumGramTry != null) {
                    SpotRateChip(
                        label = "Platin (gr)",
                        value = maskedCurrency(fx.platinumGramTry, showDecimals = false),
                    )
                }
            }

            // Mandatory market spread disclaimer
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.Black.copy(alpha = 0.24f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("assets_spot_disclaimer"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = Color(0xFFFDE19B),
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(16.dp),
                    )
                    Text(
                        text = SavingsAssetValuation.SPOT_SPREAD_DISCLAIMER_TR,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFDF2D8),
                    )
                }
            }

            if (assetCount == 0) {
                Button(
                    onClick = onAddAsset,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFFDE19B),
                        contentColor = Color(0xFF3E2605),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("assets_hero_add_btn"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("İlk Varlığını Ekle (Örn: 50 gr Altın)", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SpotRateChip(
    label: String,
    value: String,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.14f),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFF8E6BE),
                maxLines = 1,
            )
            Text(
                text = value,
                style = AmountBodyStyle,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SavingsAssetRowCard(
    evaluated: EvaluatedSavingsAsset,
    onClick: () -> Unit,
) {
    val asset = evaluated.asset
    val vade = LocalVadeColors.current
    val displayFormat = LocalDisplayFormat.current
    val privacyMode = displayFormat.privacyMode || LocalPrivacyMode.current
    val groupAccent = when (asset.assetType.group) {
        SavingsAssetGroup.GOLD -> vade.dueSoon
        SavingsAssetGroup.JEWELRY -> vade.catCreditCard
        SavingsAssetGroup.METALS -> MaterialTheme.colorScheme.primary
        SavingsAssetGroup.FX_CASH -> vade.paid
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .vadePressScale(onClick = onClick)
            .testTag("asset_card_${asset.id}"),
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
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(groupAccent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = asset.assetType.group.icon(),
                        contentDescription = asset.assetType.titleTr,
                        tint = groupAccent,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = asset.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (privacyMode) {
                                DisplayFormatters.formatMaskedValue(displayFormat.privacyMaskStyle, asset.assetType.unitLabelTr)
                            } else {
                                SavingsAssetValuation.formatQuantity(asset.quantity, asset.assetType)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = groupAccent,
                        )
                        Text(
                            text = "• ${asset.assetType.shortTitleTr}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = evaluated.currentValueTry?.let { maskedCurrency(it) } ?: "Kur bekleniyor",
                        style = AmountTitleStyle,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (evaluated.unitPriceTry != null && asset.assetType != SavingsAssetType.TRY_CASH) {
                        Text(
                            text = "Birim: ${maskedCurrency(evaluated.unitPriceTry, showDecimals = evaluated.unitPriceTry < 200.0)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    // Pricing source badge
                    val badgeLabel = when {
                        evaluated.isCustomPriceOverride -> "Özel Fiyat"
                        evaluated.isSpotDerivedEstimate -> "Spot Tahmin (Kuyumcu makası hariç)"
                        else -> "Canlı Kur"
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (evaluated.isCustomPriceOverride) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                    ) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (evaluated.isCustomPriceOverride) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }

                    if (asset.locationOrCustody.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = groupAccent.copy(alpha = 0.10f),
                        ) {
                            Text(
                                text = asset.locationOrCustody,
                                style = MaterialTheme.typography.labelSmall,
                                color = groupAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                }

                evaluated.profitLossTry?.let { pl ->
                    val isPositive = pl >= 0.0
                    val plColor = if (isPositive) vade.paid else vade.overdue
                    val sign = if (isPositive) "+" else ""
                    val plText = if (privacyMode) {
                        DisplayFormatters.formatMaskedValue(displayFormat.privacyMaskStyle, "₺")
                    } else {
                        val pct = evaluated.profitLossPercent?.let {
                            String.format(Locale.forLanguageTag("tr-TR"), " (%s%.1f%%)", sign, it)
                        }.orEmpty()
                        "$sign${maskedCurrency(pl, showDecimals = false)}$pct"
                    }
                    Text(
                        text = plText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = plColor,
                        maxLines = 1,
                    )
                }
            }

            if (asset.notes.isNotBlank()) {
                Text(
                    text = asset.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun AssetsEmptyCard(
    hasFilter: Boolean,
    onQuickAdd: (SavingsAssetType) -> Unit,
) {
    val vade = LocalVadeColors.current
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
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Savings,
                contentDescription = null,
                tint = vade.dueSoon,
                modifier = Modifier.size(44.dp),
            )
            Text(
                text = if (hasFilter) {
                    "Bu filtreye uygun varlık bulunamadı"
                } else {
                    "Birikim ve değerli madenlerini tek yerden takip et"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "24K/22K/18K/14K altın, çeyrek-tam-Cumhuriyet sikke, gram gümüş, platin, mücevher veya döviz birikimlerini ekleyerek anlık TL değerini ve kâr/zararını gör.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                QuickAddAssetButton("24K Altın", SavingsAssetType.GOLD_24K, onQuickAdd)
                QuickAddAssetButton("22K Bilezik", SavingsAssetType.GOLD_22K, onQuickAdd)
                QuickAddAssetButton("Çeyrek", SavingsAssetType.GOLD_QUARTER, onQuickAdd)
                QuickAddAssetButton("Gümüş", SavingsAssetType.SILVER_GRAM, onQuickAdd)
                QuickAddAssetButton("Mücevher", SavingsAssetType.JEWELRY_CUSTOM, onQuickAdd)
            }
            Button(
                onClick = { onQuickAdd(SavingsAssetType.GOLD_24K) },
                colors = ButtonDefaults.buttonColors(containerColor = vade.dueSoon),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("assets_empty_add_btn"),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Varlık Ekle", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun QuickAddAssetButton(
    label: String,
    type: SavingsAssetType,
    onQuickAdd: (SavingsAssetType) -> Unit,
) {
    val chipInteraction = remember { MutableInteractionSource() }
    FilterChip(
        selected = false,
        onClick = { onQuickAdd(type) },
        label = { Text("+ $label") },
        interactionSource = chipInteraction,
        modifier = Modifier
            .vadeTapScale(chipInteraction)
            .testTag("quick_add_asset_${type.name.lowercase(Locale.US)}"),
    )
}

fun SavingsAssetGroup.icon(): ImageVector = when (this) {
    SavingsAssetGroup.GOLD -> Icons.Filled.MonetizationOn
    SavingsAssetGroup.JEWELRY -> Icons.Filled.Diamond
    SavingsAssetGroup.METALS -> Icons.Filled.AutoAwesome
    SavingsAssetGroup.FX_CASH -> Icons.Filled.CurrencyExchange
}
