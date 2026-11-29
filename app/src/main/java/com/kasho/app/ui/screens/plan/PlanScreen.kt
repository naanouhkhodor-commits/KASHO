package com.kasho.app.ui.screens.plan

import com.kasho.app.ui.glass.*

import com.kasho.app.ui.glass.glassBarSpace
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kasho.app.AppContainer
import com.kasho.app.R
import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.core.money.Money
import com.kasho.app.core.money.MoneyFormatter
import com.kasho.app.core.util.Dates
import com.kasho.app.data.db.entity.BudgetEntity
import com.kasho.app.data.db.entity.CategoryType
import com.kasho.app.data.db.entity.SavingsGoalEntity
import com.kasho.app.data.repository.FinanceData
import com.kasho.app.domain.FinanceCalculator
import com.kasho.app.ui.components.AmountDialog
import com.kasho.app.ui.components.AmountInput
import com.kasho.app.ui.components.AmountText
import com.kasho.app.ui.components.ConfirmDialog
import com.kasho.app.ui.components.CurrencyPickerDialog
import com.kasho.app.ui.components.DateField
import com.kasho.app.ui.components.EmptyState
import com.kasho.app.ui.components.IconTile
import com.kasho.app.ui.components.KashoBackground
import com.kasho.app.ui.components.KashoIcons
import com.kasho.app.ui.components.KashoProgress
import com.kasho.app.ui.components.KashoTextField
import com.kasho.app.ui.components.KashoTopBar
import com.kasho.app.ui.components.Labels
import com.kasho.app.ui.components.PillTabs
import com.kasho.app.ui.components.SectionHeader
import com.kasho.app.ui.navigation.appContainer
import com.kasho.app.ui.theme.Kasho
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun PlanScreen(nav: NavHostController) {
    val container = appContainer()
    val data by container.data.collectAsStateWithLifecycle()
    val d = data ?: return
    // KASHO manages spending: this tab is the monthly budget (savings goals were removed from the UI;
    // their stored data is kept untouched).
    KashoBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            KashoTopBar(stringResource(R.string.budget))
            BudgetTab(d, container)
        }
    }
}

@Composable
private fun BudgetTab(d: FinanceData, container: AppContainer) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var monthOffset by rememberSaveable { mutableIntStateOf(0) }
    val month = YearMonth.now(Dates.zone).plusMonths(monthOffset.toLong())
    val range = Dates.monthRange(month)
    val overall = d.budgets.firstOrNull { it.categoryId == null }
    val catBudgets = d.budgets.filter { it.categoryId != null && d.categoryById[it.categoryId] != null }
    var editOverall by remember { mutableStateOf(false) }
    var editCategory by remember { mutableStateOf<BudgetEntity?>(null) }
    var addCategory by remember { mutableStateOf(false) }
    var deleteBudget by remember { mutableStateOf<BudgetEntity?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = glassBarSpace()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassIconButton(onClick = { monthOffset-- }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.previous)) }
                Text(Labels.month(context, month), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                GlassIconButton(onClick = { monthOffset++ }, enabled = monthOffset < 0) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.next)) }
            }
        }
        item {
            if (overall == null) {
                GlassCard(Modifier.fillMaxWidth()) {
                    EmptyState(
                        icon = Icons.Filled.Flag,
                        title = stringResource(R.string.no_budget_title),
                        message = stringResource(R.string.no_budget_message),
                        action = stringResource(R.string.set_monthly_budget),
                        onAction = { editOverall = true },
                    )
                }
            } else {
                val p = FinanceCalculator.budgetProgress(overall, d.transactions, range, d.rates)
                BudgetCard(
                    title = stringResource(R.string.monthly_budget),
                    progress = p,
                    big = true,
                    onClick = { editOverall = true },
                )
            }
        }
        item {
            SectionHeader(
                stringResource(R.string.category_limits),
                action = stringResource(R.string.add),
                onAction = { addCategory = true },
            )
        }
        if (catBudgets.isEmpty()) {
            item {
                Text(stringResource(R.string.no_category_limits), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            items(catBudgets, key = { it.id }) { b ->
                val c = d.categoryById[b.categoryId]
                val p = FinanceCalculator.budgetProgress(b, d.transactions, range, d.rates)
                BudgetCard(
                    title = Labels.categoryName(context, c),
                    progress = p,
                    big = false,
                    icon = c?.let { KashoIcons.category(it.iconKey) },
                    tint = c?.let { Color(it.colorArgb) },
                    onClick = { editCategory = b },
                )
            }
        }
        item {
            Text(stringResource(R.string.budget_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    if (editOverall) {
        BudgetDialog(
            title = stringResource(R.string.monthly_budget),
            initialCurrency = overall?.currency ?: d.base,
            initialAmount = overall?.let { Money.toPlainInput(it.amountMinor, it.currency) } ?: "",
            categories = null,
            onDelete = overall?.let { { deleteBudget = it } },
            onDismiss = { editOverall = false },
        ) { _, amount, currency -> scope.launch { runCatching { container.budgets.setBudget(null, amount, currency) } } }
    }
    if (addCategory || editCategory != null) {
        val existing = editCategory
        val used = catBudgets.mapNotNull { it.categoryId }.toSet()
        val choices = d.categories.filter { it.type == CategoryType.EXPENSE && !it.archived && (it.id !in used || it.id == existing?.categoryId) }
        BudgetDialog(
            title = stringResource(R.string.category_limit),
            initialCurrency = existing?.currency ?: d.base,
            initialAmount = existing?.let { Money.toPlainInput(it.amountMinor, it.currency) } ?: "",
            categories = choices.map { it.id to Labels.categoryName(context, it) },
            initialCategory = existing?.categoryId ?: choices.firstOrNull()?.id,
            onDelete = existing?.let { { deleteBudget = it } },
            onDismiss = { addCategory = false; editCategory = null },
        ) { catId, amount, currency -> scope.launch { runCatching { container.budgets.setBudget(catId, amount, currency) } } }
    }
    deleteBudget?.let { b ->
        ConfirmDialog(
            stringResource(R.string.remove_budget_title), stringResource(R.string.remove_budget_text), stringResource(R.string.remove),
            onConfirm = { scope.launch { container.budgets.delete(b.id) } },
            onDismiss = { deleteBudget = null },
        )
    }
}

@Composable
private fun BudgetCard(
    title: String,
    progress: FinanceCalculator.BudgetProgress,
    big: Boolean,
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    tint: Color? = null,
) {
    val cur = progress.budget.currency
    GlassCard(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null && tint != null) {
                IconTile(icon, tint, size = 36.dp)
                Spacer(Modifier.width(12.dp))
            }
            Text(title, style = if (big) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(
                "${progress.percent}%",
                style = MaterialTheme.typography.titleSmall,
                color = if (progress.isOver) Kasho.colors.expense else if (progress.fraction >= 0.85f) Kasho.colors.warning else MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.height(10.dp))
        KashoProgress(progress.fraction, height = if (big) 10 else 7)
        Spacer(Modifier.height(10.dp))
        Row {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.spent), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                AmountText(progress.spent, cur, style = MaterialTheme.typography.titleSmall)
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(if (progress.isOver) R.string.over_budget else R.string.left), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                AmountText(kotlin.math.abs(progress.remaining), cur, style = MaterialTheme.typography.titleSmall, color = if (progress.isOver) Kasho.colors.expense else Kasho.colors.income)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(stringResource(R.string.limit), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                AmountText(progress.budget.amountMinor, cur, style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

@Composable
private fun BudgetDialog(
    title: String,
    initialCurrency: CurrencyCode,
    initialAmount: String,
    categories: List<Pair<Long, String>>?,
    initialCategory: Long? = null,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
    onSave: (Long?, Long, CurrencyCode) -> Unit,
) {
    var amount by rememberSaveable { mutableStateOf(initialAmount) }
    var currency by rememberSaveable { mutableStateOf(initialCurrency) }
    var categoryId by rememberSaveable { mutableStateOf(initialCategory) }
    var pickCurrency by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    GlassDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (categories != null) {
                    if (categories.isEmpty()) {
                        Text(stringResource(R.string.all_categories_have_limits))
                    } else {
                        Column(Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
                            categories.forEach { (id, name) ->
                                com.kasho.app.ui.components.SelectChip(
                                    name, categoryId == id, { categoryId = id },
                                    modifier = Modifier.padding(vertical = 3.dp),
                                )
                            }
                        }
                    }
                }
                AmountInput(amount, { amount = it; error = false }, currency, { pickCurrency = true }, isError = error, label = stringResource(R.string.monthly_limit))
                if (onDelete != null) {
                    GlassTextButton(onClick = { onDelete(); onDismiss() }) { Text(stringResource(R.string.remove_budget_title), color = Kasho.colors.expense) }
                }
            }
        },
        confirmButton = {
            GlassTextButton(onClick = {
                val minor = Money.parse(amount, currency)
                if (minor == null || minor <= 0 || (categories != null && categoryId == null)) {
                    error = true
                } else {
                    onSave(categoryId, minor, currency); onDismiss()
                }
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { GlassTextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
    if (pickCurrency) CurrencyPickerDialog(currency, { currency = it }) { pickCurrency = false }
}
