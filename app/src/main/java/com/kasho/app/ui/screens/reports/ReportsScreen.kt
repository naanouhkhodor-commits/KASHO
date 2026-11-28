package com.kasho.app.ui.screens.reports

import com.kasho.app.ui.glass.*

import com.kasho.app.ui.glass.glassBarSpace
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import com.kasho.app.ui.components.SelectChip
import androidx.compose.ui.platform.testTag
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kasho.app.AppContainer
import com.kasho.app.R
import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.core.money.MoneyFormatter
import com.kasho.app.core.util.Dates
import com.kasho.app.data.db.entity.TransactionType
import com.kasho.app.data.export.CsvExporter
import com.kasho.app.data.repository.FinanceData
import com.kasho.app.domain.FinanceCalculator
import com.kasho.app.ui.components.AmountText
import com.kasho.app.ui.components.BarPoint
import com.kasho.app.ui.components.DonutChart
import com.kasho.app.ui.components.EmptyState
import com.kasho.app.ui.components.IncomeExpenseBars
import com.kasho.app.ui.components.KashoBackground
import com.kasho.app.ui.components.KashoProgress
import com.kasho.app.ui.components.KashoTopBar
import com.kasho.app.ui.components.Labels
import com.kasho.app.ui.components.LegendRow
import com.kasho.app.ui.components.PillTabs
import com.kasho.app.ui.components.Slice
import com.kasho.app.ui.components.WarningBanner
import com.kasho.app.ui.navigation.Routes
import com.kasho.app.ui.navigation.appContainer
import com.kasho.app.ui.theme.Kasho
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth

@Composable
fun ReportsScreen(nav: NavHostController) {
    val container = appContainer()
    val data by container.data.collectAsStateWithLifecycle()
    val d = data ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var mode by rememberSaveable { mutableIntStateOf(0) } // 0 month, 1 year
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val now = YearMonth.now(Dates.zone)
    val month = now.plusMonths(offset.toLong())
    val year = now.year + offset
    val range = if (mode == 0) Dates.monthRange(month) else Dates.yearRange(year)
    val prevRange = if (mode == 0) Dates.monthRange(month.minusMonths(1)) else Dates.yearRange(year - 1)
    val label = if (mode == 0) Labels.month(context, month) else year.toString()

    // Report currency: primary by default; the secondary when the user switches to it.
    val secondary = d.settings.currencyPair.secondary
    var useSecondary by rememberSaveable { mutableStateOf(false) }
    val reportCurrency = if (useSecondary && secondary != null) secondary else d.base
    val otherCurrency = if (secondary == null) null else if (reportCurrency == d.base) secondary else d.base
    val report = remember(d, mode, offset, context, reportCurrency) { buildReport(context, d, mode, month, year, range, prevRange, reportCurrency) }
    val otherSummary = remember(d, mode, offset, otherCurrency) {
        otherCurrency?.let { FinanceCalculator.periodSummary(d.transactions, range, it, d.rates) }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch { exportCsv(context, container, d, range, uri) }
    }

    KashoBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            KashoTopBar(stringResource(R.string.tab_reports), actions = {
                GlassIconButton(onClick = { exportLauncher.launch("KASHO-report-${label.replace(' ', '-')}.csv") }) {
                    Icon(Icons.Filled.FileDownload, stringResource(R.string.export_csv))
                }
            })
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = glassBarSpace()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    PillTabs(listOf(stringResource(R.string.monthly), stringResource(R.string.yearly)), mode, { mode = it; offset = 0 })
                }
                if (secondary != null) item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.show_in), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        SelectChip(d.base.name, !useSecondary, { useSecondary = false }, modifier = Modifier.testTag("report_primary"))
                        SelectChip(secondary.name, useSecondary, { useSecondary = true }, modifier = Modifier.testTag("report_secondary"))
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlassIconButton(onClick = { offset-- }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.previous)) }
                        Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                        GlassIconButton(onClick = { offset++ }, enabled = offset < 0) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.next)) }
                    }
                }
                if (report.missing.isNotEmpty()) {
                    item {
                        WarningBanner(
                            stringResource(R.string.missing_rates_warning, report.missing.joinToString { it.name }),
                            action = stringResource(R.string.set_rates),
                            onAction = { nav.navigate(Routes.RATES) },
                        )
                    }
                }
                item { SummaryCard(report, reportCurrency, if (mode == 0) R.string.vs_last_month else R.string.vs_last_year, otherSummary, otherCurrency, d) }
                item {
                    GlassChartContainer(stringResource(if (mode == 0) R.string.monthly_comparison else R.string.months_of_year)) {
                        IncomeExpenseBars(report.bars, chartHeight = 140.dp)
                    }
                }
                if (report.breakdown.isEmpty()) {
                    item {
                        GlassCard(Modifier.fillMaxWidth()) {
                            EmptyState(Icons.Filled.Insights, stringResource(R.string.no_expenses_period), stringResource(R.string.no_expenses_period_message))
                        }
                    }
                } else {
                    item { DistributionCard(report, d, reportCurrency) }
                }
            }
        }
    }
}

private data class Report(
    val summary: FinanceCalculator.PeriodSummary,
    val previous: FinanceCalculator.PeriodSummary,
    val bars: List<BarPoint>,
    val breakdown: List<FinanceCalculator.CategoryAmount>,
    val missing: Set<CurrencyCode>,
)

private fun buildReport(context: Context, d: FinanceData, mode: Int, month: YearMonth, year: Int, range: LongRange, prev: LongRange, cur: CurrencyCode): Report {
    // Each record converts with the rate frozen when it was saved.
    val summary = FinanceCalculator.periodSummary(d.transactions, range, cur, d.rates)
    val previous = FinanceCalculator.periodSummary(d.transactions, prev, cur, d.rates)
    val months = if (mode == 0) (5 downTo 0).map { month.minusMonths(it.toLong()) } else (1..12).map { YearMonth.of(year, it) }
    val bars = months.map { m ->
        val s = FinanceCalculator.periodSummary(d.transactions, Dates.monthRange(m), cur, d.rates)
        BarPoint(if (mode == 1) m.monthValue.toString() else Labels.monthShort(context, m), s.income, s.expense, highlighted = mode == 1 || m == month)
    }
    val (breakdown, missing) = FinanceCalculator.categoryBreakdown(d.transactions, range, TransactionType.EXPENSE, cur, d.rates)
    return Report(summary, previous, bars, breakdown, summary.missing + previous.missing + missing)
}

@Composable
private fun SummaryCard(r: Report, base: CurrencyCode, compareLabel: Int, other: FinanceCalculator.PeriodSummary?, otherCurrency: CurrencyCode?, d: FinanceData) {
    val colors = Kasho.colors
    val dual = com.kasho.app.ui.components.DualDisplay.from(d)
    @Composable
    fun OtherLine(v: Long) {
        if (other != null && otherCurrency != null) {
            Text(dual.format(com.kasho.app.ui.components.OtherAmount(v, otherCurrency)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
    GlassCard(Modifier.fillMaxWidth()) {
        Row {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.income), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                AmountText(r.summary.income, base, style = MaterialTheme.typography.titleLarge, color = colors.income)
                OtherLine(other?.income ?: 0)
                Change(r.summary.income, r.previous.income, positiveIsGood = true, compareLabel)
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.expenses), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                AmountText(r.summary.expense, base, style = MaterialTheme.typography.titleLarge, color = colors.expense)
                OtherLine(other?.expense ?: 0)
                Change(r.summary.expense, r.previous.expense, positiveIsGood = false, compareLabel)
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.net_flow), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                AmountText(r.summary.net, base, style = MaterialTheme.typography.titleMedium, showSign = true, color = if (r.summary.net >= 0) colors.income else colors.expense)
                OtherLine(other?.net ?: 0)
            }
        }
        if (r.summary.income > 0) {
            Spacer(Modifier.height(6.dp))
            val rate = ((r.summary.net.coerceAtLeast(0) * 100) / r.summary.income).toInt()
            Text(stringResource(R.string.savings_rate, rate), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Change(now: Long, before: Long, positiveIsGood: Boolean, compareLabel: Int) {
    if (before <= 0) return
    val pct = ((now - before) * 100 / before).toInt()
    val good = if (positiveIsGood) pct >= 0 else pct <= 0
    Text(
        (if (pct > 0) "+" else "") + "$pct% " + stringResource(compareLabel),
        style = MaterialTheme.typography.labelSmall,
        color = if (pct == 0) MaterialTheme.colorScheme.onSurfaceVariant else if (good) Kasho.colors.income else Kasho.colors.expense,
    )
}

@Composable
private fun DistributionCard(r: Report, d: FinanceData, cur: CurrencyCode) {
    val context = LocalContext.current
    val total = r.breakdown.sumOf { it.amount }.coerceAtLeast(1)
    val top = r.breakdown.take(5)
    val rest = r.breakdown.drop(5).sumOf { it.amount }
    val neutral = Kasho.colors.neutral
    val slices = top.map { ca -> Slice(ca.amount, ca.categoryId?.let { d.categoryById[it] }?.let { Color(it.colorArgb) } ?: neutral) } +
        if (rest > 0) listOf(Slice(rest, neutral.copy(alpha = 0.5f))) else emptyList()
    GlassChartContainer(stringResource(R.string.expense_distribution)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            DonutChart(slices) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.total), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    AmountText(r.summary.expense, cur, style = MaterialTheme.typography.titleSmall)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.top_categories), style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(4.dp))
        top.forEachIndexed { i, ca ->
            val c = ca.categoryId?.let { d.categoryById[it] }
            val pct = (ca.amount * 100 / total).toInt()
            LegendRow(slices[i].color, Labels.categoryName(context, c), MoneyFormatter.format(ca.amount, cur), pct)
            KashoProgress(ca.amount.toFloat() / total, color = slices[i].color, height = 4)
            Spacer(Modifier.height(4.dp))
        }
        if (rest > 0) {
            LegendRow(neutral.copy(alpha = 0.5f), stringResource(R.string.others), MoneyFormatter.format(rest, cur), (rest * 100 / total).toInt())
        }
    }
}

private suspend fun exportCsv(context: Context, container: AppContainer, d: FinanceData, range: LongRange?, uri: Uri) {
    val labels = csvLabels(context, d)
    val result = withContext(Dispatchers.IO) {
        runCatching {
            val csv = container.csv.export(d, range, labels)
            context.contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray(Charsets.UTF_8)) } ?: error("no stream")
        }
    }
    Toast.makeText(
        context,
        if (result.isSuccess) context.getString(R.string.export_done) else context.getString(R.string.err_export),
        Toast.LENGTH_SHORT,
    ).show()
}

fun csvLabels(context: Context, d: FinanceData) = CsvExporter.Labels(
    headers = listOf(
        context.getString(R.string.date), context.getString(R.string.type), context.getString(R.string.csv_title),
        context.getString(R.string.category), context.getString(R.string.wallet), context.getString(R.string.amount),
        context.getString(R.string.currency),
        context.getString(R.string.csv_converted, d.base.name), context.getString(R.string.csv_rate),
        context.getString(R.string.note),
    ),
    expense = context.getString(R.string.expense),
    income = context.getString(R.string.income),
    transfer = context.getString(R.string.transfer),
    debtToMe = context.getString(R.string.debt_lent_label),
    debtIOwe = context.getString(R.string.debt_borrowed_label),
    payment = context.getString(R.string.payment),
    categoryName = { id -> Labels.categoryName(context, id?.let { d.categoryById[it] }) },
)

/** Public helper so Settings can export everything. */
suspend fun exportAllCsv(context: Context, container: AppContainer, d: FinanceData, uri: Uri) = exportCsv(context, container, d, null, uri)
