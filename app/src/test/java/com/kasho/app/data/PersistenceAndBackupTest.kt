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
        db.close()
        context.deleteDatabase(name)
    }

    @Test fun schemaV1IsValidForMigrations() {
        // Creates the DB from the exported schema JSON and validates it, so future
        // migrations (v1 -> v2 ...) can be tested against the real shipped schema.
        migrationHelper.createDatabase("migration-test.db", 1).close()
        migrationHelper.runMigrationsAndValidate("migration-test.db", KashoDatabase.VERSION, true, *KashoDatabase.MIGRATIONS).close()
    }

    @Test fun backupRoundTripRestoresEverythingExactly() = runBlocking<Unit> {
        val src = open("backup-src.db").also { context.deleteDatabase("backup-src.db") }
        val rates = RateRepository(src)
        val w = WalletRepository(src).save(WalletEntity(name = "محفظة", currency = USD, initialBalanceMinor = 1_000, createdAt = 0))
        TransactionRepository(src, rates).saveEntry(0, TransactionType.INCOME, "راتب", 250_000, USD, w, null, 5, "ملاحظة")
        val debts = DebtRepository(src, rates)
        val d = debts.saveDebt(DebtEntity(direction = DebtDirection.I_OWE, personName = "Sami", originalAmountMinor = 9_000, currency = USD, walletId = w, date = 1, createdAt = 0, updatedAt = 0))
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
}
