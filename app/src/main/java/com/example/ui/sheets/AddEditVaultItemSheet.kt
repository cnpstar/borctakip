package com.example.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AnnualExpenseEntity
import com.example.data.model.DebtWithInstallments
import com.example.data.model.DecryptedVaultItem
import com.example.data.model.VaultCategory
import com.example.data.model.VaultItemEntity
import com.example.security.VaultValidator
import com.example.ui.components.LocalMotionPrefs
import com.example.ui.components.vadeTapScale
import com.example.ui.screens.icon
import com.example.ui.theme.LocalVadeColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditVaultItemSheet(
    existingEntity: VaultItemEntity?,
    initialCategory: VaultCategory = VaultCategory.IBAN_BANK,
    initialLinkedDebtId: Long? = null,
    initialLinkedAnnualExpenseId: Long? = null,
    debts: List<DebtWithInstallments>,
    annualExpenses: List<AnnualExpenseEntity>,
    favoriteInstitutions: List<String>,
    onDecryptExisting: suspend (VaultItemEntity) -> DecryptedVaultItem,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        category: VaultCategory,
        institution: String,
        primaryValue: String,
        secondaryValue: String,
        notes: String,
        linkedDebtId: Long?,
        linkedAnnualExpenseId: Long?,
        isFavorite: Boolean,
    ) -> Unit,
    onDelete: ((Long) -> Unit)? = null,
) {
    val vade = LocalVadeColors.current
    val motionPrefs = LocalMotionPrefs.current
    val haptic = LocalHapticFeedback.current
    val isEditing = existingEntity != null

    var title by remember(existingEntity?.id) { mutableStateOf(existingEntity?.title ?: "") }
    var category by remember(existingEntity?.id) {
        mutableStateOf(existingEntity?.category ?: initialCategory)
    }
    var institution by remember(existingEntity?.id) {
        mutableStateOf(existingEntity?.institution ?: "")
    }
    var primaryValue by remember(existingEntity?.id) { mutableStateOf("") }
    var secondaryValue by remember(existingEntity?.id) { mutableStateOf("") }
    var notes by remember(existingEntity?.id) { mutableStateOf("") }
    var initialPrimaryValue by remember(existingEntity?.id) { mutableStateOf("") }
    var initialSecondaryValue by remember(existingEntity?.id) { mutableStateOf("") }
    var initialNotes by remember(existingEntity?.id) { mutableStateOf("") }
    var linkedDebtId by remember(existingEntity?.id) {
        mutableStateOf(existingEntity?.linkedDebtId ?: initialLinkedDebtId)
    }
    var linkedAnnualExpenseId by remember(existingEntity?.id) {
        mutableStateOf(existingEntity?.linkedAnnualExpenseId ?: initialLinkedAnnualExpenseId)
    }
    var isFavorite by remember(existingEntity?.id) {
        mutableStateOf(existingEntity?.isFavorite ?: false)
    }
    var decryptedLoaded by remember(existingEntity?.id) { mutableStateOf(existingEntity == null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showDiscardDialog by remember { mutableStateOf(false) }

    LaunchedEffect(existingEntity?.id) {
        if (existingEntity != null) {
            val dec = onDecryptExisting(existingEntity)
            primaryValue = dec.primaryValue
            secondaryValue = dec.secondaryValue
            notes = dec.notes
            initialPrimaryValue = dec.primaryValue
            initialSecondaryValue = dec.secondaryValue
            initialNotes = dec.notes
            decryptedLoaded = true
        }
    }

    val hasUnsavedChanges = if (existingEntity == null) {
        title.isNotBlank() ||
            institution.isNotBlank() ||
            primaryValue.isNotBlank() ||
            secondaryValue.isNotBlank() ||
            notes.isNotBlank() ||
            linkedDebtId != initialLinkedDebtId ||
            linkedAnnualExpenseId != initialLinkedAnnualExpenseId ||
            isFavorite
    } else {
        title != existingEntity.title ||
            category != existingEntity.category ||
            institution != existingEntity.institution ||
            (decryptedLoaded && (primaryValue != initialPrimaryValue || secondaryValue != initialSecondaryValue || notes != initialNotes)) ||
            linkedDebtId != existingEntity.linkedDebtId ||
            linkedAnnualExpenseId != existingEntity.linkedAnnualExpenseId ||
            isFavorite != existingEntity.isFavorite
    }

    val requestClose: () -> Unit = {
        if (hasUnsavedChanges) showDiscardDialog = true else onDismiss()
    }

    val sheetState = rememberGuardedModalSheetState(
        hasUnsavedChanges = hasUnsavedChanges,
        onRequestConfirmDiscard = { showDiscardDialog = true },
    )

    val secretKeywordWarning = remember(title, institution, primaryValue, secondaryValue, notes) {
        VaultValidator.detectForbiddenSecretKeywords(title, institution, primaryValue, secondaryValue, notes)
    }
    val ibanValidation = remember(category, primaryValue) {
        if (category == VaultCategory.IBAN_BANK && primaryValue.isNotBlank()) {
            VaultValidator.validateIban(primaryValue)
        } else {
            null
        }
    }

    ModalBottomSheet(
        onDismissRequest = requestClose,
        sheetState = sheetState,
        dragHandle = null,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        BackHandler(enabled = hasUnsavedChanges) {
            showDiscardDialog = true
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            SheetDeliberateDragHandle(onRequestDismiss = requestClose)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .preventSheetScrollDismiss()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 6.dp)
                    .testTag("add_edit_vault_sheet"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            Text(
                text = if (isEditing) "Kasa Kaydını Düzenle" else "Kasaya Finansal Bilgi Ekle",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            // Fixed top security banner (mandatory)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = vade.dueSoonContainer.copy(alpha = 0.65f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vault_form_security_banner"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, vade.dueSoon.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = vade.dueSoon,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(18.dp),
                    )
                    Text(
                        text = VaultValidator.SECURITY_BANNER_TR,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            // Live forbidden keyword warning banner
            if (secretKeywordWarning != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = vade.overdueContainer.copy(alpha = 0.75f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_forbidden_keyword_warning"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, vade.overdue.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WarningAmber,
                            contentDescription = "Güvenlik uyarısı",
                            tint = vade.overdue,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = secretKeywordWarning,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = vade.overdue,
                        )
                    }
                }
            }

            // Category picker
            Text(
                text = "Kategori",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VaultCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.shortTitleTr) },
                        leadingIcon = {
                            Icon(
                                imageVector = cat.icon(),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        modifier = Modifier.testTag("vault_form_cat_${cat.name.lowercase(Locale.US)}"),
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    errorMessage = null
                },
                label = { Text("Başlık *") },
                placeholder = { Text("Örn: Maaş Hesabı IBAN, Kasko Poliçem") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vault_title_input"),
            )

            OutlinedTextField(
                value = institution,
                onValueChange = { institution = it },
                label = { Text("Kurum / Banka / Sigorta Şirketi") },
                placeholder = { Text("Örn: Garanti BBVA, Allianz, BEDAŞ") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vault_institution_input"),
            )

            if (favoriteInstitutions.isNotEmpty() && (category == VaultCategory.IBAN_BANK || category == VaultCategory.CUSTOMER_NUMBER)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    favoriteInstitutions.take(10).forEach { inst ->
                        FilterChip(
                            selected = institution.equals(inst, ignoreCase = true),
                            onClick = { institution = inst },
                            label = { Text(inst) },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = primaryValue,
                onValueChange = { raw ->
                    primaryValue = if (category == VaultCategory.IBAN_BANK) {
                        VaultValidator.formatIban(raw)
                    } else {
                        raw
                    }
                    errorMessage = null
                },
                enabled = decryptedLoaded,
                label = { Text("${category.primaryLabelTr} *") },
                placeholder = { Text(category.primaryPlaceholderTr) },
                singleLine = category == VaultCategory.IBAN_BANK,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vault_primary_input"),
            )

            // Live IBAN Mod-97 status indicator
            ibanValidation?.let { res ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.testTag("vault_iban_status"),
                ) {
                    Icon(
                        imageVector = if (res.isValid) Icons.Filled.CheckCircle else Icons.Filled.WarningAmber,
                        contentDescription = null,
                        tint = if (res.isValid) vade.paid else vade.dueSoon,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = res.warningMessageTr ?: if (res.isTurkishIban) {
                            "TR IBAN (Mod-97) doğrulandı"
                        } else {
                            "IBAN formatı geçerli"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (res.isValid) vade.paid else vade.dueSoon,
                    )
                }
            }

            OutlinedTextField(
                value = secondaryValue,
                onValueChange = { secondaryValue = it },
                enabled = decryptedLoaded,
                label = { Text(category.secondaryLabelTr) },
                placeholder = { Text(category.secondaryPlaceholderTr) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vault_secondary_input"),
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                enabled = decryptedLoaded,
                label = { Text("Şifreli Not (Opsiyonel)") },
                placeholder = { Text("Şube, ek açıklama vb. (Şifre/PIN girmeyiniz)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vault_notes_input"),
            )

            // Optional link to an existing Debt
            if (debts.isNotEmpty()) {
                Text(
                    text = "İlişkili Borç / Fatura (Opsiyonel)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(
                        selected = linkedDebtId == null,
                        onClick = { linkedDebtId = null },
                        label = { Text("Bağlantı Yok") },
                    )
                    debts.take(15).forEach { dwi ->
                        FilterChip(
                            selected = linkedDebtId == dwi.debt.id,
                            onClick = {
                                linkedDebtId = if (linkedDebtId == dwi.debt.id) null else dwi.debt.id
                            },
                            label = { Text(dwi.debt.title) },
                        )
                    }
                }
            }

            // Optional link to an existing Annual Expense / Policy
            if (annualExpenses.isNotEmpty()) {
                Text(
                    text = "İlişkili Poliçe / Yıllık Gider (Opsiyonel)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(
                        selected = linkedAnnualExpenseId == null,
                        onClick = { linkedAnnualExpenseId = null },
                        label = { Text("Bağlantı Yok") },
                    )
                    annualExpenses.take(15).forEach { exp ->
                        FilterChip(
                            selected = linkedAnnualExpenseId == exp.id,
                            onClick = {
                                linkedAnnualExpenseId = if (linkedAnnualExpenseId == exp.id) null else exp.id
                            },
                            label = { Text(exp.title) },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Favorilere Sabitle",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Kasa listesinin en üstünde gösterilir",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = isFavorite,
                    onCheckedChange = { isFavorite = it },
                    modifier = Modifier.testTag("vault_favorite_switch"),
                )
            }

            errorMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val saveInteraction = remember { MutableInteractionSource() }
                val deleteInteraction = remember { MutableInteractionSource() }
                if (isEditing && onDelete != null) {
                    OutlinedButton(
                        onClick = {
                            if (motionPrefs.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            showDeleteConfirm = true
                        },
                        interactionSource = deleteInteraction,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        modifier = Modifier
                            .height(50.dp)
                            .vadeTapScale(deleteInteraction, pressedScale = 0.94f)
                            .testTag("vault_delete_btn"),
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Sil", modifier = Modifier.size(18.dp))
                    }
                }
                Button(
                    onClick = {
                        if (motionPrefs.hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        when {
                            title.trim().isBlank() -> errorMessage = "Lütfen bir başlık girin."
                            primaryValue.trim().isBlank() -> errorMessage = "Lütfen ${category.primaryLabelTr} bilgisini girin."
                            else -> onSave(
                                title.trim(),
                                category,
                                institution.trim(),
                                primaryValue.trim(),
                                secondaryValue.trim(),
                                notes.trim(),
                                linkedDebtId,
                                linkedAnnualExpenseId,
                                isFavorite,
                            )
                        }
                    },
                    enabled = decryptedLoaded,
                    interactionSource = saveInteraction,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .vadeTapScale(saveInteraction, pressedScale = 0.96f)
                        .testTag("vault_save_btn"),
                ) {
                    Text(
                        text = if (isEditing) "Şifreli Güncelle" else "Kasaya Şifreli Kaydet",
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

    if (showDiscardDialog) {
        UnsavedChangesConfirmDialog(
            onStay = { showDiscardDialog = false },
            onDiscard = {
                showDiscardDialog = false
                onDismiss()
            },
        )
    }

    if (showDeleteConfirm && existingEntity != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Kasa Kaydını Sil") },
            text = { Text("\"${existingEntity.title}\" kaydı kalıcı olarak silinecek. Devam etmek istiyor musunuz?") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(existingEntity.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Sil")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Vazgeç")
                }
            },
        )
    }
}
