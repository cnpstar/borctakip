package com.example.ui.screens.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AccentPalette
import com.example.data.model.AppThemeMode
import com.example.data.model.FontScaleOption
import com.example.data.model.SecondaryReferenceCurrency
import com.example.data.model.UiDensity
import com.example.ui.VadePlanUiState
import com.example.ui.components.SecondaryCurrencyTag
import com.example.ui.components.maskedCurrency
import com.example.ui.theme.AmountTitleStyle
import com.example.ui.theme.LocalVadeColors
import com.example.ui.theme.LocalVadeSpacing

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
                            modifier = Modifier.testTag("settings_theme_${mode.name.lowercase()}"),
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
                                .clickable { callbacks.onSelectAccentPalette(palette) }
                                .testTag("settings_palette_${palette.name.lowercase()}"),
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
                            modifier = Modifier.testTag("settings_density_${density.name.lowercase()}"),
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
                            modifier = Modifier.testTag("settings_font_${opt.name.lowercase()}"),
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
                            modifier = Modifier.testTag("settings_ref_currency_${ref.name.lowercase()}"),
                        )
                    }
                }
            }
        }
    }
}
