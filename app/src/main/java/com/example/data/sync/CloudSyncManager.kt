package com.example.data.sync

import com.example.data.model.AccentPalette
import com.example.data.model.AnnualExpenseCategory
import com.example.data.model.AnnualExpenseEntity
import com.example.data.model.AnnualRecurrence
import com.example.data.model.AppThemeMode
import com.example.data.model.DebtCategory
import com.example.data.model.DebtEntity
import com.example.data.model.DebtWithInstallments
import com.example.data.model.FontScaleOption
import com.example.data.model.GoalCurrency
import com.example.data.model.IncomeCategory
import com.example.data.model.IncomeEntity
import com.example.data.model.IncomeFrequency
import com.example.data.model.InstallmentEntity
import com.example.data.model.LedgerCurrency
import com.example.data.model.LedgerDirection
import com.example.data.model.PersonalLedgerEntity
import com.example.data.model.PersonalizationPreferences
import com.example.data.model.PlanType
import com.example.data.model.PrivacyMaskStyle
import com.example.data.model.SavingsAssetEntity
import com.example.data.model.SavingsAssetType
import com.example.data.model.SavingsGoalEntity
import com.example.data.model.UiDensity
import com.example.data.network.CloudSyncConfig
import com.example.data.network.CloudSyncService
import com.example.data.network.SyncPushResult
import com.example.data.network.SyncRecordEnvelope
import com.example.data.repository.DebtRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean

class CloudSyncManager(
    private val repository: DebtRepository,
    private val syncService: CloudSyncService = CloudSyncService(),
) {
    val applyingRemoteChange = AtomicBoolean(false)
    private val mapMutex = Mutex()

    suspend fun pushAll(
        baseUrl: String = CloudSyncConfig.BASE_URL,
        appCode: String,
        deviceToken: String,
    ): Result<SyncPushResult> {
        val nowMs = System.currentTimeMillis()
        val records = buildFullSnapshotRecords(nowMs)
        val pers = repository.getPersonalizationOnce()
        val sec = repository.securityPreferences.first()
        val prefsJson = buildPreferencesPayload(pers, sec.privacyModeEnabled)
        val res = syncService.pushRecords(
            baseUrl = baseUrl,
            appCode = appCode,
            deviceToken = deviceToken,
            recordsJsonArray = records,
            preferencesJson = prefsJson,
        )
        res.onSuccess { pushRes ->
            repository.recordWebSyncTimestamps(lastSyncAtMillis = pushRes.serverTimeMs)
        }
        return res
    }

    suspend fun pushSingleDeletion(
        baseUrl: String = CloudSyncConfig.BASE_URL,
        appCode: String,
        deviceToken: String,
        entityType: String,
        localId: Long,
    ): Result<SyncPushResult> {
        val key = findOrBuildSyncKey(entityType, localId)
        val envelope = JSONObject().apply {
            put("syncKey", key)
            put("entityType", entityType)
            put("payload", JSONObject())
            put("deleted", true)
            put("updatedAtMs", System.currentTimeMillis())
        }
        val arr = JSONArray().put(envelope)
        return syncService.pushRecords(
            baseUrl = baseUrl,
            appCode = appCode,
            deviceToken = deviceToken,
            recordsJsonArray = arr,
            preferencesJson = null,
        ).onSuccess { pushRes ->
            repository.recordWebSyncTimestamps(lastSyncAtMillis = pushRes.serverTimeMs)
        }
    }

    suspend fun pullAndApply(
        baseUrl: String = CloudSyncConfig.BASE_URL,
        appCode: String,
        deviceToken: String,
        sinceMs: Long = 0L,
    ): Result<Int> {
        val pullRes = syncService.pullSince(
            baseUrl = baseUrl,
            appCode = appCode,
            deviceToken = deviceToken,
            sinceMs = sinceMs,
        )
        return pullRes.mapCatching { result ->
            var applied = 0
            result.records.forEach { env ->
                if (applyRemoteRecord(env, forceApplyWebOrMissing = true)) {
                    applied++
                }
            }
            result.preferences?.let { prefs ->
                applyRemotePreferences(prefs)
            }
            repository.recordWebSyncTimestamps(
                lastPullAtMillis = result.serverTimeMs,
                lastSyncAtMillis = if (applied > 0) result.serverTimeMs else null,
            )
            applied
        }
    }

    suspend fun buildFullSnapshotRecords(updatedAtMs: Long = System.currentTimeMillis()): JSONArray {
        val map = loadIdMap()
        val reverseMap = buildReverseMap(map)
        var mapChanged = false

        fun resolveKey(entityType: String, localId: Long): String {
            val lookup = "$entityType:$localId"
            val existing = reverseMap[lookup]
            if (!existing.isNullOrBlank()) return existing
            val generated = deterministicSyncKey(entityType, localId)
            map[generated] = localId
            reverseMap[lookup] = generated
            mapChanged = true
            return generated
        }

        val out = JSONArray()

        repository.getAllDebtsOnce().forEach { dwi ->
            val syncKey = resolveKey(ENTITY_DEBT, dwi.debt.id)
            out.put(
                JSONObject().apply {
                    put("syncKey", syncKey)
                    put("entityType", ENTITY_DEBT)
                    put("payload", buildSyncPayloadForDebt(dwi))
                    put("deleted", false)
                    put("updatedAtMs", updatedAtMs)
                },
            )
        }

        repository.getAllAnnualExpensesOnce().forEach { policy ->
            val syncKey = resolveKey(ENTITY_POLICY, policy.id)
            out.put(
                JSONObject().apply {
                    put("syncKey", syncKey)
                    put("entityType", ENTITY_POLICY)
                    put("payload", buildSyncPayloadForPolicy(policy))
                    put("deleted", false)
                    put("updatedAtMs", updatedAtMs)
                },
            )
        }

        repository.getAllIncomesOnce().forEach { income ->
            val syncKey = resolveKey(ENTITY_INCOME, income.id)
            out.put(
                JSONObject().apply {
                    put("syncKey", syncKey)
                    put("entityType", ENTITY_INCOME)
                    put("payload", buildSyncPayloadForIncome(income))
                    put("deleted", false)
                    put("updatedAtMs", updatedAtMs)
                },
            )
        }

        repository.getAllSavingsAssetsOnce().forEach { asset ->
            val syncKey = resolveKey(ENTITY_ASSET, asset.id)
            out.put(
                JSONObject().apply {
                    put("syncKey", syncKey)
                    put("entityType", ENTITY_ASSET)
                    put("payload", buildSyncPayloadForAsset(asset))
                    put("deleted", false)
                    put("updatedAtMs", updatedAtMs)
                },
            )
        }

        repository.getAllSavingsGoalsOnce().forEach { goal ->
            val syncKey = resolveKey(ENTITY_GOAL, goal.id)
            out.put(
                JSONObject().apply {
                    put("syncKey", syncKey)
                    put("entityType", ENTITY_GOAL)
                    put("payload", buildSyncPayloadForGoal(goal))
                    put("deleted", false)
                    put("updatedAtMs", updatedAtMs)
                },
            )
        }

        repository.getAllPersonalLedgerOnce().forEach { entry ->
            val syncKey = resolveKey(ENTITY_LEDGER, entry.id)
            out.put(
                JSONObject().apply {
                    put("syncKey", syncKey)
                    put("entityType", ENTITY_LEDGER)
                    put("payload", buildSyncPayloadForLedger(entry))
                    put("deleted", false)
                    put("updatedAtMs", updatedAtMs)
                },
            )
        }

        if (mapChanged) {
            saveIdMap(map)
        }
        return out
    }

    suspend fun applyRemoteRecordJson(raw: JSONObject): Boolean {
        val env = CloudSyncService.parseEnvelope(raw) ?: return false
        return applyRemoteRecord(env, forceApplyWebOrMissing = false)
    }

    suspend fun applyRemoteRecord(
        envelope: SyncRecordEnvelope,
        forceApplyWebOrMissing: Boolean = false,
    ): Boolean {
        // Ignore echoes created by Android itself
        if (!forceApplyWebOrMissing && envelope.source != "web") return false
        if (forceApplyWebOrMissing && envelope.source == "android") return false

        return mapMutex.withLock {
            val map = loadIdMap()
            val mappedLocalId = map[envelope.syncKey] ?: parseDeterministicLocalId(envelope.syncKey, envelope.entityType)
            applyingRemoteChange.set(true)
            try {
                if (envelope.deleted) {
                    if (mappedLocalId != null && mappedLocalId > 0L) {
                        when (envelope.entityType) {
                            ENTITY_DEBT -> repository.deleteDebt(mappedLocalId)
                            ENTITY_POLICY -> repository.deleteAnnualExpense(mappedLocalId)
                            ENTITY_INCOME -> repository.deleteIncome(mappedLocalId)
                            ENTITY_ASSET -> repository.deleteSavingsAsset(mappedLocalId)
                            ENTITY_GOAL -> repository.deleteSavingsGoal(mappedLocalId)
                            ENTITY_LEDGER -> repository.deletePersonalLedger(mappedLocalId)
                        }
                        map.remove(envelope.syncKey)
                        saveIdMap(map)
                    }
                    repository.recordWebSyncTimestamps(lastSyncAtMillis = System.currentTimeMillis())
                    return@withLock true
                }

                val newLocalId: Long = when (envelope.entityType) {
                    ENTITY_DEBT -> {
                        val (debt, installments) = mapRecordPayloadToDebt(
                            payload = envelope.payload,
                            existingId = mappedLocalId ?: 0L,
                        )
                        repository.upsertDebtFromRemote(debt, installments)
                    }
                    ENTITY_POLICY -> {
                        val policy = mapRecordPayloadToPolicy(
                            payload = envelope.payload,
                            existingId = mappedLocalId ?: 0L,
                        )
                        repository.upsertAnnualExpenseFromRemote(policy)
                    }
                    ENTITY_INCOME -> {
                        val income = mapRecordPayloadToIncome(
                            payload = envelope.payload,
                            existingId = mappedLocalId ?: 0L,
                        )
                        repository.upsertIncomeFromRemote(income)
                    }
                    ENTITY_ASSET -> {
                        val asset = mapRecordPayloadToAsset(
                            payload = envelope.payload,
                            existingId = mappedLocalId ?: 0L,
                        )
                        repository.upsertSavingsAssetFromRemote(asset)
                    }
                    ENTITY_GOAL -> {
                        val goal = mapRecordPayloadToGoal(
                            payload = envelope.payload,
                            existingId = mappedLocalId ?: 0L,
                        )
                        repository.upsertSavingsGoalFromRemote(goal)
                    }
                    ENTITY_LEDGER -> {
                        val entry = mapRecordPayloadToLedger(
                            payload = envelope.payload,
                            existingId = mappedLocalId ?: 0L,
                        )
                        repository.upsertPersonalLedgerFromRemote(entry)
                    }
                    else -> return@withLock false
                }

                map[envelope.syncKey] = newLocalId
                saveIdMap(map)
                repository.recordWebSyncTimestamps(lastSyncAtMillis = System.currentTimeMillis())
                true
            } finally {
                applyingRemoteChange.set(false)
            }
        }
    }

    suspend fun applyRemotePreferences(json: JSONObject) {
        val source = json.optString("source").trim().lowercase()
        if (source == "android") return

        applyingRemoteChange.set(true)
        try {
            json.optString("themeMode").takeIf { it.isNotBlank() }?.let {
                repository.setThemeMode(AppThemeMode.fromNameSafe(it))
            }
            json.optString("accentPalette").takeIf { it.isNotBlank() }?.let {
                repository.setAccentPalette(AccentPalette.fromNameSafe(it))
            }
            json.optString("uiDensity").takeIf { it.isNotBlank() }?.let {
                repository.setUiDensity(UiDensity.fromNameSafe(it))
            }
            json.optString("fontScale").takeIf { it.isNotBlank() }?.let {
                repository.setFontScale(FontScaleOption.fromNameSafe(it))
            }
            if (json.has("showDecimals")) {
                repository.setShowDecimals(json.optBoolean("showDecimals", true))
            }
            if (json.has("privacyMode")) {
                repository.setPrivacyModeEnabled(json.optBoolean("privacyMode", false))
            }
            json.optString("privacyMaskStyle").takeIf { it.isNotBlank() }?.let {
                repository.setPrivacyMaskStyle(PrivacyMaskStyle.fromNameSafe(it))
            }
            json.optJSONObject("moduleVisibility")?.let { mod ->
                val current = repository.getPersonalizationOnce().moduleVisibility
                repository.setModuleVisibility(
                    current.copy(
                        showPersonalLedger = mod.optBoolean("showPersonalLedger", current.showPersonalLedger),
                        showSavingsAssets = mod.optBoolean("showSavingsAssets", current.showSavingsAssets),
                        showAnnualExpenses = mod.optBoolean("showAnnualExpenses", current.showAnnualExpenses),
                    ),
                )
            }
        } finally {
            applyingRemoteChange.set(false)
        }
    }

    private suspend fun findOrBuildSyncKey(entityType: String, localId: Long): String {
        val map = loadIdMap()
        val prefix = syncPrefixForType(entityType)
        val existingKey = map.entries.firstOrNull { (k, v) ->
            v == localId && (k.startsWith(prefix) || k.startsWith("web_"))
        }?.key
        return existingKey ?: deterministicSyncKey(entityType, localId)
    }

    private suspend fun loadIdMap(): MutableMap<String, Long> {
        val raw = repository.getWebSyncPreferencesOnce().syncIdMapJson
        val map = mutableMapOf<String, Long>()
        runCatching {
            val obj = JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optLong(k, -1L)
                if (v > 0L) map[k] = v
            }
        }
        return map
    }

    private suspend fun saveIdMap(map: Map<String, Long>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        repository.saveSyncIdMapJson(obj.toString())
    }

    private fun buildReverseMap(map: Map<String, Long>): MutableMap<String, String> {
        val rev = mutableMapOf<String, String>()
        map.forEach { (syncKey, localId) ->
            val entityType = entityTypeFromSyncKey(syncKey) ?: return@forEach
            rev["$entityType:$localId"] = syncKey
        }
        return rev
    }

    companion object {
        const val ENTITY_DEBT = "DEBT"
        const val ENTITY_POLICY = "POLICY"
        const val ENTITY_INCOME = "INCOME"
        const val ENTITY_ASSET = "ASSET"
        const val ENTITY_GOAL = "GOAL"
        const val ENTITY_LEDGER = "LEDGER"

        fun syncPrefixForType(entityType: String): String = when (entityType) {
            ENTITY_DEBT -> "debt_"
            ENTITY_POLICY -> "policy_"
            ENTITY_INCOME -> "income_"
            ENTITY_ASSET -> "asset_"
            ENTITY_GOAL -> "goal_"
            ENTITY_LEDGER -> "ledger_"
            else -> "rec_"
        }

        fun deterministicSyncKey(entityType: String, localId: Long): String =
            "${syncPrefixForType(entityType)}$localId"

        fun entityTypeFromSyncKey(syncKey: String): String? = when {
            syncKey.startsWith("debt_") -> ENTITY_DEBT
            syncKey.startsWith("policy_") -> ENTITY_POLICY
            syncKey.startsWith("income_") -> ENTITY_INCOME
            syncKey.startsWith("asset_") -> ENTITY_ASSET
            syncKey.startsWith("goal_") -> ENTITY_GOAL
            syncKey.startsWith("ledger_") -> ENTITY_LEDGER
            else -> null
        }

        fun parseDeterministicLocalId(syncKey: String, entityType: String): Long? {
            val prefix = syncPrefixForType(entityType)
            return if (syncKey.startsWith(prefix)) {
                syncKey.removePrefix(prefix).toLongOrNull()?.takeIf { it > 0L }
            } else {
                null
            }
        }

        /**
         * Serializes a debt with nested installments. Intentionally emits ZERO KKDF/BSMV keys.
         */
        fun buildSyncPayloadForDebt(dwi: DebtWithInstallments): JSONObject {
            val d = dwi.debt
            val instArr = JSONArray()
            dwi.sortedInstallments.forEach { inst ->
                instArr.put(
                    JSONObject().apply {
                        put("installmentNumber", inst.installmentNumber)
                        put("totalInstallments", inst.totalInstallments)
                        put("amount", inst.amount)
                        put("dueDateEpochDay", inst.dueDateEpochDay)
                        put("isPaid", inst.isPaid)
                        if (inst.paidAtMillis != null) put("paidAtMillis", inst.paidAtMillis)
                        else put("paidAtMillis", JSONObject.NULL)
                        put("isAmountPending", inst.isAmountPending)
                    },
                )
            }
            return JSONObject().apply {
                put("title", d.title)
                put("institution", d.institution)
                put("category", d.category.name)
                put("planType", d.planType.name)
                put("totalAmount", d.totalAmount)
                put("installmentCount", d.installmentCount)
                put("firstDueDateEpochDay", d.firstDueDateEpochDay)
                put("maturityDateEpochDay", d.maturityDateEpochDay)
                put("reminderDaysBefore", d.reminderDaysBefore)
                put("isAutoPay", d.isAutoPay)
                put("tags", d.tags)
                put("notes", d.notes)
                put("renewalPolicyType", d.renewalPolicyType)
                if (d.renewalDateEpochDay != null) put("renewalDateEpochDay", d.renewalDateEpochDay)
                else put("renewalDateEpochDay", JSONObject.NULL)
                put("renewalWarningDaysBefore", d.renewalWarningDaysBefore)
                put("principalAmount", d.principalAmount)
                put("monthlyInterestRate", d.monthlyInterestRate)
                put("originalTermMonths", d.originalTermMonths)
                put("priorPaidInstallments", d.priorPaidInstallments)
                put("createdAtMillis", d.createdAtMillis)
                put("isArchived", d.isArchived)
                if (d.archivedAtEpochDay != null) put("archivedAtEpochDay", d.archivedAtEpochDay)
                else put("archivedAtEpochDay", JSONObject.NULL)
                put("installments", instArr)
            }
        }

        fun mapRecordPayloadToDebt(
            payload: JSONObject,
            existingId: Long = 0L,
        ): Pair<DebtEntity, List<InstallmentEntity>> {
            val firstDue = payload.optLong("firstDueDateEpochDay", 0L)
            val instArr = payload.optJSONArray("installments") ?: JSONArray()
            val parsedInstallments = buildList {
                for (i in 0 until instArr.length()) {
                    val obj = instArr.optJSONObject(i) ?: continue
                    val paidAt = if (obj.isNull("paidAtMillis")) null else obj.optLong("paidAtMillis")
                    add(
                        InstallmentEntity(
                            id = 0L,
                            debtId = existingId,
                            installmentNumber = obj.optInt("installmentNumber", i + 1).coerceAtLeast(1),
                            totalInstallments = obj.optInt("totalInstallments", instArr.length().coerceAtLeast(1)).coerceAtLeast(1),
                            amount = obj.optDouble("amount", 0.0).coerceAtLeast(0.0),
                            dueDateEpochDay = obj.optLong("dueDateEpochDay", firstDue),
                            isPaid = obj.optBoolean("isPaid", false),
                            paidAtMillis = paidAt,
                            isAmountPending = obj.optBoolean("isAmountPending", false),
                        ),
                    )
                }
            }
            val totalFromInst = parsedInstallments.sumOf { it.amount }
            val debt = DebtEntity(
                id = existingId,
                title = payload.optString("title").trim().ifBlank { "Borç" },
                institution = payload.optString("institution").trim(),
                category = DebtCategory.fromNameSafe(payload.optString("category")),
                planType = PlanType.fromNameSafe(payload.optString("planType")),
                totalAmount = payload.optDouble("totalAmount", totalFromInst).takeIf { !it.isNaN() } ?: totalFromInst,
                installmentCount = payload.optInt("installmentCount", parsedInstallments.size.coerceAtLeast(1)).coerceAtLeast(1),
                firstDueDateEpochDay = parsedInstallments.minOfOrNull { it.dueDateEpochDay } ?: firstDue,
                maturityDateEpochDay = parsedInstallments.maxOfOrNull { it.dueDateEpochDay }
                    ?: payload.optLong("maturityDateEpochDay", firstDue),
                reminderDaysBefore = payload.optInt("reminderDaysBefore", 3).coerceIn(0, 14),
                isAutoPay = payload.optBoolean("isAutoPay", false),
                tags = payload.optString("tags").trim(),
                notes = payload.optString("notes").trim(),
                renewalPolicyType = payload.optString("renewalPolicyType").trim(),
                renewalDateEpochDay = if (payload.isNull("renewalDateEpochDay")) null else payload.optLong("renewalDateEpochDay"),
                renewalWarningDaysBefore = payload.optInt("renewalWarningDaysBefore", 0).coerceAtLeast(0),
                principalAmount = payload.optDouble("principalAmount", 0.0).coerceAtLeast(0.0),
                monthlyInterestRate = payload.optDouble("monthlyInterestRate", 0.0).coerceAtLeast(0.0),
                includeKkdfBsmv = false,
                originalTermMonths = payload.optInt("originalTermMonths", 0).coerceAtLeast(0),
                priorPaidInstallments = payload.optInt("priorPaidInstallments", 0).coerceAtLeast(0),
                createdAtMillis = payload.optLong("createdAtMillis", System.currentTimeMillis()),
                isArchived = payload.optBoolean("isArchived", false),
                archivedAtEpochDay = if (payload.isNull("archivedAtEpochDay")) null else payload.optLong("archivedAtEpochDay"),
            )
            return debt to parsedInstallments
        }

        fun buildSyncPayloadForPolicy(p: AnnualExpenseEntity): JSONObject = JSONObject().apply {
            put("title", p.title)
            put("category", p.category.name)
            put("recurrence", p.recurrence.name)
            put("amount", p.amount)
            put("nextDueDateEpochDay", p.nextDueDateEpochDay)
            put("warningDaysBefore", p.warningDaysBefore)
            put("tags", p.tags)
            put("notes", p.notes)
            put("installmentCount", p.safeInstallmentCount)
            put("companyName", p.companyName)
            put("createdAtMillis", p.createdAtMillis)
        }

        fun mapRecordPayloadToPolicy(payload: JSONObject, existingId: Long = 0L): AnnualExpenseEntity =
            AnnualExpenseEntity(
                id = existingId,
                title = payload.optString("title").trim().ifBlank { "Poliçe" },
                category = AnnualExpenseCategory.fromNameSafe(payload.optString("category")),
                recurrence = AnnualRecurrence.fromNameSafe(payload.optString("recurrence")),
                amount = payload.optDouble("amount", 0.0).coerceAtLeast(0.0),
                nextDueDateEpochDay = payload.optLong("nextDueDateEpochDay", 0L),
                warningDaysBefore = payload.optInt("warningDaysBefore", 0).coerceAtLeast(0),
                tags = payload.optString("tags").trim(),
                notes = payload.optString("notes").trim(),
                createdAtMillis = payload.optLong("createdAtMillis", System.currentTimeMillis()),
                installmentCount = payload.optInt("installmentCount", 1).coerceIn(1, 24),
                companyName = payload.optString("companyName").trim(),
            )

        fun buildSyncPayloadForIncome(i: IncomeEntity): JSONObject = JSONObject().apply {
            put("title", i.title)
            put("source", i.source)
            put("category", i.category.name)
            put("frequency", i.frequency.name)
            put("amount", i.amount)
            put("dateEpochDay", i.dateEpochDay)
            put("isActive", i.isActive)
            put("notes", i.notes)
            put("createdAtMillis", i.createdAtMillis)
        }

        fun mapRecordPayloadToIncome(payload: JSONObject, existingId: Long = 0L): IncomeEntity =
            IncomeEntity(
                id = existingId,
                title = payload.optString("title").trim().ifBlank { "Gelir" },
                source = payload.optString("source").trim(),
                category = IncomeCategory.fromNameSafe(payload.optString("category")),
                frequency = IncomeFrequency.fromNameSafe(payload.optString("frequency")),
                amount = payload.optDouble("amount", 0.0).coerceAtLeast(0.0),
                dateEpochDay = payload.optLong("dateEpochDay", 0L),
                isActive = payload.optBoolean("isActive", true),
                notes = payload.optString("notes").trim(),
                createdAtMillis = payload.optLong("createdAtMillis", System.currentTimeMillis()),
            )

        fun buildSyncPayloadForAsset(a: SavingsAssetEntity): JSONObject = JSONObject().apply {
            put("title", a.title)
            put("assetType", a.assetType.name)
            put("quantity", a.quantity)
            if (a.purchaseUnitPriceTry != null) put("purchaseUnitPriceTry", a.purchaseUnitPriceTry)
            else put("purchaseUnitPriceTry", JSONObject.NULL)
            if (a.customUnitPriceTry != null) put("customUnitPriceTry", a.customUnitPriceTry)
            else put("customUnitPriceTry", JSONObject.NULL)
            put("locationOrCustody", a.locationOrCustody)
            put("notes", a.notes)
            put("createdAtMillis", a.createdAtMillis)
        }

        fun mapRecordPayloadToAsset(payload: JSONObject, existingId: Long = 0L): SavingsAssetEntity =
            SavingsAssetEntity(
                id = existingId,
                title = payload.optString("title").trim().ifBlank { "Varlık" },
                assetType = SavingsAssetType.fromNameSafe(payload.optString("assetType")),
                quantity = payload.optDouble("quantity", 0.0).coerceAtLeast(0.0),
                purchaseUnitPriceTry = if (payload.isNull("purchaseUnitPriceTry")) null else payload.optDouble("purchaseUnitPriceTry"),
                customUnitPriceTry = if (payload.isNull("customUnitPriceTry")) null else payload.optDouble("customUnitPriceTry"),
                locationOrCustody = payload.optString("locationOrCustody").trim(),
                notes = payload.optString("notes").trim(),
                createdAtMillis = payload.optLong("createdAtMillis", System.currentTimeMillis()),
            )

        fun buildSyncPayloadForGoal(g: SavingsGoalEntity): JSONObject = JSONObject().apply {
            put("title", g.title)
            put("currency", g.currency.name)
            put("targetAmount", g.targetAmount)
            put("currentAmount", g.currentAmount)
            if (g.targetDateEpochDay != null) put("targetDateEpochDay", g.targetDateEpochDay)
            else put("targetDateEpochDay", JSONObject.NULL)
            put("notes", g.notes)
            put("createdAtMillis", g.createdAtMillis)
        }

        fun mapRecordPayloadToGoal(payload: JSONObject, existingId: Long = 0L): SavingsGoalEntity =
            SavingsGoalEntity(
                id = existingId,
                title = payload.optString("title").trim().ifBlank { "Hedef" },
                currency = GoalCurrency.fromNameSafe(payload.optString("currency")),
                targetAmount = payload.optDouble("targetAmount", 0.0).coerceAtLeast(0.0),
                currentAmount = payload.optDouble("currentAmount", 0.0).coerceAtLeast(0.0),
                targetDateEpochDay = if (payload.isNull("targetDateEpochDay")) null else payload.optLong("targetDateEpochDay"),
                notes = payload.optString("notes").trim(),
                createdAtMillis = payload.optLong("createdAtMillis", System.currentTimeMillis()),
            )

        fun buildSyncPayloadForLedger(l: PersonalLedgerEntity): JSONObject = JSONObject().apply {
            put("personName", l.personName)
            put("direction", l.direction.name)
            put("currency", l.currency.name)
            put("amount", l.amount)
            if (l.dueDateEpochDay != null) put("dueDateEpochDay", l.dueDateEpochDay)
            else put("dueDateEpochDay", JSONObject.NULL)
            put("isSettled", l.isSettled)
            put("notes", l.notes)
            put("createdAtMillis", l.createdAtMillis)
        }

        fun mapRecordPayloadToLedger(payload: JSONObject, existingId: Long = 0L): PersonalLedgerEntity =
            PersonalLedgerEntity(
                id = existingId,
                personName = payload.optString("personName").trim().ifBlank { "Kişi" },
                direction = LedgerDirection.fromNameSafe(payload.optString("direction")),
                currency = LedgerCurrency.fromNameSafe(payload.optString("currency")),
                amount = payload.optDouble("amount", 0.0).coerceAtLeast(0.0),
                dueDateEpochDay = if (payload.isNull("dueDateEpochDay")) null else payload.optLong("dueDateEpochDay"),
                isSettled = payload.optBoolean("isSettled", false),
                notes = payload.optString("notes").trim(),
                createdAtMillis = payload.optLong("createdAtMillis", System.currentTimeMillis()),
            )

        fun buildPreferencesPayload(
            pers: PersonalizationPreferences,
            privacyMode: Boolean,
        ): JSONObject = JSONObject().apply {
            put("themeMode", pers.themeMode.name)
            put("accentPalette", pers.accentPalette.name)
            put("uiDensity", pers.uiDensity.name)
            put("fontScale", pers.fontScale.name)
            put("showDecimals", pers.showDecimals)
            put("privacyMode", privacyMode)
            put("privacyMaskStyle", pers.privacyMaskStyle.name)
            put(
                "moduleVisibility",
                JSONObject().apply {
                    put("showPersonalLedger", pers.moduleVisibility.showPersonalLedger)
                    put("showSavingsAssets", pers.moduleVisibility.showSavingsAssets)
                    put("showAnnualExpenses", pers.moduleVisibility.showAnnualExpenses)
                },
            )
            put("updatedAtMs", System.currentTimeMillis())
        }
    }
}
