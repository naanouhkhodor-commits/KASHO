package com.kasho.app.ui.screens.entry

import androidx.compose.foundation.layout.heightIn
import com.kasho.app.ui.glass.*

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.kasho.app.AppContainer
import com.kasho.app.R
import com.kasho.app.core.money.Money
import com.kasho.app.core.util.Dates
import com.kasho.app.data.repository.KashoError
import com.kasho.app.ui.components.AmountInput
import com.kasho.app.ui.components.ConfirmDialog
import com.kasho.app.ui.components.DateField
import com.kasho.app.ui.components.EmptyState
import com.kasho.app.ui.components.KashoBackground
import com.kasho.app.ui.components.KashoTextField
import com.kasho.app.ui.components.KashoTopBar
import com.kasho.app.ui.components.Labels
import com.kasho.app.ui.components.WalletPicker
import com.kasho.app.ui.components.WarningBanner
import com.kasho.app.ui.navigation.Routes
import com.kasho.app.ui.navigation.appContainer
import com.kasho.app.ui.navigation.kashoViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class TransferForm(
    val loaded: Boolean = false,
    val id: Long = 0,
    val fromId: Long? = null,
    val toId: Long? = null,
    val amount: String = "",
    val received: String = "",
    val receivedEdited: Boolean = false,
    val date: LocalDate = Dates.today(),
    val note: String = "",
    val saving: Boolean = false,
    val error: Throwable? = null,
)

class TransferViewModel(private val container: AppContainer, private val id: Long) : ViewModel() {
    private val _form = MutableStateFlow(TransferForm())
    val form = _form.asStateFlow()
    private val _events = Channel<EditorEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            val d = container.data.filterNotNull().first()
            val t = if (id != 0L) container.transactions.get(id) else null
            if (t != null) {
                val to = t.toWalletId?.let { d.walletById[it] }
                _form.value = TransferForm(
                    loaded = true, id = t.id, fromId = t.walletId, toId = t.toWalletId,
                    amount = Money.toPlainInput(t.amountMinor, t.currency),
                    received = if (to != null && t.toAmountMinor != null) Money.toPlainInput(t.toAmountMinor, to.currency) else "",
                    receivedEdited = true,
                    date = Dates.toLocalDate(t.date), note = t.note.orEmpty(),
                )
            } else {
                val active = d.activeWallets
                _form.value = TransferForm(loaded = true, fromId = active.getOrNull(0)?.id, toId = active.getOrNull(1)?.id)
            }
        }
    }

    private fun recompute(f: TransferForm): TransferForm {
        if (f.receivedEdited) return f
        val d = container.data.value ?: return f
        val from = f.fromId?.let { d.walletById[it] } ?: return f
        val to = f.toId?.let { d.walletById[it] } ?: return f
        if (from.currency == to.currency) return f.copy(received = "")
        val minor = Money.parse(f.amount, from.currency) ?: return f.copy(received = "")
        val conv = d.rates.convert(minor, from.currency, to.currency) ?: return f.copy(received = "")
        return f.copy(received = Money.toPlainInput(conv, to.currency))
    }

    fun setFrom(id: Long) = _form.update { recompute(it.copy(fromId = id, receivedEdited = false, error = null)) }
    fun setTo(id: Long) = _form.update { recompute(it.copy(toId = id, receivedEdited = false, error = null)) }
    fun swap() = _form.update { recompute(it.copy(fromId = it.toId, toId = it.fromId, receivedEdited = false)) }
    fun setAmount(v: String) = _form.update { recompute(it.copy(amount = v, error = null)) }
    fun setReceived(v: String) = _form.update { it.copy(received = v, receivedEdited = true, error = null) }
    fun setDate(v: LocalDate) = _form.update { it.copy(date = v) }
    fun setNote(v: String) = _form.update { it.copy(note = v) }

    fun save(title: String) = viewModelScope.launch {
        val f = _form.value
        val d = container.data.value ?: return@launch
        val from = f.fromId?.let { d.walletById[it] }
        val to = f.toId?.let { d.walletById[it] }
        if (from == null || to == null) { _form.update { it.copy(error = KashoError.WalletRequired) }; return@launch }
        val amount = Money.parse(f.amount, from.currency)
        if (amount == null || amount <= 0) { _form.update { it.copy(error = KashoError.AmountRequired) }; return@launch }
        val received = if (from.currency == to.currency) amount else Money.parse(f.received, to.currency)
        _form.update { it.copy(saving = true) }
        runCatching {
            container.transactions.saveTransfer(f.id, from.id, to.id, amount, received, Dates.toEpochMillis(f.date), f.note, title)
        }.onSuccess { _events.send(EditorEvent.Saved) }
            .onFailure { e -> _form.update { it.copy(saving = false, error = e) } }
    }

    fun delete() = viewModelScope.launch {
        if (id != 0L) container.transactions.delete(id)
        _events.send(EditorEvent.Deleted)
    }
}

@Composable
fun TransferEditorScreen(nav: NavHostController, id: Long) {
    val vm = kashoViewModel(key = "transfer-$id") { TransferViewModel(it, id) }
    val form by vm.form.collectAsStateWithLifecycle()
    val data by appContainer().data.collectAsStateWithLifecycle()
    val d = data ?: return
    val context = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.events.collect { nav.popBackStack() } }

    KashoBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            KashoTopBar(
                stringResource(if (form.id != 0L) R.string.edit_transfer else R.string.new_transfer),
                onBack = { nav.popBackStack() },
                actions = {
                    if (form.id != 0L) GlassIconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.delete)) }
                },
            )
            if (!form.loaded) return@Column
            val wallets = d.wallets.filter { !it.archived || it.id == form.fromId || it.id == form.toId }
            if (wallets.size < 2) {
                EmptyState(
                    icon = Icons.Filled.SwapVert,
                    title = stringResource(R.string.transfer_needs_wallets_title),
                    message = stringResource(R.string.transfer_needs_wallets_message),
                    action = stringResource(R.string.manage_wallets),
                    onAction = { nav.navigate(Routes.WALLETS) },
                )
                return@Column
            }
            val from = form.fromId?.let { d.walletById[it] }
            val to = form.toId?.let { d.walletById[it] }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(stringResource(R.string.transfer_explain), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.from_wallet), style = MaterialTheme.typography.titleSmall)
                WalletPicker(wallets, form.fromId, vm::setFrom)
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    GlassIconButton(onClick = vm::swap) { Icon(Icons.Filled.SwapVert, stringResource(R.string.swap)) }
                }
                Text(stringResource(R.string.to_wallet), style = MaterialTheme.typography.titleSmall)
                WalletPicker(wallets, form.toId, vm::setTo)
                if (from != null) {
                    AmountInput(form.amount, vm::setAmount, from.currency, onCurrencyClick = null)
                }
                if (from != null && to != null && from.currency != to.currency) {
                    if (!d.rates.has(from.currency) || !d.rates.has(to.currency)) {
                        WarningBanner(
                            stringResource(R.string.rate_needed, from.currency.name, to.currency.name),
                            action = stringResource(R.string.set_rates),
                            onAction = { nav.navigate(Routes.RATES) },
                        )
                    }
                    AmountInput(form.received, vm::setReceived, to.currency, onCurrencyClick = null, label = stringResource(R.string.amount_received))
                }
                DateField(stringResource(R.string.date), form.date, { it?.let(vm::setDate) })
                KashoTextField(form.note, vm::setNote, stringResource(R.string.note_optional), singleLine = false)
            }
            form.error?.let {
                Text(
                    Labels.error(context, it),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }
            val title = stringResource(R.string.transfer)
            GlassButton(
                onClick = { vm.save(title) },
                enabled = !form.saving,
                modifier = Modifier.fillMaxWidth().padding(16.dp).navigationBarsPadding().heightIn(min = 50.dp),
                shape = RoundedCornerShape(18.dp),
            ) { Text(stringResource(R.string.save), style = MaterialTheme.typography.titleMedium) }
        }
    }
    if (confirmDelete) {
        ConfirmDialog(
            stringResource(R.string.delete_record_title), stringResource(R.string.delete_record_text),
            stringResource(R.string.delete), vm::delete, { confirmDelete = false },
        )
    }
}
