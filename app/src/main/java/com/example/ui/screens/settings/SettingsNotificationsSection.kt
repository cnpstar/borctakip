package com.example.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.VadePlanUiState
import com.example.ui.theme.LocalVadeColors
import com.example.ui.theme.LocalVadeSpacing

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsNotificationsSection(
    uiState: VadePlanUiState,
    hasNotificationPermission: Boolean,
    callbacks: SettingsCallbacks,
) {
    val settings = uiState.reminderSettings
    val channels = uiState.personalization.notificationChannels
    val quiet = uiState.personalization.quietHours
    val vade = LocalVadeColors.current
    val spacing = LocalVadeSpacing.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_notifications_section"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(spacing.sectionGap),
    ) {
        if (!hasNotificationPermission) {
            item(key = "notif_perm_card") {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = vade.dueSoonContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsOff,
                            contentDescription = null,
                            tint = vade.dueSoon,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Bildirim İzni Gerekli",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Vade ve poliçe uyarıları için sistem bildirim izni verin.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Button(
                            onClick = callbacks.onRequestNotificationPermission,
                            modifier = Modifier.testTag("settings_grant_notif_btn"),
                        ) {
                            Text("İzin Ver")
                        }
                    }
                }
            }
        }

        item(key = "notif_master_card") {
            SettingsSectionCard(
                title = "Genel Hatırlatma Zamanlaması",
                subtitle = "Günlük kontrol saati ve yeni borçlar için varsayılan hatırlatma günü.",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ödeme Hatırlatmaları",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Her gün ${settings.formattedTime} saatinde otomatik kontrol",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = settings.enabled,
                        onCheckedChange = { callbacks.onUpdateReminderSettings(settings.copy(enabled = it)) },
                        modifier = Modifier.testTag("settings_notif_master_switch"),
                    )
                }

                Text(
                    text = "Günlük Kontrol Saati",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(8, 9, 10, 12, 18, 20).forEach { hour ->
                        FilterChip(
                            selected = settings.reminderHour == hour,
                            onClick = { callbacks.onUpdateReminderSettings(settings.copy(reminderHour = hour, reminderMinute = 0)) },
                            label = { Text("%02d:00".format(hour)) },
                            modifier = Modifier.testTag("settings_notif_hour_$hour"),
                        )
                    }
                }

                Text(
                    text = "Yeni Borçlarda Varsayılan Uyarı Günü",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(0, 1, 3, 5, 7).forEach { days ->
                        FilterChip(
                            selected = settings.defaultDaysBefore == days,
                            onClick = { callbacks.onUpdateReminderSettings(settings.copy(defaultDaysBefore = days)) },
                            label = { Text(if (days == 0) "Aynı gün" else "$days gün önce") },
                            modifier = Modifier.testTag("settings_default_days_$days"),
                        )
                    }
                }
            }
        }

        item(key = "notif_channels_card") {
            SettingsSectionCard(
                title = "Bildirim Türleri",
                subtitle = "Hangi tür finansal olaylarda bildirim almak istediğinizi seçin.",
            ) {
                ChannelToggleRow(
                    title = "Yaklaşan Ödemeler",
                    subtitle = "Vadesi yaklaşan taksit ve faturalar",
                    checked = channels.upcomingDue,
                    testTag = "channel_upcoming",
                    onCheckedChange = { callbacks.onUpdateNotificationChannels(channels.copy(upcomingDue = it)) },
                )
                ChannelToggleRow(
                    title = "Geciken Ödeme Uyarıları",
                    subtitle = "Son ödeme tarihi geçmiş ödenmemiş borçlar",
                    checked = channels.overdue,
                    testTag = "channel_overdue",
                    onCheckedChange = { callbacks.onUpdateNotificationChannels(channels.copy(overdue = it)) },
                )
                ChannelToggleRow(
                    title = "Poliçe & Yıllık Yenileme Uyarıları",
                    subtitle = "Trafik, Kasko, DASK, Muayene erken yenileme penceresi",
                    checked = channels.policyRenewals,
                    testTag = "channel_policy",
                    onCheckedChange = { callbacks.onUpdateNotificationChannels(channels.copy(policyRenewals = it)) },
                )
                ChannelToggleRow(
                    title = "Kredi Kartı Ekstre Hatırlatması",
                    subtitle = "Tutarı henüz girilmemiş 'Ekstre Bekleniyor' kartları",
                    checked = channels.pendingStatements,
                    testTag = "channel_pending",
                    onCheckedChange = { callbacks.onUpdateNotificationChannels(channels.copy(pendingStatements = it)) },
                )
                ChannelToggleRow(
                    title = "Haftalık Özet Bildirimi",
                    subtitle = "Pazar akşamları önümüzdeki 7 günün ödeme özeti",
                    checked = channels.weeklyDigestEnabled,
                    testTag = "channel_weekly",
                    onCheckedChange = { callbacks.onUpdateNotificationChannels(channels.copy(weeklyDigestEnabled = it)) },
                )
            }
        }

        item(key = "quiet_hours_card") {
            SettingsSectionCard(
                title = "Sessiz Saatler (Gece Erteleme)",
                subtitle = "Bu saat aralığında tetiklenen arka plan bildirimleri otomatik olarak sessiz bitimine ertelenir.",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bedtime,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column {
                            Text(
                                text = "Sessiz Saatleri Etkinleştir",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = if (quiet.enabled) "Aktif aralık: ${quiet.formattedRange}" else "Kapalı",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = quiet.enabled,
                        onCheckedChange = { callbacks.onUpdateQuietHours(quiet.copy(enabled = it)) },
                        modifier = Modifier.testTag("settings_quiet_hours_switch"),
                    )
                }

                if (quiet.enabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        HourStepperBox(
                            label = "Başlangıç",
                            hour = quiet.startHour,
                            onStep = { delta ->
                                var next = (quiet.startHour + delta + 24) % 24
                                if (next == quiet.endHour) {
                                    next = (next + delta + 24) % 24
                                }
                                callbacks.onUpdateQuietHours(quiet.copy(startHour = next))
                            },
                            modifier = Modifier.weight(1f),
                            testTagPrefix = "quiet_start",
                        )
                        HourStepperBox(
                            label = "Bitiş",
                            hour = quiet.endHour,
                            onStep = { delta ->
                                var next = (quiet.endHour + delta + 24) % 24
                                if (next == quiet.startHour) {
                                    next = (next + delta + 24) % 24
                                }
                                callbacks.onUpdateQuietHours(quiet.copy(endHour = next))
                            },
                            modifier = Modifier.weight(1f),
                            testTagPrefix = "quiet_end",
                        )
                    }
                }
            }
        }

        item(key = "notif_test_actions_card") {
            SettingsSectionCard(
                title = "Test & Manuel Kontrol",
                subtitle = "Bildirim kanallarını ve haftalık özeti hemen deneyin.",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = callbacks.onSendTestNotification,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_send_test_notif_btn"),
                    ) {
                        Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Test Gönder")
                    }
                    OutlinedButton(
                        onClick = callbacks.onRunCheckNow,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_run_check_now_btn"),
                    ) {
                        Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Şimdi Tara")
                    }
                }
                OutlinedButton(
                    onClick = callbacks.onSendWeeklyDigestPreview,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_weekly_preview_btn"),
                ) {
                    Text("Haftalık Özet Bildirimini Önizle")
                }
            }
        }
    }
}

@Composable
private fun ChannelToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun HourStepperBox(
    label: String,
    hour: Int,
    onStep: (Int) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                IconButton(
                    onClick = { onStep(-1) },
                    modifier = Modifier.testTag("${testTagPrefix}_dec"),
                ) {
                    Icon(Icons.Filled.Remove, contentDescription = "$label saat azalt")
                }
                Text(
                    text = "%02d:00".format(hour),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                IconButton(
                    onClick = { onStep(1) },
                    modifier = Modifier.testTag("${testTagPrefix}_inc"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "$label saat artır")
                }
            }
        }
    }
}
