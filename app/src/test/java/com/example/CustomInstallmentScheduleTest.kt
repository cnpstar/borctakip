package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.DateUtils
import com.example.data.InterestCalculator
import com.example.data.local.ReminderPreferences
import com.example.data.local.VadePlanDatabase
import com.example.data.model.AmountInputMode
import com.example.data.model.CustomInstallmentDraft
import com.example.data.model.DebtCategory
import com.example.data.model.DebtEntity
import com.example.data.model.DebtWithInstallments
import com.example.data.model.ExchangeRateState
import com.example.data.model.InstallmentEditPatch
import com.example.data.model.InstallmentEntity
import com.example.data.model.PlanType
import com.example.data.repository.DebtRepository
import com.example.ui.screens.DebtDetailScreen
import com.example.ui.sheets.CustomInstallmentRowState
import com.example.ui.sheets.CustomScheduleEditorSection
import com.example.ui.theme.VadePlanTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class CustomInstallmentScheduleTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var db: VadePlanDatabase
    private lateinit var repository: DebtRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, VadePlanDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = DebtRepository(db.vadePlanDao(), ReminderPreferences(context))
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun deferredFirstInstallmentKmh_84k3Months_exactZeroDriftBreakdown() {
        val d1 = DateUtils.epochDayOf(2026, 2, 10)
        val d2 = DateUtils.epochDayOf(2026, 3, 10)
        val d3 = DateUtils.epochDayOf(2026, 4, 10)

        val dwi = DebtWithInstallments(
            debt = DebtEntity(
                id = 1L,
                title = "Taksitli Ek Hesap",
                institution = "Garanti BBVA",
                category = DebtCategory.OVERDRAFT,
                planType = PlanType.INSTALLMENT,
                totalAmount = 92_245.68,
                installmentCount = 3,
                firstDueDateEpochDay = d1,
                maturityDateEpochDay = d3,
                principalAmount = 84_000.0,
                monthlyInterestRate = 0.0, // Even with blank rate, breakdown solves from real schedule
                includeKkdfBsmv = true,
                originalTermMonths = 3,
            ),
            installments = listOf(
                InstallmentEntity(id = 11L, debtId = 1L, installmentNumber = 1, totalInstallments = 3, amount = 31_836.92, dueDateEpochDay = d1),
                InstallmentEntity(id = 12L, debtId = 1L, installmentNumber = 2, totalInstallments = 3, amount = 30_204.38, dueDateEpochDay = d2),
                InstallmentEntity(id = 13L, debtId = 1L, installmentNumber = 3, totalInstallments = 3, amount = 30_204.38, dueDateEpochDay = d3),
            ),
        )

        val breakdown = InterestCalculator.computeDebtCostBreakdown(dwi)

        assertTrue(breakdown.hasInterestData)
        assertTrue(breakdown.isCustomOrIrregularSchedule)
        assertEquals(1_632.54, breakdown.firstInstallmentDelta, 0.01)
        assertEquals(84_000.0, breakdown.principalTotal, 0.01)
        assertEquals(92_245.68, breakdown.grandTotal, 0.01)
        assertEquals(8_245.68, breakdown.totalInterestAndTax, 0.01)
        assertEquals(3.90, breakdown.monthlyInterestRatePercent, 0.05)
        assertEquals(0.0, breakdown.kkdfTotal, 0.001)
        assertEquals(0.0, breakdown.bsmvTotal, 0.001)

        val row1 = breakdown.installmentBreakdowns[11L]!!
        val row3 = breakdown.installmentBreakdowns[13L]!!
        assertEquals(31_836.92, row1.payment, 0.01)
        assertEquals(30_204.38, row3.payment, 0.01)
        assertEquals(0.0, row3.remainingPrincipalAfter, 0.001)
    }

    @Test
    fun arbitraryIrregularSchedule_preservesExactPrincipalAndTotalSum() {
        val d1 = DateUtils.epochDayOf(2026, 2, 1)
        val insts = listOf(
            InstallmentEntity(id = 1L, debtId = 2L, installmentNumber = 1, totalInstallments = 3, amount = 15_000.0, dueDateEpochDay = d1),
            InstallmentEntity(id = 2L, debtId = 2L, installmentNumber = 2, totalInstallments = 3, amount = 25_000.0, dueDateEpochDay = DateUtils.addMonths(d1, 1)),
            InstallmentEntity(id = 3L, debtId = 2L, installmentNumber = 3, totalInstallments = 3, amount = 52_000.0, dueDateEpochDay = DateUtils.addMonths(d1, 2)),
        )
        val breakdown = InterestCalculator.computeCustomScheduleBreakdown(
            principalAmount = 84_000.0,
            installments = insts,
            nominalRatePercentHint = 0.0,
            includeKkdfBsmv = true,
            originalTermMonths = 3,
            priorPaidInstallments = 0,
        )
        assertTrue(breakdown.hasInterestData)
        assertEquals(84_000.0, breakdown.principalTotal, 0.01)
        assertEquals(92_000.0, breakdown.grandTotal, 0.01)
        assertEquals(8_000.0, breakdown.totalInterestAndTax, 0.01)
        assertEquals(0.0, breakdown.installmentBreakdowns[3L]!!.remainingPrincipalAfter, 0.001)
    }

    @Test
    fun repository_createCustomScheduleAndAtomicBatchUpdate_syncsDebtSummary() = runBlocking {
        val d1 = DateUtils.epochDayOf(2026, 2, 15)
        val d2 = DateUtils.epochDayOf(2026, 3, 15)
        val d3 = DateUtils.epochDayOf(2026, 4, 15)

        val debtId = repository.createDebtWithSchedule(
            title = "KMH Ötelemeli",
            institution = "Akbank",
            category = DebtCategory.OVERDRAFT,
            planType = PlanType.INSTALLMENT,
            amountValue = 92_245.68,
            amountInputMode = AmountInputMode.CUSTOM_SCHEDULE,
            installmentCount = 3,
            firstDueDateEpochDay = d1,
            reminderDaysBefore = 3,
            tags = emptyList(),
            notes = "İlk taksit ötelemeli",
            principalAmount = 84_000.0,
            monthlyInterestRate = 3.0,
            includeKkdfBsmv = true,
            originalTermMonths = 3,
            customInstallments = listOf(
                CustomInstallmentDraft(amount = 31_836.92, dueDateEpochDay = d1),
                CustomInstallmentDraft(amount = 30_204.38, dueDateEpochDay = d2),
                CustomInstallmentDraft(amount = 30_204.38, dueDateEpochDay = d3),
            ),
        )

        val created = db.vadePlanDao().getDebtWithInstallmentsByIdOnce(debtId)!!
        assertEquals(3, created.installments.size)
        assertEquals(92_245.68, created.debt.totalAmount, 0.01)
        assertEquals(d1, created.debt.firstDueDateEpochDay)
        assertEquals(d3, created.debt.maturityDateEpochDay)
        assertEquals(31_836.92, created.sortedInstallments[0].amount, 0.01)
        assertEquals(30_204.38, created.sortedInstallments[1].amount, 0.01)
        assertEquals(30_204.38, created.sortedInstallments[2].amount, 0.01)

        // Bulk edit: adjust installment 1 date earlier by 5 days and installment 3 amount +100 TL + invalid foreign id ignored
        val newD1 = d1 - 5L
        val newD3 = d3 + 7L
        val ok = repository.updateInstallmentsBatch(
            debtId = debtId,
            patches = listOf(
                InstallmentEditPatch(created.sortedInstallments[0].id, 31_900.0, newD1),
                InstallmentEditPatch(created.sortedInstallments[2].id, 30_304.38, newD3),
                InstallmentEditPatch(999_999L, 1.0, d1), // must be ignored safely
            ),
        )
        assertTrue(ok)

        val updated = db.vadePlanDao().getDebtWithInstallmentsByIdOnce(debtId)!!
        assertEquals(newD1, updated.debt.firstDueDateEpochDay)
        assertEquals(newD3, updated.debt.maturityDateEpochDay)
        assertEquals(31_900.0 + 30_204.38 + 30_304.38, updated.debt.totalAmount, 0.01)
    }

    @Test
    fun composeCuj_customScheduleEditor_copyDownAppliesToFollowingRows() {
        val d1 = DateUtils.epochDayOf(2026, 2, 15)
        var rows by mutableStateOf(
            listOf(
                CustomInstallmentRowState("31836,92", d1),
                CustomInstallmentRowState("30204,38", DateUtils.addMonths(d1, 1)),
                CustomInstallmentRowState("1000", DateUtils.addMonths(d1, 2)),
            ),
        )

        composeTestRule.setContent {
            VadePlanTheme {
                CustomScheduleEditorSection(
                    rows = rows,
                    principalAmount = 84_000.0,
                    priorPaidCount = 0,
                    accentColor = Color(0xFF006D77),
                    validationError = null,
                    onRowAmountChange = { idx, text ->
                        rows = rows.mapIndexed { i, r -> if (i == idx) r.copy(amountText = text) else r }
                    },
                    onRowDateChange = { idx, day ->
                        rows = rows.mapIndexed { i, r -> if (i == idx) r.copy(dueDateEpochDay = day) else r }
                    },
                    onApplyAmountToFollowing = { idx ->
                        val src = rows[idx].amountText
                        rows = rows.mapIndexed { i, r -> if (i > idx) r.copy(amountText = src) else r }
                    },
                    onAlignDatesMonthly = {},
                    onDistributeEvenly = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("custom_row_copy_down_1").performClick()
        composeTestRule.waitForIdle()

        assertEquals("30204,38", rows[2].amountText)
        assertEquals("31836,92", rows[0].amountText)
    }

    @Test
    fun composeCuj_debtDetailScreen_showsBrokenPeriodBadgeAndBulkEditButton() {
        val d1 = DateUtils.epochDayOf(2026, 2, 10)
        val d2 = DateUtils.epochDayOf(2026, 3, 10)
        val d3 = DateUtils.epochDayOf(2026, 4, 10)
        val dwi = DebtWithInstallments(
            debt = DebtEntity(
                id = 5L,
                title = "Taksitli Ek Hesap",
                institution = "Garanti BBVA",
                category = DebtCategory.OVERDRAFT,
                planType = PlanType.INSTALLMENT,
                totalAmount = 92_245.68,
                installmentCount = 3,
                firstDueDateEpochDay = d1,
                maturityDateEpochDay = d3,
                principalAmount = 84_000.0,
                monthlyInterestRate = 3.0,
                includeKkdfBsmv = true,
                originalTermMonths = 3,
            ),
            installments = listOf(
                InstallmentEntity(id = 51L, debtId = 5L, installmentNumber = 1, totalInstallments = 3, amount = 31_836.92, dueDateEpochDay = d1),
                InstallmentEntity(id = 52L, debtId = 5L, installmentNumber = 2, totalInstallments = 3, amount = 30_204.38, dueDateEpochDay = d2),
                InstallmentEntity(id = 53L, debtId = 5L, installmentNumber = 3, totalInstallments = 3, amount = 30_204.38, dueDateEpochDay = d3),
            ),
        )

        composeTestRule.setContent {
            VadePlanTheme {
                DebtDetailScreen(
                    debtWithInstallments = dwi,
                    exchangeRateState = ExchangeRateState(),
                    onBack = {},
                    onEditDebt = {},
                    onToggleInstallmentPaid = { _, _ -> },
                    onUpdateInstallment = { _, _, _, _ -> },
                    onUpdateInstallmentsBatch = { _, _ -> },
                    onUpdateDebtRenewal = { _, _, _, _ -> },
                    onUpdateDebtInterest = { _, _, _, _, _, _ -> },
                    onUpdateDebtArchiveRates = { _, _, _, _, _, _ -> },
                    onSetDebtArchived = { _, _ -> },
                    onAddNextRecurringCycle = {},
                    onDeleteDebt = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Özel / Kırık Vade").assertIsDisplayed()
        composeTestRule.onNodeWithTag("debt_detail_list")
            .performScrollToNode(hasTestTag("detail_bulk_edit_installments_btn"))
        composeTestRule.onNodeWithTag("detail_bulk_edit_installments_btn").assertIsDisplayed()
    }
}
