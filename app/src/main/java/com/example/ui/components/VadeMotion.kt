package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.ui.theme.LocalVadeColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Immutable
data class VadeMotionPrefs(
    val animationsEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
)

val LocalMotionPrefs = compositionLocalOf { VadeMotionPrefs() }

/**
 * Adds a bouncy GPU-only press scale animation and optional tactile haptic feedback
 * to any clickable card/row/pill without mutating layout bounds.
 */
fun Modifier.vadePressScale(
    pressedScale: Float = 0.965f,
    enableHaptic: Boolean = true,
    onClick: () -> Unit,
): Modifier = composed {
    val prefs = LocalMotionPrefs.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && prefs.animationsEnabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "vadePressScale",
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = LocalIndication.current,
            onClick = {
                if (prefs.hapticsEnabled && enableHaptic) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            },
        )
}

/**
 * Attaches a bouncy GPU-only press scale animation to any Material control
 * (Button, FilterChip, IconButton, NavigationBarItem) that owns its own [InteractionSource].
 */
fun Modifier.vadeTapScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.95f,
): Modifier = composed {
    val prefs = LocalMotionPrefs.current
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && prefs.animationsEnabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "vadeTapScale",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Subtle 60 FPS GPU-only entrance fade + vertical glide.
 * Stagger delay is capped at index 6 (168 ms) and skipped immediately when animations are disabled.
 */
fun Modifier.vadeEntrance(index: Int = 0): Modifier = composed {
    val prefs = LocalMotionPrefs.current
    val progress = remember { Animatable(if (prefs.animationsEnabled) 0f else 1f) }
    val slideOffsetPx = with(LocalDensity.current) { 14.dp.toPx() }

    LaunchedEffect(prefs.animationsEnabled) {
        if (!prefs.animationsEnabled) {
            progress.snapTo(1f)
        } else if (progress.value < 1f) {
            val staggerMs = (index.coerceIn(0, 6) * 28).toLong()
            if (staggerMs > 0L) delay(staggerMs)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
            )
        }
    }

    this.graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * slideOffsetPx
    }
}

/**
 * Smoothly interpolates monetary values with full [Double] precision (no Float rounding above 16M TRY),
 * pops subtly on live changes with a brief coral (increase) or emerald (decrease) pulse tint,
 * and strictly honors [LocalDisplayFormat] privacy masking and decimal settings.
 */
@Composable
fun AnimatedCurrencyText(
    amount: Double,
    style: TextStyle,
    color: Color = Color.Unspecified,
    showDecimals: Boolean? = null,
    highlightChanges: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val fmt = LocalDisplayFormat.current
    val privacy = fmt.privacyMode || LocalPrivacyMode.current
    val prefs = LocalMotionPrefs.current
    val vade = LocalVadeColors.current
    val resolvedBaseColor = if (color != Color.Unspecified) color else LocalContentColor.current

    var previousTarget by remember { mutableDoubleStateOf(amount) }
    var displayedAmount by remember { mutableDoubleStateOf(amount) }
    val valueProgress = remember { Animatable(1f) }
    val pulseScale = remember { Animatable(1f) }
    val tintAlpha = remember { Animatable(0f) }
    var pulseTint by remember { mutableStateOf(Color.Unspecified) }

    LaunchedEffect(amount, prefs.animationsEnabled, privacy, highlightChanges) {
        if (privacy || !prefs.animationsEnabled) {
            previousTarget = amount
            displayedAmount = amount
            valueProgress.snapTo(1f)
            pulseScale.snapTo(1f)
            tintAlpha.snapTo(0f)
            return@LaunchedEffect
        }

        val delta = amount - previousTarget
        if (abs(delta) > 0.005) {
            val startValue = displayedAmount
            previousTarget = amount

            if (highlightChanges) {
                pulseTint = if (delta > 0.0) vade.overdue else vade.paid
                launch {
                    pulseScale.snapTo(1f)
                    pulseScale.animateTo(
                        targetValue = 1.045f,
                        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
                    )
                    pulseScale.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    )
                }
                launch {
                    tintAlpha.snapTo(0.85f)
                    tintAlpha.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 760, easing = FastOutSlowInEasing),
                    )
                }
            }

            valueProgress.snapTo(0f)
            valueProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
            ) {
                displayedAmount = startValue + (amount - startValue) * value.toDouble()
            }
            displayedAmount = amount
        } else {
            displayedAmount = amount
        }
    }

    val effectiveShowDecimals = (showDecimals ?: true) && fmt.showDecimals
    val formattedText = if (privacy) {
        DisplayFormatters.formatMaskedValue(fmt.privacyMaskStyle, "₺")
    } else {
        DateUtils.formatCurrency(displayedAmount, showDecimals = effectiveShowDecimals)
    }

    val effectiveColor = if (!privacy && pulseTint != Color.Unspecified && tintAlpha.value > 0.01f) {
        lerp(resolvedBaseColor, pulseTint, tintAlpha.value.coerceIn(0f, 1f))
    } else {
        resolvedBaseColor
    }

    Text(
        text = formattedText,
        style = style,
        color = effectiveColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.graphicsLayer {
            val s = pulseScale.value
            scaleX = s
            scaleY = s
        },
    )
}

sealed interface FinancialFeedbackEvent {
    val id: Long

    data class DebtCreated(
        val title: String,
        val amountTry: Double,
        override val id: Long = System.nanoTime(),
    ) : FinancialFeedbackEvent

    data class DebtIncreased(
        val title: String,
        val deltaTry: Double,
        override val id: Long = System.nanoTime(),
    ) : FinancialFeedbackEvent

    data class PaymentMade(
        val title: String,
        val amountTry: Double,
        override val id: Long = System.nanoTime(),
    ) : FinancialFeedbackEvent

    data class DebtPaidOff(
        val debtTitle: String,
        val allDebtsCleared: Boolean = false,
        override val id: Long = System.nanoTime(),
    ) : FinancialFeedbackEvent
}

private data class ConfettiParticle(
    val startXFraction: Float,
    val startYOffsetDp: Float,
    val velocityX: Float,
    val velocityY: Float,
    val sizeDp: Float,
    val aspect: Float,
    val color: Color,
    val wobblePhase: Float,
    val wobbleFreq: Float,
    val wobbleAmpDp: Float,
    val baseRotation: Float,
    val rotationSpeed: Float,
    val isCircle: Boolean,
)

private data class SparkleParticle(
    val angleRad: Float,
    val distanceDp: Float,
    val radiusDp: Float,
    val color: Color,
)

/**
 * Non-blocking top-level celebration & financial delta feedback overlay.
 * Never intercepts pointer/touch events so the user can keep navigating immediately.
 */
@Composable
fun FinancialFeedbackOverlay(
    event: FinancialFeedbackEvent?,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (event == null) return

    val prefs = LocalMotionPrefs.current
    val fmt = LocalDisplayFormat.current
    val privacy = fmt.privacyMode || LocalPrivacyMode.current
    val haptic = LocalHapticFeedback.current
    val vade = LocalVadeColors.current
    val progress = remember(event.id) { Animatable(0f) }
    var bannerVisible by remember(event.id) { mutableStateOf(false) }

    val durationMs = when (event) {
        is FinancialFeedbackEvent.DebtPaidOff -> 2400
        is FinancialFeedbackEvent.DebtCreated,
        is FinancialFeedbackEvent.DebtIncreased -> 1600
        is FinancialFeedbackEvent.PaymentMade -> 1400
    }

    val confettiParticles = remember(event.id) {
        if (event is FinancialFeedbackEvent.DebtPaidOff) {
            val palette = listOf(
                Color(0xFF10B981), // Emerald
                Color(0xFFF59E0B), // Gold
                Color(0xFF34D399), // Mint
                Color(0xFF38BDF8), // Sky
                Color(0xFFFBBF24), // Amber
                Color(0xFFF472B6), // Rose
                Color(0xFFA78BFA), // Violet
                Color(0xFFFFFFFF), // Spark white
            )
            val rng = Random(event.id)
            List(64) {
                val fromLeft = it % 2 == 0
                val startX = 0.08f + rng.nextFloat() * 0.84f
                val spreadX = (rng.nextFloat() - 0.5f) * 260f + if (fromLeft) 30f else -30f
                ConfettiParticle(
                    startXFraction = startX,
                    startYOffsetDp = -12f - rng.nextFloat() * 80f,
                    velocityX = spreadX,
                    velocityY = 160f + rng.nextFloat() * 340f,
                    sizeDp = 5f + rng.nextFloat() * 6f,
                    aspect = 0.55f + rng.nextFloat() * 0.8f,
                    color = palette[rng.nextInt(palette.size)],
                    wobblePhase = rng.nextFloat() * (2f * PI.toFloat()),
                    wobbleFreq = 3.5f + rng.nextFloat() * 4.5f,
                    wobbleAmpDp = 12f + rng.nextFloat() * 24f,
                    baseRotation = rng.nextFloat() * 360f,
                    rotationSpeed = (if (rng.nextBoolean()) 1f else -1f) * (180f + rng.nextFloat() * 420f),
                    isCircle = rng.nextFloat() < 0.28f,
                )
            }
        } else {
            emptyList()
        }
    }

    val sparkles = remember(event.id) {
        if (event is FinancialFeedbackEvent.PaymentMade) {
            val palette = listOf(Color(0xFF10B981), Color(0xFF34D399), Color(0xFFFBBF24), Color(0xFF6EE7B7))
            val rng = Random(event.id)
            List(16) { idx ->
                val baseAngle = (idx.toFloat() / 16f) * 2f * PI.toFloat()
                val jitter = (rng.nextFloat() - 0.5f) * 0.22f
                SparkleParticle(
                    angleRad = baseAngle + jitter,
                    distanceDp = 58f + rng.nextFloat() * 46f,
                    radiusDp = 3f + rng.nextFloat() * 3.5f,
                    color = palette[idx % palette.size],
                )
            }
        } else {
            emptyList()
        }
    }

    LaunchedEffect(event.id, prefs.animationsEnabled) {
        if (prefs.hapticsEnabled) {
            when (event) {
                is FinancialFeedbackEvent.DebtPaidOff -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    launch {
                        delay(150L)
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
                is FinancialFeedbackEvent.PaymentMade -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                is FinancialFeedbackEvent.DebtCreated,
                is FinancialFeedbackEvent.DebtIncreased -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            }
        }

        bannerVisible = true
        if (!prefs.animationsEnabled) {
            progress.snapTo(1f)
            delay(1500L)
            bannerVisible = false
            onFinished()
            return@LaunchedEffect
        }

        progress.snapTo(0f)
        launch {
            delay((durationMs - 340).coerceAtLeast(400).toLong())
            bannerVisible = false
        }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = LinearEasing),
        )
        onFinished()
    }

    val formatDelta = { rawTry: Double ->
        if (privacy) {
            DisplayFormatters.formatMaskedValue(fmt.privacyMaskStyle, "₺")
        } else {
            DateUtils.formatCurrency(abs(rawTry), showDecimals = false)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
    ) {
        // Particle / shockwave Canvas layer (skipped when animations are disabled)
        if (prefs.animationsEnabled) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val t = progress.value
                val dp = 1.dp.toPx()
                when (event) {
                    is FinancialFeedbackEvent.DebtPaidOff -> {
                        val elapsedSec = t * (durationMs / 1000f)
                        val gravity = 520f * dp
                        val alpha = when {
                            t < 0.08f -> (t / 0.08f)
                            t > 0.72f -> (1f - (t - 0.72f) / 0.28f).coerceIn(0f, 1f)
                            else -> 1f
                        }
                        confettiParticles.forEach { p ->
                            val startX = size.width * p.startXFraction
                            val startY = size.height * 0.14f + p.startYOffsetDp * dp
                            val wobble = sin(p.wobblePhase + elapsedSec * p.wobbleFreq) * p.wobbleAmpDp * dp
                            val x = startX + p.velocityX * dp * elapsedSec * 0.38f + wobble
                            val y = startY + p.velocityY * dp * elapsedSec * 0.65f + 0.5f * gravity * elapsedSec * elapsedSec * 0.32f
                            val w = p.sizeDp * dp
                            val h = w * p.aspect
                            val angle = p.baseRotation + p.rotationSpeed * elapsedSec
                            if (y > -60f && y < size.height + 60f) {
                                rotate(degrees = angle, pivot = Offset(x, y)) {
                                    if (p.isCircle) {
                                        drawCircle(
                                            color = p.color.copy(alpha = alpha),
                                            radius = w * 0.45f,
                                            center = Offset(x, y),
                                        )
                                    } else {
                                        drawRoundRect(
                                            color = p.color.copy(alpha = alpha),
                                            topLeft = Offset(x - w / 2f, y - h / 2f),
                                            size = Size(w, h),
                                            cornerRadius = CornerRadius(2f * dp, 2f * dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    is FinancialFeedbackEvent.DebtCreated,
                    is FinancialFeedbackEvent.DebtIncreased -> {
                        val center = Offset(size.width * 0.5f, size.height * 0.20f)
                        val wave = FastOutSlowInEasing.transform((t / 0.72f).coerceIn(0f, 1f))
                        val ringColor = if (event is FinancialFeedbackEvent.DebtCreated) vade.overdue else vade.dueSoon
                        val ringAlpha = (1f - wave).coerceIn(0f, 1f) * 0.42f
                        if (ringAlpha > 0.01f) {
                            drawCircle(
                                color = ringColor.copy(alpha = ringAlpha),
                                radius = (22f + wave * 128f) * dp,
                                center = center,
                                style = Stroke(width = (3.5f - wave * 2.5f).coerceAtLeast(1f) * dp),
                            )
                            val wave2 = FastOutSlowInEasing.transform(((t - 0.12f) / 0.72f).coerceIn(0f, 1f))
                            if (wave2 > 0f) {
                                drawCircle(
                                    color = ringColor.copy(alpha = (1f - wave2).coerceIn(0f, 1f) * 0.25f),
                                    radius = (18f + wave2 * 96f) * dp,
                                    center = center,
                                    style = Stroke(width = 1.5f * dp),
                                )
                            }
                        }
                    }

                    is FinancialFeedbackEvent.PaymentMade -> {
                        val center = Offset(size.width * 0.5f, size.height * 0.20f)
                        val burst = FastOutSlowInEasing.transform((t / 0.65f).coerceIn(0f, 1f))
                        val alpha = (1f - (t / 0.85f)).coerceIn(0f, 1f)
                        if (alpha > 0.01f) {
                            sparkles.forEach { sp ->
                                val dist = (14f + sp.distanceDp * burst) * dp
                                val sx = center.x + cos(sp.angleRad) * dist
                                val sy = center.y + sin(sp.angleRad) * dist
                                val r = sp.radiusDp * dp * (1f - burst * 0.45f)
                                drawCircle(
                                    color = sp.color.copy(alpha = alpha),
                                    radius = r.coerceAtLeast(1f),
                                    center = Offset(sx, sy),
                                )
                                drawLine(
                                    color = sp.color.copy(alpha = alpha * 0.55f),
                                    start = Offset(
                                        center.x + cos(sp.angleRad) * (dist * 0.72f),
                                        center.y + sin(sp.angleRad) * (dist * 0.72f),
                                    ),
                                    end = Offset(sx, sy),
                                    strokeWidth = 1.8f * dp,
                                    cap = StrokeCap.Round,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Animated floating banner / pill (positioned cleanly near the top safe zone)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 64.dp, start = 20.dp, end = 20.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            AnimatedVisibility(
                visible = bannerVisible,
                enter = if (prefs.animationsEnabled) {
                    fadeIn(tween(220)) +
                        slideInVertically(
                            initialOffsetY = { if (event is FinancialFeedbackEvent.DebtPaidOff) -it else it / 2 },
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                        ) +
                        scaleIn(initialScale = 0.86f, animationSpec = spring(Spring.DampingRatioMediumBouncy))
                } else {
                    EnterTransition.None
                },
                exit = if (prefs.animationsEnabled) {
                    fadeOut(tween(260, easing = FastOutLinearInEasing)) +
                        slideOutVertically(targetOffsetY = { -it / 2 }, animationSpec = tween(260)) +
                        scaleOut(targetScale = 0.92f, animationSpec = tween(260))
                } else {
                    ExitTransition.None
                },
            ) {
                when (event) {
                    is FinancialFeedbackEvent.DebtPaidOff -> {
                        val bannerBrush = Brush.linearGradient(
                            colors = listOf(Color(0xFF065F46), Color(0xFF047857), Color(0xFFB45309)),
                        )
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = Color.Transparent,
                            shadowElevation = 10.dp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(22.dp))
                                .background(bannerBrush)
                                .border(
                                    width = 1.5.dp,
                                    color = Color(0xFFFCD34D).copy(alpha = 0.72f),
                                    shape = RoundedCornerShape(22.dp),
                                ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFFCD34D).copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Celebration,
                                        contentDescription = null,
                                        tint = Color(0xFFFDE68A),
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                Column {
                                    Text(
                                        text = if (event.allDebtsCleared) {
                                            "Borçsuz Özgürlük!"
                                        } else {
                                            "Tebrikler! ${event.debtTitle} Tamamlandı!"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (event.allDebtsCleared) {
                                            "Tüm aktif borçlarınız başarıyla kapandı."
                                        } else {
                                            "Plan başarıyla arşivlendi."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFD1FAE5),
                                    )
                                }
                            }
                        }
                    }

                    is FinancialFeedbackEvent.PaymentMade -> {
                        val deltaLabel = if (privacy) {
                            "${formatDelta(event.amountTry)} Ödendi!"
                        } else {
                            "−${formatDelta(event.amountTry)} Ödendi!"
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF065F46),
                            shadowElevation = 8.dp,
                            modifier = Modifier.border(
                                width = 1.dp,
                                color = Color(0xFF34D399).copy(alpha = 0.7f),
                                shape = CircleShape,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = Color(0xFF6EE7B7),
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = deltaLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    is FinancialFeedbackEvent.DebtCreated -> {
                        val deltaLabel = if (privacy) {
                            "${formatDelta(event.amountTry)} • Yeni Borç"
                        } else {
                            "+${formatDelta(event.amountTry)} • Yeni Borç"
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF7F1D1D),
                            shadowElevation = 8.dp,
                            modifier = Modifier.border(
                                width = 1.dp,
                                color = Color(0xFFFCA5A5).copy(alpha = 0.65f),
                                shape = CircleShape,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AddCircle,
                                    contentDescription = null,
                                    tint = Color(0xFFFECACA),
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = deltaLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    is FinancialFeedbackEvent.DebtIncreased -> {
                        val deltaLabel = if (privacy) {
                            "${formatDelta(event.deltaTry)} Artış"
                        } else {
                            "+${formatDelta(event.deltaTry)} Artış"
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF78350F),
                            shadowElevation = 8.dp,
                            modifier = Modifier.border(
                                width = 1.dp,
                                color = Color(0xFFFCD34D).copy(alpha = 0.65f),
                                shape = CircleShape,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.TrendingUp,
                                    contentDescription = null,
                                    tint = Color(0xFFFDE68A),
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = deltaLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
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
}

/**
 * Directional horizontal slide + fade + subtle scale transition for bottom-nav tabs (~240ms).
 */
fun vadeTabTransition(
    targetIndex: Int,
    initialIndex: Int,
    animationsEnabled: Boolean = true,
): ContentTransform {
    if (!animationsEnabled) {
        return EnterTransition.None togetherWith ExitTransition.None
    }
    val forward = targetIndex >= initialIndex
    val enter = slideInHorizontally(
        initialOffsetX = { width -> if (forward) width / 8 else -width / 8 },
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
    ) + fadeIn(
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
    ) + scaleIn(
        initialScale = 0.98f,
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
    )
    val exit = slideOutHorizontally(
        targetOffsetX = { width -> if (forward) -width / 10 else width / 10 },
        animationSpec = tween(durationMillis = 190, easing = FastOutLinearInEasing),
    ) + fadeOut(
        animationSpec = tween(durationMillis = 160, easing = FastOutLinearInEasing),
    ) + scaleOut(
        targetScale = 0.98f,
        animationSpec = tween(durationMillis = 190, easing = FastOutLinearInEasing),
    )
    return enter togetherWith exit
}

/**
 * Smooth vertical slide + fade + subtle scale transition for modal/detail overlays (~260ms).
 */
fun vadeOverlayTransition(
    animationsEnabled: Boolean = true,
): ContentTransform {
    if (!animationsEnabled) {
        return EnterTransition.None togetherWith ExitTransition.None
    }
    val enter = slideInVertically(
        initialOffsetY = { height -> height / 14 },
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
    ) + fadeIn(
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
    ) + scaleIn(
        initialScale = 0.98f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
    )
    val exit = slideOutVertically(
        targetOffsetY = { height -> height / 18 },
        animationSpec = tween(durationMillis = 200, easing = FastOutLinearInEasing),
    ) + fadeOut(
        animationSpec = tween(durationMillis = 170, easing = FastOutLinearInEasing),
    )
    return enter togetherWith exit
}
