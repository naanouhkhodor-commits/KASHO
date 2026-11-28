package com.kasho.app.data.repository

import androidx.room.withTransaction
import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.core.money.ExchangeRates
import com.kasho.app.data.db.KashoDatabase
import com.kasho.app.data.db.entity.BudgetEntity
import com.kasho.app.data.db.entity.CategoryEntity
import com.kasho.app.data.db.entity.CategoryType
import com.kasho.app.data.db.entity.DebtEntity
import com.kasho.app.data.db.entity.DebtPaymentEntity
import com.kasho.app.data.db.entity.ExchangeRateEntity
import com.kasho.app.data.db.entity.SavingsGoalEntity
import com.kasho.app.data.db.entity.TransactionEntity
import com.kasho.app.data.db.entity.TransactionType
import com.kasho.app.data.db.entity.WalletEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.math.BigDecimal

/** Clock indirection so tests are deterministic. */
fun interface Clock { fun now(): Long }

val SystemClock = Clock { System.currentTimeMillis() }

class RateRepository(private val db: KashoDatabase, private val clock: Clock = SystemClock) {
    private val dao = db.rateDao()

    val rates: Flow<ExchangeRates> = dao.observeAll().map { toRates(it) }
    val entries: Flow<List<ExchangeRateEntity>> = dao.observeAll()

    suspend fun current(): ExchangeRates = toRates(dao.getAll())

    /** Sets "1 [currency] = [rateInBase] [base]". */
    suspend fun setRate(currency: CurrencyCode, base: CurrencyCode, rateInBase: BigDecimal) {
        if (rateInBase.signum() <= 0) throw KashoError.AmountRequired
        db.withTransaction {
            val updated = current().withRate(currency, base, rateInBase)
            val now = clock.now()
            val changed = listOfNotNull(currency, base).mapNotNull { c ->
                updated.valueOf(c)?.let { ExchangeRateEntity(c, it.toPlainString(), now) }
            }
            dao.upsertAll(changed)
        }
    }

    suspend fun clearRate(currency: CurrencyCode) = dao.delete(currency.name)

    companion object {
        fun toRates(list: List<ExchangeRateEntity>): ExchangeRates =
            ExchangeRates(list.mapNotNull { e -> e.valueInReference.toBigDecimalOrNull()?.let { e.currency to it } }.toMap())
    }
}

class WalletRepository(private val db: KashoDatabase, private val clock: Clock = SystemClock) {
    private val dao = db.walletDao()
    val wallets: Flow<List<WalletEntity>> = dao.observeAll()

    suspend fun get(id: Long) = dao.get(id)
    suspend fun count() = dao.count()

    suspend fun save(wallet: WalletEntity): Long {
        if (wallet.name.isBlank()) throw KashoError.NameRequired
        val clean = wallet.copy(name = wallet.name.trim())
        return if (clean.id == 0L) {
            dao.insert(clean.copy(createdAt = clock.now()))
        } else {
            val existing = dao.get(clean.id) ?: throw KashoError.NotFound
            // Changing currency of a wallet that has records would corrupt stored wallet amounts.
            if (existing.currency != clean.currency && isInUse(clean.id)) throw KashoError.WalletInUse
            dao.update(clean.copy(createdAt = existing.createdAt)); clean.id
        }
    }

    suspend fun isInUse(id: Long): Boolean =
        db.transactionDao().countForWallet(id) > 0 ||
            db.debtDao().countForWallet(id) > 0 ||
            db.debtDao().countPaymentsForWallet(id) > 0

    /** Deletes an unused wallet. Wallets with records must be archived instead. */
    suspend fun delete(id: Long) = db.withTransaction {
        val w = dao.get(id) ?: throw KashoError.NotFound
        if (isInUse(id)) throw KashoError.WalletInUse
        if (dao.getAll().count { !it.archived } <= 1 && !w.archived) throw KashoError.LastWallet
        dao.delete(w)
    }

    suspend fun setArchived(id: Long, archived: Boolean) = db.withTransaction {
        val w = dao.get(id) ?: throw KashoError.NotFound
        if (archived && dao.getAll().count { !it.archived } <= 1) throw KashoError.LastWallet
        dao.update(w.copy(archived = archived))
    }
}

class CategoryRepository(private val db: KashoDatabase) {
    private val dao = db.categoryDao()
    val categories: Flow<List<CategoryEntity>> = dao.observeAll()

    suspend fun save(category: CategoryEntity): Long {
        if (category.defaultKey == null && category.name.isNullOrBlank()) throw KashoError.NameRequired
        val clean = category.copy(name = category.name?.trim()?.ifBlank { null })
        return if (clean.id == 0L) dao.insert(clean) else { dao.update(clean); clean.id }
    }

    /**
     * Deletes a user category. Its transactions move to the built-in "Other" category of
     * the same type so no record is lost; its budget is removed.
     */
    suspend fun delete(id: Long) = db.withTransaction {
        val c = dao.get(id) ?: throw KashoError.NotFound
        if (c.defaultKey == "other") throw KashoError.DefaultCategory
        val other = dao.getOther(c.type.name) ?: throw KashoError.NotFound
        db.transactionDao().reassignCategory(c.id, other.id)
        db.budgetDao().deleteForCategory(c.id)
        dao.delete(c)
    }
}

class TransactionRepository(
    private val db: KashoDatabase,
    private val rates: RateRepository,
    private val clock: Clock = SystemClock,
) {
    private val dao = db.transactionDao()
    val transactions: Flow<List<TransactionEntity>> = dao.observeAll()

    suspend fun get(id: Long) = dao.get(id)

    /** Saves an expense or income. Wallet amount is converted (and frozen) when currencies differ. */
    suspend fun saveEntry(
        id: Long,
        type: TransactionType,
        title: String,
        amountMinor: Long,
        currency: CurrencyCode,
        walletId: Long,
        categoryId: Long?,
        date: Long,
        note: String?,
    ): Long = db.withTransaction {
        require(type != TransactionType.TRANSFER)
        if (amountMinor <= 0) throw KashoError.AmountRequired
        if (title.isBlank()) throw KashoError.NameRequired
        val wallet = db.walletDao().get(walletId) ?: throw KashoError.WalletRequired
        val existing = if (id != 0L) dao.get(id) ?: throw KashoError.NotFound else null
        val walletAmount = if (
            existing != null && existing.amountMinor == amountMinor && existing.currency == currency &&
            existing.walletId == walletId && existing.type == type
        ) {
            existing.walletAmountMinor
        } else {
            convertOrThrow(amountMinor, currency, wallet.currency)
        }
        val now = clock.now()
        val entity = TransactionEntity(
            id = id,
            type = type,
            title = title.trim(),
            amountMinor = amountMinor,
            currency = currency,
            walletId = walletId,
            walletAmountMinor = walletAmount,
            categoryId = categoryId,
            date = date,
            note = note?.trim()?.ifBlank { null },
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
        )
        if (existing == null) dao.insert(entity) else { dao.update(entity); id }
    }

    /**
     * Saves a transfer. [amountMinor] is in the source wallet currency; [toAmountMinor] in the
     * destination wallet currency (equal to amount when both wallets share a currency).
     */
    suspend fun saveTransfer(
        id: Long,
        fromWalletId: Long,
        toWalletId: Long,
        amountMinor: Long,
        toAmountMinor: Long?,
        date: Long,
        note: String?,
        title: String,
    ): Long = db.withTransaction {
        if (fromWalletId == toWalletId) throw KashoError.SameWallet
        if (amountMinor <= 0) throw KashoError.AmountRequired
        val from = db.walletDao().get(fromWalletId) ?: throw KashoError.WalletRequired
        val to = db.walletDao().get(toWalletId) ?: throw KashoError.WalletRequired
        val received = when {
            from.currency == to.currency -> amountMinor
            toAmountMinor != null && toAmountMinor > 0 -> toAmountMinor
            else -> convertOrThrow(amountMinor, from.currency, to.currency)
        }
        val existing = if (id != 0L) dao.get(id) ?: throw KashoError.NotFound else null
        val now = clock.now()
        val entity = TransactionEntity(
            id = id,
            type = TransactionType.TRANSFER,
            title = title,
            amountMinor = amountMinor,
            currency = from.currency,
            walletId = from.id,
            walletAmountMinor = amountMinor,
            toWalletId = to.id,
            toAmountMinor = received,
            categoryId = null,
            date = date,
            note = note?.trim()?.ifBlank { null },
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
        )
        if (existing == null) dao.insert(entity) else { dao.update(entity); id }
    }

    suspend fun delete(id: Long) = dao.delete(id)

    private suspend fun convertOrThrow(amount: Long, from: CurrencyCode, to: CurrencyCode): Long =
        rates.current().convert(amount, from, to) ?: throw KashoError.MissingRate(if (rates.current().has(from)) to else from)
}

class DebtRepository(
    private val db: KashoDatabase,
    private val rates: RateRepository,
    private val clock: Clock = SystemClock,
) {
    private val dao = db.debtDao()
    val debts: Flow<List<DebtEntity>> = dao.observeAll()
    val payments: Flow<List<DebtPaymentEntity>> = dao.observeAllPayments()

    suspend fun get(id: Long) = dao.get(id)
    suspend fun paymentsFor(id: Long) = dao.paymentsFor(id)

    suspend fun saveDebt(debt: DebtEntity): Long = db.withTransaction {
        if (debt.personName.isBlank()) throw KashoError.NameRequired
        if (debt.originalAmountMinor <= 0) throw KashoError.AmountRequired
        val existing = if (debt.id != 0L) dao.get(debt.id) ?: throw KashoError.NotFound else null
        if (existing != null && dao.paidTotal(debt.id) > debt.originalAmountMinor) throw KashoError.OriginalBelowPaid
        val walletAmount = debt.walletId?.let { wid ->
            val wallet = db.walletDao().get(wid) ?: throw KashoError.WalletRequired
            if (existing != null && existing.walletId == wid && existing.currency == debt.currency &&
                existing.originalAmountMinor == debt.originalAmountMinor && existing.walletAmountMinor != null
            ) {
                existing.walletAmountMinor
            } else {
                convertOrThrow(debt.originalAmountMinor, debt.currency, wallet.currency)
            }
        }
        val now = clock.now()
        val entity = debt.copy(
            personName = debt.personName.trim(),
            phone = debt.phone?.trim()?.ifBlank { null },
            note = debt.note?.trim()?.ifBlank { null },
            walletAmountMinor = walletAmount,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
        )
        if (existing == null) dao.insert(entity) else { dao.update(entity); debt.id }
    }

    /** Records a partial (or full) payment. Rejects payments larger than the remaining amount. */
    suspend fun addPayment(debtId: Long, amountMinor: Long, walletId: Long?, date: Long, note: String?): Long =
        db.withTransaction {
            if (amountMinor <= 0) throw KashoError.AmountRequired
            val debt = dao.get(debtId) ?: throw KashoError.NotFound
            val remaining = debt.originalAmountMinor - dao.paidTotal(debtId)
            if (remaining <= 0) throw KashoError.DebtSettled
            if (amountMinor > remaining) throw KashoError.PaymentExceedsRemaining
            val walletAmount = walletId?.let { wid ->
                val wallet = db.walletDao().get(wid) ?: throw KashoError.WalletRequired
                convertOrThrow(amountMinor, debt.currency, wallet.currency)
            }
            dao.insertPayment(
                DebtPaymentEntity(
                    debtId = debtId,
                    amountMinor = amountMinor,
                    walletId = walletId,
                    walletAmountMinor = walletAmount,
                    date = date,
                    note = note?.trim()?.ifBlank { null },
                    createdAt = clock.now(),
                ),
            )
        }

    /** Pays the full remaining amount. */
    suspend fun settle(debtId: Long, walletId: Long?, date: Long): Long = db.withTransaction {
        val debt = dao.get(debtId) ?: throw KashoError.NotFound
        val remaining = debt.originalAmountMinor - dao.paidTotal(debtId)
        if (remaining <= 0) throw KashoError.DebtSettled
        addPayment(debtId, remaining, walletId, date, null)
    }

    suspend fun deletePayment(id: Long) = dao.deletePayment(id)

    /** Deletes a debt and (by cascade) all its payments. */
    suspend fun deleteDebt(id: Long) = dao.delete(id)

    private suspend fun convertOrThrow(amount: Long, from: CurrencyCode, to: CurrencyCode): Long {
        val r = rates.current()
        return r.convert(amount, from, to) ?: throw KashoError.MissingRate(if (r.has(from)) to else from)
    }
}

class BudgetRepository(private val db: KashoDatabase, private val clock: Clock = SystemClock) {
    private val dao = db.budgetDao()
    val budgets: Flow<List<BudgetEntity>> = dao.observeAll()

    /** Creates or replaces the monthly limit for a category (null = overall budget). */
    suspend fun setBudget(categoryId: Long?, amountMinor: Long, currency: CurrencyCode): Long = db.withTransaction {
        if (amountMinor <= 0) throw KashoError.AmountRequired
        val existing = if (categoryId == null) dao.getOverall() else dao.getForCategory(categoryId)
        dao.upsert(
            BudgetEntity(
                id = existing?.id ?: 0,
                categoryId = categoryId,
                amountMinor = amountMinor,
                currency = currency,
                createdAt = existing?.createdAt ?: clock.now(),
            ),
        ).let { if (it == -1L) existing!!.id else it }
    }

    suspend fun delete(id: Long) = dao.delete(id)
}

class GoalRepository(private val db: KashoDatabase, private val clock: Clock = SystemClock) {
    private val dao = db.goalDao()
    val goals: Flow<List<SavingsGoalEntity>> = dao.observeAll()

    suspend fun save(goal: SavingsGoalEntity): Long {
        if (goal.name.isBlank()) throw KashoError.NameRequired
        if (goal.targetMinor <= 0) throw KashoError.AmountRequired
        if (goal.savedMinor < 0) throw KashoError.AmountRequired
        val existing = if (goal.id != 0L) dao.get(goal.id) else null
        return dao.upsert(goal.copy(name = goal.name.trim(), createdAt = existing?.createdAt ?: clock.now()))
            .let { if (it == -1L) goal.id else it }
    }

    /** Adds (positive) or withdraws (negative) money from a goal. Saved amount never goes below zero. */
    suspend fun contribute(id: Long, deltaMinor: Long) = db.withTransaction {
        if (deltaMinor == 0L) throw KashoError.AmountRequired
        val g = dao.get(id) ?: throw KashoError.NotFound
        val newSaved = try { Math.addExact(g.savedMinor, deltaMinor) } catch (e: ArithmeticException) { throw KashoError.Overflow }
        if (newSaved < 0) throw KashoError.PaymentExceedsRemaining
        dao.upsert(g.copy(savedMinor = newSaved))
    }

    suspend fun delete(id: Long) = dao.delete(id)
}
