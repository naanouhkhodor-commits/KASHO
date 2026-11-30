package com.kasho.app

import android.content.Context
import com.kasho.app.data.backup.BackupManager
import com.kasho.app.data.db.KashoDatabase
import com.kasho.app.data.export.CsvExporter
import com.kasho.app.data.repository.BudgetRepository
import com.kasho.app.data.repository.CategoryRepository
import com.kasho.app.data.repository.DebtRepository
import com.kasho.app.data.repository.FinanceData
import com.kasho.app.data.repository.GoalRepository
import com.kasho.app.data.repository.RateRepository
import com.kasho.app.data.repository.TransactionRepository
import com.kasho.app.data.repository.WalletRepository
import com.kasho.app.data.settings.SettingsRepository
import com.kasho.app.data.update.UpdateManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** Manual dependency container (no reflection, fast startup). */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val scope = CoroutineScope(SupervisorJob())

    val database: KashoDatabase = KashoDatabase.build(appContext)
    val settings = SettingsRepository(appContext)
    val rates = RateRepository(database)
    val wallets = WalletRepository(database)
    val categories = CategoryRepository(database)
    private val pairProvider = com.kasho.app.data.repository.CurrencyPairProvider { settings.current().currencyPair }
    val transactions = TransactionRepository(database, rates, pair = pairProvider)
    val debts = DebtRepository(database, rates, pair = pairProvider)
    val budgets = BudgetRepository(database)
    val goals = GoalRepository(database)
    val recurring = com.kasho.app.data.repository.RecurringRepository(database, transactions)
    val backup = BackupManager(database, settings)
    val csv = CsvExporter()
    val updates = UpdateManager(appContext, settings)

    /** Shared, always-current snapshot of all data (null until first load completes). */
    val data: StateFlow<FinanceData?> = combine(
        combine(settings.settings, wallets.wallets, categories.categories, transactions.transactions) { s, w, c, t ->
            Quad(s, w, c, t)
        },
        combine(
            combine(debts.debts, debts.payments, debts.products) { d, p, pr -> Triple(d, p, pr) },
            budgets.budgets, goals.goals, rates.rates,
        ) { d, b, g, r -> Quad(d, b, g, r) },
    ) { a, b ->
        FinanceData(a.a, a.b, a.c, a.d, b.a.first, b.a.second, b.b, b.c, b.d, products = b.a.third)
    }.stateIn(scope, SharingStarted.Eagerly, null)

    /** Freezes rates for records that don't have a snapshot yet (after the v3 upgrade). */
    suspend fun backfillSnapshots(): Int = runCatching {
        com.kasho.app.data.repository.SnapshotBackfill.run(database, settings.current().currencyPair, rates.current())
    }.getOrDefault(0)

    /** Deletes every record and settings, re-seeding built-in categories and pegged rates. */
    suspend fun resetAll() {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            database.clearAllTables()
            val db = database.openHelper.writableDatabase
            com.kasho.app.data.db.SeedCallback().onCreate(db)
        }
        settings.resetAll()
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
}
