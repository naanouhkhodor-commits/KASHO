package com.kasho.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.core.money.ExchangeRates
import com.kasho.app.core.money.MoneyFormatter
import com.kasho.app.data.repository.FinanceData
import com.kasho.app.domain.CurrencyMath
import java.math.BigDecimal

/** A converted amount to show under the main one. */
data class OtherAmount(val minor: Long, val currency: CurrencyCode)

/**
 * Dual-currency display rules, shared by every screen.
 *  - Records (expenses, income, debts, payments) convert with the rate frozen when they were saved.
 *  - Current values (balances, remaining totals) convert with today's rate.
 *  - The second line shows the secondary currency; for an amount already in the secondary
 *    currency it shows the primary instead.
 */
class DualDisplay(
    val primary: CurrencyCode,
    val secondary: CurrencyCode?,
    private val rates: ExchangeRates,
    private val secondaryDecimals: Int?,
) {
    val enabled: Boolean get() = secondary != null

    private fun targetFor(currency: CurrencyCode): CurrencyCode? = when {
        secondary == null -> null
        currency != secondary -> secondary
        else -> primary
    }

    /** Converts with today's rate (for balances and other current values). */
    fun current(minor: Long, currency: CurrencyCode): OtherAmount? {
        val target = targetFor(currency) ?: return null
        return rates.convert(minor, currency, target)?.let { OtherAmount(it, target) }
    }

    /** Converts with a record's frozen snapshot (fallback: today's rate). */
    fun frozen(
        minor: Long,
        currency: CurrencyCode,
        base: CurrencyCode?,
        baseRate: String?,
        second: CurrencyCode?,
        secondRate: String?,
    ): OtherAmount? {
        val target = targetFor(currency) ?: return null
        return CurrencyMath.convert(minor, currency, target, base, baseRate, second, secondRate, rates)?.let { OtherAmount(it, target) }
    }

    /** Rate actually used for a record, for the "1 USD = 89,500 LBP" hint. */
    fun frozenRate(currency: CurrencyCode, base: CurrencyCode?, baseRate: String?, second: CurrencyCode?, secondRate: String?): Pair<CurrencyCode, BigDecimal>? {
        val target = targetFor(currency) ?: return null
        return CurrencyMath.rateUsed(currency, target, base, baseRate, second, secondRate, rates)?.let { target to it }
    }

    fun currentRate(currency: CurrencyCode): Pair<CurrencyCode, BigDecimal>? {
        val target = targetFor(currency) ?: return null
        return rates.rate(currency, target)?.let { target to it }
    }

    /** Amount already expressed in a report currency -> the other display currency (today's rate). */
    fun format(o: OtherAmount): String =
        "≈ " + MoneyFormatter.format(o.minor, o.currency, displayDecimals = if (o.currency == secondary) secondaryDecimals else null)

    fun formatPlain(minor: Long, currency: CurrencyCode): String =
        MoneyFormatter.format(minor, currency, displayDecimals = if (currency == secondary) secondaryDecimals else null)

    companion object {
        fun from(d: FinanceData) = DualDisplay(d.base, d.settings.currencyPair.secondary, d.rates, d.settings.secondaryDecimals)

        /** "1 USD = 89,500 LBP" (inverted when the rate is tiny, e.g. LBP -> USD). */
        fun rateLabel(from: CurrencyCode, to: CurrencyCode, rate: BigDecimal): String =
            if (rate < BigDecimal("0.01")) {
                "1 ${to.name} = ${MoneyFormatter.formatRate(BigDecimal.ONE.divide(rate, ExchangeRates.MC))} ${from.name}"
            } else {
                "1 ${from.name} = ${MoneyFormatter.formatRate(rate)} ${to.name}"
            }
    }
}

/** Main amount + smaller converted amount underneath (only when a secondary currency is set). */
@Composable
fun DualAmount(
    minor: Long,
    currency: CurrencyCode,
    other: OtherAmount?,
    dual: DualDisplay,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = Color.Unspecified,
    showSign: Boolean = false,
    hidden: Boolean = false,
    alignEnd: Boolean = false,
    otherColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Column(modifier, horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start) {
        AmountText(minor, currency, style = style, color = color, showSign = showSign, hidden = hidden)
        if (other != null && !hidden) {
            Text(
                dual.format(other),
                style = MaterialTheme.typography.labelSmall,
                color = otherColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
