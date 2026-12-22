package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.YearMonthKey
import com.example.data.model.DebtCategory
import com.example.data.model.DebtEntity
import com.example.data.model.DebtWithInstallments
import com.example.data.model.GoalCurrency
import com.example.data.model.InstallmentWithDebt
import com.example.ui.theme.AmountBodyStyle
import com.example.ui.theme.AmountTitleStyle
import com.example.ui.theme.LocalVadeColors

@androidx.compose.runtime.Immutable
data class VadeDisplayFormat(
    val privacyMode: Boolean = false,
    val privacyMaskStyle: com.example.data.model.PrivacyMaskStyle = com.example.data.model.PrivacyMaskStyle.DOTS,
    val showDecimals: Boolean = true,
    val secondaryCurrency: com.example.data.model.SecondaryReferenceCurrency =
        com.example.data.model.SecondaryReferenceCurrency.NONE,
)

val LocalPrivacyMode = staticCompositionLocalOf { false }

val LocalDisplayFormat = staticCompositionLocalOf { VadeDisplayFormat() }

object DisplayFormatters {
    fun formatMaskedValue(
        style: com.example.data.model.PrivacyMaskStyle,
        suffix: String,
    ): String = when (style) {
        com.example.data.model.PrivacyMaskStyle.DOTS -> if (suffix.isEmpty()) "••••" else "•••• $suffix"
        com.example.data.model.PrivacyMaskStyle.ASTERISKS -> if (suffix.isEmpty()) "***" else "*** $suffix"
        com.example.data.model.PrivacyMaskStyle.LABEL -> "Gizli"
    }

    fun formatMaskedPrefixValue(
        style: com.example.data.model.PrivacyMaskStyle,
        prefix: String,
    ): String = when (style) {
        com.example.data.model.PrivacyMaskStyle.DOTS -> "$prefix ••••"
        com.example.data.model.PrivacyMaskStyle.ASTERISKS -> "$prefix ***"
        com.example.data.model.PrivacyMaskStyle.LABEL -> "Gizli"
    }

    fun formatCurrency(
        amount: Double,
        showDecimalsArg: Boolean,
        format: VadeDisplayFormat,
    ): String {
        if (format.privacyMode) return formatMaskedValue(format.privacyMaskStyle, "₺")
        return DateUtils.formatCurrency(amount, showDecimals = showDecimalsArg && format.showDecimals)
    }

    fun formatSecondaryEquivalent(
        amountTry: Double,
        fx: com.example.data.model.ExchangeRateState,
        format: VadeDisplayFormat,
    ): String? {
        val ref = format.secondaryCurrency
        if (ref == com.example.data.model.SecondaryReferenceCurrency.NONE) return null
        if (kotlin.math.abs(amountTry) < 0.01) return null
        return when (ref) {
            com.example.data.model.SecondaryReferenceCurrency.NONE -> null
            com.example.data.model.SecondaryReferenceCurrency.USD -> {
                val rate = fx.usdToTry?.takeIf { it > 0.0 } ?: return null
                if (format.privacyMode) formatMaskedPrefixValue(format.privacyMaskStyle, "$")
                else "≈ ${DateUtils.formatUsd(amountTry / rate)}"
            }
            com.example.data.model.SecondaryReferenceCurrency.EUR -> {
                val rate = fx.eurToTry?.takeIf { it > 0.0 } ?: return null
                if (format.privacyMode) formatMaskedPrefixValue(format.privacyMaskStyle, "€")
                else "≈ ${DateUtils.formatEur(amountTry / rate)}"
            }
            com.example.data.model.SecondaryReferenceCurrency.GOLD_GRAM -> {
                val rate = fx.goldGramTry?.takeIf { it > 0.0 } ?: return null
                if (format.privacyMode) formatMaskedValue(format.privacyMaskStyle, "gr")
                else "≈ ${com.example.data.FinanceAnalyticsEngine.formatGoldGrams(amountTry / rate)}"
            }
        }
    }
}

@Composable
fun maskedCurrency(amount: Double, showDecimals: Boolean = true): String {
    val fmt = LocalDisplayFormat.current
    val privacy = fmt.privacyMode || LocalPrivacyMode.current
    return if (privacy) {
        DisplayFormatters.formatMaskedValue(fmt.privacyMaskStyle, "₺")
    } else {
        DateUtils.formatCurrency(amount, showDecimals = showDecimals && fmt.showDecimals)
    }
}

@Composable
fun maskedCompactCurrency(amount: Double): String {
    val fmt = LocalDisplayFormat.current
    val privacy = fmt.privacyMode || LocalPrivacyMode.current
    return if (privacy) {
        DisplayFormatters.formatMaskedValue(fmt.privacyMaskStyle, "₺")
    } else {
        DateUtils.formatCompactCurrency(amount)
    }
}

@Composable
fun maskedUsd(amount: Double): String {
    val fmt = LocalDisplayFormat.current
    val privacy = fmt.privacyMode || LocalPrivacyMode.current
    return if (privacy) {
        DisplayFormatters.formatMaskedPrefixValue(fmt.privacyMaskStyle, "$")
    } else {
        DateUtils.formatUsd(amount)
    }
}

@Composable
fun maskedEur(amount: Double): String {
    val fmt = LocalDisplayFormat.current
    val privacy = fmt.privacyMode || LocalPrivacyMode.current
    return if (privacy) {
        DisplayFormatters.formatMaskedPrefixValue(fmt.privacyMaskStyle, "€")
    } else {
        DateUtils.formatEur(amount)
    }
}

@Composable
fun maskedAmount(amount: Double, currency: GoalCurrency): String {
    return when (currency) {
        GoalCurrency.TRY -> maskedCurrency(amount, showDecimals = false)
        GoalCurrency.USD -> maskedUsd(amount)
        GoalCurrency.EUR -> maskedEur(amount)
    }
}

@Composable
fun maskedGoldGrams(grams: Double): String {
    val fmt = LocalDisplayFormat.current
    val privacy = fmt.privacyMode || LocalPrivacyMode.current
    return if (privacy) {
        DisplayFormatters.formatMaskedValue(fmt.privacyMaskStyle, "gr")
    } else {
        com.example.data.FinanceAnalyticsEngine.formatGoldGrams(grams)
    }
}

@Composable
fun maskedQuarterGold(quarters: Double): String {
    val fmt = LocalDisplayFormat.current
    val privacy = fmt.privacyMode || LocalPrivacyMode.current
    return if (privacy) {
        DisplayFormatters.formatMaskedValue(fmt.privacyMaskStyle, "Çeyrek")
    } else {
        com.example.data.FinanceAnalyticsEngine.formatQuarterGold(quarters)
    }
}

@Composable
fun SecondaryCurrencyTag(
    amountTry: Double,
    fx: com.example.data.model.ExchangeRateState,
    textColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
    modifier: Modifier = Modifier,
) {
    val fmt = LocalDisplayFormat.current
    val effectiveFmt = if (LocalPrivacyMode.current && !fmt.privacyMode) fmt.copy(privacyMode = true) else fmt
    val label = DisplayFormatters.formatSecondaryEquivalent(amountTry, fx, effectiveFmt) ?: return
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
        modifier = modifier,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

fun DebtCategory.icon(): ImageVector = when (this) {
    DebtCategory.LOAN -> Icons.Filled.AccountBalance
    DebtCategory.OVERDRAFT -> Icons.Filled.AccountBalanceWallet
    DebtCategory.CASH_ADVANCE -> Icons.Filled.Payments
    DebtCategory.CREDIT_CARD -> Icons.Filled.CreditCard
    DebtCategory.SUBSCRIPTION_BILL -> Icons.Filled.Receipt
    DebtCategory.OTHER -> Icons.Filled.ReceiptLong
}

@Composable
fun DebtCategory.accentColor(): Color {
    val vade = LocalVadeColors.current
    return when (this) {
        DebtCategory.LOAN -> vade.catLoan
        DebtCategory.OVERDRAFT -> vade.catOverdraft
        DebtCategory.CASH_ADVANCE -> vade.catCashAdvance
        DebtCategory.CREDIT_CARD -> vade.catCreditCard
        DebtCategory.SUBSCRIPTION_BILL -> MaterialTheme.colorScheme.tertiary
        DebtCategory.OTHER -> vade.catOther
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun PolicyRenewalMiniBadge(
    debt: DebtEntity,
    todayEpochDay: Long = DateUtils.todayEpochDay(),
    showUpcomingDate: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val renewalDate = debt.renewalDateEpochDay ?: return
    val vade = LocalVadeColors.current
    val daysLeft = renewalDate - todayEpochDay
    val inWindow = daysLeft <= debt.effectiveRenewalWarningDays.toLong()
    val policyShort = debt.renewalCategoryEnum?.shortTitleTr ?: "Poliçe"

    if (!inWindow && !showUpcomingDate) return

    val (label, bg, fg) = when {
        daysLeft < 0L -> Triple(
            "$policyShort ${-daysLeft}g geçti",
            vade.overdueContainer,
            vade.overdue,
        )
        daysLeft == 0L -> Triple(
            "$policyShort bugün!",
            vade.overdueContainer,
            vade.overdue,
        )
        inWindow -> Triple(
            "$policyShort yenile: ${daysLeft}g",
            vade.dueSoonContainer,
            vade.dueSoon,
        )
        else -> Triple(
            "$policyShort: ${DateUtils.formatDateDayMonth(renewalDate)}",
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
            MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }

    StatusPill(
        text = label,
        containerColor = bg,
        contentColor = fg,
        modifier = modifier.testTag("policy_renewal_badge_${debt.id}"),
    )
}

@Composable
fun InstallmentRowCard(
    item: InstallmentWithDebt,
    onTogglePaid: (Boolean) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onEnterStatementAmount: (() -> Unit)? = null,
) {
    val vade = LocalVadeColors.current
    val inst = item.installment
    val debt = item.debt
    val today = DateUtils.todayEpochDay()
    val diff = DateUtils.daysUntil(inst.dueDateEpochDay, today)
    val isOverdue = !inst.isPaid && diff < 0
    val isDueSoon = !inst.isPaid && diff in 0L..3L
    val isPendingStatement = !inst.isPaid && inst.isAmountPending
    val catColor = debt.category.accentColor()

    val badgeContainer = when {
        inst.isPaid -> vade.paidContainer
        isOverdue -> vade.overdueContainer
        isDueSoon -> vade.dueSoonContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val badgeContent = when {
        inst.isPaid -> vade.paid
        isOverdue -> vade.overdue
        isDueSoon -> vade.dueSoon
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val checkTint by animateColorAsState(
        targetValue = if (inst.isPaid) vade.paid else MaterialTheme.colorScheme.outline,
        label = "checkTint",
    )

    val motionPrefs = LocalMotionPrefs.current
    val haptic = LocalHapticFeedback.current
    val actionInteraction = remember { MutableInteractionSource() }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .vadePressScale(onClick = onClick)
            .testTag("installment_card_${inst.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = if (isOverdue) vade.overdue.copy(alpha = 0.35f)
                    else MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.medium,
                )
                .padding(start = 12.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(catColor.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = debt.category.icon(),
                    contentDescription = debt.category.titleTr,
                    tint = catColor,
                    modifier = Modifier.size(22.dp),
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = debt.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (inst.isPaid) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        textDecoration = if (inst.isPaid) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    val displayTotal = debt.displayTotalInstallments(inst)
                    if (!debt.isOpenEndedRecurring && displayTotal > 1) {
                        Text(
                            text = "${debt.displayInstallmentNumber(inst)}/$displayTotal",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatusPill(
                        text = DateUtils.formatRelativeDue(inst.dueDateEpochDay, inst.isPaid, today),
                        containerColor = badgeContainer,
                        contentColor = badgeContent,
                    )
                    if (debt.hasPolicyRenewal && debt.isRenewalWindowActive(today)) {
                        PolicyRenewalMiniBadge(
                            debt = debt,
                            todayEpochDay = today,
                            showUpcomingDate = false,
                        )
                    } else if (debt.institution.isNotBlank()) {
                        Text(
                            text = debt.institution,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                if (isPendingStatement) {
                    StatusPill(
                        text = "Ekstre Bekleniyor",
                        containerColor = vade.dueSoonContainer,
                        contentColor = vade.dueSoon,
                    )
                } else {
                    Text(
                        text = maskedCurrency(inst.amount),
                        style = AmountBodyStyle,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            inst.isPaid -> vade.paid
                            isOverdue -> vade.overdue
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                    )
                }
                Text(
                    text = DateUtils.formatDateDayMonth(inst.dueDateEpochDay),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (isPendingStatement) {
                IconButton(
                    onClick = {
                        if (motionPrefs.hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onEnterStatementAmount?.invoke() ?: onClick()
                    },
                    interactionSource = actionInteraction,
                    modifier = Modifier
                        .vadeTapScale(actionInteraction, pressedScale = 0.88f)
                        .testTag("enter_statement_btn_${inst.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Ekstre tutarı gir",
                        tint = vade.dueSoon,
                        modifier = Modifier.size(22.dp),
                    )
                }
            } else {
                IconButton(
                    onClick = {
                        if (motionPrefs.hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onTogglePaid(!inst.isPaid)
                    },
                    interactionSource = actionInteraction,
                    modifier = Modifier
                        .vadeTapScale(actionInteraction, pressedScale = 0.86f)
                        .testTag("toggle_paid_btn_${inst.id}"),
                ) {
                    Icon(
                        imageVector = if (inst.isPaid) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = if (inst.isPaid) "Ödemeyi geri al" else "Ödendi olarak işaretle",
                        tint = checkTint,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeableInstallmentCard(
    item: InstallmentWithDebt,
    onTogglePaid: (Boolean) -> Unit,
    onSnoozeOneDay: () -> Unit,
    onEnterStatementAmount: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val vade = LocalVadeColors.current
    val motionPrefs = LocalMotionPrefs.current
    val haptic = LocalHapticFeedback.current
    val currentItem by rememberUpdatedState(item)
    val currentTogglePaid by rememberUpdatedState(onTogglePaid)
    val currentSnooze by rememberUpdatedState(onSnoozeOneDay)
    val currentEnterStatement by rememberUpdatedState(onEnterStatementAmount)
    val currentHapticsEnabled by rememberUpdatedState(motionPrefs.hapticsEnabled)

    val inst = item.installment
    val isPendingStatement = !inst.isPaid && inst.isAmountPending

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    if (currentHapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    val targetInst = currentItem.installment
                    if (targetInst.isAmountPending && !targetInst.isPaid) {
                        currentEnterStatement()
                    } else {
                        currentTogglePaid(!targetInst.isPaid)
                    }
                    false
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    if (!currentItem.installment.isPaid) {
                        if (currentHapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        currentSnooze()
                    }
                    false
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        },
    )

    val rightLabel = when {
        isPendingStatement -> "Ekstre Gir"
        inst.isPaid -> "Geri Al"
        else -> "Ödendi"
    }
    val rightIcon = when {
        isPendingStatement -> Icons.Filled.Edit
        inst.isPaid -> Icons.AutoMirrored.Filled.Undo
        else -> Icons.Filled.CheckCircle
    }

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier
            .fillMaxWidth()
            .testTag("swipeable_installment_${inst.id}"),
        enableDismissFromStartToEnd = true,
        enableDismissFromEndToStart = !inst.isPaid,
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val isStartToEnd = direction == SwipeToDismissBoxValue.StartToEnd
            val isEndToStart = direction == SwipeToDismissBoxValue.EndToStart
            val targetAlpha = if (isStartToEnd || isEndToStart) 1f else 0f
            val bgAlpha by animateFloatAsState(
                targetValue = targetAlpha,
                label = "swipeBgAlpha",
            )
            val iconScale by animateFloatAsState(
                targetValue = if (isStartToEnd || isEndToStart) 1f else 0.8f,
                label = "swipeIconScale",
            )
            val bgColor = when {
                isStartToEnd -> vade.paidContainer
                isEndToStart -> vade.dueSoonContainer
                else -> Color.Transparent
            }
            val fgColor = when {
                isStartToEnd -> vade.paid
                isEndToStart -> vade.dueSoon
                else -> Color.Transparent
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = bgAlpha }
                    .clip(MaterialTheme.shapes.medium)
                    .background(bgColor)
                    .padding(horizontal = 18.dp),
                contentAlignment = if (isEndToStart) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
                if (isStartToEnd) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.graphicsLayer {
                            scaleX = iconScale
                            scaleY = iconScale
                        },
                    ) {
                        Icon(
                            imageVector = rightIcon,
                            contentDescription = rightLabel,
                            tint = fgColor,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = rightLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = fgColor,
                            maxLines = 1,
                        )
                    }
                } else if (isEndToStart) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.graphicsLayer {
                            scaleX = iconScale
                            scaleY = iconScale
                        },
                    ) {
                        Text(
                            text = "+1 Gün Ertele",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = fgColor,
                            maxLines = 1,
                        )
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = "+1 Gün Ertele",
                            tint = fgColor,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        },
        content = {
            InstallmentRowCard(
                item = item,
                onTogglePaid = onTogglePaid,
                onClick = onClick,
                onEnterStatementAmount = onEnterStatementAmount,
            )
        },
    )
}

@Composable
fun DebtSummaryCard(
    debtWithInstallments: DebtWithInstallments,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val debt = debtWithInstallments.debt
    val vade = LocalVadeColors.current
    val catColor = debt.category.accentColor()
    val nextInst = debtWithInstallments.nextUnpaidInstallment
    val allPaid = nextInst == null && debtWithInstallments.installments.isNotEmpty()

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .vadePressScale(onClick = onClick)
            .testTag("debt_card_${debt.id}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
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
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(catColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = debt.category.icon(),
                        contentDescription = debt.category.titleTr,
                        tint = catColor,
                        modifier = Modifier.size(24.dp),
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = debt.title,
                        style = MaterialTheme.typography.titleMedium,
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
                            text = buildString {
                                append(debt.category.titleTr)
                                if (debt.institution.isNotBlank()) {
                                    append(" • ")
                                    append(debt.institution)
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    val onlyPendingRemaining = !allPaid &&
                        debtWithInstallments.remainingTotal <= 0.0 &&
                        debtWithInstallments.hasPendingStatements
                    if (onlyPendingRemaining) {
                        StatusPill(
                            text = "Ekstre Bekleniyor",
                            containerColor = vade.dueSoonContainer,
                            contentColor = vade.dueSoon,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${debtWithInstallments.pendingStatementCount} dönem bekliyor",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            text = maskedCurrency(debtWithInstallments.remainingTotal),
                            style = AmountTitleStyle,
                            color = if (allPaid) vade.paid else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = when {
                                allPaid -> "Tamamlandı"
                                debtWithInstallments.hasPendingStatements ->
                                    "+${debtWithInstallments.pendingStatementCount} ekstre bekliyor"
                                else -> "Kalan Borç"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (allPaid) vade.paid else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (!debt.isOpenEndedRecurring) {
                Spacer(modifier = Modifier.height(14.dp))

                LinearProgressIndicator(
                    progress = { debtWithInstallments.progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(CircleShape),
                    color = if (allPaid) vade.paid else catColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (debt.isOpenEndedRecurring) {
                        "Aylık Döngü · ${debtWithInstallments.paidCount} dönem ödendi"
                    } else {
                        "${debtWithInstallments.paidCount}/${debtWithInstallments.totalInstallmentCount} ödeme tamamlandı"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Text(
                    text = when {
                        nextInst != null -> "Sonraki: ${DateUtils.formatDateShort(nextInst.dueDateEpochDay)}"
                        debt.isOpenEndedRecurring -> "Yeni dönem eklenebilir"
                        else -> "Vade sonu: ${DateUtils.formatDateShort(debt.maturityDateEpochDay)}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (nextInst != null && DateUtils.daysUntil(nextInst.dueDateEpochDay) < 0) {
                        vade.overdue
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
            }

            val parsedTags = com.example.data.model.TagUtils.parseTags(debt.tags)
            if (debt.hasInterestRate || debt.hasPolicyRenewal || parsedTags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (debt.hasInterestRate) {
                        StatusPill(
                            text = "${com.example.data.InterestCalculator.formatPercent(debt.monthlyInterestRate)}/ay",
                            containerColor = vade.dueSoonContainer.copy(alpha = 0.75f),
                            contentColor = vade.dueSoon,
                            modifier = Modifier.testTag("debt_interest_pill_${debt.id}"),
                        )
                    }
                    if (debt.hasPolicyRenewal) {
                        PolicyRenewalMiniBadge(
                            debt = debt,
                            showUpcomingDate = true,
                        )
                    }
                    parsedTags.take(if (debt.hasPolicyRenewal || debt.hasInterestRate) 2 else 4).forEach { tag ->
                        StatusPill(
                            text = "#$tag",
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
fun MonthNavigatorBar(
    yearMonth: YearMonthKey,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onJumpToToday: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isCurrent = yearMonth == DateUtils.currentYearMonth()
    val motionPrefs = LocalMotionPrefs.current
    val haptic = LocalHapticFeedback.current
    val prevInteraction = remember { MutableInteractionSource() }
    val nextInteraction = remember { MutableInteractionSource() }
    val todayInteraction = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.medium,
                )
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = {
                    if (motionPrefs.hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onPrevious()
                },
                interactionSource = prevInteraction,
                modifier = Modifier
                    .vadeTapScale(prevInteraction, pressedScale = 0.88f)
                    .testTag("month_prev_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Önceki ay",
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = DateUtils.formatMonthYear(yearMonth),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (!isCurrent) {
                    TextButton(
                        onClick = {
                            if (motionPrefs.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onJumpToToday()
                        },
                        interactionSource = todayInteraction,
                        modifier = Modifier
                            .vadeTapScale(todayInteraction, pressedScale = 0.93f)
                            .testTag("month_today_button"),
                    ) {
                        Text(
                            text = "Bu Ay",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }

            IconButton(
                onClick = {
                    if (motionPrefs.hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onNext()
                },
                interactionSource = nextInteraction,
                modifier = Modifier
                    .vadeTapScale(nextInteraction, pressedScale = 0.88f)
                    .testTag("month_next_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Sonraki ay",
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnterStatementAmountDialog(
    item: InstallmentWithDebt,
    onDismiss: () -> Unit,
    onSave: (amount: Double, dueDateEpochDay: Long, markPaid: Boolean) -> Unit,
) {
    val inst = item.installment
    var amountText by remember(inst.id) {
        mutableStateOf(
            if (inst.isAmountPending || inst.amount <= 0.0) {
                ""
            } else if (inst.amount == inst.amount.toLong().toDouble()) {
                inst.amount.toLong().toString()
            } else {
                inst.amount.toString()
            }
        )
    }
    var dueDateEpochDay by remember(inst.id) { mutableLongStateOf(inst.dueDateEpochDay) }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Ekstre Tutarı Gir")
                Text(
                    text = "${item.debt.title} · ${DateUtils.formatDateShort(dueDateEpochDay)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        errorText = null
                    },
                    label = { Text("Kesilen Ekstre Tutarı (₺) *") },
                    placeholder = { Text("Örn: 12450") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    isError = errorText != null,
                    supportingText = errorText?.let { msg -> { Text(msg) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("statement_amount_input"),
                )

                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("statement_date_btn"),
                ) {
                    Icon(Icons.Filled.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Son Ödeme: ${DateUtils.formatDateShort(dueDateEpochDay)}")
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val parsed = DateUtils.parseTurkishDouble(amountText)
                            if (parsed == null || parsed <= 0.0) {
                                errorText = "Lütfen geçerli bir ekstre tutarı girin."
                            } else {
                                onSave(parsed, dueDateEpochDay, true)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("statement_save_and_pay_btn"),
                    ) {
                        Text("Kaydet ve Ödendi İşaretle")
                    }

                    OutlinedButton(
                        onClick = {
                            val parsed = DateUtils.parseTurkishDouble(amountText)
                            if (parsed == null || parsed <= 0.0) {
                                errorText = "Lütfen geçerli bir ekstre tutarı girin."
                            } else {
                                onSave(parsed, dueDateEpochDay, false)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("statement_save_only_btn"),
                    ) {
                        Text("Sadece Tutarı Kaydet")
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal")
            }
        },
    )

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateUtils.epochDayToUtcMillis(dueDateEpochDay),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            dueDateEpochDay = DateUtils.millisUtcToEpochDay(millis)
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

