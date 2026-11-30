package com.kasho.app.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.kasho.app.core.money.CurrencyCode
import kotlinx.serialization.Serializable

/**
 * All money columns are Long minor units of the column's currency.
 * Every entity is @Serializable so backups are a direct, lossless dump.
 */

@Serializable
@Entity(tableName = "wallets")
data class WalletEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val currency: CurrencyCode,
    val initialBalanceMinor: Long = 0,
    val iconKey: String = "wallet",
    val archived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long,
)

@Serializable
@Entity(tableName = "categories", indices = [Index("type")])
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: CategoryType,
    /** Key of a built-in category (localized at display time); null for user categories. */
    val defaultKey: String? = null,
    /** User-provided name. Overrides the localized default name when set. */
    val name: String? = null,
    val iconKey: String,
    val colorArgb: Long,
    val archived: Boolean = false,
    val sortOrder: Int = 0,
)

/**
 * Expense, income and transfer records.
 *
 * - EXPENSE / INCOME: [amountMinor] in [currency] (the original currency the user entered),
 *   [walletAmountMinor] is the same value in the wallet's currency (frozen at entry time).
 * - TRANSFER: moves [walletAmountMinor] out of [walletId] and [toAmountMinor] into [toWalletId].
 *   Transfers are never counted as income or expense.
 */
@Serializable
@Entity(
    tableName = "transactions",
    indices = [Index("date"), Index("walletId"), Index("toWalletId"), Index("categoryId"), Index("type")],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: TransactionType,
    val title: String,
    val amountMinor: Long,
    val currency: CurrencyCode,
    val walletId: Long,
    val walletAmountMinor: Long,
    val toWalletId: Long? = null,
    val toAmountMinor: Long? = null,
    val categoryId: Long? = null,
    val date: Long,
    val note: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    /**
     * Exchange-rate snapshot frozen when the record was saved (dual currency, DB v3):
     * the primary ("base") and secondary currencies at that time, the rate from [currency]
     * to each (BigDecimal string, "1 [currency] = rate"), and the converted amounts.
     * Reports read these, so changing today's rates never rewrites history.
     */
    val baseCurrency: CurrencyCode? = null,
    val baseRate: String? = null,
    val baseAmountMinor: Long? = null,
    val secondCurrency: CurrencyCode? = null,
    val secondRate: String? = null,
    val secondAmountMinor: Long? = null,
)

/**
 * A debt is NOT income or expense. [originalAmountMinor] is the debt total: the sum of its
 * products (see [DebtProductEntity]). Paid and remaining amounts are always derived from
 * the payments so they can never drift out of sync.
 * When [walletId] is set, the initial cash movement
 * (lending money out / receiving borrowed money) is applied to that wallet using
 * [walletAmountMinor] (in the wallet currency).
 */
@Serializable
@Entity(tableName = "debts", indices = [Index("direction"), Index("dueDate")])
data class DebtEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val direction: DebtDirection,
    val personName: String,
    val phone: String? = null,
    val originalAmountMinor: Long,
    val currency: CurrencyCode,
    val walletId: Long? = null,
    val walletAmountMinor: Long? = null,
    val date: Long,
    val dueDate: Long? = null,
    val note: String? = null,
    val reminderEnabled: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long,
    /** Rate snapshot from the debt currency, frozen when the debt was created (DB v3). */
    val baseCurrency: CurrencyCode? = null,
    val baseRate: String? = null,
    val secondCurrency: CurrencyCode? = null,
    val secondRate: String? = null,
)

/**
 * One product line of a debt (e.g. "Phone 1 × $250"). The debt total
 * ([DebtEntity.originalAmountMinor]) is always the sum of its products' [totalPriceMinor].
 *
 * [quantityMilli] is the quantity in thousandths (1000 = 1) so fractional quantities such
 * as 1.5 kg stay exact. An empty [productName] marks the single line created by the
 * v1 -> v2 migration for debts recorded before products existed.
 */
@Serializable
@Entity(
    tableName = "debt_products",
    indices = [Index("debtId")],
    foreignKeys = [
        ForeignKey(
            entity = DebtEntity::class,
            parentColumns = ["id"],
            childColumns = ["debtId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class DebtProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val debtId: Long,
    val productName: String,
    val quantityMilli: Long,
    val unitPriceMinor: Long,
    val totalPriceMinor: Long,
    val sortOrder: Int = 0,
    val createdAt: Long,
    /**
     * The day the product was taken (start-of-day epoch millis). Added in DB v4; older products
     * get their debt's date. 0 only exists transiently (e.g. an old backup) and means "debt date".
     */
    @androidx.room.ColumnInfo(defaultValue = "0") val date: Long = 0,
)

/** A payment against a debt, in the debt's currency. Optionally moves cash in a wallet. */
@Serializable
@Entity(
    tableName = "debt_payments",
    indices = [Index("debtId"), Index("date")],
    foreignKeys = [
        ForeignKey(
            entity = DebtEntity::class,
            parentColumns = ["id"],
            childColumns = ["debtId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class DebtPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val debtId: Long,
    val amountMinor: Long,
    val walletId: Long? = null,
    val walletAmountMinor: Long? = null,
    val date: Long,
    val note: String? = null,
    val createdAt: Long,
    /** Rate snapshot from the debt currency at the time of the payment (DB v3). */
    val baseCurrency: CurrencyCode? = null,
    val baseRate: String? = null,
    val secondCurrency: CurrencyCode? = null,
    val secondRate: String? = null,
    /** How it was paid (DB v5): a [com.kasho.app.domain.PaymentMethod] code; null = not recorded. */
    val method: String? = null,
)

/** Monthly spending limit. [categoryId] null = overall monthly budget. */
@Serializable
@Entity(tableName = "budgets", indices = [Index("categoryId")])
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long? = null,
    val amountMinor: Long,
    val currency: CurrencyCode,
    val createdAt: Long,
)

@Serializable
@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val targetMinor: Long,
    val savedMinor: Long = 0,
    val currency: CurrencyCode,
    val targetDate: Long? = null,
    val createdAt: Long,
)

/**
 * Manual exchange rate. [valueInReference] is a BigDecimal string: the value of one
 * unit of [currency] in a fixed reference unit. See ExchangeRates.
 */
@Serializable
@Entity(tableName = "exchange_rates")
data class ExchangeRateEntity(
    @PrimaryKey val currency: CurrencyCode,
    val valueInReference: String,
    val updatedAt: Long,
)

/**
 * A fixed monthly expense (rent, subscription, generator...). On [dayOfMonth] of every month
 * from [startMonth] (yyyyMM) an ordinary expense is recorded for it; [lastPostedMonth] is the
 * last month already recorded, so nothing is ever posted twice. DB v6.
 */
@Serializable
@Entity(tableName = "recurring_expenses")
data class RecurringExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val amountMinor: Long,
    val currency: CurrencyCode,
    val walletId: Long,
    val categoryId: Long? = null,
    val dayOfMonth: Int,
    val startMonth: Int,
    val lastPostedMonth: Int? = null,
    val active: Boolean = true,
    val createdAt: Long,
)
