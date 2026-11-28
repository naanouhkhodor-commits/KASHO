@file:OptIn(ExperimentalLayoutApi::class)

package com.kasho.app.ui.screens.entry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kasho.app.R
import com.kasho.app.data.db.entity.CategoryType
import com.kasho.app.data.db.entity.TransactionType
import com.kasho.app.data.repository.KashoError
import com.kasho.app.ui.components.AmountInput
import com.kasho.app.ui.components.ConfirmDialog
import com.kasho.app.ui.components.CategoryPicker
import com.kasho.app.ui.components.CurrencyPickerDialog
import com.kasho.app.ui.components.DateField
import com.kasho.app.ui.components.KashoBackground
import com.kasho.app.ui.components.KashoIcons
import com.kasho.app.ui.components.KashoTextField
import com.kasho.app.ui.components.KashoTopBar
import com.kasho.app.ui.components.Labels
import com.kasho.app.ui.components.PillTabs
import com.kasho.app.ui.components.SelectChip
import com.kasho.app.ui.components.WalletPicker
import com.kasho.app.ui.components.WarningBanner
import com.kasho.app.ui.navigation.Routes
import com.kasho.app.ui.navigation.appContainer
import com.kasho.app.ui.navigation.kashoViewModel
import com.kasho.app.ui.theme.Kasho

@Composable
fun EntryEditorScreen(nav: NavHostController, typeArg: String, id: Long) {
    val type = runCatching { TransactionType.valueOf(typeArg) }.getOrDefault(TransactionType.EXPENSE)
    val vm = kashoViewModel(key = "entry-$typeArg-$id") { EntryEditorViewModel(it, type, id) }
    val form by vm.form.collectAsStateWithLifecycle()
    val data by appContainer().data.collectAsStateWithLifecycle()
    val d = data ?: return
    val context = LocalContext.current
    var currencyDialog by remember { mutableStateOf(false) }
    var newCategory by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        vm.events.collect { nav.popBackStack() }
    }

    val isIncome = form.type == TransactionType.INCOME
    val accent = if (isIncome) Kasho.colors.income else Kasho.colors.expense
    val title = stringResource(
        when {
            form.id != 0L && isIncome -> R.string.edit_income
            form.id != 0L -> R.string.edit_expense
            isIncome -> R.string.new_income
            else -> R.string.new_expense
        },
    )

    KashoBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            KashoTopBar(title, onBack = { nav.popBackStack() }, actions = {
                if (form.id != 0L) {
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete))
                    }
                }
            })
            if (!form.loaded) return@Column
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (form.id == 0L) {
                    PillTabs(
                        listOf(stringResource(R.string.expense), stringResource(R.string.income)),
                        if (isIncome) 1 else 0,
                        { vm.setType(if (it == 1) TransactionType.INCOME else TransactionType.EXPENSE) },
                    )
                }
                AmountInput(
                    value = form.amount,
                    onValueChange = vm::setAmount,
                    currency = form.currency,
                    onCurrencyClick = { currencyDialog = true },
                    accent = accent,
                    isError = form.amountError,
                    errorText = stringResource(R.string.err_amount),
                )
                val wallet = form.walletId?.let { d.walletById[it] }
                if (wallet != null && wallet.currency != form.currency) {
                    val rate = d.rates.rate(form.currency, wallet.currency)
                    if (rate == null) {
                        WarningBanner(
                            stringResource(R.string.rate_needed, form.currency.name, wallet.currency.name),
                            action = stringResource(R.string.set_rates),
                            onAction = { nav.navigate(Routes.RATES) },
                        )
                    } else {
                        Text(
                            stringResource(R.string.converted_to_wallet, "1 ${form.currency.name} = ${com.kasho.app.core.money.MoneyFormatter.formatRate(rate)} ${wallet.currency.name}"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                KashoTextField(
                    value = form.title,
                    onValueChange = vm::setTitle,
                    label = stringResource(if (isIncome) R.string.income_source else R.string.expense_name),
                    supporting = stringResource(R.string.optional_title_hint),
                )
                Text(stringResource(R.string.category), style = MaterialTheme.typography.titleSmall)
                val catType = if (isIncome) CategoryType.INCOME else CategoryType.EXPENSE
                CategoryPicker(
                    categories = d.categories.filter { it.type == catType && (!it.archived || it.id == form.categoryId) },
                    selectedId = form.categoryId,
                    onSelect = vm::setCategory,
                    onAddNew = { newCategory = true },
                )
                DateField(stringResource(R.string.date), form.date, { it?.let(vm::setDate) })
                if (d.activeWallets.size > 1 || (wallet != null && wallet.archived)) {
                    Text(stringResource(R.string.wallet), style = MaterialTheme.typography.titleSmall)
                    WalletPicker(d.wallets.filter { !it.archived || it.id == form.walletId }, form.walletId, vm::setWallet)
                }
                KashoTextField(value = form.note, onValueChange = vm::setNote, label = stringResource(R.string.note_optional), singleLine = false)
                Spacer(Modifier.height(8.dp))
            }
            // Errors sit right above the Save button so they are always visible.
            form.error?.takeIf { !(it is KashoError.AmountRequired && form.amountError) }?.let {
                Text(
                    Labels.error(context, it),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }
            Button(
                onClick = { vm.save { cid -> Labels.categoryName(context, cid?.let { d.categoryById[it] }) } },
                enabled = !form.saving,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).navigationBarsPadding().height(56.dp),
                shape = RoundedCornerShape(18.dp),
            ) {
                Text(stringResource(R.string.save), style = MaterialTheme.typography.titleMedium)
            }
        }
    }

    if (currencyDialog) CurrencyPickerDialog(form.currency, vm::setCurrency) { currencyDialog = false }
    if (newCategory) {
        NewCategoryDialog(onDismiss = { newCategory = false }) { name, icon, color -> vm.addCategory(name, icon, color) }
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.delete_record_title),
            text = stringResource(R.string.delete_record_text),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = vm::delete,
            onDismiss = { confirmDelete = false },
        )
    }
}

/** Create/edit a category: name, icon and color. */
@Composable
fun NewCategoryDialog(
    initialName: String = "",
    initialIcon: String = "other",
    initialColor: Long = KashoIcons.palette.first(),
    title: String = stringResource(R.string.new_category),
    onDismiss: () -> Unit,
    onSave: (String, String, Long) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var icon by rememberSaveable { mutableStateOf(initialIcon) }
    var color by rememberSaveable { mutableStateOf(initialColor) }
    var error by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                KashoTextField(name, { name = it; error = false }, stringResource(R.string.name), isError = error)
                Text(stringResource(R.string.icon), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    KashoIcons.categoryIcons.forEach { (key, vector) ->
                        IconButton(onClick = { icon = key }) {
                            Icon(
                                vector, contentDescription = key,
                                tint = if (icon == key) Color(color) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            )
                        }
                    }
                }
                Text(stringResource(R.string.color), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    KashoIcons.palette.forEach { c ->
                        SelectChip(label = " ", selected = color == c, onClick = { color = c }, tint = Color(c), icon = KashoIcons.category(icon))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isBlank()) error = true else { onSave(name.trim(), icon, color); onDismiss() }
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
