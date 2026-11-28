package com.kasho.app.data.db

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.room.RoomDatabase
import com.kasho.app.core.money.ExchangeRates
import com.kasho.app.data.db.entity.CategoryType

/**
 * Seeds the built-in categories and pegged exchange rates when the database is
 * first created. This is reference configuration, not sample data: no wallets,
 * transactions or debts are ever pre-filled.
 */
class SeedCallback : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)
        db.beginTransaction()
        try {
            DefaultCategories.expense.forEachIndexed { i, c ->
                insertCategory(db, CategoryType.EXPENSE, c, i)
            }
            DefaultCategories.income.forEachIndexed { i, c ->
                insertCategory(db, CategoryType.INCOME, c, i)
            }
            val now = System.currentTimeMillis()
            ExchangeRates.PEGGED_DEFAULTS.forEach { (cur, v) ->
                db.execSQL(
                    "INSERT OR REPLACE INTO exchange_rates (currency, valueInReference, updatedAt) VALUES (?, ?, ?)",
                    arrayOf<Any>(cur.name, v.toPlainString(), now),
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun insertCategory(db: SupportSQLiteDatabase, type: CategoryType, c: DefaultCategories.Def, order: Int) {
        db.execSQL(
            "INSERT INTO categories (type, defaultKey, name, iconKey, colorArgb, archived, sortOrder) VALUES (?, ?, NULL, ?, ?, 0, ?)",
            arrayOf<Any>(type.name, c.key, c.icon, c.color, order),
        )
    }
}

object DefaultCategories {
    data class Def(val key: String, val icon: String, val color: Long)

    val expense = listOf(
        Def("food", "food", 0xFFD9822B),
        Def("shopping", "shopping", 0xFFB5476B),
        Def("transport", "transport", 0xFF4A7FB5),
        Def("bills", "bills", 0xFF8E6CC2),
        Def("health", "health", 0xFF3FA37A),
        Def("home", "home", 0xFF9A7B5B),
        Def("entertainment", "entertainment", 0xFFC2415B),
        Def("education", "education", 0xFF3E8E9E),
        Def("other", "other", 0xFF8A8D93),
    )

    val income = listOf(
        Def("salary", "salary", 0xFF3FA37A),
        Def("profit", "profit", 0xFF4A7FB5),
        Def("trade", "trade", 0xFFD9822B),
        Def("freelance", "freelance", 0xFF8E6CC2),
        Def("gifts", "gifts", 0xFFB5476B),
        Def("other", "other", 0xFF8A8D93),
    )
}
