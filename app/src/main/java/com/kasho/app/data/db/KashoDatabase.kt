package com.kasho.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import com.kasho.app.data.db.dao.BudgetDao
import com.kasho.app.data.db.dao.CategoryDao
import com.kasho.app.data.db.dao.DebtDao
import com.kasho.app.data.db.dao.GoalDao
import com.kasho.app.data.db.dao.RateDao
import com.kasho.app.data.db.dao.TransactionDao
import com.kasho.app.data.db.dao.WalletDao
import com.kasho.app.data.db.entity.BudgetEntity
import com.kasho.app.data.db.entity.CategoryEntity
import com.kasho.app.data.db.entity.DebtEntity
import com.kasho.app.data.db.entity.DebtPaymentEntity
import com.kasho.app.data.db.entity.DebtProductEntity
import com.kasho.app.data.db.entity.ExchangeRateEntity
import com.kasho.app.data.db.entity.SavingsGoalEntity
import com.kasho.app.data.db.entity.TransactionEntity
import com.kasho.app.data.db.entity.WalletEntity

@Database(
    entities = [
        WalletEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        DebtEntity::class,
        DebtPaymentEntity::class,
        DebtProductEntity::class,
        BudgetEntity::class,
        SavingsGoalEntity::class,
        ExchangeRateEntity::class,
        com.kasho.app.data.db.entity.RecurringExpenseEntity::class,
    ],
    version = KashoDatabase.VERSION,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class KashoDatabase : RoomDatabase() {
    abstract fun walletDao(): WalletDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun debtDao(): DebtDao
    abstract fun budgetDao(): BudgetDao
    abstract fun goalDao(): GoalDao
    abstract fun rateDao(): RateDao
    abstract fun recurringDao(): com.kasho.app.data.db.dao.RecurringDao

    companion object {
        const val VERSION = 6
        const val NAME = "kasho.db"

        /**
         * Every schema change MUST bump [VERSION] and add an explicit Migration here.
         * Destructive migration is never enabled: user data must survive every update.
         */
        val MIGRATIONS: Array<Migration> = arrayOf(Migrations.MIGRATION_1_2, Migrations.MIGRATION_2_3, Migrations.MIGRATION_3_4, Migrations.MIGRATION_4_5, Migrations.MIGRATION_5_6)

        fun build(context: Context): KashoDatabase =
            Room.databaseBuilder(context.applicationContext, KashoDatabase::class.java, NAME)
                .addMigrations(*MIGRATIONS)
                .addCallback(SeedCallback())
                .build()
    }
}
