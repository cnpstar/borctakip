package com.example.data

import com.example.data.model.AmountInputMode
import com.example.data.model.AnnualExpenseCategory
import com.example.data.model.AnnualRecurrence
import com.example.data.model.CreditCardStatementMode
import com.example.data.model.DebtCategory
import com.example.data.model.GoalCurrency
import com.example.data.model.IncomeCategory
import com.example.data.model.IncomeFrequency
import com.example.data.model.PlanType
import com.example.data.model.PortfolioColor
import com.example.data.model.SavingsAssetType
import com.example.data.model.StockCurrency
import com.example.data.model.StockMarket
import com.example.data.model.StockTransactionType
import com.example.data.repository.DebtRepository
import kotlinx.coroutines.flow.first

object DemoDataSeeder {
    const val DEMO_MARKER = "[DEMO]"

    suspend fun seed(repository: DebtRepository) {
        // Ensure idempotency so tapping Demo repeatedly never duplicates sample records
        clear(repository)
        val today = DateUtils.todayEpochDay()

        // 1. Active installment bank loan
        repository.createDebtWithSchedule(
            title = "Garanti BBVA İhtiyaç Kredisi",
            institution = "Garanti BBVA",
            category = DebtCategory.LOAN,
            planType = PlanType.INSTALLMENT,
            amountValue = 60_000.0,
            amountInputMode = AmountInputMode.PRINCIPAL_WITH_INTEREST,
            installmentCount = 8,
            firstDueDateEpochDay = today + 12L,
            reminderDaysBefore = 3,
            isAutoPay = true,
            tags = listOf("Banka"),
            notes = "$DEMO_MARKER 12 ay vadeli ihtiyaç kredisi (4 taksit ödendi).",
            principalAmount = 60_000.0,
            monthlyInterestRate = 3.49,
            includeKkdfBsmv = false,
            originalTermMonths = 12,
            priorPaidInstallments = 4,
        )

        // 2. Active credit card (current known statement)
        repository.createDebtWithSchedule(
            title = "Akbank Axess Kredi Kartı",
            institution = "Akbank",
            category = DebtCategory.CREDIT_CARD,
            planType = PlanType.MONTHLY_RECURRING,
            amountValue = 14_850.0,
            amountInputMode = AmountInputMode.TOTAL_DEBT,
            installmentCount = 1,
            firstDueDateEpochDay = today + 7L,
            reminderDaysBefore = 3,
            isAutoPay = false,
            tags = listOf("Ev"),
            notes = "$DEMO_MARKER Bu ayın kesilen ekstresi.",
            monthlyInterestRate = 4.25,
            includeKkdfBsmv = false,
            creditCardStatementMode = CreditCardStatementMode.CURRENT_KNOWN,
        )

        // 3. Archived completed loan with historical FX snapshot
        val archivedLoanId = repository.createDebtWithSchedule(
            title = "İş Bankası Küçük Kredi",
            institution = "İş Bankası",
            category = DebtCategory.LOAN,
            planType = PlanType.INSTALLMENT,
            amountValue = 24_000.0,
            amountInputMode = AmountInputMode.TOTAL_DEBT,
            installmentCount = 3,
            firstDueDateEpochDay = DateUtils.addMonths(today, -5),
            reminderDaysBefore = 3,
            isAutoPay = true,
            tags = listOf("Araba"),
            notes = "$DEMO_MARKER Erken kapatılıp arşivlenen örnek kredi.",
            principalAmount = 20_000.0,
            monthlyInterestRate = 2.89,
            includeKkdfBsmv = false,
            originalTermMonths = 3,
            priorPaidInstallments = 0,
        )
        val archivedDebtWithInstallments = repository.getAllDebtsOnce().firstOrNull { it.debt.id == archivedLoanId }
        archivedDebtWithInstallments?.installments?.forEach { inst ->
            repository.toggleInstallmentPaid(inst.id, markPaid = true)
        }
        val archivedDay = DateUtils.addMonths(today, -2)
        repository.updateDebtArchiveRates(
            debtId = archivedLoanId,
            archivedAtEpochDay = archivedDay,
            usdRate = 32.15,
            eurRate = 34.80,
            goldGramRate = 2_420.0,
            goldQuarterRate = 3_884.10,
        )
        repository.setDebtArchived(archivedLoanId, archived = true)

        // 4. Monthly subscription (Netflix)
        repository.createDebtWithSchedule(
            title = "Netflix Premium",
            institution = "Netflix",
            category = DebtCategory.SUBSCRIPTION_BILL,
            planType = PlanType.MONTHLY_RECURRING,
            amountValue = 299.99,
            amountInputMode = AmountInputMode.TOTAL_DEBT,
            installmentCount = 1,
            firstDueDateEpochDay = today + 5L,
            reminderDaysBefore = 2,
            isAutoPay = true,
            tags = listOf("Teknoloji"),
            notes = "$DEMO_MARKER Aylık dijital yayın aboneliği.",
            monthlyInterestRate = 0.0,
            includeKkdfBsmv = false,
        )

        // 5. Monthly recurring salary
        repository.addIncome(
            title = "Aylık Maaş",
            source = "Örnek Teknoloji A.Ş.",
            category = IncomeCategory.SALARY,
            frequency = IncomeFrequency.MONTHLY_RECURRING,
            amount = 65_000.0,
            dateEpochDay = today,
            notes = "$DEMO_MARKER Düzenli aylık maaş geliri.",
        )

        // 6. Gram gold savings asset
        repository.addSavingsAsset(
            title = "Gram Altın Birikimi",
            assetType = SavingsAssetType.GOLD_24K,
            quantity = 12.5,
            purchaseUnitPriceTry = 2_850.0,
            customUnitPriceTry = null,
            locationOrCustody = "Banka Altın Hesabı",
            notes = "$DEMO_MARKER Örnek 24K gram altın birikimi.",
        )

        // 7. BIST stock portfolio + THYAO buy transaction
        val portfolioId = repository.addStockPortfolio(
            name = "BIST Temel Portföy",
            colorKey = PortfolioColor.TEAL.key,
            description = "$DEMO_MARKER Örnek BIST hisse portföyü",
        )
        repository.addStockTransaction(
            portfolioId = portfolioId,
            symbol = "THYAO.IS",
            displayCode = "THYAO",
            companyName = "Türk Hava Yolları",
            market = StockMarket.BIST,
            currency = StockCurrency.TRY,
            type = StockTransactionType.BUY,
            quantity = 50.0,
            unitPrice = 278.50,
            commission = 13.90,
            transactionDateEpochDay = DateUtils.addMonths(today, -3),
            notes = "$DEMO_MARKER Örnek THYAO alış işlemi.",
        )

        // 8. Insurance policies (Trafik, Kasko, DASK, Konut/Yangın)
        repository.addAnnualExpense(
            title = "Zorunlu Trafik Sigortası",
            category = AnnualExpenseCategory.TRAFFIC_INSURANCE,
            recurrence = AnnualRecurrence.YEARLY,
            amount = 11_400.0,
            nextDueDateEpochDay = today + 12L,
            warningDaysBefore = 14,
            tags = listOf("Araba"),
            notes = "$DEMO_MARKER Yıllık araç trafik poliçesi yenileme takibi.",
            installmentCount = 3,
            companyName = "Anadolu Sigorta",
        )
        repository.addAnnualExpense(
            title = "Kasko Sigortası",
            category = AnnualExpenseCategory.KASKO,
            recurrence = AnnualRecurrence.YEARLY,
            amount = 18_600.0,
            nextDueDateEpochDay = today + 26L,
            warningDaysBefore = 30,
            tags = listOf("Araba"),
            notes = "$DEMO_MARKER Genişletilmiş kasko poliçesi.",
            installmentCount = 6,
            companyName = "Allianz",
        )
        repository.addAnnualExpense(
            title = "DASK (Zorunlu Deprem)",
            category = AnnualExpenseCategory.DASK,
            recurrence = AnnualRecurrence.YEARLY,
            amount = 2_150.0,
            nextDueDateEpochDay = today + 52L,
            warningDaysBefore = 60,
            tags = listOf("Ev"),
            notes = "$DEMO_MARKER Ev zorunlu deprem sigortası.",
            installmentCount = 1,
            companyName = "DASK",
        )
        repository.addAnnualExpense(
            title = "Konut / Yangın Sigortası",
            category = AnnualExpenseCategory.HOME_FIRE_INSURANCE,
            recurrence = AnnualRecurrence.YEARLY,
            amount = 4_800.0,
            nextDueDateEpochDay = today + 140L,
            warningDaysBefore = 30,
            tags = listOf("Ev"),
            notes = "$DEMO_MARKER Konut ve yangın paket sigortası.",
            installmentCount = 4,
            companyName = "Türkiye Sigorta",
        )

        // 9. Emergency fund savings goal
        repository.addSavingsGoal(
            title = "Acil Durum Fonu",
            currency = GoalCurrency.TRY,
            targetAmount = 150_000.0,
            currentAmount = 62_500.0,
            targetDateEpochDay = today + 180L,
            notes = "$DEMO_MARKER 6 aylık yaşam gideri tampon hedefi.",
        )
    }

    suspend fun clear(repository: DebtRepository) {
        repository.getAllDebtsOnce()
            .filter { it.debt.notes.contains(DEMO_MARKER) }
            .forEach { repository.deleteDebt(it.debt.id) }

        repository.allIncomes.first()
            .filter { it.notes.contains(DEMO_MARKER) }
            .forEach { repository.deleteIncome(it.id) }

        repository.allSavingsAssets.first()
            .filter { it.notes.contains(DEMO_MARKER) }
            .forEach { repository.deleteSavingsAsset(it.id) }

        repository.allStockPortfolios.first()
            .filter { it.description.contains(DEMO_MARKER) }
            .forEach { repository.deleteStockPortfolio(it.id) }

        repository.getAllAnnualExpensesOnce()
            .filter { it.notes.contains(DEMO_MARKER) }
            .forEach { repository.deleteAnnualExpense(it.id) }

        repository.allSavingsGoals.first()
            .filter { it.notes.contains(DEMO_MARKER) }
            .forEach { repository.deleteSavingsGoal(it.id) }
    }
}
