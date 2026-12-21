package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

enum class SavingsAssetGroup(
    val titleTr: String,
    val shortTitleTr: String,
) {
    GOLD(titleTr = "Altın", shortTitleTr = "Altın"),
    JEWELRY(titleTr = "Mücevher", shortTitleTr = "Mücevher"),
    METALS(titleTr = "Gümüş & Maden", shortTitleTr = "Maden"),
    FX_CASH(titleTr = "Döviz & Nakit", shortTitleTr = "Döviz/TL"),
}

enum class SavingsAssetType(
    val titleTr: String,
    val shortTitleTr: String,
    val unitLabelTr: String,
    val group: SavingsAssetGroup,
    val goldGramMultiplier: Double? = null,
    val isSpotDerived: Boolean = true,
) {
    GOLD_24K(
        titleTr = "24 Ayar Has Altın",
        shortTitleTr = "24K Altın",
        unitLabelTr = "gr",
        group = SavingsAssetGroup.GOLD,
        goldGramMultiplier = 1.0,
        isSpotDerived = true,
    ),
    GOLD_22K(
        titleTr = "22 Ayar Altın (Bilezik)",
        shortTitleTr = "22K Altın",
        unitLabelTr = "gr",
        group = SavingsAssetGroup.GOLD,
        goldGramMultiplier = 0.916,
        isSpotDerived = true,
    ),
    GOLD_QUARTER(
        titleTr = "Çeyrek Altın",
        shortTitleTr = "Çeyrek",
        unitLabelTr = "adet",
        group = SavingsAssetGroup.GOLD,
        goldGramMultiplier = LedgerCurrency.QUARTER_GOLD_GRAMS,
        isSpotDerived = true,
    ),
    GOLD_HALF(
        titleTr = "Yarım Altın",
        shortTitleTr = "Yarım",
        unitLabelTr = "adet",
        group = SavingsAssetGroup.GOLD,
        goldGramMultiplier = 3.210,
        isSpotDerived = true,
    ),
    GOLD_FULL(
        titleTr = "Tam Altın",
        shortTitleTr = "Tam",
        unitLabelTr = "adet",
        group = SavingsAssetGroup.GOLD,
        goldGramMultiplier = 6.420,
        isSpotDerived = true,
    ),
    GOLD_REPUBLIC(
        titleTr = "Cumhuriyet / Ata Altın",
        shortTitleTr = "Cumhuriyet",
        unitLabelTr = "adet",
        group = SavingsAssetGroup.GOLD,
        goldGramMultiplier = 6.615,
        isSpotDerived = true,
    ),
    GOLD_18K(
        titleTr = "18 Ayar Altın / Takı",
        shortTitleTr = "18K Takı",
        unitLabelTr = "gr",
        group = SavingsAssetGroup.JEWELRY,
        goldGramMultiplier = 0.750,
        isSpotDerived = true,
    ),
    GOLD_14K(
        titleTr = "14 Ayar Altın / Takı",
        shortTitleTr = "14K Takı",
        unitLabelTr = "gr",
        group = SavingsAssetGroup.JEWELRY,
        goldGramMultiplier = 0.585,
        isSpotDerived = true,
    ),
    JEWELRY_CUSTOM(
        titleTr = "Mücevher / Pırlanta (Özel)",
        shortTitleTr = "Mücevher",
        unitLabelTr = "adet",
        group = SavingsAssetGroup.JEWELRY,
        goldGramMultiplier = null,
        isSpotDerived = false,
    ),
    SILVER_GRAM(
        titleTr = "Gümüş (Gram)",
        shortTitleTr = "Gümüş",
        unitLabelTr = "gr",
        group = SavingsAssetGroup.METALS,
        goldGramMultiplier = null,
        isSpotDerived = true,
    ),
    PLATINUM_GRAM(
        titleTr = "Platin (Gram)",
        shortTitleTr = "Platin",
        unitLabelTr = "gr",
        group = SavingsAssetGroup.METALS,
        goldGramMultiplier = null,
        isSpotDerived = true,
    ),
    USD(
        titleTr = "Amerikan Doları (USD)",
        shortTitleTr = "USD",
        unitLabelTr = "$",
        group = SavingsAssetGroup.FX_CASH,
        goldGramMultiplier = null,
        isSpotDerived = false,
    ),
    EUR(
        titleTr = "Euro (EUR)",
        shortTitleTr = "EUR",
        unitLabelTr = "€",
        group = SavingsAssetGroup.FX_CASH,
        goldGramMultiplier = null,
        isSpotDerived = false,
    ),
    TRY_CASH(
        titleTr = "TL Nakit / Mevduat / Fon",
        shortTitleTr = "TL Nakit",
        unitLabelTr = "₺",
        group = SavingsAssetGroup.FX_CASH,
        goldGramMultiplier = null,
        isSpotDerived = false,
    );

    val requiresCustomUnitPrice: Boolean
        get() = this == JEWELRY_CUSTOM

    companion object {
        fun fromNameSafe(name: String): SavingsAssetType =
            entries.firstOrNull { it.name == name } ?: GOLD_24K
    }
}

@Entity(tableName = "savings_assets")
data class SavingsAssetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val assetType: SavingsAssetType = SavingsAssetType.GOLD_24K,
    val quantity: Double,
    val purchaseUnitPriceTry: Double? = null,
    val customUnitPriceTry: Double? = null,
    val locationOrCustody: String = "",
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
)

data class EvaluatedSavingsAsset(
    val asset: SavingsAssetEntity,
    val unitPriceTry: Double?,
    val currentValueTry: Double?,
    val totalCostTry: Double?,
    val profitLossTry: Double?,
    val profitLossPercent: Double?,
    val isCustomPriceOverride: Boolean,
    val isSpotDerivedEstimate: Boolean,
)

object SavingsAssetValuation {
    const val SPOT_SPREAD_DISCLAIMER_TR =
        "Spot piyasa türevi tahmini değerlerdir; anlık kuyumcu alış-satış makasına göre değişebilir."

    fun marketUnitPriceTry(type: SavingsAssetType, fx: ExchangeRateState): Double? {
        val goldGram = fx.goldGramTry?.takeIf { it > 0.0 }
        return when (type) {
            SavingsAssetType.GOLD_24K,
            SavingsAssetType.GOLD_22K,
            SavingsAssetType.GOLD_18K,
            SavingsAssetType.GOLD_14K,
            SavingsAssetType.GOLD_QUARTER,
            SavingsAssetType.GOLD_HALF,
            SavingsAssetType.GOLD_FULL,
            SavingsAssetType.GOLD_REPUBLIC -> {
                val mult = type.goldGramMultiplier ?: return null
                goldGram?.let { it * mult }
            }
            SavingsAssetType.SILVER_GRAM -> fx.silverGramTry?.takeIf { it > 0.0 }
            SavingsAssetType.PLATINUM_GRAM -> fx.platinumGramTry?.takeIf { it > 0.0 }
            SavingsAssetType.USD -> fx.usdToTry?.takeIf { it > 0.0 }
            SavingsAssetType.EUR -> fx.eurToTry?.takeIf { it > 0.0 }
            SavingsAssetType.TRY_CASH -> 1.0
            SavingsAssetType.JEWELRY_CUSTOM -> null
        }
    }

    fun evaluate(asset: SavingsAssetEntity, fx: ExchangeRateState): EvaluatedSavingsAsset {
        val overridePrice = asset.customUnitPriceTry?.takeIf { it > 0.0 }
        val marketPrice = marketUnitPriceTry(asset.assetType, fx)
        val effectiveUnit = overridePrice ?: marketPrice
        val isCustom = overridePrice != null
        val currentValue = effectiveUnit?.let { it * asset.quantity }
        val costUnit = asset.purchaseUnitPriceTry?.takeIf { it > 0.0 }
        val totalCost = costUnit?.let { it * asset.quantity }
        val profitLoss = if (currentValue != null && totalCost != null) {
            currentValue - totalCost
        } else {
            null
        }
        val profitLossPct = if (profitLoss != null && totalCost != null && totalCost > 0.0) {
            (profitLoss / totalCost) * 100.0
        } else {
            null
        }
        return EvaluatedSavingsAsset(
            asset = asset,
            unitPriceTry = effectiveUnit,
            currentValueTry = currentValue,
            totalCostTry = totalCost,
            profitLossTry = profitLoss,
            profitLossPercent = profitLossPct,
            isCustomPriceOverride = isCustom,
            isSpotDerivedEstimate = !isCustom && asset.assetType.isSpotDerived,
        )
    }

    fun formatQuantity(quantity: Double, type: SavingsAssetType): String {
        val symbols = DecimalFormatSymbols(Locale.forLanguageTag("tr-TR")).apply {
            groupingSeparator = '.'
            decimalSeparator = ','
        }
        val isWhole = abs(quantity - quantity.toLong().toDouble()) < 0.0001
        val pattern = if (isWhole) "#,##0" else "#,##0.##"
        val formatted = DecimalFormat(pattern, symbols).format(quantity)
        return when (type) {
            SavingsAssetType.USD -> "$$formatted"
            SavingsAssetType.EUR -> "€$formatted"
            SavingsAssetType.TRY_CASH -> "$formatted ₺"
            else -> "$formatted ${type.unitLabelTr}"
        }
    }
}
