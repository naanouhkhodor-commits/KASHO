package com.kasho.app.core

import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.core.money.CurrencyCode.EUR
import com.kasho.app.core.money.CurrencyCode.KWD
import com.kasho.app.core.money.CurrencyCode.LBP
import com.kasho.app.core.money.CurrencyCode.SAR
import com.kasho.app.core.money.CurrencyCode.USD
import com.kasho.app.core.money.ExchangeRates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class ExchangeRatesTest {
    private val rates = ExchangeRates(ExchangeRates.PEGGED_DEFAULTS)

    @Test fun peggedCurrenciesConvertCorrectly() {
        assertEquals(375L, rates.convert(100, USD, SAR)) // $1.00 -> 3.75 SAR
        assertEquals(100L, rates.convert(375, SAR, USD))
        assertEquals(8950000L, rates.convert(10000, USD, LBP)) // $100 -> 8,950,000 LBP
        assertEquals(10000L, rates.convert(8950000, LBP, USD))
    }

    @Test fun missingRateIsNeverAssumedEqual() {
        assertFalse(rates.has(EUR))
        assertNull(rates.convert(100, EUR, USD))
        assertNull(rates.rate(USD, EUR))
        val sum = rates.sumInto(mapOf(USD to 1000L, EUR to 500L), USD)
        assertEquals(1000L, sum.amount)
        assertEquals(setOf(EUR), sum.missing)
    }

    @Test fun sameCurrencyNeedsNoRate() {
        val empty = ExchangeRates(emptyMap())
        assertEquals(123L, empty.convert(123, EUR, EUR))
    }

    @Test fun withRateIsRelativeToBase() {
        // 1 EUR = 1.08 USD
        val r = rates.withRate(EUR, USD, BigDecimal("1.08"))
        assertTrue(r.has(EUR))
        assertEquals(108L, r.convert(100, EUR, USD))
        // and derived cross rate EUR -> SAR = 1.08 * 3.75 = 4.05
        assertEquals(405L, r.convert(100, EUR, SAR))
        // Setting a rate relative to a different base keeps existing relations consistent.
        val r2 = r.withRate(KWD, SAR, BigDecimal("12.2"))
        assertEquals(1220L, r2.convert(1000, KWD, SAR)) // 1.000 KWD = 12.20 SAR
        assertEquals(108L, r2.convert(100, EUR, USD))
    }

    @Test fun sumsPerCurrencyBeforeConverting() {
        // 3 x 0.01 SAR individually rounds to 0 USD, but summed first it is still exact.
        val sum = rates.sumInto(mapOf(SAR to 375L * 3, USD to 1L), USD)
        assertEquals(301L, sum.amount)
        assertTrue(sum.missing.isEmpty())
    }

    @Test fun currencyCodesResolve() {
        assertEquals(CurrencyCode.OMR, CurrencyCode.fromCode("omr"))
        assertNull(CurrencyCode.fromCode("XYZ"))
        assertEquals(15, CurrencyCode.entries.size)
    }
}
