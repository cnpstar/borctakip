package com.example

import com.example.data.BackupManager
import com.example.data.DateUtils
import com.example.data.DebtEditRequest
import com.example.data.DebtPayoffSimulator
import com.example.data.DebtRestructuringEngine
import com.example.data.InterestCalculator
import com.example.data.PayoffStrategy
import com.example.data.ScheduleRestructureMode
import com.example.data.model.DebtCategory
import com.example.data.model.DebtEntity
import com.example.data.model.DebtWithInstallments
import com.example.data.model.IncomeCategory
import com.example.data.model.IncomeEntity
import com.example.data.model.IncomeFrequency
import com.example.data.model.InstallmentEntity
import com.example.data.model.LedgerCurrency
import com.example.data.model.PlanType
import com.example.data.model.SavingsAssetType
import com.example.security.Base64Codec
import com.example.security.SecretCipher
import com.example.security.SecretDecryptResult
import com.example.security.SecretKeyProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64
import java.util.Calendar
import java.util.TimeZone
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class VadePlanHardeningTest {

    private class InMemoryAesKeyProvider : SecretKeyProvider {
        var resetCount: Int = 0
        private var key: SecretKey = generate()

        private fun generate(): SecretKey =
            KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

        override fun getOrCreateKey(): SecretKey = key

        override fun resetKey() {
            resetCount++
            key = generate()
        }
    }

    private object JvmBase64Codec : Base64Codec {
        override fun encode(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)
        override fun decode(value: String): ByteArray = Base64.getDecoder().decode(value)
    }

    @Test
    fun secretCipher_encryptDecryptRoundtrip_andLegacyPlaintextDetection() {
        val keyProvider = InMemoryAesKeyProvider()
        val cipher = SecretCipher(keyProvider = keyProvider, base64 = JvmBase64Codec)

        val secret = "AIzaSyTestSecretKey_1234567890"
        val encrypted = cipher.encrypt(secret)

        assertTrue(encrypted.startsWith(SecretCipher.ENCRYPTED_PREFIX))
        assertNotEquals(secret, encrypted)
        assertFalse(encrypted.contains(secret))

        val decrypted = cipher.decrypt(encrypted)
        assertTrue(decrypted is SecretDecryptResult.Success)
        val success = decrypted as SecretDecryptResult.Success
        assertEquals(secret, success.plainText)
        assertFalse(success.needsMigration)

        // Legacy plaintext key triggers needsMigration without breaking existing users
        val legacyResult = cipher.decrypt(secret)
        assertTrue(legacyResult is SecretDecryptResult.Success)
        val legacySuccess = legacyResult as SecretDecryptResult.Success
        assertEquals(secret, legacySuccess.plainText)
        assertTrue(legacySuccess.needsMigration)
    }

    @Test
    fun secretCipher_corruptedOrInvalidatedKey_returnsCorruptedWithoutCrash() {
        val keyProvider = InMemoryAesKeyProvider()
        val cipher = SecretCipher(keyProvider = keyProvider, base64 = JvmBase64Codec)

        val encrypted = cipher.encrypt("AIzaSyWillInvalidateKey")
        val siblingEncrypted = cipher.encrypt("AIzaSySiblingMustSurvive")
        // Simulate Keystore invalidation by rotating key underneath
        keyProvider.resetKey()
        val resetsBefore = keyProvider.resetCount

        val afterKeyInvalidation = cipher.decrypt(encrypted)
        assertEquals(SecretDecryptResult.Corrupted, afterKeyInvalidation)
        // Decryption failure must NEVER reset the shared master key
        assertEquals(resetsBefore, keyProvider.resetCount)

        // Fresh value encrypted under current key still decrypts after a corrupted sibling
        val freshEncrypted = cipher.encrypt("AIzaSyFreshSecretStillValid")
        assertEquals(SecretDecryptResult.Corrupted, cipher.decrypt(siblingEncrypted))
        assertEquals(resetsBefore, keyProvider.resetCount)
        val freshDecrypted = cipher.decrypt(freshEncrypted)
        assertTrue(freshDecrypted is SecretDecryptResult.Success)
        assertEquals("AIzaSyFreshSecretStillValid", (freshDecrypted as SecretDecryptResult.Success).plainText)

        // Corrupted Base64 payload also fails gracefully without wiping key
        val badBase64 = cipher.decrypt("${SecretCipher.ENCRYPTED_PREFIX}***not-valid-base64***")
        assertEquals(SecretDecryptResult.Corrupted, badBase64)
        assertEquals(resetsBefore, keyProvider.resetCount)
    }

    @Test
    fun backupCsv_usesTurkishCommaDecimals_andNeutralizesFormulaInjection() {
        assertEquals("1250,50", BackupManager.formatCsvDecimal(1250.5))
        assertEquals("'=SUM(A1:A10)", BackupManager.csvEscape("=SUM(A1:A10)"))
        assertEquals("'+1+2", BackupManager.csvEscape("+1+2"))
        assertEquals("'-100", BackupManager.csvEscape("-100"))
        assertEquals("'@cmd", BackupManager.csvEscape("@cmd"))
        assertEquals("'\t=2+2", BackupManager.csvEscape("\t=2+2"))
        assertEquals("' =2+2", BackupManager.csvEscape("\r=2+2"))

        val income = IncomeEntity(
            id = 1L,
            title = "=CMD|' /C calc'!A0",
            source = "İşveren",
            category = IncomeCategory.SALARY,
            frequency = IncomeFrequency.MONTHLY_RECURRING,
            amount = 45_250.75,
            dateEpochDay = DateUtils.epochDayOf(2026, 3, 15),
        )
        val csv = BackupManager.exportToCsv(
            debts = emptyList(),
            incomes = listOf(income),
            goals = emptyList(),
            personalLedger = emptyList(),
            annualExpenses = emptyList(),
        )
        assertTrue(csv.contains("45250,75"))
        assertTrue(csv.contains("'=CMD|' /C calc'!A0"))
    }

    @Test
    fun dateUtils_localTimezoneEpochDay_monthEndAnchor_andNegativeCompactCurrency() {
        // 2026-03-10 00:30 in UTC+3 is still 2026-03-09 21:30 in UTC
        val trTz = TimeZone.getTimeZone("GMT+03:00")
        val cal = Calendar.getInstance(trTz).apply {
            clear()
            set(2026, Calendar.MARCH, 10, 0, 30, 0)
        }
        val localEpoch = DateUtils.millisLocalToEpochDay(cal.timeInMillis, trTz)
        val utcEpoch = DateUtils.millisUtcToEpochDay(cal.timeInMillis)
        assertEquals(DateUtils.epochDayOf(2026, 3, 10), localEpoch)
        assertEquals(DateUtils.epochDayOf(2026, 3, 9), utcEpoch)

        // Month-end anchor: Jan 31 -> Feb 28 -> Mar 31 -> Apr 30 -> May 31
        val jan31 = DateUtils.epochDayOf(2026, 1, 31)
        val feb28 = DateUtils.addMonthsAnchored(31, jan31, 1)
        val mar31 = DateUtils.addMonthsAnchored(31, feb28, 1)
        val apr30 = DateUtils.addMonthsAnchored(31, mar31, 1)
        val may31 = DateUtils.addMonthsAnchored(31, apr30, 1)
        assertEquals(DateUtils.epochDayOf(2026, 2, 28), feb28)
        assertEquals(DateUtils.epochDayOf(2026, 3, 31), mar31)
        assertEquals(DateUtils.epochDayOf(2026, 4, 30), apr30)
        assertEquals(DateUtils.epochDayOf(2026, 5, 31), may31)

        // Negative compact currency formatting
        assertEquals("-25B ₺", DateUtils.formatCompactCurrency(-25_000.0))
        assertEquals("-1,5M ₺", DateUtils.formatCompactCurrency(-1_500_000.0))
        assertEquals("-500 ₺", DateUtils.formatCompactCurrency(-500.0))
    }

    @Test
    fun goldMultipliers_areMathematicallyConsistent() {
        assertEquals(1.605, LedgerCurrency.QUARTER_GOLD_GRAMS, 0.0001)
        assertEquals(1.605, SavingsAssetType.GOLD_QUARTER.goldGramMultiplier!!, 0.0001)
        assertEquals(
            SavingsAssetType.GOLD_HALF.goldGramMultiplier!!,
            LedgerCurrency.QUARTER_GOLD_GRAMS * 2.0,
            0.0001,
        )
        assertEquals(
            SavingsAssetType.GOLD_FULL.goldGramMultiplier!!,
            LedgerCurrency.QUARTER_GOLD_GRAMS * 4.0,
            0.0001,
        )
    }

    @Test
    fun interestCalculator_kkdfDefaultsAndRevolvingBreakdownConsistency() {
        assertTrue(InterestCalculator.defaultIncludeKkdfBsmv(DebtCategory.LOAN))
        assertTrue(InterestCalculator.defaultIncludeKkdfBsmv(DebtCategory.OVERDRAFT))
        assertTrue(InterestCalculator.defaultIncludeKkdfBsmv(DebtCategory.CASH_ADVANCE))
        assertTrue(InterestCalculator.defaultIncludeKkdfBsmv(DebtCategory.CREDIT_CARD))
        assertFalse(InterestCalculator.defaultIncludeKkdfBsmv(DebtCategory.SUBSCRIPTION_BILL))
        assertFalse(InterestCalculator.defaultIncludeKkdfBsmv(DebtCategory.OTHER))

        val due = DateUtils.todayEpochDay() + 10L
        val cardDebt = DebtEntity(
            id = 10L,
            title = "Kredi Kartı",
            category = DebtCategory.CREDIT_CARD,
            planType = PlanType.MONTHLY_RECURRING,
            totalAmount = 10_000.0,
            installmentCount = 1,
            firstDueDateEpochDay = due,
            maturityDateEpochDay = due,
            principalAmount = 10_000.0,
            monthlyInterestRate = 4.0,
            includeKkdfBsmv = true,
        )
        val inst = InstallmentEntity(
            id = 100L,
            debtId = 10L,
            installmentNumber = 1,
            totalInstallments = 1,
            amount = 10_000.0,
            dueDateEpochDay = due,
            isPaid = false,
        )
        val breakdown = InterestCalculator.computeDebtCostBreakdown(
            DebtWithInstallments(cardDebt, listOf(inst))
        )
        val row = breakdown.installmentBreakdowns[100L]!!
        // Top summary and row use identical revolving assumption
        assertEquals(breakdown.principalTotal, row.principalPart, 0.01)
        assertEquals(breakdown.netInterestTotal, row.netInterestPart, 0.01)
        assertEquals(breakdown.kkdfTotal, row.kkdfPart, 0.01)
        assertEquals(breakdown.bsmvTotal, row.bsmvPart, 0.01)
        assertEquals(breakdown.grandTotal, row.payment, 0.01)
        assertEquals(10_520.0, row.payment, 0.01)
    }

    @Test
    fun payoffSimulator_zeroExtraPaymentRollsOverFreedBudget_andSinglePeriodClosesInOneMonth() {
        val today = DateUtils.todayEpochDay()

        // Single-period recurring debt with high interest must NOT stretch to 2 months
        val singleCard = DebtWithInstallments(
            debt = DebtEntity(
                id = 1L,
                title = "Kart Ekstresi",
                category = DebtCategory.CREDIT_CARD,
                planType = PlanType.MONTHLY_RECURRING,
                totalAmount = 10_000.0,
                installmentCount = 1,
                firstDueDateEpochDay = today,
                maturityDateEpochDay = today,
                monthlyInterestRate = 4.5,
                includeKkdfBsmv = true,
            ),
            installments = listOf(
                InstallmentEntity(
                    id = 11L,
                    debtId = 1L,
                    installmentNumber = 1,
                    totalInstallments = 1,
                    amount = 10_000.0,
                    dueDateEpochDay = today,
                    isPaid = false,
                )
            ),
        )
        val singleResult = DebtPayoffSimulator.simulate(
            debts = listOf(singleCard),
            monthlyExtraPayment = 0.0,
            strategy = PayoffStrategy.AVALANCHE,
        )
        assertEquals(1, singleResult.simulatedMonthsRemaining)
        assertEquals(1, singleResult.debtOutcomes.first().simulatedMonths)

        // Two debts with 0 TL extra payment: 2-month debt frees up 5,000 TL/mo into 12-month loan
        val shortDebt = DebtWithInstallments(
            debt = DebtEntity(
                id = 2L,
                title = "Kısa Taksit",
                category = DebtCategory.LOAN,
                planType = PlanType.INSTALLMENT,
                totalAmount = 10_000.0,
                installmentCount = 2,
                firstDueDateEpochDay = today,
                maturityDateEpochDay = DateUtils.addMonths(today, 1),
                monthlyInterestRate = 2.0,
                includeKkdfBsmv = true,
            ),
            installments = (0 until 2).map { i ->
                InstallmentEntity(
                    id = 20L + i,
                    debtId = 2L,
                    installmentNumber = i + 1,
                    totalInstallments = 2,
                    amount = 5_000.0,
                    dueDateEpochDay = DateUtils.addMonths(today, i),
                    isPaid = false,
                )
            },
        )
        val longDebt = DebtWithInstallments(
            debt = DebtEntity(
                id = 3L,
                title = "Uzun Kredi",
                category = DebtCategory.LOAN,
                planType = PlanType.INSTALLMENT,
                totalAmount = 60_000.0,
                installmentCount = 12,
                firstDueDateEpochDay = today,
                maturityDateEpochDay = DateUtils.addMonths(today, 11),
                monthlyInterestRate = 4.0,
                includeKkdfBsmv = true,
            ),
            installments = (0 until 12).map { i ->
                InstallmentEntity(
                    id = 30L + i,
                    debtId = 3L,
                    installmentNumber = i + 1,
                    totalInstallments = 12,
                    amount = 5_000.0,
                    dueDateEpochDay = DateUtils.addMonths(today, i),
                    isPaid = false,
                )
            },
        )

        val rolloverResult = DebtPayoffSimulator.simulate(
            debts = listOf(shortDebt, longDebt),
            monthlyExtraPayment = 0.0,
            strategy = PayoffStrategy.SNOWBALL,
        )
        assertTrue("Expected rollover monthsSaved > 0 with 0 TL extra", rolloverResult.monthsSaved > 0)
        assertTrue(
            "Expected rollover estimatedInterestSaved > 0 with 0 TL extra",
            rolloverResult.estimatedInterestSaved > 0.0,
        )
    }

    @Test
    fun debtRestructuringEngine_propagatesIsAutoPay() {
        val due = DateUtils.epochDayOf(2026, 4, 15)
        val existing = DebtWithInstallments(
            debt = DebtEntity(
                id = 9L,
                title = "İnternet Faturası",
                category = DebtCategory.SUBSCRIPTION_BILL,
                planType = PlanType.MONTHLY_RECURRING,
                totalAmount = 500.0,
                installmentCount = 1,
                firstDueDateEpochDay = due,
                maturityDateEpochDay = due,
                isAutoPay = false,
            ),
            installments = listOf(
                InstallmentEntity(
                    id = 91L,
                    debtId = 9L,
                    installmentNumber = 1,
                    totalInstallments = 1,
                    amount = 500.0,
                    dueDateEpochDay = due,
                    isPaid = false,
                )
            ),
        )
        val plan = DebtRestructuringEngine.buildPlan(
            existing = existing,
            request = DebtEditRequest(
                title = existing.debt.title,
                institution = "ISP",
                category = DebtCategory.SUBSCRIPTION_BILL,
                planType = PlanType.MONTHLY_RECURRING,
                reminderDaysBefore = 2,
                isAutoPay = true,
                tags = emptyList(),
                notes = "",
                restructureMode = ScheduleRestructureMode.METADATA_ONLY,
            ),
        )
        assertTrue(plan.updatedDebt.isAutoPay)
    }
}
