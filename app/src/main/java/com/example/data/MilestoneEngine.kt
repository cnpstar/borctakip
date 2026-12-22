package com.example.data

enum class MilestoneId {
    FIRST_STEP,
    ZERO_OVERDUE,
    STREAK_MASTER,
    DEBT_HUNTER,
    POSITIVE_CASHFLOW,
    INVESTOR_VISION,
    GOLDEN_SHIELD,
    DEBT_FREE_FREEDOM,
}

data class FinancialMilestone(
    val id: MilestoneId,
    val titleTr: String,
    val subtitleTr: String,
    val unlocked: Boolean,
    val progressFraction: Float,
    val progressLabelTr: String,
)

data class MilestonesSummary(
    val items: List<FinancialMilestone>,
    val unlockedCount: Int,
    val totalCount: Int,
    val levelTitleTr: String,
)

object MilestoneEngine {
    private const val STREAK_TARGET = 6

    fun evaluate(
        debtsCount: Int,
        archivedDebtsCount: Int,
        activeNonSubRemainingTry: Double,
        overdueCount: Int,
        onTimeStreak: Int,
        monthIncomeTry: Double,
        monthPlannedDebtTry: Double,
        totalAssetsAndStocksTry: Double,
        biometricLockEnabled: Boolean,
        hasRecentBackup: Boolean,
    ): MilestonesSummary {
        val totalRecords = debtsCount + archivedDebtsCount
        val safeStreak = onTimeStreak.coerceAtLeast(0)

        val firstStepUnlocked = totalRecords >= 1
        val zeroOverdueUnlocked = totalRecords >= 1 && overdueCount == 0
        val streakUnlocked = safeStreak >= STREAK_TARGET
        val debtHunterUnlocked = archivedDebtsCount >= 1
        val positiveCashflowUnlocked = monthIncomeTry > 0.0 && monthIncomeTry > monthPlannedDebtTry
        val investorUnlocked = totalAssetsAndStocksTry > 0.0
        val shieldCount = (if (biometricLockEnabled) 1 else 0) + (if (hasRecentBackup) 1 else 0)
        val goldenShieldUnlocked = biometricLockEnabled && hasRecentBackup
        val debtFreeUnlocked = totalRecords > 0 && activeNonSubRemainingTry <= 0.01

        val cashflowProgress = when {
            positiveCashflowUnlocked -> 1f
            monthIncomeTry <= 0.0 -> 0f
            monthPlannedDebtTry > 0.0 -> (monthIncomeTry / monthPlannedDebtTry).toFloat().coerceIn(0f, 0.99f)
            else -> 0f
        }
        val cashflowLabel = when {
            positiveCashflowUnlocked -> "Artı nakit akışı"
            monthIncomeTry <= 0.0 -> "Gelir ekleyin"
            else -> "Hedefe yaklaşıyor"
        }

        val items = listOf(
            FinancialMilestone(
                id = MilestoneId.FIRST_STEP,
                titleTr = "İlk Adım",
                subtitleTr = "İlk borç veya ödeme planını takip etmeye başla",
                unlocked = firstStepUnlocked,
                progressFraction = if (firstStepUnlocked) 1f else 0f,
                progressLabelTr = if (firstStepUnlocked) "1/1" else "0/1",
            ),
            FinancialMilestone(
                id = MilestoneId.ZERO_OVERDUE,
                titleTr = "Sıfır Gecikme",
                subtitleTr = "Hiç gecikmiş taksit veya ödeme bırakma",
                unlocked = zeroOverdueUnlocked,
                progressFraction = if (zeroOverdueUnlocked) 1f else 0f,
                progressLabelTr = when {
                    zeroOverdueUnlocked -> "Temiz"
                    totalRecords == 0 -> "Kayıt yok"
                    else -> "$overdueCount gecikme"
                },
            ),
            FinancialMilestone(
                id = MilestoneId.STREAK_MASTER,
                titleTr = "Disiplin Ustası",
                subtitleTr = "Üst üste $STREAK_TARGET ödemeyi zamanında tamamla",
                unlocked = streakUnlocked,
                progressFraction = (safeStreak.toFloat() / STREAK_TARGET.toFloat()).coerceIn(0f, 1f),
                progressLabelTr = "${safeStreak.coerceAtMost(STREAK_TARGET)}/$STREAK_TARGET seri",
            ),
            FinancialMilestone(
                id = MilestoneId.DEBT_HUNTER,
                titleTr = "Borç Avcısı",
                subtitleTr = "En az 1 borcu tamamen kapatıp arşive gönder",
                unlocked = debtHunterUnlocked,
                progressFraction = if (debtHunterUnlocked) 1f else 0f,
                progressLabelTr = if (debtHunterUnlocked) "$archivedDebtsCount kapalı" else "0/1",
            ),
            FinancialMilestone(
                id = MilestoneId.POSITIVE_CASHFLOW,
                titleTr = "Artı Bütçe",
                subtitleTr = "Aylık gelirini planlanan borç ödemelerinin üzerinde tut",
                unlocked = positiveCashflowUnlocked,
                progressFraction = cashflowProgress,
                progressLabelTr = cashflowLabel,
            ),
            FinancialMilestone(
                id = MilestoneId.INVESTOR_VISION,
                titleTr = "Yatırımcı Vizyonu",
                subtitleTr = "Birikim, altın veya hisse portföyü oluştur",
                unlocked = investorUnlocked,
                progressFraction = if (investorUnlocked) 1f else 0f,
                progressLabelTr = if (investorUnlocked) "Aktif portföy" else "0 ₺",
            ),
            FinancialMilestone(
                id = MilestoneId.GOLDEN_SHIELD,
                titleTr = "Altın Kalkan",
                subtitleTr = "Biyometrik kilidi aç ve güncel yedek oluştur",
                unlocked = goldenShieldUnlocked,
                progressFraction = shieldCount / 2f,
                progressLabelTr = "$shieldCount/2 güvenlik",
            ),
            FinancialMilestone(
                id = MilestoneId.DEBT_FREE_FREEDOM,
                titleTr = "Özgürlük Zirvesi",
                subtitleTr = "Abonelikler dışındaki tüm aktif borçlarını sıfırla",
                unlocked = debtFreeUnlocked,
                progressFraction = if (debtFreeUnlocked) 1f else 0f,
                progressLabelTr = when {
                    debtFreeUnlocked -> "Borçsuz!"
                    totalRecords == 0 -> "Plan ekleyin"
                    else -> DateUtils.formatCompactCurrency(activeNonSubRemainingTry)
                },
            ),
        )

        val unlockedCount = items.count { it.unlocked }
        val levelTitle = when (unlockedCount) {
            0, 1 -> "Başlangıç"
            2, 3 -> "Planlı Yönetici"
            4, 5 -> "Finansal Stratejist"
            6, 7 -> "Varlık Ustası"
            else -> "Özgürlük Lideri"
        }

        return MilestonesSummary(
            items = items,
            unlockedCount = unlockedCount,
            totalCount = items.size,
            levelTitleTr = levelTitle,
        )
    }
}
