package com.kasho.app.data.repository

import com.kasho.app.core.money.CurrencyCode

/** Domain validation errors; mapped to localized messages in the UI layer. */
sealed class KashoError : Exception() {
    data object AmountRequired : KashoError()
    data object NameRequired : KashoError()
    data object WalletRequired : KashoError()
    data object SameWallet : KashoError()
    data class MissingRate(val currency: CurrencyCode) : KashoError()
    data object PaymentExceedsRemaining : KashoError()
    data object OriginalBelowPaid : KashoError()
    data object DebtSettled : KashoError()
    data object WalletInUse : KashoError()
    data object LastWallet : KashoError()
    data object DefaultCategory : KashoError()
    data object NotFound : KashoError()
    data object Overflow : KashoError()
    data object ProductRequired : KashoError()
    data object QuantityRequired : KashoError()
    data object LastProduct : KashoError()
}
