package com.example.ui.screens.settings

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.model.AiResponseTone
import com.example.data.network.AiAdviceFocus
import com.example.data.network.GeminiFinancialService
import com.example.ui.GeminiKeyTestState
import com.example.ui.VadePlanUiState
import com.example.ui.components.vadeTapScale
import com.example.ui.theme.LocalVadeColors
import com.example.ui.theme.LocalVadeSpacing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsAiBackupSection(
    uiState: VadePlanUiState,
    callbacks: SettingsCallbacks,
) {
    val pers = uiState.personalization
    val gemini = uiState.geminiPreferences
    val fx = uiState.exchangeRateState
    val vade = LocalVadeColors.current
    val spacing = LocalVadeSpacing.current

    var apiKeyInput by remember(gemini.apiKey) { mutableStateOf(gemini.apiKey) }
    var showApiKey by remember { mutableStateOf(false) }

    val modelsList = remember(gemini.availableModels) {
        (gemini.availableModels + GeminiFinancialService.STABLE_FALLBACK_MODELS).distinct()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_ai_backup_section"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(spacing.sectionGap),
    ) {
        item(key = "gemini_api_card") {
            SettingsSectionCard(
                title = "Gemini AI Kişisel API Anahtarı",
                subtitle = "Anahtarınız Android Keystore (AES-256-GCM) ile şifrelenerek yalnızca cihazınızda saklanır; yedeğe kesinlikle dahil edilmez.",
            ) {
                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    label = { Text("Gemini API Anahtarı (AIza...)") },
                    leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { showApiKey = !showApiKey }) {
                            Icon(
                                imageVector = if (showApiKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showApiKey) "Gizle" else "Göster",
                            )
                        }
                    },
                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_gemini_api_input"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { callbacks.onSaveGeminiApiKey(apiKeyInput.trim()) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_save_gemini_key_btn"),
                    ) {
                        Text("Anahtarı Kaydet")
                    }
                    OutlinedButton(
                        onClick = { callbacks.onTestGeminiConnection(apiKeyInput.trim()) },
                        enabled = uiState.geminiKeyTestState !is GeminiKeyTestState.Testing,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_test_gemini_key_btn"),
                    ) {
                        if (uiState.geminiKeyTestState is GeminiKeyTestState.Testing) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Text("Bağlantıyı Test Et")
                        }
                    }
                }

                when (val test = uiState.geminiKeyTestState) {
                    is GeminiKeyTestState.Success -> {
                        Text(
                            text = "Bağlantı doğrulandı (${test.models.size} model bulundu, önerilen: ${test.recommendedModel}).",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = vade.paid,
                        )
                    }
                    is GeminiKeyTestState.Failure -> {
                        Text(
                            text = test.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    else -> Unit
                }

                OutlinedButton(
                    onClick = callbacks.onOpenGeminiGuide,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_open_gemini_guide_btn"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ücretsiz Gemini API Anahtarı Nasıl Alınır?")
                }

                Text(
                    text = "Aktif Gemini Modeli",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    modelsList.take(8).forEach { model ->
                        FilterChip(
                            selected = gemini.modelName == model,
                            onClick = { callbacks.onSelectGeminiModel(model) },
                            label = { Text(model) },
                        )
                    }
                }
            }
        }

        item(key = "ai_personalization_card") {
            SettingsSectionCard(
                title = "AI Danışman Üslubu & Varsayılan Odak",
                subtitle = "Gemini raporlarının anlatım tarzını ve varsayılan analiz odağını kişiselleştirin.",
            ) {
                Text(
                    text = "Yanıt Üslubu",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AiResponseTone.entries.forEach { tone ->
                        FilterChip(
                            selected = pers.aiResponseTone == tone,
                            onClick = { callbacks.onSelectAiResponseTone(tone) },
                            label = { Text(tone.labelTr) },
                            modifier = Modifier.testTag("settings_ai_tone_${tone.name.lowercase(Locale.US)}"),
                        )
                    }
                }
                Text(
                    text = pers.aiResponseTone.subtitleTr,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Text(
                    text = "Varsayılan Analiz Odağı",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AiAdviceFocus.entries.forEach { focus ->
                        FilterChip(
                            selected = pers.defaultAiFocus == focus,
                            onClick = { callbacks.onSelectDefaultAiFocus(focus) },
                            label = { Text(focus.titleTr) },
                            modifier = Modifier.testTag("settings_ai_focus_${focus.name.lowercase(Locale.US)}"),
                        )
                    }
                }
            }
        }

        item(key = "fx_rates_card") {
            SettingsSectionCard(
                title = "Canlı Döviz & Değerli Maden Kurları",
                subtitle = if (fx.rateDateLabel.isNotBlank()) "Son güncelleme: ${fx.rateDateLabel}" else "Kur bilgisi bekleniyor",
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "USD: ${fx.usdToTry?.let { DateUtils.formatCurrency(it, true) } ?: "—"}  ·  EUR: ${fx.eurToTry?.let { DateUtils.formatCurrency(it, true) } ?: "—"}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "24K Altın: ${fx.goldGramTry?.let { DateUtils.formatCurrency(it, false) } ?: "—"}  ·  Gümüş: ${fx.silverGramTry?.let { DateUtils.formatCurrency(it, true) } ?: "—"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (fx.sourceLabel.isNotBlank() || fx.goldSourceLabel.isNotBlank()) {
                            Text(
                                text = "Kaynak: ${listOf(fx.sourceLabel, fx.goldSourceLabel).filter { it.isNotBlank() }.joinToString(" · ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val spread = pers.goldSpreadPercent
                    val spreadLabel = if (kotlin.math.abs(spread) < 0.01) {
                        "%0 (Spot)"
                    } else {
                        String.format(Locale.forLanguageTag("tr-TR"), "%+.1f%%", spread)
                    }
                    Text(
                        text = "Kuyumcu / Serbest Piyasa Makası: $spreadLabel",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Spot altın ve maden fiyatına kuyumcu/serbest piyasa makası yüzdesi uygular.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf(0.0, 1.0, 2.0, 3.0, 4.0, 5.0).forEach { pct ->
                            val selected = kotlin.math.abs(spread - pct) < 0.05
                            FilterChip(
                                selected = selected,
                                onClick = { callbacks.onSelectGoldSpreadPercent(pct) },
                                label = {
                                    Text(if (pct == 0.0) "%0 (Spot)" else "+%${pct.toInt()}")
                                },
                                modifier = Modifier.testTag("settings_gold_spread_${pct.toInt()}"),
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = callbacks.onRefreshRates,
                    enabled = !fx.isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_refresh_rates_btn"),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (fx.isLoading) "Kurlar Güncelleniyor..." else "Kurları Şimdi Yenile")
                }
            }
        }

        item(key = "backup_export_card") {
            val lastBackupText = remember(pers.lastBackupTimestampMillis) {
                if (pers.lastBackupTimestampMillis > 0L) {
                    val fmt = SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.forLanguageTag("tr-TR"))
                    "Son yedek: ${fmt.format(Date(pers.lastBackupTimestampMillis))}"
                } else {
                    "Henüz yedek alınmadı"
                }
            }
            SettingsSectionCard(
                title = "Yedekleme & Dışa Aktarma",
                subtitle = "$lastBackupText · Kişiselleştirme tercihleri yedeğe dahil edilir (API anahtarı ve kilit hariç).",
            ) {
                val exportInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = callbacks.onExportEncryptedBackup,
                    interactionSource = exportInteraction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .vadeTapScale(exportInteraction)
                        .testTag("settings_export_encrypted_btn"),
                ) {
                    Icon(Icons.Filled.EnhancedEncryption, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Şifreli Yedek Al (.vpbackup — Önerilen)", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = callbacks.onImportBackup,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_import_backup_btn"),
                ) {
                    Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Yedekten Geri Yükle (.vpbackup / .json)")
                }

                OutlinedButton(
                    onClick = callbacks.onExportJsonBackup,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_export_json_btn"),
                ) {
                    Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Şifresiz JSON Yedek Al (Düz Metin)")
                }

                OutlinedButton(
                    onClick = callbacks.onExportCsv,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_export_csv_btn"),
                ) {
                    Icon(Icons.Filled.TableView, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Excel / CSV Tablosu Dışa Aktar")
                }
            }
        }
    }
}
