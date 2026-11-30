package com.kasho.app.data.repository

import androidx.room.withTransaction
import com.kasho.app.core.util.Dates
import com.kasho.app.data.db.KashoDatabase
import com.kasho.app.data.db.entity.RecurringExpenseEntity
import com.kasho.app.data.db.entity.TransactionType
import java.time.LocalDate
import java.time.YearMonth

/**
 * Monthly recurring expenses. Each one becomes an ordinary expense on its day of the month;
 * [postDue] catches up any months missed while the app was closed and never posts a month twice.
 */
class RecurringRepository(
    private val db: KashoDatabase,
    private val transactions: TransactionRepository,
    private val clock: Clock = SystemClock,
) {
    private val dao = db.recurringDao()
    val items = dao.observeAll()

    suspend fun save(item: RecurringExpenseEntity): Long {
        if (item.amountMinor <= 0) throw KashoError.AmountRequired
        if (item.title.isBlank()) throw KashoError.NameRequired
        val clean = item.copy(
            title = item.title.trim(),
            dayOfMonth = item.dayOfMonth.coerceIn(1, 28),
            createdAt = if (item.id == 0L) clock.now() else item.createdAt,
        )
        val id = dao.upsert(clean)
        postDue()
        return if (item.id == 0L) id else item.id
    }

    suspend fun setActive(id: Long, active: Boolean) {
        val item = dao.get(id) ?: return
        // Re-enabling starts from this month: paused months are not back-filled.
        val resume = if (active && !item.active) item.copy(active = true, startMonth = maxOf(item.startMonth, monthKey(YearMonth.from(Dates.today())))) else item.copy(active = active)
        dao.upsert(resume)
        if (active) postDue()
    }

    suspend fun delete(id: Long) = dao.delete(id)

    /** Records every due, not-yet-posted month for all active items. Returns how many expenses were added. */
    suspend fun postDue(today: LocalDate = Dates.today()): Int = db.withTransaction {
        var added = 0
        for (item in dao.getAll()) {
            if (!item.active) continue
            val months = dueMonths(item, today)
            if (months.isEmpty()) continue
            for (m in months) {
                transactions.saveEntry(
                    id = 0, type = TransactionType.EXPENSE, title = item.title, amountMinor = item.amountMinor,
                    currency = item.currency, walletId = item.walletId, categoryId = item.categoryId,
                    date = Dates.toEpochMillis(m.atDay(item.dayOfMonth.coerceIn(1, 28))), note = null,
                )
                added++
            }
            dao.upsert(item.copy(lastPostedMonth = monthKey(months.last())))
        }
        added
    }

    companion object {
        fun monthKey(m: YearMonth): Int = m.year * 100 + m.monthValue
        fun fromKey(k: Int): YearMonth = YearMonth.of(k / 100, k % 100)

        /** Months whose payment day has arrived and that were not posted yet (at most 24, to be safe). */
        fun dueMonths(item: RecurringExpenseEntity, today: LocalDate): List<YearMonth> {
            val first = item.lastPostedMonth?.let { fromKey(it).plusMonths(1) } ?: fromKey(item.startMonth)
            val current = YearMonth.from(today)
            val last = if (today.dayOfMonth >= item.dayOfMonth.coerceIn(1, 28)) current else current.minusMonths(1)
            if (first.isAfter(last)) return emptyList()
            val out = ArrayList<YearMonth>()
            var m = first
            while (!m.isAfter(last) && out.size < 24) { out += m; m = m.plusMonths(1) }
            return out
        }
    }
}
