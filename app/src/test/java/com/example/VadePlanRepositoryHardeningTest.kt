package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.DateUtils
import com.example.data.local.ReminderPreferences
import com.example.data.local.VadePlanDatabase
import com.example.data.model.AmountInputMode
import com.example.data.model.CreditCardStatementMode
import com.example.data.model.DebtCategory
import com.example.data.model.PlanType
import com.example.data.repository.DebtRepository
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class VadePlanRepositoryHardeningTest {

    private lateinit var database: VadePlanDatabase
    private lateinit var repository: DebtRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, VadePlanDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = DebtRepository(
            dao = database.vadePlanDao(),
            reminderPreferences = ReminderPreferences(context),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun createDebt_persistsIsAutoPay_andUpdateInstallmentSyncsFirstAndMaturityDates() = runTest {
        val jan15 = DateUtils.epochDayOf(2026, 1, 15)
        val debtId = repository.createDebtWithSchedule(
            title = "Araç Kredisi",
            institution = "Test Bank",
            category = DebtCategory.LOAN,
            planType = PlanType.INSTALLMENT,
            amountValue = 30_000.0,
            amountInputMode = AmountInputMode.TOTAL_DEBT,
            installmentCount = 3,
            firstDueDateEpochDay = jan15,
            reminderDaysBefore = 3,
            isAutoPay = true,
            tags = listOf("Araba"),
            notes = "",
        )

        val created = database.vadePlanDao().getDebtWithInstallmentsByIdOnce(debtId)!!
        assertTrue(created.debt.isAutoPay)
        assertEquals(jan15, created.debt.firstDueDateEpochDay)
        assertEquals(DateUtils.epochDayOf(2026, 3, 15), created.debt.maturityDateEpochDay)

        // Move first installment earlier and last installment later
        val sorted = created.sortedInstallments
        val earlierDate = DateUtils.epochDayOf(2026, 1, 5)
        val laterDate = DateUtils.epochDayOf(2026, 4, 20)

        repository.updateInstallment(sorted.first().id, 11_000.0, earlierDate)
        repository.updateInstallment(sorted.last().id, 12_000.0, laterDate)

        val updated = database.vadePlanDao().getDebtWithInstallmentsByIdOnce(debtId)!!
        assertEquals(33_000.0, updated.debt.totalAmount, 0.01)
        assertEquals(earlierDate, updated.debt.firstDueDateEpochDay)
        assertEquals(laterDate, updated.debt.maturityDateEpochDay)
    }

    @Test
    fun recurringCycle_preservesDay31Anchor_andCleansUpOrphanOnUndo() = runTest {
        val jan31 = DateUtils.epochDayOf(2026, 1, 31)
        val debtId = repository.createDebtWithSchedule(
            title = "Kredi Kartı",
            institution = "Bank",
            category = DebtCategory.CREDIT_CARD,
            planType = PlanType.MONTHLY_RECURRING,
            amountValue = 5_000.0,
            amountInputMode = AmountInputMode.PER_INSTALLMENT,
            installmentCount = 1,
            firstDueDateEpochDay = jan31,
            reminderDaysBefore = 3,
            isAutoPay = false,
            tags = emptyList(),
            notes = "",
            creditCardStatementMode = CreditCardStatementMode.CURRENT_KNOWN,
        )

        val initial = database.vadePlanDao().getDebtWithInstallmentsByIdOnce(debtId)!!
        assertEquals(1, initial.installments.size)
        val janInst = initial.sortedInstallments.first()

        // Mark Jan 31 paid -> auto-rolls Feb 28
        repository.toggleInstallmentPaid(janInst.id, markPaid = true)
        val afterJanPaid = database.vadePlanDao().getDebtWithInstallmentsByIdOnce(debtId)!!
        assertEquals(2, afterJanPaid.installments.size)
        val febInst = afterJanPaid.sortedInstallments.last()
        assertEquals(DateUtils.epochDayOf(2026, 2, 28), febInst.dueDateEpochDay)

        // Undo Jan 31 -> orphan Feb 28 pending cycle is cleaned up
        repository.toggleInstallmentPaid(janInst.id, markPaid = false)
        val afterUndo = database.vadePlanDao().getDebtWithInstallmentsByIdOnce(debtId)!!
        assertEquals(1, afterUndo.installments.size)
        assertEquals(jan31, afterUndo.debt.maturityDateEpochDay)

        // Re-pay Jan 31 -> Feb 28 -> pay Feb 28 -> Mar 31 (anchor preserved!)
        repository.toggleInstallmentPaid(janInst.id, markPaid = true)
        val febAgain = database.vadePlanDao().getDebtWithInstallmentsByIdOnce(debtId)!!.sortedInstallments.last()
        repository.toggleInstallmentPaid(febAgain.id, markPaid = true)
        val marInst = database.vadePlanDao().getDebtWithInstallmentsByIdOnce(debtId)!!.sortedInstallments.last()
        assertEquals(DateUtils.epochDayOf(2026, 3, 31), marInst.dueDateEpochDay)
    }
}
