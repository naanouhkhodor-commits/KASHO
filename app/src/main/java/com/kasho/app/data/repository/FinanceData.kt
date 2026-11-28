package com.kasho.app.data.repository

import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.core.money.ExchangeRates
import com.kasho.app.data.db.entity.BudgetEntity
import com.kasho.app.data.db.entity.CategoryEntity
import com.kasho.app.data.db.entity.DebtEntity
import com.kasho.app.data.db.entity.DebtPaymentEntity
import com.kasho.app.data.db.entity.DebtProductEntity
import com.kasho.app.data.db.entity.SavingsGoalEntity
import com.kasho.app.data.db.entity.TransactionEntity
import com.kasho.app.data.db.entity.WalletEntity
import com.kasho.app.data.settings.AppSettings
import com.kasho.app.domain.FinanceCalculator

/**
 * An immutable snapshot of every record. All screens derive their numbers from the same
 * snapshot with [FinanceCalculator], which keeps dashboard, history and reports consistent.
 */
data class FinanceData(
    val settings: AppSettings,
    val wallets: List<WalletEntity>,
    val categories: List<CategoryEntity>,
    val transactions: List<TransactionEntity>,
    val debts: List<DebtEntity>,
    val payments: List<DebtPaymentEntity>,
    val budgets: List<BudgetEntity>,
    val goals: List<SavingsGoalEntity>,
    val rates: ExchangeRates,
    val products: List<DebtProductEntity> = emptyList(),
) {
    val base: CurrencyCode get() = settings.baseCurrency
    val walletById: Map<Long, WalletEntity> by lazy { wallets.associateBy { it.id } }
    val categoryById: Map<Long, CategoryEntity> by lazy { categories.associateBy { it.id } }
    val debtById: Map<Long, DebtEntity> by lazy { debts.associateBy { it.id } }
    val balances: Map<Long, Long> by lazy {
        FinanceCalculator.walletBalances(wallets, transactions, debts, payments)
    }
    val paidByDebt: Map<Long, Long> by lazy {
        payments.groupBy { it.debtId }.mapValues { (_, ps) -> ps.sumOf { it.amountMinor } }
    }

    val productsByDebt: Map<Long, List<DebtProductEntity>> by lazy { products.groupBy { it.debtId } }

    fun debtSummary(debt: DebtEntity) = com.kasho.app.domain.DebtMath.Summary(debt.originalAmountMinor, paidByDebt[debt.id] ?: 0)

    fun remaining(debt: DebtEntity): Long = FinanceCalculator.remaining(debt, paidByDebt[debt.id] ?: 0)
    val activeWallets: List<WalletEntity> get() = wallets.filter { !it.archived }
}
