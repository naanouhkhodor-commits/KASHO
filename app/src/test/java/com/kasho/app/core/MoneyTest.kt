package com.kasho.app.core

import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.core.money.Money
import com.kasho.app.core.money.MoneyFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.Before
import java.math.BigDecimal

class MoneyTest {
    @Before fun exactLbp() { com.kasho.app.core.money.Money.lbpThousands = false }

    @Test fun parsesDecimalAmountsExactly() {
        assertEquals(1050L, Money.parse("10.50", CurrencyCode.USD))
        assertEquals(1L, Money.parse("0.01", CurrencyCode.USD))
        assertEquals(1000L, Money.parse("10", CurrencyCode.USD))
        // The classic float trap: 0.1 + 0.2 must be exactly 30 cents.
        assertEquals(30L, Money.parse("0.1", CurrencyCode.USD)!! + Money.parse("0.2", CurrencyCode.USD)!!)
    }

    @Test fun respectsCurrencyPrecision() {
        assertEquals(1234L, Money.parse("1.234", CurrencyCode.KWD))
        assertNull(Money.parse("1.2345", CurrencyCode.KWD))
        assertNull(Money.parse("1.005", CurrencyCode.USD))
        assertEquals(150000L, Money.parse("150000", CurrencyCode.LBP))
        assertNull(Money.parse("1.5", CurrencyCode.LBP))
    }

    @Test fun acceptsArabicDigitsAndSeparators() {
        assertEquals(1250L, Money.parse("١٢٫٥", CurrencyCode.USD))
        assertEquals(1250L, Money.parse("12,5", CurrencyCode.USD))
        assertEquals(100000L, Money.parse("1,000", CurrencyCode.USD))
        assertEquals(123456789L, Money.parse("1,234,567.89", CurrencyCode.USD))
        assertEquals(500L, Money.parse("۵", CurrencyCode.USD))
    }

    @Test fun rejectsInvalidInput() {
        assertNull(Money.parse("", CurrencyCode.USD))
        assertNull(Money.parse("abc", CurrencyCode.USD))
        assertNull(Money.parse("-5", CurrencyCode.USD))
        assertNull(Money.parse("1.2.3", CurrencyCode.USD))
        assertNull(Money.parse("99999999999999999999", CurrencyCode.USD))
    }

    @Test fun roundTripsPlainInput() {
        assertEquals("10.5", Money.toPlainInput(1050, CurrencyCode.USD))
        assertEquals("10", Money.toPlainInput(1000, CurrencyCode.USD))
        assertEquals("1.234", Money.toPlainInput(1234, CurrencyCode.BHD))
        assertEquals("89500", Money.toPlainInput(89500, CurrencyCode.LBP))
    }

    @Test fun convertsBetweenMajorAndMinor() {
        assertEquals(BigDecimal("123.45"), Money.toMajor(12345, CurrencyCode.EUR))
        assertEquals(12346L, Money.toMinor(BigDecimal("123.455"), CurrencyCode.EUR)) // HALF_EVEN -> .46
        assertEquals(12344L, Money.toMinor(BigDecimal("123.445"), CurrencyCode.EUR)) // HALF_EVEN -> .44
    }

    @Test fun formatsWithGroupingAndSign() {
        val strip = { s: String -> s.replace("⁦", "").replace("⁩", "") }
        assertEquals("$1,234.50", strip(MoneyFormatter.format(123450, CurrencyCode.USD)))
        assertEquals("-$5.00", strip(MoneyFormatter.format(-500, CurrencyCode.USD)))
        assertEquals("+€1.00", strip(MoneyFormatter.format(100, CurrencyCode.EUR, showSign = true)))
        assertEquals("1,500,000 LBP", strip(MoneyFormatter.format(1500000, CurrencyCode.LBP)))
        assertEquals("1.250 KWD", strip(MoneyFormatter.format(1250, CurrencyCode.KWD)))
    }
}
