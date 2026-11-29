package com.kasho.app.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kasho.app.AppContainer
import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.core.util.Dates
import com.kasho.app.data.db.entity.TransactionType
import com.kasho.app.data.repository.FinanceData
import com.kasho.app.data.update.UpdateCheckResult
import com.kasho.app.data.update.UpdateInfo
import com.kasho.app.domain.FinanceCalculator
import com.kasho.app.ui.components.ActivityBuilder
import com.kasho.app.ui.components.ActivityItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth

data class MonthPoint(val month: YearMonth, val income: Long, val expense: Long)

data class DashboardState(
    val data: FinanceData,
    val base: CurrencyCode,
    val totalBalance: Long,
    val month: YearMonth,
    val monthSummary: FinanceCalculator.PeriodSummary,
    val series: List<MonthPoint>,
    val debts: FinanceCalculator.DebtTotals,
    val budget: FinanceCalculator.BudgetProgress?,
    val topCategoryId: Long?,
    val topCategoryAmount: Long,
    val dailyAverage: Long,
    val recent: List<ActivityItem>,
    val missing: Set<CurrencyCode>,
    val hidden: Boolean,
    val isEmpty: Boolean,
    /** The month's income/expense in the secondary currency, from each record's frozen rate. */
    val monthSummary2: FinanceCalculator.PeriodSummary? = null,
    val secondary: CurrencyCode? = null,
    /** Today's expenses (main currency, frozen rates) and how many there are. */
    val todayExpense: Long = 0,
    val todayCount: Int = 0,
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {

    val state: StateFlow<DashboardState?> = container.data.filterNotNull().map { build(it) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _update = MutableStateFlow<UpdateInfo?>(null)
    val update: StateFlow<UpdateInfo?> = _update.asStateFlow()

    init {
        // Silent background check at most once per day, only if the user enabled it.
        viewModelScope.launch {
            val s = container.settings.current()
            val day = 24L * 60 * 60 * 1000
            if (com.kasho.app.BuildConfig.SELF_UPDATE && s.onboardingDone && s.autoUpdateCheck && System.currentTimeMillis() - s.lastUpdateCheck > day) {
                val r = container.updates.check()
                if (r is UpdateCheckResult.Available && r.info.version != s.skippedVersion) _update.value = r.info
            }
        }
    }

    fun dismissUpdate() { _update.value = null }

    fun toggleHidden() = viewModelScope.launch {
        container.settings.setHideBalances(!container.settings.current().hideBalances)
    }

    private fun build(d: FinanceData): DashboardState {
        val base = d.base
        val total = FinanceCalculator.totalBalance(d.wallets, d.balances, base, d.rates)
        val month = YearMonth.now(Dates.zone)
        val range = Dates.monthRange(month)
        val summary = FinanceCalculator.periodSummary(d.transactions, range, base, d.rates)
        val series = (5 downTo 0).map { back ->
            val m = month.minusMonths(back.toLong())
            val s = FinanceCalculator.periodSummary(d.transactions, Dates.monthRange(m), base, d.rates)
            MonthPoint(m, s.income, s.expense)
        }
        val debts = FinanceCalculator.debtTotals(d.debts, d.payments, base, d.rates, System.currentTimeMillis())
        val overall = d.budgets.firstOrNull { it.categoryId == null }
        val budget = overall?.let { FinanceCalculator.budgetProgress(it, d.transactions, range, d.rates) }
        val (breakdown, missingCats) = FinanceCalculator.categoryBreakdown(d.transactions, range, TransactionType.EXPENSE, base, d.rates)
        val daysElapsed = Dates.today().dayOfMonth.coerceAtLeast(1)
        val secondary = d.settings.currencyPair.secondary
        val summary2 = secondary?.let { FinanceCalculator.periodSummary(d.transactions, range, it, d.rates) }
        val todayStart = Dates.toEpochMillis(Dates.today())
        val todayRange = todayStart until Dates.toEpochMillis(Dates.today().plusDays(1))
        val today = FinanceCalculator.periodSummary(d.transactions, todayRange, base, d.rates)
        val todayCount = d.transactions.count { it.type == TransactionType.EXPENSE && it.date in todayRange }
        return DashboardState(
            data = d,
            base = base,
            totalBalance = total.amount,
            month = month,
            monthSummary = summary,
            series = series,
            debts = debts,
            budget = budget,
            topCategoryId = breakdown.firstOrNull()?.categoryId,
            topCategoryAmount = breakdown.firstOrNull()?.amount ?: 0,
            dailyAverage = summary.expense / daysElapsed,
            recent = ActivityBuilder.build(d).filter { it.kind != com.kasho.app.ui.components.ActivityKind.TRANSFER }.take(5),
            missing = total.missing + summary.missing + debts.missing + missingCats,
            hidden = d.settings.hideBalances,
            isEmpty = d.transactions.isEmpty() && d.debts.isEmpty(),
            monthSummary2 = summary2,
            secondary = secondary,
            todayExpense = today.expense,
            todayCount = todayCount,
        )
    }
}
