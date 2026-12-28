package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.TagCostSummary
import com.example.data.model.AnnualExpenseCategory
import com.example.data.model.AnnualExpenseEntity
import com.example.data.model.DebtCategory
import com.example.data.model.IncomeCategory
import com.example.data.model.IncomeEntity
import com.example.data.model.LedgerDirection
import com.example.data.model.PersonalLedgerEntity
import com.example.data.model.SavingsAssetEntity
import com.example.data.model.SavingsAssetGroup
import com.example.data.model.SavingsAssetType
import com.example.data.model.StockPortfolioEntity
import com.example.data.model.VaultItemEntity
import com.example.ui.LedgerFilter
import com.example.ui.VadePlanUiState
import com.example.ui.components.ArchivedDebtCard
import com.example.ui.components.CreditArchiveSectionHeader
import com.example.ui.components.DebtExchangeCard
import com.example.ui.components.DebtSummaryCard
import com.example.ui.components.EditArchivedRatesDialog
import com.example.data.model.ModuleVisibility
import com.example.ui.components.LocalMotionPrefs
import com.example.ui.components.SecondaryCurrencyTag
import com.example.ui.components.icon
import com.example.ui.components.maskedCurrency
import com.example.ui.components.vadeEntrance
import com.example.ui.components.vadePressScale
import com.example.ui.components.vadeTabTransition
import com.example.ui.components.vadeTapScale
import com.example.ui.theme.AmountBodyStyle
import com.example.ui.theme.AmountTitleStyle
import com.example.ui.theme.LocalVadeColors
import java.util.Locale

enum class FinanceSegment(val labelTr: String) {
    DEBTS("Borçlar"),
    INCOMES("Gelirler"),
    ASSETS("Varlıklar"),
    POLICIES("Sigorta"),
    PEOPLE("Kişiler"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtsScreen(
    uiState: VadePlanUiState,
    activeSegment: FinanceSegment,
    onSelectSegment: (FinanceSegment) -> Unit,
    onUpdateSearchQuery: (String) -> Unit,
    onSelectCategory: (DebtCategory?) -> Unit,
    onSelectTag: (String?) -> Unit,
    onSelectIncomeCategory: (IncomeCategory?) -> Unit,
    onSelectAssetGroup: (SavingsAssetGroup?) -> Unit,
    onSelectLedgerFilter: (LedgerFilter) -> Unit,
    onOpenDebtDetail: (Long) -> Unit,
    onAddDebt: (DebtCategory) -> Unit,
    onAddIncome: (IncomeCategory) -> Unit,
    onEditIncome: (IncomeEntity) -> Unit,
    onToggleIncomeActive: (Long, Boolean) -> Unit,
    onAddSavingsAsset: (SavingsAssetType) -> Unit,
    onEditSavingsAsset: (SavingsAssetEntity) -> Unit,
    onRefreshRates: () -> Unit,
    onUpdateDebtArchiveRates: (Long, Long?, Double?, Double?, Double?, Double?) -> Unit,
    onAddPersonalLedger: (LedgerDirection) -> Unit,
    onEditPersonalLedger: (PersonalLedgerEntity) -> Unit,
    onTogglePersonalLedgerSettled: (PersonalLedgerEntity, Boolean) -> Unit,
    onSharePersonalLedgerReminder: (PersonalLedgerEntity) -> Unit,
    assetsSubTab: AssetsSubTab = AssetsSubTab.METALS_FX,
    onSelectAssetsSubTab: (AssetsSubTab) -> Unit = {},
    onSelectStockPortfolio: (Long?) -> Unit = {},
    onAddStockPortfolio: () -> Unit = {},
    onEditStockPortfolio: (StockPortfolioEntity) -> Unit = {},
    onAddStockTransaction: () -> Unit = {},
    onOpenStockDetail: (symbol: String, portfolioId: Long?) -> Unit = { _, _ -> },
    onRefreshStockQuotes: (forceFullHistory: Boolean) -> Unit = {},
    onSelectPolicyCategory: (AnnualExpenseCategory?) -> Unit = {},
    onAddPolicy: (AnnualExpenseCategory) -> Unit = {},
    onEditPolicy: (AnnualExpenseEntity) -> Unit = {},
    onRenewPolicy: (AnnualExpenseEntity) -> Unit = {},
    onCopyVaultItem: (VaultItemEntity) -> Unit = {},
    onLinkVaultToPolicy: (AnnualExpenseEntity) -> Unit = {},
    onOpenNotificationSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val filteredActiveRemaining = if (uiState.selectedCategoryFilter == null) {
        uiState.filteredActiveDebts
            .filter { it.debt.category != DebtCategory.SUBSCRIPTION_BILL }
            .sumOf { it.remainingTotal }
    } else {
        uiState.filteredActiveDebts.sumOf { it.remainingTotal }
    }
    val hasActiveDebtFilter = uiState.selectedCategoryFilter != null ||
        !uiState.selectedTag.isNullOrBlank() ||
        uiState.searchQuery.isNotBlank()
    val debtFxLabel = if (hasActiveDebtFilter) "Filtreli Kalan Borç" else "Toplam Kalan Borç"

    var archiveExpanded by rememberSaveable { mutableStateOf(false) }
    var editingArchiveDebtId by rememberSaveable { mutableStateOf<Long?>(null) }
    val editingArchiveDebt = remember(editingArchiveDebtId, uiState.archivedDebts) {
        editingArchiveDebtId?.let { id -> uiState.archivedDebts.firstOrNull { it.debt.id == id } }
    }
    val motionPrefs = LocalMotionPrefs.current

    val archivedListToShow = uiState.filteredArchivedDebts
    val totalArchivedPaid = archivedListToShow.sumOf { dwi ->
        if (dwi.paidTotal > 0.0) dwi.paidTotal else dwi.totalPlanned
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val showStocks = uiState.personalization.moduleVisibility.showStockPortfolios
            val todayEpoch = DateUtils.todayEpochDay()
            FinanceSegmentSwitcherCard(
                activeSegment = activeSegment,
                moduleVisibility = uiState.personalization.moduleVisibility,
                debtsCount = uiState.activeDebts.size,
                incomesCount = uiState.incomes.size,
                assetsCount = uiState.savingsAssets.size + if (showStocks) uiState.allStocksSummary.openHoldingCount else 0,
                policiesCount = uiState.annualExpenses.size,
                urgentPoliciesCount = uiState.annualExpenses.count { it.isInRenewalWindow(todayEpoch) },
                peopleCount = uiState.personalLedger.count { !it.isSettled },
                onSelectSegment = onSelectSegment,
            )

            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onUpdateSearchQuery,
                placeholder = {
                    Text(
                        text = when (activeSegment) {
                            FinanceSegment.DEBTS -> "Borç, kurum veya #etiket ara..."
                            FinanceSegment.INCOMES -> "Gelir veya kaynak ara..."
                            FinanceSegment.ASSETS -> if (assetsSubTab == AssetsSubTab.STOCKS && uiState.personalization.moduleVisibility.showStockPortfolios) {
                                "Hisse kodu veya şirket adı ara (THYAO, AAPL)..."
                            } else {
                                "Altın, gümüş, mücevher veya konum ara..."
                            }
                            FinanceSegment.POLICIES -> "Poliçe, sigorta şirketi veya #etiket ara..."
                            FinanceSegment.PEOPLE -> "Kişi adı veya not ara..."
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Ara",
                    )
                },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onUpdateSearchQuery("") },
                            modifier = Modifier.testTag("finance_search_clear_btn"),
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
                    .testTag("finance_search_input"),
            )
        }

        AnimatedContent(
            targetState = activeSegment,
            transitionSpec = {
                vadeTabTransition(
                    targetIndex = targetState.ordinal,
                    initialIndex = initialState.ordinal,
                    animationsEnabled = motionPrefs.animationsEnabled,
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            label = "finance_segment_content",
        ) { segment ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("debts_screen_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (segment) {
                    FinanceSegment.INCOMES -> {
                        incomeSectionItems(
                            uiState = uiState,
                            onSelectIncomeCategory = onSelectIncomeCategory,
                            onRefreshRates = onRefreshRates,
                            onAddIncome = onAddIncome,
                            onEditIncome = onEditIncome,
                            onToggleIncomeActive = onToggleIncomeActive,
                        )
                    }

                    FinanceSegment.ASSETS -> {
                        val showStocks = uiState.personalization.moduleVisibility.showStockPortfolios
                        if (showStocks) {
                            item(key = "unified_net_assets_banner") {
                                UnifiedNetAssetsHeroBanner(
                                    totalCombinedTry = uiState.totalCombinedNetAssetsTry,
                                    metalsFxTry = uiState.totalAssetsValueTry,
                                    stocksTry = uiState.allStocksSummary.totalMarketValueTry,
                                    fx = uiState.exchangeRateState,
                                    showStocksBreakdown = true,
                                    modifier = Modifier.vadeEntrance(0),
                                )
                            }
                            item(key = "assets_subtab_switcher") {
                                AssetsSubTabSwitcher(
                                    activeSubTab = assetsSubTab,
                                    metalsCount = uiState.savingsAssets.size,
                                    stocksCount = uiState.allStocksSummary.openHoldingCount,
                                    onSelectSubTab = onSelectAssetsSubTab,
                                )
                            }
                        }
                        if (showStocks && assetsSubTab == AssetsSubTab.STOCKS) {
                            stockPortfoliosSectionItems(
                                uiState = uiState,
                                onSelectPortfolio = onSelectStockPortfolio,
                                onAddPortfolio = onAddStockPortfolio,
                                onEditPortfolio = onEditStockPortfolio,
                                onAddStockTransaction = onAddStockTransaction,
                                onOpenStockDetail = onOpenStockDetail,
                                onRefreshStockQuotes = onRefreshStockQuotes,
                            )
                        } else {
                            assetsSectionItems(
                                uiState = uiState,
                                onSelectAssetGroup = onSelectAssetGroup,
                                onRefreshRates = onRefreshRates,
                                onAddAsset = onAddSavingsAsset,
                                onEditAsset = onEditSavingsAsset,
                            )
                        }
                    }

                    FinanceSegment.POLICIES -> {
                        policiesSectionItems(
                            uiState = uiState,
                            onSelectCategory = onSelectPolicyCategory,
                            onAddPolicy = onAddPolicy,
                            onEditPolicy = onEditPolicy,
                            onRenewPolicy = onRenewPolicy,
                            onCopyVaultItem = onCopyVaultItem,
                            onLinkVaultToPolicy = onLinkVaultToPolicy,
                            onOpenNotificationSettings = onOpenNotificationSettings,
                        )
                    }

                    FinanceSegment.PEOPLE -> {
                        personalLedgerSectionItems(
                            uiState = uiState,
                            onSelectFilter = onSelectLedgerFilter,
                            onAddEntry = onAddPersonalLedger,
                            onEditEntry = onEditPersonalLedger,
                            onToggleSettled = { id, settled ->
                                uiState.personalLedger.firstOrNull { it.id == id }?.let { entry ->
                                    onTogglePersonalLedgerSettled(entry, settled)
                                }
                            },
                            onShareReminder = onSharePersonalLedgerReminder,
                            onRefreshRates = onRefreshRates,
                        )
                    }

                    FinanceSegment.DEBTS -> {
                        item(key = "debt_fx_card") {
                            DebtExchangeCard(
                                remainingDebtAmount = filteredActiveRemaining,
                                amountLabel = debtFxLabel,
                                fx = uiState.exchangeRateState,
                                onRefreshRates = onRefreshRates,
                                onAddDebt = { onAddDebt(uiState.selectedCategoryFilter ?: DebtCategory.LOAN) },
                                modifier = Modifier.vadeEntrance(0),
                            )
                        }

                        item(key = "category_filters") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                val allInteraction = remember { MutableInteractionSource() }
                                FilterChip(
                                    selected = uiState.selectedCategoryFilter == null,
                                    onClick = { onSelectCategory(null) },
                                    label = { Text("Tümü (${uiState.activeDebts.size})") },
                                    interactionSource = allInteraction,
                                    modifier = Modifier
                                        .vadeTapScale(allInteraction)
                                        .testTag("filter_cat_all"),
                                )
                                DebtCategory.entries.forEach { cat ->
                                    val count = uiState.activeDebts.count { it.debt.category == cat }
                                    val catInteraction = remember { MutableInteractionSource() }
                                    FilterChip(
                                        selected = uiState.selectedCategoryFilter == cat,
                                        onClick = { onSelectCategory(cat) },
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
                                            .testTag("filter_cat_${cat.name.lowercase(Locale.US)}"),
                                    )
                                }
                            }
                        }

                        if (uiState.availableTags.isNotEmpty()) {
                            item(key = "tag_filter_row") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    FilterChip(
                                        selected = uiState.selectedTag == null,
                                        onClick = { onSelectTag(null) },
                                        label = { Text("Tüm Etiketler") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.Tag,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp),
                                            )
                                        },
                                        modifier = Modifier.testTag("filter_tag_all"),
                                    )
                                    val customTagColorMap = remember(uiState.personalization.customTags) {
                                        uiState.personalization.customTags.associate {
                                            it.name.lowercase(Locale.ROOT) to Color(it.color.lightHex)
                                        }
                                    }
                                    uiState.availableTags.forEach { tag ->
                                        val tagDotColor = customTagColorMap[tag.lowercase(Locale.ROOT)]
                                        FilterChip(
                                            selected = uiState.selectedTag.equals(tag, ignoreCase = true),
                                            onClick = {
                                                onSelectTag(
                                                    if (uiState.selectedTag.equals(tag, ignoreCase = true)) null else tag
                                                )
                                            },
                                            leadingIcon = tagDotColor?.let { dot ->
                                                {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(8.dp)
                                                            .clip(CircleShape)
                                                            .background(dot),
                                                    )
                                                }
                                            },
                                            label = { Text("#$tag") },
                                            modifier = Modifier.testTag("filter_tag_$tag"),
                                        )
                                    }
                                }
                            }
                        }

                        uiState.tagCostSummary?.let { tagSummary ->
                            item(key = "tag_cost_summary_card") {
                                TagCostSummaryCard(
                                    summary = tagSummary,
                                    onClear = { onSelectTag(null) },
                                )
                            }
                        }

                        item(key = "debts_summary_strip") {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .vadeEntrance(1),
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surface,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            width = 1.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant,
                                            shape = MaterialTheme.shapes.large,
                                        )
                                        .padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text(
                                            text = buildString {
                                                append(uiState.selectedCategoryFilter?.titleTr ?: "Aktif Borçlar (Faturalar Hariç)")
                                                if (!uiState.selectedTag.isNullOrBlank()) {
                                                    append(" • #${uiState.selectedTag}")
                                                }
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = maskedCurrency(filteredActiveRemaining),
                                            style = AmountTitleStyle,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        SecondaryCurrencyTag(
                                            amountTry = filteredActiveRemaining,
                                            fx = uiState.exchangeRateState,
                                        )
                                    }
                                    Text(
                                        text = "${uiState.filteredActiveDebts.size} aktif plan",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        if (uiState.filteredActiveDebts.isEmpty()) {
                            item(key = "debts_empty") {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = MaterialTheme.shapes.large,
                                    color = MaterialTheme.colorScheme.surface,
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(
                                                width = 1.dp,
                                                color = MaterialTheme.colorScheme.outlineVariant,
                                                shape = MaterialTheme.shapes.large,
                                            )
                                            .padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.AccountBalanceWallet,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(44.dp),
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = when {
                                                uiState.searchQuery.isNotBlank() || uiState.selectedTag != null ->
                                                    "Arama / etiket filtresine uygun aktif borç bulunamadı"
                                                uiState.archivedDebts.isNotEmpty() ->
                                                    "Aktif borç planınız kalmadı!"
                                                else ->
                                                    "Bu kategoride aktif borç planı bulunmuyor"
                                            },
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = if (uiState.archivedDebts.isNotEmpty() && !hasActiveDebtFilter) {
                                                "Tamamladığınız kredileri aşağıdaki Kredi Arşivi bölümünden inceleyebilir veya yeni borç ekleyebilirsiniz."
                                            } else {
                                                "Yeni bir kredi, ek hesap, nakit avans, sabit fatura veya son ödeme tarihli borç ekleyebilirsiniz."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Spacer(modifier = Modifier.height(14.dp))
                                        Button(
                                            onClick = { onAddDebt(uiState.selectedCategoryFilter ?: DebtCategory.LOAN) },
                                            modifier = Modifier.testTag("debts_empty_add_btn"),
                                        ) {
                                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.size(6.dp))
                                            Text("Borç Planı Ekle")
                                        }
                                    }
                                }
                            }
                        } else {
                            items(
                                items = uiState.filteredActiveDebts,
                                key = { "debt_${it.debt.id}" },
                            ) { dwi ->
                                DebtSummaryCard(
                                    debtWithInstallments = dwi,
                                    onClick = { onOpenDebtDetail(dwi.debt.id) },
                                )
                            }
                        }

                        // Expandable Credit Archive Section below active debts
                        item(key = "credit_archive_section_header") {
                            Spacer(modifier = Modifier.height(4.dp))
                            CreditArchiveSectionHeader(
                                archivedCount = archivedListToShow.size,
                                totalArchivedPaid = totalArchivedPaid,
                                expanded = archiveExpanded,
                                onToggleExpanded = { archiveExpanded = !archiveExpanded },
                            )
                        }

                        if (archiveExpanded) {
                            if (archivedListToShow.isEmpty()) {
                                item(key = "credit_archive_empty") {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = MaterialTheme.shapes.large,
                                        color = MaterialTheme.colorScheme.surface,
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .border(
                                                    width = 1.dp,
                                                    color = MaterialTheme.colorScheme.outlineVariant,
                                                    shape = MaterialTheme.shapes.large,
                                                )
                                                .padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Text(
                                                text = if (hasActiveDebtFilter) {
                                                    "Seçili filtreye uygun arşivlenmiş kredi bulunmuyor."
                                                } else {
                                                    "Henüz arşivlenmiş kredi yok"
                                                },
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                text = "Bir kredinin tüm taksitlerini ödediğinizde otomatik olarak buraya taşınır; kapanış günündeki dolar, euro ve altın kurları kaydedilerek bugünkü kurlarla kıyaslanır.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            } else {
                                items(
                                    items = archivedListToShow,
                                    key = { "archived_debt_${it.debt.id}" },
                                ) { archivedDwi ->
                                    ArchivedDebtCard(
                                        debtWithInstallments = archivedDwi,
                                        liveFx = uiState.exchangeRateState,
                                        onOpenDetail = { onOpenDebtDetail(archivedDwi.debt.id) },
                                        onEditRates = { editingArchiveDebtId = archivedDwi.debt.id },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingArchiveDebt?.let { target ->
        EditArchivedRatesDialog(
            debtWithInstallments = target,
            liveFx = uiState.exchangeRateState,
            onDismiss = { editingArchiveDebtId = null },
            onSave = { closingDate, usd, eur, goldGram, goldQuarter ->
                onUpdateDebtArchiveRates(
                    target.debt.id,
                    closingDate,
                    usd,
                    eur,
                    goldGram,
                    goldQuarter,
                )
                editingArchiveDebtId = null
            },
        )
    }
}

@Composable
private fun FinanceSegmentSwitcherCard(
    activeSegment: FinanceSegment,
    moduleVisibility: ModuleVisibility,
    debtsCount: Int,
    incomesCount: Int,
    assetsCount: Int,
    policiesCount: Int,
    urgentPoliciesCount: Int,
    peopleCount: Int,
    onSelectSegment: (FinanceSegment) -> Unit,
) {
    val vade = LocalVadeColors.current
    val visibleSegments = remember(moduleVisibility) {
        FinanceSegment.entries.filter { seg ->
            when (seg) {
                FinanceSegment.ASSETS -> moduleVisibility.showSavingsAssets
                FinanceSegment.POLICIES -> moduleVisibility.showAnnualExpenses
                FinanceSegment.PEOPLE -> moduleVisibility.showPersonalLedger
                else -> true
            }
        }
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("finance_segment_row"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(22.dp),
                )
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            visibleSegments.forEach { segment ->
                val isSelected = activeSegment == segment
                val count = when (segment) {
                    FinanceSegment.DEBTS -> debtsCount
                    FinanceSegment.INCOMES -> incomesCount
                    FinanceSegment.ASSETS -> assetsCount
                    FinanceSegment.POLICIES -> policiesCount
                    FinanceSegment.PEOPLE -> peopleCount
                }
                val isUrgentPolicy = segment == FinanceSegment.POLICIES && urgentPoliciesCount > 0
                val icon: ImageVector = when (segment) {
                    FinanceSegment.DEBTS -> Icons.Filled.AccountBalanceWallet
                    FinanceSegment.INCOMES -> Icons.Filled.TrendingUp
                    FinanceSegment.ASSETS -> Icons.Filled.Diamond
                    FinanceSegment.POLICIES -> Icons.Filled.VerifiedUser
                    FinanceSegment.PEOPLE -> Icons.Filled.People
                }
                val accentColor: Color = when (segment) {
                    FinanceSegment.DEBTS -> MaterialTheme.colorScheme.primary
                    FinanceSegment.INCOMES -> vade.paid
                    FinanceSegment.ASSETS -> vade.dueSoon
                    FinanceSegment.POLICIES -> MaterialTheme.colorScheme.tertiary
                    FinanceSegment.PEOPLE -> vade.catCreditCard
                }
                val activeContentColor: Color = when (segment) {
                    FinanceSegment.DEBTS -> MaterialTheme.colorScheme.onPrimary
                    FinanceSegment.INCOMES -> MaterialTheme.colorScheme.onSecondary
                    FinanceSegment.ASSETS -> MaterialTheme.colorScheme.onTertiary
                    FinanceSegment.POLICIES -> MaterialTheme.colorScheme.onTertiary
                    FinanceSegment.PEOPLE -> Color.White
                }

                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) accentColor else MaterialTheme.colorScheme.surface,
                    label = "segment_bg_${segment.name}",
                )
                val borderColor by animateColorAsState(
                    targetValue = if (isSelected) accentColor else accentColor.copy(alpha = 0.25f),
                    label = "segment_border_${segment.name}",
                )
                val labelColor by animateColorAsState(
                    targetValue = if (isSelected) activeContentColor else MaterialTheme.colorScheme.onSurface,
                    label = "segment_label_${segment.name}",
                )
                val iconTint by animateColorAsState(
                    targetValue = if (isSelected) activeContentColor else accentColor,
                    label = "segment_icon_${segment.name}",
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 64.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(bgColor)
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = borderColor,
                            shape = RoundedCornerShape(16.dp),
                        )
                        .semantics { this.selected = isSelected }
                        .vadePressScale(pressedScale = 0.94f) { onSelectSegment(segment) }
                        .padding(horizontal = 2.dp, vertical = 7.dp)
                        .testTag("segment_${segment.name.lowercase(Locale.US)}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                ) {
                    Box(modifier = Modifier.size(width = 40.dp, height = 30.dp)) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) {
                                        activeContentColor.copy(alpha = 0.18f)
                                    } else {
                                        accentColor.copy(alpha = 0.13f)
                                    }
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = segment.labelTr,
                                tint = iconTint,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                        if (count > 0) {
                            Surface(
                                modifier = Modifier.align(Alignment.TopEnd),
                                shape = CircleShape,
                                color = when {
                                    isUrgentPolicy -> vade.dueSoon
                                    isSelected -> activeContentColor.copy(alpha = 0.25f)
                                    else -> accentColor.copy(alpha = 0.18f)
                                },
                            ) {
                                Text(
                                    text = if (count > 99) "99+" else count.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        isUrgentPolicy -> Color.White
                                        isSelected -> activeContentColor
                                        else -> accentColor
                                    },
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 0.dp),
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    Text(
                        text = segment.labelTr,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        color = labelColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun TagCostSummaryCard(
    summary: TagCostSummary,
    onClear: () -> Unit,
) {
    val vade = LocalVadeColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tag_cost_summary_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                    shape = MaterialTheme.shapes.large,
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Tag,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "#${summary.tag} Toplam Maliyeti",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.testTag("tag_cost_clear_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Etiket filtresini temizle",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = "Aylık Ortalama",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = maskedCurrency(summary.monthlyCost, showDecimals = false),
                        style = AmountBodyStyle,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Yıllık Tahmini",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = maskedCurrency(summary.yearlyCost, showDecimals = false),
                        style = AmountBodyStyle,
                        fontWeight = FontWeight.Bold,
                        color = vade.dueSoon,
                    )
                }
            }

            Text(
                text = "${summary.debtCount} borç/fatura · ${summary.annualExpenseCount} yıllık gider bu etikete bağlı",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
