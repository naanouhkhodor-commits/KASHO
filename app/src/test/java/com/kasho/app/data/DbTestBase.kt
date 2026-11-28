package com.kasho.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.kasho.app.data.db.KashoDatabase
import com.kasho.app.data.db.SeedCallback
import com.kasho.app.data.repository.BudgetRepository
import com.kasho.app.data.repository.CategoryRepository
import com.kasho.app.data.repository.Clock
import com.kasho.app.data.repository.DebtRepository
import com.kasho.app.data.repository.GoalRepository
import com.kasho.app.data.repository.RateRepository
import com.kasho.app.data.repository.TransactionRepository
import com.kasho.app.data.repository.WalletRepository
import org.junit.After
import org.junit.Before

abstract class DbTestBase {
    protected lateinit var context: Context
    protected lateinit var db: KashoDatabase
    protected val clock = Clock { 1_700_000_000_000L }
    protected lateinit var rates: RateRepository
    protected lateinit var wallets: WalletRepository
    protected lateinit var categories: CategoryRepository
    protected lateinit var transactions: TransactionRepository
    protected lateinit var debts: DebtRepository
    protected lateinit var budgets: BudgetRepository
    protected lateinit var goals: GoalRepository

    @Before fun setUpDb() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, KashoDatabase::class.java)
            .addCallback(SeedCallback())
            .allowMainThreadQueries()
            .build()
        rates = RateRepository(db, clock)
        wallets = WalletRepository(db, clock)
        categories = CategoryRepository(db)
        transactions = TransactionRepository(db, rates, clock)
        debts = DebtRepository(db, rates, clock)
        budgets = BudgetRepository(db, clock)
        goals = GoalRepository(db, clock)
    }

    @After fun tearDownDb() { db.close() }
}
