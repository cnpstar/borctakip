package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ReminderPreferences
import com.example.data.local.VadePlanDatabase
import com.example.data.model.AmountInputMode
import com.example.data.model.AnnualExpenseCategory
import com.example.data.model.AnnualRecurrence
import com.example.data.model.DebtCategory
import com.example.data.model.PlanType
import com.example.data.network.CloudSyncConfig
import com.example.data.network.SyncRecordEnvelope
import com.example.data.repository.DebtRepository
import com.example.data.sync.CloudSyncManager
import com.example.security.Base64Codec
import com.example.security.CryptoVault
import com.example.security.SecretKeyProvider
import com.example.security.TotpGenerator
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Base64
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

@RunWith(RobolectricTestRunner::class)
class WebSyncAndTotpTest {

    private lateinit var db: VadePlanDatabase
    private lateinit var prefs: ReminderPreferences
    private lateinit var repo: DebtRepository
    private lateinit var syncManager: CloudSyncManager

    private val jvmBase64 = object : Base64Codec {
        override fun encode(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)
        override fun decode(value: String): ByteArray = Base64.getDecoder().decode(value)
    }

    private fun createTestCryptoVault(): CryptoVault {
        val keyProvider = object : SecretKeyProvider {
            private var key: SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
            override fun getOrCreateKey(): SecretKey = key
            override fun resetKey() {
                key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
            }
        }
        return CryptoVault(keyProvider = keyProvider, base64 = jvmBase64)
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, VadePlanDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val vault = createTestCryptoVault()
        prefs = ReminderPreferences(context, cryptoVault = vault)
        repo = DebtRepository(db.vadePlanDao(), prefs, cryptoVault = vault)
        syncManager = CloudSyncManager(repo)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun totp_matchesOfficialRfc6238Sha1Vectors() {
        val asciiSeed = "12345678901234567890".toByteArray(Charsets.US_ASCII)
        val secretBase32 = TotpGenerator.base32Encode(asciiSeed)

        val vectors = listOf(
            59L to "94287082",
            1111111109L to "07081804",
            1111111111L to "14050471",
            1234567890L to "89005924",
            2000000000L to "69279037",
            20000000000L to "65353130",
        )

        vectors.forEach { (epochSec, expected8) ->
            val actual8 = TotpGenerator.generateCode(
                secretBase32 = secretBase32,
                epochMillis = epochSec * 1000L,
                periodSeconds = 30,
                digits = 8,
            )
            assertEquals("8-digit RFC 6238 mismatch at t=$epochSec", expected8, actual8)

            val actual6 = TotpGenerator.generateCode(
                secretBase32 = secretBase32,
                epochMillis = epochSec * 1000L,
                periodSeconds = 30,
                digits = 6,
            )
            assertEquals("6-digit RFC 6238 mismatch at t=$epochSec", expected8.takeLast(6), actual6)
        }
    }

    @Test
    fun base32_roundTripAndCountdownBounds() {
        assertEquals("", TotpGenerator.base32Encode(ByteArray(0)))
        assertEquals(0, TotpGenerator.base32Decode("").size)

        val raw = byteArrayOf(0x00, 0x11, 0x22, 0x33, 0x7F, 0x80.toByte(), 0xFE.toByte(), 0xFF.toByte())
        val encoded = TotpGenerator.base32Encode(raw)
        assertArrayEquals(raw, TotpGenerator.base32Decode(encoded))
        assertArrayEquals(raw, TotpGenerator.base32Decode(" ${encoded.lowercase()}== "))

        val generatedSecret = TotpGenerator.generateSecretBase32(20)
        assertEquals(20, TotpGenerator.base32Decode(generatedSecret).size)

        assertEquals(30, TotpGenerator.remainingSeconds(0L))
        assertEquals(29, TotpGenerator.remainingSeconds(1_000L))
        assertEquals(1, TotpGenerator.remainingSeconds(29_000L))
        assertEquals(1, TotpGenerator.remainingSeconds(29_999L))
        assertEquals(30, TotpGenerator.remainingSeconds(30_000L))
        assertEquals("005 924", TotpGenerator.formatCodeSpaced("005924"))
    }

    @Test
    fun cloudSyncConfig_validatesHostsAndUrls() {
        assertEquals(
            "https://vadeplan.run.app/v/VP-AB12-CD34",
            CloudSyncConfig.webUrlForApp("vp-ab12-cd34", "https://vadeplan.run.app/"),
        )
        assertTrue(CloudSyncConfig.isAllowedSyncHost("vadeplan-xyz.a.run.app"))
        assertTrue(CloudSyncConfig.isAllowedSyncHost("vadeplan.cloud.run"))
        assertFalse(CloudSyncConfig.isAllowedSyncHost("evil.example.com"))
    }

    @Test
    fun cloudSyncManager_serializesTenDebtsAndPolicyWithoutKkdfBsmv() = runBlocking {
        // Seed 10 realistic debts with installments
        repeat(10) { idx ->
            repo.createDebtWithSchedule(
                title = "Borç ${idx + 1}",
                institution = "Banka ${idx + 1}",
                category = DebtCategory.LOAN,
                planType = PlanType.INSTALLMENT,
                amountValue = 10_000.0 + idx * 1_000.0,
                amountInputMode = AmountInputMode.PRINCIPAL_WITH_INTEREST,
                installmentCount = 3,
                firstDueDateEpochDay = 20_400L + idx,
                reminderDaysBefore = 3,
                tags = listOf("Ev"),
                notes = "Not ${idx + 1}",
                principalAmount = 10_000.0 + idx * 1_000.0,
                monthlyInterestRate = 2.99,
                originalTermMonths = 3,
            )
        }

        repo.addAnnualExpense(
            title = "Kasko Poliçesi",
            category = AnnualExpenseCategory.KASKO,
            recurrence = AnnualRecurrence.YEARLY,
            amount = 18_000.0,
            nextDueDateEpochDay = 20_600L,
            warningDaysBefore = 30,
            tags = listOf("Araba"),
            notes = "Full kasko",
            installmentCount = 6,
            companyName = "Anadolu Sigorta",
        )

        val snapshot = syncManager.buildFullSnapshotRecords(1_700_000_000_000L)
        assertEquals(11, snapshot.length())

        val rawJsonLower = snapshot.toString().lowercase()
        assertFalse("Sync payload must never contain kkdf", rawJsonLower.contains("kkdf"))
        assertFalse("Sync payload must never contain bsmv", rawJsonLower.contains("bsmv"))

        var debtCount = 0
        var policyFound = false
        for (i in 0 until snapshot.length()) {
            val item = snapshot.getJSONObject(i)
            when (item.getString("entityType")) {
                CloudSyncManager.ENTITY_DEBT -> {
                    debtCount++
                    val payload = item.getJSONObject("payload")
                    assertEquals(3, payload.getJSONArray("installments").length())
                    val (debt, insts) = CloudSyncManager.mapRecordPayloadToDebt(payload)
                    assertEquals(payload.getString("title"), debt.title)
                    assertEquals(3, insts.size)
                    assertFalse(debt.includeKkdfBsmv)
                }
                CloudSyncManager.ENTITY_POLICY -> {
                    policyFound = true
                    val payload = item.getJSONObject("payload")
                    assertEquals(6, payload.getInt("installmentCount"))
                    assertEquals("Anadolu Sigorta", payload.getString("companyName"))
                    val policy = CloudSyncManager.mapRecordPayloadToPolicy(payload)
                    assertEquals(6, policy.installmentCount)
                    assertEquals("Anadolu Sigorta", policy.companyName)
                }
            }
        }
        assertEquals(10, debtCount)
        assertTrue(policyFound)
    }

    @Test
    fun cloudSyncManager_appliesRemoteWebCreateUpdateDeleteWithoutDuplicates() = runBlocking {
        val debtPayload = JSONObject().apply {
            put("title", "Web'den Gelen Kredi")
            put("institution", "İş Bankası")
            put("category", DebtCategory.LOAN.name)
            put("planType", PlanType.INSTALLMENT.name)
            put("totalAmount", 6_000.0)
            put("installmentCount", 2)
            put("firstDueDateEpochDay", 20_500L)
            put("maturityDateEpochDay", 20_530L)
            put("reminderDaysBefore", 3)
            put("isAutoPay", true)
            put("tags", "Ev")
            put("notes", "Web kaydı")
            put("principalAmount", 5_500.0)
            put("monthlyInterestRate", 1.99)
            put("installments", JSONArray().apply {
                put(JSONObject().apply {
                    put("installmentNumber", 1)
                    put("totalInstallments", 2)
                    put("amount", 3_000.0)
                    put("dueDateEpochDay", 20_500L)
                    put("isPaid", false)
                    put("paidAtMillis", JSONObject.NULL)
                    put("isAmountPending", false)
                })
                put(JSONObject().apply {
                    put("installmentNumber", 2)
                    put("totalInstallments", 2)
                    put("amount", 3_000.0)
                    put("dueDateEpochDay", 20_530L)
                    put("isPaid", false)
                    put("paidAtMillis", JSONObject.NULL)
                    put("isAmountPending", false)
                })
            })
        }

        // Ignore echo from android
        val echoIgnored = syncManager.applyRemoteRecord(
            SyncRecordEnvelope("web_echo", CloudSyncManager.ENTITY_DEBT, debtPayload, false, "android", 10L),
        )
        assertFalse(echoIgnored)
        assertEquals(0, repo.getAllDebtsOnce().size)

        // Create from web
        val created = syncManager.applyRemoteRecord(
            SyncRecordEnvelope("web_d1", CloudSyncManager.ENTITY_DEBT, debtPayload, false, "web", 100L),
        )
        assertTrue(created)
        assertEquals(1, repo.getAllDebtsOnce().size)
        val firstId = repo.getAllDebtsOnce().first().debt.id

        // Update same syncKey from web (must NOT create duplicate!)
        val updatedPayload = JSONObject(debtPayload.toString()).apply {
            put("title", "Web'den Güncellenen Kredi")
            getJSONArray("installments").getJSONObject(0).put("isPaid", true)
        }
        val updated = syncManager.applyRemoteRecord(
            SyncRecordEnvelope("web_d1", CloudSyncManager.ENTITY_DEBT, updatedPayload, false, "web", 200L),
        )
        assertTrue(updated)
        val afterUpdate = repo.getAllDebtsOnce()
        assertEquals(1, afterUpdate.size)
        assertEquals(firstId, afterUpdate.first().debt.id)
        assertEquals("Web'den Güncellenen Kredi", afterUpdate.first().debt.title)
        assertEquals(1, afterUpdate.first().installments.count { it.isPaid })

        // Policy upsert from web
        val policyPayload = JSONObject().apply {
            put("title", "Web Trafik Poliçesi")
            put("category", AnnualExpenseCategory.TRAFFIC_INSURANCE.name)
            put("recurrence", AnnualRecurrence.YEARLY.name)
            put("amount", 9_500.0)
            put("nextDueDateEpochDay", 20_700L)
            put("warningDaysBefore", 14)
            put("installmentCount", 4)
            put("companyName", "Allianz")
        }
        assertTrue(
            syncManager.applyRemoteRecord(
                SyncRecordEnvelope("web_p1", CloudSyncManager.ENTITY_POLICY, policyPayload, false, "web", 300L),
            ),
        )
        assertTrue(
            syncManager.applyRemoteRecord(
                SyncRecordEnvelope(
                    "web_p1",
                    CloudSyncManager.ENTITY_POLICY,
                    JSONObject(policyPayload.toString()).put("amount", 9_900.0),
                    false,
                    "web",
                    400L,
                ),
            ),
        )
        val policies = repo.getAllAnnualExpensesOnce()
        assertEquals(1, policies.size)
        assertEquals(9_900.0, policies.first().amount, 0.01)
        assertEquals(4, policies.first().installmentCount)
        assertEquals("Allianz", policies.first().companyName)

        // Delete debt from web
        assertTrue(
            syncManager.applyRemoteRecord(
                SyncRecordEnvelope("web_d1", CloudSyncManager.ENTITY_DEBT, JSONObject(), true, "web", 500L),
            ),
        )
        assertEquals(0, repo.getAllDebtsOnce().size)
        assertEquals(1, repo.getAllAnnualExpensesOnce().size)
    }
}
