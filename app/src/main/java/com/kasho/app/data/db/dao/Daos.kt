package com.kasho.app.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.kasho.app.data.db.entity.BudgetEntity
import com.kasho.app.data.db.entity.CategoryEntity
import com.kasho.app.data.db.entity.DebtEntity
import com.kasho.app.data.db.entity.DebtPaymentEntity
import com.kasho.app.data.db.entity.DebtProductEntity
import com.kasho.app.data.db.entity.ExchangeRateEntity
import com.kasho.app.data.db.entity.RecurringExpenseEntity
import com.kasho.app.data.db.entity.SavingsGoalEntity
import com.kasho.app.data.db.entity.TransactionEntity
import com.kasho.app.data.db.entity.WalletEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallets ORDER BY archived ASC, sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<WalletEntity>>

    @Query("SELECT * FROM wallets ORDER BY id")
    suspend fun getAll(): List<WalletEntity>

    @Query("SELECT * FROM wallets WHERE id = :id")
    suspend fun get(id: Long): WalletEntity?

    @Insert
    suspend fun insert(wallet: WalletEntity): Long

    @Update
    suspend fun update(wallet: WalletEntity)

    @Delete
    suspend fun delete(wallet: WalletEntity)

    @Query("SELECT COUNT(*) FROM wallets")
    suspend fun count(): Int

    @Insert
    suspend fun insertAll(items: List<WalletEntity>)

    @Query("DELETE FROM wallets")
    suspend fun clear()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY type, sortOrder, id")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY id")
    suspend fun getAll(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun get(id: Long): CategoryEntity?

    @Query("SELECT * FROM categories WHERE type = :type AND defaultKey = 'other' LIMIT 1")
    suspend fun getOther(type: String): CategoryEntity?

    @Insert
    suspend fun insert(category: CategoryEntity): Long

    @Update
    suspend fun update(category: CategoryEntity)

    @Delete
    suspend fun delete(category: CategoryEntity)

    @Insert
    suspend fun insertAll(items: List<CategoryEntity>)

    @Query("DELETE FROM categories")
    suspend fun clear()
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY id")
    suspend fun getAll(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun get(id: Long): TransactionEntity?

    @Insert
    suspend fun insert(tx: TransactionEntity): Long

    @Update
    suspend fun update(tx: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM transactions WHERE baseCurrency IS NULL OR secondCurrency IS NULL")
    suspend fun withoutSnapshot(): List<TransactionEntity>

    @Update
    suspend fun updateAll(items: List<TransactionEntity>)

    @Query("SELECT COUNT(*) FROM transactions WHERE walletId = :walletId OR toWalletId = :walletId")
    suspend fun countForWallet(walletId: Long): Int

    @Query("UPDATE transactions SET categoryId = :toId WHERE categoryId = :fromId")
    suspend fun reassignCategory(fromId: Long, toId: Long)

    @Insert
    suspend fun insertAll(items: List<TransactionEntity>)

    @Query("DELETE FROM transactions")
    suspend fun clear()
}

@Dao
interface DebtDao {
    @Query("SELECT * FROM debts ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<DebtEntity>>

    @Query("SELECT * FROM debts ORDER BY id")
    suspend fun getAll(): List<DebtEntity>

    @Query("SELECT * FROM debts WHERE id = :id")
    suspend fun get(id: Long): DebtEntity?

    @Insert
    suspend fun insert(debt: DebtEntity): Long

    @Update
    suspend fun update(debt: DebtEntity)

    @Query("DELETE FROM debts WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM debt_payments ORDER BY date DESC, id DESC")
    fun observeAllPayments(): Flow<List<DebtPaymentEntity>>

    @Query("SELECT * FROM debt_payments ORDER BY id")
    suspend fun getAllPayments(): List<DebtPaymentEntity>

    @Query("SELECT * FROM debt_payments WHERE debtId = :debtId ORDER BY date DESC, id DESC")
    suspend fun paymentsFor(debtId: Long): List<DebtPaymentEntity>

    @Query("SELECT * FROM debt_payments WHERE id = :id")
    suspend fun getPayment(id: Long): DebtPaymentEntity?

    @Query("SELECT COALESCE(SUM(amountMinor), 0) FROM debt_payments WHERE debtId = :debtId")
    suspend fun paidTotal(debtId: Long): Long

    @Insert
    suspend fun insertPayment(payment: DebtPaymentEntity): Long

    @Query("DELETE FROM debt_payments WHERE id = :id")
    suspend fun deletePayment(id: Long)

    @Query("SELECT * FROM debts WHERE baseCurrency IS NULL OR secondCurrency IS NULL")
    suspend fun debtsWithoutSnapshot(): List<DebtEntity>

    @Query("SELECT * FROM debt_payments WHERE baseCurrency IS NULL OR secondCurrency IS NULL")
    suspend fun paymentsWithoutSnapshot(): List<DebtPaymentEntity>

    @Update
    suspend fun updateDebts(items: List<DebtEntity>)

    @Update
    suspend fun updatePayments(items: List<DebtPaymentEntity>)

    @Query("UPDATE debt_payments SET amountMinor = :amount, walletAmountMinor = :walletAmount, date = :date, note = :note, method = :method WHERE id = :id")
    suspend fun updatePayment(id: Long, amount: Long, walletAmount: Long?, date: Long, note: String?, method: String?)

    // ---- Products ----
    @Query("SELECT * FROM debt_products ORDER BY debtId, sortOrder, id")
    fun observeAllProducts(): Flow<List<DebtProductEntity>>

    @Query("SELECT * FROM debt_products ORDER BY id")
    suspend fun getAllProducts(): List<DebtProductEntity>

    @Query("SELECT * FROM debt_products WHERE debtId = :debtId ORDER BY sortOrder, id")
    suspend fun productsFor(debtId: Long): List<DebtProductEntity>

    @Query("SELECT * FROM debt_products WHERE id = :id")
    suspend fun getProduct(id: Long): DebtProductEntity?

    @Query("SELECT COALESCE(SUM(totalPriceMinor), 0) FROM debt_products WHERE debtId = :debtId")
    suspend fun productsTotal(debtId: Long): Long

    /** Products without a date (old backups) take their debt's date. */
    @Query("UPDATE debt_products SET date = COALESCE((SELECT date FROM debts WHERE debts.id = debt_products.debtId), createdAt) WHERE date = 0")
    suspend fun fillMissingProductDates()

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM debt_products WHERE debtId = :debtId")
    suspend fun maxProductOrder(debtId: Long): Int

    @Insert
    suspend fun insertProduct(product: DebtProductEntity): Long

    @Update
    suspend fun updateProduct(product: DebtProductEntity)

    @Query("DELETE FROM debt_products WHERE id = :id")
    suspend fun deleteProduct(id: Long)

    @Insert
    suspend fun insertAllProducts(items: List<DebtProductEntity>)

    @Query("DELETE FROM debt_products")
    suspend fun clearProducts()

    @Query("SELECT COUNT(*) FROM debts WHERE walletId = :walletId")
    suspend fun countForWallet(walletId: Long): Int

    @Query("SELECT COUNT(*) FROM debt_payments WHERE walletId = :walletId")
    suspend fun countPaymentsForWallet(walletId: Long): Int

    @Insert
    suspend fun insertAll(items: List<DebtEntity>)

    @Insert
    suspend fun insertAllPayments(items: List<DebtPaymentEntity>)

    @Query("DELETE FROM debt_payments")
    suspend fun clearPayments()

    @Query("DELETE FROM debts")
    suspend fun clear()
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets ORDER BY categoryId IS NOT NULL, id")
    fun observeAll(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets ORDER BY id")
    suspend fun getAll(): List<BudgetEntity>

    @Query("SELECT * FROM budgets WHERE categoryId IS NULL LIMIT 1")
    suspend fun getOverall(): BudgetEntity?

    @Query("SELECT * FROM budgets WHERE categoryId = :categoryId LIMIT 1")
    suspend fun getForCategory(categoryId: Long): BudgetEntity?

    @Upsert
    suspend fun upsert(budget: BudgetEntity): Long

    @Query("DELETE FROM budgets WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM budgets WHERE categoryId = :categoryId")
    suspend fun deleteForCategory(categoryId: Long)

    @Insert
    suspend fun insertAll(items: List<BudgetEntity>)

    @Query("DELETE FROM budgets")
    suspend fun clear()
}

@Dao
interface GoalDao {
    @Query("SELECT * FROM savings_goals ORDER BY id DESC")
    fun observeAll(): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_goals ORDER BY id")
    suspend fun getAll(): List<SavingsGoalEntity>

    @Query("SELECT * FROM savings_goals WHERE id = :id")
    suspend fun get(id: Long): SavingsGoalEntity?

    @Upsert
    suspend fun upsert(goal: SavingsGoalEntity): Long

    @Query("DELETE FROM savings_goals WHERE id = :id")
    suspend fun delete(id: Long)

    @Insert
    suspend fun insertAll(items: List<SavingsGoalEntity>)

    @Query("DELETE FROM savings_goals")
    suspend fun clear()
}

@Dao
interface RateDao {
    @Query("SELECT * FROM exchange_rates")
    fun observeAll(): Flow<List<ExchangeRateEntity>>

    @Query("SELECT * FROM exchange_rates")
    suspend fun getAll(): List<ExchangeRateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rate: ExchangeRateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rates: List<ExchangeRateEntity>)

    @Query("DELETE FROM exchange_rates WHERE currency = :currency")
    suspend fun delete(currency: String)

    @Query("DELETE FROM exchange_rates")
    suspend fun clear()
}

@Dao
interface RecurringDao {
    @Query("SELECT * FROM recurring_expenses ORDER BY active DESC, dayOfMonth ASC, id ASC")
    fun observeAll(): Flow<List<RecurringExpenseEntity>>

    @Query("SELECT * FROM recurring_expenses ORDER BY id")
    suspend fun getAll(): List<RecurringExpenseEntity>

    @Query("SELECT * FROM recurring_expenses WHERE id = :id")
    suspend fun get(id: Long): RecurringExpenseEntity?

    @Upsert
    suspend fun upsert(item: RecurringExpenseEntity): Long

    @Query("DELETE FROM recurring_expenses WHERE id = :id")
    suspend fun delete(id: Long)

    @Insert
    suspend fun insertAll(items: List<RecurringExpenseEntity>)

    @Query("DELETE FROM recurring_expenses")
    suspend fun clear()
}
