package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "ai_analysis_history")
data class AiAnalysisHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val focusKey: String,
    val modelUsed: String,
    val headline: String,
    val riskLevel: String,
    val reportJson: String,
)
