package com.example.ui.screens.settings

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AccentPalette
import com.example.data.model.AppIconStyle
import com.example.data.model.AppThemeMode
import com.example.data.model.FontScaleOption
import com.example.data.model.SecondaryReferenceCurrency
import com.example.data.model.UiDensity
import com.example.ui.AppIconManager
import com.example.ui.AppIconPreview
import com.example.ui.VadePlanUiState
import com.example.ui.components.SecondaryCurrencyTag
import com.example.ui.components.maskedCurrency
import com.example.ui.components.vadePressScale
import com.example.ui.components.vadeTapScale
import com.example.ui.theme.AmountTitleStyle
import com.example.ui.theme.LocalVadeColors
import com.example.ui.theme.LocalVadeSpacing
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsAppearanceSection(
    uiState: VadePlanUiState,
    callbacks: SettingsCallbacks,
) {
    val pers = uiState.personalization
    val vade = LocalVadeColors.current
    val spacing = LocalVadeSpacing.current
    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_appearance_section"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(spacing.sectionGap),
    ) {
        item(key = "appearance_live_preview") {
            val previewAmount = if (uiState.currentMonthRemaining > 0.0) {
                uiState.currentMonthRemaining
            } else {
                24_850.75
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.extraLarge)
                    .background(Brush.linearGradient(listOf(vade.heroStart, vade.heroEnd)))
                    .padding(spacing.cardPadding + 4.dp)
                    .testTag("appearance_live_preview_card"),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "CANLI ÖNİZLEME · ${pers.accentPalette.titleTr}",
                        style = MaterialTheme.typography.labelSmall,
                        color = vade.heroSubtext,
                    )
                    Text(
                        text = maskedCurrency(previewAmount),
                        style = AmountTitleStyle,
                        fontWeight = FontWeight.Bold,
                        color = vade.heroText,
                    )
                    SecondaryCurrencyTag(
                        amountTry = previewAmount,
                        fx = uiState.exchangeRateState,
                        textColor = vade.heroSubtext,
                    )
                    Text(
                        text = "Yoğunluk: ${pers.uiDensity.labelTr} · Yazı: ${pers.fontScale.labelTr} · ${if (pers.showDecimals) "Kuruşlu" else "Tam TL"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = vade.heroSubtext,
                    )
                }
            }
        }

        item(key = "app_icon_and_name_card") {
            val customBitmap = remember(pers.customAppIconPath) {
                AppIconManager.loadCustomIconBitmap(pers.customAppIconPath)?.asImageBitmap()
            }
            var appNameInput by rememberSaveable(pers.customAppName) {
                mutableStateOf(pers.customAppName)
            }
            val quickNames = remember {
                listOf("VadePlan", "Bütçem", "Hesaplarım", "Notlarım", "Kasa")
            }

            SettingsSectionCard(
                title = "Uygulama İkonu & Adı",
                subtitle = "Hazır tasarımlar veya galeriden kendi seçtiğiniz özel ikon ve ad ile uygulamayı tamamen kişiselleştirin.",
            ) {
                // Built-in icon styles + Custom Gallery slot
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    maxItemsInEachRow = 4,
                ) {
                    AppIconStyle.entries.forEach { style ->
                        val isSelected = pers.appIconStyle == style
                        val isGallery = style == AppIconStyle.CUSTOM_GALLERY
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .vadePressScale(pressedScale = 0.93f) {
                                    if (isGallery) {
                                        callbacks.onPickCustomAppIcon()
                                    } else {
                                        callbacks.onSelectAppIconStyle(style)
                                    }
                                }
                                .padding(4.dp)
                                .testTag("app_icon_option_${style.key.lowercase(Locale.US)}"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (isGallery && customBitmap == null) {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        } else {
                                            Color.Transparent
                                        }
                                    )
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isGallery) {
                                    if (customBitmap != null) {
                                        Image(
                                            bitmap = customBitmap,
                                            contentDescription = "Özel galeri ikonu",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.AddPhotoAlternate,
                                            contentDescription = "Galeriden ikon seç",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(26.dp),
                                        )
                                    }
                                } else {
                                    AppIconPreview(
                                        style = style,
                                        customBitmap = null,
                                        contentDescription = style.titleTr,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(3.dp)
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(12.dp),
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = when (style) {
                                    AppIconStyle.DEFAULT -> "Klasik"
                                    AppIconStyle.OBSIDIAN_GOLD -> "Obsidyen"
                                    AppIconStyle.EMERALD_VAULT -> "Zümrüt"
                                    AppIconStyle.BOSPHORUS_NAVY -> "Lacivert"
                                    AppIconStyle.STEALTH_CALC -> "Hesap"
                                    AppIconStyle.STEALTH_NOTES -> "Notlar"
                                    AppIconStyle.CUSTOM_GALLERY -> if (customBitmap != null) "Özel" else "Galeri +"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                if (customBitmap != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OutlinedButton(
                            onClick = callbacks.onPickCustomAppIcon,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddPhotoAlternate,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Görseli Değiştir", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = callbacks.onClearCustomAppIcon,
                            modifier = Modifier.testTag("clear_custom_icon_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Özel ikonu kaldır",
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Uygulama Adı (Aktif: ${pers.effectiveAppName})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = appNameInput,
                        onValueChange = { if (it.length <= 24) appNameInput = it },
                        label = { Text("Özel Uygulama Adı") },
                        placeholder = { Text("VadePlan") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("custom_app_name_input"),
                    )
                    val saveInteraction = remember { MutableInteractionSource() }
                    Button(
                        onClick = { callbacks.onUpdateCustomAppName(appNameInput.trim()) },
                        interactionSource = saveInteraction,
                        modifier = Modifier
                            .vadeTapScale(saveInteraction)
                            .testTag("custom_app_name_save_btn"),
                    ) {
                        Text("Kaydet")
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    quickNames.forEach { preset ->
                        FilterChip(
                            selected = pers.effectiveAppName == preset,
                            onClick = {
                                appNameInput = if (preset == "VadePlan") "" else preset
                                callbacks.onUpdateCustomAppName(if (preset == "VadePlan") "" else preset)
                            },
                            label = { Text(preset) },
                        )
                    }
                }

                val pinInteraction = remember { MutableInteractionSource() }
                OutlinedButton(
                    onClick = callbacks.onPinCustomAppShortcut,
                    interactionSource = pinInteraction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .vadeTapScale(pinInteraction)
                        .testTag("pin_custom_shortcut_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.PushPin,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Ana Ekrana Özel İkon & İsimle Kısayol Ekle",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Text(
                    text = "Hazır tasarımlar ve gizli kamuflaj ikonları ana ekran simgesini doğrudan değiştirir. Galeriden seçilen özel ikon ve özel ad uygulama içinde, Son Uygulamalar'da, widget'ta ve eklediğiniz ana ekran kısayolunda anında görünür.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item(key = "theme_mode_card") {
            SettingsSectionCard(
                title = "Tema Modu",
                subtitle = "AMOLED Saf Siyah modu OLED ekranlarda pil tasarrufu ve maksimum kontrast sağlar.",
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = uiState.extendedPreferences.themeMode == mode,
                            onClick = { callbacks.onSelectThemeMode(mode) },
                            label = { Text(mode.labelTr) },
                            modifier = Modifier.testTag("settings_theme_${mode.name.lowercase(Locale.US)}"),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Dinamik Renk (Material You)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (supportsDynamicColor) {
                                "Sistem duvar kağıdınızdan otomatik renk tonları üretir"
                            } else {
                                "Android 12 ve üzeri cihazlarda kullanılabilir"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = pers.useDynamicColor && supportsDynamicColor,
                        onCheckedChange = callbacks.onToggleDynamicColor,
                        enabled = supportsDynamicColor,
                        modifier = Modifier.testTag("settings_dynamic_color_switch"),
                    )
                }
            }
        }

        item(key = "accent_palette_card") {
            SettingsSectionCard(
                title = "Vurgu Renk Paleti",
                subtitle = if (pers.useDynamicColor && supportsDynamicColor) {
                    "Dinamik Renk açıkken sistem renkleri önceliklidir; kapatırsanız seçili palet uygulanır."
                } else {
                    "6 kurumsal finans paletinden istediğinizi anında uygulayın."
                },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AccentPalette.entries.forEach { palette ->
                        val selected = pers.accentPalette == palette
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .vadePressScale { callbacks.onSelectAccentPalette(palette) }
                                .testTag("settings_palette_${palette.name.lowercase(Locale.US)}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(Color(palette.previewPrimaryHex)),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(Color(palette.previewSecondaryHex)),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = palette.titleTr,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = palette.subtitleTr,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "Seçili palet",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "density_font_card") {
            SettingsSectionCard(
                title = "Arayüz Yoğunluğu & Yazı Ölçeği",
                subtitle = "Kart boşluklarını ve metin boyutunu okuma konforunuza göre ayarlayın.",
            ) {
                Text(
                    text = "Arayüz Yoğunluğu",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    UiDensity.entries.forEach { density ->
                        FilterChip(
                            selected = pers.uiDensity == density,
                            onClick = { callbacks.onSelectUiDensity(density) },
                            label = { Text(density.labelTr) },
                            modifier = Modifier.testTag("settings_density_${density.name.lowercase(Locale.US)}"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Uygulama İçi Yazı Boyutu",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FontScaleOption.entries.forEach { opt ->
                        FilterChip(
                            selected = pers.fontScale == opt,
                            onClick = { callbacks.onSelectFontScale(opt) },
                            label = { Text(opt.labelTr) },
                            modifier = Modifier.testTag("settings_font_${opt.name.lowercase(Locale.US)}"),
                        )
                    }
                }
            }
        }

        item(key = "number_format_card") {
            SettingsSectionCard(
                title = "Tutar Biçimlendirme & Referans Kur",
                subtitle = "Büyük özet alanlarında ikincil kur karşılığı (USD/EUR/Gram Altın) gösterilebilir.",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Kuruş / Ondalık Göster",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (pers.showDecimals) "Örn: 12.450,75 ₺" else "Örn: 12.451 ₺ (sade görünüm)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = pers.showDecimals,
                        onCheckedChange = callbacks.onToggleShowDecimals,
                        modifier = Modifier.testTag("settings_show_decimals_switch"),
                    )
                }

                Text(
                    text = "İkincil Referans Kur (Ana özet alanlarında)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SecondaryReferenceCurrency.entries.forEach { ref ->
                        FilterChip(
                            selected = pers.secondaryCurrency == ref,
                            onClick = { callbacks.onSelectSecondaryCurrency(ref) },
                            label = { Text(ref.labelTr) },
                            modifier = Modifier.testTag("settings_ref_currency_${ref.name.lowercase(Locale.US)}"),
                        )
                    }
                }
            }
        }

        item(key = "motion_haptics_card") {
            SettingsSectionCard(
                title = "Hareket & Dokunsal Efektler (60 FPS)",
                subtitle = "Akıcı GPU geçişleri, canlı tutar sayaçları ve dokunma titreşim geri bildirimlerini yönetin.",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "60 FPS Akıcı Animasyonlar",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Sekme geçişleri, yaylı kart dokunuşları ve sayaç animasyonları",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = pers.animationsEnabled,
                        onCheckedChange = callbacks.onToggleAnimations,
                        modifier = Modifier.testTag("settings_animations_switch"),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Dokunsal Geri Bildirim (Haptic)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Kart ve düğmelere dokunulduğunda hafif titreşim tepkisi",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = pers.hapticsEnabled,
                        onCheckedChange = callbacks.onToggleHaptics,
                        modifier = Modifier.testTag("settings_haptics_switch"),
                    )
                }
            }
        }
    }
}
