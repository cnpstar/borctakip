package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.AiAnalysisHistoryEntity
import com.example.data.model.AnnualExpenseCategory
import com.example.data.model.AnnualExpenseEntity
import com.example.data.model.AnnualRecurrence
import com.example.data.model.DebtCategory
import com.example.data.model.DebtEntity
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
import com.example.data.model.StockCurrency
import com.example.data.model.StockMarket
import com.example.data.model.StockPortfolioEntity
import com.example.data.model.StockQuoteCacheEntity
import com.example.data.model.StockTransactionEntity
import com.example.data.model.StockTransactionType
import com.example.data.model.VaultCategory
import com.example.data.model.VaultItemEntity

class VadePlanConverters {
    @TypeConverter
    fun fromCategory(value: DebtCategory): String = value.name

    @TypeConverter
    fun toCategory(value: String): DebtCategory = DebtCategory.fromNameSafe(value)

    @TypeConverter
    fun fromPlanType(value: PlanType): String = value.name

    @TypeConverter
    fun toPlanType(value: String): PlanType = PlanType.fromNameSafe(value)

    @TypeConverter
    fun fromIncomeCategory(value: IncomeCategory): String = value.name

    @TypeConverter
    fun toIncomeCategory(value: String): IncomeCategory = IncomeCategory.fromNameSafe(value)

    @TypeConverter
    fun fromIncomeFrequency(value: IncomeFrequency): String = value.name

    @TypeConverter
    fun toIncomeFrequency(value: String): IncomeFrequency = IncomeFrequency.fromNameSafe(value)

    @TypeConverter
    fun fromGoalCurrency(value: GoalCurrency): String = value.name

    @TypeConverter
    fun toGoalCurrency(value: String): GoalCurrency = GoalCurrency.fromNameSafe(value)

    @TypeConverter
    fun fromLedgerDirection(value: LedgerDirection): String = value.name

    @TypeConverter
    fun toLedgerDirection(value: String): LedgerDirection = LedgerDirection.fromNameSafe(value)

    @TypeConverter
    fun fromLedgerCurrency(value: LedgerCurrency): String = value.name

    @TypeConverter
    fun toLedgerCurrency(value: String): LedgerCurrency = LedgerCurrency.fromNameSafe(value)

    @TypeConverter
    fun fromAnnualExpenseCategory(value: AnnualExpenseCategory): String = value.name

    @TypeConverter
    fun toAnnualExpenseCategory(value: String): AnnualExpenseCategory =
        AnnualExpenseCategory.fromNameSafe(value)

    @TypeConverter
    fun fromAnnualRecurrence(value: AnnualRecurrence): String = value.name

    @TypeConverter
    fun toAnnualRecurrence(value: String): AnnualRecurrence =
        AnnualRecurrence.fromNameSafe(value)

    @TypeConverter
    fun fromSavingsAssetType(value: SavingsAssetType): String = value.name

    @TypeConverter
    fun toSavingsAssetType(value: String): SavingsAssetType =
        SavingsAssetType.fromNameSafe(value)

    @TypeConverter
    fun fromVaultCategory(value: VaultCategory): String = value.name

    @TypeConverter
    fun toVaultCategory(value: String): VaultCategory =
        VaultCategory.fromNameSafe(value)

    @TypeConverter
    fun fromStockMarket(value: StockMarket): String = value.name

    @TypeConverter
    fun toStockMarket(value: String): StockMarket =
        StockMarket.fromNameSafe(value)

    @TypeConverter
    fun fromStockCurrency(value: StockCurrency): String = value.name

    @TypeConverter
    fun toStockCurrency(value: String): StockCurrency =
        StockCurrency.fromNameSafe(value)

    @TypeConverter
    fun fromStockTransactionType(value: StockTransactionType): String = value.name

    @TypeConverter
    fun toStockTransactionType(value: String): StockTransactionType =
        StockTransactionType.fromNameSafe(value)
}

@Database(
    entities = [
        DebtEntity::class,
        InstallmentEntity::class,
        IncomeEntity::class,
        SavingsGoalEntity::class,
        PersonalLedgerEntity::class,
        AnnualExpenseEntity::class,
        AiAnalysisHistoryEntity::class,
        SavingsAssetEntity::class,
        VaultItemEntity::class,
        StockPortfolioEntity::class,
        StockTransactionEntity::class,
        StockQuoteCacheEntity::class,
    ],
    version = 12,
    exportSchema = true,
)
@TypeConverters(VadePlanConverters::class)
abstract class VadePlanDatabase : RoomDatabase() {
    abstract fun vadePlanDao(): VadePlanDao

    companion object {
        @Volatile
        private var INSTANCE: VadePlanDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `incomes` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `source` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `frequency` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `dateEpochDay` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `debts` ADD COLUMN `isAutoPay` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `savings_goals` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `currency` TEXT NOT NULL,
                        `targetAmount` REAL NOT NULL,
                        `currentAmount` REAL NOT NULL,
                        `targetDateEpochDay` INTEGER,
                        `notes` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `debts` ADD COLUMN `tags` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `personal_ledger` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `personName` TEXT NOT NULL,
                        `direction` TEXT NOT NULL,
                        `currency` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `dueDateEpochDay` INTEGER,
                        `isSettled` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `annual_expenses` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `recurrence` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `nextDueDateEpochDay` INTEGER NOT NULL,
                        `tags` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `annual_expenses` ADD COLUMN `warningDaysBefore` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `debts` ADD COLUMN `renewalPolicyType` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `debts` ADD COLUMN `renewalDateEpochDay` INTEGER"
                )
                db.execSQL(
                    "ALTER TABLE `debts` ADD COLUMN `renewalWarningDaysBefore` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `debts` ADD COLUMN `principalAmount` REAL NOT NULL DEFAULT 0.0"
                )
                db.execSQL(
                    "ALTER TABLE `debts` ADD COLUMN `monthlyInterestRate` REAL NOT NULL DEFAULT 0.0"
                )
                db.execSQL(
                    "ALTER TABLE `debts` ADD COLUMN `includeKkdfBsmv` INTEGER NOT NULL DEFAULT 1"
                )
                db.execSQL(
                    "ALTER TABLE `debts` ADD COLUMN `originalTermMonths` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `debts` ADD COLUMN `priorPaidInstallments` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `installments` ADD COLUMN `isAmountPending` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_analysis_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `focusKey` TEXT NOT NULL,
                        `modelUsed` TEXT NOT NULL,
                        `headline` TEXT NOT NULL,
                        `riskLevel` TEXT NOT NULL,
                        `reportJson` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `debts` ADD COLUMN `isArchived` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `debts` ADD COLUMN `archivedAtEpochDay` INTEGER")
                db.execSQL("ALTER TABLE `debts` ADD COLUMN `archivedUsdRate` REAL")
                db.execSQL("ALTER TABLE `debts` ADD COLUMN `archivedEurRate` REAL")
                db.execSQL("ALTER TABLE `debts` ADD COLUMN `archivedGoldGramRate` REAL")
                db.execSQL("ALTER TABLE `debts` ADD COLUMN `archivedGoldQuarterRate` REAL")
                db.execSQL(
                    """
                    UPDATE `debts`
                    SET `isArchived` = 1,
                        `archivedAtEpochDay` = `maturityDateEpochDay`
                    WHERE `planType` != 'MONTHLY_RECURRING'
                      AND EXISTS (SELECT 1 FROM `installments` WHERE `installments`.`debtId` = `debts`.`id`)
                      AND NOT EXISTS (SELECT 1 FROM `installments` WHERE `installments`.`debtId` = `debts`.`id` AND `installments`.`isPaid` = 0)
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `savings_assets` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `assetType` TEXT NOT NULL,
                        `quantity` REAL NOT NULL,
                        `purchaseUnitPriceTry` REAL,
                        `customUnitPriceTry` REAL,
                        `locationOrCustody` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `vault_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `institution` TEXT NOT NULL,
                        `encryptedPrimaryValue` TEXT NOT NULL,
                        `encryptedSecondaryValue` TEXT NOT NULL,
                        `maskedPreview` TEXT NOT NULL,
                        `encryptedNotes` TEXT NOT NULL,
                        `linkedDebtId` INTEGER,
                        `linkedAnnualExpenseId` INTEGER,
                        `isFavorite` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        FOREIGN KEY(`linkedDebtId`) REFERENCES `debts`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL,
                        FOREIGN KEY(`linkedAnnualExpenseId`) REFERENCES `annual_expenses`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_vault_items_linkedDebtId` ON `vault_items` (`linkedDebtId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_vault_items_linkedAnnualExpenseId` ON `vault_items` (`linkedAnnualExpenseId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_vault_items_category` ON `vault_items` (`category`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `stock_portfolios` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `colorKey` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `stock_transactions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `portfolioId` INTEGER NOT NULL,
                        `symbol` TEXT NOT NULL,
                        `displayCode` TEXT NOT NULL,
                        `companyName` TEXT NOT NULL,
                        `market` TEXT NOT NULL,
                        `currency` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `quantity` REAL NOT NULL,
                        `unitPrice` REAL NOT NULL,
                        `commission` REAL NOT NULL,
                        `splitMultiplier` REAL NOT NULL,
                        `dividendTotalNet` REAL NOT NULL,
                        `dividendPerShare` REAL NOT NULL,
                        `transactionDateEpochDay` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        FOREIGN KEY(`portfolioId`) REFERENCES `stock_portfolios`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_transactions_portfolioId` ON `stock_transactions` (`portfolioId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_transactions_portfolioId_symbol` ON `stock_transactions` (`portfolioId`, `symbol`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stock_transactions_transactionDateEpochDay` ON `stock_transactions` (`transactionDateEpochDay`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `stock_quote_cache` (
                        `symbol` TEXT NOT NULL,
                        `displayCode` TEXT NOT NULL,
                        `companyName` TEXT NOT NULL,
                        `market` TEXT NOT NULL,
                        `currency` TEXT NOT NULL,
                        `regularMarketPrice` REAL NOT NULL,
                        `previousClose` REAL NOT NULL,
                        `changePercent` REAL NOT NULL,
                        `lastUpdatedMillis` INTEGER NOT NULL,
                        `dailyHistoryJson` TEXT NOT NULL,
                        `splitEventsJson` TEXT NOT NULL,
                        `isManualOverride` INTEGER NOT NULL,
                        PRIMARY KEY(`symbol`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `annual_expenses` ADD COLUMN `installmentCount` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `annual_expenses` ADD COLUMN `companyName` TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): VadePlanDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VadePlanDatabase::class.java,
                    "vadeplan_db",
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                        MIGRATION_10_11,
                        MIGRATION_11_12,
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
