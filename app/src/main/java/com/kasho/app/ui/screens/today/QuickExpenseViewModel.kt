package com.kasho.app.ui.screens.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kasho.app.AppContainer
import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.core.money.Money
import com.kasho.app.core.util.Dates
import com.kasho.app.data.db.entity.CategoryEntity
import com.kasho.app.data.db.entity.CategoryType
import com.kasho.app.data.db.entity.TransactionType
import com.kasho.app.data.repository.FinanceData
import com.kasho.app.data.repository.KashoError
import com.kasho.app.domain.FinanceCalculator
import com.kasho.app.ui.components.ActivityBuilder
import com.kasho.app.ui.components.ActivityItem
import com.kasho.app.ui.components.ActivityKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate

/** What the user is typing in the quick-expense form. */
data class QuickForm(
    val amount: String = "",
    val title: String = "",
    /** Null = follow the suggested (most used) category until the user picks one. */
    val categoryId: Long? = null,
    val date: LocalDate = Dates.today(),
    val walletId: Long? = null,
    val saving: Boolean = false,
    val amountError: Boolean = false,
    val error: Throwable? = null,
)

data class TodayState(
    val data: FinanceData,
    val day: LocalDate,
    /** The day's expenses converted to the main currency with each record's own frozen rate. */
    val total: Long,
    val base: CurrencyCode,
    val secondaryTotal: Long?,
    val secondary: CurrencyCode?,
    val items: List<ActivityItem>,
    /** Expense categories, most used in the last 60 days first. */
    val categories: List<CategoryEntity>,
    val suggestedCategoryId: Long?,
    val walletId: Long?,
    val currency: CurrencyCode,
    val missing: Set<CurrencyCode>,
)

sealed interface QuickEvent {
    data object Added : QuickEvent
    data object Deleted : QuickEvent
}

/**
 * Fast daily expense entry: amount, optional name, category, date (today by default).
 * Saving is serialized (mutex + saving flag), so a double tap can never record the same expense twice.
 */
class QuickExpenseViewModel(private val container: AppContainer) : ViewModel() {

    private val _form = MutableStateFlow(QuickForm())
    val form: StateFlow<QuickForm> = _form.asStateFlow()

    private val _events = Channel<QuickEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val saveLock = Mutex()

    /** The list follows the form's date, so picking yesterday shows yesterday's expenses. */
    val state: StateFlow<TodayState?> = combine(
        container.data.filterNotNull(),
        _form.map { it.date }.distinctUntilChanged(),
    ) { d, day -> build(d, day) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setAmount(v: String) = _form.update { it.copy(amount = v, amountError = false, error = null) }
    fun setTitle(v: String) = _form.update { it.copy(title = v, error = null) }
    fun setCategory(id: Long) = _form.update { it.copy(categoryId = id, error = null) }
    fun setDate(d: LocalDate) = _form.update { it.copy(date = d) }
    fun setWallet(id: Long) = _form.update { it.copy(walletId = id, error = null) }

    fun add(defaultTitle: (Long?) -> String) = viewModelScope.launch {
        if (!saveLock.tryLock()) return@launch // a save is already running: ignore the extra tap
        try {
            val f = _form.value
            val s = state.value ?: return@launch
            val walletId = f.walletId ?: s.walletId ?: run {
                _form.update { it.copy(error = KashoError.WalletRequired) }
                return@launch
            }
            val currency = s.data.walletById[walletId]?.currency ?: s.currency
            val minor = Money.parse(f.amount, currency)
            if (minor == null || minor <= 0) {
                _form.update { it.copy(amountError = true, error = KashoError.AmountRequired) }
                return@launch
            }
            _form.update { it.copy(saving = true, error = null) }
            val categoryId = f.categoryId ?: s.suggestedCategoryId
            val title = f.title.trim().ifEmpty { defaultTitle(categoryId) }
            runCatching {
                container.transactions.saveEntry(
                    id = 0, type = TransactionType.EXPENSE, title = title, amountMinor = minor, currency = currency,
                    walletId = walletId, categoryId = categoryId, date = Dates.toEpochMillis(f.date), note = null,
                )
            }.onSuccess {
                // Keep the category and date for the next entry; clear what was typed.
                _form.update { it.copy(amount = "", title = "", saving = false, categoryId = categoryId) }
                _events.send(QuickEvent.Added)
            }.onFailure { e ->
                _form.update { it.copy(saving = false, error = e) }
            }
        } finally {
            saveLock.unlock()
        }
    }

    fun delete(id: Long) = viewModelScope.launch {
        container.transactions.delete(id)
        _events.send(QuickEvent.Deleted)
    }

    private fun build(d: FinanceData, day: LocalDate): TodayState {
        val start = Dates.toEpochMillis(day)
        val end = Dates.toEpochMillis(day.plusDays(1))
        val range = start until end
        val base = d.base
        val summary = FinanceCalculator.periodSummary(d.transactions, range, base, d.rates)
        val secondary = d.settings.currencyPair.secondary
        val secondaryTotal = secondary?.let { FinanceCalculator.periodSummary(d.transactions, range, it, d.rates).expense }
        val items = ActivityBuilder.build(d)
            .filter { it.kind == ActivityKind.EXPENSE && it.date in range }
            .sortedWith(compareByDescending<ActivityItem> { it.createdAt }.thenByDescending { it.recordId })

        // Most used expense categories in the last 60 days first, then the user's own order.
        val since = Dates.toEpochMillis(Dates.today().minusDays(60))
        val usage = d.transactions
            .filter { it.type == TransactionType.EXPENSE && it.date >= since && it.categoryId != null }
            .groupingBy { it.categoryId!! }.eachCount()
        val categories = d.categories
            .filter { it.type == CategoryType.EXPENSE && !it.archived }
            .sortedWith(compareByDescending<CategoryEntity> { usage[it.id] ?: 0 }.thenBy { it.sortOrder }.thenBy { it.id })
        val lastUsed = d.transactions
            .filter { it.type == TransactionType.EXPENSE && it.categoryId != null }
            .maxByOrNull { it.createdAt }?.categoryId
            ?.takeIf { id -> categories.any { it.id == id } }

        val wallet = d.settings.defaultWalletId?.let { d.walletById[it] }?.takeIf { !it.archived }
            ?: d.activeWallets.firstOrNull()
        return TodayState(
            data = d,
            day = day,
            total = summary.expense,
            base = base,
            secondaryTotal = secondaryTotal,
            secondary = secondary,
            items = items,
            categories = categories,
            suggestedCategoryId = lastUsed ?: categories.firstOrNull()?.id,
            walletId = wallet?.id,
            currency = wallet?.currency ?: base,
            missing = summary.missing,
        )
    }
}
