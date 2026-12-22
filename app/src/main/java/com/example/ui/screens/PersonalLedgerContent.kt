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
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.FinanceAnalyticsEngine
import com.example.data.model.LedgerCurrency
import com.example.data.model.LedgerDirection
import com.example.data.model.PersonalLedgerEntity
import com.example.ui.LedgerFilter
import com.example.ui.VadePlanUiState
import com.example.ui.components.DisplayFormatters
import com.example.ui.components.LocalDisplayFormat
import com.example.ui.components.LocalPrivacyMode
import com.example.ui.components.StatusPill
import com.example.ui.components.maskedCurrency
import com.example.ui.components.vadePressScale
import com.example.ui.components.vadeTapScale
import com.example.ui.theme.AmountBodyStyle
import com.example.ui.theme.AmountTitleStyle
import com.example.ui.theme.LocalVadeColors
import java.util.Locale

fun LazyListScope.personalLedgerSectionItems(
    uiState: VadePlanUiState,
    onSelectFilter: (LedgerFilter) -> Unit,
    onAddEntry: (LedgerDirection) -> Unit,
    onEditEntry: (PersonalLedgerEntity) -> Unit,
    onToggleSettled: (Long, Boolean) -> Unit,
    onShareReminder: (PersonalLedgerEntity) -> Unit,
    onRefreshRates: () -> Unit,
) {
    item(key = "ledger_summary_hero") {
        PersonalLedgerHeroCard(
            receivableTry = uiState.ledgerReceivableTotalTry,
            payableTry = uiState.ledgerPayableTotalTry,
            goldGramTryPrice = uiState.exchangeRateState.goldGramTry,
            isLoadingRates = uiState.exchangeRateState.isLoading,
            onRefreshRates = onRefreshRates,
        )
    }

    item(key = "ledger_filters") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LedgerFilter.entries.forEach { filter ->
                val chipInteraction = remember { MutableInteractionSource() }
                FilterChip(
                    selected = uiState.ledgerFilter == filter,
                    onClick = { onSelectFilter(filter) },
                    label = { Text(filter.labelTr) },
                    interactionSource = chipInteraction,
                    modifier = Modifier
                        .vadeTapScale(chipInteraction)
                        .testTag("ledger_filter_${filter.name.lowercase(Locale.US)}"),
                )
            }
        }
    }

    if (uiState.filteredPersonalLedger.isEmpty()) {
        item(key = "ledger_empty") {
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
                        imageVector = Icons.Filled.People,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Kişisel borç / alacak kaydı yok",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Arkadaş veya ailenize TL, USD, EUR ya da Gram/Çeyrek Altın cinsinden verdiğiniz veya aldığınız borçları burada takip edin.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onAddEntry(LedgerDirection.RECEIVABLE) },
                            modifier = Modifier.testTag("ledger_empty_add_receivable_btn"),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Alacak Ekle")
                        }
                        TextButton(
                            onClick = { onAddEntry(LedgerDirection.PAYABLE) },
                            modifier = Modifier.testTag("ledger_empty_add_payable_btn"),
                        ) {
                            Text("Borç Ekle")
                        }
                    }
                }
            }
        }
    } else {
        items(
            items = uiState.filteredPersonalLedger,
            key = { "ledger_item_${it.id}" },
        ) { entry ->
            val tryEquiv = FinanceAnalyticsEngine.convertLedgerToTry(
                entry = entry,
                fx = uiState.exchangeRateState,
            )
            PersonalLedgerRowCard(
                entry = entry,
                tryEquivalent = tryEquiv,
                onClick = { onEditEntry(entry) },
                onToggleSettled = { settled -> onToggleSettled(entry.id, settled) },
                onShareReminder = { onShareReminder(entry) },
            )
        }
    }
}

@Composable
private fun PersonalLedgerHeroCard(
    receivableTry: Double,
    payableTry: Double,
    goldGramTryPrice: Double?,
    isLoadingRates: Boolean,
    onRefreshRates: () -> Unit,
) {
    val vade = LocalVadeColors.current
    val netTry = receivableTry - payableTry
    val displayFormat = LocalDisplayFormat.current
    val isPrivacy = displayFormat.privacyMode || LocalPrivacyMode.current
    val gradient = Brush.linearGradient(colors = listOf(vade.heroStart, vade.heroEnd))

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(gradient)
            .padding(18.dp)
            .testTag("ledger_hero_card"),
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
                Column {
                    Text(
                        text = "Kişisel Borç / Alacak Neti",
                        style = MaterialTheme.typography.labelMedium,
                        color = vade.heroSubtext,
                    )
                    Text(
                        text = if (isPrivacy) {
                            DisplayFormatters.formatMaskedValue(displayFormat.privacyMaskStyle, "₺")
                        } else {
                            (if (netTry >= 0.0) "+" else "") + DateUtils.formatCurrency(netTry, false)
                        },
                        style = AmountTitleStyle,
                        fontWeight = FontWeight.Bold,
                        color = if (netTry >= 0.0) Color(0xFF8EF0D0) else Color(0xFFFFB4A8),
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White.copy(alpha = 0.16f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .then(
                            if (!isLoadingRates) Modifier.vadePressScale(pressedScale = 0.94f, onClick = onRefreshRates)
                            else Modifier
                        )
                        .testTag("refresh_gold_price_pill"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (goldGramTryPrice != null && goldGramTryPrice > 0.0) {
                                "Gr Altın: ${DateUtils.formatCurrency(goldGramTryPrice, false)}"
                            } else {
                                "Gr Altın: —"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFFAD384),
                        )
                        if (isLoadingRates) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 1.8.dp,
                                color = Color(0xFFFAD384),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Canlı altın kurunu yenile",
                                tint = Color(0xFFFAD384),
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = "Toplam Alacak",
                        style = MaterialTheme.typography.labelSmall,
                        color = vade.heroSubtext,
                    )
                    Text(
                        text = maskedCurrency(receivableTry, showDecimals = false),
                        style = AmountBodyStyle,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF8EF0D0),
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = "Toplam Borç",
                        style = MaterialTheme.typography.labelSmall,
                        color = vade.heroSubtext,
                    )
                    Text(
                        text = maskedCurrency(payableTry, showDecimals = false),
                        style = AmountBodyStyle,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFFB4A8),
                    )
                }
            }
        }
    }
}

@Composable
private fun PersonalLedgerRowCard(
    entry: PersonalLedgerEntity,
    tryEquivalent: Double?,
    onClick: () -> Unit,
    onToggleSettled: (Boolean) -> Unit,
    onShareReminder: () -> Unit,
) {
    val vade = LocalVadeColors.current
    val isReceivable = entry.direction == LedgerDirection.RECEIVABLE
    val accent = when {
        entry.isSettled -> MaterialTheme.colorScheme.outline
        isReceivable -> vade.paid
        else -> vade.overdue
    }
    val displayFormat = LocalDisplayFormat.current
    val isPrivacy = displayFormat.privacyMode || LocalPrivacyMode.current
    val nativeFormatted = if (isPrivacy) {
        DisplayFormatters.formatMaskedValue(displayFormat.privacyMaskStyle, entry.currency.symbol)
    } else {
        FinanceAnalyticsEngine.formatLedgerNativeAmount(entry.amount, entry.currency)
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .vadePressScale(onClick = onClick)
            .testTag("ledger_card_${entry.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.large,
                )
                .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isReceivable) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward,
                    contentDescription = entry.direction.titleTr,
                    tint = accent,
                    modifier = Modifier.size(22.dp),
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.personName,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (entry.isSettled) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    textDecoration = if (entry.isSettled) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatusPill(
                        text = if (entry.isSettled) "Kapandı" else entry.direction.shortTitleTr,
                        containerColor = if (entry.isSettled) {
                            MaterialTheme.colorScheme.surfaceVariant
                        } else if (isReceivable) {
                            vade.paidContainer
                        } else {
                            vade.overdueContainer
                        },
                        contentColor = accent,
                    )
                    entry.dueDateEpochDay?.let { due ->
                        Text(
                            text = DateUtils.formatDateShort(due),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = nativeFormatted,
                    style = AmountBodyStyle,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
                if (entry.currency != LedgerCurrency.TRY && tryEquivalent != null) {
                    Text(
                        text = "≈ ${maskedCurrency(tryEquivalent, showDecimals = false)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (!entry.isSettled) {
                IconButton(
                    onClick = onShareReminder,
                    modifier = Modifier.testTag("ledger_share_btn_${entry.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = "Hatırlatma mesajı paylaş",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            IconButton(
                onClick = { onToggleSettled(!entry.isSettled) },
                modifier = Modifier.testTag("ledger_settle_btn_${entry.id}"),
            ) {
                Icon(
                    imageVector = if (entry.isSettled) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = if (entry.isSettled) "Kaydı tekrar aç" else "Ödendi / Kapandı işaretle",
                    tint = if (entry.isSettled) vade.paid else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}
