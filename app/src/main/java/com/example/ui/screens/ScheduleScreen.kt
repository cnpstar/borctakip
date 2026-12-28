package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.YearMonthKey
import com.example.data.model.AnnualExpenseEntity
import com.example.ui.DayDensityPoint
import com.example.data.model.InstallmentWithDebt
import com.example.ui.ScheduleStatusFilter
import com.example.ui.VadePlanUiState
import com.example.ui.components.StatusPill
import com.example.ui.components.SwipeableInstallmentCard
import com.example.ui.components.LocalMotionPrefs
import com.example.ui.components.MonthNavigatorBar
import com.example.ui.components.maskedCurrency
import com.example.ui.components.vadeEntrance
import com.example.ui.components.vadePressScale
import com.example.ui.components.vadeTabTransition
import com.example.ui.components.vadeTapScale
import com.example.ui.theme.AmountBodyStyle
import com.example.ui.theme.LocalVadeColors
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

@Composable
fun ScheduleScreen(
    uiState: VadePlanUiState,
    onShiftMonth: (Int) -> Unit,
    onSetMonth: (YearMonthKey) -> Unit,
    onSelectFilter: (ScheduleStatusFilter) -> Unit,
    onToggleSelectedDay: (Long?) -> Unit,
    onToggleInstallmentPaid: (Long, Boolean) -> Unit,
    onEnterStatementAmount: (InstallmentWithDebt) -> Unit,
    onOpenDebtDetail: (Long) -> Unit,
    onSnoozeInstallment: (InstallmentWithDebt) -> Unit = {},
    onEditPolicy: (AnnualExpenseEntity) -> Unit = {},
    onOpenPolicies: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val vade = LocalVadeColors.current
    val motionPrefs = LocalMotionPrefs.current
    val monthTotal = uiState.scheduleItems.sumOf { it.installment.amount }
    val monthPaid = uiState.scheduleItems.filter { it.installment.isPaid }.sumOf { it.installment.amount }
    val monthRemaining = uiState.scheduleItems.filter { !it.installment.isPaid }.sumOf { it.installment.amount }

    val groupedByDay = remember(uiState.scheduleItems) {
        uiState.scheduleItems.groupBy { it.installment.dueDateEpochDay }.toSortedMap()
    }
    val showPolicies = uiState.personalization.moduleVisibility.showAnnualExpenses
    val monthPolicies = remember(showPolicies, uiState.annualExpenses, uiState.scheduleMonth) {
        if (!showPolicies) emptyList()
        else uiState.annualExpenses
            .filter { DateUtils.yearMonthOf(it.nextDueDateEpochDay) == uiState.scheduleMonth }
            .sortedBy { it.nextDueDateEpochDay }
    }
    val policyExpiryDays = remember(monthPolicies) {
        monthPolicies.map { it.nextDueDateEpochDay }.toSet()
    }
    val visiblePolicies = remember(monthPolicies, uiState.scheduleSelectedDayEpoch) {
        val sel = uiState.scheduleSelectedDayEpoch
        if (sel == null) monthPolicies else monthPolicies.filter { it.nextDueDateEpochDay == sel }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("schedule_screen_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "schedule_month_nav") {
            MonthNavigatorBar(
                yearMonth = uiState.scheduleMonth,
                onPrevious = { onShiftMonth(-1) },
                onNext = { onShiftMonth(1) },
                onJumpToToday = { onSetMonth(DateUtils.currentYearMonth()) },
            )
        }

        item(key = "payment_density_heatmap") {
            AnimatedContent(
                targetState = uiState.scheduleMonth,
                transitionSpec = {
                    vadeTabTransition(
                        targetIndex = targetState.year * 12 + targetState.month,
                        initialIndex = initialState.year * 12 + initialState.month,
                        animationsEnabled = motionPrefs.animationsEnabled,
                    )
                },
                contentKey = { it.year * 12 + it.month },
                label = "schedule_heatmap_month_transition",
            ) { targetMonth ->
                PaymentDensityHeatmapCard(
                    yearMonth = targetMonth,
                    densities = uiState.scheduleDayDensities,
                    policyExpiryDays = policyExpiryDays,
                    selectedDayEpoch = uiState.scheduleSelectedDayEpoch,
                    onToggleDay = onToggleSelectedDay,
                )
            }
        }

        item(key = "schedule_filters") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                uiState.scheduleSelectedDayEpoch?.let { selectedEpoch ->
                    val clearDayInteraction = remember { MutableInteractionSource() }
                    InputChip(
                        selected = true,
                        onClick = { onToggleSelectedDay(null) },
                        label = { Text("Gün: ${DateUtils.formatDateDayMonth(selectedEpoch)}") },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Gün filtresini temizle",
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        interactionSource = clearDayInteraction,
                        modifier = Modifier
                            .vadeTapScale(clearDayInteraction)
                            .testTag("schedule_clear_day_chip"),
                    )
                }

                ScheduleStatusFilter.entries.forEach { filter ->
                    val chipInteraction = remember { MutableInteractionSource() }
                    FilterChip(
                        selected = uiState.scheduleFilter == filter,
                        onClick = { onSelectFilter(filter) },
                        label = { Text(filter.labelTr) },
                        interactionSource = chipInteraction,
                        modifier = Modifier
                            .vadeTapScale(chipInteraction)
                            .testTag("schedule_filter_${filter.name.lowercase(Locale.US)}"),
                    )
                }
            }
        }

        item(key = "schedule_totals_strip") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .vadeEntrance(1),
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
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    ScheduleMetric(
                        label = "Filtrelenen",
                        value = maskedCurrency(monthTotal, showDecimals = false),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    ScheduleMetric(
                        label = "Ödenen",
                        value = maskedCurrency(monthPaid, showDecimals = false),
                        color = vade.paid,
                    )
                    ScheduleMetric(
                        label = "Kalan",
                        value = maskedCurrency(monthRemaining, showDecimals = false),
                        color = MaterialTheme.colorScheme.primary,
                        alignEnd = true,
                    )
                }
            }
        }

        if (visiblePolicies.isNotEmpty()) {
            item(key = "schedule_expiring_policies") {
                ScheduleExpiringPoliciesCard(
                    policies = visiblePolicies,
                    onEditPolicy = onEditPolicy,
                    onOpenPolicies = onOpenPolicies,
                )
            }
        }

        if (groupedByDay.isEmpty()) {
            item(key = "schedule_empty") {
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
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.EventAvailable,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Bu görünümde ödeme kaydı yok",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (uiState.scheduleSelectedDayEpoch != null) {
                                "${DateUtils.formatDateShort(uiState.scheduleSelectedDayEpoch)} tarihinde seçili filtreye uygun ödeme yok."
                            } else {
                                "${DateUtils.formatMonthYear(uiState.scheduleMonth)} ayı için seçili filtrede ödeme bulunamadı."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        } else {
            groupedByDay.forEach { (epochDay, dayItems) ->
                item(key = "day_header_$epochDay") {
                    val vadeColors = LocalVadeColors.current
                    val dayTotal = dayItems.sumOf { it.installment.amount }
                    val dayHasPending = dayItems.any { !it.installment.isPaid && it.installment.isAmountPending }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = DateUtils.formatDateShort(epochDay),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = when {
                                dayTotal <= 0.0 && dayHasPending -> "Ekstre Bekleniyor"
                                dayHasPending -> "${maskedCurrency(dayTotal)} + Ekstre"
                                else -> maskedCurrency(dayTotal)
                            },
                            style = AmountBodyStyle,
                            color = if (dayTotal <= 0.0 && dayHasPending) {
                                vadeColors.dueSoon
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }

                items(
                    items = dayItems,
                    key = { "sched_item_${it.installment.id}" },
                ) { item ->
                    SwipeableInstallmentCard(
                        item = item,
                        onTogglePaid = { markPaid ->
                            onToggleInstallmentPaid(item.installment.id, markPaid)
                        },
                        onSnoozeOneDay = { onSnoozeInstallment(item) },
                        onEnterStatementAmount = { onEnterStatementAmount(item) },
                        onClick = { onOpenDebtDetail(item.debt.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ScheduleExpiringPoliciesCard(
    policies: List<AnnualExpenseEntity>,
    onEditPolicy: (AnnualExpenseEntity) -> Unit,
    onOpenPolicies: () -> Unit,
) {
    val vade = LocalVadeColors.current
    val today = DateUtils.todayEpochDay()
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("schedule_expiring_policies_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f),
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Bu Ay Biten Poliçeler (${policies.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                TextButton(
                    onClick = onOpenPolicies,
                    modifier = Modifier.testTag("schedule_open_policies_btn"),
                ) {
                    Text("Sigorta →")
                }
            }

            policies.forEach { policy ->
                val daysUntil = DateUtils.daysUntil(policy.nextDueDateEpochDay, today)
                val isOverdue = daysUntil < 0
                val inWindow = !isOverdue && policy.isInRenewalWindow(today)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .vadePressScale { onEditPolicy(policy) }
                        .testTag("schedule_policy_row_${policy.id}"),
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
                                text = policy.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = buildString {
                                    append(policy.category.shortTitleTr)
                                    append(" · ")
                                    append(DateUtils.formatDateShort(policy.nextDueDateEpochDay))
                                    if (policy.companyName.isNotBlank()) {
                                        append(" · ")
                                        append(policy.companyName)
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(modifier = Modifier.size(8.dp))
                        StatusPill(
                            text = when {
                                isOverdue -> "${-daysUntil}g geçti"
                                daysUntil == 0L -> "Son gün"
                                inWindow -> "${daysUntil}g · Açıldı"
                                else -> maskedCurrency(policy.amount, showDecimals = false)
                            },
                            containerColor = when {
                                isOverdue -> vade.overdueContainer
                                inWindow -> vade.dueSoonContainer
                                else -> MaterialTheme.colorScheme.tertiaryContainer
                            },
                            contentColor = when {
                                isOverdue -> vade.overdue
                                inWindow -> vade.dueSoon
                                else -> MaterialTheme.colorScheme.onTertiaryContainer
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentDensityHeatmapCard(
    yearMonth: YearMonthKey,
    densities: List<DayDensityPoint>,
    policyExpiryDays: Set<Long>,
    selectedDayEpoch: Long?,
    onToggleDay: (Long?) -> Unit,
) {
    val vade = LocalVadeColors.current
    val today = DateUtils.todayEpochDay()
    val maxDayAmount = remember(densities) {
        (densities.maxOfOrNull { it.totalAmount } ?: 0.0).coerceAtLeast(1.0)
    }

    // Offset so Monday = 0 .. Sunday = 6
    val leadingEmptySlots = remember(yearMonth) {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(Calendar.YEAR, yearMonth.year)
            set(Calendar.MONTH, (yearMonth.month - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, 1)
        }
        when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            else -> 6
        }
    }

    val cells = remember(leadingEmptySlots, densities) {
        buildList<DayDensityPoint?> {
            repeat(leadingEmptySlots) { add(null) }
            addAll(densities)
            while (size % 7 != 0) add(null)
        }
    }
    val weeks = remember(cells) { cells.chunked(7) }
    val weekdayLabels = remember { listOf("Pt", "Sa", "Ça", "Pe", "Cu", "Ct", "Pz") }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("payment_density_heatmap"),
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Ödeme Yoğunluğu Haritası",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Filtrelemek için güne dokunun",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                weekdayLabels.forEach { dayName ->
                    Text(
                        text = dayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                weeks.forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        week.forEach { dayPoint ->
                            if (dayPoint == null) {
                                Spacer(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp),
                                )
                            } else {
                                val isSelected = selectedDayEpoch == dayPoint.epochDay
                                val isToday = dayPoint.epochDay == today
                                val hasPolicyExpiry = dayPoint.epochDay in policyExpiryDays
                                val intensity = (dayPoint.totalAmount / maxDayAmount).toFloat().coerceIn(0f, 1f)

                                val bgColor = when {
                                    dayPoint.count == 0 -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                    dayPoint.hasOverdue -> vade.overdue.copy(alpha = 0.22f + intensity * 0.55f)
                                    dayPoint.hasUnpaidPending && dayPoint.unpaidAmount <= 0.0 -> vade.dueSoonContainer
                                    dayPoint.unpaidAmount <= 0.0 -> vade.paidContainer
                                    intensity >= 0.65f -> MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)
                                    intensity >= 0.3f -> MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
                                    else -> MaterialTheme.colorScheme.primaryContainer
                                }
                                val fgColor = when {
                                    dayPoint.count == 0 -> MaterialTheme.colorScheme.onSurfaceVariant
                                    dayPoint.hasOverdue && intensity >= 0.5f -> Color.White
                                    dayPoint.hasOverdue -> vade.overdue
                                    dayPoint.hasUnpaidPending && dayPoint.unpaidAmount <= 0.0 -> vade.dueSoon
                                    dayPoint.unpaidAmount <= 0.0 -> vade.paid
                                    intensity >= 0.65f -> MaterialTheme.colorScheme.onPrimary
                                    else -> MaterialTheme.colorScheme.onPrimaryContainer
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(bgColor)
                                        .then(
                                            when {
                                                isSelected -> Modifier.border(
                                                    width = 2.dp,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    shape = RoundedCornerShape(10.dp),
                                                )
                                                isToday -> Modifier.border(
                                                    width = 1.5.dp,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    shape = RoundedCornerShape(10.dp),
                                                )
                                                hasPolicyExpiry && dayPoint.count == 0 -> Modifier.border(
                                                    width = 1.dp,
                                                    color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f),
                                                    shape = RoundedCornerShape(10.dp),
                                                )
                                                else -> Modifier
                                            }
                                        )
                                        .vadePressScale(pressedScale = 0.90f) { onToggleDay(dayPoint.epochDay) }
                                        .testTag("heatmap_day_${dayPoint.dayOfMonth}"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "${dayPoint.dayOfMonth}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (dayPoint.count > 0 || isToday || hasPolicyExpiry) FontWeight.Bold else FontWeight.Normal,
                                            color = if (hasPolicyExpiry && dayPoint.count == 0) MaterialTheme.colorScheme.tertiary else fgColor,
                                        )
                                        if (dayPoint.count > 1 || hasPolicyExpiry) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                if (dayPoint.count > 1) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(4.dp)
                                                            .clip(CircleShape)
                                                            .background(fgColor),
                                                    )
                                                }
                                                if (hasPolicyExpiry) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(5.dp)
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.tertiary),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HeatmapLegendChip(color = vade.paidContainer, label = "Ödendi")
                HeatmapLegendChip(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), label = "Hafif")
                HeatmapLegendChip(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f), label = "Yoğun")
                HeatmapLegendChip(color = vade.overdue.copy(alpha = 0.7f), label = "Geciken")
                HeatmapLegendChip(color = MaterialTheme.colorScheme.tertiary, label = "Poliçe")
            }
        }
    }
}

@Composable
private fun HeatmapLegendChip(
    color: Color,
    label: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ScheduleMetric(
    label: String,
    value: String,
    color: Color,
    alignEnd: Boolean = false,
) {
    Column(horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = AmountBodyStyle,
            fontWeight = FontWeight.Bold,
            color = color,
        )
    }
}
