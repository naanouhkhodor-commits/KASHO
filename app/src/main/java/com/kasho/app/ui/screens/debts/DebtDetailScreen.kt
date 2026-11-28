package com.kasho.app.ui.screens.debts

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PriceCheck
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kasho.app.R
import com.kasho.app.core.money.Money
import com.kasho.app.core.money.MoneyFormatter
import com.kasho.app.core.util.Dates
import com.kasho.app.data.db.entity.DebtDirection
import com.kasho.app.data.db.entity.DebtEntity
import com.kasho.app.data.repository.FinanceData
import com.kasho.app.ui.components.AmountText
import com.kasho.app.ui.components.ConfirmDialog
import com.kasho.app.ui.components.DateField
import com.kasho.app.ui.components.GlassCard
import com.kasho.app.ui.components.IconTile
import com.kasho.app.ui.components.KashoBackground
import com.kasho.app.ui.components.KashoProgress
import com.kasho.app.ui.components.KashoTopBar
import com.kasho.app.ui.components.Labels
import com.kasho.app.ui.components.SectionHeader
import com.kasho.app.ui.components.WalletPicker
import com.kasho.app.ui.navigation.Routes
import com.kasho.app.ui.navigation.appContainer
import com.kasho.app.ui.theme.Kasho
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun DebtDetailScreen(nav: NavHostController, id: Long, openPayment: Boolean) {
    val container = appContainer()
    val data by container.data.collectAsStateWithLifecycle()
    val d = data ?: return
    val debt = d.debtById[id]
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var payDialog by rememberSaveable { mutableStateOf(openPayment) }
    var settleDialog by remember { mutableStateOf(false) }
    var deleteDialog by remember { mutableStateOf(false) }
    var deletePaymentId by remember { mutableStateOf<Long?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    if (debt == null) {
        // Deleted (or not found): leave the screen.
        androidx.compose.runtime.LaunchedEffect(Unit) { nav.popBackStack() }
        return
    }
    val paid = d.paidByDebt[debt.id] ?: 0
    val remaining = d.remaining(debt)
    val payments = d.payments.filter { it.debtId == debt.id }
    val owedToMe = debt.direction == DebtDirection.OWED_TO_ME
    val now = System.currentTimeMillis()

    KashoBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            KashoTopBar(debt.personName, onBack = { nav.popBackStack() }, actions = {
                IconButton(onClick = { nav.navigate(Routes.debtEdit(debt.id, debt.direction.name)) }) {
                    Icon(Icons.Filled.Edit, stringResource(R.string.edit))
                }
                IconButton(onClick = { deleteDialog = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.delete)) }
            })
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text(
                            stringResource(if (owedToMe) R.string.owes_you else R.string.you_owe),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        AmountText(
                            remaining, debt.currency,
                            style = MaterialTheme.typography.displaySmall,
                            color = if (remaining == 0L) Kasho.colors.income else if (owedToMe) Kasho.colors.income else Kasho.colors.expense,
                        )
                        Spacer(Modifier.height(8.dp))
                        KashoProgress(
                            if (debt.originalAmountMinor > 0) paid.toFloat() / debt.originalAmountMinor else 0f,
                            color = if (remaining == 0L) Kasho.colors.income else MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            stringResource(R.string.paid_of, MoneyFormatter.format(paid, debt.currency), MoneyFormatter.format(debt.originalAmountMinor, debt.currency)),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (remaining == 0L) {
                            Text(stringResource(R.string.fully_settled), style = MaterialTheme.typography.titleSmall, color = Kasho.colors.income)
                        }
                        Spacer(Modifier.height(12.dp))
                        InfoLine(stringResource(R.string.date), Labels.date(context, Dates.toLocalDate(debt.date)))
                        debt.dueDate?.let {
                            val overdue = remaining > 0 && it < now
                            InfoLine(
                                stringResource(R.string.due_date),
                                Labels.date(context, Dates.toLocalDate(it)) + if (overdue) " · " + stringResource(R.string.overdue) else "",
                                if (overdue) Kasho.colors.expense else null,
                            )
                        }
                        debt.walletId?.let { w -> d.walletById[w]?.let { InfoLine(stringResource(R.string.wallet), it.name) } }
                        debt.note?.let { InfoLine(stringResource(R.string.note), it) }
                        debt.phone?.let { phone ->
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = {
                                runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))) }
                            }) {
                                Icon(Icons.Filled.Call, null)
                                Spacer(Modifier.width(8.dp))
                                Text(phone, style = MaterialTheme.typography.labelLarge.copy(textDirection = TextDirection.Ltr))
                            }
                        }
                    }
                }
                if (remaining > 0) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { payDialog = true }, modifier = Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(16.dp)) {
                                Text(stringResource(R.string.record_payment))
                            }
                            OutlinedButton(onClick = { settleDialog = true }, modifier = Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(16.dp)) {
                                Text(stringResource(R.string.settle_full))
                            }
                        }
                    }
                }
                message?.let { m -> item { Text(m, color = MaterialTheme.colorScheme.error) } }
                item { SectionHeader(stringResource(R.string.payment_history)) }
                if (payments.isEmpty()) {
                    item {
                        Text(stringResource(R.string.no_payments_yet), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    items(payments, key = { it.id }) { p ->
                        GlassCard(Modifier.fillMaxWidth(), padding = 12.dp) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconTile(Icons.Filled.PriceCheck, Kasho.colors.income, size = 38.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    AmountText(p.amountMinor, debt.currency, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        Labels.date(context, Dates.toLocalDate(p.date)) +
                                            (p.walletId?.let { d.walletById[it]?.name }?.let { " · $it" } ?: "") +
                                            (p.note?.let { " · $it" } ?: ""),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { deletePaymentId = p.id }) {
                                    Icon(Icons.Filled.DeleteOutline, stringResource(R.string.delete))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (payDialog && remaining > 0) {
        PaymentDialog(debt, remaining, d, onDismiss = { payDialog = false }) { amount, walletId, date, note ->
            scope.launch {
                runCatching { container.debts.addPayment(debt.id, amount, walletId, Dates.toEpochMillis(date), note) }
                    .onSuccess { message = null }
                    .onFailure { message = Labels.error(context, it) }
            }
        }
    }
    if (settleDialog) {
        ConfirmDialog(
            title = stringResource(R.string.settle_full),
            text = stringResource(R.string.settle_confirm, MoneyFormatter.format(remaining, debt.currency)),
            confirmLabel = stringResource(R.string.settle_full),
            destructive = false,
            onConfirm = {
                scope.launch {
                    runCatching { container.debts.settle(debt.id, debt.walletId ?: d.settings.defaultWalletId, Dates.toEpochMillis(Dates.today())) }
                        .onFailure { message = Labels.error(context, it) }
                }
            },
            onDismiss = { settleDialog = false },
        )
    }
    if (deleteDialog) {
        ConfirmDialog(
            title = stringResource(R.string.delete_debt_title),
            text = stringResource(R.string.delete_debt_text),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = { scope.launch { container.debts.deleteDebt(debt.id) } },
            onDismiss = { deleteDialog = false },
        )
    }
    deletePaymentId?.let { pid ->
        ConfirmDialog(
            title = stringResource(R.string.delete_payment_title),
            text = stringResource(R.string.delete_payment_text),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = { scope.launch { container.debts.deletePayment(pid) } },
            onDismiss = { deletePaymentId = null },
        )
    }
}

@Composable
private fun InfoLine(label: String, value: String, color: androidx.compose.ui.graphics.Color? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = color ?: MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun PaymentDialog(
    debt: DebtEntity,
    remaining: Long,
    d: FinanceData,
    onDismiss: () -> Unit,
    onConfirm: (Long, Long?, LocalDate, String?) -> Unit,
) {
    var amount by rememberSaveable { mutableStateOf("") }
    var date by remember { mutableStateOf(Dates.today()) }
    var affectsWallet by rememberSaveable { mutableStateOf(true) }
    var walletId by rememberSaveable {
        mutableStateOf(debt.walletId ?: d.settings.defaultWalletId ?: d.activeWallets.firstOrNull()?.id)
    }
    var note by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val errAmount = stringResource(R.string.err_amount)
    val errExceeds = stringResource(R.string.err_payment_exceeds)
    val owedToMe = debt.direction == DebtDirection.OWED_TO_ME
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.record_payment)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.remaining_amount, MoneyFormatter.format(remaining, debt.currency)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it; error = null },
                    singleLine = true,
                    label = { Text(stringResource(R.string.amount)) },
                    suffix = { Text(debt.currency.name) },
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(16.dp),
                    textStyle = MaterialTheme.typography.titleLarge.copy(textDirection = TextDirection.Ltr),
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(onClick = { amount = Money.toPlainInput(remaining, debt.currency); error = null }) {
                    Text(stringResource(R.string.pay_full_remaining))
                }
                DateField(stringResource(R.string.date), date, { it?.let { v -> date = v } })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(if (owedToMe) R.string.add_to_wallet else R.string.take_from_wallet),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(affectsWallet, { affectsWallet = it })
                }
                if (affectsWallet && d.activeWallets.size > 1) {
                    WalletPicker(d.activeWallets, walletId, { walletId = it })
                }
                OutlinedTextField(
                    value = note, onValueChange = { note = it }, label = { Text(stringResource(R.string.note_optional)) },
                    shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val minor = Money.parse(amount, debt.currency)
                when {
                    minor == null || minor <= 0 -> error = errAmount
                    minor > remaining -> error = errExceeds
                    else -> {
                        onConfirm(minor, if (affectsWallet) walletId else null, date, note)
                        onDismiss()
                    }
                }
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
