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
import com.kasho.app.data.db.entity.DebtProductEntity
import com.kasho.app.domain.CurrencyMath
import com.kasho.app.domain.CurrencyPair
import com.kasho.app.domain.DebtMath
import com.kasho.app.data.db.entity.ExchangeRateEntity
import com.kasho.app.data.db.entity.SavingsGoalEntity
import com.kasho.app.data.db.entity.TransactionEntity
import com.kasho.app.data.db.entity.TransactionType
import com.kasho.app.data.db.entity.WalletEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.math.BigDecimal

/** Supplies the user's primary/secondary currencies when a record is saved. */
fun interface CurrencyPairProvider { suspend fun get(): CurrencyPair }

val DefaultPair = CurrencyPairProvider { CurrencyPair(CurrencyCode.USD, null) }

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
    private val pair: CurrencyPairProvider = DefaultPair,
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
        val snapped = freeze(entity, existing)
        if (existing == null) dao.insert(snapped) else { dao.update(snapped); id }
    }

    /**
     * Exchange rates are frozen once per record: a new record (or a record whose currency changed)
     * takes today's rates; correcting the amount keeps the original rates.
     */
    private suspend fun freeze(entity: TransactionEntity, existing: TransactionEntity?): TransactionEntity {
        return if (existing != null && existing.currency == entity.currency && existing.baseCurrency != null) {
            CurrencyMath.reapply(
                entity.copy(
                    baseCurrency = existing.baseCurrency, baseRate = existing.baseRate,
                    secondCurrency = existing.secondCurrency, secondRate = existing.secondRate,
                ),
            )
        } else {
            CurrencyMath.withSnapshot(entity, CurrencyMath.snapshot(entity.currency, pair.get(), rates.current()))
        }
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
        val snapped = freeze(entity, existing)
        if (existing == null) dao.insert(snapped) else { dao.update(snapped); id }
    }

    suspend fun delete(id: Long) = dao.delete(id)

    private suspend fun convertOrThrow(amount: Long, from: CurrencyCode, to: CurrencyCode): Long =
        rates.current().convert(amount, from, to) ?: throw KashoError.MissingRate(if (rates.current().has(from)) to else from)
}

/** A product line as entered by the user (before it belongs to a saved debt). */
/** [date]: the day the product was taken (start-of-day millis); null = the debt's date (or unchanged on edit). */
data class ProductInput(val name: String, val quantityMilli: Long, val unitPriceMinor: Long, val date: Long? = null)

class DebtRepository(
    private val db: KashoDatabase,
    private val rates: RateRepository,
    private val clock: Clock = SystemClock,
    private val pair: CurrencyPairProvider = DefaultPair,
) {
    private val dao = db.debtDao()
    val debts: Flow<List<DebtEntity>> = dao.observeAll()
    val payments: Flow<List<DebtPaymentEntity>> = dao.observeAllPayments()
    val products: Flow<List<DebtProductEntity>> = dao.observeAllProducts()

    suspend fun get(id: Long) = dao.get(id)
    suspend fun paymentsFor(id: Long) = dao.paymentsFor(id)
    suspend fun productsFor(id: Long) = dao.productsFor(id)

    /** Creates a debt from its products. The debt total is the sum of the product lines. */
    suspend fun createDebt(debt: DebtEntity, products: List<ProductInput>): Long = db.withTransaction {
        if (debt.personName.isBlank()) throw KashoError.NameRequired
        if (products.isEmpty()) throw KashoError.ProductRequired
        val lines = products.map { validate(it, debt.currency) }
        val total = lines.fold(0L) { acc, l -> Math.addExact(acc, l.second) }
        if (total <= 0) throw KashoError.AmountRequired
        val now = clock.now()
        val id = dao.insert(
            CurrencyMath.withSnapshot(
                clean(debt).copy(
                    id = 0,
                    originalAmountMinor = total,
                    walletAmountMinor = walletAmountFor(debt.walletId, total, debt.currency),
                    createdAt = now,
                    updatedAt = now,
                ),
                CurrencyMath.snapshot(debt.currency, pair.get(), rates.current()),
            ),
        )
        lines.forEachIndexed { i, (p, lineTotal) ->
            dao.insertProduct(
                DebtProductEntity(
                    debtId = id, productName = p.name.trim(), quantityMilli = p.quantityMilli,
                    unitPriceMinor = p.unitPriceMinor, totalPriceMinor = lineTotal, sortOrder = i, createdAt = now,
                    date = p.date ?: debt.date,
                ),
            )
        }
        id
    }

    /** Edits the debt details (person, side, dates, wallet, currency, note). Products are edited separately. */
    suspend fun updateDebtInfo(debt: DebtEntity) = db.withTransaction {
        if (debt.personName.isBlank()) throw KashoError.NameRequired
        val existing = dao.get(debt.id) ?: throw KashoError.NotFound
        val total = dao.productsTotal(debt.id)
        val walletAmount = if (existing.walletId == debt.walletId && existing.currency == debt.currency &&
            existing.originalAmountMinor == total && existing.walletAmountMinor != null
        ) {
            existing.walletAmountMinor
        } else {
            walletAmountFor(debt.walletId, total, debt.currency)
        }
        val updated = clean(debt).copy(
            originalAmountMinor = total,
            walletAmountMinor = walletAmount,
            createdAt = existing.createdAt,
            updatedAt = clock.now(),
        )
        // Keep the debt's frozen rates unless its currency changed.
        dao.update(
            if (existing.currency == debt.currency && existing.baseCurrency != null) {
                updated.copy(
                    baseCurrency = existing.baseCurrency, baseRate = existing.baseRate,
                    secondCurrency = existing.secondCurrency, secondRate = existing.secondRate,
                )
            } else {
                CurrencyMath.withSnapshot(updated, CurrencyMath.snapshot(debt.currency, pair.get(), rates.current()))
            },
        )
    }

    suspend fun addProduct(debtId: Long, input: ProductInput): Long = db.withTransaction {
        val debt = dao.get(debtId) ?: throw KashoError.NotFound
        val (p, lineTotal) = validate(input, debt.currency)
        val id = dao.insertProduct(
            DebtProductEntity(
                debtId = debtId, productName = p.name.trim(), quantityMilli = p.quantityMilli,
                unitPriceMinor = p.unitPriceMinor, totalPriceMinor = lineTotal,
                sortOrder = dao.maxProductOrder(debtId) + 1, createdAt = clock.now(),
                date = p.date ?: debt.date,
            ),
        )
        recalculate(debt)
        id
    }

    suspend fun updateProduct(productId: Long, input: ProductInput) = db.withTransaction {
        val product = dao.getProduct(productId) ?: throw KashoError.NotFound
        val debt = dao.get(product.debtId) ?: throw KashoError.NotFound
        val (p, lineTotal) = validate(input, debt.currency)
        dao.updateProduct(
            product.copy(
                productName = p.name.trim(), quantityMilli = p.quantityMilli, unitPriceMinor = p.unitPriceMinor,
                totalPriceMinor = lineTotal, date = p.date ?: product.date,
            ),
        )
        recalculate(debt)
    }

    /** Deletes one product. A debt keeps at least one product: delete the debt instead. */
    suspend fun deleteProduct(productId: Long) = db.withTransaction {
        val product = dao.getProduct(productId) ?: throw KashoError.NotFound
        val debt = dao.get(product.debtId) ?: throw KashoError.NotFound
        if (dao.productsFor(debt.id).size <= 1) throw KashoError.LastProduct
        dao.deleteProduct(productId)
        recalculate(debt)
    }

    /** Re-derives the debt total from its products; the total may never fall below what was paid. */
    private suspend fun recalculate(debt: DebtEntity) {
        val total = dao.productsTotal(debt.id)
        if (total <= 0) throw KashoError.AmountRequired
        if (total < dao.paidTotal(debt.id)) throw KashoError.OriginalBelowPaid
        dao.update(
            debt.copy(
                originalAmountMinor = total,
                walletAmountMinor = walletAmountFor(debt.walletId, total, debt.currency),
                updatedAt = clock.now(),
            ),
        )
    }

    /** Records a partial (or full) payment. Rejects payments larger than the remaining amount. */
    suspend fun addPayment(debtId: Long, amountMinor: Long, walletId: Long?, date: Long, note: String?, method: String? = null): Long =
        db.withTransaction {
            if (amountMinor <= 0) throw KashoError.AmountRequired
            val debt = dao.get(debtId) ?: throw KashoError.NotFound
            val remaining = debt.originalAmountMinor - dao.paidTotal(debtId)
            if (remaining <= 0) throw KashoError.DebtSettled
            if (amountMinor > remaining) throw KashoError.PaymentExceedsRemaining
            dao.insertPayment(
                CurrencyMath.withSnapshot(
                    DebtPaymentEntity(
                        debtId = debtId,
                        amountMinor = amountMinor,
                        walletId = walletId,
                        walletAmountMinor = walletAmountFor(walletId, amountMinor, debt.currency),
                        date = date,
                        note = note?.trim()?.ifBlank { null },
                        createdAt = clock.now(),
                        method = method,
                    ),
                    CurrencyMath.snapshot(debt.currency, pair.get(), rates.current()),
                ),
            )
        }

    /** Edits a payment; the new amount may use what this payment already covered. */
    suspend fun updatePayment(paymentId: Long, amountMinor: Long, date: Long, note: String?, method: String? = null) = db.withTransaction {
        if (amountMinor <= 0) throw KashoError.AmountRequired
        val p = dao.getPayment(paymentId) ?: throw KashoError.NotFound
        val debt = dao.get(p.debtId) ?: throw KashoError.NotFound
        val available = debt.originalAmountMinor - dao.paidTotal(debt.id) + p.amountMinor
        if (amountMinor > available) throw KashoError.PaymentExceedsRemaining
        val walletAmount = if (amountMinor == p.amountMinor) p.walletAmountMinor else walletAmountFor(p.walletId, amountMinor, debt.currency)
        dao.updatePayment(paymentId, amountMinor, walletAmount, date, note?.trim()?.ifBlank { null }, method ?: p.method)
    }

    /** Pays the full remaining amount. */
    suspend fun settle(debtId: Long, walletId: Long?, date: Long, method: String? = null): Long = db.withTransaction {
        val debt = dao.get(debtId) ?: throw KashoError.NotFound
        val remaining = debt.originalAmountMinor - dao.paidTotal(debtId)
        if (remaining <= 0) throw KashoError.DebtSettled
        addPayment(debtId, remaining, walletId, date, null, method)
    }

    suspend fun deletePayment(id: Long) = dao.deletePayment(id)

    /** Deletes a debt and (by cascade) all its products and payments. */
    suspend fun deleteDebt(id: Long) = dao.delete(id)

    private fun clean(d: DebtEntity) = d.copy(
        personName = d.personName.trim(),
        phone = d.phone?.trim()?.ifBlank { null },
        note = d.note?.trim()?.ifBlank { null },
    )

    private fun validate(p: ProductInput, currency: CurrencyCode): Pair<ProductInput, Long> {
        if (p.name.isBlank()) throw KashoError.NameRequired
        if (p.quantityMilli <= 0) throw KashoError.QuantityRequired
        if (p.unitPriceMinor <= 0) throw KashoError.AmountRequired
        val total = try {
            DebtMath.lineTotal(p.quantityMilli, p.unitPriceMinor, currency)
        } catch (e: ArithmeticException) {
            throw KashoError.Overflow
        }
        if (total <= 0) throw KashoError.AmountRequired
        return p to total
    }

    private suspend fun walletAmountFor(walletId: Long?, amount: Long, currency: CurrencyCode): Long? {
        if (walletId == null) return null
        val wallet = db.walletDao().get(walletId) ?: throw KashoError.WalletRequired
        val r = rates.current()
        return r.convert(amount, currency, wallet.currency) ?: throw KashoError.MissingRate(if (r.has(currency)) wallet.currency else currency)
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
