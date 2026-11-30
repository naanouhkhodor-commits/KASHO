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

    /**
     * v2 -> v3: dual currency. Adds nullable exchange-rate snapshot columns; existing values are
     * untouched. Old rows are filled once at app start by SnapshotBackfill with the rates that are
     * current at that moment, and stay frozen afterwards.
     */
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            listOf(
                "ALTER TABLE `transactions` ADD COLUMN `baseCurrency` TEXT",
                "ALTER TABLE `transactions` ADD COLUMN `baseRate` TEXT",
                "ALTER TABLE `transactions` ADD COLUMN `baseAmountMinor` INTEGER",
                "ALTER TABLE `transactions` ADD COLUMN `secondCurrency` TEXT",
                "ALTER TABLE `transactions` ADD COLUMN `secondRate` TEXT",
                "ALTER TABLE `transactions` ADD COLUMN `secondAmountMinor` INTEGER",
                "ALTER TABLE `debts` ADD COLUMN `baseCurrency` TEXT",
                "ALTER TABLE `debts` ADD COLUMN `baseRate` TEXT",
                "ALTER TABLE `debts` ADD COLUMN `secondCurrency` TEXT",
                "ALTER TABLE `debts` ADD COLUMN `secondRate` TEXT",
                "ALTER TABLE `debt_payments` ADD COLUMN `baseCurrency` TEXT",
                "ALTER TABLE `debt_payments` ADD COLUMN `baseRate` TEXT",
                "ALTER TABLE `debt_payments` ADD COLUMN `secondCurrency` TEXT",
                "ALTER TABLE `debt_payments` ADD COLUMN `secondRate` TEXT",
            ).forEach(db::execSQL)
        }
    }

    /**
     * v3 -> v4: every product gets its own date. Column added with a default, then existing
     * products take their debt's date. Nothing else changes; no rows are removed.
     */
    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `debt_products` ADD COLUMN `date` INTEGER NOT NULL DEFAULT 0")
            db.execSQL(FILL_PRODUCT_DATES)
        }
    }

    /** v4 -> v5: payments remember how they were paid (cash, Whish Money, OMT, bank, other). Nullable, no data changes. */
    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `debt_payments` ADD COLUMN `method` TEXT")
        }
    }

    /** v5 -> v6: new table for monthly recurring expenses. Existing tables are untouched. */
    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `recurring_expenses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`title` TEXT NOT NULL, `amountMinor` INTEGER NOT NULL, `currency` TEXT NOT NULL, `walletId` INTEGER NOT NULL, " +
                    "`categoryId` INTEGER, `dayOfMonth` INTEGER NOT NULL, `startMonth` INTEGER NOT NULL, `lastPostedMonth` INTEGER, " +
                    "`active` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
            )
        }
    }

    /** Products without a date take their debt's date (used by the migration and after a restore). */
    const val FILL_PRODUCT_DATES =
        "UPDATE `debt_products` SET `date` = COALESCE((SELECT `date` FROM `debts` WHERE `debts`.`id` = `debt_products`.`debtId`), `createdAt`) WHERE `date` = 0"
}
