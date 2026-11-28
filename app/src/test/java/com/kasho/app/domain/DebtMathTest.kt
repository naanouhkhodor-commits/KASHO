package com.kasho.app.domain

import com.kasho.app.core.money.CurrencyCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DebtMathTest {
    @Test fun lineTotalIsQuantityTimesUnitPrice() {
        assertEquals(25_000L, DebtMath.lineTotal(1_000, 25_000, CurrencyCode.USD)) // 1 x $250
        assertEquals(5_000L, DebtMath.lineTotal(2_000, 2_500, CurrencyCode.USD)) // 2 x $25
        assertEquals(1_497L, DebtMath.lineTotal(3_000, 499, CurrencyCode.USD)) // 3 x $4.99
        assertEquals(500L, DebtMath.lineTotal(1_500, 333, CurrencyCode.USD)) // 1.5 x 3.33 = 4.995 -> 5.00
        assertEquals(1_350_000L, DebtMath.lineTotal(2_500, 540_000, CurrencyCode.LBP)) // no decimals currency
        assertEquals(3_750L, DebtMath.lineTotal(2_500, 1_500, CurrencyCode.KWD)) // 3-decimal currency
    }

    @Test fun parsesQuantities() {
        assertEquals(1_000L, DebtMath.parseQuantity("1"))
        assertEquals(1_500L, DebtMath.parseQuantity("1.5"))
        assertEquals(250L, DebtMath.parseQuantity("0,25"))
        assertEquals(2_000L, DebtMath.parseQuantity("٢"))
        assertEquals(12_345L, DebtMath.parseQuantity("12.345"))
        assertNull(DebtMath.parseQuantity("0"))
        assertNull(DebtMath.parseQuantity("-1"))
        assertNull(DebtMath.parseQuantity("1.2345"))
        assertNull(DebtMath.parseQuantity("abc"))
        assertNull(DebtMath.parseQuantity(""))
        assertEquals("1.5", DebtMath.formatQuantity(1_500))
        assertEquals("2", DebtMath.formatQuantity(2_000))
    }

    @Test fun summaryAndStatus() {
        val s = DebtMath.Summary(total = 31_500, paid = 10_000)
        assertEquals(21_500L, s.remaining)
        assertEquals(DebtMath.Status.PARTIAL, DebtMath.status(s, dueDate = null, now = 100))
        assertEquals(DebtMath.Status.OVERDUE, DebtMath.status(s, dueDate = 50, now = 100))
        assertEquals(DebtMath.Status.OPEN, DebtMath.status(DebtMath.Summary(100, 0), null, 0))
        val paid = DebtMath.Summary(100, 100)
        assertEquals(DebtMath.Status.SETTLED, DebtMath.status(paid, dueDate = 50, now = 100))
        assertEquals(0L, paid.remaining)
    }
}
