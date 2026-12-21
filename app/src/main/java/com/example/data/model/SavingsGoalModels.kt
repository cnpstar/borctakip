package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class GoalCurrency(
    val code: String,
    val symbol: String,
    val labelTr: String,
) {
    TRY("TRY", "₺", "TL (₺)"),
    USD("USD", "$", "Dolar ($)"),
    EUR("EUR", "€", "Euro (€)");

    companion object {
        fun fromNameSafe(name: String): GoalCurrency =
            entries.firstOrNull { it.name == name } ?: TRY
    }
}

@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val currency: GoalCurrency = GoalCurrency.TRY,
    val targetAmount: Double,
    val currentAmount: Double = 0.0,
    val targetDateEpochDay: Long? = null,
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
) {
    val progressFraction: Float
        get() = if (targetAmount > 0.0) (currentAmount / targetAmount).toFloat().coerceIn(0f, 1f) else 0f

    val remainingAmount: Double
        get() = (targetAmount - currentAmount).coerceAtLeast(0.0)
}

data class SecurityPreferences(
    val biometricLockEnabled: Boolean = false,
    val privacyModeEnabled: Boolean = false,
)
