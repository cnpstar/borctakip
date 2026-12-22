package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DateUtils
import com.example.data.FinancialHealthReport
import com.example.data.YearMonthKey
import com.example.data.network.AiAdviceFocus
import com.example.data.network.AiFinancialReport
import com.example.data.network.GeminiFinancialService
import com.example.ui.AiAdvisorUiState
import com.example.ui.CategoryBreakdownItem
import com.example.ui.MonthlyReportData
import com.example.ui.MonthlyTrendPoint
import com.example.ui.SavedAiAnalysisItem
import com.example.ui.VadePlanUiState
import com.example.ui.components.FinancialMilestonesCard
import com.example.ui.components.LocalMotionPrefs
import com.example.ui.components.LocalPrivacyMode
import com.example.ui.components.MonthNavigatorBar
import com.example.ui.components.StatusPill
import com.example.ui.components.accentColor
import com.example.ui.components.maskedCompactCurrency
import com.example.ui.components.maskedCurrency
import com.example.ui.components.vadeEntrance
import com.example.ui.components.vadePressScale
import com.example.ui.components.vadeTabTransition
import com.example.ui.components.vadeTapScale
import com.example.ui.theme.AmountBodyStyle
import com.example.ui.theme.AmountTitleStyle
import com.example.ui.theme.LocalVadeColors
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Person
import com.example.data.local.GeminiRiskProfile
import com.example.data.model.ExchangeRateState
import com.example.ui.components.GeminiPersonalProfileDialog
import com.example.ui.components.LocalDisplayFormat
import com.example.ui.components.SecondaryCurrencyTag
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ReportsSubTab {
    OVERVIEW,
    ANALYSES,
}

@Composable
fun ReportsScreen(
    uiState: VadePlanUiState,
    onShiftReportMonth: (Int) -> Unit,
    onSelectReportMonth: (YearMonthKey) -> Unit,
    onShareReport: (MonthlyReportData) -> Unit,
    onOpenDebtDetail: (Long) -> Unit,
    onOpenIncomes: () -> Unit,
    onSelectAiFocus: (AiAdviceFocus) -> Unit,
    onSelectGeminiModel: (String) -> Unit,
    onSaveGeminiUserProfile: (String, GeminiRiskProfile) -> Unit,
    onGenerateAiAnalysis: () -> Unit,
    onDeleteAiAnalysis: (Long) -> Unit,
    onOpenAiSettings: () -> Unit,
    onOpenGeminiGuide: () -> Unit,
    onExportPdfReport: (MonthlyReportData) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val report = uiState.monthlyReport
    val showAiAdvisor = uiState.personalization.moduleVisibility.showAiAdvisor
    var activeSubTab by rememberSaveable { mutableStateOf(ReportsSubTab.OVERVIEW) }
    val effectiveSubTab = if (showAiAdvisor) activeSubTab else ReportsSubTab.OVERVIEW
    var expandedAnalysisId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deletingAnalysisId by rememberSaveable { mutableStateOf<Long?>(null) }
    val deletingAnalysis = remember(deletingAnalysisId, uiState.aiAnalysisHistory) {
        deletingAnalysisId?.let { id -> uiState.aiAnalysisHistory.firstOrNull { it.id == id } }
    }
    var showPersonalProfileDialog by rememberSaveable { mutableStateOf(false) }
    val motionPrefs = LocalMotionPrefs.current

    Column(modifier = modifier.fillMaxSize()) {
        if (showAiAdvisor) {
            Box(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)) {
                ReportsSubTabBar(
                    activeTab = effectiveSubTab,
                    historyCount = uiState.aiAnalysisHistory.size,
                    onSelectTab = { activeSubTab = it },
                )
            }
        }

        AnimatedContent(
            targetState = effectiveSubTab,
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
            label = "reports_subtab_content",
        ) { subTab ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("reports_screen_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (subTab == ReportsSubTab.ANALYSES) {
                    item(key = "analyses_info_banner") {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .vadeEntrance(0),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        width = 1.dp,
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                        shape = MaterialTheme.shapes.large,
                                    )
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Analiz Geçmişi & AI Hafızası",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Oluşturduğunuz her rapor tarih ve saatiyle burada saklanır. Yeni analiz oluşturduğunuzda Gemini son 3 analizinizi kıyaslayarak gelişiminizi değerlendirir.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.aiAnalysisHistory.isEmpty()) {
                        item(key = "analyses_empty_state") {
                            Surface(
                                shape = MaterialTheme.shapes.extraLarge,
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("analyses_empty_card"),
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
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(28.dp),
                                        )
                                    }
                                    Text(
                                        text = "Henüz Kayıtlı Analiz Yok",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "Rapor & Danışman sekmesinden ilk finansal analizinizi oluşturduğunuzda tüm geçmişiniz tarih ve saat sırasıyla burada listelenir.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Button(
                                        onClick = {
                                            activeSubTab = ReportsSubTab.OVERVIEW
                                            if (uiState.geminiPreferences.hasApiKey) {
                                                onGenerateAiAnalysis()
                                            } else {
                                                onOpenAiSettings()
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("analyses_empty_generate_btn"),
                                        shape = MaterialTheme.shapes.medium,
                                    ) {
                                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            if (uiState.geminiPreferences.hasApiKey) "İlk Analizi Oluştur"
                                            else "Ayarlar'dan API Anahtarı Ekle"
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        val defaultExpandedId = expandedAnalysisId ?: uiState.aiAnalysisHistory.first().id
                        items(
                            items = uiState.aiAnalysisHistory,
                            key = { "ai_history_${it.id}" },
                        ) { savedItem ->
                            val isExpanded = defaultExpandedId == savedItem.id
                            SavedAiAnalysisHistoryCard(
                                item = savedItem,
                                isExpanded = isExpanded,
                                onToggleExpand = {
                                    expandedAnalysisId = if (isExpanded) -1L else savedItem.id
                                },
                                onRequestDelete = { deletingAnalysisId = savedItem.id },
                            )
                        }
                    }
                } else {
                    item(key = "report_month_nav") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            MonthNavigatorBar(
                                yearMonth = report.yearMonth,
                                onPrevious = { onShiftReportMonth(-1) },
                                onNext = { onShiftReportMonth(1) },
                                onJumpToToday = {
                                    onSelectReportMonth(
                                        DateUtils.currentBillingYearMonth(
                                            mode = uiState.personalization.billingCycleMode,
                                            paydayOfMonth = uiState.paydayBuffer.paydayOfMonth,
                                        )
                                    )
                                },
                            )
                            if (report.periodRange.isPaydayCycle) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    StatusPill(
                                        text = "Maaş Dönemi: ${report.periodRange.labelTr}",
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                            }
                        }
                    }

                    if (showAiAdvisor) {
                        item(key = "report_ai_advisor_card") {
                            GeminiFinancialAdvisorCard(
                                uiState = uiState,
                                onSelectFocus = onSelectAiFocus,
                                onSelectModel = onSelectGeminiModel,
                                onGenerate = onGenerateAiAnalysis,
                                onOpenHistory = { activeSubTab = ReportsSubTab.ANALYSES },
                                onOpenPersonalProfile = { showPersonalProfileDialog = true },
                                onOpenSettings = onOpenAiSettings,
                                onOpenGuide = onOpenGeminiGuide,
                            )
                        }
                    }

                    item(key = "report_health_score_card") {
                        FinancialHealthScoreCard(
                            health = uiState.financialHealth,
                        )
                    }

                    item(key = "report_milestones_card") {
                        FinancialMilestonesCard(summary = uiState.milestones)
                    }

                    item(key = "report_cashflow_card") {
                        MonthlyCashFlowCard(
                            report = report,
                            dtiWarningPercent = uiState.personalization.dtiWarningPercent,
                            dtiCriticalPercent = uiState.personalization.dtiCriticalPercent,
                            onOpenIncomes = onOpenIncomes,
                        )
                    }

                    item(key = "report_summary_card") {
                        MonthlySummaryHeroCard(
                            report = report,
                            exchangeRateState = uiState.exchangeRateState,
                            onShare = { onShareReport(report) },
                            onExportPdf = { onExportPdfReport(report) },
                        )
                    }

                    item(key = "six_month_trend") {
                        SixMonthProjectionCard(
                            trend = report.sixMonthTrend,
                            selectedMonth = report.yearMonth,
                            onSelectMonth = onSelectReportMonth,
                        )
                    }

                    item(key = "category_breakdown") {
                        CategoryBreakdownCard(
                            breakdown = report.categoryBreakdown,
                            totalPlanned = report.totalPlanned,
                        )
                    }

                    if (uiState.debts.isNotEmpty()) {
                        item(key = "debt_progress_title") {
                            Text(
                                text = stringResource(R.string.reports_debts_progress_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }

                        items(
                            items = uiState.debts,
                            key = { "report_debt_${it.debt.id}" },
                        ) { dwi ->
                            val catColor = dwi.debt.category.accentColor()
                            val vade = LocalVadeColors.current
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.large)
                                    .vadePressScale { onOpenDebtDetail(dwi.debt.id) }
                                    .testTag("report_debt_card_${dwi.debt.id}"),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            width = 1.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant,
                                            shape = MaterialTheme.shapes.large,
                                        )
                                        .padding(14.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Text(
                                                    text = dwi.debt.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false),
                                                )
                                                if (dwi.isArchived) {
                                                    StatusPill(
                                                        text = "Arşiv",
                                                        containerColor = vade.paidContainer,
                                                        contentColor = vade.paid,
                                                    )
                                                }
                                            }
                                            Text(
                                                text = when {
                                                    dwi.debt.isOpenEndedRecurring ->
                                                        "${dwi.debt.category.titleTr} • Aylık Döngü"
                                                    dwi.totalInstallmentCount > 1 ->
                                                        "${dwi.debt.category.titleTr} • ${dwi.paidCount}/${dwi.totalInstallmentCount} taksit • Vade sonu: ${DateUtils.formatDateShort(dwi.debt.maturityDateEpochDay)}"
                                                    else ->
                                                        "${dwi.debt.category.titleTr} • Vade sonu: ${DateUtils.formatDateShort(dwi.debt.maturityDateEpochDay)}"
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "%${(dwi.progressFraction * 100).toInt()}",
                                            style = AmountBodyStyle,
                                            fontWeight = FontWeight.Bold,
                                            color = catColor,
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    LinearProgressIndicator(
                                        progress = { dwi.progressFraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(CircleShape),
                                        color = catColor,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                        strokeCap = StrokeCap.Round,
                                    )

                                    Spacer(modifier = Modifier.height(6.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "Ödenen: ${maskedCurrency(dwi.paidTotal, false)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = "Kalan: ${maskedCurrency(dwi.remainingTotal, false)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    deletingAnalysis?.let { target ->
        val dateText = remember(target.report.generatedAtMillis) {
            SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.forLanguageTag("tr-TR"))
                .format(Date(target.report.generatedAtMillis))
        }
        AlertDialog(
            onDismissRequest = { deletingAnalysisId = null },
            title = { Text("Analiz Silinsin mi?") },
            text = {
                Text("\"${target.report.headline}\" ($dateText) kaydı analiz geçmişinizden kalıcı olarak kaldırılacak.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAiAnalysis(target.id)
                        deletingAnalysisId = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_ai_analysis_btn"),
                ) {
                    Text("Sil")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingAnalysisId = null }) {
                    Text("Vazgeç")
                }
            },
        )
    }

    if (showPersonalProfileDialog) {
        GeminiPersonalProfileDialog(
            currentNote = uiState.geminiPreferences.userProfileNote,
            currentRiskProfile = uiState.geminiPreferences.riskProfile,
            onDismiss = { showPersonalProfileDialog = false },
            onSave = { note, riskProfile ->
                onSaveGeminiUserProfile(note, riskProfile)
                showPersonalProfileDialog = false
            },
        )
    }
}

@Composable
private fun ReportsSubTabBar(
    activeTab: ReportsSubTab,
    historyCount: Int,
    onSelectTab: (ReportsSubTab) -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reports_subtab_bar"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val overviewSelected = activeTab == ReportsSubTab.OVERVIEW
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = if (overviewSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                shadowElevation = if (overviewSelected) 1.dp else 0.dp,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .vadePressScale { onSelectTab(ReportsSubTab.OVERVIEW) }
                    .testTag("reports_tab_overview"),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = if (overviewSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Rapor & Danışman",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (overviewSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (overviewSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            val historySelected = activeTab == ReportsSubTab.ANALYSES
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = if (historySelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                shadowElevation = if (historySelected) 1.dp else 0.dp,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .vadePressScale { onSelectTab(ReportsSubTab.ANALYSES) }
                    .testTag("reports_tab_analyses"),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = null,
                        tint = if (historySelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (historyCount > 0) "Analizlerim ($historyCount)" else "Analizlerim",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (historySelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (historySelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthlySummaryHeroCard(
    report: MonthlyReportData,
    exchangeRateState: ExchangeRateState,
    onShare: () -> Unit,
    onExportPdf: () -> Unit,
) {
    val vade = LocalVadeColors.current
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val ringColor = vade.paid
    val percent = (report.completionFraction * 100).toInt()

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.extraLarge,
                )
                .padding(18.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.reports_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "${report.paidCount} ödendi · ${report.unpaidCount} bekliyor",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onExportPdf,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_pdf_report_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PictureAsPdf,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "PDF Karne",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    OutlinedButton(
                        onClick = onShare,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_monthly_report_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Paylaş",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(96.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 10.dp.toPx()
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
                            sweepAngle = 360f * report.completionFraction,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round),
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "%$percent",
                            style = AmountTitleStyle,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Ödendi",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(18.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ReportKeyValueRow(
                        label = "Toplam Plan",
                        value = maskedCurrency(report.totalPlanned),
                        valueColor = MaterialTheme.colorScheme.onSurface,
                    )
                    ReportKeyValueRow(
                        label = "Ödenen",
                        value = maskedCurrency(report.totalPaid),
                        valueColor = vade.paid,
                    )
                    ReportKeyValueRow(
                        label = "Kalan",
                        value = maskedCurrency(report.totalRemaining),
                        valueColor = MaterialTheme.colorScheme.primary,
                    )
                    SecondaryCurrencyTag(
                        amountTry = report.totalRemaining,
                        fx = exchangeRateState,
                        modifier = Modifier.align(Alignment.End),
                    )
                    if (report.overdueAmount > 0.0) {
                        ReportKeyValueRow(
                            label = "Geciken",
                            value = maskedCurrency(report.overdueAmount),
                            valueColor = vade.overdue,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportKeyValueRow(
    label: String,
    value: String,
    valueColor: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = AmountBodyStyle,
            fontWeight = FontWeight.Bold,
            color = valueColor,
        )
    }
}

@Composable
private fun SixMonthProjectionCard(
    trend: List<MonthlyTrendPoint>,
    selectedMonth: YearMonthKey,
    onSelectMonth: (YearMonthKey) -> Unit,
) {
    val vade = LocalVadeColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val paidColor = vade.paid
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val maxVal = (trend.maxOfOrNull { it.totalAmount } ?: 0.0).coerceAtLeast(1.0)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.extraLarge,
                )
                .padding(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.reports_trend_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ChartLegendDot(color = paidColor, label = "Ödenen")
                    ChartLegendDot(color = primaryColor, label = "Kalan")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp),
            ) {
                val count = trend.size.coerceAtLeast(1)
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.44f).coerceAtMost(36.dp.toPx())
                val chartHeight = size.height - 8.dp.toPx()

                // Horizontal reference lines
                for (i in 0..2) {
                    val y = chartHeight * (i / 2f)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                }

                trend.forEachIndexed { index, point ->
                    val centerX = slotWidth * index + slotWidth / 2f
                    val left = centerX - barWidth / 2f
                    val isSelected = point.yearMonth == selectedMonth

                    val totalHeight = ((point.totalAmount / maxVal) * chartHeight).toFloat()
                    val paidHeight = ((point.paidAmount / maxVal) * chartHeight).toFloat()
                    val remainingHeight = (totalHeight - paidHeight).coerceAtLeast(0f)

                    if (totalHeight > 1f) {
                        val baseAlpha = if (isSelected) 1f else 0.65f
                        if (remainingHeight > 0.5f) {
                            drawRoundRect(
                                color = primaryColor.copy(alpha = baseAlpha),
                                topLeft = Offset(left, chartHeight - totalHeight),
                                size = Size(barWidth, remainingHeight),
                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                            )
                        }
                        if (paidHeight > 0.5f) {
                            drawRoundRect(
                                color = paidColor.copy(alpha = baseAlpha),
                                topLeft = Offset(left, chartHeight - paidHeight),
                                size = Size(barWidth, paidHeight),
                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                            )
                        }
                    } else {
                        drawRoundRect(
                            color = gridColor,
                            topLeft = Offset(left, chartHeight - 4.dp.toPx()),
                            size = Size(barWidth, 4.dp.toPx()),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                trend.forEach { point ->
                    val isSelected = point.yearMonth == selectedMonth
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                else Color.Transparent,
                            )
                            .vadePressScale { onSelectMonth(point.yearMonth) }
                            .padding(vertical = 8.dp)
                            .testTag("trend_month_${point.yearMonth.year}_${point.yearMonth.month}"),
                    ) {
                        Text(
                            text = DateUtils.formatMonthShort(point.yearMonth),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        Text(
                            text = if (point.totalAmount > 0.0) {
                                maskedCompactCurrency(point.totalAmount)
                            } else {
                                "—"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryBreakdownCard(
    breakdown: List<CategoryBreakdownItem>,
    totalPlanned: Double,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.extraLarge,
                )
                .padding(18.dp),
        ) {
            Text(
                text = stringResource(R.string.reports_category_title),
                style = MaterialTheme.typography.titleMedium,
            )

            Spacer(modifier = Modifier.height(14.dp))

            if (breakdown.isEmpty() || totalPlanned <= 0.0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Assessment,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.reports_empty_month),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                val sliceColors = breakdown.map { it.category.accentColor() }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Canvas(modifier = Modifier.size(104.dp)) {
                        val strokePx = 16.dp.toPx()
                        val inset = strokePx / 2f
                        val arcSize = Size(size.width - strokePx, size.height - strokePx)
                        val rawSweeps = breakdown.map { (360f * it.shareFraction).coerceAtLeast(3f) }
                        val totalRawSweep = rawSweeps.sum().coerceAtLeast(1f)
                        val scaleFactor = if (totalRawSweep > 360f) 360f / totalRawSweep else 1f
                        var startAngle = -90f
                        breakdown.forEachIndexed { idx, _ ->
                            val sweep = rawSweeps[idx] * scaleFactor
                            val gap = if (breakdown.size > 1) 2f.coerceAtMost(sweep * 0.35f) else 0f
                            drawArc(
                                color = sliceColors[idx],
                                startAngle = startAngle,
                                sweepAngle = (sweep - gap).coerceAtLeast(0.5f),
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokePx, cap = StrokeCap.Butt),
                            )
                            startAngle += sweep
                        }
                    }

                    Spacer(modifier = Modifier.width(18.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        breakdown.forEachIndexed { idx, item ->
                            val pct = (item.shareFraction * 100).toInt()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(sliceColors[idx]),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.category.shortTitleTr,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${item.count} ödeme · %$pct",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = maskedCurrency(item.totalAmount, showDecimals = false),
                                    style = AmountBodyStyle,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartLegendDot(
    color: Color,
    label: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun MonthlyCashFlowCard(
    report: MonthlyReportData,
    dtiWarningPercent: Int,
    dtiCriticalPercent: Int,
    onOpenIncomes: () -> Unit,
) {
    val vade = LocalVadeColors.current
    val displayFormat = LocalDisplayFormat.current
    val isPositive = report.netBalance >= 0.0
    val ratioPct = (report.debtToIncomeFraction * 100f).toInt()
    val warningFrac = dtiWarningPercent / 100f
    val criticalFrac = dtiCriticalPercent / 100f
    val dtiColor = when {
        report.debtToIncomeFraction >= criticalFrac -> vade.overdue
        report.debtToIncomeFraction >= warningFrac -> vade.dueSoon
        else -> MaterialTheme.colorScheme.primary
    }
    val dtiStatusText = when {
        report.debtToIncomeFraction >= criticalFrac -> "Kritik"
        report.debtToIncomeFraction >= warningFrac -> "Uyarı"
        else -> "Sağlıklı"
    }
    val dtiStatusContainer = when {
        report.debtToIncomeFraction >= criticalFrac -> vade.overdueContainer
        report.debtToIncomeFraction >= warningFrac -> vade.dueSoonContainer
        else -> vade.paidContainer
    }
    val dtiStatusContent = when {
        report.debtToIncomeFraction >= criticalFrac -> vade.overdue
        report.debtToIncomeFraction >= warningFrac -> vade.dueSoon
        else -> vade.paid
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("report_cashflow_card"),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.extraLarge,
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Gelir & Net Kalan Bakiye",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = report.periodRange.labelTr,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                OutlinedButton(
                    onClick = onOpenIncomes,
                    modifier = Modifier.testTag("report_manage_incomes_btn"),
                ) {
                    Text(
                        text = if (report.totalIncome > 0.0) "Gelirler" else "Gelir Ekle",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }

            if (report.totalIncome <= 0.0) {
                Text(
                    text = "Bu ay için tanımlı gelir bulunmuyor. Maaş veya kira gelirinizi ekleyerek borç ödemeleri sonrası net kalan bakiyenizi otomatik hesaplatabilirsiniz.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "Toplam Gelir",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = maskedCurrency(report.totalIncome, showDecimals = false),
                            style = AmountBodyStyle,
                            fontWeight = FontWeight.Bold,
                            color = vade.paid,
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Borç Ödemesi",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = maskedCurrency(report.totalPlanned, showDecimals = false),
                            style = AmountBodyStyle,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Net Kalan",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = if (displayFormat.privacyMode || LocalPrivacyMode.current) {
                                maskedCurrency(report.netBalance, showDecimals = false)
                            } else {
                                (if (isPositive) "+" else "") +
                                    maskedCurrency(report.netBalance, showDecimals = false)
                            },
                            style = AmountBodyStyle,
                            fontWeight = FontWeight.Bold,
                            color = if (isPositive) vade.paid else vade.overdue,
                            modifier = Modifier.testTag("report_net_balance_value"),
                        )
                    }
                }

                LinearProgressIndicator(
                    progress = { report.debtToIncomeFraction.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape),
                    color = dtiColor,
                    trackColor = vade.paidContainer,
                    strokeCap = StrokeCap.Round,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Borç / Gelir: %$ratioPct (Eşik: %$dtiWarningPercent / %$dtiCriticalPercent)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    StatusPill(
                        text = dtiStatusText,
                        containerColor = dtiStatusContainer,
                        contentColor = dtiStatusContent,
                    )
                }
            }
        }
    }
}

@Composable
private fun FinancialHealthScoreCard(
    health: FinancialHealthReport,
) {
    val vade = LocalVadeColors.current
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val scoreColor = when {
        health.score >= 75 -> vade.paid
        health.score >= 50 -> vade.dueSoon
        else -> vade.overdue
    }
    val scoreContainer = when {
        health.score >= 75 -> vade.paidContainer
        health.score >= 50 -> vade.dueSoonContainer
        else -> vade.overdueContainer
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("report_financial_health_card"),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = MaterialTheme.shapes.extraLarge,
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.HealthAndSafety,
                        contentDescription = null,
                        tint = scoreColor,
                        modifier = Modifier.size(22.dp),
                    )
                    Column {
                        Text(
                            text = "Finansal Sağlık Skoru",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Ödeme disiplini & nakit dengesi",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                StatusPill(
                    text = health.gradeLabelTr,
                    containerColor = scoreContainer,
                    contentColor = scoreColor,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(96.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 10.dp.toPx()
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
                            color = scoreColor,
                            startAngle = -90f,
                            sweepAngle = 360f * (health.score / 100f),
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round),
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${health.score}",
                            style = AmountTitleStyle,
                            fontWeight = FontWeight.Bold,
                            color = scoreColor,
                            modifier = Modifier.testTag("report_health_score_value"),
                        )
                        Text(
                            text = "/ 100",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HealthComponentBar(
                        label = "Gecikme Durumu",
                        score = health.overdueScore,
                        maxScore = 35,
                        color = vade.paid,
                    )
                    HealthComponentBar(
                        label = "Borç / Gelir Dengesi",
                        score = health.debtRatioScore,
                        maxScore = 30,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    HealthComponentBar(
                        label = "Aylık Ödeme İlerlemesi",
                        score = health.completionScore,
                        maxScore = 20,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    HealthComponentBar(
                        label = "Yedek & Birikim",
                        score = health.reserveDisciplineScore,
                        maxScore = 15,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
            }

            // On-Time Payment Streak Strip
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocalFireDepartment,
                        contentDescription = null,
                        tint = vade.dueSoon,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = if (health.onTimeStreak > 0) {
                            "Zamanında Ödeme Serisi: ${health.onTimeStreak} ödeme üst üste!"
                        } else {
                            "Zamanında ödeme serinizi başlatmak için vadesinde ödeme işaretleyin."
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            if (health.tips.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Öneriler",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    health.tips.forEach { tip ->
                        Text(
                            text = "• $tip",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HealthComponentBar(
    label: String,
    score: Int,
    maxScore: Int,
    color: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "$score/$maxScore",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        LinearProgressIndicator(
            progress = { (score.toFloat() / maxScore.coerceAtLeast(1)).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            strokeCap = StrokeCap.Round,
        )
    }
}

@Composable
private fun GeminiFinancialAdvisorCard(
    uiState: VadePlanUiState,
    onSelectFocus: (AiAdviceFocus) -> Unit,
    onSelectModel: (String) -> Unit,
    onGenerate: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenPersonalProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGuide: () -> Unit,
) {
    val vade = LocalVadeColors.current
    val hasApiKey = uiState.geminiPreferences.hasApiKey
    val advisorState = uiState.aiAdvisorState
    val isLoading = advisorState is AiAdvisorUiState.Loading
    val loadingStatus = (advisorState as? AiAdvisorUiState.Loading)?.statusMessage.orEmpty()
    val rawActiveReport: AiFinancialReport? = when (advisorState) {
        is AiAdvisorUiState.Ready -> advisorState.report
        is AiAdvisorUiState.Loading -> advisorState.previousReport
        is AiAdvisorUiState.Error -> advisorState.previousReport
        else -> null
    }
    val activeReport = rawActiveReport?.takeUnless { it.looksLikeRawJsonLeak() }
    val quickModels = GeminiFinancialService.sortModelsByStability(
        uiState.geminiPreferences.availableModels.ifEmpty {
            listOf(uiState.geminiPreferences.modelName) + GeminiFinancialService.STABLE_FALLBACK_MODELS
        }
    ).take(6)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("report_ai_advisor_card"),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                    shape = MaterialTheme.shapes.extraLarge,
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = "Gemini AI Finans Danışmanı",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "Gemini AI Finans Danışmanı",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (hasApiKey) {
                                val memoryHint = if (uiState.aiAnalysisHistory.isNotEmpty()) {
                                    " · Son ${minOf(3, uiState.aiAnalysisHistory.size)} analiz hafızada"
                                } else {
                                    ""
                                }
                                "${uiState.geminiPreferences.modelName}$memoryHint"
                            } else {
                                "Kendi Gemini API anahtarınızla çalışır"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (hasApiKey) {
                    TextButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("reports_ai_settings_btn"),
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = "API Ayarları", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("API")
                    }
                }
            }

            if (!hasApiKey) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Kendi Google AI Studio Gemini API anahtarınızı Ayarlar'dan girerek faizli borçlarınız, aylık geliriniz ve yaklaşan poliçe yenilemeleriniz için kişisel öneriler alabilirsiniz.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Button(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("reports_ai_setup_key_btn"),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Ayarlar'dan API Anahtarı Ekle")
                        }
                    }
                }
            } else {
                // Personal Financial Profile quick card
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .vadePressScale(onClick = onOpenPersonalProfile)
                        .testTag("reports_ai_personal_profile_btn"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f),
                                shape = MaterialTheme.shapes.medium,
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = "Kişisel Profilim",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Kişisel Profil: ${uiState.geminiPreferences.riskProfile.titleTr}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = uiState.geminiPreferences.userProfileNote.ifBlank {
                                    "Kendi finansal hedef ve notlarınızı ekleyerek tavsiyeleri kişiselleştirin"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = "Düzenle",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AiAdviceFocus.entries.forEach { focus ->
                        val chipInteraction = remember { MutableInteractionSource() }
                        FilterChip(
                            selected = uiState.selectedAiFocus == focus,
                            onClick = { onSelectFocus(focus) },
                            label = { Text(focus.titleTr) },
                            interactionSource = chipInteraction,
                            modifier = Modifier
                                .vadeTapScale(chipInteraction)
                                .testTag("ai_focus_${focus.key.lowercase(Locale.US)}"),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onGenerate,
                        enabled = !isLoading,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("reports_ai_generate_btn"),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Hazırlanıyor...")
                        } else {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (activeReport != null) "Yeni Analiz Oluştur" else "Finansal Analiz Oluştur")
                        }
                    }

                    if (uiState.aiAnalysisHistory.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onOpenHistory,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("reports_ai_open_history_btn"),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("${uiState.aiAnalysisHistory.size}")
                        }
                    }
                }

                if (isLoading && loadingStatus.isNotBlank()) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reports_ai_live_status_box"),
                    ) {
                        Text(
                            text = loadingStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }

                if (advisorState is AiAdvisorUiState.Error) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = vade.overdueContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reports_ai_error_box"),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ErrorOutline,
                                    contentDescription = "Hata",
                                    tint = vade.overdue,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = advisorState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (quickModels.size > 1) {
                                Text(
                                    text = "Hızlı Kararlı Model Değiştir:",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    quickModels.forEach { model ->
                                        val isPreview = GeminiFinancialService.isPreviewOrExperimentalModel(model)
                                        FilterChip(
                                            selected = uiState.geminiPreferences.modelName == model,
                                            onClick = { onSelectModel(model) },
                                            label = {
                                                Text(
                                                    text = if (isPreview) "$model (Önizleme)" else model,
                                                    style = MaterialTheme.typography.labelSmall,
                                                )
                                            },
                                            modifier = Modifier.testTag("reports_quick_model_$model"),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (activeReport != null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    if (activeReport.fallbackFromModel.isNotBlank() &&
                        activeReport.modelUsed.isNotBlank() &&
                        activeReport.fallbackFromModel != activeReport.modelUsed
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = vade.dueSoonContainer.copy(alpha = 0.65f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reports_ai_fallback_notice"),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "${activeReport.fallbackFromModel} yoğun veya yanıtsız olduğu için yedek kararlı model (${activeReport.modelUsed}) ile tamamlandı.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (uiState.geminiPreferences.modelName != activeReport.modelUsed) {
                                    TextButton(
                                        onClick = { onSelectModel(activeReport.modelUsed) },
                                        modifier = Modifier.testTag("reports_ai_make_fallback_default_btn"),
                                    ) {
                                        Text("${activeReport.modelUsed} modelini varsayılan yap")
                                    }
                                }
                            }
                        }
                    }

                    AiReportContentSection(
                        report = activeReport,
                        fallbackModelName = uiState.geminiPreferences.modelName,
                    )
                }
            }

            // Always-accessible Step-by-Step Guide button underneath Advisor content
            OutlinedButton(
                onClick = onOpenGuide,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("reports_ai_how_to_guide_btn"),
                shape = MaterialTheme.shapes.medium,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Nasıl Yapılır? (Adım Adım Rehber)",
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun AiReportContentSection(
    report: AiFinancialReport,
    fallbackModelName: String = "",
) {
    val vade = LocalVadeColors.current
    val (riskLabel, riskBg, riskFg) = when (report.riskLevel.uppercase()) {
        "DUSUK" -> Triple("Düşük Risk", vade.paidContainer, vade.paid)
        "YUKSEK" -> Triple("Yüksek Risk", vade.overdueContainer, vade.overdue)
        else -> Triple("Orta Risk", vade.dueSoonContainer, vade.dueSoon)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Editorial Verdict Header Box
        Surface(
            shape = MaterialTheme.shapes.large,
            color = riskBg.copy(alpha = 0.35f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = riskFg.copy(alpha = 0.30f),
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
                    StatusPill(
                        text = report.focus.titleTr,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary,
                    )
                    StatusPill(
                        text = riskLabel,
                        containerColor = riskBg,
                        contentColor = riskFg,
                    )
                }
                Text(
                    text = report.headline,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (report.executiveSummary.isNotBlank()) {
                    Text(
                        text = report.executiveSummary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        // Comparison against past analyses
        if (report.progressFromPastAnalyses.isNotBlank()) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_progress_comparison_card"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                            shape = MaterialTheme.shapes.large,
                        )
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.TrendingUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Önceki Analizlere Göre Değişim",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        text = report.progressFromPastAnalyses,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        // Priority Actions
        if (report.priorityActions.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Öncelikli Aksiyon Adımları",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                report.priorityActions.forEachIndexed { idx, action ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = action.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (action.detail.isNotBlank()) {
                                    Text(
                                        text = action.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (action.impact.isNotBlank()) {
                                    StatusPill(
                                        text = action.impact,
                                        containerColor = vade.paidContainer,
                                        contentColor = vade.paid,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Cashflow & Policy Warnings
        if (report.cashflowAndPolicyWarnings.isNotEmpty()) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = vade.dueSoonContainer.copy(alpha = 0.32f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = vade.dueSoon.copy(alpha = 0.28f),
                            shape = MaterialTheme.shapes.medium,
                        )
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WarningAmber,
                            contentDescription = null,
                            tint = vade.dueSoon,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Nakit Akışı & Poliçe Uyarıları",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = vade.dueSoon,
                        )
                    }
                    report.cashflowAndPolicyWarnings.forEach { warn ->
                        Text(
                            text = "• $warn",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Savings & Gold Tips
        if (report.savingsAndGoldTips.isNotEmpty()) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = vade.paidContainer.copy(alpha = 0.32f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = vade.paid.copy(alpha = 0.28f),
                            shape = MaterialTheme.shapes.medium,
                        )
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Savings,
                            contentDescription = null,
                            tint = vade.paid,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Tasarruf & Altın Önerileri",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = vade.paid,
                        )
                    }
                    report.savingsAndGoldTips.forEach { tip ->
                        Text(
                            text = "• $tip",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        val timeFormatted = remember(report.generatedAtMillis) {
            SimpleDateFormat("dd MMMM yyyy · HH:mm", Locale.forLanguageTag("tr-TR"))
                .format(Date(report.generatedAtMillis))
        }
        val modelText = report.modelUsed.ifBlank { fallbackModelName }
        Text(
            text = "$timeFormatted · $modelText · Kişisel değerlendirme amaçlıdır, yatırım tavsiyesi değildir.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SavedAiAnalysisHistoryCard(
    item: SavedAiAnalysisItem,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    val vade = LocalVadeColors.current
    val report = item.report
    val (riskLabel, riskBg, riskFg) = when (report.riskLevel.uppercase()) {
        "DUSUK" -> Triple("Düşük Risk", vade.paidContainer, vade.paid)
        "YUKSEK" -> Triple("Yüksek Risk", vade.overdueContainer, vade.overdue)
        else -> Triple("Orta Risk", vade.dueSoonContainer, vade.dueSoon)
    }
    val dateTimeText = remember(report.generatedAtMillis) {
        SimpleDateFormat("dd MMMM yyyy · HH:mm", Locale.forLanguageTag("tr-TR"))
            .format(Date(report.generatedAtMillis))
    }

    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_history_card_${item.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = if (isExpanded) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    shape = MaterialTheme.shapes.extraLarge,
                ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .vadePressScale(onClick = onToggleExpand)
                    .padding(start = 16.dp, end = 6.dp, top = 14.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = dateTimeText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        text = report.headline,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = if (isExpanded) 3 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusPill(
                            text = riskLabel,
                            containerColor = riskBg,
                            contentColor = riskFg,
                        )
                        StatusPill(
                            text = report.focus.titleTr,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                IconButton(
                    onClick = onRequestDelete,
                    modifier = Modifier.testTag("delete_ai_history_${item.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Analizi sil",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }

                IconButton(
                    onClick = onToggleExpand,
                    modifier = Modifier.testTag("expand_ai_history_${item.id}"),
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (isExpanded) "Daralt" else "Detayı aç",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    AiReportContentSection(report = report)
                }
            }
        }
    }
}



