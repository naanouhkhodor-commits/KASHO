package com.kasho.app.core.money

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * Manual exchange rates.
 *
 * Each currency stores its value expressed in an arbitrary, fixed reference unit
 * (USD at install time). Converting A -> B is `amount * value(A) / value(B)`, so the
 * reference never matters and changing the base currency never rewrites rates.
 *
 * Missing rates are never assumed to be 1:1: [convert] returns null instead and the
 * caller must surface the missing currency to the user.
 */
class ExchangeRates(private val values: Map<CurrencyCode, BigDecimal>) {

    fun has(currency: CurrencyCode): Boolean = values[currency]?.signum() == 1

    fun valueOf(currency: CurrencyCode): BigDecimal? = values[currency]?.takeIf { it.signum() == 1 }

    /** Rate "1 [from] = x [to]" or null when a rate is missing. */
    fun rate(from: CurrencyCode, to: CurrencyCode): BigDecimal? {
        if (from == to) return BigDecimal.ONE
        val a = valueOf(from) ?: return null
        val b = valueOf(to) ?: return null
        // Cross rates come from two reference values; round away the division residue
        // (e.g. 89500.000000000000003 -> 89500). 12 significant digits exceed any real quote.
        return a.divide(b, MC).round(RATE_MC).stripTrailingZeros()
    }

    /** Converts minor units between currencies, rounding HALF_EVEN to the target precision. */
    fun convert(minor: Long, from: CurrencyCode, to: CurrencyCode): Long? {
        if (from == to) return minor
        val r = rate(from, to) ?: return null
        val major = Money.toMajor(minor, from).multiply(r, MC)
        return Money.toMinor(major, to)
    }

    /**
     * Sums amounts grouped by currency into [target]. Per-currency sums are exact
     * Long additions; each currency total is converted exactly once.
     */
    fun sumInto(amounts: Map<CurrencyCode, Long>, target: CurrencyCode): Converted {
        var total = 0L
        val missing = mutableSetOf<CurrencyCode>()
        for ((cur, minor) in amounts) {
            if (minor == 0L) continue
            val c = convert(minor, cur, target)
            if (c == null) missing += cur else total = Math.addExact(total, c)
        }
        return Converted(total, missing)
    }

    /** Returns new rates where "1 [currency] = [rateInBase] [base]". */
    fun withRate(currency: CurrencyCode, base: CurrencyCode, rateInBase: BigDecimal): ExchangeRates {
        require(rateInBase.signum() == 1) { "rate must be positive" }
        if (currency == base) return this
        val baseValue = valueOf(base) ?: BigDecimal.ONE
        val newValues = values.toMutableMap()
        if (valueOf(base) == null) newValues[base] = BigDecimal.ONE
        newValues[currency] = rateInBase.multiply(baseValue, MC)
        return ExchangeRates(newValues)
    }

    fun asMap(): Map<CurrencyCode, BigDecimal> = values

    data class Converted(val amount: Long, val missing: Set<CurrencyCode>)

    companion object {
        val MC: MathContext = MathContext(20, RoundingMode.HALF_EVEN)
        val RATE_MC: MathContext = MathContext(12, RoundingMode.HALF_EVEN)

        /**
         * Rates of currencies with a fixed official peg to USD (reference = USD).
         * Floating currencies are intentionally left unset so the user enters real values.
         */
        val PEGGED_DEFAULTS: Map<CurrencyCode, BigDecimal> = mapOf(
            CurrencyCode.USD to BigDecimal.ONE,
            CurrencyCode.SAR to BigDecimal.ONE.divide(BigDecimal("3.75"), MC),
            CurrencyCode.AED to BigDecimal.ONE.divide(BigDecimal("3.6725"), MC),
            CurrencyCode.QAR to BigDecimal.ONE.divide(BigDecimal("3.64"), MC),
            CurrencyCode.BHD to BigDecimal.ONE.divide(BigDecimal("0.376"), MC),
            CurrencyCode.OMR to BigDecimal.ONE.divide(BigDecimal("0.3845"), MC),
            CurrencyCode.JOD to BigDecimal.ONE.divide(BigDecimal("0.709"), MC),
            CurrencyCode.LBP to BigDecimal.ONE.divide(BigDecimal("89500"), MC),
        )
    }
}
