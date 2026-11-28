package com.kasho.app.ui.screens.debts

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.kasho.app.AppContainer
import com.kasho.app.R
import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.core.money.Money
import com.kasho.app.core.util.Dates
import com.kasho.app.data.db.entity.DebtDirection
import com.kasho.app.data.db.entity.DebtEntity
import com.kasho.app.data.repository.KashoError
import com.kasho.app.notifications.Notifications
import com.kasho.app.ui.components.AmountInput
import com.kasho.app.ui.components.CurrencyPickerDialog
import com.kasho.app.ui.components.DateField
import com.kasho.app.ui.components.GlassCard
import com.kasho.app.ui.components.KashoBackground
import com.kasho.app.ui.components.KashoTextField
import com.kasho.app.ui.components.KashoTopBar
import com.kasho.app.ui.components.Labels
import com.kasho.app.ui.components.PillTabs
import com.kasho.app.ui.components.WalletPicker
import com.kasho.app.ui.navigation.appContainer
import com.kasho.app.ui.navigation.kashoViewModel
import com.kasho.app.ui.screens.entry.EditorEvent
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class DebtForm(
    val loaded: Boolean = false,
    val existing: DebtEntity? = null,
    val direction: DebtDirection = DebtDirection.OWED_TO_ME,
    val person: String = "",
    val phone: String = "",
    val amount: String = "",
    val currency: CurrencyCode = CurrencyCode.USD,
    val date: LocalDate = Dates.today(),
    val dueDate: LocalDate? = null,
    val affectsWallet: Boolean = true,
    val walletId: Long? = null,
    val reminder: Boolean = true,
    val note: String = "",
    val saving: Boolean = false,
    val error: Throwable? = null,
)

class DebtEditorViewModel(private val container: AppContainer, private val id: Long, direction: DebtDirection) : ViewModel() {
    private val _form = MutableStateFlow(DebtForm(direction = direction))
    val form = _form.asStateFlow()
    private val _events = Channel<EditorEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            val d = container.data.filterNotNull().first()
            val debt = if (id != 0L) container.debts.get(id) else null
            if (debt != null) {
                _form.value = DebtForm(
                    loaded = true, existing = debt, direction = debt.direction, person = debt.personName,
                    phone = debt.phone.orEmpty(), amount = Money.toPlainInput(debt.originalAmountMinor, debt.currency),
                    currency = debt.currency, date = Dates.toLocalDate(debt.date),
                    dueDate = debt.dueDate?.let { Dates.toLocalDate(it) },
                    affectsWallet = debt.walletId != null,
                    walletId = debt.walletId ?: d.settings.defaultWalletId ?: d.activeWallets.firstOrNull()?.id,
                    reminder = debt.reminderEnabled, note = debt.note.orEmpty(),
                )
            } else {
                val w = d.settings.defaultWalletId?.let { d.walletById[it] }?.takeIf { !it.archived } ?: d.activeWallets.firstOrNull()
                _form.update { it.copy(loaded = true, walletId = w?.id, currency = w?.currency ?: d.base) }
            }
        }
    }

    fun update(block: (DebtForm) -> DebtForm) = _form.update { block(it).copy(error = null) }

    fun save() = viewModelScope.launch {
        val f = _form.value
        val minor = Money.parse(f.amount, f.currency)
        if (minor == null || minor <= 0) { _form.update { it.copy(error = KashoError.AmountRequired) }; return@launch }
        _form.update { it.copy(saving = true) }
        val base = f.existing ?: DebtEntity(
            direction = f.direction, personName = "", originalAmountMinor = 0, currency = f.currency,
            date = 0, createdAt = 0, updatedAt = 0,
        )
        runCatching {
            container.debts.saveDebt(
                base.copy(
                    direction = f.direction,
                    personName = f.person,
                    phone = f.phone,
                    originalAmountMinor = minor,
                    currency = f.currency,
                    walletId = if (f.affectsWallet) f.walletId else null,
                    walletAmountMinor = if (f.affectsWallet) base.walletAmountMinor else null,
                    date = Dates.toEpochMillis(f.date),
                    dueDate = f.dueDate?.let { Dates.toEpochMillis(it) },
                    reminderEnabled = f.reminder,
                    note = f.note,
                ),
            )
        }.onSuccess { _events.send(EditorEvent.Saved) }
            .onFailure { e -> _form.update { it.copy(saving = false, error = e) } }
    }
}

@Composable
fun DebtEditorScreen(nav: NavHostController, id: Long, directionArg: String) {
    val direction = runCatching { DebtDirection.valueOf(directionArg) }.getOrDefault(DebtDirection.OWED_TO_ME)
    val vm = kashoViewModel(key = "debt-$id-$directionArg") { DebtEditorViewModel(it, id, direction) }
    val form by vm.form.collectAsStateWithLifecycle()
    val data by appContainer().data.collectAsStateWithLifecycle()
    val d = data ?: return
    val context = LocalContext.current
    var currencyDialog by remember { mutableStateOf(false) }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) { vm.events.collect { nav.popBackStack() } }

    KashoBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            KashoTopBar(stringResource(if (id != 0L) R.string.edit_debt else R.string.new_debt), onBack = { nav.popBackStack() })
            if (!form.loaded) return@Column
            val owedToMe = form.direction == DebtDirection.OWED_TO_ME
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                PillTabs(
                    listOf(stringResource(R.string.owed_to_me), stringResource(R.string.i_owe)),
                    if (owedToMe) 0 else 1,
                    { i -> vm.update { it.copy(direction = if (i == 0) DebtDirection.OWED_TO_ME else DebtDirection.I_OWE) } },
                )
                Text(
                    stringResource(if (owedToMe) R.string.owed_to_me_explain else R.string.i_owe_explain),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                KashoTextField(form.person, { v -> vm.update { it.copy(person = v) } }, stringResource(R.string.person_name))
                KashoTextField(
                    form.phone, { v -> vm.update { it.copy(phone = v) } }, stringResource(R.string.phone_optional),
                    keyboardType = KeyboardType.Phone, ltr = true,
                )
                AmountInput(
                    form.amount, { v -> vm.update { it.copy(amount = v) } }, form.currency,
                    onCurrencyClick = { currencyDialog = true }, label = stringResource(R.string.original_amount),
                )
                form.existing?.let { ex ->
                    val paid = d.paidByDebt[ex.id] ?: 0
                    if (paid > 0) {
                        Text(
                            stringResource(R.string.already_paid, com.kasho.app.core.money.MoneyFormatter.format(paid, ex.currency)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                DateField(stringResource(R.string.date), form.date, { v -> v?.let { vm.update { f -> f.copy(date = it) } } })
                DateField(
                    stringResource(R.string.due_date_optional), form.dueDate,
                    { v -> vm.update { it.copy(dueDate = v) } }, clearable = true,
                )
                GlassCard(Modifier.fillMaxWidth(), padding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.record_in_wallet), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(if (owedToMe) R.string.record_in_wallet_lent else R.string.record_in_wallet_borrowed),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(form.affectsWallet, { v -> vm.update { it.copy(affectsWallet = v) } })
                    }
                    if (form.affectsWallet && d.activeWallets.size > 1) {
                        androidx.compose.foundation.layout.Spacer(Modifier.height(10.dp))
                        WalletPicker(d.wallets.filter { !it.archived || it.id == form.walletId }, form.walletId, { w -> vm.update { it.copy(walletId = w) } })
                    }
                }
                if (form.dueDate != null) {
                    GlassCard(Modifier.fillMaxWidth(), padding = 14.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.due_reminder), style = MaterialTheme.typography.titleSmall)
                                Text(stringResource(R.string.due_reminder_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(form.reminder, { v ->
                                vm.update { it.copy(reminder = v) }
                                if (v && Build.VERSION.SDK_INT >= 33 && !Notifications.canPost(context)) {
                                    notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            })
                        }
                    }
                }
                KashoTextField(form.note, { v -> vm.update { it.copy(note = v) } }, stringResource(R.string.note_optional), singleLine = false)
            }
            form.error?.let {
                Text(
                    Labels.error(context, it),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }
            Button(
                onClick = {
                    if (form.dueDate != null && form.reminder && Build.VERSION.SDK_INT >= 33 && !Notifications.canPost(context)) {
                        notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    vm.save()
                },
                enabled = !form.saving,
                modifier = Modifier.fillMaxWidth().padding(16.dp).navigationBarsPadding().height(56.dp),
                shape = RoundedCornerShape(18.dp),
            ) { Text(stringResource(R.string.save), style = MaterialTheme.typography.titleMedium) }
        }
    }
    if (currencyDialog) CurrencyPickerDialog(form.currency, { c -> vm.update { it.copy(currency = c) } }) { currencyDialog = false }
}

