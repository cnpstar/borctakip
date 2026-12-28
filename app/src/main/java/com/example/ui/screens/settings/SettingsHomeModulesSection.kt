package com.example.ui.screens.settings

import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Science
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
import com.example.data.model.StartupDestination
import com.example.ui.VadePlanUiState
import com.example.ui.screens.FinanceSegment
import com.example.ui.theme.LocalVadeSpacing
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsHomeModulesSection(
    uiState: VadePlanUiState,
    callbacks: SettingsCallbacks,
) {
    val pers = uiState.personalization
    val spacing = LocalVadeSpacing.current
    val modules = pers.moduleVisibility

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_home_modules_section"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(spacing.sectionGap),
    ) {
        item(key = "startup_destination_card") {
            SettingsSectionCard(
                title = "Uygulama Açılış Ekranı",
                subtitle = "VadePlan açıldığında doğrudan hangi ekrandan başlamak istersiniz?",
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StartupDestination.entries.forEach { dest ->
                        val isHiddenModule = (dest == StartupDestination.ASSETS && !modules.showSavingsAssets) ||
                            (dest == StartupDestination.PEOPLE && !modules.showPersonalLedger)
                        FilterChip(
                            selected = pers.startupDestination == dest,
                            onClick = { callbacks.onSelectStartupDestination(dest) },
                            enabled = !isHiddenModule,
                            label = { Text(dest.labelTr) },
                            modifier = Modifier.testTag("settings_startup_${dest.name.lowercase(Locale.US)}"),
                        )
                    }
                }

                Text(
                    text = "Borçlar Sekmesi Varsayılan Alt Bölümü",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FinanceSegment.entries.forEach { seg ->
                        val enabled = when (seg) {
                            FinanceSegment.ASSETS -> modules.showSavingsAssets
                            FinanceSegment.PEOPLE -> modules.showPersonalLedger
                            else -> true
                        }
                        FilterChip(
                            selected = pers.defaultFinanceSegmentName == seg.name,
                            onClick = { callbacks.onSelectDefaultFinanceSegment(seg.name) },
                            enabled = enabled,
                            label = { Text(seg.labelTr) },
                            modifier = Modifier.testTag("settings_default_seg_${seg.name.lowercase(Locale.US)}"),
                        )
                    }
                }
            }
        }

        item(key = "home_widgets_card") {
            SettingsSectionCard(
                title = "Ana Ekran Kart Sırası & Görünürlüğü",
                subtitle = "Üst/alt düğmeleriyle sıralamayı değiştirin veya kullanmadığınız kartları gizleyin.",
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    pers.homeWidgets.forEachIndexed { index, config ->
                        val isFirst = index == 0
                        val isLast = index == pers.homeWidgets.lastIndex
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .testTag("settings_widget_row_${config.id.name.lowercase(Locale.US)}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = config.id.titleTr,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = config.id.subtitleTr,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                IconButton(
                                    onClick = { callbacks.onMoveHomeWidget(config.id, -1) },
                                    enabled = !isFirst,
                                    modifier = Modifier.testTag("widget_up_${config.id.name.lowercase(Locale.US)}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ArrowUpward,
                                        contentDescription = "${config.id.titleTr} yukarı taşı",
                                    )
                                }

                                IconButton(
                                    onClick = { callbacks.onMoveHomeWidget(config.id, 1) },
                                    enabled = !isLast,
                                    modifier = Modifier.testTag("widget_down_${config.id.name.lowercase(Locale.US)}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ArrowDownward,
                                        contentDescription = "${config.id.titleTr} aşağı taşı",
                                    )
                                }

                                Switch(
                                    checked = config.visible,
                                    onCheckedChange = { callbacks.onToggleHomeWidget(config.id, it) },
                                    modifier = Modifier.testTag("widget_toggle_${config.id.name.lowercase(Locale.US)}"),
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = callbacks.onResetHomeWidgets,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reset_home_widgets_btn"),
                    ) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = null)
                        Text("  Varsayılan Sıraya Dön")
                    }
                }
            }
        }

        item(key = "module_visibility_card") {
            SettingsSectionCard(
                title = "Modül Görünürlüğü",
                subtitle = "Kullanmadığınız modülleri arayüzden sadeleştirin. Mevcut kayıtlarınız kesinlikle silinmez.",
            ) {
                ModuleToggleRow(
                    title = "Varlıklar (Altın, Gümüş, Mücevher, Döviz)",
                    subtitle = "Finans ekranındaki Varlıklar sekmesi",
                    checked = modules.showSavingsAssets,
                    testTag = "module_toggle_assets",
                    onCheckedChange = { callbacks.onUpdateModuleVisibility(modules.copy(showSavingsAssets = it)) },
                )
                ModuleToggleRow(
                    title = "Hisse Senedi Portföyleri (BIST & Yabancı)",
                    subtitle = if (modules.showSavingsAssets) {
                        "Varlıklar ekranındaki çoklu hisse portföyü, temettü ve grafik modülü"
                    } else {
                        "Bu modülü açmak için önce Varlıklar modülünü etkinleştirin"
                    },
                    checked = modules.showStockPortfolios && modules.showSavingsAssets,
                    enabled = modules.showSavingsAssets,
                    testTag = "module_toggle_stocks",
                    onCheckedChange = { callbacks.onUpdateModuleVisibility(modules.copy(showStockPortfolios = it)) },
                )
                ModuleToggleRow(
                    title = "Finansal Bilgi & IBAN Kasası",
                    subtitle = "Şifreli IBAN, müşteri numarası, poliçe ve abone numarası kasası",
                    checked = modules.showVault,
                    testTag = "module_toggle_vault",
                    onCheckedChange = { callbacks.onUpdateModuleVisibility(modules.copy(showVault = it)) },
                )
                ModuleToggleRow(
                    title = "Kişiler (Alacak / Verecek Defteri)",
                    subtitle = "Finans ekranındaki Kişiler sekmesi",
                    checked = modules.showPersonalLedger,
                    testTag = "module_toggle_people",
                    onCheckedChange = { callbacks.onUpdateModuleVisibility(modules.copy(showPersonalLedger = it)) },
                )
                ModuleToggleRow(
                    title = "Sigorta & Poliçeler",
                    subtitle = "Finans sekmesinde DASK, Kasko, Trafik, Yangın poliçeleri ve kanuni yenileme uyarıları",
                    checked = modules.showAnnualExpenses,
                    testTag = "module_toggle_annual",
                    onCheckedChange = { callbacks.onUpdateModuleVisibility(modules.copy(showAnnualExpenses = it)) },
                )
                ModuleToggleRow(
                    title = "Gemini AI Finans Danışmanı",
                    subtitle = "Ana Ekran kısayolu ve Raporlar'daki AI analiz kartları",
                    checked = modules.showAiAdvisor,
                    testTag = "module_toggle_ai",
                    onCheckedChange = { callbacks.onUpdateModuleVisibility(modules.copy(showAiAdvisor = it)) },
                )
            }
        }

        item(key = "onboarding_demo_card") {
            val isDemoActive = uiState.extendedPreferences.demoModeActive
            SettingsSectionCard(
                title = "Başlangıç Rehberi & Demo Modu",
                subtitle = if (isDemoActive) {
                    "Şu anda örnek demo portföyü aktif. Gerçek verilerinize dönmek için demo kayıtlarını temizleyebilirsiniz."
                } else {
                    "Tanıtım turunu yeniden izleyin veya uygulamayı keşfetmek için gerçekçi örnek portföyü yükleyin."
                },
            ) {
                OutlinedButton(
                    onClick = callbacks.onReplayOnboarding,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_replay_onboarding_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Karşılama Rehberini Tekrar Aç")
                }

                if (isDemoActive) {
                    Button(
                        onClick = { callbacks.onToggleDemoPortfolio(false) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_toggle_demo_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Science,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Demo Verilerini Kaldır (Gerçek Mod)")
                    }
                } else {
                    OutlinedButton(
                        onClick = { callbacks.onToggleDemoPortfolio(true) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_toggle_demo_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Science,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Örnek Portföyü Yükle (Demo)")
                    }
                }
            }
        }
    }
}

@Composable
private fun ModuleToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    enabled: Boolean = true,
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
                color = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}
