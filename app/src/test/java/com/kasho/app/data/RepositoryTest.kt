package com.kasho.app.data

import com.kasho.app.core.money.CurrencyCode.EUR
import com.kasho.app.core.money.CurrencyCode.SAR
import com.kasho.app.core.money.CurrencyCode.USD
import com.kasho.app.data.db.entity.CategoryEntity
import com.kasho.app.data.db.entity.CategoryType
import com.kasho.app.data.db.entity.DebtDirection
import com.kasho.app.data.db.entity.DebtEntity
import com.kasho.app.data.db.entity.SavingsGoalEntity
import com.kasho.app.data.db.entity.TransactionType
import com.kasho.app.data.db.entity.WalletEntity
import com.kasho.app.data.repository.KashoError
import com.kasho.app.domain.FinanceCalculator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RepositoryTest : DbTestBase() {

    private suspend fun wallet(name: String = "Cash", cur: com.kasho.app.core.money.CurrencyCode = USD, opening: Long = 0) =
        wallets.save(WalletEntity(name = name, currency = cur, initialBalanceMinor = opening, createdAt = 0))

    private suspend fun balances() = FinanceCalculator.walletBalances(
        db.walletDao().getAll(), db.transactionDao().getAll(), db.debtDao().getAll(), db.debtDao().getAllPayments(),
    )

    private suspend fun expectError(block: suspend () -> Unit): KashoError {
        try { block() } catch (e: KashoError) { return e }
        fail("expected KashoError"); throw IllegalStateException()
    }

    @Test fun seedsDefaultCategoriesAndPeggedRatesButNoUserData() = runBlocking<Unit> {
        val cats = db.categoryDao().getAll()
        assertEquals(9, cats.count { it.type == CategoryType.EXPENSE })
        assertEquals(6, cats.count { it.type == CategoryType.INCOME })
        assertEquals(0, db.walletDao().count())
        assertEquals(0, db.transactionDao().getAll().size)
        assertTrue(rates.current().has(SAR))
        assertTrue(!rates.current().has(EUR))
    }

    @Test fun addEditDeleteExpenseAndIncome() = runBlocking<Unit> {
        val w = wallet(opening = 10_000)
        val food = db.categoryDao().getAll().first { it.defaultKey == "food" }.id
        val id = transactions.saveEntry(0, TransactionType.EXPENSE, "Lunch", 1_250, USD, w, food, 1, null)
        transactions.saveEntry(0, TransactionType.INCOME, "Salary", 50_000, USD, w, null, 1, "  ")
        assertEquals(10_000 - 1_250 + 50_000L, balances()[w])

        transactions.saveEntry(id, TransactionType.EXPENSE, "Lunch+", 2_000, USD, w, food, 1, "note")
        val edited = transactions.get(id)!!
        assertEquals("Lunch+", edited.title)
        assertEquals(2_000L, edited.walletAmountMinor)
        assertEquals("note", edited.note)
        assertEquals(10_000 - 2_000 + 50_000L, balances()[w])

        transactions.delete(id)
        assertNull(transactions.get(id))
        assertEquals(60_000L, balances()[w])
    }

    @Test fun validatesEntries() = runBlocking<Unit> {
        val w = wallet()
        assertTrue(expectError { transactions.saveEntry(0, TransactionType.EXPENSE, "x", 0, USD, w, null, 1, null) } is KashoError.AmountRequired)
        assertTrue(expectError { transactions.saveEntry(0, TransactionType.EXPENSE, " ", 10, USD, w, null, 1, null) } is KashoError.NameRequired)
        assertTrue(expectError { transactions.saveEntry(0, TransactionType.EXPENSE, "x", 10, USD, 999, null, 1, null) } is KashoError.WalletRequired)
    }

    @Test fun foreignCurrencyExpenseFreezesWalletAmount() = runBlocking<Unit> {
        val w = wallet(cur = USD)
        val id = transactions.saveEntry(0, TransactionType.EXPENSE, "Dinner", 3_750, SAR, w, null, 1, null)
        assertEquals(1_000L, transactions.get(id)!!.walletAmountMinor)
        // Changing the rate later doesn't rewrite history.
        rates.setRate(SAR, USD, BigDecimal("0.25"))
        assertEquals(1_000L, transactions.get(id)!!.walletAmountMinor)
        // Missing rate: refuses instead of assuming 1:1.
        val e = expectError { transactions.saveEntry(0, TransactionType.EXPENSE, "Paris", 1_000, EUR, w, null, 1, null) }
        assertEquals(KashoError.MissingRate(EUR), e)
    }

    @Test fun transfersBetweenWalletsAndCurrencies() = runBlocking<Unit> {
        val usd = wallet("Cash", USD, 20_000)
        val sar = wallet("Bank", SAR, 0)
        transactions.saveTransfer(0, usd, sar, 10_000, null, 1, null, "Transfer")
        val b = balances()
        assertEquals(10_000L, b[usd])
        assertEquals(37_500L, b[sar])
        // Explicit received amount (real exchange office rate) is respected.
        transactions.saveTransfer(0, usd, sar, 1_000, 3_700, 1, null, "Transfer")
        assertEquals(41_200L, balances()[sar])
        assertTrue(expectError { transactions.saveTransfer(0, usd, usd, 100, null, 1, null, "T") } is KashoError.SameWallet)
        // Transfers are excluded from income/expense
        val s = FinanceCalculator.periodSummary(db.transactionDao().getAll(), 0L..10L, USD, rates.current())
        assertEquals(0L, s.income + s.expense)
    }

    @Test fun debtLifecycleWithPartialAndFullPayments() = runBlocking<Unit> {
        val w = wallet(opening = 100_000)
        val id = debts.saveDebt(
            DebtEntity(direction = DebtDirection.OWED_TO_ME, personName = "Ali", originalAmountMinor = 30_000, currency = USD,
                walletId = w, date = 1, dueDate = 5, createdAt = 0, updatedAt = 0),
        )
        assertEquals(70_000L, balances()[w])
        debts.addPayment(id, 10_000, w, 2, "first")
        assertEquals(20_000L, 30_000L - db.debtDao().paidTotal(id))
        assertTrue(expectError { debts.addPayment(id, 25_000, w, 3, null) } is KashoError.PaymentExceedsRemaining)
        assertTrue(expectError { debts.saveDebt(debts.get(id)!!.copy(originalAmountMinor = 5_000)) } is KashoError.OriginalBelowPaid)
        debts.settle(id, w, 4)
        assertEquals(30_000L, db.debtDao().paidTotal(id))
        assertTrue(expectError { debts.addPayment(id, 1, w, 5, null) } is KashoError.DebtSettled)
        assertEquals(100_000L, balances()[w]) // all money is back, nothing counted as income
        val s = FinanceCalculator.periodSummary(db.transactionDao().getAll(), 0L..100L, USD, rates.current())
        assertEquals(0L, s.income)

        // Deleting a payment reopens the debt; deleting the debt cascades payments.
        val p = db.debtDao().paymentsFor(id).first()
        debts.deletePayment(p.id)
        assertTrue(db.debtDao().paidTotal(id) < 30_000L)
        debts.deleteDebt(id)
        assertEquals(0, db.debtDao().getAllPayments().size)
        assertEquals(100_000L, balances()[w])
    }

    @Test fun borrowedMoneyAndRepayment() = runBlocking<Unit> {
        val w = wallet(opening = 0)
        val id = debts.saveDebt(
            DebtEntity(direction = DebtDirection.I_OWE, personName = "Bank loan", originalAmountMinor = 50_000, currency = USD,
                walletId = w, date = 1, createdAt = 0, updatedAt = 0),
        )
        assertEquals(50_000L, balances()[w])
        debts.addPayment(id, 20_000, w, 2, null)
        assertEquals(30_000L, balances()[w])
    }

    @Test fun walletRules() = runBlocking<Unit> {
        val a = wallet("A")
        val b = wallet("B")
        transactions.saveEntry(0, TransactionType.EXPENSE, "x", 100, USD, a, null, 1, null)
        assertTrue(expectError { wallets.delete(a) } is KashoError.WalletInUse)
        assertTrue(expectError { wallets.save(wallets.get(a)!!.copy(currency = SAR)) } is KashoError.WalletInUse)
        wallets.setArchived(a, true)
        assertTrue(expectError { wallets.setArchived(b, true) } is KashoError.LastWallet)
        wallets.setArchived(a, false)
        wallets.delete(b)
        assertNull(wallets.get(b))
    }

    @Test fun deletingCategoryMovesRecordsToOther() = runBlocking<Unit> {
        val w = wallet()
        val custom = categories.save(CategoryEntity(type = CategoryType.EXPENSE, name = "Coffee", iconKey = "cafe", colorArgb = 0))
        val tx = transactions.saveEntry(0, TransactionType.EXPENSE, "Latte", 450, USD, w, custom, 1, null)
        budgets.setBudget(custom, 5_000, USD)
        categories.delete(custom)
        val other = db.categoryDao().getOther(CategoryType.EXPENSE.name)!!
        assertEquals(other.id, transactions.get(tx)!!.categoryId)
        assertTrue(db.budgetDao().getAll().none { it.categoryId == custom })
        assertTrue(expectError { categories.delete(other.id) } is KashoError.DefaultCategory)
    }

    @Test fun budgetsAreUniquePerCategory() = runBlocking<Unit> {
        val first = budgets.setBudget(null, 100_000, USD)
        val second = budgets.setBudget(null, 120_000, USD)
        assertEquals(first, second)
        assertEquals(1, db.budgetDao().getAll().size)
        assertEquals(120_000L, db.budgetDao().getOverall()!!.amountMinor)
    }

    @Test fun savingsGoals() = runBlocking<Unit> {
        val id = goals.save(SavingsGoalEntity(name = "Car", targetMinor = 1_000_000, currency = USD, createdAt = 0))
        goals.contribute(id, 250_000)
        goals.contribute(id, -50_000)
        assertEquals(200_000L, db.goalDao().get(id)!!.savedMinor)
        assertTrue(expectError { goals.contribute(id, -300_000) } is KashoError.PaymentExceedsRemaining)
        assertEquals(20, FinanceCalculator.goalPercent(200_000, 1_000_000))
    }

    @Test fun ratesCanBeSetRelativeToAnyBase() = runBlocking<Unit> {
        rates.setRate(EUR, USD, BigDecimal("1.10"))
        val r = rates.current()
        assertEquals(110L, r.convert(100, EUR, USD))
        assertEquals(41_250L, r.convert(10_000, EUR, SAR)) // 100 EUR = 110 USD = 412.50 SAR
    }
}
