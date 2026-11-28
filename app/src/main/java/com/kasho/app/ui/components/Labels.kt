package com.kasho.app.ui.components

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.kasho.app.R
import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.data.backup.BackupCrypto
import com.kasho.app.data.backup.InvalidBackupException
import com.kasho.app.data.db.entity.CategoryEntity
import com.kasho.app.data.repository.KashoError
import com.kasho.app.data.update.UpdateVerificationException
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

object Labels {
    @StringRes
    fun defaultCategory(key: String?): Int? = when (key) {
        "food" -> R.string.cat_food
        "shopping" -> R.string.cat_shopping
        "transport" -> R.string.cat_transport
        "bills" -> R.string.cat_bills
        "health" -> R.string.cat_health
        "home" -> R.string.cat_home
        "entertainment" -> R.string.cat_entertainment
        "education" -> R.string.cat_education
        "salary" -> R.string.cat_salary
        "profit" -> R.string.cat_profit
        "trade" -> R.string.cat_trade
        "freelance" -> R.string.cat_freelance
        "gifts" -> R.string.cat_gifts
        "other" -> R.string.cat_other
        else -> null
    }

    fun categoryName(context: Context, c: CategoryEntity?): String {
        if (c == null) return context.getString(R.string.cat_other)
        c.name?.takeIf { it.isNotBlank() }?.let { return it }
        return defaultCategory(c.defaultKey)?.let { context.getString(it) } ?: context.getString(R.string.cat_other)
    }

    @StringRes
    fun currencyName(c: CurrencyCode): Int = when (c) {
        CurrencyCode.USD -> R.string.cur_usd
        CurrencyCode.EUR -> R.string.cur_eur
        CurrencyCode.LBP -> R.string.cur_lbp
        CurrencyCode.SAR -> R.string.cur_sar
        CurrencyCode.AED -> R.string.cur_aed
        CurrencyCode.KWD -> R.string.cur_kwd
        CurrencyCode.QAR -> R.string.cur_qar
        CurrencyCode.BHD -> R.string.cur_bhd
        CurrencyCode.OMR -> R.string.cur_omr
        CurrencyCode.JOD -> R.string.cur_jod
        CurrencyCode.EGP -> R.string.cur_egp
        CurrencyCode.TRY -> R.string.cur_try
        CurrencyCode.GBP -> R.string.cur_gbp
        CurrencyCode.CAD -> R.string.cur_cad
        CurrencyCode.AUD -> R.string.cur_aud
    }

    fun error(context: Context, e: Throwable): String = when (e) {
        is KashoError.AmountRequired -> context.getString(R.string.err_amount)
        is KashoError.NameRequired -> context.getString(R.string.err_name)
        is KashoError.WalletRequired -> context.getString(R.string.err_wallet)
        is KashoError.SameWallet -> context.getString(R.string.err_same_wallet)
        is KashoError.MissingRate -> context.getString(R.string.err_missing_rate, e.currency.name)
        is KashoError.PaymentExceedsRemaining -> context.getString(R.string.err_payment_exceeds)
        is KashoError.OriginalBelowPaid -> context.getString(R.string.err_original_below_paid)
        is KashoError.DebtSettled -> context.getString(R.string.err_debt_settled)
        is KashoError.WalletInUse -> context.getString(R.string.err_wallet_in_use)
        is KashoError.LastWallet -> context.getString(R.string.err_last_wallet)
        is KashoError.DefaultCategory -> context.getString(R.string.err_default_category)
        is KashoError.NotFound -> context.getString(R.string.err_not_found)
        is KashoError.Overflow -> context.getString(R.string.err_amount)
        is KashoError.ProductRequired -> context.getString(R.string.err_product_required)
        is KashoError.QuantityRequired -> context.getString(R.string.err_quantity)
        is KashoError.LastProduct -> context.getString(R.string.err_last_product)
        is BackupCrypto.WrongPasswordException -> context.getString(R.string.err_wrong_password)
        is InvalidBackupException -> context.getString(R.string.err_invalid_backup)
        is UpdateVerificationException -> when (e.reason) {
            UpdateVerificationException.Reason.CHECKSUM -> context.getString(R.string.err_update_checksum)
            UpdateVerificationException.Reason.SIGNATURE -> context.getString(R.string.err_update_signature)
            UpdateVerificationException.Reason.PACKAGE -> context.getString(R.string.err_update_package)
            UpdateVerificationException.Reason.VERSION -> context.getString(R.string.err_update_version)
            UpdateVerificationException.Reason.SOURCE -> context.getString(R.string.err_update_source)
        }
        is java.io.IOException -> context.getString(R.string.err_network)
        else -> context.getString(R.string.err_generic)
    }

    fun locale(context: Context): Locale = context.resources.configuration.locales[0]

    fun date(context: Context, date: LocalDate): String =
        date.format(DateTimeFormatter.ofPattern("d MMM yyyy", locale(context)))

    fun relativeDay(context: Context, date: LocalDate, today: LocalDate): String = when (date) {
        today -> context.getString(R.string.today)
        today.minusDays(1) -> context.getString(R.string.yesterday)
        else -> if (date.year == today.year) {
            date.format(DateTimeFormatter.ofPattern("EEEE، d MMMM".takeIf { locale(context).language == "ar" } ?: "EEEE, d MMMM", locale(context)))
        } else {
            date(context, date)
        }
    }

    fun relativeDayShort(context: Context, date: LocalDate): String {
        val today = com.kasho.app.core.util.Dates.today()
        return when (date) {
            today -> context.getString(R.string.today)
            today.minusDays(1) -> context.getString(R.string.yesterday)
            else -> date(context, date)
        }
    }

    fun month(context: Context, m: YearMonth, withYear: Boolean = true): String {
        val name = m.month.getDisplayName(TextStyle.FULL_STANDALONE, locale(context))
        return if (withYear) "$name ${m.year}" else name
    }

    fun monthShort(context: Context, m: YearMonth): String =
        m.month.getDisplayName(TextStyle.SHORT_STANDALONE, locale(context))
}

@Composable
fun categoryLabel(c: CategoryEntity?): String = Labels.categoryName(LocalContext.current, c)
