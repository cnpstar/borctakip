package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class IncomeCategory(
    val titleTr: String,
    val shortTitleTr: String,
    val defaultFrequency: IncomeFrequency,
) {
    SALARY(
        titleTr = "Maaş",
        shortTitleTr = "Maaş",
        defaultFrequency = IncomeFrequency.MONTHLY_RECURRING,
    ),
    RENT(
        titleTr = "Kira Geliri",
        shortTitleTr = "Kira",
        defaultFrequency = IncomeFrequency.MONTHLY_RECURRING,
    ),
    FREELANCE(
        titleTr = "Ek İş / Freelance",
        shortTitleTr = "Ek İş",
        defaultFrequency = IncomeFrequency.ONE_TIME,
    ),
    INVESTMENT(
        titleTr = "Yatırım / Temettü",
        shortTitleTr = "Yatırım",
        defaultFrequency = IncomeFrequency.MONTHLY_RECURRING,
    ),
    BONUS(
        titleTr = "Prim / İkramiye",
        shortTitleTr = "Prim",
        defaultFrequency = IncomeFrequency.ONE_TIME,
    ),
    OTHER(
        titleTr = "Diğer Gelir",
        shortTitleTr = "Diğer",
        defaultFrequency = IncomeFrequency.ONE_TIME,
    );

    companion object {
        fun fromNameSafe(name: String): IncomeCategory =
            entries.firstOrNull { it.name == name } ?: OTHER
    }
}

enum class IncomeFrequency(
    val titleTr: String,
    val subtitleTr: String,
) {
    MONTHLY_RECURRING(
        titleTr = "Aylık Düzenli",
        subtitleTr = "Her ay otomatik olarak bütçeye eklenir",
    ),
    ONE_TIME(
        titleTr = "Tek Seferlik",
        subtitleTr = "Yalnızca seçilen ayın gelirine eklenir",
    );

    companion object {
        fun fromNameSafe(name: String): IncomeFrequency =
            entries.firstOrNull { it.name == name } ?: MONTHLY_RECURRING
    }
}

@Entity(tableName = "incomes")
data class IncomeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val source: String = "",
    val category: IncomeCategory = IncomeCategory.SALARY,
    val frequency: IncomeFrequency = IncomeFrequency.MONTHLY_RECURRING,
    val amount: Double,
    val dateEpochDay: Long,
    val isActive: Boolean = true,
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
)

data class CachedExchangeRates(
    val usdToTry: Double,
    val eurToTry: Double,
    val goldGramTry: Double? = null,
    val silverGramTry: Double? = null,
    val platinumGramTry: Double? = null,
    val rateDateLabel: String,
    val sourceLabel: String,
    val goldSourceLabel: String = "",
)

data class ExchangeRateState(
    val usdToTry: Double? = null,
    val eurToTry: Double? = null,
    val goldGramTry: Double? = null,
    val silverGramTry: Double? = null,
    val platinumGramTry: Double? = null,
    val rateDateLabel: String = "",
    val sourceLabel: String = "",
    val goldSourceLabel: String = "",
    val isLoading: Boolean = false,
    val isFromCache: Boolean = false,
    val errorMessage: String? = null,
) {
    val hasRates: Boolean
        get() = (usdToTry ?: 0.0) > 0.0 && (eurToTry ?: 0.0) > 0.0

    val hasGoldRate: Boolean
        get() = (goldGramTry ?: 0.0) > 0.0

    val hasSilverRate: Boolean
        get() = (silverGramTry ?: 0.0) > 0.0

    val hasPlatinumRate: Boolean
        get() = (platinumGramTry ?: 0.0) > 0.0

    val goldQuarterTry: Double?
        get() = goldGramTry?.takeIf { it > 0.0 }?.let { it * LedgerCurrency.QUARTER_GOLD_GRAMS }

    val gold22KGramTry: Double?
        get() = goldGramTry?.takeIf { it > 0.0 }?.let { it * 0.916 }
}
