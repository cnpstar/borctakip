package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.security.TotpGenerator
import com.example.ui.WebSyncUiState
import com.example.ui.components.StatusPill
import com.example.ui.screens.settings.SettingsSectionCard
import com.example.ui.theme.IbmPlexMonoFamily
import com.example.ui.theme.LocalVadeColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun WebSyncContent(
    state: WebSyncUiState,
    snackbarHostState: SnackbarHostState,
    onEnableWebAccess: () -> Unit,
    onSyncNow: () -> Unit,
    onToggleWebAccess: (Boolean) -> Unit,
    onRotateTotpSecret: () -> Unit,
    onRevokeAllSessions: () -> Unit,
    onRefreshStatus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val vade = LocalVadeColors.current
    var showRotateConfirm by remember { mutableStateOf(false) }
    var showRevokeConfirm by remember { mutableStateOf(false) }

    // 1-second ticker for live RFC 6238 rotating code and countdown ring
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.totpSecret, state.webAccessEnabled) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            val delayToNextSecond = 1000L - (nowMillis % 1000L)
            delay(delayToNextSecond.coerceIn(250L, 1000L))
        }
    }

    val currentCode = remember(state.totpSecret, nowMillis / 30_000L) {
        if (state.totpSecret.isNotBlank()) {
            runCatching { TotpGenerator.generateCode(state.totpSecret, nowMillis) }.getOrDefault("------")
        } else {
            "------"
        }
    }
    val remainingSec = remember(nowMillis) { TotpGenerator.remainingSeconds(nowMillis) }
    val ringFraction by animateFloatAsState(
        targetValue = (remainingSec / 30f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 350),
        label = "totp_ring_progress",
    )

    if (showRotateConfirm) {
        AlertDialog(
            onDismissRequest = { showRotateConfirm = false },
            title = { Text("AUTH Anahtarını Yenile") },
            text = {
                Text(
                    "Yeni bir 6 haneli doğrulama anahtarı oluşturulacak ve açık tüm web oturumları kapatılacaktır. Devam etmek istiyor musunuz?",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRotateConfirm = false
                        onRotateTotpSecret()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Anahtarı Yenile")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRotateConfirm = false }) {
                    Text("Vazgeç")
                }
            },
        )
    }

    if (showRevokeConfirm) {
        AlertDialog(
            onDismissRequest = { showRevokeConfirm = false },
            title = { Text("Tüm Web Oturumlarını Kapat") },
            text = {
                Text(
                    "Bağlı tarayıcılardaki aktif oturumlar anında kilitlenir. Yeniden giriş için 6 haneli AUTH kodu gerekir.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRevokeConfirm = false
                        onRevokeAllSessions()
                    },
                ) {
                    Text("Oturumları Kapat")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRevokeConfirm = false }) {
                    Text("Vazgeç")
                }
            },
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("web_sync_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header Status Card
        item(key = "header_status") {
            val statusTuple = when {
                state.isLoading || state.isSyncing -> Triple(
                    "Eşitleniyor...",
                    MaterialTheme.colorScheme.primaryContainer,
                    MaterialTheme.colorScheme.onPrimaryContainer,
                )
                state.webAccessEnabled && state.liveConnected -> Triple(
                    "Canlı Bağlı",
                    vade.paidContainer,
                    vade.paid,
                )
                state.webAccessEnabled && state.isRegistered -> Triple(
                    "Bağlanıyor",
                    vade.dueSoonContainer,
                    vade.dueSoon,
                )
                else -> Triple(
                    "Kapalı",
                    MaterialTheme.colorScheme.surfaceVariant,
                    MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(vade.heroStart, vade.heroEnd),
                            ),
                        )
                        .padding(18.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(vade.heroText.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Devices,
                                        contentDescription = null,
                                        tint = vade.heroText,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Web Erişimi & Canlı Eşitleme",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = vade.heroText,
                                    )
                                    Text(
                                        text = if (state.linkedEmail.isNotBlank()) {
                                            "Bağlı hesap: ${state.linkedEmail}"
                                        } else {
                                            "Henüz bir tarayıcı eşleştirilmedi"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = vade.heroSubtext,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            StatusPill(
                                text = statusTuple.first,
                                containerColor = statusTuple.second,
                                contentColor = statusTuple.third,
                            )
                        }

                        HorizontalDivider(color = vade.heroText.copy(alpha = 0.18f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Son eşitleme",
                                style = MaterialTheme.typography.bodySmall,
                                color = vade.heroSubtext,
                            )
                            Text(
                                text = formatSyncTimestamp(state.lastSyncMillis),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = vade.heroText,
                            )
                        }
                    }
                }
            }
        }

        // Inline feedback banner
        if (!state.errorMessage.isNullOrBlank()) {
            item(key = "error_banner") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = vade.overdueContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            tint = vade.overdue,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = state.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = vade.overdue,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        } else if (!state.statusMessage.isNullOrBlank()) {
            item(key = "status_banner") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = vade.paidContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = vade.paid,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = state.statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = vade.paid,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }

        if (!state.isRegistered) {
            item(key = "activate_card") {
                SettingsSectionCard(
                    title = "Uygulamanıza Özel Web Erişimi",
                    subtitle = "Borç, poliçe, gelir, varlık ve hedeflerinizi tarayıcıdan canlı yönetin.",
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "• Bu uygulamaya özel benzersiz bir adres (VP-XXXX-XXXX) oluşturulur.\n" +
                                "• Girişte Google hesabınız ve her 30 saniyede yenilenen 6 haneli AUTH kodu istenir.\n" +
                                "• Web'de yaptığınız düzenlemeler telefonunuza anında yansır.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = onEnableWebAccess,
                            enabled = !state.isLoading && !state.isSyncing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("web_sync_enable_btn"),
                        ) {
                            if (state.isLoading || state.isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Etkinleştiriliyor...")
                            } else {
                                Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Web Erişimini Etkinleştir")
                            }
                        }
                    }
                }
            }
        } else {
            // 6-Digit Rotating AUTH Code Card
            item(key = "auth_code_card") {
                val ringColor = when {
                    remainingSec <= 5 -> vade.overdue
                    remainingSec <= 10 -> vade.dueSoon
                    else -> MaterialTheme.colorScheme.primary
                }
                SettingsSectionCard(
                    title = "6 Haneli AUTH Doğrulama Kodu",
                    subtitle = "Web giriş ekranında Uygulama Kodu ile birlikte girin.",
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .clickable(enabled = currentCode != "------") {
                                copyToClipboard(context, "VadePlan AUTH Kodu", currentCode)
                                scope.launch {
                                    snackbarHostState.showSnackbar("AUTH kodu panoya kopyalandı.")
                                }
                            }
                            .padding(horizontal = 18.dp, vertical = 18.dp)
                            .testTag("web_sync_totp_code_box"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = TotpGenerator.formatCodeSpaced(currentCode),
                                fontFamily = IbmPlexMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 36.sp,
                                letterSpacing = 2.sp,
                                color = if (state.webAccessEnabled) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.testTag("web_sync_totp_code_text"),
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = "Kopyala",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "Kopyalamak için dokunun",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }

                        Box(
                            modifier = Modifier.size(58.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            val trackColor = MaterialTheme.colorScheme.outlineVariant
                            Canvas(modifier = Modifier.size(58.dp)) {
                                val strokePx = 5.dp.toPx()
                                val inset = strokePx / 2f
                                val arcSize = Size(size.width - strokePx, size.height - strokePx)
                                drawArc(
                                    color = trackColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = arcSize,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                                )
                                drawArc(
                                    color = ringColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f * ringFraction,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = arcSize,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                                )
                            }
                            Text(
                                text = "$remainingSec sn",
                                fontFamily = IbmPlexMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = ringColor,
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "Her 30 saniyede yenilenir; kimseyle paylaşmayın.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Per-App URL & App Code Card
            item(key = "app_url_card") {
                SettingsSectionCard(
                    title = "Uygulamaya Özel Web Adresi",
                    subtitle = "Bu kod yalnızca bu cihaza aittir.",
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "UYGULAMA KODU",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                                letterSpacing = 1.sp,
                            )
                            Text(
                                text = state.appCode,
                                fontFamily = IbmPlexMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                letterSpacing = 1.5.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.testTag("web_sync_app_code_text"),
                            )
                            Text(
                                text = state.webUrl,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("web_sync_web_url_text"),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                copyToClipboard(context, "VadePlan Web Adresi", state.webUrl)
                                scope.launch {
                                    snackbarHostState.showSnackbar("Web adresi kopyalandı.")
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("web_sync_copy_url_btn"),
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Kopyala")
                        }
                        Button(
                            onClick = {
                                shareText(
                                    context = context,
                                    subject = "VadePlan Web Erişim Adresi",
                                    body = "VadePlan Web Adresim:\n${state.webUrl}\nUygulama Kodu: ${state.appCode}",
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("web_sync_share_url_btn"),
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Paylaş")
                        }
                    }
                }
            }

            // Control Actions Card
            item(key = "controls_card") {
                SettingsSectionCard(
                    title = "Bağlantı ve Güvenlik Kontrolleri",
                    subtitle = "Eşitlemeyi yönetin veya açık web oturumlarını anında sonlandırın.",
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Web Erişimi",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = if (state.webAccessEnabled) {
                                    "Açık — tarayıcı bağlantısı ve canlı eşitleme aktif"
                                } else {
                                    "Duraklatıldı — tüm web erişimi geçici olarak kapalı"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = state.webAccessEnabled,
                            onCheckedChange = onToggleWebAccess,
                            enabled = !state.isLoading,
                            modifier = Modifier.testTag("web_sync_access_switch"),
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Button(
                        onClick = onSyncNow,
                        enabled = !state.isSyncing && state.webAccessEnabled,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("web_sync_now_btn"),
                    ) {
                        if (state.isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Eşitleniyor...")
                        } else {
                            Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Şimdi Eşitle")
                        }
                    }

                    OutlinedButton(
                        onClick = onRefreshStatus,
                        enabled = !state.isLoading,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Bağlantı Durumunu Yenile")
                    }

                    OutlinedButton(
                        onClick = { showRevokeConfirm = true },
                        enabled = !state.isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("web_sync_revoke_btn"),
                    ) {
                        Icon(Icons.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Tüm Web Oturumlarını Kapat")
                    }

                    OutlinedButton(
                        onClick = { showRotateConfirm = true },
                        enabled = !state.isLoading,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("web_sync_rotate_btn"),
                    ) {
                        Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("AUTH Anahtarını Yenile")
                    }
                }
            }
        }

        item(key = "bottom_spacer") {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

private fun formatSyncTimestamp(millis: Long): String {
    if (millis <= 0L) return "Henüz yapılmadı"
    val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("tr-TR"))
    return fmt.format(Date(millis))
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun shareText(context: Context, subject: String, body: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "Web Adresini Paylaş"))
    }
}
