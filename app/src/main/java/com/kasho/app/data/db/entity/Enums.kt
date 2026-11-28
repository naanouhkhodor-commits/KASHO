package com.kasho.app.data.db.entity

/** Stored by name. Never rename constants: names are persisted in the DB and backups. */
enum class TransactionType { EXPENSE, INCOME, TRANSFER }

enum class CategoryType { EXPENSE, INCOME }

enum class DebtDirection {
    /** Money others owe me (I lent it). */
    OWED_TO_ME,

    /** Money I owe others (I borrowed it). */
    I_OWE,
}
