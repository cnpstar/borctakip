package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.DecryptedVaultItem
import com.example.data.model.VaultCategory
import com.example.data.model.VaultItemEntity
import com.example.security.VaultValidator
import com.example.ui.VadePlanUiState
import com.example.ui.components.StatusPill
import com.example.ui.components.vadeEntrance
import com.example.ui.components.vadePressScale
import com.example.ui.components.vadeTapScale
import com.example.ui.theme.LocalVadeColors
import com.example.ui.theme.LocalVadeSpacing
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultHubScreen(
    uiState: VadePlanUiState,
    snackbarHostState: SnackbarHostState,
    onDecryptItem: suspend (VaultItemEntity) -> DecryptedVaultItem,
    onCopyItem: (VaultItemEntity) -> Unit,
    onShareItem: (VaultItemEntity) -> Unit,
    onToggleFavorite: (Long, Boolean) -> Unit,
    onAddVaultItem: (VaultCategory?) -> Unit,
    onEditVaultItem: (VaultItemEntity) -> Unit,
    onOpenLinkedDebt: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val scope = rememberCoroutineScope()
    val spacing = LocalVadeSpacing.current
    val vade = LocalVadeColors.current

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategoryName by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedCategory = selectedCategoryName?.let { name ->
        VaultCategory.entries.firstOrNull { it.name == name }
    }

    // Transient decrypted values held strictly in composable memory for currently revealed items only
    val revealedMap = remember { mutableStateMapOf<Long, DecryptedVaultItem>() }

    // Clear all transient plaintext from memory immediately when backgrounded or leaving Vault screen
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                revealedMap.clear()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            revealedMap.clear()
        }
    }

    val debtTitleById = remember(uiState.debts) {
        uiState.debts.associate { it.debt.id to it.debt.title }
    }
    val annualTitleById = remember(uiState.annualExpenses) {
        uiState.annualExpenses.associate { it.id to it.title }
    }

    val filteredItems = remember(uiState.vaultItems, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        uiState.vaultItems
            .filter { item ->
                val catOk = selectedCategory == null || item.category == selectedCategory
                val queryOk = q.isBlank() ||
                    item.title.lowercase().contains(q) ||
                    item.institution.lowercase().contains(q) ||
                    item.category.titleTr.lowercase().contains(q) ||
                    item.maskedPreview.lowercase().contains(q)
                catOk && queryOk
            }
            .sortedWith(
                compareByDescending<VaultItemEntity> { it.isFavorite }
                    .thenByDescending { it.updatedAtMillis },
            )
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("vault_hub_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Finansal Bilgi & IBAN Kasası",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "AES-256-GCM cihaz içi şifreli • ${uiState.vaultItems.size} kayıt",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("vault_back_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kasadan geri dön",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onAddVaultItem(selectedCategory) },
                icon = {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                    )
                },
                text = { Text("Bilgi Ekle") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("vault_fab_add"),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .testTag("vault_items_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(spacing.itemGap + 2.dp),
            ) {
                item(key = "vault_security_notice") {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_security_banner"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                    shape = MaterialTheme.shapes.large,
                                )
                                .padding(12.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(20.dp),
                            )
                            Text(
                                text = VaultValidator.SECURITY_BANNER_TR,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }

                item(key = "vault_search_bar") {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("IBAN, banka, poliçe, abone no ara...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "Kasada ara",
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.testTag("vault_search_clear_btn"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Aramayı temizle",
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vault_search_input"),
                    )
                }

                item(key = "vault_category_chips") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val allChipInteraction = remember { MutableInteractionSource() }
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategoryName = null },
                            label = { Text("Tümü (${uiState.vaultItems.size})") },
                            interactionSource = allChipInteraction,
                            modifier = Modifier
                                .vadeTapScale(allChipInteraction)
                                .testTag("vault_cat_all"),
                        )
                        VaultCategory.entries.forEach { cat ->
                            val count = uiState.vaultItems.count { it.category == cat }
                            val catInteraction = remember { MutableInteractionSource() }
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = {
                                    selectedCategoryName = if (selectedCategory == cat) null else cat.name
                                },
                                label = { Text("${cat.shortTitleTr} ($count)") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = cat.icon(),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                interactionSource = catInteraction,
                                modifier = Modifier
                                    .vadeTapScale(catInteraction)
                                    .testTag("vault_cat_${cat.name.lowercase(Locale.US)}"),
                            )
                        }
                    }
                }

                if (filteredItems.isEmpty()) {
                    item(key = "vault_empty_card") {
                        Surface(
                            shape = MaterialTheme.shapes.extraLarge,
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        width = 1.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                        shape = MaterialTheme.shapes.extraLarge,
                                    )
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(44.dp),
                                )
                                Text(
                                    text = if (uiState.vaultItems.isEmpty()) {
                                        "Finansal Bilgi & IBAN Kasanız Hazır"
                                    } else {
                                        "Arama / filtreye uygun kayıt bulunamadı"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "IBAN numaralarınızı, banka müşteri numaralarınızı, sigorta poliçelerinizi ve elektrik/su/doğalgaz abone numaralarınızı şifreli saklayın; tek dokunuşla kopyalayın veya paylaşın.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Button(
                                    onClick = { onAddVaultItem(selectedCategory ?: VaultCategory.IBAN_BANK) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("vault_empty_add_btn"),
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("İlk Bilgiyi Ekle (Örn: IBAN)")
                                }
                            }
                        }
                    }
                } else {
                    items(
                        items = filteredItems,
                        key = { "vault_item_${it.id}" },
                    ) { entity ->
                        val decrypted = revealedMap[entity.id]
                        val linkedDebtTitle = entity.linkedDebtId?.let { debtTitleById[it] }
                        val linkedAnnualTitle = entity.linkedAnnualExpenseId?.let { annualTitleById[it] }

                        VaultItemCard(
                            entity = entity,
                            decrypted = decrypted,
                            linkedDebtTitle = linkedDebtTitle,
                            linkedAnnualTitle = linkedAnnualTitle,
                            onToggleReveal = {
                                if (revealedMap.containsKey(entity.id)) {
                                    revealedMap.remove(entity.id)
                                } else {
                                    scope.launch {
                                        revealedMap[entity.id] = onDecryptItem(entity)
                                    }
                                }
                            },
                            onCopy = { onCopyItem(entity) },
                            onShare = { onShareItem(entity) },
                            onToggleFavorite = { onToggleFavorite(entity.id, !entity.isFavorite) },
                            onEdit = {
                                revealedMap.remove(entity.id)
                                onEditVaultItem(entity)
                            },
                            onOpenLinkedDebt = entity.linkedDebtId?.let { dId ->
                                { onOpenLinkedDebt(dId) }
                            },
                            accentColor = entity.category.accentColor(
                                primary = MaterialTheme.colorScheme.primary,
                                paid = vade.paid,
                                dueSoon = vade.dueSoon,
                                cardAccent = vade.catCreditCard,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultItemCard(
    entity: VaultItemEntity,
    decrypted: DecryptedVaultItem?,
    linkedDebtTitle: String?,
    linkedAnnualTitle: String?,
    accentColor: Color,
    onToggleReveal: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onOpenLinkedDebt: (() -> Unit)?,
) {
    val isRevealed = decrypted != null
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .vadeEntrance(0)
            .testTag("vault_item_card_${entity.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = if (entity.isFavorite) accentColor.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.large,
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = entity.category.icon(),
                        contentDescription = entity.category.titleTr,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = entity.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        StatusPill(
                            text = entity.category.shortTitleTr,
                            containerColor = accentColor.copy(alpha = 0.14f),
                            contentColor = accentColor,
                        )
                    }
                    if (entity.institution.isNotBlank()) {
                        Text(
                            text = entity.institution,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.testTag("vault_fav_${entity.id}"),
                ) {
                    Icon(
                        imageVector = if (entity.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        contentDescription = if (entity.isFavorite) "Favoriden çıkar" else "Favoriye ekle",
                        tint = if (entity.isFavorite) LocalVadeColors.current.dueSoon else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Masked preview or explicitly revealed decrypted value
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val revealed = if (isRevealed) decrypted else null
                    Text(
                        text = if (revealed != null) {
                            revealed.primaryValue.ifBlank { entity.maskedPreview }
                        } else {
                            entity.maskedPreview.ifBlank { "•••• ••••" }
                        },
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("vault_value_${entity.id}"),
                    )
                    AnimatedVisibility(visible = revealed != null) {
                        if (revealed != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                if (revealed.secondaryValue.isNotBlank()) {
                                    Text(
                                        text = "${entity.category.secondaryLabelTr}: ${revealed.secondaryValue}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (revealed.notes.isNotBlank()) {
                                    Text(
                                        text = revealed.notes,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Linked Debt / Annual Expense chip if present
            if (!linkedDebtTitle.isNullOrBlank() || !linkedAnnualTitle.isNullOrBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!linkedDebtTitle.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .then(
                                    if (onOpenLinkedDebt != null) Modifier.vadePressScale(pressedScale = 0.95f, onClick = onOpenLinkedDebt)
                                    else Modifier
                                ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Link,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "Borç: $linkedDebtTitle",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    if (!linkedAnnualTitle.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VerifiedUser,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "Poliçe: $linkedAnnualTitle",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // Action row — all 48.dp touch targets via IconButton
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    val revealInteraction = remember { MutableInteractionSource() }
                    val copyInteraction = remember { MutableInteractionSource() }
                    val shareInteraction = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = onToggleReveal,
                        interactionSource = revealInteraction,
                        modifier = Modifier
                            .vadeTapScale(revealInteraction)
                            .testTag("vault_reveal_${entity.id}"),
                    ) {
                        Icon(
                            imageVector = if (isRevealed) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (isRevealed) "Değeri gizle" else "Değeri göster",
                            tint = if (isRevealed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = onCopy,
                        interactionSource = copyInteraction,
                        modifier = Modifier
                            .vadeTapScale(copyInteraction)
                            .testTag("vault_copy_${entity.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Panoya hassas kopyala",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(
                        onClick = onShare,
                        interactionSource = shareInteraction,
                        modifier = Modifier
                            .vadeTapScale(shareInteraction)
                            .testTag("vault_share_${entity.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = "Paylaş",
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
                val editInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = onEdit,
                    interactionSource = editInteraction,
                    modifier = Modifier
                        .vadeTapScale(editInteraction)
                        .testTag("vault_edit_${entity.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Kasa kaydını düzenle",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

fun VaultCategory.icon(): ImageVector = when (this) {
    VaultCategory.IBAN_BANK -> Icons.Filled.AccountBalance
    VaultCategory.CUSTOMER_NUMBER -> Icons.Filled.Badge
    VaultCategory.INSURANCE_POLICY -> Icons.Filled.VerifiedUser
    VaultCategory.UTILITY_SUBSCRIBER -> Icons.Filled.ElectricBolt
    VaultCategory.VEHICLE_TAX_OFFICIAL -> Icons.Filled.Gavel
    VaultCategory.OTHER -> Icons.Filled.FolderShared
}

private fun VaultCategory.accentColor(
    primary: Color,
    paid: Color,
    dueSoon: Color,
    cardAccent: Color,
): Color = when (this) {
    VaultCategory.IBAN_BANK -> primary
    VaultCategory.CUSTOMER_NUMBER -> paid
    VaultCategory.INSURANCE_POLICY -> dueSoon
    VaultCategory.UTILITY_SUBSCRIBER -> cardAccent
    VaultCategory.VEHICLE_TAX_OFFICIAL -> primary
    VaultCategory.OTHER -> paid
}
