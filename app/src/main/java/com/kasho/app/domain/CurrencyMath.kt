package com.kasho.app.domain

import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.core.money.ExchangeRates
import com.kasho.app.core.money.Money
import com.kasho.app.data.db.entity.DebtEntity
import com.kasho.app.data.db.entity.DebtPaymentEntity
import com.kasho.app.data.db.entity.TransactionEntity
import java.math.BigDecimal

/** The user's two display currencies. [secondary] is optional (single-currency mode). */
data class CurrencyPair(val primary: CurrencyCode, val secondary: CurrencyCode?)

/**
 * Exchange rates frozen at the moment a record is saved: "1 [from] = [baseRate] [base]" and
 * "1 [from] = [secondRate] [second]". Rates are exact BigDecimals (stored as plain strings).
 */
data class RateSnapshot(
    val from: CurrencyCode,
    val base: CurrencyCode?,
    val baseRate: BigDecimal?,
    val second: CurrencyCode?,
    val secondRate: BigDecimal?,
)

object CurrencyMath {

    /** Snapshot of today's manual rates from [from] into the user's primary and secondary currencies. */
    fun snapshot(from: CurrencyCode, pair: CurrencyPair, rates: ExchangeRates): RateSnapshot {
        val baseRate = rates.rate(from, pair.primary)
        val secondRate = pair.secondary?.let { rates.rate(from, it) }
        return RateSnapshot(
            from = from,
            base = if (baseRate != null) pair.primary else null,
            baseRate = baseRate,
            second = if (secondRate != null) pair.secondary else null,
            secondRate = secondRate,
        )
    }

    /** minor(from) × rate -> minor(to), rounded HALF_EVEN once, to the target currency precision. */
    fun convertWithRate(minor: Long, from: CurrencyCode, rate: BigDecimal, to: CurrencyCode): Long {
        if (from == to) return minor
        return Money.toMinor(Money.toMajor(minor, from).multiply(rate, ExchangeRates.MC), to)
    }

    fun parseRate(s: String?): BigDecimal? = s?.toBigDecimalOrNull()?.takeIf { it.signum() > 0 }

    fun rateString(r: BigDecimal?): String? = r?.stripTrailingZeros()?.toPlainString()

    /** Applies a snapshot to a transaction (amounts are computed once, from the frozen rates). */
    fun withSnapshot(t: TransactionEntity, s: RateSnapshot): TransactionEntity = t.copy(
        baseCurrency = s.base,
        baseRate = rateString(s.baseRate),
        baseAmountMinor = if (s.base != null && s.baseRate != null) convertWithRate(t.amountMinor, t.currency, s.baseRate, s.base) else null,
        secondCurrency = s.second,
        secondRate = rateString(s.secondRate),
        secondAmountMinor = if (s.second != null && s.secondRate != null) convertWithRate(t.amountMinor, t.currency, s.secondRate, s.second) else null,
    )

    /** Same frozen rates, new amount (used when the amount of an existing record is corrected). */
    fun reapply(t: TransactionEntity): TransactionEntity = t.copy(
        baseAmountMinor = parseRate(t.baseRate)?.let { r -> t.baseCurrency?.let { convertWithRate(t.amountMinor, t.currency, r, it) } },
        secondAmountMinor = parseRate(t.secondRate)?.let { r -> t.secondCurrency?.let { convertWithRate(t.amountMinor, t.currency, r, it) } },
    )

    fun withSnapshot(d: DebtEntity, s: RateSnapshot): DebtEntity =
        d.copy(baseCurrency = s.base, baseRate = rateString(s.baseRate), secondCurrency = s.second, secondRate = rateString(s.secondRate))

    fun withSnapshot(p: DebtPaymentEntity, s: RateSnapshot): DebtPaymentEntity =
        p.copy(baseCurrency = s.base, baseRate = rateString(s.baseRate), secondCurrency = s.second, secondRate = rateString(s.secondRate))

    /**
     * An amount of [from] money expressed in [target], preferring a frozen snapshot rate and only
     * falling back to today's rates when no snapshot covers [target]. Returns null when no rate exists.
     */
    fun convert(
        minor: Long,
        from: CurrencyCode,
        target: CurrencyCode,
        snapBase: CurrencyCode?,
        snapBaseRate: String?,
        snapSecond: CurrencyCode?,
        snapSecondRate: String?,
        rates: ExchangeRates,
    ): Long? {
        if (from == target) return minor
        if (snapBase == target) parseRate(snapBaseRate)?.let { return convertWithRate(minor, from, it, target) }
        if (snapSecond == target) parseRate(snapSecondRate)?.let { return convertWithRate(minor, from, it, target) }
        return rates.convert(minor, from, target)
    }

    /** The frozen rate used for [target], or today's rate as fallback (for showing "1 X = r Y"). */
    fun rateUsed(from: CurrencyCode, target: CurrencyCode, snapBase: CurrencyCode?, snapBaseRate: String?, snapSecond: CurrencyCode?, snapSecondRate: String?, rates: ExchangeRates): BigDecimal? {
        if (from == target) return BigDecimal.ONE
        if (snapBase == target) parseRate(snapBaseRate)?.let { return it }
        if (snapSecond == target) parseRate(snapSecondRate)?.let { return it }
        return rates.rate(from, target)
    }
}

/**
 * Converts records into a report currency using each record's frozen rates
 * (fallback: today's rates for records without a matching snapshot).
 */
class SnapshotConverter(private val rates: ExchangeRates) {
    fun tx(t: TransactionEntity, target: CurrencyCode): Long? = when {
        t.currency == target -> t.amountMinor
        t.baseCurrency == target && t.baseAmountMinor != null -> t.baseAmountMinor
        t.secondCurrency == target && t.secondAmountMinor != null -> t.secondAmountMinor
        else -> rates.convert(t.amountMinor, t.currency, target)
    }

    fun debt(d: DebtEntity, minor: Long, target: CurrencyCode): Long? =
        CurrencyMath.convert(minor, d.currency, target, d.baseCurrency, d.baseRate, d.secondCurrency, d.secondRate, rates)

    fun payment(p: DebtPaymentEntity, debtCurrency: CurrencyCode, target: CurrencyCode): Long? =
        CurrencyMath.convert(p.amountMinor, debtCurrency, target, p.baseCurrency, p.baseRate, p.secondCurrency, p.secondRate, rates)
}
