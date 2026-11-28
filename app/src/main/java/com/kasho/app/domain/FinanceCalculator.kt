package com.kasho.app.domain

import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.core.money.ExchangeRates
import com.kasho.app.data.db.entity.BudgetEntity
import com.kasho.app.data.db.entity.DebtDirection
import com.kasho.app.data.db.entity.DebtEntity
import com.kasho.app.data.db.entity.DebtPaymentEntity
import com.kasho.app.data.db.entity.TransactionEntity
import com.kasho.app.data.db.entity.TransactionType
import com.kasho.app.data.db.entity.WalletEntity

/**
 * Single source of truth for every financial number shown in the app.
 * Pure functions over the stored records, so balances and reports always agree.
 *
 * Accounting rules:
 *  - Only EXPENSE and INCOME records count as expenses / income.
 *  - Transfers move money between wallets; they never change income, expense or total balance
 *    (beyond exchange differences between currencies).
 *  - Debts and debt payments are never income or expense. They only move wallet cash when
 *    linked to a wallet: lending/repaying reduces a wallet, borrowing/being repaid increases it.
 *  - A payment is counted exactly once: in the debt's paid total and (optionally) in one wallet.
 */
object FinanceCalculator {

    /** Wallet balance in the wallet's own currency (minor units). */
    fun walletBalances(
        wallets: List<WalletEntity>,
        transactions: List<TransactionEntity>,
        debts: List<DebtEntity>,
        payments: List<DebtPaymentEntity>,
    ): Map<Long, Long> {
        val balances = HashMap<Long, Long>(wallets.size)
        wallets.forEach { balances[it.id] = it.initialBalanceMinor }
        fun add(walletId: Long?, delta: Long) {
            if (walletId == null) return
            val cur = balances[walletId] ?: return
            balances[walletId] = Math.addExact(cur, delta)
        }
        for (t in transactions) {
            when (t.type) {
                TransactionType.INCOME -> add(t.walletId, t.walletAmountMinor)
                TransactionType.EXPENSE -> add(t.walletId, -t.walletAmountMinor)
                TransactionType.TRANSFER -> {
                    add(t.walletId, -t.walletAmountMinor)
                    add(t.toWalletId, t.toAmountMinor ?: 0)
                }
            }
        }
        val debtById = debts.associateBy { it.id }
        for (d in debts) {
            val amt = d.walletAmountMinor ?: continue
            when (d.direction) {
                DebtDirection.OWED_TO_ME -> add(d.walletId, -amt) // I lent cash out
                DebtDirection.I_OWE -> add(d.walletId, amt) // I received borrowed cash
            }
        }
        for (p in payments) {
            val debt = debtById[p.debtId] ?: continue
            val amt = p.walletAmountMinor ?: continue
            when (debt.direction) {
                DebtDirection.OWED_TO_ME -> add(p.walletId, amt) // I got repaid
                DebtDirection.I_OWE -> add(p.walletId, -amt) // I repaid
            }
        }
        return balances
    }

    /** Total of all non-archived wallets converted into [base]. */
    fun totalBalance(
        wallets: List<WalletEntity>,
        balances: Map<Long, Long>,
        base: CurrencyCode,
        rates: ExchangeRates,
    ): ExchangeRates.Converted {
        val perCurrency = HashMap<CurrencyCode, Long>()
        wallets.filter { !it.archived }.forEach { w ->
            perCurrency.merge(w.currency, balances[w.id] ?: 0L) { a, b -> Math.addExact(a, b) }
        }
        return rates.sumInto(perCurrency, base)
    }

    fun paidTotal(debtId: Long, payments: List<DebtPaymentEntity>): Long =
        payments.filter { it.debtId == debtId }.fold(0L) { acc, p -> Math.addExact(acc, p.amountMinor) }

    /** Remaining = original - paid, never negative. */
    fun remaining(debt: DebtEntity, paid: Long): Long = (debt.originalAmountMinor - paid).coerceAtLeast(0)

    data class DebtTotals(
        val owedToMe: Long,
        val iOwe: Long,
        val openCount: Int,
        val overdueCount: Int,
        val missing: Set<CurrencyCode>,
    )

    fun debtTotals(
        debts: List<DebtEntity>,
        payments: List<DebtPaymentEntity>,
        base: CurrencyCode,
        rates: ExchangeRates,
        nowMillis: Long,
    ): DebtTotals {
        val paidByDebt = payments.groupBy { it.debtId }.mapValues { (_, ps) -> ps.sumOf { it.amountMinor } }
        val owed = HashMap<CurrencyCode, Long>()
        val owe = HashMap<CurrencyCode, Long>()
        var open = 0
        var overdue = 0
        for (d in debts) {
            val rem = remaining(d, paidByDebt[d.id] ?: 0)
            if (rem == 0L) continue
            open++
            if (d.dueDate != null && d.dueDate < nowMillis) overdue++
            val target = if (d.direction == DebtDirection.OWED_TO_ME) owed else owe
            target.merge(d.currency, rem) { a, b -> Math.addExact(a, b) }
        }
        val a = rates.sumInto(owed, base)
        val b = rates.sumInto(owe, base)
        return DebtTotals(a.amount, b.amount, open, overdue, a.missing + b.missing)
    }

    data class PeriodSummary(
        val income: Long,
        val expense: Long,
        val missing: Set<CurrencyCode>,
    ) {
        val net: Long get() = income - expense
    }

    /**
     * Income / expense in [range] (epoch millis), expressed in [base]. Transfers excluded.
     * Each record is converted with the rate frozen when it was saved (see SnapshotConverter),
     * so editing today's rates never changes past totals.
     */
    fun periodSummary(
        transactions: List<TransactionEntity>,
        range: LongRange,
        base: CurrencyCode,
        rates: ExchangeRates,
        conv: SnapshotConverter = SnapshotConverter(rates),
    ): PeriodSummary {
        var inc = 0L
        var exp = 0L
        val missing = mutableSetOf<CurrencyCode>()
        for (t in transactions) {
            if (t.date !in range || t.type == TransactionType.TRANSFER) continue
            val v = conv.tx(t, base)
            if (v == null) { missing += t.currency; continue }
            if (t.type == TransactionType.INCOME) inc = Math.addExact(inc, v) else exp = Math.addExact(exp, v)
        }
        return PeriodSummary(inc, exp, missing)
    }

    data class CategoryAmount(val categoryId: Long?, val amount: Long)

    /** Per-category totals of [type] in [range], in [base] (frozen rates), sorted descending. */
    fun categoryBreakdown(
        transactions: List<TransactionEntity>,
        range: LongRange,
        type: TransactionType,
        base: CurrencyCode,
        rates: ExchangeRates,
        conv: SnapshotConverter = SnapshotConverter(rates),
    ): Pair<List<CategoryAmount>, Set<CurrencyCode>> {
        val totals = HashMap<Long?, Long>()
        val missing = mutableSetOf<CurrencyCode>()
        for (t in transactions) {
            if (t.type != type || t.date !in range) continue
            val v = conv.tx(t, base)
            if (v == null) { missing += t.currency; continue }
            totals.merge(t.categoryId, v) { a, b -> Math.addExact(a, b) }
        }
        val list = totals.map { (cat, amount) -> CategoryAmount(cat, amount) }
            .filter { it.amount > 0 }.sortedByDescending { it.amount }
        return list to missing
    }

    data class BudgetProgress(
        val budget: BudgetEntity,
        val spent: Long,
        val missing: Set<CurrencyCode>,
    ) {
        val remaining: Long get() = budget.amountMinor - spent
        /** Used fraction (can exceed 1 when over budget). */
        val fraction: Float get() = if (budget.amountMinor <= 0) 0f else spent.toFloat() / budget.amountMinor.toFloat()
        val percent: Int get() = if (budget.amountMinor <= 0) 0 else ((spent * 100) / budget.amountMinor).toInt()
        val isOver: Boolean get() = spent > budget.amountMinor
    }

    /** Spending of the month against a budget, in the budget's currency (frozen rates). */
    fun budgetProgress(
        budget: BudgetEntity,
        transactions: List<TransactionEntity>,
        monthRange: LongRange,
        rates: ExchangeRates,
        conv: SnapshotConverter = SnapshotConverter(rates),
    ): BudgetProgress {
        var spent = 0L
        val missing = mutableSetOf<CurrencyCode>()
        for (t in transactions) {
            if (t.type != TransactionType.EXPENSE || t.date !in monthRange) continue
            if (budget.categoryId != null && t.categoryId != budget.categoryId) continue
            val v = conv.tx(t, budget.currency)
            if (v == null) missing += t.currency else spent = Math.addExact(spent, v)
        }
        return BudgetProgress(budget, spent, missing)
    }

    /** Integer percentage 0..100 of saved vs target. */
    fun goalPercent(saved: Long, target: Long): Int =
        if (target <= 0) 0 else ((saved.coerceAtLeast(0) * 100) / target).coerceAtMost(100).toInt()
}
