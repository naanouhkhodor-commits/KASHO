package com.kasho.app.domain

import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.core.money.Money
import java.math.BigDecimal
import java.math.RoundingMode

/** Exact product-line arithmetic for debts. Quantities are stored in thousandths. */
object DebtMath {
    const val QTY_SCALE = 1000L

    /** Line total = quantity × unit price, rounded HALF_EVEN to the currency precision. */
    fun lineTotal(quantityMilli: Long, unitPriceMinor: Long, currency: CurrencyCode): Long {
        val qty = BigDecimal.valueOf(quantityMilli, 3)
        val unit = Money.toMajor(unitPriceMinor, currency)
        return Money.toMinor(unit.multiply(qty), currency)
    }

    /** Parses "2", "1.5", "٢", "0,25" into thousandths; null if invalid, zero/negative or > 3 decimals. */
    fun parseQuantity(input: String): Long? {
        val s = Money.normalizeDigits(input).trim().replace('٫', '.').replace(',', '.')
        if (!s.matches(Regex("^\\d+(\\.\\d{0,3})?$|^\\.\\d{1,3}$"))) return null
        val v = s.trimEnd('.').ifEmpty { return null }.toBigDecimalOrNull() ?: return null
        if (v.signum() <= 0) return null
        return try {
            v.setScale(3, RoundingMode.UNNECESSARY).movePointRight(3).longValueExact()
        } catch (e: ArithmeticException) {
            null
        }
    }

    fun formatQuantity(quantityMilli: Long): String =
        BigDecimal.valueOf(quantityMilli, 3).stripTrailingZeros().let { if (it.scale() < 0) it.setScale(0) else it }.toPlainString()

    /** Paid / remaining / status of one debt — the only place these are computed. */
    data class Summary(val total: Long, val paid: Long) {
        val remaining: Long get() = (total - paid).coerceAtLeast(0)
        val isSettled: Boolean get() = total > 0 && remaining == 0L
        val fraction: Float get() = if (total <= 0) 0f else (paid.toFloat() / total).coerceIn(0f, 1f)
    }

    enum class Status { OPEN, PARTIAL, SETTLED, OVERDUE }

    fun status(summary: Summary, dueDate: Long?, now: Long): Status = when {
        summary.isSettled -> Status.SETTLED
        dueDate != null && dueDate < now -> Status.OVERDUE
        summary.paid > 0 -> Status.PARTIAL
        else -> Status.OPEN
    }
}
