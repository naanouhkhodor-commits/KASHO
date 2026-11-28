package com.kasho.app.ui

import com.kasho.app.AppContainer
import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.core.util.Dates
import com.kasho.app.data.db.entity.CategoryType
import com.kasho.app.data.db.entity.DebtDirection
import com.kasho.app.data.db.entity.DebtEntity
import com.kasho.app.data.db.entity.SavingsGoalEntity
import com.kasho.app.data.db.entity.TransactionType
import com.kasho.app.data.db.entity.WalletEntity
import com.kasho.app.data.repository.ProductInput
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.math.BigDecimal

/** Test-only fixtures. The shipped app never contains sample data. */
object UiFixtures {
    /**
     * Wipes database and settings. Robolectric can reuse the DataStore singleton between
     * tests in the same sandbox, so every UI test must start from a known empty state.
     */
    fun reset(c: AppContainer) = runBlocking {
        c.resetAll()
        c.settings.setAutoUpdateCheck(false) // never hit the network from tests
        c.data.filterNotNull().first { !it.settings.onboardingDone && it.wallets.isEmpty() && it.transactions.isEmpty() }
    }

    fun seed(c: AppContainer, arabic: Boolean = false) = runBlocking {
        c.settings.setAutoUpdateCheck(false) // never hit the network from tests
        val cash = c.wallets.save(WalletEntity(name = if (arabic) "نقدي" else "Cash", currency = CurrencyCode.USD, initialBalanceMinor = 85_000, iconKey = "cash", createdAt = 0))
        val bank = c.wallets.save(WalletEntity(name = if (arabic) "البنك" else "Bank", currency = CurrencyCode.USD, initialBalanceMinor = 420_000, iconKey = "bank", createdAt = 0))
        c.settings.completeOnboarding(CurrencyCode.USD, cash)
        c.rates.setRate(CurrencyCode.EUR, CurrencyCode.USD, BigDecimal("1.08"))
        val cats = c.database.categoryDao().getAll()
        fun cat(key: String, type: CategoryType = CategoryType.EXPENSE) = cats.first { it.defaultKey == key && it.type == type }.id
        val today = Dates.today()
        for (back in 5 downTo 0) {
            val d = today.minusMonths(back.toLong()).withDayOfMonth(1)
            fun at(day: Int) = Dates.toEpochMillis(d.withDayOfMonth(minOf(day, d.lengthOfMonth())).let { if (it.isAfter(today)) today else it })
            c.transactions.saveEntry(0, TransactionType.INCOME, if (arabic) "راتب الشهر" else "Monthly salary", 320_000 + back * 5_000L, CurrencyCode.USD, bank, cat("salary", CategoryType.INCOME), at(1), null)
            c.transactions.saveEntry(0, TransactionType.EXPENSE, if (arabic) "إيجار" else "Rent", 110_000, CurrencyCode.USD, bank, cat("home"), at(2), null)
            c.transactions.saveEntry(0, TransactionType.EXPENSE, if (arabic) "سوبرماركت" else "Groceries", 38_000 + back * 3_100L, CurrencyCode.USD, cash, cat("food"), at(6), null)
            c.transactions.saveEntry(0, TransactionType.EXPENSE, if (arabic) "وقود" else "Fuel", 12_500 + back * 900L, CurrencyCode.USD, cash, cat("transport"), at(9), null)
            c.transactions.saveEntry(0, TransactionType.EXPENSE, if (arabic) "كهرباء وإنترنت" else "Electricity & internet", 9_800, CurrencyCode.USD, bank, cat("bills"), at(12), null)
            if (back % 2 == 0) c.transactions.saveEntry(0, TransactionType.EXPENSE, if (arabic) "ملابس" else "Clothes", 7_450, CurrencyCode.EUR, cash, cat("shopping"), at(14), null)
            if (back == 0) {
                c.transactions.saveEntry(0, TransactionType.INCOME, if (arabic) "مشروع تصميم" else "Design project", 45_000, CurrencyCode.USD, cash, cat("freelance", CategoryType.INCOME), at(today.dayOfMonth), null)
                c.transactions.saveEntry(0, TransactionType.EXPENSE, if (arabic) "قهوة" else "Coffee", 450, CurrencyCode.USD, cash, cat("food"), at(today.dayOfMonth), null)
            }
        }
        c.transactions.saveTransfer(0, bank, cash, 20_000, null, Dates.toEpochMillis(today), null, if (arabic) "تحويل" else "Transfer")
        val loan = c.debts.createDebt(
            DebtEntity(direction = DebtDirection.OWED_TO_ME, personName = if (arabic) "أحمد" else "Ahmad", phone = "+961 70 123 456", originalAmountMinor = 0,
                currency = CurrencyCode.USD, walletId = cash, date = Dates.toEpochMillis(today.minusDays(40)), dueDate = Dates.toEpochMillis(today.plusDays(10)), createdAt = 0, updatedAt = 0),
            listOf(
                ProductInput(if (arabic) "هاتف" else "Phone", 1000, 40_000),
                ProductInput(if (arabic) "سماعات" else "Headphones", 2000, 2_500),
                ProductInput(if (arabic) "شاحن" else "Charger", 1000, 5_000),
            ),
        )
        c.debts.addPayment(loan, 20_000, cash, Dates.toEpochMillis(today.minusDays(5)), null)
        c.debts.createDebt(
            DebtEntity(direction = DebtDirection.I_OWE, personName = if (arabic) "سامي" else "Sami", originalAmountMinor = 0,
                currency = CurrencyCode.USD, walletId = null, date = Dates.toEpochMillis(today.minusDays(60)), dueDate = Dates.toEpochMillis(today.minusDays(2)), createdAt = 0, updatedAt = 0),
            listOf(ProductInput(if (arabic) "قرض" else "Loan", 1000, 30_000)),
        )
        c.budgets.setBudget(null, 220_000, CurrencyCode.USD)
        c.budgets.setBudget(cat("food"), 45_000, CurrencyCode.USD)
        c.budgets.setBudget(cat("transport"), 15_000, CurrencyCode.USD)
        val g = c.goals.save(SavingsGoalEntity(name = if (arabic) "سيارة جديدة" else "New car", targetMinor = 1_500_000, currency = CurrencyCode.USD, targetDate = Dates.toEpochMillis(today.plusMonths(14)), createdAt = 0))
        c.goals.contribute(g, 640_000)
        c.data.filterNotNull().first { it.settings.onboardingDone && it.debts.size == 2 && it.goals.isNotEmpty() && it.products.size == 4 }
    }
}
