package com.example.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.example.ui.components.LocalMotionPrefs
import com.example.ui.components.vadeTapScale
import com.example.ui.theme.AmountTitleStyle
import com.example.ui.theme.LocalVadeColors

/**
 * Prevents accidental vertical scroll/fling overscroll inside modal bottom sheets from
 * dragging the sheet down and triggering the dismiss / unsaved-changes dialog.
 *
 * IMPORTANT: Always place this modifier BEFORE `.verticalScroll(...)` or on the
 * scrollable container itself so it intercepts residual scroll events before the
 * outer ModalBottomSheet AnchoredDraggable receives them.
 */
@Composable
fun Modifier.preventSheetScrollDismiss(): Modifier {
    val connection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset = if (available.y != 0f) Offset(0f, available.y) else Offset.Zero

            override suspend fun onPostFling(
                consumed: Velocity,
                available: Velocity,
            ): Velocity = Velocity(0f, available.y)
        }
    }
    return this.nestedScroll(connection)
}

/**
 * Consumes direct vertical drag gestures on non-scrollable chrome (e.g., bottom save bars)
 * so accidental thumb drags cannot yank the sheet downward.
 */
fun Modifier.blockSheetDragGesture(): Modifier =
    this.pointerInput(Unit) {
        detectVerticalDragGestures { change, _ ->
            change.consume()
        }
    }

/**
 * Deliberate replacement for Material 3 ModalBottomSheet's hair-trigger drag handle.
 * Requires dragging downward by at least [dismissThresholdDp] (default 140.dp) to close,
 * giving subtle visual resistance as the user pulls down.
 */
@Composable
fun SheetDeliberateDragHandle(
    onRequestDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dismissThresholdDp: Dp = 140.dp,
) {
    val currentOnDismiss by rememberUpdatedState(onRequestDismiss)
    val density = LocalDensity.current
    val thresholdPx = with(density) { dismissThresholdDp.toPx() }
    val haptic = LocalHapticFeedback.current
    val motionPrefs = LocalMotionPrefs.current
    var dragDistancePx by remember { mutableFloatStateOf(0f) }
    val dragProgress = (dragDistancePx / thresholdPx).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(thresholdPx) {
                var triggered = false
                detectVerticalDragGestures(
                    onDragStart = {
                        dragDistancePx = 0f
                        triggered = false
                    },
                    onDragCancel = {
                        dragDistancePx = 0f
                        triggered = false
                    },
                    onDragEnd = {
                        dragDistancePx = 0f
                        triggered = false
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        if (!triggered) {
                            dragDistancePx = (dragDistancePx + dragAmount).coerceAtLeast(0f)
                            if (dragDistancePx >= thresholdPx) {
                                triggered = true
                                dragDistancePx = 0f
                                if (motionPrefs.hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                currentOnDismiss()
                            }
                        }
                    },
                )
            }
            .testTag("sheet_deliberate_drag_handle"),
        contentAlignment = Alignment.Center,
    ) {
        val barWidth = 36.dp + (20.dp * dragProgress)
        val barColor = if (dragProgress > 0.1f) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f + (0.45f * dragProgress))
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.36f)
        }
        Box(
            modifier = Modifier
                .width(barWidth)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(barColor),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberGuardedModalSheetState(
    hasUnsavedChanges: Boolean,
    onRequestConfirmDiscard: () -> Unit,
): SheetState {
    val currentDirty by rememberUpdatedState(hasUnsavedChanges)
    val currentConfirm by rememberUpdatedState(onRequestConfirmDiscard)
    return rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { targetValue ->
            if (targetValue == SheetValue.Hidden && currentDirty) {
                currentConfirm()
                false
            } else {
                true
            }
        },
    )
}

@Composable
fun UnsavedChangesConfirmDialog(
    onStay: () -> Unit,
    onDiscard: () -> Unit,
) {
    val vade = LocalVadeColors.current
    AlertDialog(
        onDismissRequest = onStay,
        icon = {
            Icon(
                imageVector = Icons.Filled.WarningAmber,
                contentDescription = null,
                tint = vade.dueSoon,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Text(
                text = "Çıkmak istediğinize emin misiniz?",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Text(
                text = "Girdiğiniz bilgiler henüz kaydedilmedi. Kapatırsanız yazdıklarınız kaybolacak.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            Button(
                onClick = onDiscard,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                modifier = Modifier.testTag("unsaved_dialog_confirm_exit_btn"),
            ) {
                Text("Evet, Çık")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onStay,
                modifier = Modifier.testTag("unsaved_dialog_stay_btn"),
            ) {
                Text("Hayır, Kal")
            }
        },
    )
}

@Composable
fun SheetLiveHeroHeader(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    liveMetricLabel: String,
    liveMetricValue: String,
    liveSecondaryTag: String? = null,
    closeTestTag: String,
    onRequestClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val headerBrush = Brush.linearGradient(
        colors = listOf(
            accentColor.copy(alpha = 0.16f),
            accentColor.copy(alpha = 0.06f),
        )
    )

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(headerBrush)
                .border(
                    width = 1.dp,
                    color = accentColor.copy(alpha = 0.28f),
                    shape = RoundedCornerShape(22.dp),
                )
                .padding(start = 16.dp, end = 6.dp, top = 14.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accentColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(24.dp),
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                val closeInteraction = remember { MutableInteractionSource() }
                val motionPrefs = LocalMotionPrefs.current
                val haptic = LocalHapticFeedback.current
                IconButton(
                    onClick = {
                        if (motionPrefs.hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onRequestClose()
                    },
                    interactionSource = closeInteraction,
                    modifier = Modifier
                        .vadeTapScale(closeInteraction, pressedScale = 0.88f)
                        .testTag(closeTestTag),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Kapat",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Live Summary Metric Strip
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 10.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = accentColor.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(14.dp),
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = liveMetricLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = liveMetricValue,
                            style = AmountTitleStyle,
                            fontWeight = FontWeight.Bold,
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (!liveSecondaryTag.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = accentColor.copy(alpha = 0.13f),
                        ) {
                            Text(
                                text = liveSecondaryTag,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = accentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FormSectionCard(
    title: String,
    icon: ImageVector,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f),
                    shape = RoundedCornerShape(20.dp),
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(17.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            content()
        }
    }
}

@Composable
fun SheetBottomSaveBar(
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
    primaryTestTag: String,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    onDeleteClick: (() -> Unit)? = null,
    deleteLabel: String = "Sil",
    deleteTestTag: String? = null,
) {
    val motionPrefs = LocalMotionPrefs.current
    val haptic = LocalHapticFeedback.current
    val primaryInteraction = remember { MutableInteractionSource() }
    val deleteInteraction = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .blockSheetDragGesture()
            .background(MaterialTheme.colorScheme.surface)
            .navigationBarsPadding()
            .imePadding(),
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onDeleteClick != null) {
                OutlinedButton(
                    onClick = {
                        if (motionPrefs.hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onDeleteClick()
                    },
                    interactionSource = deleteInteraction,
                    modifier = Modifier
                        .height(52.dp)
                        .vadeTapScale(deleteInteraction, pressedScale = 0.94f)
                        .then(if (deleteTestTag != null) Modifier.testTag(deleteTestTag) else Modifier),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = deleteLabel,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(deleteLabel, style = MaterialTheme.typography.labelLarge)
                }
            }

            Button(
                onClick = {
                    if (motionPrefs.hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onPrimaryClick()
                },
                interactionSource = primaryInteraction,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .vadeTapScale(primaryInteraction, pressedScale = 0.96f)
                    .testTag(primaryTestTag),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                ),
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = primaryLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
