package com.kasho.app.data.backup

import androidx.room.withTransaction
import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.data.db.KashoDatabase
import com.kasho.app.data.db.entity.BudgetEntity
import com.kasho.app.data.db.entity.CategoryEntity
import com.kasho.app.data.db.entity.DebtEntity
import com.kasho.app.data.db.entity.DebtPaymentEntity
import com.kasho.app.data.db.entity.ExchangeRateEntity
import com.kasho.app.data.db.entity.SavingsGoalEntity
import com.kasho.app.data.db.entity.TransactionEntity
import com.kasho.app.data.db.entity.WalletEntity
import com.kasho.app.data.settings.SettingsRepository
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

@Serializable
data class BackupPayload(
    val app: String = APP_ID,
    val formatVersion: Int = FORMAT_VERSION,
    val dbVersion: Int,
    val appVersion: String,
    val createdAt: Long,
    val baseCurrency: CurrencyCode,
    val defaultWalletId: Long? = null,
    val wallets: List<WalletEntity>,
    val categories: List<CategoryEntity>,
    val transactions: List<TransactionEntity>,
    val debts: List<DebtEntity>,
    val payments: List<DebtPaymentEntity>,
    val budgets: List<BudgetEntity>,
    val goals: List<SavingsGoalEntity>,
    val rates: List<ExchangeRateEntity>,
) {
    companion object {
        const val APP_ID = "KASHO"
        const val FORMAT_VERSION = 1
    }
}

class InvalidBackupException(message: String) : Exception(message)

/**
 * Creates and restores full local backups. Nothing is ever uploaded: the caller decides
 * where the bytes go (a file the user picks through the system file picker).
 */
class BackupManager(
    private val db: KashoDatabase,
    private val settings: SettingsRepository?,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    suspend fun snapshot(appVersion: String, now: Long = System.currentTimeMillis()): BackupPayload {
        val s = settings?.current()
        return db.withTransaction {
            BackupPayload(
                dbVersion = KashoDatabase.VERSION,
                appVersion = appVersion,
                createdAt = now,
                baseCurrency = s?.baseCurrency ?: CurrencyCode.USD,
                defaultWalletId = s?.defaultWalletId,
                wallets = db.walletDao().getAll(),
                categories = db.categoryDao().getAll(),
                transactions = db.transactionDao().getAll(),
                debts = db.debtDao().getAll(),
                payments = db.debtDao().getAllPayments(),
                budgets = db.budgetDao().getAll(),
                goals = db.goalDao().getAll(),
                rates = db.rateDao().getAll(),
            )
        }
    }

    /** Serialized backup; encrypted when a non-empty password is given. */
    suspend fun export(appVersion: String, password: CharArray?): ByteArray {
        val bytes = json.encodeToString(BackupPayload.serializer(), snapshot(appVersion)).toByteArray(Charsets.UTF_8)
        return if (password != null && password.isNotEmpty()) BackupCrypto.encrypt(bytes, password) else bytes
    }

    fun needsPassword(bytes: ByteArray): Boolean = BackupCrypto.isEncrypted(bytes)

    /** Parses and validates a backup without touching the database. */
    fun parse(bytes: ByteArray, password: CharArray?): BackupPayload {
        val plain = if (BackupCrypto.isEncrypted(bytes)) {
            if (password == null || password.isEmpty()) throw BackupCrypto.WrongPasswordException()
            BackupCrypto.decrypt(bytes, password)
        } else {
            bytes
        }
        val payload = try {
            json.decodeFromString(BackupPayload.serializer(), plain.toString(Charsets.UTF_8))
        } catch (e: SerializationException) {
            throw InvalidBackupException("Unreadable backup")
        } catch (e: IllegalArgumentException) {
            throw InvalidBackupException("Unreadable backup")
        }
        validate(payload)
        return payload
    }

    private fun validate(p: BackupPayload) {
        if (p.app != BackupPayload.APP_ID) throw InvalidBackupException("Not a KASHO backup")
        if (p.formatVersion > BackupPayload.FORMAT_VERSION) throw InvalidBackupException("Backup is from a newer version")
        if (p.dbVersion > KashoDatabase.VERSION) throw InvalidBackupException("Backup is from a newer version")
        val walletIds = p.wallets.map { it.id }.toSet()
        val debtIds = p.debts.map { it.id }.toSet()
        val catIds = p.categories.map { it.id }.toSet()
        if (p.transactions.any { it.walletId !in walletIds || (it.toWalletId != null && it.toWalletId !in walletIds) }) {
            throw InvalidBackupException("Broken wallet reference")
        }
        if (p.transactions.any { it.categoryId != null && it.categoryId !in catIds }) {
            throw InvalidBackupException("Broken category reference")
        }
        if (p.payments.any { it.debtId !in debtIds }) throw InvalidBackupException("Broken debt reference")
        if (p.transactions.any { it.amountMinor < 0 } || p.debts.any { it.originalAmountMinor <= 0 }) {
            throw InvalidBackupException("Invalid amounts")
        }
    }

    /** Replaces ALL local data with the backup, atomically. On any failure nothing changes. */
    suspend fun restore(p: BackupPayload) {
        validate(p)
        db.withTransaction {
            db.debtDao().clearPayments()
            db.debtDao().clear()
            db.transactionDao().clear()
            db.budgetDao().clear()
            db.goalDao().clear()
            db.categoryDao().clear()
            db.walletDao().clear()
            db.rateDao().clear()

            db.walletDao().insertAll(p.wallets)
            db.categoryDao().insertAll(p.categories)
            db.transactionDao().insertAll(p.transactions)
            db.debtDao().insertAll(p.debts)
            db.debtDao().insertAllPayments(p.payments)
            db.budgetDao().insertAll(p.budgets)
            db.goalDao().insertAll(p.goals)
            db.rateDao().upsertAll(p.rates)
        }
        settings?.let { s ->
            s.setBaseCurrency(p.baseCurrency)
            val walletId = p.defaultWalletId?.takeIf { id -> p.wallets.any { it.id == id } }
                ?: p.wallets.firstOrNull { !it.archived }?.id
            if (walletId != null) s.completeOnboarding(p.baseCurrency, walletId)
        }
    }
}
