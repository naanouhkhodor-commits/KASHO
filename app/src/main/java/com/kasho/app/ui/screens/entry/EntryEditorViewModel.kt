package com.kasho.app.ui.screens.entry

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kasho.app.AppContainer
import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.core.money.Money
import com.kasho.app.core.util.Dates
import com.kasho.app.data.db.entity.CategoryEntity
import com.kasho.app.data.db.entity.CategoryType
import com.kasho.app.data.db.entity.TransactionType
import com.kasho.app.data.repository.KashoError
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class EntryForm(
    val loaded: Boolean = false,
    val id: Long = 0,
    val type: TransactionType = TransactionType.EXPENSE,
    val amount: String = "",
    val currency: CurrencyCode = CurrencyCode.USD,
    val title: String = "",
    val categoryId: Long? = null,
    val date: LocalDate = Dates.today(),
    val walletId: Long? = null,
    val note: String = "",
    val saving: Boolean = false,
    val error: Throwable? = null,
    val amountError: Boolean = false,
    /** Frozen rates of the record being edited (null for a new record). */
    val original: com.kasho.app.data.db.entity.TransactionEntity? = null,
)

sealed interface EditorEvent {
    data object Saved : EditorEvent
    data object Deleted : EditorEvent
}

class EntryEditorViewModel(
    private val container: AppContainer,
    initialType: TransactionType,
    private val id: Long,
) : ViewModel() {
    private val _form = MutableStateFlow(EntryForm(type = initialType))
    val form: StateFlow<EntryForm> = _form.asStateFlow()
    private val _events = Channel<EditorEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            val data = container.data.filterNotNull().first()
            if (id != 0L) {
                val t = container.transactions.get(id)
                if (t != null) {
                    _form.value = EntryForm(
                        loaded = true,
                        id = t.id,
                        type = t.type,
                        amount = Money.toPlainInput(t.amountMinor, t.currency),
                        currency = t.currency,
                        title = t.title,
                        categoryId = t.categoryId,
                        date = Dates.toLocalDate(t.date),
                        walletId = t.walletId,
                        note = t.note.orEmpty(),
                        original = t,
                    )
                    return@launch
                }
            }
            val wallet = data.settings.defaultWalletId?.let { data.walletById[it] }?.takeIf { !it.archived }
                ?: data.activeWallets.firstOrNull()
            _form.update { it.copy(loaded = true, walletId = wallet?.id, currency = wallet?.currency ?: data.base) }
        }
    }

    fun setType(t: TransactionType) = _form.update { it.copy(type = t, categoryId = null, error = null) }
    fun setAmount(v: String) = _form.update { it.copy(amount = v, amountError = false, error = null) }
    fun setCurrency(c: CurrencyCode) = _form.update { it.copy(currency = c, error = null) }
    fun setTitle(v: String) = _form.update { it.copy(title = v, error = null) }
    fun setCategory(id: Long) = _form.update { it.copy(categoryId = id, error = null) }
    fun setDate(d: LocalDate) = _form.update { it.copy(date = d) }
    fun setNote(v: String) = _form.update { it.copy(note = v) }

    fun setWallet(walletId: Long) = viewModelScope.launch {
        val data = container.data.value ?: return@launch
        val old = _form.value.walletId?.let { data.walletById[it] }
        val new = data.walletById[walletId] ?: return@launch
        _form.update {
            // Follow the wallet currency unless the user deliberately picked another currency.
            val cur = if (old == null || it.currency == old.currency) new.currency else it.currency
            it.copy(walletId = walletId, currency = cur, error = null)
        }
    }

    fun addCategory(name: String, iconKey: String, color: Long) = viewModelScope.launch {
        val type = if (_form.value.type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
        runCatching {
            container.categories.save(CategoryEntity(type = type, name = name, iconKey = iconKey, colorArgb = color, sortOrder = 100))
        }.onSuccess { newId -> _form.update { it.copy(categoryId = newId) } }
            .onFailure { e -> _form.update { it.copy(error = e) } }
    }

    fun save(defaultTitle: (Long?) -> String) = viewModelScope.launch {
        val f = _form.value
        if (f.saving) return@launch
        val minor = Money.parse(f.amount, f.currency)
        if (minor == null || minor <= 0) {
            _form.update { it.copy(amountError = true, error = KashoError.AmountRequired) }
            return@launch
        }
        val walletId = f.walletId ?: run {
            _form.update { it.copy(error = KashoError.WalletRequired) }
            return@launch
        }
        _form.update { it.copy(saving = true, error = null) }
        val data = container.data.value
        val type = if (f.type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
        val categoryId = f.categoryId
            ?: data?.categories?.firstOrNull { it.type == type && it.defaultKey == "other" }?.id
        val title = f.title.trim().ifEmpty { defaultTitle(categoryId) }
        runCatching {
            container.transactions.saveEntry(
                id = f.id, type = f.type, title = title, amountMinor = minor, currency = f.currency,
                walletId = walletId, categoryId = categoryId, date = Dates.toEpochMillis(f.date), note = f.note,
            )
        }.onSuccess {
            _events.send(EditorEvent.Saved)
        }.onFailure { e ->
            _form.update { it.copy(saving = false, error = e) }
        }
    }

    fun delete() = viewModelScope.launch {
        if (id == 0L) return@launch
        container.transactions.delete(id)
        _events.send(EditorEvent.Deleted)
    }
}
