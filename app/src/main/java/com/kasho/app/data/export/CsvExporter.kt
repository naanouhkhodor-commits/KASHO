package com.kasho.app.data.export

import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.core.money.Money
import com.kasho.app.core.util.Dates
import com.kasho.app.data.db.entity.DebtDirection
import com.kasho.app.data.db.entity.TransactionType
import com.kasho.app.data.repository.FinanceData

/**
 * Exports records to CSV (UTF-8 with BOM so spreadsheet apps show Arabic correctly).
 * Amounts are written as plain decimals in their original currency.
 */
class CsvExporter {

    data class Labels(
        val headers: List<String>,
        val expense: String,
        val income: String,
        val transfer: String,
        val debtToMe: String,
        val debtIOwe: String,
        val payment: String,
        val categoryName: (Long?) -> String,
    )

    fun export(data: FinanceData, range: LongRange?, labels: Labels): String {
        val rows = mutableListOf<Pair<Long, List<String>>>()
        fun inRange(d: Long) = range == null || d in range
        fun amt(m: Long, c: CurrencyCode) = Money.toMajor(m, c).toPlainString()
        fun wallet(id: Long?) = id?.let { data.walletById[it]?.name } ?: ""
        val conv = com.kasho.app.domain.SnapshotConverter(data.rates)

        for (t in data.transactions) {
            if (!inRange(t.date)) continue
            val type = when (t.type) {
                TransactionType.EXPENSE -> labels.expense
                TransactionType.INCOME -> labels.income
                TransactionType.TRANSFER -> labels.transfer
            }
            val walletCol = if (t.type == TransactionType.TRANSFER) "${wallet(t.walletId)} → ${wallet(t.toWalletId)}" else wallet(t.walletId)
            val cat = if (t.type == TransactionType.TRANSFER) "" else labels.categoryName(t.categoryId)
            val base = data.base
            val converted = conv.tx(t, base)
            val rate = com.kasho.app.domain.CurrencyMath.rateUsed(t.currency, base, t.baseCurrency, t.baseRate, t.secondCurrency, t.secondRate, data.rates)
            rows += t.date to listOf(
                Dates.toLocalDate(t.date).toString(), type, t.title, cat, walletCol,
                amt(t.amountMinor, t.currency), t.currency.name,
                converted?.let { amt(it, base) } ?: "", rate?.stripTrailingZeros()?.toPlainString() ?: "",
                t.note ?: "",
            )
        }
        for (d in data.debts) {
            if (!inRange(d.date)) continue
            val type = if (d.direction == DebtDirection.OWED_TO_ME) labels.debtToMe else labels.debtIOwe
            val rate = com.kasho.app.domain.CurrencyMath.rateUsed(d.currency, data.base, d.baseCurrency, d.baseRate, d.secondCurrency, d.secondRate, data.rates)
            rows += d.date to listOf(
                Dates.toLocalDate(d.date).toString(), type, d.personName, "", wallet(d.walletId),
                amt(d.originalAmountMinor, d.currency), d.currency.name,
                conv.debt(d, d.originalAmountMinor, data.base)?.let { amt(it, data.base) } ?: "", rate?.stripTrailingZeros()?.toPlainString() ?: "",
                d.note ?: "",
            )
        }
        for (p in data.payments) {
            if (!inRange(p.date)) continue
            val d = data.debtById[p.debtId] ?: continue
            val rate = com.kasho.app.domain.CurrencyMath.rateUsed(d.currency, data.base, p.baseCurrency, p.baseRate, p.secondCurrency, p.secondRate, data.rates)
            rows += p.date to listOf(
                Dates.toLocalDate(p.date).toString(), labels.payment, d.personName, "", wallet(p.walletId),
                amt(p.amountMinor, d.currency), d.currency.name,
                conv.payment(p, d.currency, data.base)?.let { amt(it, data.base) } ?: "", rate?.stripTrailingZeros()?.toPlainString() ?: "",
                p.note ?: "",
            )
        }
        val sb = StringBuilder("\uFEFF")
        sb.append(labels.headers.joinToString(",") { escape(it) }).append("\r\n")
        rows.sortedByDescending { it.first }.forEach { (_, cols) ->
            sb.append(cols.joinToString(",") { escape(it) }).append("\r\n")
        }
        return sb.toString()
    }

    companion object {
        fun escape(v: String): String {
            // Neutralize spreadsheet formula injection.
            val safe = if (v.isNotEmpty() && v[0] in "=+-@\t\r" && v.toBigDecimalOrNull() == null) "'$v" else v
            return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
                "\"" + safe.replace("\"", "\"\"") + "\""
            } else {
                safe
            }
        }
    }
}
