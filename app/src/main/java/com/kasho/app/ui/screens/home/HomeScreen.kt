package com.kasho.app.ui.screens.home

import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.material.icons.filled.Add
import com.kasho.app.ui.glass.*

import com.kasho.app.ui.glass.glassBarSpace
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kasho.app.R
import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.ui.components.ActivityKind
import com.kasho.app.ui.components.ActivityRow
import com.kasho.app.ui.components.AmountText
import com.kasho.app.ui.components.DualAmount
import com.kasho.app.ui.components.DualDisplay
import com.kasho.app.ui.components.OtherAmount
import com.kasho.app.ui.components.BarPoint
import com.kasho.app.ui.components.Dot
import com.kasho.app.ui.components.EmptyState
import com.kasho.app.ui.components.IconTile
import com.kasho.app.ui.components.IncomeExpenseBars
import com.kasho.app.ui.components.KashoBackground
import com.kasho.app.ui.components.KashoProgress
import com.kasho.app.ui.components.Labels
import com.kasho.app.ui.components.SectionHeader
import com.kasho.app.ui.components.WarningBanner
import com.kasho.app.ui.navigation.Routes
import com.kasho.app.ui.navigation.kashoViewModel
import com.kasho.app.ui.navigation.navigateTab
import com.kasho.app.ui.theme.Kasho

@Composable
fun HomeScreen(nav: NavHostController) {
    val vm = kashoViewModel { HomeViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val update by vm.update.collectAsStateWithLifecycle()
    val s = state ?: return
    val context = LocalContext.current

    KashoBackground {
        LazyColumn(
            Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = glassBarSpace()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.foundation.Image(
                        androidx.compose.ui.res.painterResource(R.drawable.kasho_logo),
                        contentDescription = null,
                        modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp)),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("KASHO", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(stringResource(R.string.slogan), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    GlassIconButton(onClick = { vm.toggleHidden() }) {
                        Icon(
                            if (s.hidden) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = stringResource(if (s.hidden) R.string.show_balances else R.string.hide_balances),
                        )
                    }
                    GlassIconButton(onClick = { nav.navigate(Routes.SETTINGS) }) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings))
                    }
                }
            }

            item { SpendingHero(s) { nav.navigateTab(Routes.REPORTS) } }
            item { TodayCard(s, onOpen = { nav.navigate(Routes.TODAY) }) }

            if (s.missing.isNotEmpty()) {
                item {
                    WarningBanner(
                        text = stringResource(R.string.missing_rates_warning, s.missing.joinToString { it.name }),
                        action = stringResource(R.string.set_rates),
                        onAction = { nav.navigate(Routes.RATES) },
                    )
                }
            }

            item { MonthCard(s) { nav.navigateTab(Routes.REPORTS) } }
            item { MonthSummaryCard(s, onBudget = { nav.navigateTab(Routes.PLAN) }) }
            item { DebtsCard(s) { nav.navigateTab(Routes.DEBTS) } }

            item {
                SectionHeader(
                    stringResource(R.string.recent_activity),
                    action = if (s.recent.isNotEmpty()) stringResource(R.string.see_all) else null,
                    onAction = { nav.navigateTab(Routes.ACTIVITY) },
                )
            }
            if (s.recent.isEmpty()) {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        EmptyState(
                            icon = Icons.AutoMirrored.Filled.ReceiptLong,
                            title = stringResource(R.string.empty_home_title),
                            message = stringResource(R.string.empty_home_message),
                            action = stringResource(R.string.add_expense),
                            onAction = { nav.navigate(Routes.entry("EXPENSE")) },
                        )
                    }
                }
            } else {
                item {
                    GlassCard(Modifier.fillMaxWidth(), padding = 8.dp) {
                        s.recent.forEach { item ->
                            ActivityRow(item, s.data, s.hidden) {
                                when (item.kind) {
                                    ActivityKind.EXPENSE -> nav.navigate(Routes.entry("EXPENSE", item.recordId))
                                    ActivityKind.INCOME -> nav.navigate(Routes.entry("INCOME", item.recordId))
                                    ActivityKind.TRANSFER -> nav.navigate(Routes.transfer(item.recordId))
                                    ActivityKind.DEBT, ActivityKind.PAYMENT -> nav.navigate(Routes.debtDetail(item.debtId ?: 0))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    update?.let { info ->
        GlassDialog(
            onDismissRequest = { vm.dismissUpdate() },
            icon = { Icon(Icons.Filled.SystemUpdate, contentDescription = null) },
            title = { Text(stringResource(R.string.update_available_title)) },
            text = { Text(stringResource(R.string.update_dialog_text, info.version)) },
            confirmButton = {
                GlassButton(onClick = { vm.dismissUpdate(); nav.navigate(Routes.UPDATES) }) { Text(stringResource(R.string.update_now)) }
            },
            dismissButton = { GlassTextButton(onClick = { vm.dismissUpdate() }) { Text(stringResource(R.string.later)) } },
        )
    }
}

/** KASHO is about spending: the hero shows what was spent this month (and the budget left). */
@Composable
private fun SpendingHero(s: DashboardState, onClick: () -> Unit) {
    val context = LocalContext.current
    HeroCard(Modifier.fillMaxWidth().testTag("home_spending"), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.spent_this_month), style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.75f), modifier = Modifier.weight(1f))
            Icon(Icons.Filled.ShoppingCart, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(10.dp))
        AmountText(s.monthSummary.expense, s.base, style = MaterialTheme.typography.displaySmall, color = Color.White, hidden = s.hidden)
        val dual = DualDisplay.from(s.data)
        s.monthSummary2?.let { m -> s.secondary?.let { OtherAmount(m.expense, it) } }?.takeIf { !s.hidden }?.let {
            Text(dual.format(it), style = MaterialTheme.typography.titleSmall, color = Color.White.copy(alpha = 0.78f))
        }
        Spacer(Modifier.height(14.dp))
        val b = s.budget
        Text(
            when {
                s.hidden -> Labels.month(context, s.month)
                b != null -> stringResource(
                    if (b.isOver) R.string.budget_over_by else R.string.budget_left,
                    com.kasho.app.core.money.MoneyFormatter.format(kotlin.math.abs(b.remaining), b.budget.currency),
                )
                else -> Labels.month(context, s.month)
            },
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.75f),
        )
    }
}

/** Today's spending at a glance, with a one-tap way to add an expense. */
@Composable
private fun TodayCard(s: DashboardState, onOpen: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth().testTag("home_today"), onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.spent_today), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                AmountText(s.todayExpense, s.base, style = MaterialTheme.typography.headlineSmall, color = Kasho.colors.expense, hidden = s.hidden)
                Text(
                    LocalContext.current.resources.getQuantityString(R.plurals.expenses_count, s.todayCount, s.todayCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            GlassButton(onClick = onOpen, modifier = Modifier.heightIn(min = 48.dp).testTag("home_add_expense")) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.add_expense))
            }
        }
    }
}

@Composable
private fun MonthCard(s: DashboardState, onClick: () -> Unit) {
    val context = LocalContext.current
    val colors = Kasho.colors
    GlassCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Text(Labels.month(context, s.month), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val dual = DualDisplay.from(s.data)
            val inc2 = s.monthSummary2?.let { s.secondary?.let { c -> OtherAmount(it.income, c) } }
            val exp2 = s.monthSummary2?.let { s.secondary?.let { c -> OtherAmount(it.expense, c) } }
            Stat(Modifier.weight(1f), stringResource(R.string.income), s.monthSummary.income, s.base, colors.income, Icons.Filled.ArrowDownward, s.hidden, inc2, dual)
            Stat(Modifier.weight(1f), stringResource(R.string.expenses), s.monthSummary.expense, s.base, colors.expense, Icons.Filled.ArrowUpward, s.hidden, exp2, dual)
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.net_flow), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            val net = s.monthSummary.net
            DualAmount(
                net, s.base,
                other = s.monthSummary2?.let { m -> s.secondary?.let { OtherAmount(m.net, it) } },
                dual = DualDisplay.from(s.data),
                style = MaterialTheme.typography.titleMedium,
                color = if (net >= 0) colors.income else colors.expense,
                showSign = true, hidden = s.hidden, alignEnd = true,
            )
        }
        if (s.series.any { it.income > 0 || it.expense > 0 }) {
            Spacer(Modifier.height(16.dp))
            // Inset glass well for the chart.
            Box(
                Modifier
                    .fillMaxWidth()
                    .glassSurface(Glass.shapes.medium, GlassLevel.Inset, 0.dp)
                    .padding(12.dp),
            ) {
                IncomeExpenseBars(
                    s.series.map { BarPoint(Labels.monthShort(context, it.month), it.income, it.expense, it.month == s.month) },
                    chartHeight = 72.dp,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Dot(colors.income); Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.income), style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.width(14.dp))
                Dot(colors.expense); Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.expenses), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun Stat(
    modifier: Modifier,
    label: String,
    amount: Long,
    currency: CurrencyCode,
    tint: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    hidden: Boolean,
    other: OtherAmount? = null,
    dual: DualDisplay? = null,
) {
    // Label row + full-width amount line, so large amounts fit even on narrow phones.
    Column(
        modifier
            .background(tint.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, tint, size = 26.dp)
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Spacer(Modifier.height(8.dp))
        AmountText(amount, currency, style = MaterialTheme.typography.titleMedium, hidden = hidden)
        if (other != null && dual != null && !hidden) {
            Text(dual.format(other), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun MonthSummaryCard(s: DashboardState, onBudget: () -> Unit) {
    val context = LocalContext.current
    GlassCard(Modifier.fillMaxWidth(), onClick = onBudget) {
        Text(stringResource(R.string.month_summary), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(12.dp))
        val b = s.budget
        if (b != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.budget_used), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text("${b.percent}%", style = MaterialTheme.typography.titleSmall, color = if (b.isOver) Kasho.colors.expense else MaterialTheme.colorScheme.onSurface)
            }
            Spacer(Modifier.height(8.dp))
            KashoProgress(b.fraction)
            Spacer(Modifier.height(6.dp))
            Text(
                if (s.hidden) "••••" else stringResource(
                    if (b.isOver) R.string.budget_over_by else R.string.budget_left,
                    com.kasho.app.core.money.MoneyFormatter.format(kotlin.math.abs(b.remaining), b.budget.currency),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = if (b.isOver) Kasho.colors.expense else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(stringResource(R.string.no_budget_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.top_category), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    if (s.topCategoryAmount > 0) Labels.categoryName(context, s.topCategoryId?.let { s.data.categoryById[it] }) else "—",
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.daily_average), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                AmountText(s.dailyAverage, s.base, style = MaterialTheme.typography.titleSmall, hidden = s.hidden)
            }
        }
    }
}

@Composable
private fun DebtsCard(s: DashboardState, onClick: () -> Unit) {
    val colors = Kasho.colors
    GlassCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.debts_summary), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (s.debts.overdueCount > 0) {
                Box(
                    Modifier.background(colors.expense.copy(alpha = 0.14f), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        LocalContext.current.resources.getQuantityString(R.plurals.overdue_count, s.debts.overdueCount, s.debts.overdueCount),
                        style = MaterialTheme.typography.labelMedium, color = colors.expense,
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.owed_to_me), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                DualAmount(s.debts.owedToMe, s.base, DualDisplay.from(s.data).current(s.debts.owedToMe, s.base), DualDisplay.from(s.data), style = MaterialTheme.typography.titleMedium, color = colors.income, hidden = s.hidden)
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.i_owe), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                DualAmount(s.debts.iOwe, s.base, DualDisplay.from(s.data).current(s.debts.iOwe, s.base), DualDisplay.from(s.data), style = MaterialTheme.typography.titleMedium, color = colors.expense, hidden = s.hidden)
            }
        }
    }
}
