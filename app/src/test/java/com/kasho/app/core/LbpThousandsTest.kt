package com.kasho.app.core

import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.core.money.Money
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** "100" typed in LBP means 100,000 when the thousands setting is on; other currencies are untouched. */
class LbpThousandsTest {
    @After fun off() { Money.lbpThousands = false }

    @Test fun typedLbpIsInThousands() {
        Money.lbpThousands = true
        assertEquals(100_000L, Money.parse("100", CurrencyCode.LBP))
        assertEquals(1_500L, Money.parse("1.5", CurrencyCode.LBP))
        assertEquals(89_500_000L, Money.parse("89,500", CurrencyCode.LBP))
        assertNull(Money.parse("0.0001", CurrencyCode.LBP)) // below 1 LBP
        assertEquals("100", Money.toPlainInput(100_000L, CurrencyCode.LBP))
        assertEquals("1.5", Money.toPlainInput(1_500L, CurrencyCode.LBP))
        // USD unchanged
        assertEquals(10_000L, Money.parse("100", CurrencyCode.USD))
        assertEquals("100", Money.toPlainInput(10_000L, CurrencyCode.USD))
    }

    @Test fun offMeansExactLbp() {
        Money.lbpThousands = false
        assertEquals(100L, Money.parse("100", CurrencyCode.LBP))
        assertEquals("100000", Money.toPlainInput(100_000L, CurrencyCode.LBP))
    }
}
