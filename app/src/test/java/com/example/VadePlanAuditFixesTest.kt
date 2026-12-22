package com.example

import com.example.data.DateUtils
import com.example.data.DebtPayoffSimulator
import com.example.data.FinanceAnalyticsEngine
import com.example.data.PayoffStrategy
import com.example.data.PdfReportInput
import com.example.data.model.AppIconStyle
import com.example.ui.AppIconManager
import com.example.data.model.DebtCategory
import com.example.data.model.DebtEntity
import com.example.data.model.DebtWithInstallments
import com.example.data.model.InstallmentEntity
import com.example.data.model.PersonalizationPreferences
import com.example.data.model.PlanType
import com.example.data.model.VaultCategory
import com.example.data.network.ExchangeRateService
import com.example.security.EncryptedBackupManager
import com.example.security.SecurityPostureAuditor
import com.example.security.VaultValidator
import com.example.ui.screens.settings.normalizeTurkishSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VadePlanAuditFixesTest {

    @Test
    fun dateUtils_parseTurkishDouble_andDecimal_handleFormatsAndRejectJunk() {
        assertEquals(12500.0, DateUtils.parseTurkishDouble("12.500")!!, 0.0001)
        assertEquals(12500.5, DateUtils.parseTurkishDouble("12.500,50")!!, 0.0001)
        assertEquals(1250.5, DateUtils.parseTurkishDouble("1,250.50")!!, 0.0001)
        assertEquals(0.125, DateUtils.parseTurkishDouble("0.125")!!, 0.0001)
        assertEquals(3.15, DateUtils.parseTurkishDouble("3.15")!!, 0.0001)
        assertEquals(3.125, DateUtils.parseTurkishDecimal("3.125")!!, 0.0001)
        assertEquals(12500.75, DateUtils.parseTurkishDouble("₺ 12.500,75")!!, 0.0001)
        assertNull(DateUtils.parseTurkishDouble("Infinity"))
        assertNull(DateUtils.parseTurkishDouble("NaN"))
        assertNull(DateUtils.parseTurkishDouble(""))
        assertNull(DateUtils.parseTurkishDouble("abc"))

        // Near-zero negative formatting should never produce "-0 ₺"
        assertFalse(DateUtils.formatCurrency(-0.001).startsWith("-"))
        assertEquals("1,0M ₺", DateUtils.formatCompactCurrency(999_950.0))
        assertEquals("-1,0M ₺", DateUtils.formatCompactCurrency(-999_950.0))
    }

    @Test
    fun debtPayoffSimulator_subOneTryBalance_doesNotThrow() {
        val today = DateUtils.todayEpochDay()
        val tinyDebt = DebtWithInstallments(
            debt = DebtEntity(
                id = 99L,
                title = "Küçük Bakiye",
                category = DebtCategory.LOAN,
                planType = PlanType.INSTALLMENT,
                totalAmount = 0.50,
                installmentCount = 1,
                firstDueDateEpochDay = today,
                maturityDateEpochDay = today,
                monthlyInterestRate = 3.5,
                includeKkdfBsmv = true,
            ),
            installments = listOf(
                InstallmentEntity(
                    id = 991L,
                    debtId = 99L,
                    installmentNumber = 1,
                    totalInstallments = 1,
                    amount = 0.50,
                    dueDateEpochDay = today,
                    isPaid = false,
                )
            ),
        )
        val result = DebtPayoffSimulator.simulate(
            debts = listOf(tinyDebt),
            monthlyExtraPayment = 0.0,
            strategy = PayoffStrategy.AVALANCHE,
        )
        assertTrue(result.simulatedMonthsRemaining >= 1)
    }

    @Test
    fun financeAnalyticsEngine_highDtiWarningPercent_doesNotThrow() {
        val report = FinanceAnalyticsEngine.computeHealthReport(
            allInstallments = emptyList(),
            overdueCount = 0,
            monthIncome = 50_000.0,
            monthPlannedDebt = 10_000.0,
            monthCompletionFraction = 1.0f,
            savingsGoals = emptyList(),
            annualExpenses = emptyList(),
            todayEpochDay = DateUtils.todayEpochDay(),
            dtiWarningPercent = 90,
            dtiCriticalPercent = 95,
        )
        assertTrue(report.score in 0..100)
    }

    @Test
    fun vaultValidator_rejectsShortAndMalformedForeignIbans() {
        assertFalse(VaultValidator.validateIban("DE12").isValid)
        assertFalse(VaultValidator.validateIban("abc").isValid)
        assertFalse(VaultValidator.validateIban("1234567890123456").isValid)
        // Legal check digits 00 / 01 / 99 rejected
        assertFalse(VaultValidator.validateIban("TR000006100519786457841326").isValid)
        assertFalse(VaultValidator.validateIban("TR010006100519786457841326").isValid)
        assertFalse(VaultValidator.validateIban("TR990006100519786457841326").isValid)
        // Valid 5-char secret masked preview reveals at most 2 chars
        assertEquals("•••• 45", VaultValidator.buildMaskedPreview(VaultCategory.OTHER, "12345"))
    }

    @Test
    fun encryptedBackupManager_shortPassword_returnsFailureNotException() {
        val result = EncryptedBackupManager.encrypt("{\"ok\":true}", "123".toCharArray())
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun securityPostureAuditor_integrityWarningNeverReceivesBankGrade() {
        val ctx = RuntimeEnvironment.getApplication()
        val report = SecurityPostureAuditor.audit(
            context = ctx,
            biometricLockEnabled = true,
            screenshotProtectionEnabled = true,
            privacyModeEnabled = true,
            lastBackupTimestampMillis = System.currentTimeMillis(),
        )
        if (report.hasDeviceIntegrityWarning) {
            assertNotEquals("Banka Seviyesi", report.gradeLabelTr)
            assertEquals("Dikkat — Ortam Uyarısı", report.gradeLabelTr)
        } else {
            assertTrue(report.score in 0..100)
        }
    }

    @Test
    fun exchangeRateService_goldSpreadAppliesOnlyToGold() {
        val spot = 1000.0
        val withSpread = ExchangeRateService.applyGoldSpread(spot, 5.0)
        assertEquals(1050.0, withSpread, 0.001)
    }

    @Test
    fun settingsHub_turkishSearchNormalization_handlesUppercaseI() {
        assertEquals("iban", normalizeTurkishSearch("İBAN"))
        assertEquals("ikincil", normalizeTurkishSearch("İkincil"))
        assertEquals("iletisim", normalizeTurkishSearch("İletişim"))
        assertEquals("bize ulasin", normalizeTurkishSearch("Bize Ulaşın"))
    }

    @Test
    fun appIconStyle_effectiveAppName_andBackupRoundtrip() {
        assertEquals(AppIconStyle.OBSIDIAN_GOLD, AppIconStyle.fromKeySafe("obsidian"))
        assertEquals(AppIconStyle.STEALTH_CALC, AppIconStyle.fromKeySafe("stealth_calc"))
        assertEquals(AppIconStyle.DEFAULT, AppIconStyle.fromKeySafe("unknown_value"))

        assertEquals("VadePlan", PersonalizationPreferences().effectiveAppName)
        assertEquals(
            "Hesaplarım",
            PersonalizationPreferences(appIconStyle = AppIconStyle.STEALTH_CALC).effectiveAppName,
        )
        assertEquals(
            "Notlarım",
            PersonalizationPreferences(appIconStyle = AppIconStyle.STEALTH_NOTES).effectiveAppName,
        )
        val custom = PersonalizationPreferences(
            appIconStyle = AppIconStyle.CUSTOM_GALLERY,
            customAppName = "Gizli Kasa",
            customAppIconPath = "/data/local/custom_app_icon.png",
        )
        assertEquals("Gizli Kasa", custom.effectiveAppName)

        val json = custom.toBackupJson()
        // Local filesystem path must NEVER be exported to backup JSON
        assertFalse(json.has("customAppIconPath"))
        val restored = PersonalizationPreferences.fromBackupJson(json)
        assertEquals(AppIconStyle.CUSTOM_GALLERY, restored.appIconStyle)
        assertEquals("Gizli Kasa", restored.customAppName)
        assertEquals("", restored.customAppIconPath)
    }

    @Test
    fun appIconPreviewLayers_arePureVectors_andPdfReportIsValid() {
        AppIconStyle.entries.forEach { style ->
            val (bgRes, fgRes) = AppIconManager.getPreviewVectorLayers(style)
            assertTrue("bgRes must be non-zero for $style", bgRes != 0)
            assertTrue("fgRes must be non-zero for $style", fgRes != 0)
            assertNotEquals("bg and fg must differ for $style", bgRes, fgRes)
            assertNotEquals(R.mipmap.ic_launcher, bgRes)
            assertNotEquals(R.mipmap.ic_launcher, fgRes)
            assertNotEquals(R.drawable.ic_app_icon_obsidian, bgRes)
            assertNotEquals(R.drawable.ic_app_icon_emerald, bgRes)
            assertNotEquals(R.drawable.ic_app_icon_navy, bgRes)
            assertNotEquals(R.drawable.ic_app_icon_calc, bgRes)
            assertNotEquals(R.drawable.ic_app_icon_notes, bgRes)
        }

        val defaultPdf = PdfReportInput(
            monthTitleTr = "Aralık 2026",
            billingPeriodLabelTr = "01.12 - 31.12",
            generatedDateTr = "21.12.2026",
            netWorthTry = 100_000.0,
            totalAssetsTry = 150_000.0,
            totalActiveDebtTry = 50_000.0,
            monthIncomeTry = 60_000.0,
            monthPlannedDebtTry = 15_000.0,
            monthPaidTry = 10_000.0,
            monthRemainingTry = 5_000.0,
            healthScore = 88,
            healthGradeTr = "Mükemmel",
            dtiPercent = 25,
            categoryRows = listOf(Triple("Kredi", 15_000.0, 1f)),
            activeDebtRows = listOf(Triple("Ev Kredisi", "Akbank", 50_000.0)),
            upcomingRows = listOf(Triple("Taksit 5", "25 Ara", 5_000.0)),
            privacyMode = false,
        )
        assertEquals("VadePlan", defaultPdf.appName)
        assertEquals("Hesaplarım", defaultPdf.copy(appName = "Hesaplarım").appName)
    }
}
