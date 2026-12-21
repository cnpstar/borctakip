package com.example

import com.example.data.DateUtils
import com.example.data.DebtEditRequest
import com.example.data.DebtRestructuringEngine
import com.example.data.ScheduleRestructureMode
import com.example.data.model.AmountInputMode
import com.example.data.model.DebtCategory
import com.example.data.model.DebtEntity
import com.example.data.model.DebtWithInstallments
import com.example.data.model.ExchangeRateState
import com.example.data.model.InstallmentEntity
import com.example.data.model.PlanType
import com.example.data.model.SavingsAssetEntity
import com.example.data.model.SavingsAssetType
import com.example.data.model.SavingsAssetValuation
import com.example.data.network.GeminiFinancialService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VadePlanNewFeaturesTest {

    private fun sampleDebtWithTwoPaidThreeUnpaid(): DebtWithInstallments {
        val baseDay = 20_100L
        val debt = DebtEntity(
            id = 42L,
            title = "İhtiyaç Kredisi",
            institution = "Örnek Bank",
            category = DebtCategory.LOAN,
            planType = PlanType.INSTALLMENT,
            totalAmount = 50_000.0,
            installmentCount = 5,
            firstDueDateEpochDay = baseDay,
            maturityDateEpochDay = DateUtils.addMonths(baseDay, 4),
            reminderDaysBefore = 3,
            principalAmount = 40_000.0,
            monthlyInterestRate = 3.5,
            includeKkdfBsmv = true,
            originalTermMonths = 5,
            priorPaidInstallments = 0,
        )
        val installments = listOf(
            InstallmentEntity(
                id = 1L,
                debtId = 42L,
                installmentNumber = 1,
                totalInstallments = 5,
                amount = 10_000.0,
                dueDateEpochDay = baseDay,
                isPaid = true,
                paidAtMillis = 1_700_000_001L,
            ),
            InstallmentEntity(
                id = 2L,
                debtId = 42L,
                installmentNumber = 2,
                totalInstallments = 5,
                amount = 10_000.0,
                dueDateEpochDay = DateUtils.addMonths(baseDay, 1),
                isPaid = true,
                paidAtMillis = 1_700_000_002L,
            ),
            InstallmentEntity(
                id = 3L,
                debtId = 42L,
                installmentNumber = 3,
                totalInstallments = 5,
                amount = 10_000.0,
                dueDateEpochDay = DateUtils.addMonths(baseDay, 2),
                isPaid = false,
            ),
            InstallmentEntity(
                id = 4L,
                debtId = 42L,
                installmentNumber = 4,
                totalInstallments = 5,
                amount = 10_000.0,
                dueDateEpochDay = DateUtils.addMonths(baseDay, 3),
                isPaid = false,
            ),
            InstallmentEntity(
                id = 5L,
                debtId = 42L,
                installmentNumber = 5,
                totalInstallments = 5,
                amount = 10_000.0,
                dueDateEpochDay = DateUtils.addMonths(baseDay, 4),
                isPaid = false,
            ),
        )
        return DebtWithInstallments(debt = debt, installments = installments)
    }

    @Test
    fun ruleA_metadataOnly_preservesAllInstallments() {
        val existing = sampleDebtWithTwoPaidThreeUnpaid()
        val plan = DebtRestructuringEngine.buildPlan(
            existing = existing,
            request = DebtEditRequest(
                title = "Yenilenmiş Kredi Adı",
                institution = "Yeni Banka",
                category = DebtCategory.OVERDRAFT,
                planType = PlanType.INSTALLMENT,
                reminderDaysBefore = 5,
                tags = listOf("ev", "tadilat"),
                notes = "Güncel not",
                restructureMode = ScheduleRestructureMode.METADATA_ONLY,
            ),
        )

        assertFalse(plan.shouldUpdateInstallments)
        assertFalse(plan.replaceAll)
        assertTrue(plan.updatedPaidInstallments.isEmpty())
        assertTrue(plan.newUnpaidInstallments.isEmpty())
        assertEquals("Yenilenmiş Kredi Adı", plan.updatedDebt.title)
        assertEquals("Yeni Banka", plan.updatedDebt.institution)
        assertEquals(DebtCategory.OVERDRAFT, plan.updatedDebt.category)
        assertEquals(5, plan.updatedDebt.reminderDaysBefore)
    }

    @Test
    fun ruleB_preservePaid_rebuildsUnpaid_withExactKurusRounding() {
        val existing = sampleDebtWithTwoPaidThreeUnpaid()
        val plan = DebtRestructuringEngine.buildPlan(
            existing = existing,
            request = DebtEditRequest(
                title = existing.debt.title,
                institution = existing.debt.institution,
                category = existing.debt.category,
                planType = PlanType.INSTALLMENT,
                reminderDaysBefore = 3,
                tags = emptyList(),
                notes = "",
                restructureMode = ScheduleRestructureMode.PRESERVE_PAID_REBUILD_UNPAID,
                scheduleAmountValue = 10_000.0,
                amountInputMode = AmountInputMode.TOTAL_DEBT,
                scheduleInstallmentCount = 3,
                scheduleFirstDueDateEpochDay = existing.sortedInstallments[2].dueDateEpochDay,
            ),
        )

        assertTrue(plan.shouldUpdateInstallments)
        assertFalse(plan.replaceAll)
        // Paid installments preserved with original IDs and paidAtMillis
        assertEquals(2, plan.updatedPaidInstallments.size)
        assertEquals(1_700_000_001L, plan.updatedPaidInstallments[0].paidAtMillis)
        assertEquals(1_700_000_002L, plan.updatedPaidInstallments[1].paidAtMillis)
        assertEquals(5, plan.updatedPaidInstallments[0].totalInstallments)

        // Unpaid installments: 10,000 / 3 = 3333.33, 3333.33, 3333.34
        assertEquals(3, plan.newUnpaidInstallments.size)
        assertEquals(3333.33, plan.newUnpaidInstallments[0].amount, 0.001)
        assertEquals(3333.33, plan.newUnpaidInstallments[1].amount, 0.001)
        assertEquals(3333.34, plan.newUnpaidInstallments[2].amount, 0.001)
        val unpaidSum = plan.newUnpaidInstallments.sumOf { it.amount }
        assertEquals(10_000.0, unpaidSum, 0.001)
        assertEquals(30_000.0, plan.updatedDebt.totalAmount, 0.001)
    }

    @Test
    fun ruleB_earlyPartialPayoff_forwardAmortization_rebuildsRemainingSchedule() {
        val existing = sampleDebtWithTwoPaidThreeUnpaid()
        val plan = DebtRestructuringEngine.buildPlan(
            existing = existing,
            request = DebtEditRequest(
                title = existing.debt.title,
                institution = existing.debt.institution,
                category = DebtCategory.LOAN,
                planType = PlanType.INSTALLMENT,
                reminderDaysBefore = 3,
                tags = emptyList(),
                notes = "Ara ödeme sonrası yeni anapara",
                monthlyInterestRate = 3.0,
                includeKkdfBsmv = true,
                restructureMode = ScheduleRestructureMode.PRESERVE_PAID_REBUILD_UNPAID,
                scheduleAmountValue = 20_000.0,
                amountInputMode = AmountInputMode.PRINCIPAL_WITH_INTEREST,
                scheduleInstallmentCount = 4,
                scheduleFirstDueDateEpochDay = existing.sortedInstallments[2].dueDateEpochDay,
            ),
        )

        assertEquals(2, plan.updatedPaidInstallments.size)
        assertEquals(4, plan.newUnpaidInstallments.size)
        assertEquals(6, plan.updatedDebt.installmentCount)
        assertTrue(plan.newUnpaidInstallments.all { it.amount > 5_000.0 })
        assertEquals(20_000.0, plan.updatedDebt.principalAmount, 0.001)
    }

    @Test
    fun ruleC_fullRebuild_replacesAllInstallments() {
        val existing = sampleDebtWithTwoPaidThreeUnpaid()
        val plan = DebtRestructuringEngine.buildPlan(
            existing = existing,
            request = DebtEditRequest(
                title = existing.debt.title,
                institution = existing.debt.institution,
                category = existing.debt.category,
                planType = PlanType.INSTALLMENT,
                reminderDaysBefore = 3,
                tags = emptyList(),
                notes = "",
                restructureMode = ScheduleRestructureMode.FULL_REBUILD,
                scheduleAmountValue = 24_000.0,
                amountInputMode = AmountInputMode.TOTAL_DEBT,
                scheduleInstallmentCount = 4,
                scheduleFirstDueDateEpochDay = existing.debt.firstDueDateEpochDay,
            ),
        )

        assertTrue(plan.shouldUpdateInstallments)
        assertTrue(plan.replaceAll)
        assertTrue(plan.updatedPaidInstallments.isEmpty())
        assertEquals(4, plan.newUnpaidInstallments.size)
        assertEquals(6_000.0, plan.newUnpaidInstallments[0].amount, 0.001)
        assertEquals(24_000.0, plan.updatedDebt.totalAmount, 0.001)
    }

    @Test
    fun savingsAssetValuation_goldKaratCoinsSilverPlatinumAndOverrides() {
        val fx = ExchangeRateState(
            usdToTry = 40.0,
            eurToTry = 44.0,
            goldGramTry = 4_000.0,
            silverGramTry = 50.0,
            platinumGramTry = 1_500.0,
        )

        assertEquals(4_000.0, SavingsAssetValuation.marketUnitPriceTry(SavingsAssetType.GOLD_24K, fx)!!, 0.01)
        assertEquals(3_664.0, SavingsAssetValuation.marketUnitPriceTry(SavingsAssetType.GOLD_22K, fx)!!, 0.01)
        assertEquals(3_000.0, SavingsAssetValuation.marketUnitPriceTry(SavingsAssetType.GOLD_18K, fx)!!, 0.01)
        assertEquals(2_340.0, SavingsAssetValuation.marketUnitPriceTry(SavingsAssetType.GOLD_14K, fx)!!, 0.01)
        assertEquals(6_420.0, SavingsAssetValuation.marketUnitPriceTry(SavingsAssetType.GOLD_QUARTER, fx)!!, 0.01)
        assertEquals(12_840.0, SavingsAssetValuation.marketUnitPriceTry(SavingsAssetType.GOLD_HALF, fx)!!, 0.01)
        assertEquals(25_680.0, SavingsAssetValuation.marketUnitPriceTry(SavingsAssetType.GOLD_FULL, fx)!!, 0.01)
        assertEquals(26_460.0, SavingsAssetValuation.marketUnitPriceTry(SavingsAssetType.GOLD_REPUBLIC, fx)!!, 0.01)
        assertEquals(50.0, SavingsAssetValuation.marketUnitPriceTry(SavingsAssetType.SILVER_GRAM, fx)!!, 0.01)
        assertEquals(1_500.0, SavingsAssetValuation.marketUnitPriceTry(SavingsAssetType.PLATINUM_GRAM, fx)!!, 0.01)

        // 50 gram 24K gold bought at 3000 TL -> worth 200,000 TL, P/L = +50,000 TL (+33.33%)
        val fiftyGramGold = SavingsAssetEntity(
            id = 1L,
            title = "50 gr Altın",
            assetType = SavingsAssetType.GOLD_24K,
            quantity = 50.0,
            purchaseUnitPriceTry = 3_000.0,
        )
        val evalGold = SavingsAssetValuation.evaluate(fiftyGramGold, fx)
        assertEquals(200_000.0, evalGold.currentValueTry!!, 0.01)
        assertEquals(150_000.0, evalGold.totalCostTry!!, 0.01)
        assertEquals(50_000.0, evalGold.profitLossTry!!, 0.01)
        assertEquals(33.333, evalGold.profitLossPercent!!, 0.01)
        assertFalse(evalGold.isCustomPriceOverride)
        assertTrue(evalGold.isSpotDerivedEstimate)

        // Custom jeweler price override takes precedence over spot rate
        val braceletCustom = SavingsAssetEntity(
            id = 2L,
            title = "22K Bilezik",
            assetType = SavingsAssetType.GOLD_22K,
            quantity = 20.0,
            customUnitPriceTry = 3_800.0,
        )
        val evalCustom = SavingsAssetValuation.evaluate(braceletCustom, fx)
        assertEquals(76_000.0, evalCustom.currentValueTry!!, 0.01)
        assertTrue(evalCustom.isCustomPriceOverride)
        assertFalse(evalCustom.isSpotDerivedEstimate)
        assertTrue(SavingsAssetValuation.SPOT_SPREAD_DISCLAIMER_TR.contains("kuyumcu"))
    }

    @Test
    fun geminiSanitizeSensitiveText_redactsApiKeys() {
        val fakeKey = "AIzaSyDummyTestKey1234567890ABCDEFG"
        val rawError = "Request failed for https://generativelanguage.googleapis.com/v1beta?key=$fakeKey (429)"
        val sanitized = GeminiFinancialService.sanitizeSensitiveText(rawError, fakeKey)

        assertNotNull(sanitized)
        assertFalse(sanitized.contains(fakeKey))
        assertFalse(sanitized.contains("AIzaSy"))
        assertTrue(sanitized.contains("***"))
    }
}
