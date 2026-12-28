package com.example.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.InterestCalculator
import com.example.data.SmartDebtParser
import com.example.data.SmartEntryKind
import com.example.data.SmartParsedEntry
import com.example.data.model.DebtCategory
import com.example.data.model.PlanType
import com.example.ui.components.LocalMotionPrefs
import com.example.ui.components.StatusPill
import com.example.ui.components.maskedCurrency
import com.example.ui.components.vadeTapScale
import com.example.ui.theme.AmountTitleStyle
import com.example.ui.theme.LocalVadeColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SmartQuickAddSheet(
    onDismiss: () -> Unit,
    onInstantSave: (SmartParsedEntry) -> Unit,
    onOpenDetailedDebt: (DebtCategory) -> Unit,
) {
    val vade = LocalVadeColors.current
    val motionPrefs = LocalMotionPrefs.current
    val haptic = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var inputText by rememberSaveable { mutableStateOf("") }
    val parsed = remember(inputText) { SmartDebtParser.parse(inputText) }

    val examples = remember {
        listOf(
            "Akbank kredi 60.000 12 taksit %3,49",
            "Kasko 18.000 6 taksit",
            "Garanti kart 14.500 25inde",
            "Netflix 229 her ay",
            "Ahmet'e 2.500 borç",
        )
    }

    val saveInteraction = remember { MutableInteractionSource() }
    val detailInteraction = remember { MutableInteractionSource() }

    BackHandler(onBack = onDismiss)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            SheetDeliberateDragHandle(onRequestDismiss = onDismiss)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .navigationBarsPadding()
                    .preventSheetScrollDismiss()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "Akıllı Hızlı Ekle",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Doğal Türkçe yaz, anında ayrıştıralım (%100 çevrimdışı)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("smart_quick_add_close_btn"),
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Kapat")
                }
            }

            // Input
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                label = { Text("Ne eklemek istiyorsun?") },
                placeholder = { Text("Örn: Garanti kart 14.500 25inde") },
                minLines = 2,
                maxLines = 4,
                trailingIcon = {
                    if (inputText.isNotEmpty()) {
                        IconButton(onClick = { inputText = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Temizle")
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("smart_quick_add_input"),
            )

            // Example chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Tek dokunuşla örnek dene",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    examples.forEachIndexed { idx, sample ->
                        val chipInteraction = remember { MutableInteractionSource() }
                        SuggestionChip(
                            onClick = {
                                if (motionPrefs.hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                inputText = sample
                            },
                            label = {
                                Text(
                                    text = sample,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            interactionSource = chipInteraction,
                            modifier = Modifier
                                .vadeTapScale(chipInteraction)
                                .testTag("smart_example_chip_$idx"),
                        )
                    }
                }
            }

            // Live preview
            AnimatedVisibility(
                visible = parsed != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                parsed?.let { entry ->
                    SmartParsedPreviewCard(entry = entry)
                }
            }

            // Helpful hint if user typed something but no valid amount parsed yet
            AnimatedVisibility(
                visible = inputText.isNotBlank() && parsed == null,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(vade.dueSoonContainer.copy(alpha = 0.5f))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = vade.dueSoon,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Tutar eklemeyi deneyin — örn: 14.500, 60bin veya 229",
                        style = MaterialTheme.typography.bodySmall,
                        color = vade.dueSoon,
                    )
                }
            }

            // Action buttons
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val target = parsed ?: return@Button
                        if (motionPrefs.hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onInstantSave(target)
                    },
                    enabled = parsed != null,
                    interactionSource = saveInteraction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .vadeTapScale(saveInteraction)
                        .testTag("smart_quick_add_save_btn"),
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Anında Kaydet",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }

                OutlinedButton(
                    onClick = {
                        onOpenDetailedDebt(parsed?.debtCategory ?: DebtCategory.LOAN)
                    },
                    interactionSource = detailInteraction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .vadeTapScale(detailInteraction)
                        .testTag("smart_quick_add_detail_btn"),
                ) {
                    Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Detaylı Form")
                }
            }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmartParsedPreviewCard(entry: SmartParsedEntry) {
    val vade = LocalVadeColors.current
    val kindLabel = when (entry.kind) {
        SmartEntryKind.DEBT -> "Borç"
        SmartEntryKind.INCOME -> "Gelir"
        SmartEntryKind.PERSONAL_LEDGER -> "Kişisel Cari"
        SmartEntryKind.POLICY -> "Sigorta Poliçesi"
    }
    val kindBg = when (entry.kind) {
        SmartEntryKind.DEBT -> vade.overdueContainer
        SmartEntryKind.INCOME -> vade.paidContainer
        SmartEntryKind.PERSONAL_LEDGER -> MaterialTheme.colorScheme.secondaryContainer
        SmartEntryKind.POLICY -> MaterialTheme.colorScheme.tertiaryContainer
    }
    val kindFg = when (entry.kind) {
        SmartEntryKind.DEBT -> vade.overdue
        SmartEntryKind.INCOME -> vade.paid
        SmartEntryKind.PERSONAL_LEDGER -> MaterialTheme.colorScheme.onSecondaryContainer
        SmartEntryKind.POLICY -> MaterialTheme.colorScheme.onTertiaryContainer
    }
    val categoryLabel = when (entry.kind) {
        SmartEntryKind.DEBT -> entry.debtCategory.titleTr
        SmartEntryKind.INCOME -> entry.incomeCategory.titleTr
        SmartEntryKind.PERSONAL_LEDGER -> entry.ledgerDirection.titleTr
        SmartEntryKind.POLICY -> entry.policyCategory.shortTitleTr
    }
    val planLabel = when {
        entry.kind == SmartEntryKind.INCOME -> entry.incomeFrequency.titleTr
        entry.kind == SmartEntryKind.POLICY -> if (entry.installmentCount > 1) "${entry.installmentCount} Taksit" else "Peşin"
        entry.kind == SmartEntryKind.DEBT && entry.planType == PlanType.INSTALLMENT -> "${entry.installmentCount} Taksit"
        entry.kind == SmartEntryKind.DEBT && entry.planType == PlanType.MONTHLY_RECURRING -> "Aylık Döngü"
        entry.kind == SmartEntryKind.DEBT -> "Tek Ödeme"
        else -> null
    }
    val entityLabel = when {
        entry.kind == SmartEntryKind.PERSONAL_LEDGER && entry.personName.isNotBlank() -> entry.personName
        entry.institution.isNotBlank() -> entry.institution
        else -> null
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                shape = RoundedCornerShape(18.dp),
            )
            .padding(14.dp)
            .testTag("smart_parsed_preview_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Anlık Ayrıştırma Önizlemesi",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = maskedCurrency(entry.amount),
                style = AmountTitleStyle,
                color = if (entry.kind == SmartEntryKind.INCOME) vade.paid else MaterialTheme.colorScheme.onSurface,
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StatusPill(text = kindLabel, containerColor = kindBg, contentColor = kindFg)
            StatusPill(
                text = categoryLabel,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            entityLabel?.let {
                StatusPill(
                    text = it,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            planLabel?.let {
                StatusPill(
                    text = it,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            if (entry.kind == SmartEntryKind.DEBT && entry.monthlyInterestRate > 0.0) {
                StatusPill(
                    text = "${InterestCalculator.formatPercent(entry.monthlyInterestRate)}/ay",
                    containerColor = vade.dueSoonContainer,
                    contentColor = vade.dueSoon,
                )
            }
            if (entry.kind == SmartEntryKind.POLICY) {
                StatusPill(
                    text = "Uyarı: ${entry.policyCategory.legalRenewalWindowDays}g önce",
                    containerColor = vade.dueSoonContainer,
                    contentColor = vade.dueSoon,
                )
            }
            StatusPill(
                text = if (entry.kind == SmartEntryKind.POLICY) {
                    "Bitiş: ${DateUtils.formatDateShort(entry.dueDateEpochDay)}"
                } else {
                    "Vade: ${DateUtils.formatDateShort(entry.dueDateEpochDay)}"
                },
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (entry.confidenceNoteTr.isNotBlank()) {
            Text(
                text = entry.confidenceNoteTr,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
