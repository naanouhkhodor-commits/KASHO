package com.kasho.app.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object Migrations {
    /**
     * v1 -> v2: debts are made of products.
     * Every existing debt keeps its exact amount as one product line (empty name = shown as
     * "Original amount"), so totals, payments and wallet balances are unchanged.
     */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `debt_products` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`debtId` INTEGER NOT NULL, `productName` TEXT NOT NULL, `quantityMilli` INTEGER NOT NULL, " +
                    "`unitPriceMinor` INTEGER NOT NULL, `totalPriceMinor` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL, FOREIGN KEY(`debtId`) REFERENCES `debts`(`id`) " +
                    "ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_debt_products_debtId` ON `debt_products` (`debtId`)")
            db.execSQL(
                "INSERT INTO `debt_products` (`debtId`, `productName`, `quantityMilli`, `unitPriceMinor`, " +
                    "`totalPriceMinor`, `sortOrder`, `createdAt`) " +
                    "SELECT `id`, '', 1000, `originalAmountMinor`, `originalAmountMinor`, 0, `createdAt` FROM `debts`",
            )
        }
    }
}
