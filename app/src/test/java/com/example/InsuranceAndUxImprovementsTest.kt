package com.example

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import com.example.data.BackupManager
import com.example.data.DateUtils
import com.example.data.model.AnnualExpenseCategory
import com.example.data.model.AnnualExpenseEntity
import com.example.data.model.AnnualRecurrence
import com.example.data.model.DebtCategory
import com.example.data.model.PersonalizationPreferences
import com.example.ui.VadePlanUiState
import com.example.ui.screens.DebtsScreen
import com.example.ui.screens.FinanceSegment
import com.example.ui.sheets.AddAnnualExpenseSheet
import com.example.ui.sheets.AddDebtSheet
import com.example.ui.theme.VadePlanTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class InsuranceAndUxImprovementsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun statutoryRenewalWindows_installmentMath_cycleProgress_andBackupRoundTrip() {
        assertEquals(14, AnnualExpenseCategory.TRAFFIC_INSURANCE.legalRenewalWindowDays)
        assertEquals(30, AnnualExpenseCategory.KASKO.legalRenewalWindowDays)
        assertEquals(60, AnnualExpenseCategory.DASK.legalRenewalWindowDays)
        assertEquals(30, AnnualExpenseCategory.HOME_FIRE_INSURANCE.legalRenewalWindowDays)

        val today = DateUtils.epochDayOf(2026, 6, 1)
        val kasko = AnnualExpenseEntity(
            id = 1L,
            title = "Kasko 2026",
            category = AnnualExpenseCategory.KASKO,
            recurrence = AnnualRecurrence.YEARLY,
            amount = 18_000.0,
            installmentCount = 6,
            companyName = "Allianz Sigorta",
            nextDueDateEpochDay = today + 182L,
            warningDaysBefore = 30,
        )
        assertEquals(3_000.0, kasko.perInstallmentAmount, 0.01)
        val progress = kasko.cycleProgressFraction(today)
        assertTrue("Expected cycle progress ~0.5, got $progress", progress in 0.45f..0.55f)

        val traffic = AnnualExpenseEntity(
            id = 2L,
            title = "Trafik 2026",
            category = AnnualExpenseCategory.TRAFFIC_INSURANCE,
            recurrence = AnnualRecurrence.YEARLY,
            amount = 10_000.0,
            installmentCount = 3,
            companyName = "Anadolu Sigorta",
            nextDueDateEpochDay = today + 10L,
            warningDaysBefore = 14,
        )
        assertEquals(3_333.33, traffic.perInstallmentAmount, 0.01)
        assertTrue(traffic.isInRenewalWindow(today))

        // Backup JSON round-trip preserves installmentCount & companyName
        val json = BackupManager.exportToJson(
            debts = emptyList(),
            incomes = emptyList(),
            goals = emptyList(),
            personalLedger = emptyList(),
            annualExpenses = listOf(kasko, traffic),
            personalization = PersonalizationPreferences(),
        )
        assertFalse(json.contains("kkdfDefaultMode"))
        val decoded = BackupManager.parseBackupJson(json).getOrThrow()
        assertEquals(2, decoded.annualExpenses.size)
        val restoredKasko = decoded.annualExpenses.first { it.title == "Kasko 2026" }
        assertEquals(6, restoredKasko.installmentCount)
        assertEquals("Allianz Sigorta", restoredKasko.companyName)

        // Legacy backup without installmentCount / companyName falls back safely to 1 / ""
        val legacyJson = """
            {
              "app": "VadePlan",
              "version": 1,
              "debts": [],
              "incomes": [],
              "goals": [],
              "annualExpenses": [
                {
                  "title": "Eski DASK",
                  "category": "DASK",
                  "recurrence": "YEARLY",
                  "amount": 1850.0,
                  "nextDueDateEpochDay": ${today + 45L},
                  "warningDaysBefore": 60,
                  "tags": "konut",
                  "notes": ""
                }
              ]
            }
        """.trimIndent()
        val legacyDecoded = BackupManager.parseBackupJson(legacyJson).getOrThrow()
        assertEquals(1, legacyDecoded.annualExpenses.size)
        assertEquals(1, legacyDecoded.annualExpenses.first().installmentCount)
        assertEquals("", legacyDecoded.annualExpenses.first().companyName)
    }

    @Test
    fun addDebtSheet_hidesKkdfBsmvAndPolicySection_andResistsAccidentalScrollDismiss() {
        var dismissed = false
        composeTestRule.setContent {
            VadePlanTheme {
                AddDebtSheet(
                    initialCategory = DebtCategory.LOAN,
                    defaultReminderDays = 3,
                    onDismiss = { dismissed = true },
                    onSave = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                )
            }
        }
        composeTestRule.waitForIdle()

        // KKDF, BSMV, and insurance policy renewal switch must not exist anywhere in AddDebtSheet
        assertTrue(composeTestRule.onAllNodesWithText("KKDF", substring = true, ignoreCase = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithText("BSMV", substring = true, ignoreCase = true).fetchSemanticsNodes().isEmpty())
        composeTestRule.onNodeWithTag("debt_policy_renewal_switch").assertDoesNotExist()

        // Make form dirty by typing a title
        composeTestRule.onNodeWithTag("debt_title_input").performScrollTo().performTextInput("Test Kredisi")
        composeTestRule.waitForIdle()

        // Perform downward swipe inside the scrollable form body — should NOT pop up unsaved exit dialog
        composeTestRule.onNodeWithTag("debt_title_input").performTouchInput {
            swipe(
                start = Offset(centerX, centerY),
                end = Offset(centerX, centerY + 450f),
                durationMillis = 250L,
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("unsaved_dialog_confirm_exit_btn").assertDoesNotExist()
        assertFalse(dismissed)

        // Explicit close button on dirty form DOES show discard dialog
        composeTestRule.onNodeWithTag("add_debt_close_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("unsaved_dialog_confirm_exit_btn").assertIsDisplayed()
    }

    @Test
    fun debtsScreen_sigortaSegment_andAddAnnualExpenseSheetStatutoryWindowAutoUpdate() {
        val today = DateUtils.todayEpochDay()
        val samplePolicy = AnnualExpenseEntity(
            id = 5L,
            title = "34 ABC 123 Kasko",
            category = AnnualExpenseCategory.KASKO,
            recurrence = AnnualRecurrence.YEARLY,
            amount = 18_000.0,
            installmentCount = 6,
            companyName = "Allianz",
            nextDueDateEpochDay = today + 20L,
            warningDaysBefore = 30,
        )
        var selectedSegment = FinanceSegment.DEBTS

        composeTestRule.setContent {
            VadePlanTheme {
                DebtsScreen(
                    uiState = VadePlanUiState(
                        isLoading = false,
                        annualExpenses = listOf(samplePolicy),
                        filteredAnnualExpenses = listOf(samplePolicy),
                        annualYearlyTotal = 18_000.0,
                        annualMonthlyReserveTotal = 1_500.0,
                    ),
                    activeSegment = FinanceSegment.POLICIES,
                    onSelectSegment = { selectedSegment = it },
                    onUpdateSearchQuery = {},
                    onSelectCategory = {},
                    onSelectTag = {},
                    onSelectIncomeCategory = {},
                    onSelectAssetGroup = {},
                    onSelectLedgerFilter = {},
                    onOpenDebtDetail = {},
                    onAddDebt = {},
                    onAddIncome = {},
                    onEditIncome = {},
                    onToggleIncomeActive = { _, _ -> },
                    onAddSavingsAsset = {},
                    onEditSavingsAsset = {},
                    onRefreshRates = {},
                    onUpdateDebtArchiveRates = { _, _, _, _, _, _ -> },
                    onAddPersonalLedger = {},
                    onEditPersonalLedger = {},
                    onTogglePersonalLedgerSettled = { _, _ -> },
                    onSharePersonalLedgerReminder = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("segment_policies").assertIsDisplayed().performClick()
        assertEquals(FinanceSegment.POLICIES, selectedSegment)
        composeTestRule.onNodeWithText("34 ABC 123 Kasko").assertIsDisplayed()
        composeTestRule.onNodeWithText("Allianz", substring = true).assertIsDisplayed()
    }

    @Test
    fun addAnnualExpenseSheet_updatesStatutoryReminderDaysAndInstallments() {
        var savedWarningDays = -1
        var savedInstallments = -1
        var savedCategory: AnnualExpenseCategory? = null
        var savedCompany = ""

        composeTestRule.setContent {
            VadePlanTheme {
                AddAnnualExpenseSheet(
                    initialCategory = AnnualExpenseCategory.TRAFFIC_INSURANCE,
                    onDismiss = {},
                    onSave = { _, category, _, _, installmentCount, companyName, _, warnDays, _, _, _, _ ->
                        savedCategory = category
                        savedInstallments = installmentCount
                        savedCompany = companyName
                        savedWarningDays = warnDays
                    },
                )
            }
        }
        composeTestRule.waitForIdle()

        // Default is TRAFFIC_INSURANCE (14 gün)
        composeTestRule.onNodeWithTag("annual_legal_rule_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("annual_warn_days_14").performScrollTo().assertIsSelected()
        assertTrue(composeTestRule.onAllNodesWithText("14 gün", substring = true).fetchSemanticsNodes().isNotEmpty())

        // Switch to DASK (60 gün)
        composeTestRule.onNodeWithTag("annual_cat_dask").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("annual_warn_days_60").performScrollTo().assertIsSelected()
        assertTrue(composeTestRule.onAllNodesWithText("60 gün", substring = true).fetchSemanticsNodes().isNotEmpty())

        // Switch to KASKO (30 gün)
        composeTestRule.onNodeWithTag("annual_cat_kasko").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("annual_warn_days_30").performScrollTo().assertIsSelected()
        assertTrue(composeTestRule.onAllNodesWithText("30 gün", substring = true).fetchSemanticsNodes().isNotEmpty())

        // Switch to HOME_FIRE_INSURANCE (30 gün)
        composeTestRule.onNodeWithTag("annual_cat_home_fire_insurance").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("annual_warn_days_30").performScrollTo().assertIsSelected()
        assertTrue(composeTestRule.onAllNodesWithText("30 gün", substring = true).fetchSemanticsNodes().isNotEmpty())

        // Fill policy fields and select 6 installments
        composeTestRule.onNodeWithTag("annual_title_input").performScrollTo().performTextInput("Ev Yangın Poliçesi")
        composeTestRule.onNodeWithTag("annual_company_input").performScrollTo().performTextInput("Türkiye Sigorta")
        composeTestRule.onNodeWithTag("annual_amount_input").performScrollTo().performTextInput("4200")
        composeTestRule.onNodeWithTag("annual_inst_6").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // Tap Save button
        composeTestRule.onNodeWithTag("save_annual_btn").performClick()
        composeTestRule.waitForIdle()

        assertEquals(AnnualExpenseCategory.HOME_FIRE_INSURANCE, savedCategory)
        assertEquals(30, savedWarningDays)
        assertEquals(6, savedInstallments)
        assertEquals("Türkiye Sigorta", savedCompany)
    }
}
