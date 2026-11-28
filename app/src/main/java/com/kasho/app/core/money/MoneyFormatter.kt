package com.kasho.app.core.money

import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Formats amounts with Western digits and grouping (clearest for finance in both
 * Arabic and English). Output is wrapped in a Unicode LTR isolate so signs and
 * currency codes never get reordered inside RTL text.
 */
object MoneyFormatter {
    private const val LRI = "\u2066"
    private const val PDI = "⁩"

    private fun pattern(decimals: Int, compactFraction: Boolean): DecimalFormat {
        val symbols = DecimalFormatSymbols(Locale.US)
        val p = if (decimals == 0) "#,##0" else "#,##0." + (if (compactFraction) "#" else "0").repeat(decimals)
        return DecimalFormat(p, symbols).apply { isParseBigDecimal = true }
    }

    fun format(
        minor: Long,
        currency: CurrencyCode,
        showSign: Boolean = false,
        compactFraction: Boolean = false,
        displayDecimals: Int? = null,
    ): String {
        val exact: BigDecimal = Money.toMajor(minor, currency)
        // Display-only rounding (e.g. LBP shown without decimals); stored values are never changed.
        val decimals = displayDecimals?.coerceIn(0, 3) ?: currency.decimals
        val major = exact.setScale(decimals, java.math.RoundingMode.HALF_EVEN)
        val number = pattern(decimals, compactFraction).format(major.abs())
        val sign = when {
            minor < 0 -> "-"
            showSign && minor > 0 -> "+"
            else -> ""
        }
        val body = if (currency.symbol != null) "$sign${currency.symbol}$number" else "$sign$number ${currency.name}"
        return LRI + body + PDI
    }

    /** Short form for charts, e.g. 12.5K. */
    fun compact(minor: Long, currency: CurrencyCode): String {
        val v = Money.toMajor(minor, currency).toDouble()
        val abs = kotlin.math.abs(v)
        val s = when {
            abs >= 1_000_000_000 -> String.format(Locale.US, "%.1fB", v / 1_000_000_000)
            abs >= 1_000_000 -> String.format(Locale.US, "%.1fM", v / 1_000_000)
            abs >= 1_000 -> String.format(Locale.US, "%.1fK", v / 1_000)
            else -> String.format(Locale.US, "%.0f", v)
        }
        return LRI + s.replace(".0", "") + PDI
    }

    fun formatRate(rate: BigDecimal): String {
        val df = DecimalFormat("#,##0.######", DecimalFormatSymbols(Locale.US))
        return df.format(rate)
    }
}
