package com.example

import com.example.data.DateUtils
import com.example.data.FinancialLabEngine
import com.example.data.MilestoneEngine
import com.example.data.SmartDebtParser
import com.example.data.SmartEntryKind
import com.example.data.model.DebtCategory
import com.example.data.model.IncomeFrequency
import com.example.data.model.LedgerDirection
import com.example.data.model.PlanType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VadePlanFlagshipFeaturesTest {

    private val refToday = DateUtils.epochDayOf(2026, 5, 10)

    @Test
    fun smartDebtParser_parsesTurkishLoanWithInstallmentsAndRate() {
        val parsed = SmartDebtParser.parse("Akbank kredi 60.000 12 taksit %3,49", refToday)
        assertNotNull(parsed)
        parsed!!
        assertEquals(SmartEntryKind.DEBT, parsed.kind)
        assertEquals("Akbank", parsed.institution)
        assertEquals(60_000.0, parsed.amount, 0.01)
        assertEquals(PlanType.INSTALLMENT, parsed.planType)
        assertEquals(12, parsed.installmentCount)
        assertEquals(3.49, parsed.monthlyInterestRate, 0.01)
        assertEquals(DebtCategory.LOAN, parsed.debtCategory)
        assertFalse(parsed.includeKkdfBsmv)
    }

    @Test
    fun smartDebtParser_parsesCreditCardWithDayOfMonth() {
        val parsed = SmartDebtParser.parse("Garanti kart 14.500 25inde", refToday)
        assertNotNull(parsed)
        parsed!!
        assertEquals(SmartEntryKind.DEBT, parsed.kind)
        assertEquals("Garanti BBVA", parsed.institution)
        assertEquals(DebtCategory.CREDIT_CARD, parsed.debtCategory)
        assertEquals(14_500.0, parsed.amount, 0.01)
        assertEquals(DateUtils.epochDayOf(2026, 5, 25), parsed.dueDateEpochDay)
    }

    @Test
    fun smartDebtParser_parsesSubscriptionIncomeLedgerAndShorthand() {
        val sub = SmartDebtParser.parse("Netflix 229,90 her ay", refToday)!!
        assertEquals(SmartEntryKind.DEBT, sub.kind)
        assertEquals(DebtCategory.SUBSCRIPTION_BILL, sub.debtCategory)
        assertEquals(PlanType.MONTHLY_RECURRING, sub.planType)
        assertEquals(229.90, sub.amount, 0.01)

        val income = SmartDebtParser.parse("Maaş 60bin her ay", refToday)!!
        assertEquals(SmartEntryKind.INCOME, income.kind)
        assertEquals(IncomeFrequency.MONTHLY_RECURRING, income.incomeFrequency)
        assertEquals(60_000.0, income.amount, 0.01)

        val payable = SmartDebtParser.parse("Ahmet'e 2.500 borç", refToday)!!
        assertEquals(SmartEntryKind.PERSONAL_LEDGER, payable.kind)
        assertEquals(LedgerDirection.PAYABLE, payable.ledgerDirection)
        assertEquals("Ahmet", payable.personName)
        assertEquals(2_500.0, payable.amount, 0.01)

        val receivable = SmartDebtParser.parse("Mehmet'ten 3k alacak", refToday)!!
        assertEquals(SmartEntryKind.PERSONAL_LEDGER, receivable.kind)
        assertEquals(LedgerDirection.RECEIVABLE, receivable.ledgerDirection)
        assertEquals("Mehmet", receivable.personName)
        assertEquals(3_000.0, receivable.amount, 0.01)

        assertNull(SmartDebtParser.parse("", refToday))
        assertNull(SmartDebtParser.parse("sadece yazı", refToday))
    }

    @Test
    fun smartDebtParser_parsesInsurancePoliciesWithInstallmentsAndStatutoryWindow() {
        val kasko = SmartDebtParser.parse("Kasko 18.000 6 taksit", refToday)!!
        assertEquals(SmartEntryKind.POLICY, kasko.kind)
        assertEquals(com.example.data.model.AnnualExpenseCategory.KASKO, kasko.policyCategory)
        assertEquals(18_000.0, kasko.amount, 0.01)
        assertEquals(6, kasko.installmentCount)
        assertEquals(30, kasko.policyCategory.legalRenewalWindowDays)

        val dask = SmartDebtParser.parse("DASK 1.850", refToday)!!
        assertEquals(SmartEntryKind.POLICY, dask.kind)
        assertEquals(com.example.data.model.AnnualExpenseCategory.DASK, dask.policyCategory)
        assertEquals(1_850.0, dask.amount, 0.01)
        assertEquals(1, dask.installmentCount)
        assertEquals(60, dask.policyCategory.legalRenewalWindowDays)

        val traffic = SmartDebtParser.parse("Trafik sigortası 9.500 3 taksit", refToday)!!
        assertEquals(SmartEntryKind.POLICY, traffic.kind)
        assertEquals(com.example.data.model.AnnualExpenseCategory.TRAFFIC_INSURANCE, traffic.policyCategory)
        assertEquals(9_500.0, traffic.amount, 0.01)
        assertEquals(3, traffic.installmentCount)
        assertEquals(14, traffic.policyCategory.legalRenewalWindowDays)

        val fire = SmartDebtParser.parse("Yangın sigortası 4.200 4 taksit", refToday)!!
        assertEquals(SmartEntryKind.POLICY, fire.kind)
        assertEquals(com.example.data.model.AnnualExpenseCategory.HOME_FIRE_INSURANCE, fire.policyCategory)
        assertEquals(4_200.0, fire.amount, 0.01)
        assertEquals(4, fire.installmentCount)
        assertEquals(30, fire.policyCategory.legalRenewalWindowDays)
    }

    @Test
    fun financialLabEngine_refinancingMinimumTrapAndEarlyPayoff() {
        val profitable = FinancialLabEngine.evaluateRefinancing(
            remainingPrincipalTry = 100_000.0,
            remainingMonths = 24,
            currentMonthlyRatePercent = 4.5,
            newMonthlyRatePercent = 2.9,
            newTermMonths = 24,
            fileFeeTry = 1_000.0,
            includeKkdfBsmv = true,
        )
        assertTrue(profitable.isProfitable)
        assertTrue(profitable.netSavingsTry > 0.0)

        val unprofitable = FinancialLabEngine.evaluateRefinancing(
            remainingPrincipalTry = 100_000.0,
            remainingMonths = 12,
            currentMonthlyRatePercent = 3.5,
            newMonthlyRatePercent = 3.4,
            newTermMonths = 12,
            fileFeeTry = 15_000.0,
            includeKkdfBsmv = true,
        )
        assertFalse(unprofitable.isProfitable)
        assertTrue(unprofitable.netSavingsTry < 0.0)

        // BDDK tier: < 50k => 20%, >= 50k => 40%
        val trapLow = FinancialLabEngine.simulateMinimumPaymentTrap(balanceTry = 20_000.0)
        assertEquals(20.0, trapLow.minimumRatioPercent, 0.01)
        assertTrue(trapLow.totalInterestAndTaxTry > 0.0)
        assertTrue(trapLow.monthsToPayOff > 12)

        val trapHigh = FinancialLabEngine.simulateMinimumPaymentTrap(balanceTry = 60_000.0)
        assertEquals(40.0, trapHigh.minimumRatioPercent, 0.01)
        assertTrue(trapHigh.monthsToPayOff < trapLow.monthsToPayOff)

        val early = FinancialLabEngine.evaluateEarlyLumpSum(
            remainingPrincipalTry = 80_000.0,
            remainingMonths = 24,
            monthlyRatePercent = 3.8,
            extraLumpSumTry = 20_000.0,
            includeKkdfBsmv = true,
        )
        assertTrue(early.monthsSaved > 0)
        assertTrue(early.interestAndTaxSaved > 0.0)
        assertTrue(early.newMonthlyPaymentSameTerm > 0.0)
    }

    @Test
    fun milestoneEngine_evaluatesEmptyAndFullFreedomLevels() {
        val empty = MilestoneEngine.evaluate(
            debtsCount = 0,
            archivedDebtsCount = 0,
            activeNonSubRemainingTry = 0.0,
            overdueCount = 0,
            onTimeStreak = 0,
            monthIncomeTry = 0.0,
            monthPlannedDebtTry = 0.0,
            totalAssetsAndStocksTry = 0.0,
            biometricLockEnabled = false,
            hasRecentBackup = false,
        )
        assertEquals(8, empty.totalCount)
        assertEquals("Başlangıç", empty.levelTitleTr)
        assertTrue(empty.unlockedCount <= 1)

        val master = MilestoneEngine.evaluate(
            debtsCount = 3,
            archivedDebtsCount = 3,
            activeNonSubRemainingTry = 0.0,
            overdueCount = 0,
            onTimeStreak = 12,
            monthIncomeTry = 80_000.0,
            monthPlannedDebtTry = 20_000.0,
            totalAssetsAndStocksTry = 250_000.0,
            biometricLockEnabled = true,
            hasRecentBackup = true,
        )
        assertEquals(8, master.unlockedCount)
        assertEquals("Özgürlük Lideri", master.levelTitleTr)
    }
}
