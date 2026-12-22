package com.example.ui.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.ui.VadePlanUiState
import com.example.ui.components.StatusPill
import com.example.ui.components.vadeEntrance
import com.example.ui.components.vadeTapScale
import com.example.ui.theme.LocalVadeColors
import com.example.ui.theme.LocalVadeSpacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val CONTACT_SUPPORT_EMAIL = "akdoganalihan@gmail.com"
private const val MAX_CONTACT_MESSAGE_LENGTH = 2000

private val CONTACT_TOPICS = listOf(
    "Genel",
    "Özellik Önerisi",
    "Hata Bildirimi",
    "Teşekkür",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsContactSection(
    @Suppress("UNUSED_PARAMETER") uiState: VadePlanUiState,
    callbacks: SettingsCallbacks,
    snackbarHostState: SnackbarHostState? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val spacing = LocalVadeSpacing.current
    val vade = LocalVadeColors.current
    val appName = stringResource(R.string.app_name)

    var selectedTopic by rememberSaveable { mutableStateOf("Genel") }
    var subject by rememberSaveable(appName) { mutableStateOf(appName) }
    var message by rememberSaveable { mutableStateOf("") }
    var messageError by rememberSaveable { mutableStateOf<String?>(null) }
    var includeDeviceInfo by rememberSaveable { mutableStateOf(true) }
    var copiedRecently by remember { mutableStateOf(false) }

    val sendInteractionSource = remember { MutableInteractionSource() }
    val copyInteractionSource = remember { MutableInteractionSource() }

    LaunchedEffect(copiedRecently) {
        if (copiedRecently) {
            delay(2_200L)
            copiedRecently = false
        }
    }

    val deviceInfoLine = remember(appName) {
        "$appName v${BuildConfig.VERSION_NAME} • Android API ${Build.VERSION.SDK_INT}"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_contact_section"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(spacing.sectionGap),
    ) {
        item(key = "contact_recipient_card") {
            SettingsSectionCard(
                title = "Bize Ulaşın & Destek",
                subtitle = "Öneri, hata bildirimi, yeni özellik talebi veya teşekkürlerinizi doğrudan geliştiriciye iletebilirsiniz.",
                modifier = Modifier.vadeEntrance(0),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(14.dp),
                        )
                        .testTag("contact_recipient_box"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Email,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Alıcı E-posta",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = CONTACT_SUPPORT_EMAIL,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("contact_recipient_email"),
                            )
                        }
                        AnimatedContent(
                            targetState = copiedRecently,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "contact_copy_state",
                        ) { isCopied ->
                            if (isCopied) {
                                StatusPill(
                                    text = "Kopyalandı",
                                    containerColor = vade.paidContainer,
                                    contentColor = vade.paid,
                                    modifier = Modifier.padding(end = 6.dp),
                                )
                            } else {
                                IconButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        clipboard?.setPrimaryClip(
                                            ClipData.newPlainText(
                                                "$appName Destek E-posta",
                                                CONTACT_SUPPORT_EMAIL,
                                            ),
                                        )
                                        copiedRecently = true
                                        snackbarHostState?.let { host ->
                                            scope.launch {
                                                host.showSnackbar("E-posta adresi kopyalandı: $CONTACT_SUPPORT_EMAIL")
                                            }
                                        }
                                    },
                                    interactionSource = copyInteractionSource,
                                    modifier = Modifier
                                        .vadeTapScale(copyInteractionSource)
                                        .testTag("contact_copy_email_btn"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = "E-posta adresini kopyala",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "contact_compose_card") {
            SettingsSectionCard(
                title = "Mesajınızı Oluşturun",
                subtitle = "Konu varsayılan olarak uygulama adıyla ($appName) başlar.",
                modifier = Modifier.vadeEntrance(1),
            ) {
                Text(
                    text = "Konu Başlığı (İsteğe Bağlı Kategori)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CONTACT_TOPICS.forEachIndexed { idx, topic ->
                        val isSelected = selectedTopic == topic
                        val chipInteraction = remember { MutableInteractionSource() }
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedTopic = topic
                                subject = if (topic == "Genel") appName else "$appName — $topic"
                            },
                            label = { Text(topic) },
                            leadingIcon = if (isSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            } else null,
                            interactionSource = chipInteraction,
                            modifier = Modifier
                                .vadeTapScale(chipInteraction)
                                .testTag("contact_topic_chip_$idx"),
                        )
                    }
                }

                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it.take(120) },
                    label = { Text("Konu") },
                    placeholder = { Text(appName) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("contact_subject_input"),
                )

                OutlinedTextField(
                    value = message,
                    onValueChange = {
                        message = it.take(MAX_CONTACT_MESSAGE_LENGTH)
                        if (messageError != null && it.isNotBlank()) {
                            messageError = null
                        }
                    },
                    label = { Text("Mesajınız") },
                    placeholder = {
                        Text("Önerinizi, yaşadığınız bir sorunu veya düşüncelerinizi buraya yazabilirsiniz...")
                    },
                    minLines = 5,
                    maxLines = 10,
                    isError = messageError != null,
                    supportingText = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = messageError ?: "",
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${message.length} / $MAX_CONTACT_MESSAGE_LENGTH",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("contact_message_input"),
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Uygulama sürümü ve cihaz bilgisini mesaja ekle",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "$deviceInfoLine · Hiçbir finansal veri paylaşılmaz.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = includeDeviceInfo,
                            onCheckedChange = { includeDeviceInfo = it },
                            modifier = Modifier.testTag("contact_include_device_info_switch"),
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "E-posta uygulamanız seçtiğiniz konu ve yazdığınız mesajla açılır. Sıfır finansal veri gönderilir.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Button(
                    onClick = {
                        val trimmedMessage = message.trim()
                        if (trimmedMessage.isEmpty()) {
                            messageError = "Lütfen göndermeden önce mesajınızı yazın."
                            return@Button
                        }
                        val finalSubject = subject.trim().ifBlank { appName }
                        val finalBody = if (includeDeviceInfo) {
                            "$trimmedMessage\n\n---\n$deviceInfoLine"
                        } else {
                            trimmedMessage
                        }
                        callbacks.onSendContactEmail(finalSubject, finalBody)
                    },
                    interactionSource = sendInteractionSource,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .vadeTapScale(sendInteractionSource)
                        .testTag("contact_send_email_btn"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "E-posta Gönder",
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
