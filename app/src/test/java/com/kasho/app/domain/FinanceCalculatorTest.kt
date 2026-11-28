package com.kasho.app.domain

import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.core.money.CurrencyCode.LBP
import com.kasho.app.core.money.CurrencyCode.SAR
import com.kasho.app.core.money.CurrencyCode.USD
import com.kasho.app.core.money.ExchangeRates
import com.kasho.app.data.db.entity.BudgetEntity
import com.kasho.app.data.db.entity.DebtDirection
import com.kasho.app.data.db.entity.DebtEntity
import com.kasho.app.data.db.entity.DebtPaymentEntity
import com.kasho.app.data.db.entity.TransactionEntity
import com.kasho.app.data.db.entity.TransactionType
import com.kasho.app.data.db.entity.WalletEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FinanceCalculatorTest {
    private val rates = ExchangeRates(ExchangeRates.PEGGED_DEFAULTS)
    private val cash = WalletEntity(id = 1, name = "Cash", currency = USD, initialBalanceMinor = 10_000, createdAt = 0)
    private val bank = WalletEntity(id = 2, name = "Bank", currency = SAR, initialBalanceMinor = 0, createdAt = 0)
    private val lira = WalletEntity(id = 3, name = "Lira", currency = LBP, initialBalanceMinor = 0, createdAt = 0)
    private val wallets = listOf(cash, bank, lira)

    private var nextId = 1L
    private fun tx(
        type: TransactionType, amount: Long, cur: CurrencyCode = USD, wallet: Long = 1, walletAmount: Long = amount,
        date: Long = 100, category: Long? = 10, to: Long? = null, toAmount: Long? = null,
    ) = TransactionEntity(
        id = nextId++, type = type, title = "t", amountMinor = amount, currency = cur, walletId = wallet,
        walletAmountMinor = walletAmount, toWalletId = to, toAmountMinor = toAmount, categoryId = category,
        date = date, createdAt = 0, updatedAt = 0,
    )

    private fun debt(id: Long, dir: DebtDirection, amount: Long, wallet: Long? = 1, walletAmount: Long? = amount, due: Long? = null) =
        DebtEntity(
            id = id, direction = dir, personName = "P$id", originalAmountMinor = amount, currency = USD,
            walletId = wallet, walletAmountMinor = if (wallet == null) null else walletAmount, date = 100, dueDate = due,
            createdAt = 0, updatedAt = 0,
        )

    private fun pay(debtId: Long, amount: Long, wallet: Long? = 1) =
        DebtPaymentEntity(id = nextId++, debtId = debtId, amountMinor = amount, walletId = wallet, walletAmountMinor = wallet?.let { amount }, date = 200, createdAt = 0)

    @Test fun incomeAndExpenseChangeWalletBalance() {
        val txs = listOf(tx(TransactionType.INCOME, 5_000), tx(TransactionType.EXPENSE, 1_250))
        val b = FinanceCalculator.walletBalances(wallets, txs, emptyList(), emptyList())
        assertEquals(13_750L, b[1])
    }

    @Test fun transfersMoveMoneyButAreNotIncomeOrExpense() {
        // $10 from cash to SAR bank, received 37.50 SAR
        val t = tx(TransactionType.TRANSFER, 1_000, to = 2, toAmount = 3_750, category = null)
        val b = FinanceCalculator.walletBalances(wallets, listOf(t), emptyList(), emptyList())
        assertEquals(9_000L, b[1])
        assertEquals(3_750L, b[2])
        val s = FinanceCalculator.periodSummary(listOf(t), 0L until 1_000L, USD, rates)
        assertEquals(0L, s.income)
        assertEquals(0L, s.expense)
        // Total balance in USD is unchanged by a same-value transfer.
        val total = FinanceCalculator.totalBalance(wallets, b, USD, rates)
        assertEquals(10_000L, total.amount)
    }

    @Test fun debtsAreNeverIncomeOrExpense() {
        val lent = debt(1, DebtDirection.OWED_TO_ME, 2_000)
        val borrowed = debt(2, DebtDirection.I_OWE, 5_000)
        val s = FinanceCalculator.periodSummary(emptyList(), 0L until 1_000L, USD, rates)
        assertEquals(0L, s.income + s.expense)
        val b = FinanceCalculator.walletBalances(wallets, emptyList(), listOf(lent, borrowed), emptyList())
        // 100.00 - 20.00 lent + 50.00 borrowed
        assertEquals(13_000L, b[1])
    }

    @Test fun debtPaymentsAreCountedExactlyOnce() {
        val lent = debt(1, DebtDirection.OWED_TO_ME, 2_000)
        val borrowed = debt(2, DebtDirection.I_OWE, 5_000)
        val payments = listOf(pay(1, 500), pay(1, 700), pay(2, 1_000))
        val b = FinanceCalculator.walletBalances(wallets, emptyList(), listOf(lent, borrowed), payments)
        // 100 - 20 + 50 + 5 + 7 - 10
        assertEquals(13_200L, b[1])
        assertEquals(1_200L, FinanceCalculator.paidTotal(1, payments))
        assertEquals(800L, FinanceCalculator.remaining(lent, 1_200))
        val totals = FinanceCalculator.debtTotals(listOf(lent, borrowed), payments, USD, rates, 0)
        assertEquals(800L, totals.owedToMe)
        assertEquals(4_000L, totals.iOwe)
        assertEquals(2, totals.openCount)
    }

    @Test fun debtsWithoutWalletDoNotTouchBalances() {
        val old = debt(1, DebtDirection.OWED_TO_ME, 9_999, wallet = null)
        val b = FinanceCalculator.walletBalances(wallets, emptyList(), listOf(old), listOf(pay(1, 1_000, wallet = null)))
        assertEquals(10_000L, b[1])
    }

    @Test fun settledDebtsAreExcludedAndOverdueIsDetected() {
        val a = debt(1, DebtDirection.OWED_TO_ME, 1_000, due = 50)
        val c = debt(2, DebtDirection.OWED_TO_ME, 1_000, due = 50)
        val totals = FinanceCalculator.debtTotals(listOf(a, c), listOf(pay(1, 1_000)), USD, rates, nowMillis = 100)
        assertEquals(1_000L, totals.owedToMe)
        assertEquals(1, totals.openCount)
        assertEquals(1, totals.overdueCount)
    }

    @Test fun summaryConvertsOriginalCurrenciesToBase() {
        val txs = listOf(
            tx(TransactionType.EXPENSE, 3_750, cur = SAR, wallet = 2),
            tx(TransactionType.EXPENSE, 895_000, cur = LBP, wallet = 3),
            tx(TransactionType.INCOME, 100_000),
            tx(TransactionType.INCOME, 100_000, date = 5_000), // outside range
        )
        val s = FinanceCalculator.periodSummary(txs, 0L until 1_000L, USD, rates)
        assertEquals(100_000L, s.income)
        assertEquals(1_000L + 1_000L, s.expense) // 37.50 SAR = $10; 895,000 LBP = $10
        assertEquals(98_000L, s.net)
        assertTrue(s.missing.isEmpty())
    }

    @Test fun missingRatesAreReportedNotGuessed() {
        val eur = tx(TransactionType.EXPENSE, 1_000, cur = CurrencyCode.EUR)
        val s = FinanceCalculator.periodSummary(listOf(eur), 0L until 1_000L, USD, rates)
        assertEquals(0L, s.expense)
        assertEquals(setOf(CurrencyCode.EUR), s.missing)
    }

    @Test fun categoryBreakdownIsSortedAndExact() {
        val txs = listOf(
            tx(TransactionType.EXPENSE, 300, category = 1),
            tx(TransactionType.EXPENSE, 700, category = 2),
            tx(TransactionType.EXPENSE, 200, category = 1),
            tx(TransactionType.INCOME, 9_999, category = 3),
        )
        val (list, missing) = FinanceCalculator.categoryBreakdown(txs, 0L until 1_000L, TransactionType.EXPENSE, USD, rates)
        assertEquals(listOf(2L to 700L, 1L to 500L), list.map { it.categoryId to it.amount })
        assertTrue(missing.isEmpty())
    }

    @Test fun budgetProgressCountsOnlyExpensesOfTheMonthAndCategory() {
        val txs = listOf(
            tx(TransactionType.EXPENSE, 4_000, category = 1),
            tx(TransactionType.EXPENSE, 2_000, category = 2),
            tx(TransactionType.EXPENSE, 9_000, category = 1, date = 5_000),
            tx(TransactionType.INCOME, 50_000, category = 1),
            tx(TransactionType.TRANSFER, 7_000, to = 2, toAmount = 26_250, category = null),
        )
        val overall = BudgetEntity(id = 1, categoryId = null, amountMinor = 5_000, currency = USD, createdAt = 0)
        val food = BudgetEntity(id = 2, categoryId = 1, amountMinor = 5_000, currency = USD, createdAt = 0)
        val p = FinanceCalculator.budgetProgress(overall, txs, 0L until 1_000L, rates)
        assertEquals(6_000L, p.spent)
        assertEquals(-1_000L, p.remaining)
        assertTrue(p.isOver)
        assertEquals(120, p.percent)
        val f = FinanceCalculator.budgetProgress(food, txs, 0L until 1_000L, rates)
        assertEquals(4_000L, f.spent)
        assertEquals(1_000L, f.remaining)
        assertEquals(80, f.percent)
    }

    @Test fun budgetInOtherCurrencyConvertsSpending() {
        val sarBudget = BudgetEntity(id = 1, categoryId = null, amountMinor = 37_500, currency = SAR, createdAt = 0)
        val p = FinanceCalculator.budgetProgress(sarBudget, listOf(tx(TransactionType.EXPENSE, 5_000)), 0L until 1_000L, rates)
        assertEquals(18_750L, p.spent) // $50 = 187.50 SAR
        assertEquals(50, p.percent)
    }

    @Test fun goalPercentIsClamped() {
        assertEquals(0, FinanceCalculator.goalPercent(0, 1000))
        assertEquals(33, FinanceCalculator.goalPercent(333, 1000))
        assertEquals(100, FinanceCalculator.goalPercent(2000, 1000))
        assertEquals(0, FinanceCalculator.goalPercent(10, 0))
    }

    @Test fun totalBalanceIgnoresArchivedWalletsAndConverts() {
        val archived = WalletEntity(id = 9, name = "Old", currency = USD, initialBalanceMinor = 99_999, archived = true, createdAt = 0)
        val all = wallets + archived
        val b = FinanceCalculator.walletBalances(all, listOf(tx(TransactionType.INCOME, 3_750, cur = SAR, wallet = 2)), emptyList(), emptyList())
        val total = FinanceCalculator.totalBalance(all, b, USD, rates)
        assertEquals(10_000L + 1_000L, total.amount)
    }
}
