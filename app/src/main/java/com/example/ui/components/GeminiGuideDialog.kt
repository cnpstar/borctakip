package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.GeminiRiskProfile
import com.example.data.network.GeminiFinancialService
import com.example.ui.theme.LocalVadeColors

@Composable
fun GeminiSetupGuideDialog(
    onDismiss: () -> Unit,
    onOpenKeySettings: () -> Unit,
) {
    val context = LocalContext.current
    val vade = LocalVadeColors.current
    var linkStatusMessage by remember { mutableStateOf<String?>(null) }

    val openAiStudioUrl: () -> Unit = {
        val url = GeminiFinancialService.AI_STUDIO_API_KEY_URL
        val opened = runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.isSuccess
        if (!opened) {
            copyTextToClipboard(context, "Google AI Studio", url)
            linkStatusMessage = "Tarayıcı açılamadı; adres panoya kopyalandı: $url"
        } else {
            linkStatusMessage = null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Text(
                text = "Kişisel Gemini AI Nasıl Kurulur?",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Kendi ücretsiz Google AI Studio anahtarınızı 1 dakikada oluşturup VadePlan'a bağlayabilirsiniz:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                GuideStepRow(
                    stepNumber = 1,
                    title = "Google AI Studio'yu Açın",
                    description = "Aşağıdaki butona dokunup Google hesabınızla aistudio.google.com/apikey sayfasına giriş yapın.",
                )
                GuideStepRow(
                    stepNumber = 2,
                    title = "\"Create API Key\" Butonuna Basın",
                    description = "Açılan ekranda yeni bir ücretsiz Gemini API anahtarı oluşturun.",
                )
                GuideStepRow(
                    stepNumber = 3,
                    title = "Oluşan Anahtarı Kopyalayın",
                    description = "\"AIza...\" ile başlayan anahtarın yanındaki kopyala simgesine dokunun.",
                )
                GuideStepRow(
                    stepNumber = 4,
                    title = "VadePlan Ayarları'na Yapıştırıp Test Edin",
                    description = "\"Anahtarı Şimdi Gir\" diyerek yapıştırın, \"Bağlantıyı Test Et\" butonuna basın ve kişisel danışmanınızı başlatın.",
                )

                // Privacy & Security guarantee box
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = vade.paidContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .border(
                                width = 1.dp,
                                color = vade.paid.copy(alpha = 0.3f),
                                shape = RoundedCornerShape(12.dp),
                            )
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = vade.paid,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Gizlilik Garantisi: API anahtarınız yalnızca cihazınızda saklanır; yedek dosyalarına (JSON/CSV), hata ekranlarına veya uygulama loglarına asla yazılmaz.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                // Direct URL + Copy action
                OutlinedButton(
                    onClick = openAiStudioUrl,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("gemini_guide_open_aistudio_btn"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Google AI Studio'yu Aç", fontWeight = FontWeight.SemiBold)
                }

                TextButton(
                    onClick = {
                        copyTextToClipboard(
                            context = context,
                            label = "Google AI Studio",
                            text = GeminiFinancialService.AI_STUDIO_API_KEY_URL,
                        )
                        linkStatusMessage = "Bağlantı panoya kopyalandı: ${GeminiFinancialService.AI_STUDIO_API_KEY_URL}"
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gemini_guide_copy_url_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Bağlantıyı Kopyala")
                }

                if (!linkStatusMessage.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = vade.paid,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = linkStatusMessage!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = vade.paid,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onOpenKeySettings()
                },
                modifier = Modifier.testTag("gemini_guide_enter_key_btn"),
            ) {
                Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Anahtarı Şimdi Gir")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("gemini_guide_close_btn"),
            ) {
                Text("Kapat")
            }
        },
    )
}

@Composable
private fun GuideStepRow(
    stepNumber: Int,
    title: String,
    description: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stepNumber.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun GeminiPersonalProfileDialog(
    currentNote: String,
    currentRiskProfile: GeminiRiskProfile,
    onDismiss: () -> Unit,
    onSave: (String, GeminiRiskProfile) -> Unit,
) {
    var noteDraft by remember(currentNote) { mutableStateOf(currentNote) }
    var selectedProfile by remember(currentRiskProfile) { mutableStateOf(currentRiskProfile) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.Person,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Text(
                text = "Kişisel Finansal Profilim",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Gemini Finans Danışmanı her analizde aşağıdaki tercih ve kişisel hedeflerinizi dikkate alarak size özel strateji üretir.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Text(
                    text = "Strateji & Risk Tarzı",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GeminiRiskProfile.entries.forEach { profile ->
                        FilterChip(
                            selected = selectedProfile == profile,
                            onClick = { selectedProfile = profile },
                            label = { Text(profile.titleTr) },
                            modifier = Modifier.testTag("gemini_risk_${profile.name.lowercase()}"),
                        )
                    }
                }

                Text(
                    text = selectedProfile.subtitleTr,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )

                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { if (it.length <= 500) noteDraft = it },
                    label = { Text("Kişisel Hedef & Durum Notu") },
                    placeholder = {
                        Text("Örn: Önümüzdeki 6 ayda yüksek faizli kredileri kapatıp düğün için altın biriktirmek istiyorum. Aylık en az 5.000 TL nakit tamponum kalsın.")
                    },
                    supportingText = { Text("${noteDraft.length}/500 karakter") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gemini_profile_note_input"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(noteDraft.trim(), selectedProfile) },
                modifier = Modifier.testTag("gemini_profile_save_btn"),
            ) {
                Text("Profili Kaydet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("İptal")
            }
        },
    )
}

private fun copyTextToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}
