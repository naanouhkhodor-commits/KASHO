package com.kasho.app.ui.screens.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kasho.app.AppContainer
import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.core.util.Dates
import com.kasho.app.data.repository.FinanceData
import com.kasho.app.ui.components.ActivityBuilder
import com.kasho.app.ui.components.ActivityItem
import com.kasho.app.ui.components.ActivityKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.time.YearMonth

/** KASHO manages spending: wallet transfers are not listed (their records are kept). */
enum class TypeFilter { ALL, EXPENSE, INCOME, DEBT, PAYMENT }
enum class PeriodFilter { ALL, THIS_MONTH, LAST_MONTH, THIS_YEAR, CUSTOM }

data class ActivityFilters(
    val query: String = "",
    val type: TypeFilter = TypeFilter.ALL,
    val period: PeriodFilter = PeriodFilter.ALL,
    val customStart: LocalDate? = null,
    val customEnd: LocalDate? = null,
    val categoryId: Long? = null,
)

data class DayGroup(val date: LocalDate, val items: List<ActivityItem>)

data class ActivityState(
    val data: FinanceData,
    val filters: ActivityFilters,
    val groups: List<DayGroup>,
    val count: Int,
    /** Sum of the filtered items when they are a single comparable kind (expense or income). */
    val total: Long?,
    val totalCurrency: CurrencyCode,
)

class ActivityViewModel(container: AppContainer) : ViewModel() {
    private val filters = MutableStateFlow(ActivityFilters())
    private val categoryNames = MutableStateFlow<Map<Long, String>>(emptyMap())

    val state: StateFlow<ActivityState?> = combine(container.data.filterNotNull(), filters, categoryNames) { d, f, names ->
        build(d, f, names)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setCategoryNames(names: Map<Long, String>) { categoryNames.value = names }
    fun setQuery(q: String) = filters.update { it.copy(query = q) }
    fun setType(t: TypeFilter) = filters.update {
        it.copy(type = t, categoryId = if (t == TypeFilter.EXPENSE || t == TypeFilter.INCOME) it.categoryId else null)
    }
    fun setPeriod(p: PeriodFilter, start: LocalDate? = null, end: LocalDate? = null) =
        filters.update { it.copy(period = p, customStart = start, customEnd = end) }
    fun setCategory(id: Long?) = filters.update { it.copy(categoryId = id) }

    private fun build(d: FinanceData, f: ActivityFilters, names: Map<Long, String>): ActivityState {
        val range: LongRange? = when (f.period) {
            PeriodFilter.ALL -> null
            PeriodFilter.THIS_MONTH -> Dates.monthRange(YearMonth.now(Dates.zone))
            PeriodFilter.LAST_MONTH -> Dates.monthRange(YearMonth.now(Dates.zone).minusMonths(1))
            PeriodFilter.THIS_YEAR -> Dates.yearRange(Dates.today().year)
            PeriodFilter.CUSTOM -> {
                val s = f.customStart ?: Dates.today()
                val e = f.customEnd ?: s
                Dates.toEpochMillis(s) until Dates.toEpochMillis(e.plusDays(1))
            }
        }
        val q = f.query.trim().lowercase()
        val items = ActivityBuilder.build(d).filter { item ->
            val typeOk = when (f.type) {
                TypeFilter.ALL -> true
                TypeFilter.EXPENSE -> item.kind == ActivityKind.EXPENSE
                TypeFilter.INCOME -> item.kind == ActivityKind.INCOME
                TypeFilter.DEBT -> item.kind == ActivityKind.DEBT
                TypeFilter.PAYMENT -> item.kind == ActivityKind.PAYMENT
            }
            typeOk && item.kind != ActivityKind.TRANSFER &&
                (range == null || item.date in range) &&
                (f.categoryId == null || item.categoryId == f.categoryId) &&
                (q.isEmpty() || matches(item, q, d, names))
        }
        val groups = items.groupBy { Dates.toLocalDate(it.date) }.map { (date, list) -> DayGroup(date, list) }
        val total = if (f.type == TypeFilter.EXPENSE || f.type == TypeFilter.INCOME) {
            val perCurrency = items.groupBy { it.currency }.mapValues { (_, l) -> l.sumOf { it.amountMinor } }
            d.rates.sumInto(perCurrency, d.base).amount
        } else {
            null
        }
        return ActivityState(d, f, groups, items.size, total, d.base)
    }

    private fun matches(item: ActivityItem, q: String, d: FinanceData, names: Map<Long, String>): Boolean {
        if (item.title.lowercase().contains(q)) return true
        if (item.note?.lowercase()?.contains(q) == true) return true
        if (item.categoryId?.let { names[it] }?.lowercase()?.contains(q) == true) return true
        if (item.walletId?.let { d.walletById[it]?.name }?.lowercase()?.contains(q) == true) return true
        val amountText = com.kasho.app.core.money.Money.toPlainInput(item.amountMinor, item.currency)
        return amountText.contains(q)
    }
}
