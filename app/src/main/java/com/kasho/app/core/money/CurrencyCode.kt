package com.kasho.app.core.money

/**
 * Supported currencies. [decimals] is the number of minor-unit digits used for
 * storage: every amount is persisted as a Long count of minor units, never as a
 * floating point number.
 */
enum class CurrencyCode(val decimals: Int, val symbol: String?) {
    USD(2, "$"),
    EUR(2, "€"),
    LBP(0, null),
    SAR(2, null),
    AED(2, null),
    KWD(3, null),
    QAR(2, null),
    BHD(3, null),
    OMR(3, null),
    JOD(3, null),
    EGP(2, null),
    TRY(2, "₺"),
    GBP(2, "£"),
    CAD(2, null),
    AUD(2, null);

    companion object {
        fun fromCode(code: String?): CurrencyCode? =
            entries.firstOrNull { it.name.equals(code?.trim(), ignoreCase = true) }
    }
}
