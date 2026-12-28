package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.DateUtils
import com.example.data.MoneyMath
import com.example.data.model.AiAnalysisHistoryEntity
import com.example.data.model.AnnualExpenseEntity
import com.example.data.model.DebtCategory
import com.example.data.model.DebtEntity
import com.example.data.model.DebtWithInstallments
import com.example.data.model.IncomeEntity
import com.example.data.model.InstallmentEditPatch
import com.example.data.model.InstallmentEntity
import com.example.data.model.PersonalLedgerEntity
import com.example.data.model.PlanType
import com.example.data.model.SavingsAssetEntity
import com.example.data.model.SavingsGoalEntity
import com.example.data.model.StockPortfolioEntity
import com.example.data.model.StockQuoteCacheEntity
import com.example.data.model.StockTransactionEntity
import com.example.data.model.VaultItemEntity
import kotlinx.coroutines.flow.Flow
import kotlin.math.abs
import kotlin.math.roundToLong

data class DaoArchiveTransition(
    val transitionCode: Int = CODE_NONE,
    val debtTitle: String = "",
) {
    companion object {
        const val CODE_NONE = 0
        const val CODE_AUTO_ARCHIVED = 1
        const val CODE_AUTO_RESTORED = 2
    }
}

private fun daoRoundTwoDecimals(value: Double): Double = (value * 100.0).roundToLong() / 100.0

@Dao
interface VadePlanDao {
    @Transaction
    @Query("SELECT * FROM debts ORDER BY createdAtMillis DESC")
    fun observeDebtsWithInstallments(): Flow<List<DebtWithInstallments>>

    @Transaction
    @Query("SELECT * FROM debts WHERE id = :debtId")
    fun observeDebtWithInstallments(debtId: Long): Flow<DebtWithInstallments?>

    @Transaction
    @Query("SELECT * FROM debts")
    suspend fun getAllDebtsWithInstallmentsOnce(): List<DebtWithInstallments>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDebt(debt: DebtEntity): Long

    @Update
    suspend fun updateDebt(debt: DebtEntity)

    @Query(
        "UPDATE debts SET renewalPolicyType = :renewalPolicyType, renewalDateEpochDay = :renewalDateEpochDay, renewalWarningDaysBefore = :renewalWarningDaysBefore WHERE id = :debtId"
    )
    suspend fun updateDebtRenewal(
        debtId: Long,
        renewalPolicyType: String,
        renewalDateEpochDay: Long?,
        renewalWarningDaysBefore: Int,
    )

    @Query(
        "UPDATE debts SET principalAmount = :principalAmount, monthlyInterestRate = :monthlyInterestRate, includeKkdfBsmv = :includeKkdfBsmv, originalTermMonths = :originalTermMonths, priorPaidInstallments = :priorPaidInstallments WHERE id = :debtId"
    )
    suspend fun updateDebtInterest(
        debtId: Long,
        principalAmount: Double,
        monthlyInterestRate: Double,
        includeKkdfBsmv: Boolean,
        originalTermMonths: Int,
        priorPaidInstallments: Int,
    )

    @Transaction
    @Query("SELECT * FROM debts WHERE id = :debtId LIMIT 1")
    suspend fun getDebtWithInstallmentsByIdOnce(debtId: Long): DebtWithInstallments?

    @Query(
        """
        UPDATE debts
        SET isArchived = :isArchived,
            archivedAtEpochDay = :archivedAtEpochDay,
            archivedUsdRate = :archivedUsdRate,
            archivedEurRate = :archivedEurRate,
            archivedGoldGramRate = :archivedGoldGramRate,
            archivedGoldQuarterRate = :archivedGoldQuarterRate
        WHERE id = :debtId
        """
    )
    suspend fun updateDebtArchiveState(
        debtId: Long,
        isArchived: Boolean,
        archivedAtEpochDay: Long?,
        archivedUsdRate: Double?,
        archivedEurRate: Double?,
        archivedGoldGramRate: Double?,
        archivedGoldQuarterRate: Double?,
    )

    @Query("DELETE FROM debts WHERE id = :debtId")
    suspend fun deleteDebtById(debtId: Long)

    @Query("DELETE FROM debts")
    suspend fun deleteAllDebts()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInstallments(installments: List<InstallmentEntity>)

    @Update
    suspend fun updateInstallment(installment: InstallmentEntity)

    @Query("SELECT * FROM installments WHERE id = :installmentId LIMIT 1")
    suspend fun getInstallmentByIdOnce(installmentId: Long): InstallmentEntity?

    @Query("UPDATE installments SET isPaid = :isPaid, paidAtMillis = :paidAtMillis WHERE id = :installmentId")
    suspend fun setInstallmentPaid(
        installmentId: Long,
        isPaid: Boolean,
        paidAtMillis: Long?,
    )

    @Query("UPDATE installments SET dueDateEpochDay = :dueDateEpochDay WHERE id = :installmentId")
    suspend fun updateInstallmentDueDate(
        installmentId: Long,
        dueDateEpochDay: Long,
    )

    @Query("SELECT * FROM installments WHERE debtId = :debtId")
    suspend fun getInstallmentsForDebtOnce(debtId: Long): List<InstallmentEntity>

    @Query("UPDATE debts SET totalAmount = :totalAmount WHERE id = :debtId")
    suspend fun updateDebtTotalAmount(
        debtId: Long,
        totalAmount: Double,
    )

    @Query(
        "UPDATE debts SET totalAmount = :totalAmount, firstDueDateEpochDay = :firstDueDateEpochDay, maturityDateEpochDay = :maturityDateEpochDay WHERE id = :debtId"
    )
    suspend fun updateDebtSummaryDatesAndTotal(
        debtId: Long,
        totalAmount: Double,
        firstDueDateEpochDay: Long,
        maturityDateEpochDay: Long,
    )

    @Query("UPDATE installments SET amount = :amount, dueDateEpochDay = :dueDateEpochDay, isAmountPending = :isAmountPending WHERE id = :installmentId")
    suspend fun updateInstallmentAmountAndDate(
        installmentId: Long,
        amount: Double,
        dueDateEpochDay: Long,
        isAmountPending: Boolean = false,
    )

    @Query("DELETE FROM installments WHERE id = :installmentId")
    suspend fun deleteInstallmentById(installmentId: Long)

    @Query("DELETE FROM installments WHERE debtId = :debtId AND isPaid = 0")
    suspend fun deleteUnpaidInstallmentsForDebt(debtId: Long)

    @Query("DELETE FROM installments WHERE debtId = :debtId")
    suspend fun deleteAllInstallmentsForDebt(debtId: Long)

    @Transaction
    suspend fun insertDebtWithInstallments(
        debt: DebtEntity,
        buildInstallments: (Long) -> List<InstallmentEntity>,
    ): Long {
        val id = insertDebt(debt)
        insertInstallments(buildInstallments(id))
        return id
    }

    @Transaction
    suspend fun updateDebtAndRestructureInstallments(
        updatedDebt: DebtEntity,
        updatedPaidInstallments: List<InstallmentEntity>,
        newUnpaidInstallments: List<InstallmentEntity>,
        replaceAll: Boolean,
    ) {
        updateDebt(updatedDebt)
        if (replaceAll) {
            deleteAllInstallmentsForDebt(updatedDebt.id)
            if (newUnpaidInstallments.isNotEmpty()) {
                insertInstallments(newUnpaidInstallments)
            }
        } else {
            updatedPaidInstallments.forEach { updateInstallment(it) }
            deleteUnpaidInstallmentsForDebt(updatedDebt.id)
            if (newUnpaidInstallments.isNotEmpty()) {
                insertInstallments(newUnpaidInstallments)
            }
        }
    }

    @Transaction
    suspend fun addNextRecurringCycleTransaction(debtId: Long): Boolean {
        val dwi = getDebtWithInstallmentsByIdOnce(debtId) ?: return false
        val debt = dwi.debt
        if (debt.planType != PlanType.MONTHLY_RECURRING) return false
        val sorted = dwi.sortedInstallments
        val latest = sorted.lastOrNull()
        val anchorDay = DateUtils.toDateParts(debt.firstDueDateEpochDay).day
        val nextDue = if (latest != null) {
            DateUtils.addMonthsAnchored(anchorDay, latest.dueDateEpochDay, 1)
        } else {
            DateUtils.addMonthsAnchored(anchorDay, debt.firstDueDateEpochDay, 1)
        }
        val isCard = debt.category == DebtCategory.CREDIT_CARD
        val nextAmount = when {
            isCard -> 0.0
            latest != null && latest.amount > 0.0 -> latest.amount
            else -> debt.principalAmount.coerceAtLeast(0.0)
        }
        val nextNumber = (sorted.maxOfOrNull { it.installmentNumber } ?: 0) + 1
        insertInstallments(
            listOf(
                InstallmentEntity(
                    debtId = debt.id,
                    installmentNumber = nextNumber,
                    totalInstallments = nextNumber,
                    amount = daoRoundTwoDecimals(nextAmount),
                    dueDateEpochDay = nextDue,
                    isPaid = false,
                    paidAtMillis = null,
                    isAmountPending = isCard,
                )
            )
        )
        val refreshed = getInstallmentsForDebtOnce(debt.id)
        updateDebt(
            debt.copy(
                installmentCount = refreshed.size,
                firstDueDateEpochDay = refreshed.minOfOrNull { it.dueDateEpochDay } ?: debt.firstDueDateEpochDay,
                maturityDateEpochDay = refreshed.maxOfOrNull { it.dueDateEpochDay } ?: nextDue,
                totalAmount = daoRoundTwoDecimals(refreshed.sumOf { it.amount }),
            )
        )
        return true
    }

    @Transaction
    suspend fun toggleInstallmentPaidTransaction(
        installmentId: Long,
        markPaid: Boolean,
        paidAtMillis: Long?,
        todayEpochDay: Long,
        usdRate: Double?,
        eurRate: Double?,
        goldGramRate: Double?,
        goldQuarterRate: Double?,
    ): DaoArchiveTransition {
        val existing = getInstallmentByIdOnce(installmentId)
        setInstallmentPaid(
            installmentId = installmentId,
            isPaid = markPaid,
            paidAtMillis = if (markPaid) paidAtMillis else null,
        )
        if (existing == null) return DaoArchiveTransition()

        val dwiBefore = getDebtWithInstallmentsByIdOnce(existing.debtId) ?: return DaoArchiveTransition()
        val debt = dwiBefore.debt
        val isAutoRollType = debt.planType == PlanType.MONTHLY_RECURRING &&
            (debt.category == DebtCategory.CREDIT_CARD || debt.category == DebtCategory.SUBSCRIPTION_BILL)

        if (markPaid) {
            if (isAutoRollType && dwiBefore.installments.none { !it.isPaid }) {
                addNextRecurringCycleTransaction(existing.debtId)
            }
        } else if (isAutoRollType) {
            val sorted = dwiBefore.sortedInstallments
            val unpaidList = sorted.filter { !it.isPaid }
            if (unpaidList.size >= 2) {
                val latest = sorted.lastOrNull()
                if (latest != null &&
                    latest.id != existing.id &&
                    !latest.isPaid &&
                    latest.paidAtMillis == null &&
                    latest.dueDateEpochDay > existing.dueDateEpochDay &&
                    (latest.isAmountPending ||
                        (debt.category == DebtCategory.SUBSCRIPTION_BILL &&
                            abs(latest.amount - existing.amount) < 0.01))
                ) {
                    deleteInstallmentById(latest.id)
                    val refreshed = getInstallmentsForDebtOnce(debt.id)
                    if (refreshed.isNotEmpty()) {
                        updateDebt(
                            debt.copy(
                                installmentCount = refreshed.size,
                                firstDueDateEpochDay = refreshed.minOf { it.dueDateEpochDay },
                                maturityDateEpochDay = refreshed.maxOf { it.dueDateEpochDay },
                                totalAmount = daoRoundTwoDecimals(refreshed.sumOf { it.amount }),
                            )
                        )
                    }
                }
            }
        }

        val dwiAfter = getDebtWithInstallmentsByIdOnce(existing.debtId) ?: return DaoArchiveTransition()
        val afterDebt = dwiAfter.debt
        if (afterDebt.isOpenEndedRecurring) return DaoArchiveTransition()

        val allPaid = dwiAfter.installments.isNotEmpty() && dwiAfter.installments.all { it.isPaid }
        return if (markPaid && allPaid && !afterDebt.isArchived) {
            updateDebtArchiveState(
                debtId = afterDebt.id,
                isArchived = true,
                archivedAtEpochDay = todayEpochDay,
                archivedUsdRate = usdRate ?: afterDebt.archivedUsdRate,
                archivedEurRate = eurRate ?: afterDebt.archivedEurRate,
                archivedGoldGramRate = goldGramRate ?: afterDebt.archivedGoldGramRate,
                archivedGoldQuarterRate = goldQuarterRate ?: afterDebt.archivedGoldQuarterRate,
            )
            DaoArchiveTransition(DaoArchiveTransition.CODE_AUTO_ARCHIVED, afterDebt.title)
        } else if (!markPaid && afterDebt.isArchived) {
            updateDebtArchiveState(
                debtId = afterDebt.id,
                isArchived = false,
                archivedAtEpochDay = afterDebt.archivedAtEpochDay,
                archivedUsdRate = afterDebt.archivedUsdRate,
                archivedEurRate = afterDebt.archivedEurRate,
                archivedGoldGramRate = afterDebt.archivedGoldGramRate,
                archivedGoldQuarterRate = afterDebt.archivedGoldQuarterRate,
            )
            DaoArchiveTransition(DaoArchiveTransition.CODE_AUTO_RESTORED, afterDebt.title)
        } else {
            DaoArchiveTransition()
        }
    }

    @Transaction
    suspend fun updateInstallmentTransaction(
        installmentId: Long,
        newAmount: Double,
        newDueDateEpochDay: Long,
        markPaid: Boolean,
        paidAtMillis: Long?,
        todayEpochDay: Long,
        usdRate: Double?,
        eurRate: Double?,
        goldGramRate: Double?,
        goldQuarterRate: Double?,
    ): DaoArchiveTransition {
        val existing = getInstallmentByIdOnce(installmentId)
        updateInstallmentAmountAndDate(
            installmentId = installmentId,
            amount = daoRoundTwoDecimals(newAmount.coerceAtLeast(0.0)),
            dueDateEpochDay = newDueDateEpochDay,
            isAmountPending = false,
        )
        if (markPaid) {
            setInstallmentPaid(
                installmentId = installmentId,
                isPaid = true,
                paidAtMillis = paidAtMillis,
            )
        }
        if (existing == null) return DaoArchiveTransition()

        if (markPaid) {
            val dwiBefore = getDebtWithInstallmentsByIdOnce(existing.debtId)
            if (dwiBefore != null) {
                val debt = dwiBefore.debt
                val shouldAutoRoll = debt.planType == PlanType.MONTHLY_RECURRING &&
                    (debt.category == DebtCategory.CREDIT_CARD || debt.category == DebtCategory.SUBSCRIPTION_BILL)
                if (shouldAutoRoll && dwiBefore.installments.none { !it.isPaid }) {
                    addNextRecurringCycleTransaction(existing.debtId)
                }
            }
        }

        val allForDebt = getInstallmentsForDebtOnce(existing.debtId)
        if (allForDebt.isNotEmpty()) {
            updateDebtSummaryDatesAndTotal(
                debtId = existing.debtId,
                totalAmount = daoRoundTwoDecimals(allForDebt.sumOf { it.amount }),
                firstDueDateEpochDay = allForDebt.minOf { it.dueDateEpochDay },
                maturityDateEpochDay = allForDebt.maxOf { it.dueDateEpochDay },
            )
        }

        if (!markPaid) return DaoArchiveTransition()
        val dwiAfter = getDebtWithInstallmentsByIdOnce(existing.debtId) ?: return DaoArchiveTransition()
        val afterDebt = dwiAfter.debt
        if (afterDebt.isOpenEndedRecurring) return DaoArchiveTransition()

        val allPaid = dwiAfter.installments.isNotEmpty() && dwiAfter.installments.all { it.isPaid }
        return if (allPaid && !afterDebt.isArchived) {
            updateDebtArchiveState(
                debtId = afterDebt.id,
                isArchived = true,
                archivedAtEpochDay = todayEpochDay,
                archivedUsdRate = usdRate ?: afterDebt.archivedUsdRate,
                archivedEurRate = eurRate ?: afterDebt.archivedEurRate,
                archivedGoldGramRate = goldGramRate ?: afterDebt.archivedGoldGramRate,
                archivedGoldQuarterRate = goldQuarterRate ?: afterDebt.archivedGoldQuarterRate,
            )
            DaoArchiveTransition(DaoArchiveTransition.CODE_AUTO_ARCHIVED, afterDebt.title)
        } else {
            DaoArchiveTransition()
        }
    }

    @Transaction
    suspend fun updateInstallmentsBatchTransaction(
        debtId: Long,
        patches: List<InstallmentEditPatch>,
    ): Boolean {
        if (patches.isEmpty()) return false
        val existingInstallments = getInstallmentsForDebtOnce(debtId)
        if (existingInstallments.isEmpty()) return false
        val validIds = existingInstallments.map { it.id }.toSet()
        var updatedAny = false
        for (patch in patches) {
            if (patch.installmentId in validIds) {
                updateInstallmentAmountAndDate(
                    installmentId = patch.installmentId,
                    amount = MoneyMath.round2Double(MoneyMath.nonNegative(patch.amount)),
                    dueDateEpochDay = patch.dueDateEpochDay,
                    isAmountPending = patch.isAmountPending,
                )
                updatedAny = true
            }
        }
        if (!updatedAny) return false
        val allForDebt = getInstallmentsForDebtOnce(debtId)
        if (allForDebt.isNotEmpty()) {
            val totalBd = allForDebt.fold(MoneyMath.ZERO) { acc, inst ->
                MoneyMath.add(acc, MoneyMath.bd(inst.amount))
            }
            updateDebtSummaryDatesAndTotal(
                debtId = debtId,
                totalAmount = MoneyMath.round2Double(totalBd),
                firstDueDateEpochDay = allForDebt.minOf { it.dueDateEpochDay },
                maturityDateEpochDay = allForDebt.maxOf { it.dueDateEpochDay },
            )
        }
        return true
    }

    @Query("SELECT * FROM incomes ORDER BY isActive DESC, createdAtMillis DESC")
    fun observeAllIncomes(): Flow<List<IncomeEntity>>

    @Query("SELECT * FROM incomes ORDER BY createdAtMillis DESC")
    suspend fun getAllIncomesOnce(): List<IncomeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIncome(income: IncomeEntity): Long

    @Update
    suspend fun updateIncome(income: IncomeEntity)

    @Query("DELETE FROM incomes WHERE id = :incomeId")
    suspend fun deleteIncomeById(incomeId: Long)

    @Query("DELETE FROM incomes")
    suspend fun deleteAllIncomes()

    @Query("UPDATE incomes SET isActive = :isActive WHERE id = :incomeId")
    suspend fun setIncomeActive(incomeId: Long, isActive: Boolean)

    @Query("SELECT * FROM savings_goals ORDER BY createdAtMillis DESC")
    fun observeAllSavingsGoals(): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_goals ORDER BY createdAtMillis DESC")
    suspend fun getAllSavingsGoalsOnce(): List<SavingsGoalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavingsGoal(goal: SavingsGoalEntity): Long

    @Update
    suspend fun updateSavingsGoal(goal: SavingsGoalEntity)

    @Query("UPDATE savings_goals SET currentAmount = :newAmount WHERE id = :goalId")
    suspend fun updateSavingsGoalAmount(goalId: Long, newAmount: Double)

    @Query("UPDATE savings_goals SET currentAmount = MAX(0.0, currentAmount + :delta) WHERE id = :goalId")
    suspend fun incrementGoalAmount(goalId: Long, delta: Double)

    @Query("DELETE FROM savings_goals WHERE id = :goalId")
    suspend fun deleteSavingsGoalById(goalId: Long)

    @Query("DELETE FROM savings_goals")
    suspend fun deleteAllSavingsGoals()

    // Personal Ledger (IOU / Receivables & Payables)
    @Query("SELECT * FROM personal_ledger ORDER BY isSettled ASC, createdAtMillis DESC")
    fun observePersonalLedger(): Flow<List<PersonalLedgerEntity>>

    @Query("SELECT * FROM personal_ledger ORDER BY createdAtMillis DESC")
    suspend fun getAllPersonalLedgerOnce(): List<PersonalLedgerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPersonalLedger(entry: PersonalLedgerEntity): Long

    @Update
    suspend fun updatePersonalLedger(entry: PersonalLedgerEntity)

    @Query("UPDATE personal_ledger SET isSettled = :settled WHERE id = :entryId")
    suspend fun setPersonalLedgerSettled(entryId: Long, settled: Boolean)

    @Query("DELETE FROM personal_ledger WHERE id = :entryId")
    suspend fun deletePersonalLedgerById(entryId: Long)

    @Query("DELETE FROM personal_ledger")
    suspend fun deleteAllPersonalLedger()

    // Annual / Periodic Sinking Fund Expenses
    @Query("SELECT * FROM annual_expenses ORDER BY nextDueDateEpochDay ASC")
    fun observeAnnualExpenses(): Flow<List<AnnualExpenseEntity>>

    @Query("SELECT * FROM annual_expenses ORDER BY nextDueDateEpochDay ASC")
    suspend fun getAllAnnualExpensesOnce(): List<AnnualExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnnualExpense(expense: AnnualExpenseEntity): Long

    @Update
    suspend fun updateAnnualExpense(expense: AnnualExpenseEntity)

    @Query("UPDATE annual_expenses SET nextDueDateEpochDay = :nextDueDateEpochDay WHERE id = :expenseId")
    suspend fun updateAnnualExpenseDueDate(expenseId: Long, nextDueDateEpochDay: Long)

    @Query("DELETE FROM annual_expenses WHERE id = :expenseId")
    suspend fun deleteAnnualExpenseById(expenseId: Long)

    @Query("DELETE FROM annual_expenses")
    suspend fun deleteAllAnnualExpenses()

    // AI Financial Analysis History
    @Query("SELECT * FROM ai_analysis_history ORDER BY createdAtMillis DESC")
    fun observeAiAnalysisHistory(): Flow<List<AiAnalysisHistoryEntity>>

    @Query("SELECT * FROM ai_analysis_history ORDER BY createdAtMillis DESC LIMIT :limit")
    suspend fun getRecentAiAnalysesOnce(limit: Int): List<AiAnalysisHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAiAnalysisHistory(entry: AiAnalysisHistoryEntity): Long

    @Query("DELETE FROM ai_analysis_history WHERE id = :entryId")
    suspend fun deleteAiAnalysisHistoryById(entryId: Long)

    @Query("DELETE FROM ai_analysis_history")
    suspend fun deleteAllAiAnalysisHistory()

    // Savings Assets (Gold, Silver, Platinum, Jewelry, FX & Cash)
    @Query("SELECT * FROM savings_assets ORDER BY createdAtMillis DESC")
    fun observeAllSavingsAssets(): Flow<List<SavingsAssetEntity>>

    @Query("SELECT * FROM savings_assets ORDER BY createdAtMillis DESC")
    suspend fun getAllSavingsAssetsOnce(): List<SavingsAssetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavingsAsset(asset: SavingsAssetEntity): Long

    @Update
    suspend fun updateSavingsAsset(asset: SavingsAssetEntity)

    @Query("DELETE FROM savings_assets WHERE id = :assetId")
    suspend fun deleteSavingsAssetById(assetId: Long)

    @Query("DELETE FROM savings_assets")
    suspend fun deleteAllSavingsAssets()

    // Encrypted Financial Info & IBAN Vault
    @Query("SELECT * FROM vault_items ORDER BY isFavorite DESC, updatedAtMillis DESC")
    fun observeVaultItems(): Flow<List<VaultItemEntity>>

    @Query("SELECT * FROM vault_items WHERE linkedDebtId = :debtId ORDER BY isFavorite DESC, updatedAtMillis DESC")
    fun observeVaultItemsForDebt(debtId: Long): Flow<List<VaultItemEntity>>

    @Query("SELECT * FROM vault_items WHERE linkedAnnualExpenseId = :annualExpenseId ORDER BY isFavorite DESC, updatedAtMillis DESC")
    fun observeVaultItemsForAnnualExpense(annualExpenseId: Long): Flow<List<VaultItemEntity>>

    @Query("SELECT * FROM vault_items ORDER BY createdAtMillis ASC")
    suspend fun getAllVaultItemsOnce(): List<VaultItemEntity>

    @Query("SELECT * FROM vault_items WHERE id = :vaultItemId LIMIT 1")
    suspend fun getVaultItemByIdOnce(vaultItemId: Long): VaultItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVaultItem(item: VaultItemEntity): Long

    @Update
    suspend fun updateVaultItem(item: VaultItemEntity)

    @Query("UPDATE vault_items SET isFavorite = :isFavorite, updatedAtMillis = :updatedAtMillis WHERE id = :vaultItemId")
    suspend fun setVaultItemFavorite(vaultItemId: Long, isFavorite: Boolean, updatedAtMillis: Long)

    @Query("DELETE FROM vault_items WHERE id = :vaultItemId")
    suspend fun deleteVaultItemById(vaultItemId: Long)

    @Query("DELETE FROM vault_items")
    suspend fun deleteAllVaultItems()

    // Stock Portfolios
    @Query("SELECT * FROM stock_portfolios ORDER BY sortOrder ASC, createdAtMillis ASC")
    fun observeStockPortfolios(): Flow<List<StockPortfolioEntity>>

    @Query("SELECT * FROM stock_portfolios ORDER BY sortOrder ASC, createdAtMillis ASC")
    suspend fun getAllStockPortfoliosOnce(): List<StockPortfolioEntity>

    @Query("SELECT * FROM stock_portfolios WHERE id = :portfolioId LIMIT 1")
    suspend fun getStockPortfolioByIdOnce(portfolioId: Long): StockPortfolioEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockPortfolio(portfolio: StockPortfolioEntity): Long

    @Update
    suspend fun updateStockPortfolio(portfolio: StockPortfolioEntity)

    @Query("DELETE FROM stock_portfolios WHERE id = :portfolioId")
    suspend fun deleteStockPortfolioById(portfolioId: Long)

    @Query("DELETE FROM stock_portfolios")
    suspend fun deleteAllStockPortfolios()

    // Stock Transactions
    @Query("SELECT * FROM stock_transactions ORDER BY transactionDateEpochDay ASC, createdAtMillis ASC, id ASC")
    fun observeAllStockTransactions(): Flow<List<StockTransactionEntity>>

    @Query("SELECT * FROM stock_transactions WHERE portfolioId = :portfolioId ORDER BY transactionDateEpochDay ASC, createdAtMillis ASC, id ASC")
    fun observeStockTransactionsForPortfolio(portfolioId: Long): Flow<List<StockTransactionEntity>>

    @Query("SELECT * FROM stock_transactions ORDER BY transactionDateEpochDay ASC, createdAtMillis ASC, id ASC")
    suspend fun getAllStockTransactionsOnce(): List<StockTransactionEntity>

    @Query("SELECT * FROM stock_transactions WHERE id = :transactionId LIMIT 1")
    suspend fun getStockTransactionByIdOnce(transactionId: Long): StockTransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockTransaction(transaction: StockTransactionEntity): Long

    @Update
    suspend fun updateStockTransaction(transaction: StockTransactionEntity)

    @Query("DELETE FROM stock_transactions WHERE id = :transactionId")
    suspend fun deleteStockTransactionById(transactionId: Long)

    @Query("DELETE FROM stock_transactions WHERE portfolioId = :portfolioId AND symbol = :symbol")
    suspend fun deleteStockTransactionsForSymbolInPortfolio(portfolioId: Long, symbol: String)

    @Query("DELETE FROM stock_transactions")
    suspend fun deleteAllStockTransactions()

    // Stock Quote Cache
    @Query("SELECT * FROM stock_quote_cache ORDER BY symbol ASC")
    fun observeStockQuoteCache(): Flow<List<StockQuoteCacheEntity>>

    @Query("SELECT * FROM stock_quote_cache")
    suspend fun getAllStockQuotesOnce(): List<StockQuoteCacheEntity>

    @Query("SELECT * FROM stock_quote_cache WHERE symbol = :symbol LIMIT 1")
    suspend fun getStockQuoteBySymbolOnce(symbol: String): StockQuoteCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStockQuote(quote: StockQuoteCacheEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStockQuotes(quotes: List<StockQuoteCacheEntity>)

    @Query("DELETE FROM stock_quote_cache")
    suspend fun deleteAllStockQuotes()

    @Transaction
    suspend fun replaceAllData(
        debtsWithInstallments: List<Pair<DebtEntity, List<InstallmentEntity>>>,
        incomes: List<IncomeEntity>,
        goals: List<SavingsGoalEntity>,
        ledgerEntries: List<PersonalLedgerEntity>,
        annualExpenses: List<AnnualExpenseEntity>,
        savingsAssets: List<SavingsAssetEntity> = emptyList(),
        vaultItemsWithIndices: List<Triple<VaultItemEntity, Int?, Int?>> = emptyList(),
        stockPortfolios: List<StockPortfolioEntity> = emptyList(),
        stockTransactionsWithPortfolioIndex: List<Pair<StockTransactionEntity, Int>> = emptyList(),
        replaceVaultItems: Boolean = true,
    ) {
        if (replaceVaultItems) {
            deleteAllVaultItems()
        }
        deleteAllStockTransactions()
        deleteAllStockPortfolios()
        deleteAllStockQuotes()
        deleteAllDebts()
        deleteAllIncomes()
        deleteAllSavingsGoals()
        deleteAllPersonalLedger()
        deleteAllAnnualExpenses()
        deleteAllSavingsAssets()
        deleteAllAiAnalysisHistory()

        val insertedDebtIds = ArrayList<Long>(debtsWithInstallments.size)
        debtsWithInstallments.forEach { (debt, installments) ->
            val newDebtId = insertDebt(debt.copy(id = 0L))
            insertedDebtIds.add(newDebtId)
            insertInstallments(installments.map { it.copy(id = 0L, debtId = newDebtId) })
        }
        incomes.forEach { insertIncome(it.copy(id = 0L)) }
        goals.forEach { insertSavingsGoal(it.copy(id = 0L)) }
        ledgerEntries.forEach { insertPersonalLedger(it.copy(id = 0L)) }

        val insertedAnnualIds = ArrayList<Long>(annualExpenses.size)
        annualExpenses.forEach {
            insertedAnnualIds.add(insertAnnualExpense(it.copy(id = 0L)))
        }
        savingsAssets.forEach { insertSavingsAsset(it.copy(id = 0L)) }

        if (replaceVaultItems) {
            vaultItemsWithIndices.forEach { (entity, debtIdx, annualIdx) ->
                val remappedDebtId = debtIdx?.let { insertedDebtIds.getOrNull(it) }
                val remappedAnnualId = annualIdx?.let { insertedAnnualIds.getOrNull(it) }
                insertVaultItem(
                    entity.copy(
                        id = 0L,
                        linkedDebtId = remappedDebtId,
                        linkedAnnualExpenseId = remappedAnnualId,
                    ),
                )
            }
        }

        val insertedPortfolioIds = ArrayList<Long>(stockPortfolios.size)
        stockPortfolios.forEach { portfolio ->
            insertedPortfolioIds.add(insertStockPortfolio(portfolio.copy(id = 0L)))
        }
        stockTransactionsWithPortfolioIndex.forEach { (tx, portfolioIdx) ->
            val targetPortfolioId = insertedPortfolioIds.getOrNull(portfolioIdx) ?: return@forEach
            insertStockTransaction(tx.copy(id = 0L, portfolioId = targetPortfolioId))
        }
    }

    @Transaction
    suspend fun wipeAllTables() {
        deleteAllVaultItems()
        deleteAllStockTransactions()
        deleteAllStockPortfolios()
        deleteAllStockQuotes()
        deleteAllDebts()
        deleteAllIncomes()
        deleteAllSavingsGoals()
        deleteAllPersonalLedger()
        deleteAllAnnualExpenses()
        deleteAllSavingsAssets()
        deleteAllAiAnalysisHistory()
    }
}
