package com.example

import com.example.data.BackupManager
import com.example.data.DateUtils
import com.example.data.DtiAlertLevel
import com.example.data.FinanceAnalyticsEngine
import com.example.data.YearMonthKey
import com.example.data.model.AccentPalette
import com.example.data.model.AppThemeMode
import com.example.data.model.BillingCycleMode
import com.example.data.model.BiometricRelockTimeout
import com.example.data.model.CustomTagColor
import com.example.data.model.CustomTagItem
import com.example.data.model.DebtCategory
import com.example.data.model.DebtEntity
import com.example.data.model.DebtWithInstallments
import com.example.data.model.ExchangeRateState
import com.example.data.model.IncomeCategory
import com.example.data.model.IncomeEntity
import com.example.data.model.IncomeFrequency
import com.example.data.model.InstallmentEntity
import com.example.data.model.NotificationChannelPrefs
import com.example.data.model.PersonalizationPreferences
import com.example.data.model.PlanType
import com.example.data.model.PrivacyMaskStyle
import com.example.data.model.QuietHoursPrefs
import com.example.data.model.SecondaryReferenceCurrency
import com.example.data.model.StartupDestination
import com.example.data.network.HostAllowlistInterceptor
import com.example.security.Base64Codec
import com.example.security.BiometricLockController
import com.example.security.EncryptedBackupManager
import com.example.security.PasswordStrength
import com.example.ui.VadePlanViewModel
import com.example.ui.components.DisplayFormatters
import com.example.ui.components.VadeDisplayFormat
import okhttp3.Call
import okhttp3.Connection
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.util.Base64
import java.util.Calendar
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
class VadePlanPersonalizationSecurityTest {

    private val jvmBase64 = object : Base64Codec {
        override fun encode(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)
        override fun decode(value: String): ByteArray = Base64.getDecoder().decode(value)
    }

    // -------------------------------------------------------------------------
    // 1. Encrypted .vpbackup round-trip, wrong password, tamper detection,
    //    and non-sensitive personalization export verification
    // -------------------------------------------------------------------------
    @Test
    fun encryptedBackup_roundTrip_wrongPassword_and_tamperDetection() {
        val samplePrefs = PersonalizationPreferences(
            themeMode = AppThemeMode.AMOLED,
            accentPalette = AccentPalette.BOSPHORUS_NAVY,
            showDecimals = false,
            secondaryCurrency = SecondaryReferenceCurrency.USD,
            startupDestination = StartupDestination.REPORTS,
            billingCycleMode = BillingCycleMode.PAYDAY_CYCLE,
            dtiWarningPercent = 35,
            dtiCriticalPercent = 55,
            customTags = listOf(CustomTagItem("Tatil", CustomTagColor.AMBER.key)),
            quietHours = QuietHoursPrefs(enabled = true, startHour = 22, endHour = 8),
            biometricRelockTimeout = BiometricRelockTimeout.MINUTES_5,
            screenshotProtectionEnabled = true,
            privacyMaskStyle = PrivacyMaskStyle.ASTERISKS,
        )

        val plainJson = BackupManager.exportToJson(
            debts = emptyList(),
            incomes = emptyList(),
            goals = emptyList(),
            personalLedger = emptyList(),
            annualExpenses = emptyList(),
            savingsAssets = emptyList(),
            personalization = samplePrefs,
        )

        // Ensure JSON backup NEVER exports sensitive security flags or API key fields
        val exportedObj = JSONObject(plainJson)
        assertEquals(BackupManager.BACKUP_SCHEMA_VERSION, exportedObj.getInt("version"))
        val pObj = exportedObj.getJSONObject("personalization")
        assertFalse(pObj.has("geminiApiKey"))
        assertFalse(pObj.has("biometricLockEnabled"))
        assertFalse(pObj.has("biometricRelockTimeout"))
        assertFalse(pObj.has("screenshotProtectionEnabled"))
        assertEquals("AMOLED", pObj.getString("themeMode"))
        assertEquals("BOSPHORUS_NAVY", pObj.getString("accentPalette"))

        // Encrypt with PBKDF2 + AES-256-GCM
        val password = "VadePlan!2026Strong".toCharArray()
        val encryptedResult = EncryptedBackupManager.encryptJsonPayload(
            plainJson = plainJson,
            passwordChars = password,
            base64 = jvmBase64,
            iterations = 100_000,
        )
        assertTrue(encryptedResult.isSuccess)
        val envelope = encryptedResult.getOrThrow()
        assertTrue(EncryptedBackupManager.isEncryptedBackup(envelope))
        assertFalse(envelope.contains("BOSPHORUS_NAVY"))

        // Decrypt with correct password
        val decrypted = EncryptedBackupManager.decryptEnvelopeToJson(
            envelopeText = envelope,
            passwordChars = "VadePlan!2026Strong".toCharArray(),
            base64 = jvmBase64,
        )
        assertTrue(decrypted.isSuccess)
        assertEquals(plainJson, decrypted.getOrThrow())

        // Decrypt with wrong password MUST fail
        val wrongPass = EncryptedBackupManager.decryptEnvelopeToJson(
            envelopeText = envelope,
            passwordChars = "WrongPassword!999".toCharArray(),
            base64 = jvmBase64,
        )
        assertTrue(wrongPass.isFailure)

        // Tamper 1 byte in ciphertext -> GCM AEAD authentication MUST reject it
        val envJson = JSONObject(envelope)
        val ctBytes = jvmBase64.decode(envJson.getString("ciphertext"))
        ctBytes[0] = (ctBytes[0].toInt() xor 0x01).toByte()
        envJson.put("ciphertext", jvmBase64.encode(ctBytes))
        val tampered = EncryptedBackupManager.decryptEnvelopeToJson(
            envelopeText = envJson.toString(),
            passwordChars = "VadePlan!2026Strong".toCharArray(),
            base64 = jvmBase64,
        )
        assertTrue(tampered.isFailure)

        // Password strength checks
        assertEquals(PasswordStrength.TOO_SHORT, EncryptedBackupManager.evaluatePasswordStrength("short"))
        assertEquals(PasswordStrength.VERY_STRONG, EncryptedBackupManager.evaluatePasswordStrength("VadePlan!2026Strong"))
    }

    @Test
    fun backupV1ToV3_backwardCompatibility_returnsNullPersonalization() {
        val legacyJson = """
            {
              "app": "VadePlan",
              "version": 3,
              "debts": [],
              "incomes": [],
              "goals": [],
              "personalLedger": [],
              "annualExpenses": [],
              "savingsAssets": []
            }
        """.trimIndent()
        val parsed = BackupManager.parseBackupJson(legacyJson)
        assertTrue(parsed.isSuccess)
        val payload = parsed.getOrThrow()
        assertEquals(3, payload.schemaVersion)
        assertNull(payload.personalization)
    }

    // -------------------------------------------------------------------------
    // 2. HostAllowlistInterceptor & CSV Formula Injection Escaping
    // -------------------------------------------------------------------------
    @Test
    fun hostAllowlistInterceptor_blocksCleartextAndDisallowedHosts_allowsApprovedHttps() {
        val interceptor = HostAllowlistInterceptor()

        // Approved HTTPS host succeeds
        val allowedReq = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models")
            .build()
        val okResp = interceptor.intercept(FakeChain(allowedReq))
        assertEquals(200, okResp.code)

        // Cleartext HTTP MUST throw IOException
        val httpReq = Request.Builder()
            .url("http://api.frankfurter.dev/v1/latest")
            .build()
        try {
            interceptor.intercept(FakeChain(httpReq))
            fail("Expected cleartext HTTP request to be blocked")
        } catch (_: IOException) {
            // expected
        }

        // Disallowed HTTPS host MUST throw IOException
        val evilReq = Request.Builder()
            .url("https://evil.example.com/steal")
            .build()
        try {
            interceptor.intercept(FakeChain(evilReq))
            fail("Expected disallowed host to be blocked")
        } catch (_: IOException) {
            // expected
        }
    }

    @Test
    fun csvExport_escapesFormulaInjectionAndUsesTurkishDecimalComma() {
        val today = DateUtils.epochDayOf(2026, 4, 15)
        val debt = DebtEntity(
            id = 1L,
            title = "=SUM(A1:A5)",
            institution = "+MaliciousBank",
            category = DebtCategory.LOAN,
            planType = PlanType.INSTALLMENT,
            totalAmount = 1234.50,
            installmentCount = 1,
            firstDueDateEpochDay = today,
            maturityDateEpochDay = today,
            tags = "@tag",
            notes = "-note",
        )
        val inst = InstallmentEntity(
            id = 10L,
            debtId = 1L,
            installmentNumber = 1,
            totalInstallments = 1,
            amount = 1234.50,
            dueDateEpochDay = today,
            isPaid = false,
        )
        val csv = BackupManager.exportToCsv(
            debts = listOf(DebtWithInstallments(debt, listOf(inst))),
            incomes = emptyList(),
            goals = emptyList(),
            personalLedger = emptyList(),
            annualExpenses = emptyList(),
        )
        assertTrue(csv.contains("'=SUM(A1:A5)"))
        assertTrue(csv.contains("'+MaliciousBank"))
        assertTrue(csv.contains("'@tag"))
        assertTrue(csv.contains("1234,50"))
    }

    // -------------------------------------------------------------------------
    // 3. Payday Billing Cycle Period Resolution & Exact-Once Recurring Income
    // -------------------------------------------------------------------------
    @Test
    fun paydayCycle_resolvesMidMonth_febClamp_yearRollover_andCountsRecurringIncomeOnce() {
        // Mid-month payday (15th): April 2026 cycle = Apr 15 .. May 14
        val aprPeriod = DateUtils.resolveBillingPeriod(
            yearMonth = YearMonthKey(2026, 4),
            mode = BillingCycleMode.PAYDAY_CYCLE,
            paydayOfMonth = 15,
        )
        assertEquals(DateUtils.epochDayOf(2026, 4, 15), aprPeriod.startEpochDay)
        assertEquals(DateUtils.epochDayOf(2026, 5, 14), aprPeriod.endEpochDay)

        // 31st payday -> Feb 2026 clamp (Jan 31 .. Feb 27; Feb 28 .. Mar 30)
        val jan31Period = DateUtils.resolveBillingPeriod(
            yearMonth = YearMonthKey(2026, 1),
            mode = BillingCycleMode.PAYDAY_CYCLE,
            paydayOfMonth = 31,
        )
        assertEquals(DateUtils.epochDayOf(2026, 1, 31), jan31Period.startEpochDay)
        assertEquals(DateUtils.epochDayOf(2026, 2, 27), jan31Period.endEpochDay)

        // December -> January year rollover (Dec 15, 2026 .. Jan 14, 2027)
        val decPeriod = DateUtils.resolveBillingPeriod(
            yearMonth = YearMonthKey(2026, 12),
            mode = BillingCycleMode.PAYDAY_CYCLE,
            paydayOfMonth = 15,
        )
        assertEquals(DateUtils.epochDayOf(2026, 12, 15), decPeriod.startEpochDay)
        assertEquals(DateUtils.epochDayOf(2027, 1, 14), decPeriod.endEpochDay)

        // Active billing month when today is Apr 10 with payday 15 -> March cycle!
        val activeYmBeforePayday = DateUtils.currentBillingYearMonth(
            todayEpochDay = DateUtils.epochDayOf(2026, 4, 10),
            mode = BillingCycleMode.PAYDAY_CYCLE,
            paydayOfMonth = 15,
        )
        assertEquals(YearMonthKey(2026, 3), activeYmBeforePayday)

        // MONTHLY_RECURRING income is counted EXACTLY ONCE per period (never doubled across month boundary)
        val salary = IncomeEntity(
            id = 1L,
            title = "Maaş",
            category = IncomeCategory.SALARY,
            frequency = IncomeFrequency.MONTHLY_RECURRING,
            amount = 60_000.0,
            dateEpochDay = DateUtils.epochDayOf(2026, 1, 15),
            isActive = true,
        )
        val bonusInRange = IncomeEntity(
            id = 2L,
            title = "Prim",
            category = IncomeCategory.BONUS,
            frequency = IncomeFrequency.ONE_TIME,
            amount = 10_000.0,
            dateEpochDay = DateUtils.epochDayOf(2026, 5, 2), // inside Apr 15 .. May 14
            isActive = true,
        )
        val bonusOutsideRange = IncomeEntity(
            id = 3L,
            title = "Eski Prim",
            category = IncomeCategory.BONUS,
            frequency = IncomeFrequency.ONE_TIME,
            amount = 5_000.0,
            dateEpochDay = DateUtils.epochDayOf(2026, 4, 14), // 1 day before Apr 15
            isActive = true,
        )
        val totalPeriodIncome = VadePlanViewModel.computeIncomeForBillingPeriod(
            incomes = listOf(salary, bonusInRange, bonusOutsideRange),
            period = aprPeriod,
        )
        assertEquals(70_000.0, totalPeriodIncome, 0.001)
    }

    // -------------------------------------------------------------------------
    // 4. Quiet Hours, Notification Channel Defaults, and BiometricLockController
    // -------------------------------------------------------------------------
    @Test
    fun quietHours_midnightWrap_and_daytimeWindow_and_delayCalculation() {
        val nightQuiet = QuietHoursPrefs(enabled = true, startHour = 22, endHour = 8)
        assertTrue(nightQuiet.isInQuietHours(22))
        assertTrue(nightQuiet.isInQuietHours(23))
        assertTrue(nightQuiet.isInQuietHours(0))
        assertTrue(nightQuiet.isInQuietHours(7))
        assertFalse(nightQuiet.isInQuietHours(8))
        assertFalse(nightQuiet.isInQuietHours(15))
        assertFalse(nightQuiet.isInQuietHours(21))

        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.APRIL, 15, 23, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val delayMs = nightQuiet.computeDelayUntilQuietEndMillis(cal.timeInMillis, bufferMinutes = 5)
        // 23:00 -> next day 08:05 = 9h 5m = 32,700,000 ms
        assertEquals(TimeUnit.HOURS.toMillis(9) + TimeUnit.MINUTES.toMillis(5), delayMs)

        val dayQuiet = QuietHoursPrefs(enabled = true, startHour = 13, endHour = 15)
        assertTrue(dayQuiet.isInQuietHours(13))
        assertTrue(dayQuiet.isInQuietHours(14))
        assertFalse(dayQuiet.isInQuietHours(15))

        val disabled = QuietHoursPrefs(enabled = false, startHour = 22, endHour = 8)
        assertFalse(disabled.isInQuietHours(23))

        val channels = NotificationChannelPrefs()
        assertTrue(channels.upcomingDue && channels.overdue && channels.policyRenewals && channels.pendingStatements)
    }

    @Test
    fun biometricLockController_relockTimeouts_and_progressiveCooldown() {
        val controller = BiometricLockController()

        // IMMEDIATE relocks even after 1 ms
        controller.onAppBackgrounded(1_000L)
        assertTrue(controller.shouldRelockOnResume(1_001L, BiometricRelockTimeout.IMMEDIATE, true))

        // 30s timeout does NOT lock at 10s, DOES lock at 30s
        controller.onAppBackgrounded(10_000L)
        assertFalse(controller.shouldRelockOnResume(20_000L, BiometricRelockTimeout.SECONDS_30, true))
        controller.onAppBackgrounded(10_000L)
        assertTrue(controller.shouldRelockOnResume(40_000L, BiometricRelockTimeout.SECONDS_30, true))

        // 5-failure progressive cooldown (30s -> 60s -> 120s)
        var now = 100_000L
        repeat(4) {
            assertEquals(0L, controller.recordAuthFailure(now))
            assertFalse(controller.isInCooldown(now))
        }
        assertEquals(30_000L, controller.recordAuthFailure(now))
        assertTrue(controller.isInCooldown(now + 10_000L))
        assertEquals(60_000L, controller.recordAuthFailure(now + 31_000L))
        assertEquals(120_000L, controller.recordAuthFailure(now + 92_000L))

        controller.recordAuthSuccess()
        assertEquals(0, controller.failedAttempts)
        assertFalse(controller.isInCooldown(now + 92_000L))
    }

    // -------------------------------------------------------------------------
    // 5. Custom DTI Thresholds, Secondary Currency Formatting & 3 Mask Styles
    // -------------------------------------------------------------------------
    @Test
    fun customDtiThresholds_secondaryCurrency_and_privacyMaskStyles() {
        // 45% DTI with 30/50 thresholds => WARNING; with 50/70 thresholds => HEALTHY
        val strictHealth = FinanceAnalyticsEngine.computeHealthReport(
            allInstallments = emptyList(),
            overdueCount = 0,
            monthIncome = 100_000.0,
            monthPlannedDebt = 45_000.0,
            monthCompletionFraction = 0.5f,
            savingsGoals = emptyList(),
            annualExpenses = emptyList(),
            dtiWarningPercent = 30,
            dtiCriticalPercent = 50,
        )
        assertEquals(DtiAlertLevel.WARNING, strictHealth.dtiAlertLevel)

        val relaxedHealth = FinanceAnalyticsEngine.computeHealthReport(
            allInstallments = emptyList(),
            overdueCount = 0,
            monthIncome = 100_000.0,
            monthPlannedDebt = 45_000.0,
            monthCompletionFraction = 0.5f,
            savingsGoals = emptyList(),
            annualExpenses = emptyList(),
            dtiWarningPercent = 50,
            dtiCriticalPercent = 70,
        )
        assertEquals(DtiAlertLevel.HEALTHY, relaxedHealth.dtiAlertLevel)
        assertTrue(relaxedHealth.score > strictHealth.score)

        // 3 privacy mask styles
        assertEquals("•••• ₺", DisplayFormatters.formatMaskedValue(PrivacyMaskStyle.DOTS, "₺"))
        assertEquals("*** ₺", DisplayFormatters.formatMaskedValue(PrivacyMaskStyle.ASTERISKS, "₺"))
        assertEquals("Gizli", DisplayFormatters.formatMaskedValue(PrivacyMaskStyle.LABEL, "₺"))

        // Secondary currency formatting & silent hide when rate missing
        val fx = ExchangeRateState(usdToTry = 40.0, eurToTry = 44.0, goldGramTry = 4000.0)
        val usdText = DisplayFormatters.formatSecondaryEquivalent(
            amountTry = 40_000.0,
            fx = fx,
            format = VadeDisplayFormat(secondaryCurrency = SecondaryReferenceCurrency.USD),
        )
        assertNotNull(usdText)
        assertTrue(usdText!!.contains("≈"))

        val missingRateText = DisplayFormatters.formatSecondaryEquivalent(
            amountTry = 40_000.0,
            fx = ExchangeRateState(usdToTry = null),
            format = VadeDisplayFormat(secondaryCurrency = SecondaryReferenceCurrency.USD),
        )
        assertNull(missingRateText)
    }

    private class FakeChain(private val req: Request) : Interceptor.Chain {
        override fun request(): Request = req
        override fun proceed(request: Request): Response = Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body("{}".toResponseBody("application/json".toMediaType()))
            .build()

        override fun connection(): Connection? = null
        override fun call(): Call = throw UnsupportedOperationException()
        override fun connectTimeoutMillis(): Int = 10_000
        override fun withConnectTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this
        override fun readTimeoutMillis(): Int = 10_000
        override fun withReadTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this
        override fun writeTimeoutMillis(): Int = 10_000
        override fun withWriteTimeout(timeout: Int, unit: TimeUnit): Interceptor.Chain = this
    }
}
