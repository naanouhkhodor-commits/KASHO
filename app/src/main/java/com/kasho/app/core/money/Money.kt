package com.kasho.app.core.money

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Exact money helpers. Amounts are always Long minor units (cents, fils, ...).
 * Conversion to/from human-readable decimals goes through BigDecimal only.
 */
object Money {

    /**
     * Lebanese habit: typing "100" for LBP means 100,000 (amounts entered in thousands).
     * Applies only to what the user types and edits; stored values stay exact.
     * Set from the user's setting at app start.
     */
    @Volatile var lbpThousands: Boolean = false

    /** How many stored units one typed unit is worth: 1000 for LBP in thousands, else 1. */
    fun inputFactor(currency: CurrencyCode): Long =
        if (lbpThousands && currency == CurrencyCode.LBP) 1000L else 1L

    /** Converts minor units to a BigDecimal major amount, e.g. 12345 USD -> 123.45. */
    fun toMajor(minor: Long, currency: CurrencyCode): BigDecimal =
        BigDecimal.valueOf(minor, currency.decimals)

    /** Converts a major amount to minor units, rounding HALF_EVEN to the currency precision. */
    fun toMinor(major: BigDecimal, currency: CurrencyCode): Long =
        major.setScale(currency.decimals, RoundingMode.HALF_EVEN).movePointRight(currency.decimals).longValueExact()

    /**
     * Parses user input into minor units. Accepts Western and Arabic-Indic digits,
     * '.', ',' or the Arabic decimal separator '٫', and ignores grouping spaces.
     * Returns null when the input is not a valid non-negative amount or has more
     * fraction digits than the currency allows.
     */
    fun parse(input: String, currency: CurrencyCode): Long? {
        val normalized = normalizeDigits(input)
            .replace("٬", "") // Arabic thousands separator
            .replace(" ", "")
            .replace(" ", "")
            .replace('٫', '.')
            .let { s ->
                // Treat a single comma as decimal separator when no dot is present,
                // otherwise commas are grouping separators.
                if (!s.contains('.') && s.count { it == ',' } == 1 && s.substringAfter(',').length <= 2) {
                    s.replace(',', '.')
                } else {
                    s.replace(",", "")
                }
            }
        if (normalized.isEmpty()) return null
        if (!normalized.matches(Regex("^\\d+(\\.\\d*)?$|^\\.\\d+$"))) return null
        val value = try {
            BigDecimal(normalized.trimEnd('.').ifEmpty { "0" })
        } catch (e: NumberFormatException) {
            return null
        }
        if (value.signum() < 0) return null
        val factor = inputFactor(currency)
        if (factor != 1L) return parseScaled(value.multiply(BigDecimal.valueOf(factor)), currency)
        if (value.stripTrailingZeros().scale() > currency.decimals) return null
        return try {
            value.setScale(currency.decimals, RoundingMode.UNNECESSARY).movePointRight(currency.decimals).longValueExact()
        } catch (e: ArithmeticException) {
            null
        }
    }

    private fun parseScaled(value: BigDecimal, currency: CurrencyCode): Long? {
        if (value.stripTrailingZeros().scale() > currency.decimals) return null
        return try {
            value.setScale(currency.decimals, RoundingMode.UNNECESSARY).movePointRight(currency.decimals).longValueExact()
        } catch (e: ArithmeticException) {
            null
        }
    }

    /** Plain editable representation (no grouping), e.g. "1234.5" for an input field. */
    fun toPlainInput(minor: Long, currency: CurrencyCode): String =
        toMajor(minor, currency).divide(BigDecimal.valueOf(inputFactor(currency))).stripTrailingZeros().let {
            if (it.scale() < 0) it.setScale(0) else it
        }.toPlainString()

    fun normalizeDigits(input: String): String = buildString(input.length) {
        for (c in input) {
            append(
                when (c) {
                    in '٠'..'٩' -> '0' + (c - '٠')
                    in '۰'..'۹' -> '0' + (c - '۰')
                    else -> c
                }
            )
        }
    }
}
