package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class StockMarket(val titleTr: String, val badgeTr: String) {
    BIST("Borsa İstanbul", "BIST"),
    US("ABD Borsaları", "ABD"),
    GLOBAL("Yabancı Borsa", "Global");

    val isForeign: Boolean get() = this != BIST

    companion object {
        fun fromNameSafe(name: String): StockMarket =
            entries.firstOrNull { it.name == name } ?: BIST
    }
}

enum class StockCurrency(val code: String, val symbol: String, val labelTr: String) {
    TRY("TRY", "₺", "Türk Lirası"),
    USD("USD", "$", "ABD Doları"),
    EUR("EUR", "€", "Euro");

    companion object {
        fun fromNameSafe(name: String): StockCurrency =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) || it.code.equals(name, ignoreCase = true) }
                ?: TRY
    }
}

enum class StockTransactionType(val titleTr: String, val shortTitleTr: String) {
    BUY("Alış", "Alış"),
    SELL("Satış", "Satış"),
    DIVIDEND("Temettü", "Temettü"),
    SPLIT_BONUS("Bedelsiz / Bölünme", "Bölünme");

    companion object {
        fun fromNameSafe(name: String): StockTransactionType =
            entries.firstOrNull { it.name == name } ?: BUY
    }
}

enum class PortfolioColor(
    val key: String,
    val labelTr: String,
    val lightHex: Long,
    val darkHex: Long,
) {
    TEAL("TEAL", "Petrol", 0xFF0E6B6D, 0xFF66D1D4),
    EMERALD("EMERALD", "Zümrüt", 0xFF158062, 0xFF68DFBA),
    NAVY("NAVY", "Lacivert", 0xFF1E4E8C, 0xFF8CB4FF),
    AMBER("AMBER", "Kehribar", 0xFFB8700E, 0xFFF5BF61),
    BURGUNDY("BURGUNDY", "Bordo", 0xFF882244, 0xFFFF8AA8),
    INDIGO("INDIGO", "İndigo", 0xFF454B9E, 0xFFA4ABFF),
    SLATE("SLATE", "Grafit", 0xFF455A64, 0xFFA5BBC6);

    companion object {
        fun fromKeySafe(key: String): PortfolioColor =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: TEAL
    }
}

@Entity(tableName = "stock_portfolios")
data class StockPortfolioEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val colorKey: String = PortfolioColor.TEAL.key,
    val description: String = "",
    val sortOrder: Int = 0,
    val createdAtMillis: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "stock_transactions",
    foreignKeys = [
        ForeignKey(
            entity = StockPortfolioEntity::class,
            parentColumns = ["id"],
            childColumns = ["portfolioId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["portfolioId"]),
        Index(value = ["portfolioId", "symbol"]),
        Index(value = ["transactionDateEpochDay"]),
    ],
)
data class StockTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val portfolioId: Long,
    /** Canonical market ticker, e.g. "THYAO.IS", "AAPL", "VOO". */
    val symbol: String,
    /** User-facing clean code, e.g. "THYAO", "AAPL". */
    val displayCode: String,
    val companyName: String = "",
    val market: StockMarket = StockMarket.BIST,
    val currency: StockCurrency = StockCurrency.TRY,
    val type: StockTransactionType = StockTransactionType.BUY,
    /** Lot count for BUY/SELL (0 for DIVIDEND/SPLIT_BONUS). */
    val quantity: Double = 0.0,
    /** Unit execution price in transaction currency for BUY/SELL. */
    val unitPrice: Double = 0.0,
    /** Brokerage commission/fee in transaction currency. */
    val commission: Double = 0.0,
    /** Multiplier for SPLIT_BONUS: e.g. 100% bonus => 2.0, 250% bonus => 3.5, 1:10 split => 10.0, 10:1 reverse => 0.1. */
    val splitMultiplier: Double = 1.0,
    /** Optional net total dividend received (if > 0, takes precedence over dividendPerShare * shares). */
    val dividendTotalNet: Double = 0.0,
    /** Optional net dividend per share (multiplied by currentShares on transactionDate when dividendTotalNet == 0). */
    val dividendPerShare: Double = 0.0,
    val transactionDateEpochDay: Long,
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "stock_quote_cache")
data class StockQuoteCacheEntity(
    @PrimaryKey val symbol: String,
    val displayCode: String,
    val companyName: String = "",
    val market: StockMarket = StockMarket.BIST,
    val currency: StockCurrency = StockCurrency.TRY,
    val regularMarketPrice: Double,
    val previousClose: Double = 0.0,
    val changePercent: Double = 0.0,
    val lastUpdatedMillis: Long = System.currentTimeMillis(),
    /** Compact JSON array of [epochDay, splitAdjustedClose] pairs from Yahoo v8 chart. */
    val dailyHistoryJson: String = "",
    /** Compact JSON array of [epochDay, multiplier] split events from Yahoo v8 chart (events=div,split). */
    val splitEventsJson: String = "",
    val isManualOverride: Boolean = false,
)

data class StockSearchResult(
    val symbol: String,
    val displayCode: String,
    val companyName: String,
    val market: StockMarket,
    val currency: StockCurrency,
    val exchangeLabel: String = "",
    val isFromLocalCatalog: Boolean = false,
)

data class StockChartPoint(
    val epochDay: Long,
    val closePrice: Double,
)

data class StockSplitEvent(
    val epochDay: Long,
    val multiplier: Double,
)

data class BackupStockPortfolio(
    val name: String,
    val colorKey: String = PortfolioColor.TEAL.key,
    val description: String = "",
    val sortOrder: Int = 0,
    val createdAtMillis: Long = System.currentTimeMillis(),
)

data class BackupStockTransaction(
    val portfolioIndex: Int,
    val symbol: String,
    val displayCode: String,
    val companyName: String = "",
    val market: StockMarket = StockMarket.BIST,
    val currency: StockCurrency = StockCurrency.TRY,
    val type: StockTransactionType = StockTransactionType.BUY,
    val quantity: Double = 0.0,
    val unitPrice: Double = 0.0,
    val commission: Double = 0.0,
    val splitMultiplier: Double = 1.0,
    val dividendTotalNet: Double = 0.0,
    val dividendPerShare: Double = 0.0,
    val transactionDateEpochDay: Long,
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
)
