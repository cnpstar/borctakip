package com.example.data

import com.example.data.model.AnnualExpenseCategory
import com.example.data.model.AnnualExpenseEntity
import com.example.data.model.AnnualRecurrence
import com.example.data.model.DebtCategory
import com.example.data.model.DebtEntity
import com.example.data.model.DebtWithInstallments
import com.example.data.model.GoalCurrency
import com.example.data.model.IncomeCategory
import com.example.data.model.IncomeEntity
import com.example.data.model.IncomeFrequency
import com.example.data.model.InstallmentEntity
import com.example.data.model.LedgerCurrency
import com.example.data.model.LedgerDirection
import com.example.data.model.PersonalLedgerEntity
import com.example.data.model.PlanType
import com.example.data.model.SavingsAssetEntity
import com.example.data.model.SavingsAssetType
import com.example.data.model.SavingsGoalEntity
import org.json.JSONArray
import org.json.JSONObject
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

import com.example.data.model.BackupStockPortfolio
import com.example.data.model.BackupStockTransaction
import com.example.data.model.BackupVaultItem
import com.example.data.model.PersonalizationPreferences
import com.example.data.model.StockCurrency
import com.example.data.model.StockMarket
import com.example.data.model.StockPortfolioEntity
import com.example.data.model.StockTransactionEntity
import com.example.data.model.StockTransactionType
import com.example.data.model.VaultCategory

data class BackupPayload(
    val debts: List<Pair<DebtEntity, List<InstallmentEntity>>>,
    val incomes: List<IncomeEntity>,
    val goals: List<SavingsGoalEntity>,
    val personalLedger: List<PersonalLedgerEntity> = emptyList(),
    val annualExpenses: List<AnnualExpenseEntity> = emptyList(),
    val savingsAssets: List<SavingsAssetEntity> = emptyList(),
    val vaultItems: List<BackupVaultItem> = emptyList(),
    val hasVaultSection: Boolean = false,
    val stockPortfolios: List<BackupStockPortfolio> = emptyList(),
    val stockTransactions: List<BackupStockTransaction> = emptyList(),
    val personalization: PersonalizationPreferences? = null,
    val schemaVersion: Int = BackupManager.BACKUP_SCHEMA_VERSION,
) {
    val totalFinancialRecords: Int
        get() = debts.size + incomes.size + goals.size + personalLedger.size +
            annualExpenses.size + savingsAssets.size + stockPortfolios.size +
            stockTransactions.size + vaultItems.size
}

object BackupManager {
    const val BACKUP_SCHEMA_VERSION = 5
    const val MAX_RECORDS_PER_CATEGORY = 10_000
    const val MAX_INSTALLMENTS_PER_DEBT = 600

    private fun requireFiniteNonNegative(value: Double, fieldName: String): Double {
        require(value.isFinite() && value >= 0.0) {
            "Yedek dosyasında geçersiz sayısal değer ($fieldName)."
        }
        return value
    }

    private fun requireFiniteOptionalNonNegative(value: Double?, fieldName: String): Double? {
        if (value == null) return null
        require(value.isFinite() && value >= 0.0) {
            "Yedek dosyasında geçersiz sayısal değer ($fieldName)."
        }
        return value
    }

    fun exportToJson(
        debts: List<DebtWithInstallments>,
        incomes: List<IncomeEntity>,
        goals: List<SavingsGoalEntity>,
        personalLedger: List<PersonalLedgerEntity>,
        annualExpenses: List<AnnualExpenseEntity>,
        savingsAssets: List<SavingsAssetEntity> = emptyList(),
        personalization: PersonalizationPreferences? = null,
        vaultItems: List<BackupVaultItem> = emptyList(),
        stockPortfolios: List<BackupStockPortfolio> = emptyList(),
        stockTransactions: List<BackupStockTransaction> = emptyList(),
        includeVault: Boolean = false,
    ): String {
        val root = JSONObject().apply {
            put("app", "VadePlan")
            put("version", BACKUP_SCHEMA_VERSION)
            put("exportedAtMillis", System.currentTimeMillis())
        }

        val debtsArr = JSONArray()
        debts.forEach { dwi ->
            val d = dwi.debt
            val debtObj = JSONObject().apply {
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
                if (d.renewalDateEpochDay != null) {
                    put("renewalDateEpochDay", d.renewalDateEpochDay)
                }
                put("renewalWarningDaysBefore", d.renewalWarningDaysBefore)
                put("principalAmount", d.principalAmount)
                put("monthlyInterestRate", d.monthlyInterestRate)
                put("includeKkdfBsmv", false)
                put("originalTermMonths", d.originalTermMonths)
                put("priorPaidInstallments", d.priorPaidInstallments)
                put("createdAtMillis", d.createdAtMillis)
                put("isArchived", d.isArchived)
                if (d.archivedAtEpochDay != null) {
                    put("archivedAtEpochDay", d.archivedAtEpochDay)
                }
                if (d.archivedUsdRate != null) {
                    put("archivedUsdRate", d.archivedUsdRate)
                }
                if (d.archivedEurRate != null) {
                    put("archivedEurRate", d.archivedEurRate)
                }
                if (d.archivedGoldGramRate != null) {
                    put("archivedGoldGramRate", d.archivedGoldGramRate)
                }
                if (d.archivedGoldQuarterRate != null) {
                    put("archivedGoldQuarterRate", d.archivedGoldQuarterRate)
                }
            }
            val instArr = JSONArray()
            dwi.sortedInstallments.forEach { inst ->
                instArr.put(
                    JSONObject().apply {
                        put("installmentNumber", inst.installmentNumber)
                        put("totalInstallments", inst.totalInstallments)
                        put("amount", inst.amount)
                        put("dueDateEpochDay", inst.dueDateEpochDay)
                        put("isPaid", inst.isPaid)
                        put("isAmountPending", inst.isAmountPending)
                        if (inst.paidAtMillis != null) {
                            put("paidAtMillis", inst.paidAtMillis)
                        }
                    }
                )
            }
            debtObj.put("installments", instArr)
            debtsArr.put(debtObj)
        }
        root.put("debts", debtsArr)

        val incomesArr = JSONArray()
        incomes.forEach { inc ->
            incomesArr.put(
                JSONObject().apply {
                    put("title", inc.title)
                    put("source", inc.source)
                    put("category", inc.category.name)
                    put("frequency", inc.frequency.name)
                    put("amount", inc.amount)
                    put("dateEpochDay", inc.dateEpochDay)
                    put("isActive", inc.isActive)
                    put("notes", inc.notes)
                    put("createdAtMillis", inc.createdAtMillis)
                }
            )
        }
        root.put("incomes", incomesArr)

        val goalsArr = JSONArray()
        goals.forEach { g ->
            goalsArr.put(
                JSONObject().apply {
                    put("title", g.title)
                    put("currency", g.currency.name)
                    put("targetAmount", g.targetAmount)
                    put("currentAmount", g.currentAmount)
                    if (g.targetDateEpochDay != null) {
                        put("targetDateEpochDay", g.targetDateEpochDay)
                    }
                    put("notes", g.notes)
                    put("createdAtMillis", g.createdAtMillis)
                }
            )
        }
        root.put("savingsGoals", goalsArr)

        val ledgerArr = JSONArray()
        personalLedger.forEach { entry ->
            ledgerArr.put(
                JSONObject().apply {
                    put("personName", entry.personName)
                    put("direction", entry.direction.name)
                    put("currency", entry.currency.name)
                    put("amount", entry.amount)
                    if (entry.dueDateEpochDay != null) {
                        put("dueDateEpochDay", entry.dueDateEpochDay)
                    }
                    put("isSettled", entry.isSettled)
                    put("notes", entry.notes)
                    put("createdAtMillis", entry.createdAtMillis)
                }
            )
        }
        root.put("personalLedger", ledgerArr)

        val annualArr = JSONArray()
        annualExpenses.forEach { exp ->
            annualArr.put(
                JSONObject().apply {
                    put("title", exp.title)
                    put("category", exp.category.name)
                    put("recurrence", exp.recurrence.name)
                    put("amount", exp.amount)
                    put("nextDueDateEpochDay", exp.nextDueDateEpochDay)
                    put("warningDaysBefore", exp.warningDaysBefore)
                    put("tags", exp.tags)
                    put("notes", exp.notes)
                    put("createdAtMillis", exp.createdAtMillis)
                    put("installmentCount", exp.safeInstallmentCount)
                    put("companyName", exp.companyName)
                }
            )
        }
        root.put("annualExpenses", annualArr)

        val assetsArr = JSONArray()
        savingsAssets.forEach { asset ->
            assetsArr.put(
                JSONObject().apply {
                    put("title", asset.title)
                    put("assetType", asset.assetType.name)
                    put("quantity", asset.quantity)
                    if (asset.purchaseUnitPriceTry != null) {
                        put("purchaseUnitPriceTry", asset.purchaseUnitPriceTry)
                    }
                    if (asset.customUnitPriceTry != null) {
                        put("customUnitPriceTry", asset.customUnitPriceTry)
                    }
                    put("locationOrCustody", asset.locationOrCustody)
                    put("notes", asset.notes)
                    put("createdAtMillis", asset.createdAtMillis)
                }
            )
        }
        root.put("savingsAssets", assetsArr)

        // Vault items are strictly restricted to password-protected .vpbackup exports (includeVault = true)
        if (includeVault) {
            val vaultArr = JSONArray()
            vaultItems.forEach { v ->
                vaultArr.put(
                    JSONObject().apply {
                        put("title", v.title)
                        put("category", v.category.name)
                        put("institution", v.institution)
                        put("primaryValue", v.primaryValue)
                        put("secondaryValue", v.secondaryValue)
                        put("maskedPreview", v.maskedPreview)
                        put("notes", v.notes)
                        if (v.linkedDebtIndex != null) {
                            put("linkedDebtIndex", v.linkedDebtIndex)
                        }
                        if (v.linkedAnnualExpenseIndex != null) {
                            put("linkedAnnualExpenseIndex", v.linkedAnnualExpenseIndex)
                        }
                        put("isFavorite", v.isFavorite)
                        put("createdAtMillis", v.createdAtMillis)
                        put("updatedAtMillis", v.updatedAtMillis)
                    },
                )
            }
            root.put("vaultItems", vaultArr)
        }

        val stockPortfoliosArr = JSONArray()
        stockPortfolios.forEach { p ->
            stockPortfoliosArr.put(
                JSONObject().apply {
                    put("name", p.name)
                    put("colorKey", p.colorKey)
                    put("description", p.description)
                    put("sortOrder", p.sortOrder)
                    put("createdAtMillis", p.createdAtMillis)
                },
            )
        }
        root.put("stockPortfolios", stockPortfoliosArr)

        val stockTxArr = JSONArray()
        stockTransactions.forEach { tx ->
            stockTxArr.put(
                JSONObject().apply {
                    put("portfolioIndex", tx.portfolioIndex)
                    put("symbol", tx.symbol)
                    put("displayCode", tx.displayCode)
                    put("companyName", tx.companyName)
                    put("market", tx.market.name)
                    put("currency", tx.currency.name)
                    put("type", tx.type.name)
                    put("quantity", tx.quantity)
                    put("unitPrice", tx.unitPrice)
                    put("commission", tx.commission)
                    put("splitMultiplier", tx.splitMultiplier)
                    put("dividendTotalNet", tx.dividendTotalNet)
                    put("dividendPerShare", tx.dividendPerShare)
                    put("transactionDateEpochDay", tx.transactionDateEpochDay)
                    put("notes", tx.notes)
                    put("createdAtMillis", tx.createdAtMillis)
                },
            )
        }
        root.put("stockTransactions", stockTxArr)

        if (personalization != null) {
            root.put("personalization", personalization.toBackupJson())
        }

        return root.toString(2)
    }

    fun parseBackupJson(rawJson: String): Result<BackupPayload> = runCatching {
        val root = JSONObject(rawJson)
        require(root.optString("app") == "VadePlan") {
            "Geçerli bir VadePlan yedek dosyası değil."
        }
        val schemaVersion = root.optInt("version", 1)

        val debtsList = mutableListOf<Pair<DebtEntity, List<InstallmentEntity>>>()
        val debtsArr = root.optJSONArray("debts") ?: JSONArray()
        require(debtsArr.length() <= MAX_RECORDS_PER_CATEGORY) {
            "Yedek dosyasındaki borç kayıt sayısı güvenlik sınırını aşıyor."
        }
        for (i in 0 until debtsArr.length()) {
            val obj = debtsArr.getJSONObject(i)
            val parsedCategory = DebtCategory.fromNameSafe(obj.optString("category", ""))
            val debt = DebtEntity(
                title = obj.getString("title"),
                institution = obj.optString("institution", ""),
                category = parsedCategory,
                planType = PlanType.fromNameSafe(obj.optString("planType", "")),
                totalAmount = requireFiniteNonNegative(obj.getDouble("totalAmount"), "debt.totalAmount"),
                installmentCount = obj.optInt("installmentCount", 1),
                firstDueDateEpochDay = obj.getLong("firstDueDateEpochDay"),
                maturityDateEpochDay = obj.getLong("maturityDateEpochDay"),
                reminderDaysBefore = obj.optInt("reminderDaysBefore", 3),
                isAutoPay = obj.optBoolean("isAutoPay", false),
                tags = obj.optString("tags", ""),
                notes = obj.optString("notes", ""),
                renewalPolicyType = obj.optString("renewalPolicyType", ""),
                renewalDateEpochDay = if (obj.has("renewalDateEpochDay") && !obj.isNull("renewalDateEpochDay")) {
                    obj.getLong("renewalDateEpochDay")
                } else {
                    null
                },
                renewalWarningDaysBefore = obj.optInt("renewalWarningDaysBefore", 0),
                principalAmount = requireFiniteNonNegative(obj.optDouble("principalAmount", 0.0), "debt.principalAmount"),
                monthlyInterestRate = requireFiniteNonNegative(obj.optDouble("monthlyInterestRate", 0.0), "debt.monthlyInterestRate"),
                includeKkdfBsmv = false,
                originalTermMonths = obj.optInt("originalTermMonths", 0),
                priorPaidInstallments = obj.optInt("priorPaidInstallments", 0),
                createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                isArchived = obj.optBoolean("isArchived", false),
                archivedAtEpochDay = if (obj.has("archivedAtEpochDay") && !obj.isNull("archivedAtEpochDay")) {
                    obj.getLong("archivedAtEpochDay")
                } else {
                    null
                },
                archivedUsdRate = requireFiniteOptionalNonNegative(
                    if (obj.has("archivedUsdRate") && !obj.isNull("archivedUsdRate")) obj.getDouble("archivedUsdRate") else null,
                    "debt.archivedUsdRate",
                ),
                archivedEurRate = requireFiniteOptionalNonNegative(
                    if (obj.has("archivedEurRate") && !obj.isNull("archivedEurRate")) obj.getDouble("archivedEurRate") else null,
                    "debt.archivedEurRate",
                ),
                archivedGoldGramRate = requireFiniteOptionalNonNegative(
                    if (obj.has("archivedGoldGramRate") && !obj.isNull("archivedGoldGramRate")) obj.getDouble("archivedGoldGramRate") else null,
                    "debt.archivedGoldGramRate",
                ),
                archivedGoldQuarterRate = requireFiniteOptionalNonNegative(
                    if (obj.has("archivedGoldQuarterRate") && !obj.isNull("archivedGoldQuarterRate")) obj.getDouble("archivedGoldQuarterRate") else null,
                    "debt.archivedGoldQuarterRate",
                ),
            )
            val instArr = obj.optJSONArray("installments") ?: JSONArray()
            require(instArr.length() <= MAX_INSTALLMENTS_PER_DEBT) {
                "Yedek dosyasındaki bir borca ait taksit sayısı güvenlik sınırını ($MAX_INSTALLMENTS_PER_DEBT) aşıyor."
            }
            val instList = mutableListOf<InstallmentEntity>()
            for (j in 0 until instArr.length()) {
                val io = instArr.getJSONObject(j)
                instList.add(
                    InstallmentEntity(
                        debtId = 0L,
                        installmentNumber = io.getInt("installmentNumber"),
                        totalInstallments = io.getInt("totalInstallments"),
                        amount = requireFiniteNonNegative(io.getDouble("amount"), "installment.amount"),
                        dueDateEpochDay = io.getLong("dueDateEpochDay"),
                        isPaid = io.optBoolean("isPaid", false),
                        paidAtMillis = if (io.has("paidAtMillis") && !io.isNull("paidAtMillis")) {
                            io.getLong("paidAtMillis")
                        } else {
                            null
                        },
                        isAmountPending = io.optBoolean("isAmountPending", false),
                    )
                )
            }
            debtsList.add(debt to instList)
        }

        val incomesList = mutableListOf<IncomeEntity>()
        val incomesArr = root.optJSONArray("incomes") ?: JSONArray()
        require(incomesArr.length() <= MAX_RECORDS_PER_CATEGORY) {
            "Yedek dosyasındaki gelir kayıt sayısı güvenlik sınırını aşıyor."
        }
        for (i in 0 until incomesArr.length()) {
            val obj = incomesArr.getJSONObject(i)
            incomesList.add(
                IncomeEntity(
                    title = obj.getString("title"),
                    source = obj.optString("source", ""),
                    category = IncomeCategory.fromNameSafe(obj.optString("category", "")),
                    frequency = IncomeFrequency.fromNameSafe(obj.optString("frequency", "")),
                    amount = requireFiniteNonNegative(obj.getDouble("amount"), "income.amount"),
                    dateEpochDay = obj.getLong("dateEpochDay"),
                    isActive = obj.optBoolean("isActive", true),
                    notes = obj.optString("notes", ""),
                    createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                )
            )
        }

        val goalsList = mutableListOf<SavingsGoalEntity>()
        val goalsArr = root.optJSONArray("savingsGoals") ?: JSONArray()
        require(goalsArr.length() <= MAX_RECORDS_PER_CATEGORY) {
            "Yedek dosyasındaki hedef kayıt sayısı güvenlik sınırını aşıyor."
        }
        for (i in 0 until goalsArr.length()) {
            val obj = goalsArr.getJSONObject(i)
            goalsList.add(
                SavingsGoalEntity(
                    title = obj.getString("title"),
                    currency = GoalCurrency.fromNameSafe(obj.optString("currency", "TRY")),
                    targetAmount = requireFiniteNonNegative(obj.getDouble("targetAmount"), "goal.targetAmount"),
                    currentAmount = requireFiniteNonNegative(obj.optDouble("currentAmount", 0.0), "goal.currentAmount"),
                    targetDateEpochDay = if (obj.has("targetDateEpochDay") && !obj.isNull("targetDateEpochDay")) {
                        obj.getLong("targetDateEpochDay")
                    } else {
                        null
                    },
                    notes = obj.optString("notes", ""),
                    createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                )
            )
        }

        val ledgerList = mutableListOf<PersonalLedgerEntity>()
        val ledgerArr = root.optJSONArray("personalLedger") ?: JSONArray()
        require(ledgerArr.length() <= MAX_RECORDS_PER_CATEGORY) {
            "Yedek dosyasındaki kişi kayıt sayısı güvenlik sınırını aşıyor."
        }
        for (i in 0 until ledgerArr.length()) {
            val obj = ledgerArr.getJSONObject(i)
            ledgerList.add(
                PersonalLedgerEntity(
                    personName = obj.getString("personName"),
                    direction = LedgerDirection.fromNameSafe(obj.optString("direction", "")),
                    currency = LedgerCurrency.fromNameSafe(obj.optString("currency", "TRY")),
                    amount = requireFiniteNonNegative(obj.getDouble("amount"), "personalLedger.amount"),
                    dueDateEpochDay = if (obj.has("dueDateEpochDay") && !obj.isNull("dueDateEpochDay")) {
                        obj.getLong("dueDateEpochDay")
                    } else {
                        null
                    },
                    isSettled = obj.optBoolean("isSettled", false),
                    notes = obj.optString("notes", ""),
                    createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                )
            )
        }

        val annualList = mutableListOf<AnnualExpenseEntity>()
        val annualArr = root.optJSONArray("annualExpenses") ?: JSONArray()
        require(annualArr.length() <= MAX_RECORDS_PER_CATEGORY) {
            "Yedek dosyasındaki yıllık gider kayıt sayısı güvenlik sınırını aşıyor."
        }
        for (i in 0 until annualArr.length()) {
            val obj = annualArr.getJSONObject(i)
            annualList.add(
                AnnualExpenseEntity(
                    title = obj.getString("title"),
                    category = AnnualExpenseCategory.fromNameSafe(obj.optString("category", "")),
                    recurrence = AnnualRecurrence.fromNameSafe(obj.optString("recurrence", "")),
                    amount = requireFiniteNonNegative(obj.getDouble("amount"), "annualExpense.amount"),
                    nextDueDateEpochDay = obj.getLong("nextDueDateEpochDay"),
                    warningDaysBefore = obj.optInt("warningDaysBefore", 0),
                    tags = obj.optString("tags", ""),
                    notes = obj.optString("notes", ""),
                    createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                    installmentCount = obj.optInt("installmentCount", 1).coerceIn(1, 24),
                    companyName = obj.optString("companyName", ""),
                )
            )
        }

        val assetsList = mutableListOf<SavingsAssetEntity>()
        val assetsArr = root.optJSONArray("savingsAssets") ?: JSONArray()
        require(assetsArr.length() <= MAX_RECORDS_PER_CATEGORY) {
            "Yedek dosyasındaki varlık kayıt sayısı güvenlik sınırını aşıyor."
        }
        for (i in 0 until assetsArr.length()) {
            val obj = assetsArr.getJSONObject(i)
            assetsList.add(
                SavingsAssetEntity(
                    title = obj.getString("title"),
                    assetType = SavingsAssetType.fromNameSafe(obj.optString("assetType", "")),
                    quantity = requireFiniteNonNegative(obj.getDouble("quantity"), "savingsAsset.quantity"),
                    purchaseUnitPriceTry = requireFiniteOptionalNonNegative(
                        if (obj.has("purchaseUnitPriceTry") && !obj.isNull("purchaseUnitPriceTry")) obj.getDouble("purchaseUnitPriceTry") else null,
                        "savingsAsset.purchaseUnitPriceTry",
                    ),
                    customUnitPriceTry = requireFiniteOptionalNonNegative(
                        if (obj.has("customUnitPriceTry") && !obj.isNull("customUnitPriceTry")) obj.getDouble("customUnitPriceTry") else null,
                        "savingsAsset.customUnitPriceTry",
                    ),
                    locationOrCustody = obj.optString("locationOrCustody", ""),
                    notes = obj.optString("notes", ""),
                    createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                )
            )
        }

        val hasVaultSection = root.has("vaultItems") && !root.isNull("vaultItems")
        val vaultList = mutableListOf<BackupVaultItem>()
        if (hasVaultSection) {
            val vaultArr = root.optJSONArray("vaultItems") ?: JSONArray()
            require(vaultArr.length() <= MAX_RECORDS_PER_CATEGORY) {
                "Yedek dosyasındaki kasa kayıt sayısı güvenlik sınırını aşıyor."
            }
            for (i in 0 until vaultArr.length()) {
                val obj = vaultArr.getJSONObject(i)
                vaultList.add(
                    BackupVaultItem(
                        title = obj.getString("title"),
                        category = VaultCategory.fromNameSafe(obj.optString("category", "")),
                        institution = obj.optString("institution", ""),
                        primaryValue = obj.optString("primaryValue", ""),
                        secondaryValue = obj.optString("secondaryValue", ""),
                        maskedPreview = obj.optString("maskedPreview", ""),
                        notes = obj.optString("notes", ""),
                        linkedDebtIndex = if (obj.has("linkedDebtIndex") && !obj.isNull("linkedDebtIndex")) {
                            obj.getInt("linkedDebtIndex")
                        } else {
                            null
                        },
                        linkedAnnualExpenseIndex = if (obj.has("linkedAnnualExpenseIndex") && !obj.isNull("linkedAnnualExpenseIndex")) {
                            obj.getInt("linkedAnnualExpenseIndex")
                        } else {
                            null
                        },
                        isFavorite = obj.optBoolean("isFavorite", false),
                        createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                        updatedAtMillis = obj.optLong("updatedAtMillis", System.currentTimeMillis()),
                    ),
                )
            }
        }

        val stockPortfoliosList = mutableListOf<BackupStockPortfolio>()
        val stockPortfoliosArr = root.optJSONArray("stockPortfolios") ?: JSONArray()
        require(stockPortfoliosArr.length() <= MAX_RECORDS_PER_CATEGORY) {
            "Yedek dosyasındaki hisse portföy sayısı güvenlik sınırını aşıyor."
        }
        for (i in 0 until stockPortfoliosArr.length()) {
            val obj = stockPortfoliosArr.getJSONObject(i)
            stockPortfoliosList.add(
                BackupStockPortfolio(
                    name = obj.getString("name"),
                    colorKey = obj.optString("colorKey", "TEAL"),
                    description = obj.optString("description", ""),
                    sortOrder = obj.optInt("sortOrder", i),
                    createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                ),
            )
        }

        val stockTransactionsList = mutableListOf<BackupStockTransaction>()
        val stockTransactionsArr = root.optJSONArray("stockTransactions") ?: JSONArray()
        require(stockTransactionsArr.length() <= MAX_RECORDS_PER_CATEGORY) {
            "Yedek dosyasındaki hisse işlem sayısı güvenlik sınırını aşıyor."
        }
        for (i in 0 until stockTransactionsArr.length()) {
            val obj = stockTransactionsArr.getJSONObject(i)
            stockTransactionsList.add(
                BackupStockTransaction(
                    portfolioIndex = obj.optInt("portfolioIndex", 0),
                    symbol = obj.getString("symbol").trim().uppercase(),
                    displayCode = obj.optString("displayCode", "").ifBlank {
                        obj.getString("symbol").substringBefore(".")
                    },
                    companyName = obj.optString("companyName", ""),
                    market = StockMarket.fromNameSafe(obj.optString("market", "")),
                    currency = StockCurrency.fromNameSafe(obj.optString("currency", "TRY")),
                    type = StockTransactionType.fromNameSafe(obj.optString("type", "")),
                    quantity = requireFiniteNonNegative(obj.optDouble("quantity", 0.0), "stockTransaction.quantity"),
                    unitPrice = requireFiniteNonNegative(obj.optDouble("unitPrice", 0.0), "stockTransaction.unitPrice"),
                    commission = requireFiniteNonNegative(obj.optDouble("commission", 0.0), "stockTransaction.commission"),
                    splitMultiplier = requireFiniteNonNegative(obj.optDouble("splitMultiplier", 1.0), "stockTransaction.splitMultiplier"),
                    dividendTotalNet = requireFiniteNonNegative(obj.optDouble("dividendTotalNet", 0.0), "stockTransaction.dividendTotalNet"),
                    dividendPerShare = requireFiniteNonNegative(obj.optDouble("dividendPerShare", 0.0), "stockTransaction.dividendPerShare"),
                    transactionDateEpochDay = obj.getLong("transactionDateEpochDay"),
                    notes = obj.optString("notes", ""),
                    createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                ),
            )
        }

        val parsedPersonalization = root.optJSONObject("personalization")?.let {
            PersonalizationPreferences.fromBackupJson(it)
        }

        BackupPayload(
            debts = debtsList,
            incomes = incomesList,
            goals = goalsList,
            personalLedger = ledgerList,
            annualExpenses = annualList,
            savingsAssets = assetsList,
            vaultItems = vaultList,
            hasVaultSection = hasVaultSection,
            stockPortfolios = stockPortfoliosList,
            stockTransactions = stockTransactionsList,
            personalization = parsedPersonalization,
            schemaVersion = schemaVersion,
        )
    }

    fun exportToCsv(
        debts: List<DebtWithInstallments>,
        incomes: List<IncomeEntity>,
        goals: List<SavingsGoalEntity>,
        personalLedger: List<PersonalLedgerEntity>,
        annualExpenses: List<AnnualExpenseEntity>,
        savingsAssets: List<SavingsAssetEntity> = emptyList(),
        stockPortfolios: List<StockPortfolioEntity> = emptyList(),
        stockTransactions: List<StockTransactionEntity> = emptyList(),
    ): String = buildString {
        append('\uFEFF')
        appendLine("Tip;Baslik;Kurum_Kisi;Kategori;Tutar;Para_Birimi;Tarih;Durum;Etiketler")
        debts.forEach { dwi ->
            val d = dwi.debt
            dwi.sortedInstallments.forEach { inst ->
                val title = "${d.title} (${d.displayInstallmentNumber(inst)}/${d.displayTotalInstallments(inst)})"
                val status = when {
                    inst.isPaid -> "Odendi"
                    inst.isAmountPending -> "Ekstre Bekleniyor"
                    else -> "Bekliyor"
                }
                appendLine(
                    listOf(
                        "Borc",
                        csvEscape(title),
                        csvEscape(d.institution),
                        csvEscape(d.category.titleTr),
                        formatCsvDecimal(inst.amount),
                        "TRY",
                        DateUtils.formatDateShort(inst.dueDateEpochDay),
                        status,
                        csvEscape(d.tags),
                    ).joinToString(";")
                )
            }
        }
        incomes.forEach { inc ->
            val status = if (inc.isActive) "Aktif (${inc.frequency.titleTr})" else "Pasif"
            appendLine(
                listOf(
                    "Gelir",
                    csvEscape(inc.title),
                    csvEscape(inc.source),
                    csvEscape(inc.category.titleTr),
                    formatCsvDecimal(inc.amount),
                    "TRY",
                    DateUtils.formatDateShort(inc.dateEpochDay),
                    status,
                    "-",
                ).joinToString(";")
            )
        }
        personalLedger.forEach { entry ->
            appendLine(
                listOf(
                    "Kisi_${entry.direction.shortTitleTr}",
                    csvEscape(entry.personName),
                    csvEscape(entry.personName),
                    csvEscape(entry.direction.titleTr),
                    formatCsvDecimal(entry.amount, minDecimals = 0, maxDecimals = 4),
                    entry.currency.code,
                    entry.dueDateEpochDay?.let { DateUtils.formatDateShort(it) } ?: "-",
                    if (entry.isSettled) "Kapandi" else "Acik",
                    "-",
                ).joinToString(";")
            )
        }
        annualExpenses.forEach { exp ->
            appendLine(
                listOf(
                    "Yillik_Gider",
                    csvEscape(exp.title),
                    if (exp.companyName.isBlank()) "-" else csvEscape(exp.companyName),
                    csvEscape(exp.category.titleTr),
                    formatCsvDecimal(exp.amount),
                    "TRY",
                    DateUtils.formatDateShort(exp.nextDueDateEpochDay),
                    "${exp.recurrence.titleTr} (${exp.paymentPlanSummaryTr})",
                    csvEscape(exp.tags),
                ).joinToString(";")
            )
        }
        goals.forEach { g ->
            appendLine(
                listOf(
                    "Birikim_Hedefi",
                    csvEscape(g.title),
                    "-",
                    "Hedef",
                    "${formatCsvDecimal(g.currentAmount)}/${formatCsvDecimal(g.targetAmount)}",
                    g.currency.code,
                    g.targetDateEpochDay?.let { DateUtils.formatDateShort(it) } ?: "-",
                    "%${(g.progressFraction * 100).toInt()}",
                    "-",
                ).joinToString(";")
            )
        }
        savingsAssets.forEach { asset ->
            appendLine(
                listOf(
                    "Varlik",
                    csvEscape(asset.title),
                    if (asset.locationOrCustody.isBlank()) "-" else csvEscape(asset.locationOrCustody),
                    csvEscape(asset.assetType.titleTr),
                    formatCsvDecimal(asset.quantity, minDecimals = 0, maxDecimals = 4),
                    asset.assetType.unitLabelTr,
                    "-",
                    asset.customUnitPriceTry?.let { "Ozel Fiyat: ${formatCsvDecimal(it)}" } ?: "Canli Kur",
                    "-",
                ).joinToString(";")
            )
        }
        val portfolioNameById = stockPortfolios.associate { it.id to it.name }
        stockTransactions.forEach { tx ->
            val pName = portfolioNameById[tx.portfolioId] ?: "Portfoy"
            val valueStr = when (tx.type) {
                StockTransactionType.BUY, StockTransactionType.SELL ->
                    formatCsvDecimal(tx.quantity * tx.unitPrice)
                StockTransactionType.DIVIDEND ->
                    formatCsvDecimal(if (tx.dividendTotalNet > 0.0) tx.dividendTotalNet else tx.dividendPerShare)
                StockTransactionType.SPLIT_BONUS ->
                    formatCsvDecimal(tx.splitMultiplier, minDecimals = 2, maxDecimals = 4)
            }
            val detailStatus = when (tx.type) {
                StockTransactionType.BUY, StockTransactionType.SELL ->
                    "${formatCsvDecimal(tx.quantity, minDecimals = 0, maxDecimals = 4)} lot @ ${formatCsvDecimal(tx.unitPrice)}"
                StockTransactionType.DIVIDEND ->
                    if (tx.dividendTotalNet > 0.0) "Net Toplam Temettu" else "Hisse Basi Temettu"
                StockTransactionType.SPLIT_BONUS ->
                    "Carpan x${formatCsvDecimal(tx.splitMultiplier, minDecimals = 2, maxDecimals = 4)}"
            }
            appendLine(
                listOf(
                    "Hisse_${tx.type.name}",
                    csvEscape("${tx.displayCode} (${tx.companyName.ifBlank { tx.symbol }})"),
                    csvEscape(pName),
                    csvEscape("${tx.market.badgeTr} · ${tx.type.titleTr}"),
                    valueStr,
                    tx.currency.code,
                    DateUtils.formatDateShort(tx.transactionDateEpochDay),
                    csvEscape(detailStatus),
                    "-",
                ).joinToString(";")
            )
        }
    }

    internal fun formatCsvDecimal(
        value: Double,
        minDecimals: Int = 2,
        maxDecimals: Int = 2,
    ): String {
        val symbols = DecimalFormatSymbols(Locale.forLanguageTag("tr-TR")).apply {
            decimalSeparator = ','
        }
        val df = DecimalFormat("0", symbols).apply {
            isGroupingUsed = false
            minimumFractionDigits = minDecimals
            maximumFractionDigits = maxDecimals
        }
        return df.format(value)
    }

    internal fun csvEscape(value: String): String {
        val startsWithFormulaTrigger = value.isNotEmpty() && when (value[0]) {
            '=', '+', '-', '@', '\t', '\r' -> true
            else -> false
        }
        val neutralized = if (startsWithFormulaTrigger) "'$value" else value
        val clean = neutralized
            .replace("\r\n", " ")
            .replace("\r", " ")
            .replace("\n", " ")
            .replace("\"", "\"\"")
        return if (clean.contains(";") || clean.contains("\"")) "\"$clean\"" else clean
    }
}
