package com.kasho.app.data

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.kasho.app.core.money.CurrencyCode.USD
import com.kasho.app.data.backup.BackupCrypto
import com.kasho.app.data.backup.BackupManager
import com.kasho.app.data.backup.InvalidBackupException
import com.kasho.app.data.db.KashoDatabase
import com.kasho.app.data.db.SeedCallback
import com.kasho.app.data.db.entity.DebtDirection
import com.kasho.app.data.db.entity.DebtEntity
import com.kasho.app.data.db.entity.TransactionType
import com.kasho.app.data.db.entity.WalletEntity
import com.kasho.app.data.repository.DebtRepository
import com.kasho.app.data.repository.ProductInput
import com.kasho.app.data.repository.RateRepository
import com.kasho.app.data.repository.TransactionRepository
import com.kasho.app.data.repository.WalletRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PersistenceAndBackupTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @get:Rule
    val migrationHelper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), KashoDatabase::class.java)

    private fun open(name: String) = Room.databaseBuilder(context, KashoDatabase::class.java, name)
        .addMigrations(*KashoDatabase.MIGRATIONS)
        .addCallback(SeedCallback())
        .allowMainThreadQueries()
        .build()

    @Test fun dataSurvivesClosingAndReopeningTheDatabase() = runBlocking<Unit> {
        val name = "persist-test.db"
        context.deleteDatabase(name)
        var db = open(name)
        val rates = RateRepository(db)
        val w = WalletRepository(db).save(WalletEntity(name = "Cash", currency = USD, initialBalanceMinor = 500, createdAt = 0))
        TransactionRepository(db, rates).saveEntry(0, TransactionType.EXPENSE, "Taxi", 300, USD, w, null, 10, null)
        db.close() // simulates the app being killed / phone rebooting

        db = open(name)
        assertEquals(1, db.walletDao().getAll().size)
        assertEquals("Taxi", db.transactionDao().getAll().single().title)
        assertEquals(15, db.categoryDao().getAll().size) // seeding ran only once
        // Debts with products survive a restart too.
        val debtId = DebtRepository(db, RateRepository(db)).createDebt(
            com.kasho.app.data.db.entity.DebtEntity(direction = DebtDirection.OWED_TO_ME, personName = "Ali", originalAmountMinor = 0, currency = USD, date = 1, createdAt = 0, updatedAt = 0),
            listOf(ProductInput("Phone", 1000, 25_000), ProductInput("Case", 2000, 500)),
        )
        db.close()
        db = open(name)
        assertEquals(26_000L, db.debtDao().get(debtId)!!.originalAmountMinor)
        assertEquals(listOf("Phone", "Case"), db.debtDao().productsFor(debtId).map { it.productName })
        db.close()
        context.deleteDatabase(name)
    }

    @Test fun schemaV1IsValidForMigrations() {
        // Creates the DB from the exported schema JSON and validates it, so future
        // migrations (v1 -> v2 ...) can be tested against the real shipped schema.
        migrationHelper.createDatabase("migration-test.db", 1).close()
        migrationHelper.runMigrationsAndValidate("migration-test.db", KashoDatabase.VERSION, true, *KashoDatabase.MIGRATIONS).close()
    }

    @Test fun migration1To2KeepsEveryDebtAndAddsOneProductLine() = runBlocking<Unit> {
        val name = "migration-data.db"
        context.deleteDatabase(name)
        migrationHelper.createDatabase(name, 1).apply {
            execSQL("INSERT INTO wallets (id, name, currency, initialBalanceMinor, iconKey, archived, sortOrder, createdAt) VALUES (1, 'Cash', 'USD', 100000, 'cash', 0, 0, 0)")
            execSQL(
                "INSERT INTO debts (id, direction, personName, phone, originalAmountMinor, currency, walletId, walletAmountMinor, date, dueDate, note, reminderEnabled, createdAt, updatedAt) " +
                    "VALUES (7, 'OWED_TO_ME', 'Ahmad', NULL, 31500, 'USD', 1, 31500, 10, NULL, 'old', 1, 5, 5)",
            )
            execSQL("INSERT INTO debt_payments (id, debtId, amountMinor, walletId, walletAmountMinor, date, note, createdAt) VALUES (1, 7, 10000, 1, 10000, 20, NULL, 6)")
            close()
        }
        migrationHelper.runMigrationsAndValidate(name, 2, true, *KashoDatabase.MIGRATIONS).close()

        val db = open(name)
        val debt = db.debtDao().get(7)!!
        assertEquals(31_500L, debt.originalAmountMinor)
        assertEquals("old", debt.note)
        val product = db.debtDao().productsFor(7).single()
        assertEquals("", product.productName) // shown as "Original amount"
        assertEquals(1_000L, product.quantityMilli)
        assertEquals(31_500L, product.unitPriceMinor)
        assertEquals(31_500L, product.totalPriceMinor)
        assertEquals(10_000L, db.debtDao().paidTotal(7))
        // The migrated debt keeps working with the new product API.
        val repo = DebtRepository(db, RateRepository(db))
        repo.addProduct(7, ProductInput("Charger", 1000, 1_500))
        assertEquals(33_000L, db.debtDao().get(7)!!.originalAmountMinor)
        db.close()
        context.deleteDatabase(name)
    }

    @Test fun migration2To3KeepsDataAndBackfillFreezesRates() = runBlocking<Unit> {
        val name = "migration-v3.db"
        context.deleteDatabase(name)
        migrationHelper.createDatabase(name, 2).apply {
            execSQL("INSERT INTO wallets (id, name, currency, initialBalanceMinor, iconKey, archived, sortOrder, createdAt) VALUES (1, 'Cash', 'USD', 0, 'cash', 0, 0, 0)")
            execSQL("INSERT INTO exchange_rates (currency, valueInReference, updatedAt) VALUES ('USD', '1', 0), ('LBP', '0.0000111731843575418994', 0)")
            execSQL(
                "INSERT INTO transactions (id, type, title, amountMinor, currency, walletId, walletAmountMinor, toWalletId, toAmountMinor, categoryId, date, note, createdAt, updatedAt) " +
                    "VALUES (5, 'EXPENSE', 'Rent', 50000, 'USD', 1, 50000, NULL, NULL, NULL, 10, NULL, 1, 1)",
            )
            execSQL(
                "INSERT INTO debts (id, direction, personName, phone, originalAmountMinor, currency, walletId, walletAmountMinor, date, dueDate, note, reminderEnabled, createdAt, updatedAt) " +
                    "VALUES (7, 'I_OWE', 'Sami', NULL, 30000, 'USD', NULL, NULL, 10, NULL, NULL, 1, 5, 5)",
            )
            execSQL("INSERT INTO debt_products (debtId, productName, quantityMilli, unitPriceMinor, totalPriceMinor, sortOrder, createdAt) VALUES (7, 'Loan', 1000, 30000, 30000, 0, 5)")
            execSQL("INSERT INTO debt_payments (id, debtId, amountMinor, walletId, walletAmountMinor, date, note, createdAt) VALUES (1, 7, 10000, NULL, NULL, 20, NULL, 6)")
            close()
        }
        migrationHelper.runMigrationsAndValidate(name, 3, true, *KashoDatabase.MIGRATIONS).close()

        val db = open(name)
        val t = db.transactionDao().get(5)!!
        assertEquals(50_000L, t.amountMinor)
        assertEquals(null, t.baseCurrency)
        assertEquals(30_000L, db.debtDao().get(7)!!.originalAmountMinor)
        assertEquals(10_000L, db.debtDao().paidTotal(7))

        val pair = com.kasho.app.domain.CurrencyPair(USD, com.kasho.app.core.money.CurrencyCode.LBP)
        com.kasho.app.data.repository.SnapshotBackfill.run(db, pair, RateRepository(db).current())
        val frozen = db.transactionDao().get(5)!!
        assertEquals(50_000L, frozen.baseAmountMinor)
        assertEquals(44_750_000L, frozen.secondAmountMinor) // $500 x 89,500
        assertEquals(com.kasho.app.core.money.CurrencyCode.LBP, db.debtDao().get(7)!!.secondCurrency)
        assertEquals(com.kasho.app.core.money.CurrencyCode.LBP, db.debtDao().getPayment(1)!!.secondCurrency)
        db.close()
        context.deleteDatabase(name)
    }

    @Test fun migration3To4GivesEveryProductItsDebtDateAndKeepsEverything() = runBlocking<Unit> {
        val name = "migration-v4.db"
        context.deleteDatabase(name)
        migrationHelper.createDatabase(name, 3).apply {
            execSQL("INSERT INTO wallets (id, name, currency, initialBalanceMinor, iconKey, archived, sortOrder, createdAt) VALUES (1, 'Cash', 'USD', 0, 'cash', 0, 0, 0)")
            execSQL(
                "INSERT INTO debts (id, direction, personName, phone, originalAmountMinor, currency, walletId, walletAmountMinor, date, dueDate, note, reminderEnabled, createdAt, updatedAt, baseCurrency, baseRate, secondCurrency, secondRate) " +
                    "VALUES (7, 'OWED_TO_ME', 'Ahmad', NULL, 50000, 'USD', NULL, NULL, 1700000000000, NULL, NULL, 1, 5, 5, 'USD', '1', NULL, NULL)",
            )
            execSQL("INSERT INTO debt_products (id, debtId, productName, quantityMilli, unitPriceMinor, totalPriceMinor, sortOrder, createdAt) VALUES (1, 7, 'Phone', 1000, 40000, 40000, 0, 5)")
            execSQL("INSERT INTO debt_products (id, debtId, productName, quantityMilli, unitPriceMinor, totalPriceMinor, sortOrder, createdAt) VALUES (2, 7, 'Charger', 2000, 5000, 10000, 1, 6)")
            execSQL("INSERT INTO debt_payments (id, debtId, amountMinor, walletId, walletAmountMinor, date, note, createdAt) VALUES (1, 7, 20000, NULL, NULL, 20, NULL, 6)")
            close()
        }
        migrationHelper.runMigrationsAndValidate(name, 4, true, *KashoDatabase.MIGRATIONS).close()

        val db = open(name)
        val products = db.debtDao().productsFor(7)
        assertEquals(listOf("Phone", "Charger"), products.map { it.productName })
        assertEquals(listOf(40_000L, 10_000L), products.map { it.totalPriceMinor })
        assertTrue(products.all { it.date == 1_700_000_000_000L })
        assertEquals(50_000L, db.debtDao().get(7)!!.originalAmountMinor)
        assertEquals(20_000L, db.debtDao().paidTotal(7))
        db.close()
        context.deleteDatabase(name)
    }

    @Test fun migration4To5AddsPaymentMethodAndKeepsPayments() = runBlocking<Unit> {
        val name = "migration-v5.db"
        context.deleteDatabase(name)
        migrationHelper.createDatabase(name, 4).apply {
            execSQL(
                "INSERT INTO debts (id, direction, personName, phone, originalAmountMinor, currency, walletId, walletAmountMinor, date, dueDate, note, reminderEnabled, createdAt, updatedAt, baseCurrency, baseRate, secondCurrency, secondRate) " +
                    "VALUES (7, 'OWED_TO_ME', 'Ahmad', '+96170123456', 50000, 'USD', NULL, NULL, 10, NULL, NULL, 1, 5, 5, NULL, NULL, NULL, NULL)",
            )
            execSQL("INSERT INTO debt_products (id, debtId, productName, quantityMilli, unitPriceMinor, totalPriceMinor, sortOrder, createdAt, date) VALUES (1, 7, 'Phone', 1000, 50000, 50000, 0, 5, 10)")
            execSQL("INSERT INTO debt_payments (id, debtId, amountMinor, walletId, walletAmountMinor, date, note, createdAt) VALUES (1, 7, 20000, NULL, NULL, 20, 'first', 6)")
            close()
        }
        migrationHelper.runMigrationsAndValidate(name, 5, true, *KashoDatabase.MIGRATIONS).close()
        val db = open(name)
        val p = db.debtDao().getPayment(1)!!
        assertEquals(20_000L, p.amountMinor)
        assertEquals("first", p.note)
        assertEquals(null, p.method)
        // New payments remember their method; editing without a method keeps it.
        val debts = DebtRepository(db, RateRepository(db))
        val id = debts.addPayment(7, 10_000, null, 30, null, com.kasho.app.domain.PaymentMethod.WHISH.code)
        assertEquals("WHISH", db.debtDao().getPayment(id)!!.method)
        debts.updatePayment(id, 12_000, 30, null)
        assertEquals("WHISH", db.debtDao().getPayment(id)!!.method)
        debts.settle(7, null, 40, com.kasho.app.domain.PaymentMethod.OMT.code)
        assertEquals(50_000L, db.debtDao().paidTotal(7))
        assertEquals("OMT", db.debtDao().getAllPayments().maxBy { it.id }.method)
        db.close()
        context.deleteDatabase(name)
    }

    @Test fun productsKeepTheirOwnDate() = runBlocking<Unit> {
        val db = Room.inMemoryDatabaseBuilder(context, KashoDatabase::class.java).allowMainThreadQueries().build()
        val debts = DebtRepository(db, RateRepository(db))
        val id = debts.createDebt(
            DebtEntity(direction = DebtDirection.OWED_TO_ME, personName = "Ali", originalAmountMinor = 0, currency = USD, date = 100, createdAt = 0, updatedAt = 0),
            listOf(ProductInput("Bread", 1000, 300, date = 200), ProductInput("Milk", 1000, 200)),
        )
        val created = db.debtDao().productsFor(id)
        assertEquals(listOf(200L, 100L), created.map { it.date }) // no date given -> the debt's date
        val added = debts.addProduct(id, ProductInput("Eggs", 1000, 500, date = 300))
        assertEquals(300L, db.debtDao().getProduct(added)!!.date)
        debts.updateProduct(added, ProductInput("Eggs", 2000, 500)) // date not given -> unchanged
        assertEquals(300L, db.debtDao().getProduct(added)!!.date)
        debts.updateProduct(added, ProductInput("Eggs", 2000, 500, date = 400))
        assertEquals(400L, db.debtDao().getProduct(added)!!.date)
        assertEquals(300L + 200L + 1_000L, db.debtDao().get(id)!!.originalAmountMinor)
        db.close()
    }

    @Test fun oldBackupWithoutProductsRestoresOneLinePerDebt() = runBlocking<Unit> {
        val json = """{"app":"KASHO","formatVersion":1,"dbVersion":1,"appVersion":"1.0.0","createdAt":1,"baseCurrency":"USD",
            "wallets":[{"id":1,"name":"Cash","currency":"USD","initialBalanceMinor":0,"iconKey":"cash","archived":false,"sortOrder":0,"createdAt":0}],
            "categories":[],"transactions":[],
            "debts":[{"id":3,"direction":"I_OWE","personName":"Sami","originalAmountMinor":9000,"currency":"USD","date":1,"createdAt":2,"updatedAt":2}],
            "payments":[{"id":1,"debtId":3,"amountMinor":4000,"date":2,"createdAt":3}],"budgets":[],"goals":[],"rates":[]}"""
        val db = Room.inMemoryDatabaseBuilder(context, KashoDatabase::class.java).allowMainThreadQueries().build()
        val m = BackupManager(db, null)
        m.restore(m.parse(json.toByteArray(), null))
        val p = db.debtDao().productsFor(3).single()
        assertEquals(9_000L, p.totalPriceMinor)
        assertEquals(1L, p.date) // the debt's date
        assertEquals(4_000L, db.debtDao().paidTotal(3))
        db.close()
    }

    @Test fun backupRoundTripRestoresEverythingExactly() = runBlocking<Unit> {
        val src = open("backup-src.db").also { context.deleteDatabase("backup-src.db") }
        val rates = RateRepository(src)
        val w = WalletRepository(src).save(WalletEntity(name = "محفظة", currency = USD, initialBalanceMinor = 1_000, createdAt = 0))
        TransactionRepository(src, rates).saveEntry(0, TransactionType.INCOME, "راتب", 250_000, USD, w, null, 5, "ملاحظة")
        val debts = DebtRepository(src, rates)
        val d = debts.createDebt(
            DebtEntity(direction = DebtDirection.I_OWE, personName = "Sami", originalAmountMinor = 0, currency = USD, walletId = w, date = 1, createdAt = 0, updatedAt = 0),
            listOf(ProductInput("هاتف", 1000, 6_000), ProductInput("شاحن", 2000, 1_500)),
        )
        debts.addPayment(d, 4_000, w, 2, null)

        val manager = BackupManager(src, null)
        val encrypted = manager.export("1.0.0", "pass1234".toCharArray())
        assertTrue(BackupCrypto.isEncrypted(encrypted))

        val dst = Room.inMemoryDatabaseBuilder(context, KashoDatabase::class.java).addCallback(SeedCallback()).allowMainThreadQueries().build()
        val restoreManager = BackupManager(dst, null)
        val payload = restoreManager.parse(encrypted, "pass1234".toCharArray())
        restoreManager.restore(payload)

        assertEquals(src.walletDao().getAll(), dst.walletDao().getAll())
        assertEquals(src.transactionDao().getAll(), dst.transactionDao().getAll())
        assertEquals(src.debtDao().getAll(), dst.debtDao().getAll())
        assertEquals(src.debtDao().getAllPayments(), dst.debtDao().getAllPayments())
        assertEquals(src.debtDao().getAllProducts(), dst.debtDao().getAllProducts())
        assertEquals(2, dst.debtDao().getAllProducts().size)
        assertEquals(src.categoryDao().getAll(), dst.categoryDao().getAll())
        assertEquals(src.rateDao().getAll().toSet(), dst.rateDao().getAll().toSet())
        src.close(); dst.close()
    }

    @Test fun plainBackupAndCorruptFiles() = runBlocking<Unit> {
        val db = Room.inMemoryDatabaseBuilder(context, KashoDatabase::class.java).addCallback(SeedCallback()).allowMainThreadQueries().build()
        val m = BackupManager(db, null)
        val plain = m.export("1.0.0", null)
        assertTrue(String(plain).startsWith("{"))
        assertEquals(15, m.parse(plain, null).categories.size)
        try {
            m.parse("{\"hello\":1}".toByteArray(), null); throw AssertionError("should fail")
        } catch (e: InvalidBackupException) { /* expected */ }
        try {
            m.parse(BackupCrypto.encrypt(plain, "a1b2c3".toCharArray(), 10_000), "nope".toCharArray()); throw AssertionError("should fail")
        } catch (e: BackupCrypto.WrongPasswordException) { /* expected */ }
        db.close()
    }

    @Test fun migration5To6AddsRecurringAndKeepsData() = runBlocking<Unit> {
        val name = "migration-v6.db"
        context.deleteDatabase(name)
        migrationHelper.createDatabase(name, 5).apply {
            execSQL(
                "INSERT INTO debts (id, direction, personName, phone, originalAmountMinor, currency, walletId, walletAmountMinor, date, dueDate, note, reminderEnabled, createdAt, updatedAt, baseCurrency, baseRate, secondCurrency, secondRate) " +
                    "VALUES (7, 'OWED_TO_ME', 'Ahmad', NULL, 50000, 'USD', NULL, NULL, 10, NULL, NULL, 1, 5, 5, NULL, NULL, NULL, NULL)",
            )
            close()
        }
        migrationHelper.runMigrationsAndValidate(name, 6, true, *KashoDatabase.MIGRATIONS).close()
        val db = open(name)
        assertEquals("Ahmad", db.debtDao().get(7)!!.personName)
        assertEquals(0, db.recurringDao().getAll().size)
        db.close()
        context.deleteDatabase(name)
    }

    @Test fun recurringExpensesPostEachMonthOnceAndSurviveBackup() = runBlocking<Unit> {
        val name = "recurring.db"
        context.deleteDatabase(name)
        val db = open(name)
        val rates = RateRepository(db)
        val w = WalletRepository(db).save(WalletEntity(name = "Cash", currency = USD, initialBalanceMinor = 0, createdAt = 0))
        val tx = TransactionRepository(db, rates)
        val rec = com.kasho.app.data.repository.RecurringRepository(db, tx)
        db.recurringDao().upsert(
            com.kasho.app.data.db.entity.RecurringExpenseEntity(
                title = "Rent", amountMinor = 30_000, currency = USD, walletId = w, dayOfMonth = 5, startMonth = 202609, createdAt = 0,
            ),
        )
        // On 2026-11-10: September, October and November are due (day 5 passed).
        assertEquals(3, rec.postDue(java.time.LocalDate.of(2026, 11, 10)))
        assertEquals(0, rec.postDue(java.time.LocalDate.of(2026, 11, 20))) // never twice
        assertEquals(3, db.transactionDao().getAll().count { it.title == "Rent" && it.amountMinor == 30_000L })
        // December 3: not yet due; December 5: due.
        assertEquals(0, rec.postDue(java.time.LocalDate.of(2026, 12, 3)))
        assertEquals(1, rec.postDue(java.time.LocalDate.of(2026, 12, 5)))
        // Backup round trip keeps the recurring item and its progress.
        val backup = com.kasho.app.data.backup.BackupManager(db, null)
        val bytes = backup.export("test", null)
        db.recurringDao().clear()
        backup.restore(backup.parse(bytes, null))
        val r = db.recurringDao().getAll().single()
        assertEquals("Rent", r.title)
        assertEquals(202612, r.lastPostedMonth)
        db.close()
        context.deleteDatabase(name)
    }
}
