package com.kasho.app.ui.screens.debts

import com.kasho.app.ui.appearance.Tokens
import com.kasho.app.ui.glass.*
import com.kasho.app.ui.components.KashoBackground

import com.kasho.app.ui.glass.glassBarSpace
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kasho.app.R
import com.kasho.app.core.util.Dates
import com.kasho.app.data.db.entity.DebtDirection
import com.kasho.app.data.db.entity.DebtEntity
import com.kasho.app.data.repository.FinanceData
import com.kasho.app.domain.DebtMath
import com.kasho.app.domain.FinanceCalculator
import com.kasho.app.ui.components.AmountText
import com.kasho.app.ui.components.EmptyState
import com.kasho.app.ui.components.KashoProgress
import com.kasho.app.ui.components.KashoTopBar
import com.kasho.app.ui.components.Labels
import com.kasho.app.ui.components.LocalHaptics
import com.kasho.app.ui.components.PillTabs
import com.kasho.app.ui.components.SelectChip
import com.kasho.app.ui.navigation.Routes
import com.kasho.app.ui.navigation.appContainer
import com.kasho.app.ui.theme.Kasho

enum class DebtFilter { OPEN, SETTLED, ALL }
enum class DebtSort { NEWEST, OLDEST, AMOUNT, REMAINING }

@Composable
fun DebtsScreen(nav: NavHostController) {
    val data by appContainer().data.collectAsStateWithLifecycle()
    val d = data ?: return
    val haptics = LocalHaptics.current
    var side by rememberSaveable { mutableIntStateOf(0) }
    var filter by rememberSaveable { mutableStateOf(DebtFilter.OPEN) }
    var sort by rememberSaveable { mutableStateOf(DebtSort.NEWEST) }
    var query by rememberSaveable { mutableStateOf("") }
    var sortMenu by remember { mutableStateOf(false) }
    val direction = if (side == 0) DebtDirection.OWED_TO_ME else DebtDirection.I_OWE
    val now = System.currentTimeMillis()

    val sideDebts = d.debts.filter { it.direction == direction }
    val totals = FinanceCalculator.debtTotals(sideDebts, d.payments, d.base, d.rates, now)
    val q = query.trim().lowercase()
    val list = sideDebts
        .filter { debt ->
            val settled = d.debtSummary(debt).isSettled
            when (filter) {
                DebtFilter.OPEN -> !settled
                DebtFilter.SETTLED -> settled
                DebtFilter.ALL -> true
            }
        }
        .filter { q.isEmpty() || it.personName.lowercase().contains(q) }
        .let { l ->
            when (sort) {
                DebtSort.NEWEST -> l.sortedWith(compareByDescending<DebtEntity> { it.date }.thenByDescending { it.id })
                DebtSort.OLDEST -> l.sortedWith(compareBy<DebtEntity> { it.date }.thenBy { it.id })
                DebtSort.AMOUNT -> l.sortedByDescending { d.rates.convert(it.originalAmountMinor, it.currency, d.base) ?: it.originalAmountMinor }
                DebtSort.REMAINING -> l.sortedByDescending { d.rates.convert(d.remaining(it), it.currency, d.base) ?: d.remaining(it) }
            }
        }
    val accent = if (direction == DebtDirection.OWED_TO_ME) Kasho.colors.income else Kasho.colors.expense

    KashoBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            KashoTopBar(stringResource(R.string.tab_debts))
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = glassBarSpace() + 64.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    PillTabs(
                        listOf(stringResource(R.string.owed_to_me), stringResource(R.string.i_owe)), side,
                        { haptics.tap(); side = it },
                    )
                }
                item {
                    GlassCard(Modifier.fillMaxWidth(), padding = 18.dp, tint = Tokens.section.debtCardTint) {
                        Text(
                            stringResource(if (direction == DebtDirection.OWED_TO_ME) R.string.owed_to_me_explain else R.string.i_owe_explain),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.total_remaining), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val sideTotal = if (direction == DebtDirection.OWED_TO_ME) totals.owedToMe else totals.iOwe
                        val dualSide = com.kasho.app.ui.components.DualDisplay.from(d)
                        com.kasho.app.ui.components.DualAmount(
                            sideTotal, d.base, dualSide.current(sideTotal, d.base), dualSide,
                            style = MaterialTheme.typography.headlineMedium, color = accent, hidden = d.settings.hideBalances,
                        )
                        Spacer(Modifier.height(4.dp))
                        val res = LocalContext.current.resources
                        Text(
                            res.getQuantityString(R.plurals.open_debts, totals.openCount, totals.openCount) +
                                if (totals.overdueCount > 0) " · " + res.getQuantityString(R.plurals.overdue_count, totals.overdueCount, totals.overdueCount) else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (totals.overdueCount > 0) Kasho.colors.expense else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                item {
                    GlassTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(stringResource(R.string.search_person)) },
                        leadingIcon = { Icon(Icons.Filled.Search, null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                GlassIconButton(onClick = { query = "" }, size = 34.dp) { Icon(Icons.Filled.Close, stringResource(R.string.clear), modifier = Modifier.size(18.dp)) }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth().testTag("debt_search"),
                    )
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            DebtFilter.entries.forEach { f ->
                                SelectChip(
                                    stringResource(
                                        when (f) {
                                            DebtFilter.OPEN -> R.string.open
                                            DebtFilter.SETTLED -> R.string.settled
                                            DebtFilter.ALL -> R.string.filter_all
                                        },
                                    ),
                                    filter == f,
                                    { haptics.tap(); filter = f },
                                )
                            }
                        }
                        Box {
                            SelectChip(stringResource(sortLabel(sort)), false, { haptics.tap(); sortMenu = true }, icon = Icons.AutoMirrored.Filled.Sort)
                            GlassMenu(sortMenu, { sortMenu = false }) {
                                DebtSort.entries.forEach { s ->
                                    DropdownMenuItem(
                                        text = { Text(stringResource(sortLabel(s)), fontWeight = if (s == sort) FontWeight.SemiBold else null) },
                                        onClick = { haptics.tap(); sort = s; sortMenu = false },
                                    )
                                }
                            }
                        }
                    }
                }
                if (list.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Filled.Handshake,
                            title = stringResource(
                                when {
                                    q.isNotEmpty() -> R.string.no_results_title
                                    filter == DebtFilter.SETTLED -> R.string.no_settled_debts
                                    else -> R.string.no_open_debts
                                },
                            ),
                            message = stringResource(if (q.isNotEmpty()) R.string.no_results_message else R.string.debts_empty_message),
                        )
                    }
                } else {
                    items(list, key = { it.id }) { debt ->
                        DebtCard(debt, d, now) { haptics.tap(); nav.navigate(Routes.debtDetail(debt.id)) }
                    }
                }
            }
        }
        GlassFab(
            onClick = { nav.navigate(Routes.debtEdit(direction = direction.name)) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = glassBarSpace()).testTag("add_debt_fab"),
        ) {
            Icon(Icons.Filled.Add, null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.add_debt))
        }
    }
}

private fun sortLabel(s: DebtSort) = when (s) {
    DebtSort.NEWEST -> R.string.sort_newest
    DebtSort.OLDEST -> R.string.sort_oldest
    DebtSort.AMOUNT -> R.string.sort_amount
    DebtSort.REMAINING -> R.string.sort_remaining
}

@Composable
fun DebtCard(debt: DebtEntity, d: FinanceData, now: Long, onClick: () -> Unit) {
    val context = LocalContext.current
    val summary = d.debtSummary(debt)
    val status = DebtMath.status(summary, debt.dueDate, now)
    val products = d.productsByDebt[debt.id].orEmpty()
    GlassCard(Modifier.fillMaxWidth(), onClick = onClick, padding = 16.dp, tint = Tokens.section.debtCardTint) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PersonAvatar(debt.personName, size = 42.dp, modifier = Modifier.sharedElement("debt-avatar-${debt.id}"))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(debt.personName, style = MaterialTheme.typography.titleMedium, color = Tokens.section.debtTitle, maxLines = 1)
                Text(
                    Labels.date(context, Dates.toLocalDate(debt.date)) +
                        if (products.isNotEmpty() && products.any { it.productName.isNotBlank() }) {
                            " · " + context.resources.getQuantityString(R.plurals.products_count, products.size, products.size)
                        } else {
                            ""
                        },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StatusChip(status)
        }
        Spacer(Modifier.height(14.dp))
        val dual = com.kasho.app.ui.components.DualDisplay.from(d)
        DebtFigures(
            summary, debt.currency, hidden = d.settings.hideBalances,
            dual = dual.takeIf { it.enabled },
            other = { m -> dual.frozen(m, debt.currency, debt.baseCurrency, debt.baseRate, debt.secondCurrency, debt.secondRate) },
        )
        Spacer(Modifier.height(10.dp))
        KashoProgress(summary.fraction, color = if (summary.isSettled) Kasho.colors.income else MaterialTheme.colorScheme.primary, height = 5)
        if (debt.dueDate != null && !summary.isSettled) {
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(
                    if (status == DebtMath.Status.OVERDUE) R.string.overdue_since else R.string.due_on,
                    Labels.date(context, Dates.toLocalDate(debt.dueDate)),
                ),
                style = MaterialTheme.typography.labelMedium,
                color = if (status == DebtMath.Status.OVERDUE) Kasho.colors.expense else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** "Record payment" from the quick-add menu: choose which open debt the payment is for. */
@Composable
fun PaymentPickerScreen(nav: NavHostController) {
    val data by appContainer().data.collectAsStateWithLifecycle()
    val d = data ?: return
    val haptics = LocalHaptics.current
    val open = d.debts.filter { d.remaining(it) > 0 }
    val now = System.currentTimeMillis()
    KashoBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            KashoTopBar(stringResource(R.string.record_payment), onBack = { nav.popBackStack() })
            if (open.isEmpty()) {
                EmptyState(
                    icon = Icons.Filled.Handshake,
                    title = stringResource(R.string.no_open_debts),
                    message = stringResource(R.string.payment_needs_debt),
                    action = stringResource(R.string.add_debt),
                    onAction = { nav.navigate(Routes.debtEdit()) { popUpTo(Routes.PAY_PICKER) { inclusive = true } } },
                )
            } else {
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Text(stringResource(R.string.choose_debt), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    listOf(DebtDirection.OWED_TO_ME, DebtDirection.I_OWE).forEach { dir ->
                        val group = open.filter { it.direction == dir }
                        if (group.isNotEmpty()) {
                            item {
                                SectionTitle(stringResource(if (dir == DebtDirection.OWED_TO_ME) R.string.owed_to_me else R.string.i_owe))
                            }
                            items(group, key = { it.id }) { debt ->
                                DebtCard(debt, d, now) {
                                    haptics.tap()
                                    nav.navigate(Routes.debtDetail(debt.id, pay = true)) { popUpTo(Routes.PAY_PICKER) { inclusive = true } }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

