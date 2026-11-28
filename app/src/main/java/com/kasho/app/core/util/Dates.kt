package com.kasho.app.core.util

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** Date helpers. Dates are stored as epoch millis of the local day start. */
object Dates {
    val zone: ZoneId get() = ZoneId.systemDefault()

    fun today(): LocalDate = LocalDate.now(zone)

    fun toEpochMillis(date: LocalDate): Long = date.atStartOfDay(zone).toInstant().toEpochMilli()

    fun toLocalDate(epochMillis: Long): LocalDate = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()

    /** Inclusive start / exclusive end millis of a month. */
    fun monthRange(month: YearMonth): LongRange {
        val start = toEpochMillis(month.atDay(1))
        val end = toEpochMillis(month.plusMonths(1).atDay(1))
        return start until end
    }

    fun yearRange(year: Int): LongRange {
        val start = toEpochMillis(LocalDate.of(year, 1, 1))
        val end = toEpochMillis(LocalDate.of(year + 1, 1, 1))
        return start until end
    }
}
