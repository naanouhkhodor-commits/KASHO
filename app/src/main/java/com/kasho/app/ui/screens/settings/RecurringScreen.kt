package com.kasho.app.ui.screens.settings

import com.kasho.app.ui.glass.*

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kasho.app.R
import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.core.money.Money
import com.kasho.app.core.money.MoneyFormatter
import com.kasho.app.core.util.Dates
import com.kasho.app.data.db.entity.CategoryType
import com.kasho.app.data.db.entity.RecurringExpenseEntity
import com.kasho.app.data.repository.FinanceData
import com.kasho.app.data.repository.RecurringRepository
import com.kasho.app.ui.components.ConfirmDialog
import com.kasho.app.ui.components.CurrencyPickerDialog
import com.kasho.app.ui.components.EmptyState
import com.kasho.app.ui.components.KashoBackground
import com.kasho.app.ui.components.KashoIcons
import com.kasho.app.ui.components.KashoTopBar
import com.kasho.app.ui.components.Labels
import com.kasho.app.ui.components.LbpThousandsHint
import com.kasho.app.ui.components.SelectChip
import com.kasho.app.ui.navigation.appContainer
import kotlinx.coroutines.launch
import java.time.YearMonth

/** Fixed monthly expenses (rent, subscriptions, generator...): added automatically on their day. */
@Composable
fun RecurringScreen(nav: NavHostController) {
    val container = appContainer()
    val data by container.data.collectAsStateWithLifecycle()
    val items by container.recurring.items.collectAsStateWithLifecycle(emptyList())
    val d = data ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<RecurringExpenseEntity?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<RecurringExpenseEntity?>(null) }

    KashoBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            KashoTopBar(stringResource(R.string.recurring), onBack = { nav.popBackStack() }, actions = {
                GlassIconButton(onClick = { creating = true }, modifier = Modifier.testTag("recurring_add")) {
                    Icon(Icons.Filled.Add, stringResource(R.string.recurring_new))
                }
            })
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Text(
                        stringResource(R.string.recurring_explain),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (items.isEmpty()) {
                    item {
                        GlassCard(Modifier.fillMaxWidth()) {
                            EmptyState(
                                icon = Icons.Filled.EventRepeat,
                                title = stringResource(R.string.recurring_empty_title),
                                message = stringResource(R.string.recurring_empty_message),
                                action = stringResource(R.string.recurring_new),
                                onAction = { creating = true },
                            )
                        }
                    }
                }
                items(items, key = { it.id }) { r ->
                    val cat = r.categoryId?.let { d.categoryById[it] }
                    GlassCard(Modifier.fillMaxWidth().testTag("recurring_${r.id}"), padding = 12.dp, onClick = { editing = r }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                KashoIcons.category(cat?.iconKey ?: "other"), contentDescription = null,
                                tint = cat?.let { Color(it.colorArgb) } ?: MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp),
                            )
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Text(r.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    stringResource(R.string.recurring_every_month, r.dayOfMonth),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    MoneyFormatter.format(r.amountMinor, r.currency),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = com.kasho.app.ui.theme.Kasho.colors.expense,
                                )
                            }
                            GlassSwitch(r.active, { v -> scope.launch { container.recurring.setActive(r.id, v) } })
                            GlassIconButton(onClick = { deleting = r }) { Icon(Icons.Filled.DeleteOutline, stringResource(R.string.delete)) }
                        }
                    }
                }
            }
        }
    }

    if (creating || editing != null) {
        RecurringDialog(
            data = d,
            initial = editing,
            onDismiss = { creating = false; editing = null },
            onSave = { item -> scope.launch { runCatching { container.recurring.save(item) }; creating = false; editing = null } },
        )
    }
    deleting?.let { r ->
        ConfirmDialog(
            title = stringResource(R.string.recurring_delete_title),
            text = stringResource(R.string.recurring_delete_text, r.title),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = { scope.launch { container.recurring.delete(r.id) }; deleting = null },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun RecurringDialog(
    data: FinanceData,
    initial: RecurringExpenseEntity?,
    onDismiss: () -> Unit,
    onSave: (RecurringExpenseEntity) -> Unit,
) {
    val context = LocalContext.current
    val walletId = initial?.walletId ?: data.settings.defaultWalletId?.takeIf { data.walletById.containsKey(it) } ?: data.wallets.firstOrNull()?.id ?: return
    var currency by remember { mutableStateOf(initial?.currency ?: data.walletById[walletId]?.currency ?: data.settings.baseCurrency) }
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var amount by remember { mutableStateOf(initial?.let { Money.toPlainInput(it.amountMinor, it.currency) } ?: "") }
    val expenseCats = data.categories.filter { it.type == CategoryType.EXPENSE }
    var categoryId by remember { mutableStateOf(initial?.categoryId ?: expenseCats.firstOrNull()?.id) }
    var day by remember { mutableIntStateOf(initial?.dayOfMonth ?: Dates.today().dayOfMonth.coerceAtMost(28)) }
    var error by remember { mutableStateOf<Int?>(null) }
    var pickCurrency by remember { mutableStateOf(false) }

    GlassDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (initial == null) R.string.recurring_new else R.string.recurring_edit)) },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassTextField(
                    value = title, onValueChange = { title = it; error = null },
                    label = { Text(stringResource(R.string.recurring_name_hint)) },
                    singleLine = true, isError = error == R.string.err_name,
                    modifier = Modifier.fillMaxWidth().testTag("recurring_title"),
                )
                GlassTextField(
                    value = amount,
                    onValueChange = { v -> amount = Money.normalizeDigits(v).filter { it.isDigit() || it == '.' || it == ',' }; error = null },
                    label = { Text(stringResource(R.string.amount)) },
                    singleLine = true, isError = error == R.string.err_amount,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    suffix = { Text(currency.name, modifier = Modifier.testTag("recurring_currency")) },
                    supportingText = if (Money.inputFactor(currency) != 1L) ({ LbpThousandsHint(amount, currency) }) else null,
                    modifier = Modifier.fillMaxWidth().testTag("recurring_amount"),
                )
                GlassTextButton(onClick = { pickCurrency = true }) { Text(stringResource(R.string.choose_currency) + " · " + currency.name) }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(expenseCats, key = { it.id }) { c ->
                        SelectChip(
                            label = Labels.categoryName(context, c), selected = c.id == categoryId, onClick = { categoryId = c.id },
                            icon = KashoIcons.category(c.iconKey), tint = Color(c.colorArgb),
                        )
                    }
                }
                Text(stringResource(R.string.recurring_day), style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassIconButton(onClick = { day = if (day <= 1) 28 else day - 1 }) { Icon(Icons.Filled.Remove, null) }
                    Text("$day", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.testTag("recurring_day"))
                    GlassIconButton(onClick = { day = if (day >= 28) 1 else day + 1 }) { Icon(Icons.Filled.Add, null) }
                }
                Text(stringResource(R.string.recurring_day_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            GlassButton(onClick = {
                val minor = Money.parse(amount, currency)
                error = when {
                    title.isBlank() -> R.string.err_name
                    minor == null || minor <= 0 -> R.string.err_amount
                    else -> null
                }
                if (error == null) {
                    val thisMonth = RecurringRepository.monthKey(YearMonth.from(Dates.today()))
                    onSave(
                        (initial ?: RecurringExpenseEntity(
                            title = "", amountMinor = 0, currency = currency, walletId = walletId,
                            dayOfMonth = day, startMonth = thisMonth, createdAt = 0,
                        )).copy(title = title.trim(), amountMinor = minor!!, currency = currency, categoryId = categoryId, dayOfMonth = day),
                    )
                }
            }, modifier = Modifier.testTag("recurring_save"), shape = RoundedCornerShape(14.dp)) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { GlassTextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
    if (pickCurrency) CurrencyPickerDialog(currency, { c: CurrencyCode -> currency = c; amount = "" }) { pickCurrency = false }
}
