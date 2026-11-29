package com.kasho.app.ui.screens.debts

import com.kasho.app.ui.glass.*
import com.kasho.app.ui.components.KashoBackground

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.ui.platform.testTag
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
import com.kasho.app.core.money.MoneyFormatter
import com.kasho.app.core.util.Dates
import com.kasho.app.data.db.entity.DebtDirection
import com.kasho.app.data.db.entity.DebtEntity
import com.kasho.app.data.repository.ProductInput
import com.kasho.app.domain.DebtMath
import com.kasho.app.notifications.Notifications
import com.kasho.app.ui.components.ConfirmDialog
import com.kasho.app.ui.components.CurrencyChip
import com.kasho.app.ui.components.CurrencyPickerDialog
import com.kasho.app.ui.components.DateField
import com.kasho.app.ui.components.KashoTopBar
import com.kasho.app.ui.components.Labels
import com.kasho.app.ui.components.LocalHaptics
import com.kasho.app.ui.components.PillTabs
import com.kasho.app.ui.components.WalletPicker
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

/** A product line in the new-debt form (kept in memory until the debt is saved). */
data class DraftLine(val key: Long, val draft: ProductDraft)

data class DebtForm(
    val loaded: Boolean = false,
    val existing: DebtEntity? = null,
    val direction: DebtDirection = DebtDirection.OWED_TO_ME,
    val person: String = "",
    val phone: String = "",
    val currency: CurrencyCode = CurrencyCode.USD,
    val lines: List<DraftLine> = emptyList(),
    val date: LocalDate = Dates.today(),
    val dueDate: LocalDate? = null,
    val affectsWallet: Boolean = true,
    val walletId: Long? = null,
    val reminder: Boolean = true,
    val note: String = "",
    val saving: Boolean = false,
    val error: Throwable? = null,
) {
    val isNew: Boolean get() = existing == null
}

class DebtEditorViewModel(private val container: AppContainer, private val id: Long, direction: DebtDirection) : ViewModel() {
    private val _form = MutableStateFlow(DebtForm(direction = direction))
    val form = _form.asStateFlow()
    private val _saved = Channel<Long>(Channel.BUFFERED)
    val saved = _saved.receiveAsFlow()
    private var nextKey = 1L

    init {
        viewModelScope.launch {
            val d = container.data.filterNotNull().first()
            val debt = if (id != 0L) container.debts.get(id) else null
            val defaultWallet = d.settings.defaultWalletId?.let { d.walletById[it] }?.takeIf { !it.archived } ?: d.activeWallets.firstOrNull()
            _form.value = if (debt != null) {
                DebtForm(
                    loaded = true, existing = debt, direction = debt.direction, person = debt.personName,
                    phone = debt.phone.orEmpty(), currency = debt.currency, date = Dates.toLocalDate(debt.date),
                    dueDate = debt.dueDate?.let { Dates.toLocalDate(it) }, affectsWallet = debt.walletId != null,
                    walletId = debt.walletId ?: defaultWallet?.id, reminder = debt.reminderEnabled, note = debt.note.orEmpty(),
                )
            } else {
                _form.value.copy(loaded = true, walletId = defaultWallet?.id, currency = defaultWallet?.currency ?: d.base)
            }
        }
    }

    fun update(block: (DebtForm) -> DebtForm) = _form.update { block(it).copy(error = null) }

    fun addLine(p: ProductDraft) = update { it.copy(lines = it.lines + DraftLine(nextKey++, p)) }
    fun editLine(key: Long, p: ProductDraft) = update { f -> f.copy(lines = f.lines.map { if (it.key == key) it.copy(draft = p) else it }) }
    fun removeLine(key: Long) = update { f -> f.copy(lines = f.lines.filterNot { it.key == key }) }

    fun total(f: DebtForm): Long? = runCatching {
        f.lines.fold(0L) { acc, l -> Math.addExact(acc, DebtMath.lineTotal(l.draft.quantityMilli, l.draft.unitPriceMinor, f.currency)) }
    }.getOrNull()

    fun save() = viewModelScope.launch {
        val f = _form.value
        if (f.saving) return@launch
        _form.update { it.copy(saving = true, error = null) }
        val base = f.existing ?: DebtEntity(
            direction = f.direction, personName = "", originalAmountMinor = 0, currency = f.currency,
            date = 0, createdAt = 0, updatedAt = 0,
        )
        val debt = base.copy(
            direction = f.direction,
            personName = f.person,
            phone = f.phone,
            currency = f.currency,
            walletId = if (f.affectsWallet) f.walletId else null,
            date = Dates.toEpochMillis(f.date),
            dueDate = f.dueDate?.let { Dates.toEpochMillis(it) },
            reminderEnabled = f.reminder,
            note = f.note,
        )
        runCatching {
            if (f.existing == null) {
                container.debts.createDebt(debt, f.lines.map { ProductInput(it.draft.name, it.draft.quantityMilli, it.draft.unitPriceMinor, Dates.toEpochMillis(it.draft.date)) })
            } else {
                container.debts.updateDebtInfo(debt); debt.id
            }
        }.onSuccess { _saved.send(it) }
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
    val haptics = LocalHaptics.current
    var currencyDialog by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var editingKey by remember { mutableStateOf<Long?>(null) }
    var deleteKey by remember { mutableStateOf<Long?>(null) }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    LaunchedEffect(Unit) {
        vm.saved.collect { savedId ->
            haptics.success()
            if (id == 0L) {
                // New debt: open its details so products and payments are right there.
                nav.popBackStack()
                nav.navigate(com.kasho.app.ui.navigation.Routes.debtDetail(savedId))
            } else {
                nav.popBackStack()
            }
        }
    }
    LaunchedEffect(form.error) { if (form.error != null) haptics.warning() }

    KashoBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            KashoTopBar(stringResource(if (id != 0L) R.string.edit_debt else R.string.new_debt), onBack = { nav.popBackStack() })
            if (!form.loaded) return@Column
            val owedToMe = form.direction == DebtDirection.OWED_TO_ME
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // 1. Side
                PillTabs(
                    listOf(stringResource(R.string.owed_to_me), stringResource(R.string.i_owe)),
                    if (owedToMe) 0 else 1,
                    { i -> haptics.tap(); vm.update { it.copy(direction = if (i == 0) DebtDirection.OWED_TO_ME else DebtDirection.I_OWE) } },
                )
                Text(
                    stringResource(if (owedToMe) R.string.owed_to_me_explain else R.string.i_owe_explain),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )

                // 2. Person
                GlassCard(Modifier.fillMaxWidth()) {
                    SectionTitle(stringResource(R.string.person))
                    Spacer(Modifier.height(8.dp))
                    GlassField(form.person, { v -> vm.update { it.copy(person = v) } }, stringResource(R.string.person_name), Modifier.testTag("debt_person"))
                    Spacer(Modifier.height(10.dp))
                    GlassField(form.phone, { v -> vm.update { it.copy(phone = v) } }, stringResource(R.string.phone_optional), keyboardType = KeyboardType.Phone, ltr = true)
                }

                // 3. Dates
                GlassCard(Modifier.fillMaxWidth()) {
                    SectionTitle(stringResource(R.string.dates))
                    Spacer(Modifier.height(8.dp))
                    DateField(stringResource(R.string.debt_date), form.date, { v -> v?.let { vm.update { f -> f.copy(date = it) } } })
                    Spacer(Modifier.height(10.dp))
                    DateField(stringResource(R.string.due_date_optional), form.dueDate, { v -> vm.update { it.copy(dueDate = v) } }, clearable = true)
                }

                // 4. Products
                GlassCard(Modifier.fillMaxWidth()) {
                    SectionTitle(stringResource(R.string.products)) {
                        if (form.isNew) CurrencyChip(form.currency) { haptics.tap(); currencyDialog = true } else CurrencyChip(form.currency, null)
                    }
                    // A new debt freezes today's rates when saved, so previews use today's rate.
                    val newDual = com.kasho.app.ui.components.DualDisplay.from(d)
                    if (form.isNew) {
                        Spacer(Modifier.height(6.dp))
                        // All products in one list inside this box, each with its own date.
                        form.lines.forEachIndexed { i, line ->
                            if (editingKey == line.key) {
                                ProductForm(
                                    form.currency, line.draft, { vm.editLine(line.key, it); editingKey = null }, { editingKey = null },
                                    dual = newDual, other = { m -> newDual.current(m, form.currency) },
                                )
                            } else {
                                val lt = runCatching { DebtMath.lineTotal(line.draft.quantityMilli, line.draft.unitPriceMinor, form.currency) }.getOrDefault(0)
                                ProductRow(
                                    line.draft.name, line.draft.quantityMilli, line.draft.unitPriceMinor, lt, form.currency,
                                    other = newDual.current(lt, form.currency), dual = newDual,
                                    onEdit = { adding = false; editingKey = line.key },
                                    onDelete = { deleteKey = line.key },
                                    date = line.draft.date,
                                    showDivider = i > 0,
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Reveal(adding) {
                            ProductForm(
                                form.currency, null, { vm.addLine(it); adding = false }, { adding = false },
                                dual = newDual, other = { m -> newDual.current(m, form.currency) },
                                defaultDate = form.date,
                            )
                        }
                        if (!adding) {
                            GlassSecondaryButton(
                                onClick = { haptics.tap(); editingKey = null; adding = true },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).testTag("add_product"),
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Icon(Icons.Filled.Add, null)
                                Spacer(Modifier.padding(4.dp))
                                Text(stringResource(R.string.add_product))
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.debt_total), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    vm.total(form)?.let { MoneyFormatter.format(it, form.currency) } ?: "—",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.testTag("debt_total"),
                                )
                                vm.total(form)?.let { newDual.current(it, form.currency) }?.let {
                                    Text(newDual.format(it), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    } else {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(R.string.products_managed_in_detail),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // 5. Wallet
                GlassCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.record_in_wallet), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(if (owedToMe) R.string.record_in_wallet_lent else R.string.record_in_wallet_borrowed),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        GlassSwitch(form.affectsWallet, { v -> haptics.tap(); vm.update { it.copy(affectsWallet = v) } })
                    }
                    if (form.affectsWallet && d.activeWallets.size > 1) {
                        Spacer(Modifier.height(10.dp))
                        WalletPicker(d.wallets.filter { !it.archived || it.id == form.walletId }, form.walletId, { w -> haptics.tap(); vm.update { it.copy(walletId = w) } })
                    }
                    if (form.dueDate != null) {
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.due_reminder), style = MaterialTheme.typography.titleSmall)
                                Text(stringResource(R.string.due_reminder_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            GlassSwitch(form.reminder, { v ->
                                haptics.tap()
                                vm.update { it.copy(reminder = v) }
                                if (v && Build.VERSION.SDK_INT >= 33 && !Notifications.canPost(context)) {
                                    notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            })
                        }
                    }
                }

                // 6. Note
                GlassField(form.note, { v -> vm.update { it.copy(note = v) } }, stringResource(R.string.note_optional), singleLine = false)
                Spacer(Modifier.height(8.dp))
            }
            form.error?.let {
                Text(
                    Labels.error(context, it),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }
            GlassButton(
                onClick = {
                    haptics.tap()
                    if (form.dueDate != null && form.reminder && Build.VERSION.SDK_INT >= 33 && !Notifications.canPost(context)) {
                        notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    vm.save()
                },
                enabled = !form.saving,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).navigationBarsPadding().height(50.dp).testTag("save_debt"),
                shape = RoundedCornerShape(18.dp),
            ) { Text(stringResource(R.string.save_debt), style = MaterialTheme.typography.titleMedium) }
        }
    }

    if (currencyDialog) CurrencyPickerDialog(form.currency, { c -> vm.update { it.copy(currency = c) } }) { currencyDialog = false }
    deleteKey?.let { key ->
        val line = form.lines.firstOrNull { it.key == key }
        ConfirmDialog(
            title = stringResource(R.string.delete_product_title),
            text = stringResource(R.string.delete_product_text, line?.draft?.name ?: ""),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = { haptics.warning(); vm.removeLine(key) },
            onDismiss = { deleteKey = null },
        )
    }
}

