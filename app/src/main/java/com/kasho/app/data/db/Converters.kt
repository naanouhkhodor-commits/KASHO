package com.kasho.app.data.db

import androidx.room.TypeConverter
import com.kasho.app.core.money.CurrencyCode

class Converters {
    @TypeConverter
    fun currencyToString(c: CurrencyCode): String = c.name

    @TypeConverter
    fun stringToCurrency(s: String): CurrencyCode = CurrencyCode.valueOf(s)

    @TypeConverter
    fun nullableCurrencyToString(c: CurrencyCode?): String? = c?.name

    @TypeConverter
    fun stringToNullableCurrency(s: String?): CurrencyCode? = s?.let { CurrencyCode.fromCode(it) }
}
