package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AllocationSlice
import com.example.data.DateUtils
import com.example.data.PortfolioIncomePeriodPoint
import com.example.data.PortfolioPerformancePoint
import com.example.data.PortfolioSummary
import com.example.data.StockPortfolioCalculator
import com.example.data.model.ExchangeRateState
import com.example.data.model.StockQuoteCacheEntity
import com.example.data.model.StockTransactionEntity
import com.example.ui.theme.AmountBodyStyle
import com.example.ui.theme.AmountTitleStyle
import com.example.ui.theme.LocalVadeColors
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

private enum class PerformanceRangeOption(val label: String, val days: Int?) {
    M1("1A", 30),
    M3("3A", 90),
    M6("6A", 180),
    Y1("1Y", 365),
    ALL("Tümü", null),
}

private enum class AllocationTab(val label: String) {
    STOCK("Hisse Bazlı"),
    MARKET("Piyasa"),
    CURRENCY("Para Birimi"),
}

@Composable
fun PortfolioPerformanceAndIncomeCard(
    transactions: List<StockTransactionEntity>,
    quotesBySymbol: Map<String, StockQuoteCacheEntity>,
    fxRates: ExchangeRateState?,
    onRequestFullHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val vade = LocalVadeColors.current
    val fmt = LocalDisplayFormat.current
    val privacyMode = fmt.privacyMode || LocalPrivacyMode.current
    val motionPrefs = LocalMotionPrefs.current
    val haptic = LocalHapticFeedback.current

    var activeTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Performans, 1 = Gelir
    var selectedRange by rememberSaveable { mutableStateOf(PerformanceRangeOption.M3) }
    var incomeYearlyMode by rememberSaveable { mutableStateOf(false) }
    var requestedFullHistoryOnce by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(selectedRange) {
        if (selectedRange == PerformanceRangeOption.ALL && !requestedFullHistoryOnce) {
            requestedFullHistoryOnce = true
            onRequestFullHistory()
        }
    }

    val perfSeries = remember(transactions, quotesBySymbol, fxRates, selectedRange) {
        StockPortfolioCalculator.computePortfolioPerformanceSeries(
            transactions = transactions,
            quotesBySymbol = quotesBySymbol,
            fxRates = fxRates,
            rangeDays = selectedRange.days,
        )
    }

    val incomeSeries = remember(transactions, quotesBySymbol, fxRates, incomeYearlyMode) {
        if (incomeYearlyMode) {
            StockPortfolioCalculator.computeYearlyIncomeSeries(
                transactions = transactions,
                quotesBySymbol = quotesBySymbol,
                fxRates = fxRates,
                maxYears = 8,
            )
        } else {
            StockPortfolioCalculator.computeMonthlyIncomeSeries(
                transactions = transactions,
                quotesBySymbol = quotesBySymbol,
                fxRates = fxRates,
                maxMonths = 12,
            )
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("stock_performance_income_card"),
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 2-Tab Switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChartSegmentPill(
                    selected = activeTab == 0,
                    label = "Performans & Maliyet",
                    icon = Icons.AutoMirrored.Filled.ShowChart,
                    onClick = { activeTab = 0 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("stock_chart_tab_performance"),
                )
                ChartSegmentPill(
                    selected = activeTab == 1,
                    label = "Gelir (Temettü / Kâr)",
                    icon = Icons.Filled.BarChart,
                    onClick = { activeTab = 1 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("stock_chart_tab_income"),
                )
            }

            if (activeTab == 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PerformanceRangeOption.entries.forEach { rangeOpt ->
                        val chipInteraction = remember { MutableInteractionSource() }
                        FilterChip(
                            selected = selectedRange == rangeOpt,
                            onClick = {
                                if (motionPrefs.hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                selectedRange = rangeOpt
                            },
                            interactionSource = chipInteraction,
                            label = { Text(rangeOpt.label) },
                            modifier = Modifier
                                .vadeTapScale(chipInteraction, pressedScale = 0.93f)
                                .testTag("stock_range_${rangeOpt.name.lowercase(Locale.US)}"),
                        )
                    }
                }

                if (perfSeries.points.size < 2) {
                    EmptyChartHint(
                        message = if (transactions.isEmpty()) {
                            "Performans eğrisini görmek için en az bir hisse alış işlemi ekleyin."
                        } else {
                            "Tarihsel fiyat verisi yüklendiğinde piyasa değeri ve maliyet eğrisi burada görüntülenecek."
                        },
                    )
                } else {
                    InteractiveDualLineChart(
                        points = perfSeries.points,
                        privacyMode = privacyMode,
                        lineColor = MaterialTheme.colorScheme.primary,
                        positiveColor = vade.paid,
                        negativeColor = vade.overdue,
                        costLineColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LegendSwatch(color = MaterialTheme.colorScheme.primary, label = "Piyasa Değeri")
                        LegendSwatch(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            label = "Maliyet (Kesikli)",
                            isDashed = true,
                        )
                    }
                    if (perfSeries.usesCurrentFxRateForForeignHistory && !perfSeries.fxNoteTr.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = perfSeries.fxNoteTr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val monthlyInteraction = remember { MutableInteractionSource() }
                    val yearlyInteraction = remember { MutableInteractionSource() }
                    FilterChip(
                        selected = !incomeYearlyMode,
                        onClick = {
                            if (motionPrefs.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            incomeYearlyMode = false
                        },
                        interactionSource = monthlyInteraction,
                        label = { Text("Aylık") },
                        modifier = Modifier
                            .vadeTapScale(monthlyInteraction, pressedScale = 0.93f)
                            .testTag("stock_income_monthly_chip"),
                    )
                    FilterChip(
                        selected = incomeYearlyMode,
                        onClick = {
                            if (motionPrefs.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            incomeYearlyMode = true
                        },
                        interactionSource = yearlyInteraction,
                        label = { Text("Yıllık") },
                        modifier = Modifier
                            .vadeTapScale(yearlyInteraction, pressedScale = 0.93f)
                            .testTag("stock_income_yearly_chip"),
                    )
                }

                if (incomeSeries.isEmpty()) {
                    EmptyChartHint(
                        message = "Henüz temettü veya realize satış kârı kaydı bulunmuyor. Hisse detayından temettü veya satış ekleyebilirsiniz.",
                    )
                } else {
                    InteractiveIncomeBarChart(
                        items = incomeSeries,
                        dividendColor = vade.paid,
                        realizedProfitColor = MaterialTheme.colorScheme.primary,
                        realizedLossColor = vade.overdue,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LegendSwatch(color = vade.paid, label = "Net Temettü")
                        LegendSwatch(color = MaterialTheme.colorScheme.primary, label = "Realize Kâr")
                        LegendSwatch(color = vade.overdue, label = "Realize Zarar")
                    }
                }
            }
        }
    }
}

@Composable
private fun InteractiveDualLineChart(
    points: List<PortfolioPerformancePoint>,
    privacyMode: Boolean,
    lineColor: Color,
    positiveColor: Color,
    negativeColor: Color,
    costLineColor: Color,
) {
    var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }
    val activePoint = selectedIndex?.let { points.getOrNull(it) } ?: points.last()
    val deltaTry = activePoint.marketValueTry - activePoint.costBasisTry
    val deltaPct = if (activePoint.costBasisTry > 1e-6) (deltaTry / activePoint.costBasisTry) * 100.0 else 0.0
    val deltaColor = if (deltaTry >= 0.0) positiveColor else negativeColor
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val surfaceColor = MaterialTheme.colorScheme.surface

    // Selected / latest point readout bar
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = DateUtils.formatDateShort(activePoint.epochDay) +
                        if (selectedIndex == null) " (Güncel)" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = maskedCurrency(activePoint.marketValueTry),
                    style = AmountTitleStyle,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "Maliyet: ${maskedCurrency(activePoint.costBasisTry)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val fmt = LocalDisplayFormat.current
                val sign = if (deltaTry >= 0.0) "+" else ""
                Text(
                    text = if (privacyMode) {
                        DisplayFormatters.formatMaskedValue(fmt.privacyMaskStyle, "₺")
                    } else {
                        "$sign${DateUtils.formatCurrency(deltaTry, false)} ($sign${String.format(Locale.forLanguageTag("tr-TR"), "%.1f", deltaPct)}%)"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = deltaColor,
                )
            }
        }
    }

    val minVal = remember(points) {
        val rawMin = points.minOf { minOf(it.marketValueTry, it.costBasisTry) }
        max(0.0, rawMin * 0.94)
    }
    val maxVal = remember(points) {
        val rawMax = points.maxOf { maxOf(it.marketValueTry, it.costBasisTry) }
        if (rawMax <= minVal + 1.0) minVal + 100.0 else rawMax * 1.05
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp)
            .pointerInput(points) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    selectedIndex = (frac * (points.lastIndex)).roundToInt().coerceIn(0, points.lastIndex)
                }
            }
            .pointerInput(points) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, _ ->
                        val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        selectedIndex = (frac * (points.lastIndex)).roundToInt().coerceIn(0, points.lastIndex)
                    },
                    onDragEnd = {},
                )
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val padLeft = 8.dp.toPx()
            val padRight = 8.dp.toPx()
            val padTop = 10.dp.toPx()
            val padBottom = 10.dp.toPx()
            val chartW = (size.width - padLeft - padRight).coerceAtLeast(1f)
            val chartH = (size.height - padTop - padBottom).coerceAtLeast(1f)
            val span = (maxVal - minVal).coerceAtLeast(1.0)

            // 3 subtle horizontal gridlines
            for (g in 0..2) {
                val y = padTop + chartH * (g / 2f)
                drawLine(
                    color = gridColor,
                    start = Offset(padLeft, y),
                    end = Offset(padLeft + chartW, y),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            fun xFor(idx: Int): Float = padLeft + chartW * (idx.toFloat() / points.lastIndex.coerceAtLeast(1))
            fun yFor(value: Double): Float {
                val norm = ((value - minVal) / span).toFloat().coerceIn(0f, 1f)
                return padTop + chartH * (1f - norm)
            }

            val marketPath = Path()
            val fillPath = Path()
            val costPath = Path()

            points.forEachIndexed { i, pt ->
                val x = xFor(i)
                val yM = yFor(pt.marketValueTry)
                val yC = yFor(pt.costBasisTry)
                if (i == 0) {
                    marketPath.moveTo(x, yM)
                    fillPath.moveTo(x, padTop + chartH)
                    fillPath.lineTo(x, yM)
                    costPath.moveTo(x, yC)
                } else {
                    marketPath.lineTo(x, yM)
                    fillPath.lineTo(x, yM)
                    costPath.lineTo(x, yC)
                }
                if (i == points.lastIndex) {
                    fillPath.lineTo(x, padTop + chartH)
                    fillPath.close()
                }
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.24f), Color.Transparent),
                    startY = padTop,
                    endY = padTop + chartH,
                ),
            )
            drawPath(
                path = costPath,
                color = costLineColor.copy(alpha = 0.78f),
                style = Stroke(
                    width = 1.8.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
                ),
            )
            drawPath(
                path = marketPath,
                color = lineColor,
                style = Stroke(
                    width = 2.6.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )

            // Crosshair & active marker
            val idx = selectedIndex ?: points.lastIndex
            val cx = xFor(idx)
            val cy = yFor(points[idx].marketValueTry)
            if (selectedIndex != null) {
                drawLine(
                    color = lineColor.copy(alpha = 0.45f),
                    start = Offset(cx, padTop),
                    end = Offset(cx, padTop + chartH),
                    strokeWidth = 1.2.dp.toPx(),
                )
            }
            drawCircle(color = lineColor, radius = 5.5.dp.toPx(), center = Offset(cx, cy))
            drawCircle(color = surfaceColor, radius = 2.6.dp.toPx(), center = Offset(cx, cy))
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = DateUtils.formatDateShort(points.first().epochDay),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "Grafiğe dokunarak tarih bazlı değer görün",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = DateUtils.formatDateShort(points.last().epochDay),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun InteractiveIncomeBarChart(
    items: List<PortfolioIncomePeriodPoint>,
    dividendColor: Color,
    realizedProfitColor: Color,
    realizedLossColor: Color,
) {
    var selectedIdx by remember(items) { mutableIntStateOf(items.lastIndex.coerceAtLeast(0)) }
    val active = items.getOrNull(selectedIdx)
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val highlightBg = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)

    if (active != null) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "${active.label} Dönemi",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Temettü: ${maskedCurrency(active.dividendTry)}",
                        style = AmountBodyStyle,
                        fontWeight = FontWeight.SemiBold,
                        color = dividendColor,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    val fmt = LocalDisplayFormat.current
                    val privacy = fmt.privacyMode || LocalPrivacyMode.current
                    val sign = if (active.realizedPnLTry >= 0.0) "+" else ""
                    Text(
                        text = "Realize K/Z",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = if (privacy) {
                            DisplayFormatters.formatMaskedValue(fmt.privacyMaskStyle, "₺")
                        } else {
                            "$sign${DateUtils.formatCurrency(active.realizedPnLTry, showDecimals = fmt.showDecimals)}"
                        },
                        style = AmountBodyStyle,
                        fontWeight = FontWeight.SemiBold,
                        color = if (active.realizedPnLTry >= 0.0) realizedProfitColor else realizedLossColor,
                    )
                }
            }
        }
    }

    val maxMagnitude = remember(items) {
        items.maxOfOrNull { max(it.dividendTry, abs(it.realizedPnLTry)) }?.coerceAtLeast(1.0) ?: 1.0
    }
    val hasNegative = remember(items) { items.any { it.realizedPnLTry < 0.0 } }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp)
            .pointerInput(items) {
                detectTapGestures { offset ->
                    val slotW = size.width.toFloat() / items.size.coerceAtLeast(1)
                    selectedIdx = (offset.x / slotW).toInt().coerceIn(0, items.lastIndex)
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val padH = 6.dp.toPx()
            val padV = 10.dp.toPx()
            val w = (size.width - padH * 2).coerceAtLeast(1f)
            val h = (size.height - padV * 2).coerceAtLeast(1f)
            val baselineY = if (hasNegative) padV + h * 0.68f else padV + h
            val upH = baselineY - padV
            val downH = (padV + h) - baselineY
            val slotW = w / items.size.coerceAtLeast(1)

            drawLine(
                color = gridColor,
                start = Offset(padH, baselineY),
                end = Offset(padH + w, baselineY),
                strokeWidth = 1.2.dp.toPx(),
            )

            items.forEachIndexed { idx, item ->
                val slotStart = padH + idx * slotW
                if (idx == selectedIdx) {
                    drawRoundRect(
                        color = highlightBg,
                        topLeft = Offset(slotStart + 2.dp.toPx(), padV),
                        size = Size((slotW - 4.dp.toPx()).coerceAtLeast(1f), h),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                    )
                }
                val barW = ((slotW * 0.34f).coerceAtMost(16.dp.toPx())).coerceAtLeast(4.dp.toPx())
                val center = slotStart + slotW / 2f

                // Dividend bar (left)
                if (item.dividendTry > 0.0) {
                    val bh = ((item.dividendTry / maxMagnitude) * upH).toFloat().coerceAtLeast(3.dp.toPx())
                    drawRoundRect(
                        color = dividendColor,
                        topLeft = Offset(center - barW - 1.5.dp.toPx(), baselineY - bh),
                        size = Size(barW, bh),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                    )
                }
                // Realized P&L bar (right)
                if (abs(item.realizedPnLTry) > 1e-6) {
                    if (item.realizedPnLTry >= 0.0) {
                        val bh = ((item.realizedPnLTry / maxMagnitude) * upH).toFloat().coerceAtLeast(3.dp.toPx())
                        drawRoundRect(
                            color = realizedProfitColor,
                            topLeft = Offset(center + 1.5.dp.toPx(), baselineY - bh),
                            size = Size(barW, bh),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                        )
                    } else {
                        val bh = ((abs(item.realizedPnLTry) / maxMagnitude) * downH.coerceAtLeast(12f))
                            .toFloat()
                            .coerceAtLeast(3.dp.toPx())
                        drawRoundRect(
                            color = realizedLossColor,
                            topLeft = Offset(center + 1.5.dp.toPx(), baselineY),
                            size = Size(barW, bh),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                        )
                    }
                }
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        val step = (items.size / 4).coerceAtLeast(1)
        items.forEachIndexed { idx, item ->
            if (idx == 0 || idx == items.lastIndex || idx % step == 0) {
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (idx == selectedIdx) FontWeight.Bold else FontWeight.Normal,
                    color = if (idx == selectedIdx) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun PortfolioAllocationDonutCard(
    summary: PortfolioSummary,
    modifier: Modifier = Modifier,
) {
    val vade = LocalVadeColors.current
    var activeTab by rememberSaveable { mutableStateOf(AllocationTab.STOCK) }
    val slices: List<AllocationSlice> = when (activeTab) {
        AllocationTab.STOCK -> summary.stockAllocations
        AllocationTab.MARKET -> summary.marketAllocations
        AllocationTab.CURRENCY -> summary.currencyAllocations
    }
    var selectedKey by remember(activeTab, slices) { mutableStateOf<String?>(null) }
    val activeSlice = selectedKey?.let { key -> slices.firstOrNull { it.key == key } }

    val sliceColors = listOf(
        MaterialTheme.colorScheme.primary,
        vade.paid,
        vade.dueSoon,
        MaterialTheme.colorScheme.secondary,
        vade.catCreditCard,
        MaterialTheme.colorScheme.tertiary,
        vade.overdue,
        MaterialTheme.colorScheme.outline,
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("stock_allocation_donut_card"),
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.DonutLarge,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Portföy Dağılımı",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            val motionPrefs = LocalMotionPrefs.current
            val haptic = LocalHapticFeedback.current
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AllocationTab.entries.forEach { tab ->
                    val chipInteraction = remember { MutableInteractionSource() }
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = {
                            if (motionPrefs.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            activeTab = tab
                            selectedKey = null
                        },
                        interactionSource = chipInteraction,
                        label = { Text(tab.label) },
                        modifier = Modifier
                            .vadeTapScale(chipInteraction, pressedScale = 0.93f)
                            .testTag("stock_alloc_tab_${tab.name.lowercase(Locale.US)}"),
                    )
                }
            }

            if (slices.isEmpty() || summary.totalMarketValueTry <= 0.0) {
                EmptyChartHint(message = "Dağılım grafiği için açık hisse pozisyonu ekleyin.")
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(196.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(
                        modifier = Modifier
                            .size(188.dp)
                            .pointerInput(slices) {
                                detectTapGestures { offset ->
                                    val cx = size.width / 2f
                                    val cy = size.height / 2f
                                    val dx = offset.x - cx
                                    val dy = offset.y - cy
                                    val dist = hypot(dx.toDouble(), dy.toDouble())
                                    val outerR = minOf(size.width, size.height) / 2f
                                    val innerR = outerR * 0.45f
                                    if (dist in innerR.toDouble()..outerR.toDouble()) {
                                        var deg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 90.0
                                        if (deg < 0) deg += 360.0
                                        var acc = 0.0
                                        var tapped: String? = null
                                        for (slice in slices) {
                                            val sweep = slice.fraction * 360.0
                                            if (deg >= acc && deg <= acc + sweep) {
                                                tapped = slice.key
                                                break
                                            }
                                            acc += sweep
                                        }
                                        selectedKey = if (selectedKey == tapped) null else tapped
                                    } else {
                                        selectedKey = null
                                    }
                                }
                            },
                    ) {
                        val diameter = minOf(size.width, size.height) - 24.dp.toPx()
                        val topLeft = Offset(
                            (size.width - diameter) / 2f,
                            (size.height - diameter) / 2f,
                        )
                        val arcSize = Size(diameter, diameter)
                        var startAngle = -90f
                        val gap = if (slices.size > 1) 2.2f else 0f

                        slices.forEachIndexed { idx, slice ->
                            val sweep = (slice.fraction.toFloat() * 360f - gap).coerceAtLeast(1f)
                            val isSelected = selectedKey == slice.key
                            val strokeW = if (isSelected) 28.dp.toPx() else 22.dp.toPx()
                            val color = sliceColors[idx % sliceColors.size]
                            val alpha = if (selectedKey == null || isSelected) 1f else 0.35f
                            drawArc(
                                color = color.copy(alpha = alpha),
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeW, cap = StrokeCap.Butt),
                            )
                            startAngle += slice.fraction.toFloat() * 360f
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 44.dp),
                    ) {
                        Text(
                            text = activeSlice?.label ?: "Toplam",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = activeSlice?.let {
                                String.format(Locale.forLanguageTag("tr-TR"), "%%%.1f", it.fraction * 100.0)
                            } ?: "${summary.openHoldingCount} Hisse",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = maskedCurrency(activeSlice?.valueTry ?: summary.totalMarketValueTry),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    slices.forEachIndexed { idx, slice ->
                        val color = sliceColors[idx % sliceColors.size]
                        val isSelected = selectedKey == slice.key
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(MaterialTheme.shapes.small)
                                .background(
                                    if (isSelected) color.copy(alpha = 0.12f)
                                    else Color.Transparent
                                )
                                .vadePressScale(pressedScale = 0.98f) {
                                    selectedKey = if (isSelected) null else slice.key
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("stock_alloc_row_${slice.key}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(color),
                                )
                                Text(
                                    text = slice.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = maskedCurrency(slice.valueTry),
                                    style = AmountBodyStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = String.format(Locale.forLanguageTag("tr-TR"), "%%%.1f", slice.fraction * 100.0),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = color,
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
private fun ChartSegmentPill(
    selected: Boolean,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motionPrefs = LocalMotionPrefs.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = {
            if (motionPrefs.hapticsEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            onClick()
        },
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = modifier
            .heightIn(min = 48.dp)
            .vadeTapScale(interactionSource, pressedScale = 0.95f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LegendSwatch(
    color: Color,
    label: String,
    isDashed: Boolean = false,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (isDashed) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(modifier = Modifier.size(width = 5.dp, height = 2.dp).background(color))
                Box(modifier = Modifier.size(width = 5.dp, height = 2.dp).background(color))
            }
        } else {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EmptyChartHint(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(112.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
