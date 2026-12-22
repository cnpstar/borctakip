package com.example.ui.screens.settings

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.PayoffStrategy
import com.example.data.model.BillingCycleMode
import com.example.data.model.CustomTagColor
import com.example.data.model.DebtCategory
import com.example.data.model.KkdfDefaultMode
import com.example.ui.VadePlanUiState
import com.example.ui.theme.LocalVadeColors
import com.example.ui.theme.LocalVadeSpacing
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsFinanceRulesSection(
    uiState: VadePlanUiState,
    callbacks: SettingsCallbacks,
) {
    val pers = uiState.personalization
    val vade = LocalVadeColors.current
    val spacing = LocalVadeSpacing.current

    var newTagName by rememberSaveable { mutableStateOf("") }
    var newTagColorName by rememberSaveable { mutableStateOf(CustomTagColor.TEAL.name) }
    val newTagColor = remember(newTagColorName) {
        CustomTagColor.entries.firstOrNull { it.name == newTagColorName } ?: CustomTagColor.TEAL
    }
    var newInstitutionName by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_finance_rules_section"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(spacing.sectionGap),
    ) {
        item(key = "billing_cycle_card") {
            SettingsSectionCard(
                title = "Aylık Bütçe & Maaş Günü Döngüsü",
                subtitle = "Ana ekran özeti, Raporlar ve nakit akışı hangi başlangıç gününe göre hesaplansın?",
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    BillingCycleMode.entries.forEach { mode ->
                        FilterChip(
                            selected = pers.billingCycleMode == mode,
                            onClick = { callbacks.onSelectBillingCycleMode(mode) },
                            label = { Text(mode.labelTr) },
                            modifier = Modifier.testTag("settings_cycle_${mode.name.lowercase(Locale.US)}"),
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Aktif Dönem: ${uiState.currentBillingPeriod.labelTr}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Maaş günü: Ayın ${uiState.paydayBuffer.paydayOfMonth}'i · Ödeme Takvimi standart takvim aylarını korur.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(
                            onClick = callbacks.onEditPayday,
                            modifier = Modifier.testTag("settings_edit_payday_btn"),
                        ) {
                            Icon(Icons.Filled.EditCalendar, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Değiştir")
                        }
                    }
                }
            }
        }

        item(key = "dti_thresholds_card") {
            SettingsSectionCard(
                title = "Kişisel Borç / Gelir (DTI) Uyarı Eşikleri",
                subtitle = "Finansal Sağlık Skoru ve Raporlar'daki uyarı renkleri bu eşiklere göre belirlenir.",
            ) {
                var warnDraft by remember(pers.dtiWarningPercent) { mutableFloatStateOf(pers.dtiWarningPercent.toFloat()) }
                var critDraft by remember(pers.dtiCriticalPercent) { mutableFloatStateOf(pers.dtiCriticalPercent.toFloat()) }

                val warn = ((warnDraft / 5f).roundToInt() * 5).coerceIn(20, 65)
                val minCrit = (warn + 10).coerceAtMost(90)
                val crit = ((critDraft / 5f).roundToInt() * 5).coerceIn(minCrit, 90)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Uyarı Eşiği (Sarı)",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = "%$warn",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = vade.dueSoon,
                    )
                }
                Slider(
                    value = warnDraft,
                    onValueChange = { raw ->
                        warnDraft = raw.coerceIn(20f, 65f)
                        val nextMinCrit = (((warnDraft / 5f).roundToInt() * 5).coerceIn(20, 65) + 10).coerceAtMost(90)
                        if (critDraft < nextMinCrit.toFloat()) {
                            critDraft = nextMinCrit.toFloat()
                        }
                    },
                    onValueChangeFinished = {
                        val finalWarn = ((warnDraft / 5f).roundToInt() * 5).coerceIn(20, 65)
                        val finalMinCrit = (finalWarn + 10).coerceAtMost(90)
                        val finalCrit = ((critDraft / 5f).roundToInt() * 5).coerceIn(finalMinCrit, 90)
                        warnDraft = finalWarn.toFloat()
                        critDraft = finalCrit.toFloat()
                        callbacks.onUpdateDtiThresholds(finalWarn, finalCrit)
                    },
                    valueRange = 20f..65f,
                    modifier = Modifier.testTag("settings_dti_warning_slider"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Kritik Eşik (Kırmızı)",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = "%$crit",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = vade.overdue,
                    )
                }
                Slider(
                    value = critDraft.coerceIn(minCrit.toFloat(), 90f),
                    onValueChange = { raw ->
                        critDraft = raw.coerceIn(minCrit.toFloat(), 90f)
                    },
                    onValueChangeFinished = {
                        val finalWarn = ((warnDraft / 5f).roundToInt() * 5).coerceIn(20, 65)
                        val finalMinCrit = (finalWarn + 10).coerceAtMost(90)
                        val finalCrit = ((critDraft / 5f).roundToInt() * 5).coerceIn(finalMinCrit, 90)
                        critDraft = finalCrit.toFloat()
                        callbacks.onUpdateDtiThresholds(finalWarn, finalCrit)
                    },
                    valueRange = minCrit.toFloat()..90f,
                    modifier = Modifier.testTag("settings_dti_critical_slider"),
                )
            }
        }

        item(key = "defaults_card") {
            SettingsSectionCard(
                title = "Varsayılan Hesaplama & Form Tercihleri",
                subtitle = "Yeni kayıt eklerken ve simülatör açıldığında otomatik seçilecek değerler.",
            ) {
                Text(
                    text = "Varsayılan Simülatör Stratejisi",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PayoffStrategy.entries.forEach { strat ->
                        FilterChip(
                            selected = pers.defaultSimulatorStrategy == strat,
                            onClick = { callbacks.onSelectDefaultSimulatorStrategy(strat) },
                            label = { Text(strat.titleTr) },
                            modifier = Modifier.testTag("settings_sim_strat_${strat.name.lowercase(Locale.US)}"),
                        )
                    }
                }

                Text(
                    text = "Yeni Borç Varsayılan Kategorisi",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DebtCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = pers.defaultDebtCategory == cat,
                            onClick = { callbacks.onSelectDefaultDebtCategory(cat) },
                            label = { Text(cat.shortTitleTr) },
                            modifier = Modifier.testTag("settings_default_cat_${cat.name.lowercase(Locale.US)}"),
                        )
                    }
                }

                Text(
                    text = "KKDF + BSMV (%30 Vergi) Varsayılanı",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    KkdfDefaultMode.entries.forEach { mode ->
                        FilterChip(
                            selected = pers.kkdfDefaultMode == mode,
                            onClick = { callbacks.onSelectKkdfDefaultMode(mode) },
                            label = { Text(mode.labelTr) },
                            modifier = Modifier.testTag("settings_kkdf_${mode.name.lowercase(Locale.US)}"),
                        )
                    }
                }
            }
        }

        item(key = "custom_tags_card") {
            SettingsSectionCard(
                title = "Özel Renkli Etiketler (${pers.customTags.size})",
                subtitle = "Borç ve gider formlarında hızlıca seçebileceğiniz kendi renkli etiketlerinizi oluşturun.",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = newTagName,
                        onValueChange = { newTagName = it.take(24) },
                        label = { Text("Yeni etiket adı") },
                        placeholder = { Text("Örn: Tadilat, Düğün") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_new_tag_input"),
                    )
                    Button(
                        onClick = {
                            if (newTagName.isNotBlank()) {
                                callbacks.onAddCustomTag(newTagName, newTagColor)
                                newTagName = ""
                            }
                        },
                        enabled = newTagName.isNotBlank(),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("settings_add_tag_btn"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Etiket ekle")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CustomTagColor.entries.forEach { colorOpt ->
                        val selected = newTagColor == colorOpt
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(colorOpt.lightHex))
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onBackground else Color.Transparent,
                                    shape = CircleShape,
                                )
                                .clickable { newTagColorName = colorOpt.name }
                                .testTag("tag_color_${colorOpt.name.lowercase(Locale.US)}"),
                        )
                    }
                }

                if (pers.customTags.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        pers.customTags.forEach { tag ->
                            InputChip(
                                selected = false,
                                onClick = { callbacks.onDeleteCustomTag(tag.name) },
                                label = { Text("#${tag.name}") },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(Color(tag.color.lightHex)),
                                    )
                                },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "${tag.name} etiketini sil",
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                modifier = Modifier.testTag("custom_tag_chip_${tag.name.lowercase(Locale.US)}"),
                            )
                        }
                    }
                }
            }
        }

        item(key = "favorite_institutions_card") {
            SettingsSectionCard(
                title = "Favori Banka & Kurumlar (${pers.favoriteInstitutions.size})",
                subtitle = "Yeni borç eklerken tek dokunuşla seçebileceğiniz kurum kısayolları.",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = newInstitutionName,
                        onValueChange = { newInstitutionName = it.take(36) },
                        label = { Text("Banka veya kurum ekle") },
                        placeholder = { Text("Örn: Enpara, Kuveyt Türk") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_new_inst_input"),
                    )
                    Button(
                        onClick = {
                            if (newInstitutionName.isNotBlank()) {
                                callbacks.onAddFavoriteInstitution(newInstitutionName)
                                newInstitutionName = ""
                            }
                        },
                        enabled = newInstitutionName.isNotBlank(),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("settings_add_inst_btn"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Kurum ekle")
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    pers.favoriteInstitutions.forEach { inst ->
                        InputChip(
                            selected = false,
                            onClick = { callbacks.onRemoveFavoriteInstitution(inst) },
                            label = { Text(inst) },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "$inst kurumunu kaldır",
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            modifier = Modifier.testTag("fav_inst_chip_$inst"),
                        )
                    }
                }

                OutlinedButton(
                    onClick = callbacks.onResetFavoriteInstitutions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reset_institutions_btn"),
                ) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Varsayılan Bankaları Geri Yükle")
                }
            }
        }
    }
}
