package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.SwipeRight
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AccentPalette
import com.example.data.model.AppThemeMode
import com.example.ui.components.LocalMotionPrefs
import com.example.ui.components.vadeEntrance
import com.example.ui.components.vadePressScale
import com.example.ui.components.vadeTabTransition
import com.example.ui.components.vadeTapScale
import com.example.ui.theme.LocalVadeColors
import java.util.Locale

private const val ONBOARDING_PAGE_COUNT = 3

@Composable
fun OnboardingOverlay(
    selectedThemeMode: AppThemeMode,
    selectedPalette: AccentPalette,
    selectedPayday: Int?,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onSelectPalette: (AccentPalette) -> Unit,
    onSelectPayday: (Int) -> Unit,
    onStartClean: () -> Unit,
    onStartWithDemo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motionPrefs = LocalMotionPrefs.current
    val haptic = LocalHapticFeedback.current
    var currentPage by rememberSaveable { mutableIntStateOf(0) }

    BackHandler(enabled = currentPage > 0) {
        currentPage = (currentPage - 1).coerceAtLeast(0)
    }

    val skipInteraction = remember { MutableInteractionSource() }
    val backInteraction = remember { MutableInteractionSource() }
    val nextInteraction = remember { MutableInteractionSource() }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("onboarding_overlay"),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccountBalanceWallet,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Text(
                        text = "VadePlan",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }

                if (currentPage < ONBOARDING_PAGE_COUNT - 1) {
                    TextButton(
                        onClick = {
                            if (motionPrefs.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            currentPage = ONBOARDING_PAGE_COUNT - 1
                        },
                        interactionSource = skipInteraction,
                        modifier = Modifier
                            .vadeTapScale(skipInteraction)
                            .testTag("onboarding_skip_btn"),
                    ) {
                        Text("Atla")
                    }
                } else {
                    Spacer(modifier = Modifier.height(40.dp))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Animated pages
            AnimatedContent(
                targetState = currentPage,
                transitionSpec = {
                    vadeTabTransition(
                        targetIndex = targetState,
                        initialIndex = initialState,
                        animationsEnabled = motionPrefs.animationsEnabled,
                    )
                },
                label = "onboardingPage",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { page ->
                when (page) {
                    0 -> OnboardingHeroPage()
                    1 -> OnboardingCockpitPage()
                    else -> OnboardingPersonalizePage(
                        selectedThemeMode = selectedThemeMode,
                        selectedPalette = selectedPalette,
                        selectedPayday = selectedPayday,
                        onSelectThemeMode = onSelectThemeMode,
                        onSelectPalette = onSelectPalette,
                        onSelectPayday = onSelectPayday,
                        onStartClean = onStartClean,
                        onStartWithDemo = onStartWithDemo,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Footer: dots + navigation buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(ONBOARDING_PAGE_COUNT) { idx ->
                        val active = idx == currentPage
                        val pillWidth by animateDpAsState(
                            targetValue = if (active) 28.dp else 8.dp,
                            animationSpec = if (motionPrefs.animationsEnabled) {
                                tween(durationMillis = 240)
                            } else {
                                tween(durationMillis = 0)
                            },
                            label = "onboardingDot_$idx",
                        )
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(pillWidth)
                                .clip(CircleShape)
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                ),
                        )
                    }
                }

                if (currentPage < ONBOARDING_PAGE_COUNT - 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (currentPage > 0) {
                            OutlinedButton(
                                onClick = {
                                    if (motionPrefs.hapticsEnabled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    currentPage--
                                },
                                interactionSource = backInteraction,
                                modifier = Modifier
                                    .vadeTapScale(backInteraction)
                                    .testTag("onboarding_back_btn"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Geri",
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Geri")
                            }
                        }
                        Button(
                            onClick = {
                                if (motionPrefs.hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                currentPage++
                            },
                            interactionSource = nextInteraction,
                            modifier = Modifier
                                .vadeTapScale(nextInteraction)
                                .testTag("onboarding_next_btn"),
                        ) {
                            Text("İleri")
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            if (motionPrefs.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            currentPage--
                        },
                        interactionSource = backInteraction,
                        modifier = Modifier
                            .vadeTapScale(backInteraction)
                            .testTag("onboarding_back_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Geri",
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Geri")
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingHeroPage() {
    val vade = LocalVadeColors.current
    val heroBrush = Brush.linearGradient(colors = listOf(vade.heroStart, vade.heroEnd))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(heroBrush)
                .padding(24.dp)
                .vadeEntrance(0),
        ) {
            // Subtle decorative geometric glows
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .align(Alignment.TopEnd)
                    .offset(x = 34.dp, y = (-34).dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f)),
            )
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .align(Alignment.BottomEnd)
                    .offset(x = 12.dp, y = 24.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.06f)),
            )

            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountBalanceWallet,
                        contentDescription = null,
                        tint = vade.heroText,
                        modifier = Modifier.size(28.dp),
                    )
                }

                Text(
                    text = "Borçlarınızı Stres Değil, Stratejiye Dönüştürün",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = vade.heroText,
                )

                Text(
                    text = "Kredi, kart ekstresi, birikim ve ödemelerinizi tek merkezde netleştirin; faiz ve gecikme sürprizlerini önceden görün.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = vade.heroSubtext,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TrustPillarRow(
                icon = Icons.Filled.WifiOff,
                title = "%100 Çevrimdışı",
                subtitle = "Tüm finansal kayıtlarınız yalnızca cihazınızda tutulur, sunucuya gönderilmez.",
                index = 1,
            )
            TrustPillarRow(
                icon = Icons.Filled.Lock,
                title = "Banka Şifresi İstemez",
                subtitle = "Açık bankacılık bağlantısı veya parola yok — kontrol tamamen sizde.",
                index = 2,
            )
            TrustPillarRow(
                icon = Icons.Filled.VerifiedUser,
                title = "Reklamsız & Ücretsiz",
                subtitle = "Sıfır reklam, sıfır takipçi, sade ve hızlı kişisel finans deneyimi.",
                index = 3,
            )
        }
    }
}

@Composable
private fun TrustPillarRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    index: Int,
) {
    val vade = LocalVadeColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .vadeEntrance(index)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(18.dp),
            )
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(vade.paidContainer.copy(alpha = 0.7f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = vade.paid,
                modifier = Modifier.size(21.dp),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private data class CockpitFeature(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
)

@Composable
private fun OnboardingCockpitPage() {
    val features = remember {
        listOf(
            CockpitFeature(
                icon = Icons.Filled.Calculate,
                title = "Akıllı Faiz & Taksit Çözücü",
                subtitle = "Anapara, vade ve taksit planını anında hesapla",
            ),
            CockpitFeature(
                icon = Icons.Filled.SwipeRight,
                title = "Kaydırarak Öde",
                subtitle = "Sağa kaydır öde, sola kaydır +1 gün ertele",
            ),
            CockpitFeature(
                icon = Icons.AutoMirrored.Filled.TrendingUp,
                title = "BIST / Altın / Hisse",
                subtitle = "Canlı kur ve portföy net servet takibi",
            ),
            CockpitFeature(
                icon = Icons.Filled.Science,
                title = "Finansal Laboratuvar",
                subtitle = "Refinansman, asgari tuzak ve erken kapama",
            ),
            CockpitFeature(
                icon = Icons.Filled.EnhancedEncryption,
                title = "AES-256 Şifreli Kasa",
                subtitle = "IBAN ve kart bilgilerini biyometrikle koru",
            ),
            CockpitFeature(
                icon = Icons.Filled.AutoAwesome,
                title = "Gemini AI Danışman",
                subtitle = "Kendi anahtarınla kişiselleştirilmiş analiz",
            ),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Tek Uygulamada 360° Finansal Kokpit",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "Türkiye bankacılık dinamiklerine özel geliştirilmiş akıllı araçlar.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            features.chunked(2).forEachIndexed { rowIdx, rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rowItems.forEachIndexed { colIdx, item ->
                        CockpitFeatureCard(
                            feature = item,
                            index = rowIdx * 2 + colIdx,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CockpitFeatureCard(
    feature: CockpitFeature,
    index: Int,
    modifier: Modifier = Modifier,
) {
    val accent = when (index % 3) {
        0 -> MaterialTheme.colorScheme.primary
        1 -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.tertiary
    }
    Column(
        modifier = modifier
            .vadeEntrance(index)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(18.dp),
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = feature.icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(21.dp),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = feature.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = feature.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingPersonalizePage(
    selectedThemeMode: AppThemeMode,
    selectedPalette: AccentPalette,
    selectedPayday: Int?,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onSelectPalette: (AccentPalette) -> Unit,
    onSelectPayday: (Int) -> Unit,
    onStartClean: () -> Unit,
    onStartWithDemo: () -> Unit,
) {
    val paydayOptions = remember { listOf(1, 5, 10, 15, 20, 25) }
    val demoBtnInteraction = remember { MutableInteractionSource() }
    val cleanBtnInteraction = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(modifier = Modifier.height(4.dp))

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "10 Saniyede Kişiselleştir & Başla",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "Seçimlerin anında uygulanır; istediğin zaman Ayarlar'dan değiştirebilirsin.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Maaş Günü
        PersonalizeSectionCard(title = "Maaş Günü (Opsiyonel)") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                paydayOptions.forEach { day ->
                    val chipInteraction = remember { MutableInteractionSource() }
                    val isSelected = selectedPayday == day
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectPayday(day) },
                        label = { Text("Her ayın $day'i") },
                        interactionSource = chipInteraction,
                        modifier = Modifier
                            .vadeTapScale(chipInteraction)
                            .testTag("onboarding_payday_$day"),
                    )
                }
            }
        }

        // Tema Modu
        PersonalizeSectionCard(title = "Tema Modu") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AppThemeMode.entries.forEach { mode ->
                    val chipInteraction = remember { MutableInteractionSource() }
                    FilterChip(
                        selected = selectedThemeMode == mode,
                        onClick = { onSelectThemeMode(mode) },
                        label = { Text(mode.labelTr) },
                        interactionSource = chipInteraction,
                        modifier = Modifier
                            .vadeTapScale(chipInteraction)
                            .testTag("onboarding_theme_${mode.name.lowercase(Locale.US)}"),
                    )
                }
            }
        }

        // Vurgu Paleti
        PersonalizeSectionCard(title = "Vurgu Paleti") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AccentPalette.entries.chunked(2).forEach { rowPalettes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowPalettes.forEach { palette ->
                            val isSelected = selectedPalette == palette
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    )
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                    .vadePressScale(onClick = { onSelectPalette(palette) })
                                    .padding(horizontal = 10.dp, vertical = 10.dp)
                                    .testTag("onboarding_palette_${palette.name.lowercase(Locale.US)}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                colors = listOf(
                                                    Color(palette.previewPrimaryHex),
                                                    Color(palette.previewSecondaryHex),
                                                ),
                                            ),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = palette.titleTr,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (rowPalettes.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onStartWithDemo,
                interactionSource = demoBtnInteraction,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .vadeTapScale(demoBtnInteraction)
                    .testTag("onboarding_start_demo_btn"),
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Örnek Portföy ile Keşfet (Demo)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }

            OutlinedButton(
                onClick = onStartClean,
                interactionSource = cleanBtnInteraction,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .vadeTapScale(cleanBtnInteraction)
                    .testTag("onboarding_start_clean_btn"),
            ) {
                Text(
                    text = "Temiz Başla",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun PersonalizeSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(18.dp),
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        content()
    }
}
