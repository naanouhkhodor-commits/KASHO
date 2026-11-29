package com.kasho.app.domain

/**
 * How a debt payment was made. Stored as [code] in `debt_payments.method`.
 * [appKeyword] finds the payment app installed on the phone by its name or package
 * (no hard-coded package ids); [storeQuery] is the Google Play search used when it isn't installed.
 */
enum class PaymentMethod(val code: String, val appKeyword: String? = null, val storeQuery: String? = null) {
    CASH("CASH"),
    WHISH("WHISH", appKeyword = "whish", storeQuery = "Whish Money"),
    OMT("OMT", appKeyword = "omt", storeQuery = "OMT Pay"),
    BANK("BANK"),
    OTHER("OTHER");

    companion object {
        fun fromCode(code: String?): PaymentMethod? = entries.firstOrNull { it.code == code }
    }
}
