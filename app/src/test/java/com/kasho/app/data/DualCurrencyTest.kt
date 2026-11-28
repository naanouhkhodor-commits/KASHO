package com.kasho.app.data

import com.kasho.app.core.money.CurrencyCode.EUR
import com.kasho.app.core.money.CurrencyCode.LBP
import com.kasho.app.core.money.CurrencyCode.SAR
import com.kasho.app.core.money.CurrencyCode.USD
import com.kasho.app.core.money.MoneyFormatter
import com.kasho.app.data.db.entity.DebtDirection
import com.kasho.app.data.db.entity.DebtEntity
import com.kasho.app.data.db.entity.TransactionType
import com.kasho.app.data.db.entity.WalletEntity
import com.kasho.app.data.repository.CurrencyPairProvider
import com.kasho.app.data.repository.DebtRepository
import com.kasho.app.data.repository.ProductInput
import com.kasho.app.data.repository.SnapshotBackfill
import com.kasho.app.data.repository.TransactionRepository
import com.kasho.app.domain.CurrencyPair
import com.kasho.app.domain.FinanceCalculator
import com.kasho.app.domain.SnapshotConverter
import com.kasho.app.ui.components.DualDisplay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.math.BigDecimal

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DualCurrencyTest : DbTestBase() {
    private var pair = CurrencyPair(USD, LBP)
    private lateinit var txs: TransactionRepository
    private lateinit var dbt: DebtRepository
    private var wallet = 0L

    @Before fun setUp() = runBlocking {
        txs = TransactionRepository(db, rates, clock, CurrencyPairProvider { pair })
        dbt = DebtRepository(db, rates, clock, CurrencyPairProvider { pair })
        wallet = wallets.save(WalletEntity(name = "Cash", currency = USD, initialBalanceMinor = 0, createdAt = 0))
    }

    private fun all() = runBlocking { db.transactionDao().getAll() }

    @Test fun expenseStoresOriginalAndFrozenConversions() = runBlocking<Unit> {
        val id = txs.saveEntry(0, TransactionType.EXPENSE, "Phone", 10_000, USD, wallet, null, 1, null) // $100
        val t = txs.get(id)!!
        assertEquals(10_000L, t.amountMinor)
        assertEquals(USD, t.currency)
        assertEquals(USD, t.baseCurrency)
        assertEquals("1", t.baseRate)
        assertEquals(10_000L, t.baseAmountMinor)
        assertEquals(LBP, t.secondCurrency)
        assertEquals("89500", t.secondRate)
        assertEquals(8_950_000L, t.secondAmountMinor) // 8,950,000 LBP
    }

    @Test fun changingTodaysRateNeverChangesPastRecords() = runBlocking<Unit> {
        txs.saveEntry(0, TransactionType.EXPENSE, "Old", 10_000, USD, wallet, null, 1, null)
        val lbp = txs.saveEntry(0, TransactionType.EXPENSE, "Bread", 895_000, LBP, wallet, null, 1, null) // = $10 at 89,500
        val before = FinanceCalculator.periodSummary(all(), 0L..10L, USD, rates.current())
        val beforeLbp = FinanceCalculator.periodSummary(all(), 0L..10L, LBP, rates.current())
        assertEquals(11_000L, before.expense)
        assertEquals(9_845_000L, beforeLbp.expense)

        rates.setRate(USD, LBP, BigDecimal("100000")) // today: 1 USD = 100,000 LBP
        val after = FinanceCalculator.periodSummary(all(), 0L..10L, USD, rates.current())
        val afterLbp = FinanceCalculator.periodSummary(all(), 0L..10L, LBP, rates.current())
        assertEquals(before.expense, after.expense)
        assertEquals(beforeLbp.expense, afterLbp.expense)
        assertEquals(1_000L, txs.get(lbp)!!.baseAmountMinor)

        // A new record uses the new rate.
        val fresh = txs.saveEntry(0, TransactionType.EXPENSE, "New", 10_000, USD, wallet, null, 1, null)
        assertEquals(10_000_000L, txs.get(fresh)!!.secondAmountMinor)
    }

    @Test fun correctingAmountKeepsRateChangingCurrencyTakesTodaysRate() = runBlocking<Unit> {
        val id = txs.saveEntry(0, TransactionType.EXPENSE, "Lunch", 1_000, USD, wallet, null, 1, null)
        rates.setRate(USD, LBP, BigDecimal("90000"))
        txs.saveEntry(id, TransactionType.EXPENSE, "Lunch", 2_000, USD, wallet, null, 1, null)
        val corrected = txs.get(id)!!
        assertEquals("89500", corrected.secondRate)
        assertEquals(1_790_000L, corrected.secondAmountMinor)

        rates.setRate(EUR, USD, BigDecimal("1.10"))
        txs.saveEntry(id, TransactionType.EXPENSE, "Lunch", 2_000, EUR, wallet, null, 1, null)
        val switched = txs.get(id)!!
        assertEquals("1.1", switched.baseRate)
        assertEquals(2_200L, switched.baseAmountMinor)
    }

    @Test fun debtsAndPaymentsKeepTheirOwnRates() = runBlocking<Unit> {
        val id = dbt.createDebt(
            DebtEntity(direction = DebtDirection.OWED_TO_ME, personName = "Ahmad", originalAmountMinor = 0, currency = USD, date = 1, createdAt = 0, updatedAt = 0),
            listOf(ProductInput("Phone", 1000, 25_000), ProductInput("Case", 2000, 2_500)),
        )
        rates.setRate(USD, LBP, BigDecimal("95000"))
        val pay = dbt.addPayment(id, 10_000, null, 2, null)
        val debt = db.debtDao().get(id)!!
        val p = db.debtDao().getPayment(pay)!!
        assertEquals("89500", debt.secondRate)
        assertEquals("95000", p.secondRate)

        val conv = SnapshotConverter(rates.current())
        assertEquals(30_000L * 895, conv.debt(debt, debt.originalAmountMinor, LBP)) // $300 at 89,500
        assertEquals(9_500_000L, conv.payment(p, USD, LBP)) // $100 at 95,000

        // The display layer uses the same frozen rates and shows them.
        val dual = DualDisplay(USD, LBP, rates.current(), secondaryDecimals = null)
        assertEquals(26_850_000L, dual.frozen(debt.originalAmountMinor, USD, debt.baseCurrency, debt.baseRate, debt.secondCurrency, debt.secondRate)!!.minor)
        assertEquals("1 USD = 89,500 LBP", DualDisplay.rateLabel(USD, LBP, dual.frozenRate(USD, debt.baseCurrency, debt.baseRate, debt.secondCurrency, debt.secondRate)!!.second))
        // Editing the debt details keeps the debt's rate.
        dbt.updateDebtInfo(debt.copy(personName = "Ahmad S"))
        assertEquals("89500", db.debtDao().get(id)!!.secondRate)
    }

    @Test fun amountInSecondaryShowsPrimaryAsSecondLine() {
        val dual = DualDisplay(USD, LBP, runBlocking { rates.current() }, secondaryDecimals = null)
        val other = dual.current(895_000, LBP)!!
        assertEquals(USD, other.currency)
        assertEquals(1_000L, other.minor)
        assertNull(DualDisplay(USD, null, runBlocking { rates.current() }, null).current(100, USD))
    }

    @Test fun displayDecimalsOnlyAffectFormatting() {
        val strip = { s: String -> s.replace("⁦", "").replace("⁩", "") }
        assertEquals("1,234.57 KWD", strip(MoneyFormatter.format(1_234_567, com.kasho.app.core.money.CurrencyCode.KWD, displayDecimals = 2)))
        assertEquals("$1,234", strip(MoneyFormatter.format(123_450, USD, displayDecimals = 0))) // 1234.50 -> 1234 (HALF_EVEN)
        assertEquals("$1,236", strip(MoneyFormatter.format(123_550, USD, displayDecimals = 0))) // 1235.50 -> 1236
        assertEquals("$1,234.50", strip(MoneyFormatter.format(123_450, USD)))
        assertEquals("8,950,000 LBP", strip(MoneyFormatter.format(8_950_000, LBP, displayDecimals = 0)))
    }

    @Test fun backfillFreezesOldRecordsOnceAndNeverOverwrites() = runBlocking<Unit> {
        // Simulate records saved before v3: no snapshot.
        val old = txs.saveEntry(0, TransactionType.EXPENSE, "Old", 3_750, SAR, wallet, null, 1, null)
        db.transactionDao().update(txs.get(old)!!.copy(baseCurrency = null, baseRate = null, baseAmountMinor = null, secondCurrency = null, secondRate = null, secondAmountMinor = null))
        assertEquals(1, SnapshotBackfill.run(db, pair, rates.current()))
        val filled = txs.get(old)!!
        assertEquals(1_000L, filled.baseAmountMinor) // 37.50 SAR = $10
        assertEquals(895_000L, filled.secondAmountMinor) // $10 = 895,000 LBP

        rates.setRate(USD, LBP, BigDecimal("120000"))
        SnapshotBackfill.run(db, pair, rates.current())
        assertEquals(895_000L, txs.get(old)!!.secondAmountMinor) // unchanged

        // Choosing a second currency later fills only the empty secondary slot.
        pair = CurrencyPair(USD, null)
        val single = txs.saveEntry(0, TransactionType.INCOME, "Pay", 50_000, USD, wallet, null, 1, null)
        assertNull(txs.get(single)!!.secondCurrency)
        pair = CurrencyPair(USD, LBP)
        SnapshotBackfill.run(db, pair, rates.current())
        val after = txs.get(single)!!
        assertEquals(LBP, after.secondCurrency)
        assertEquals("1", after.baseRate)
        assertTrue(after.secondAmountMinor == 50_000L * 1200)
    }

    @Test fun recordsWithoutRateAreReportedMissingNotGuessed() = runBlocking<Unit> {
        pair = CurrencyPair(USD, EUR) // no EUR rate yet
        val id = txs.saveEntry(0, TransactionType.EXPENSE, "X", 1_000, USD, wallet, null, 1, null)
        val t = txs.get(id)!!
        assertNull(t.secondCurrency)
        val s = FinanceCalculator.periodSummary(all(), 0L..10L, EUR, rates.current())
        assertEquals(0L, s.expense)
        assertEquals(setOf(USD), s.missing)
    }
}
