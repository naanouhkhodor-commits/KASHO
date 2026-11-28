package com.kasho.app.ui.screens.debts

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
import com.kasho.app.core.money.MoneyFormatter
import com.kasho.app.core.util.Dates
import com.kasho.app.data.db.entity.DebtDirection
import com.kasho.app.data.db.entity.DebtEntity
import com.kasho.app.data.repository.FinanceData
import com.kasho.app.domain.FinanceCalculator
import com.kasho.app.ui.components.AmountText
import com.kasho.app.ui.components.EmptyState
import com.kasho.app.ui.components.GlassCard
import com.kasho.app.ui.components.KashoBackground
import com.kasho.app.ui.components.KashoProgress
import com.kasho.app.ui.components.KashoTopBar
import com.kasho.app.ui.components.Labels
import com.kasho.app.ui.components.PillTabs
import com.kasho.app.ui.components.SelectChip
import com.kasho.app.ui.navigation.Routes
import com.kasho.app.ui.navigation.appContainer
import com.kasho.app.ui.theme.Kasho

@Composable
fun DebtsScreen(nav: NavHostController) {
    val data by appContainer().data.collectAsStateWithLifecycle()
    val d = data ?: return
    var side by rememberSaveable { mutableIntStateOf(0) }
    var showSettled by rememberSaveable { mutableStateOf(false) }
    val direction = if (side == 0) DebtDirection.OWED_TO_ME else DebtDirection.I_OWE
    val now = System.currentTimeMillis()
    val all = d.debts.filter { it.direction == direction }
    val list = all.filter { (d.remaining(it) == 0L) == showSettled }
        .sortedWith(compareBy<DebtEntity> { it.dueDate ?: Long.MAX_VALUE }.thenByDescending { it.date })
    val totals = FinanceCalculator.debtTotals(all, d.payments, d.base, d.rates, now)
    val total = if (direction == DebtDirection.OWED_TO_ME) totals.owedToMe else totals.iOwe
    val accent = if (direction == DebtDirection.OWED_TO_ME) Kasho.colors.income else Kasho.colors.expense

    KashoBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            KashoTopBar(stringResource(R.string.tab_debts))
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    PillTabs(listOf(stringResource(R.string.owed_to_me), stringResource(R.string.i_owe)), side, { side = it })
                }
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text(
                            stringResource(if (direction == DebtDirection.OWED_TO_ME) R.string.owed_to_me_explain else R.string.i_owe_explain),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(stringResource(R.string.total_remaining), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        AmountText(total, d.base, style = MaterialTheme.typography.headlineMedium, color = accent, hidden = d.settings.hideBalances)
                        Spacer(Modifier.height(6.dp))
                        val ctx = LocalContext.current
                        Text(
                            ctx.resources.getQuantityString(R.plurals.open_debts, totals.openCount, totals.openCount) +
                                if (totals.overdueCount > 0) " · " + ctx.resources.getQuantityString(R.plurals.overdue_count, totals.overdueCount, totals.overdueCount) else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (totals.overdueCount > 0) Kasho.colors.expense else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SelectChip(stringResource(R.string.open), !showSettled, { showSettled = false })
                        SelectChip(stringResource(R.string.settled), showSettled, { showSettled = true })
                    }
                }
                if (list.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Filled.Handshake,
                            title = stringResource(if (showSettled) R.string.no_settled_debts else R.string.no_open_debts),
                            message = stringResource(R.string.debts_empty_message),
                        )
                    }
                } else {
                    items(list, key = { it.id }) { debt -> DebtCard(debt, d, now) { nav.navigate(Routes.debtDetail(debt.id)) } }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { nav.navigate(Routes.debtEdit(direction = direction.name)) },
            icon = { Icon(Icons.Filled.Add, null) },
            text = { Text(stringResource(R.string.add_debt)) },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
}

@Composable
fun DebtCard(debt: DebtEntity, d: FinanceData, now: Long, onClick: () -> Unit) {
    val context = LocalContext.current
    val paid = d.paidByDebt[debt.id] ?: 0
    val remaining = d.remaining(debt)
    val overdue = remaining > 0 && debt.dueDate != null && debt.dueDate < now
    GlassCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(debt.personName, style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.paid_of, MoneyFormatter.format(paid, debt.currency), MoneyFormatter.format(debt.originalAmountMinor, debt.currency)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                AmountText(remaining, debt.currency, style = MaterialTheme.typography.titleMedium, hidden = d.settings.hideBalances)
                Text(stringResource(R.string.remaining), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(10.dp))
        KashoProgress(
            if (debt.originalAmountMinor > 0) paid.toFloat() / debt.originalAmountMinor else 0f,
            color = if (remaining == 0L) Kasho.colors.income else MaterialTheme.colorScheme.primary,
            height = 6,
        )
        if (debt.dueDate != null && remaining > 0) {
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .background(
                        (if (overdue) Kasho.colors.expense else MaterialTheme.colorScheme.primary).copy(alpha = 0.12f),
                        RoundedCornerShape(50),
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    stringResource(if (overdue) R.string.overdue_since else R.string.due_on, Labels.date(context, Dates.toLocalDate(debt.dueDate))),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (overdue) Kasho.colors.expense else MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/** "Record payment" from the quick-add menu: choose which open debt the payment is for. */
@Composable
fun PaymentPickerScreen(nav: NavHostController) {
    val data by appContainer().data.collectAsStateWithLifecycle()
    val d = data ?: return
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
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Text(stringResource(R.string.choose_debt), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    listOf(DebtDirection.OWED_TO_ME, DebtDirection.I_OWE).forEach { dir ->
                        val group = open.filter { it.direction == dir }
                        if (group.isNotEmpty()) {
                            item {
                                Text(
                                    stringResource(if (dir == DebtDirection.OWED_TO_ME) R.string.owed_to_me else R.string.i_owe),
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                            items(group, key = { it.id }) { debt ->
                                DebtCard(debt, d, now) {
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

