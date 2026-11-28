package com.kasho.app.data.repository

import androidx.room.withTransaction
import com.kasho.app.core.money.ExchangeRates
import com.kasho.app.data.db.KashoDatabase
import com.kasho.app.domain.CurrencyMath
import com.kasho.app.domain.CurrencyPair
import com.kasho.app.domain.RateSnapshot

/**
 * Fills EMPTY exchange-rate snapshot slots with today's rates, once:
 *  - records saved before dual currency existed (DB < v3) get their primary/secondary rates,
 *  - when a secondary currency is chosen later, older records get a secondary rate.
 * A slot that is already filled is never overwritten, so frozen history never changes.
 * Records whose currency has no rate yet stay empty and are retried next time.
 */
object SnapshotBackfill {
    /** Merge: keep existing slots, fill only the empty ones from [fresh]. */
    private fun merge(base: Any?, second: Any?, fresh: RateSnapshot): RateSnapshot = RateSnapshot(
        from = fresh.from,
        base = if (base == null) fresh.base else null,
        baseRate = if (base == null) fresh.baseRate else null,
        second = if (second == null) fresh.second else null,
        secondRate = if (second == null) fresh.secondRate else null,
    )

    suspend fun run(db: KashoDatabase, pair: CurrencyPair, rates: ExchangeRates): Int = db.withTransaction {
        var count = 0
        val txs = db.transactionDao().withoutSnapshot().mapNotNull { t ->
            val m = merge(t.baseCurrency, t.secondCurrency, CurrencyMath.snapshot(t.currency, pair, rates))
            if (m.base == null && m.second == null) return@mapNotNull null
            val filled = CurrencyMath.withSnapshot(t, m)
            t.copy(
                baseCurrency = t.baseCurrency ?: filled.baseCurrency,
                baseRate = t.baseRate ?: filled.baseRate,
                baseAmountMinor = t.baseAmountMinor ?: filled.baseAmountMinor,
                secondCurrency = t.secondCurrency ?: filled.secondCurrency,
                secondRate = t.secondRate ?: filled.secondRate,
                secondAmountMinor = t.secondAmountMinor ?: filled.secondAmountMinor,
            )
        }
        if (txs.isNotEmpty()) db.transactionDao().updateAll(txs)
        count += txs.size

        val debts = db.debtDao().debtsWithoutSnapshot().mapNotNull { d ->
            val m = merge(d.baseCurrency, d.secondCurrency, CurrencyMath.snapshot(d.currency, pair, rates))
            if (m.base == null && m.second == null) return@mapNotNull null
            d.copy(
                baseCurrency = d.baseCurrency ?: m.base,
                baseRate = d.baseRate ?: CurrencyMath.rateString(m.baseRate),
                secondCurrency = d.secondCurrency ?: m.second,
                secondRate = d.secondRate ?: CurrencyMath.rateString(m.secondRate),
            )
        }
        if (debts.isNotEmpty()) db.debtDao().updateDebts(debts)
        count += debts.size

        val debtCurrency = db.debtDao().getAll().associate { it.id to it.currency }
        val payments = db.debtDao().paymentsWithoutSnapshot().mapNotNull { p ->
            val cur = debtCurrency[p.debtId] ?: return@mapNotNull null
            val m = merge(p.baseCurrency, p.secondCurrency, CurrencyMath.snapshot(cur, pair, rates))
            if (m.base == null && m.second == null) return@mapNotNull null
            p.copy(
                baseCurrency = p.baseCurrency ?: m.base,
                baseRate = p.baseRate ?: CurrencyMath.rateString(m.baseRate),
                secondCurrency = p.secondCurrency ?: m.second,
                secondRate = p.secondRate ?: CurrencyMath.rateString(m.secondRate),
            )
        }
        if (payments.isNotEmpty()) db.debtDao().updatePayments(payments)
        count + payments.size
    }
}
