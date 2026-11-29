@file:OptIn(ExperimentalLayoutApi::class)

package com.kasho.app.ui.screens.settings

import com.kasho.app.ui.glass.*

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kasho.app.R
import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.core.money.Money
import com.kasho.app.data.db.entity.WalletEntity
import com.kasho.app.domain.FinanceCalculator
import com.kasho.app.ui.components.AmountInput
import com.kasho.app.ui.components.AmountText
import com.kasho.app.ui.components.CurrencyPickerDialog
import com.kasho.app.ui.components.IconTile
import com.kasho.app.ui.components.KashoBackground
import com.kasho.app.ui.components.KashoIcons
import com.kasho.app.ui.components.KashoTextField
import com.kasho.app.ui.components.KashoTopBar
import com.kasho.app.ui.components.Labels
import com.kasho.app.ui.components.SelectChip
import com.kasho.app.ui.navigation.appContainer
import kotlinx.coroutines.launch

@Composable
fun WalletsScreen(nav: NavHostController) {
    val container = appContainer()
    val data by container.data.collectAsStateWithLifecycle()
    val d = data ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var edit by remember { mutableStateOf<WalletEntity?>(null) }
    var create by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val total = FinanceCalculator.totalBalance(d.wallets, d.balances, d.base, d.rates)

    KashoBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            KashoTopBar(stringResource(R.string.wallets), onBack = { nav.popBackStack() }, actions = {
                // KASHO manages daily spending with ONE wallet: adding is only offered when none exists.
                if (d.wallets.none { !it.archived }) {
                    GlassIconButton(onClick = { create = true }) { Icon(Icons.Filled.Add, stringResource(R.string.add_wallet)) }
                }
            })
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.total_balance), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val dualT = com.kasho.app.ui.components.DualDisplay.from(d)
                        com.kasho.app.ui.components.DualAmount(total.amount, d.base, dualT.current(total.amount, d.base), dualT, style = MaterialTheme.typography.headlineSmall)
                        Text(stringResource(R.string.wallets_explain), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                error?.let { e -> item { Text(e, color = MaterialTheme.colorScheme.error) } }
                items(d.wallets, key = { it.id }) { w ->
                    GlassCard(Modifier.fillMaxWidth(), onClick = { edit = w }, padding = 14.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconTile(KashoIcons.wallet(w.iconKey), MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(w.name, style = MaterialTheme.typography.titleMedium)
                                    if (d.settings.defaultWalletId == w.id) {
                                        Spacer(Modifier.width(6.dp))
                                        Icon(Icons.Filled.Star, stringResource(R.string.default_wallet), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(0.dp))
                                    }
                                }
                                Text(
                                    w.currency.name + if (w.archived) " · " + stringResource(R.string.archived) else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            val bal = d.balances[w.id] ?: 0
                            val dual = com.kasho.app.ui.components.DualDisplay.from(d)
                            com.kasho.app.ui.components.DualAmount(bal, w.currency, dual.current(bal, w.currency), dual, style = MaterialTheme.typography.titleMedium, alignEnd = true)
                        }
                    }
                }
            }
        }
    }

    if (create || edit != null) {
        val w = edit
        WalletDialog(
            existing = w,
            base = d.base,
            isDefault = w != null && d.settings.defaultWalletId == w.id,
            onDismiss = { create = false; edit = null },
            onSave = { wallet, makeDefault ->
                scope.launch {
                    runCatching { container.wallets.save(wallet) }
                        .onSuccess { id -> error = null; if (makeDefault) container.settings.setDefaultWallet(id) }
                        .onFailure { error = Labels.error(context, it) }
                }
            },
            onArchive = w?.let { { scope.launch { runCatching { container.wallets.setArchived(it.id, !it.archived) }.onFailure { e -> error = Labels.error(context, e) } } } },
            onDelete = w?.let { { scope.launch { runCatching { container.wallets.delete(it.id) }.onSuccess { error = null }.onFailure { e -> error = Labels.error(context, e) } } } },
        )
    }
}

@Composable
private fun WalletDialog(
    existing: WalletEntity?,
    base: CurrencyCode,
    isDefault: Boolean,
    onDismiss: () -> Unit,
    onSave: (WalletEntity, Boolean) -> Unit,
    onArchive: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    var name by rememberSaveable { mutableStateOf(existing?.name ?: "") }
    var currency by rememberSaveable { mutableStateOf(existing?.currency ?: base) }
    var opening by rememberSaveable { mutableStateOf(existing?.let { Money.toPlainInput(it.initialBalanceMinor, it.currency) } ?: "") }
    var icon by rememberSaveable { mutableStateOf(existing?.iconKey ?: "wallet") }
    var makeDefault by rememberSaveable { mutableStateOf(isDefault) }
    var pickCurrency by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    GlassDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (existing == null) R.string.add_wallet else R.string.edit_wallet)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                KashoTextField(name, { name = it; error = false }, stringResource(R.string.name), isError = error && name.isBlank())
                AmountInput(opening, { opening = it; error = false }, currency, { pickCurrency = true }, label = stringResource(R.string.opening_balance))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    KashoIcons.walletIcons.forEach { (key, vector) ->
                        SelectChip(" ", icon == key, { icon = key }, icon = vector)
                    }
                }
                SelectChip(stringResource(R.string.default_wallet), makeDefault, { makeDefault = !makeDefault }, icon = Icons.Filled.Star)
                if (onArchive != null && existing != null) {
                    GlassTextButton(onClick = { onArchive(); onDismiss() }) {
                        Text(stringResource(if (existing.archived) R.string.unarchive else R.string.archive))
                    }
                }
                if (onDelete != null) {
                    GlassTextButton(onClick = { onDelete(); onDismiss() }) {
                        Text(stringResource(R.string.delete_wallet), color = MaterialTheme.colorScheme.error)
                    }
                    Text(stringResource(R.string.delete_wallet_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = {
            GlassTextButton(onClick = {
                val minor = if (opening.isBlank()) 0L else Money.parse(opening, currency)
                if (name.isBlank() || minor == null) {
                    error = true
                } else {
                    val base0 = existing ?: WalletEntity(name = "", currency = currency, createdAt = 0)
                    onSave(base0.copy(name = name, currency = currency, initialBalanceMinor = minor, iconKey = icon), makeDefault)
                    onDismiss()
                }
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { GlassTextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
    if (pickCurrency) CurrencyPickerDialog(currency, { currency = it }) { pickCurrency = false }
}
