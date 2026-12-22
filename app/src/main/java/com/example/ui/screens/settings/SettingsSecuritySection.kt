package com.example.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.BiometricRelockTimeout
import com.example.data.model.PrivacyMaskStyle
import com.example.security.SecurityPostureReport
import com.example.ui.VadePlanUiState
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalVadeColors
import com.example.ui.theme.LocalVadeSpacing
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsSecuritySection(
    uiState: VadePlanUiState,
    biometricAvailable: Boolean,
    securityReport: SecurityPostureReport,
    callbacks: SettingsCallbacks,
) {
    val pers = uiState.personalization
    val sec = uiState.securityPreferences
    val vade = LocalVadeColors.current
    val spacing = LocalVadeSpacing.current

    val scoreColor = when {
        securityReport.passedCount >= 4 -> vade.paid
        securityReport.passedCount >= 2 -> vade.dueSoon
        else -> vade.overdue
    }
    val scoreBg = when {
        securityReport.passedCount >= 4 -> vade.paidContainer
        securityReport.passedCount >= 2 -> vade.dueSoonContainer
        else -> vade.overdueContainer
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_security_section"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(spacing.sectionGap),
    ) {
        item(key = "security_posture_card") {
            SettingsSectionCard(
                title = "Canlı Güvenlik Durumu & Denetim",
                subtitle = "Cihazınızın ve VadePlan güvenlik katmanlarının anlık özeti.",
                modifier = Modifier.testTag("security_posture_audit_card"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(scoreBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = null,
                                tint = scoreColor,
                            )
                        }
                        Column {
                            Text(
                                text = "Koruma Puanı: ${securityReport.passedCount}/${securityReport.totalCount}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "TLS 1.2+ Alan Adı Kısıtı · Keystore AES-256 · Tapjacking Kalkanı Aktif",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    StatusPill(
                        text = securityReport.levelLabelTr,
                        containerColor = scoreBg,
                        contentColor = scoreColor,
                    )
                }

                if (securityReport.isRootOrDebugWarning) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = vade.dueSoonContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = null,
                                tint = vade.dueSoon,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = securityReport.environmentNoteTr,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    securityReport.checks.forEach { check ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = if (check.passed) Icons.Filled.CheckCircle else Icons.Filled.WarningAmber,
                                contentDescription = null,
                                tint = if (check.passed) vade.paid else vade.dueSoon,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(18.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = check.titleTr,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = check.detailTr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "biometric_lock_card") {
            SettingsSectionCard(
                title = "Biyometrik Kilit & Yeniden Kilitleme",
                subtitle = "Donanım destekli Android Keystore CryptoObject doğrulaması ve kaba kuvvet bekleme koruması.",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Fingerprint,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text(
                                text = "Uygulama Kilidi",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = if (biometricAvailable) {
                                    "Parmak izi, yüz tanıma veya cihaz şifresiyle korur"
                                } else {
                                    "Cihazda ekran kilidi / biyometri tanımlı değil"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = sec.biometricLockEnabled,
                        onCheckedChange = callbacks.onToggleBiometricLock,
                        enabled = biometricAvailable || sec.biometricLockEnabled,
                        modifier = Modifier.testTag("settings_biometric_lock_switch"),
                    )
                }

                if (sec.biometricLockEnabled) {
                    Text(
                        text = "Arka Plana Alınınca Yeniden Kilitleme Süresi",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        BiometricRelockTimeout.entries.forEach { timeout ->
                            FilterChip(
                                selected = pers.biometricRelockTimeout == timeout,
                                onClick = { callbacks.onSelectRelockTimeout(timeout) },
                                label = { Text(timeout.labelTr) },
                                modifier = Modifier.testTag("settings_relock_${timeout.name.lowercase(Locale.US)}"),
                            )
                        }
                    }
                }
            }
        }

        item(key = "screen_privacy_card") {
            SettingsSectionCard(
                title = "Ekran Güvenliği & Gizlilik Maskeleme",
                subtitle = "Kamuya açık alanlarda tutarları gizleyin ve ekran görüntüsünü engelleyin.",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ekran Görüntüsü Koruması (FLAG_SECURE)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Ekran görüntüsü, ekran kaydı ve Son Kullanılanlar önizlemesini engeller",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = pers.screenshotProtectionEnabled,
                        onCheckedChange = callbacks.onToggleScreenshotProtection,
                        modifier = Modifier.testTag("settings_screenshot_protect_switch"),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Gizlilik Modu (Tutarları Maskele)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Örnek görünüm: 12.450 ₺ → ${pers.privacyMaskStyle.previewTr}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = sec.privacyModeEnabled,
                        onCheckedChange = callbacks.onTogglePrivacyMode,
                        modifier = Modifier.testTag("settings_privacy_mode_switch"),
                    )
                }

                Text(
                    text = "Gizlilik Maskeleme Stili",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PrivacyMaskStyle.entries.forEach { style ->
                        FilterChip(
                            selected = pers.privacyMaskStyle == style,
                            onClick = { callbacks.onSelectPrivacyMaskStyle(style) },
                            label = { Text(style.labelTr) },
                            modifier = Modifier.testTag("settings_mask_style_${style.name.lowercase(Locale.US)}"),
                        )
                    }
                }
            }
        }

        item(key = "panic_wipe_card") {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
                        shape = MaterialTheme.shapes.extraLarge,
                    ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Acil Durum Sıfırlama (Panik Silme)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Text(
                        text = "Cihazdaki tüm finansal veritabanını, Gemini API anahtarını, Keystore şifreleme anahtarlarını, tercihleri ve önbelleği tek işlemle geri döndürülemez biçimde temizler.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Button(
                        onClick = callbacks.onRequestPanicWipe,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_panic_wipe_btn"),
                    ) {
                        Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Acil Durum Sıfırlamasını Başlat", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
