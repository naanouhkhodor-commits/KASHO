@file:OptIn(ExperimentalMaterial3Api::class)

package com.kasho.app.ui.screens.activity

import com.kasho.app.ui.glass.*

import com.kasho.app.ui.glass.glassBarSpace
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.kasho.app.R
import com.kasho.app.core.util.Dates
import com.kasho.app.data.db.entity.CategoryType
import com.kasho.app.ui.components.ActivityKind
import com.kasho.app.ui.components.ActivityRow
import com.kasho.app.ui.components.AmountText
import com.kasho.app.ui.components.EmptyState
import com.kasho.app.ui.components.KashoBackground
import com.kasho.app.ui.components.KashoIcons
import com.kasho.app.ui.components.KashoTopBar
import com.kasho.app.ui.components.Labels
import com.kasho.app.ui.components.SelectChip
import com.kasho.app.ui.navigation.Routes
import com.kasho.app.ui.navigation.kashoViewModel
import com.kasho.app.ui.theme.Kasho
import java.time.Instant
import java.time.ZoneOffset

@Composable
fun ActivityScreen(nav: NavHostController) {
    val vm = kashoViewModel { ActivityViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val s = state ?: return
    val context = LocalContext.current
    var searching by rememberSaveable { mutableStateOf(false) }
    var periodMenu by remember { mutableStateOf(false) }
    var categoryMenu by remember { mutableStateOf(false) }
    var rangePicker by remember { mutableStateOf(false) }

    LaunchedEffect(s.data.categories) {
        vm.setCategoryNames(s.data.categories.associate { it.id to Labels.categoryName(context, it) })
    }

    KashoBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            KashoTopBar(
                title = stringResource(R.string.tab_activity),
                actions = {
                    GlassIconButton(onClick = {
                        if (searching) vm.setQuery("")
                        searching = !searching
                    }) {
                        Icon(if (searching) Icons.Filled.Close else Icons.Filled.Search, contentDescription = stringResource(R.string.search))
                    }
                },
            )
            if (searching) {
                GlassTextField(
                    value = s.filters.query,
                    onValueChange = vm::setQuery,
                    placeholder = { Text(stringResource(R.string.search_hint)) },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    singleLine = true,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TypeFilter.entries.forEach { t ->
                    SelectChip(label = stringResource(typeLabel(t)), selected = s.filters.type == t, onClick = { vm.setType(t) })
                }
            }
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SelectChip(
                    label = periodLabel(s.filters),
                    selected = s.filters.period != PeriodFilter.ALL,
                    onClick = { periodMenu = true },
                    icon = Icons.Filled.CalendarMonth,
                )
                if (s.filters.type == TypeFilter.EXPENSE || s.filters.type == TypeFilter.INCOME) {
                    val cat = s.filters.categoryId?.let { s.data.categoryById[it] }
                    SelectChip(
                        label = cat?.let { Labels.categoryName(context, it) } ?: stringResource(R.string.all_categories),
                        selected = cat != null,
                        onClick = { categoryMenu = true },
                        icon = Icons.Filled.Category,
                    )
                }
            }

            if (s.total != null && s.count > 0) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        context.resources.getQuantityString(R.plurals.records_count, s.count, s.count),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    AmountText(
                        s.total, s.totalCurrency,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (s.filters.type == TypeFilter.INCOME) Kasho.colors.income else Kasho.colors.expense,
                    )
                }
            }

            if (s.groups.isEmpty()) {
                EmptyState(
                    icon = Icons.AutoMirrored.Filled.ReceiptLong,
                    title = stringResource(if (s.data.transactions.isEmpty() && s.data.debts.isEmpty()) R.string.empty_activity_title else R.string.no_results_title),
                    message = stringResource(if (s.data.transactions.isEmpty() && s.data.debts.isEmpty()) R.string.empty_activity_message else R.string.no_results_message),
                )
            } else {
                val today = Dates.today()
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = glassBarSpace()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(s.groups, key = { it.date.toEpochDay() }) { g ->
                        Column {
                            Text(
                                Labels.relativeDay(context, g.date, today),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 6.dp, bottom = 6.dp),
                            )
                            GlassCard(Modifier.fillMaxWidth(), padding = 6.dp) {
                                g.items.forEach { item ->
                                    ActivityRow(item, s.data, false) {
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
        }
    }

    if (periodMenu) {
        GlassDialog(
            onDismissRequest = { periodMenu = false },
            title = { Text(stringResource(R.string.period)) },
            text = {
                Column {
                    PeriodFilter.entries.forEach { p ->
                        GlassTextButton(
                            onClick = {
                                periodMenu = false
                                if (p == PeriodFilter.CUSTOM) rangePicker = true else vm.setPeriod(p)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                stringResource(periodName(p)),
                                modifier = Modifier.fillMaxWidth(),
                                color = if (s.filters.period == p) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            },
            confirmButton = { GlassTextButton(onClick = { periodMenu = false }) { Text(stringResource(R.string.close)) } },
        )
    }

    if (categoryMenu) {
        val type = if (s.filters.type == TypeFilter.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
        GlassDialog(
            onDismissRequest = { categoryMenu = false },
            title = { Text(stringResource(R.string.category)) },
            text = {
                LazyColumn(Modifier.height(380.dp)) {
                    item {
                        GlassTextButton(onClick = { vm.setCategory(null); categoryMenu = false }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.all_categories), modifier = Modifier.fillMaxWidth())
                        }
                    }
                    items(s.data.categories.filter { it.type == type && !it.archived }) { c ->
                        GlassTextButton(onClick = { vm.setCategory(c.id); categoryMenu = false }, modifier = Modifier.fillMaxWidth()) {
                            Icon(KashoIcons.category(c.iconKey), null, tint = Color(c.colorArgb))
                            Spacer(Modifier.padding(4.dp))
                            Text(Labels.categoryName(context, c), modifier = Modifier.weight(1f))
                        }
                    }
                }
            },
            confirmButton = { GlassTextButton(onClick = { categoryMenu = false }) { Text(stringResource(R.string.close)) } },
        )
    }

    if (rangePicker) {
        val rs = rememberDateRangePickerState()
        GlassPanelDialog(onDismissRequest = { rangePicker = false }, maxWidth = 440.dp, outerPadding = 8.dp, innerPadding = 6.dp) {
            DateRangePicker(
                state = rs,
                modifier = Modifier.height(480.dp),
                showModeToggle = false,
                colors = androidx.compose.material3.DatePickerDefaults.colors(containerColor = Color.Transparent),
            )
            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                GlassTextButton(onClick = { rangePicker = false }) { Text(stringResource(R.string.cancel)) }
                GlassButton(onClick = {
                    val start = rs.selectedStartDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    val end = rs.selectedEndDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    if (start != null) vm.setPeriod(PeriodFilter.CUSTOM, start, end ?: start)
                    rangePicker = false
                }) { Text(stringResource(R.string.ok)) }
            }
        }
    }
}

private fun typeLabel(t: TypeFilter) = when (t) {
    TypeFilter.ALL -> R.string.filter_all
    TypeFilter.EXPENSE -> R.string.expenses
    TypeFilter.INCOME -> R.string.income
    TypeFilter.DEBT -> R.string.filter_debts
    TypeFilter.PAYMENT -> R.string.filter_payments
    TypeFilter.TRANSFER -> R.string.filter_transfers
}

private fun periodName(p: PeriodFilter) = when (p) {
    PeriodFilter.ALL -> R.string.period_all
    PeriodFilter.THIS_MONTH -> R.string.period_this_month
    PeriodFilter.LAST_MONTH -> R.string.period_last_month
    PeriodFilter.THIS_YEAR -> R.string.period_this_year
    PeriodFilter.CUSTOM -> R.string.period_custom
}

@Composable
private fun periodLabel(f: ActivityFilters): String {
    val context = LocalContext.current
    return if (f.period == PeriodFilter.CUSTOM && f.customStart != null) {
        val a = Labels.date(context, f.customStart)
        val b = f.customEnd?.let { Labels.date(context, it) } ?: a
        if (a == b) a else "$a – $b"
    } else {
        stringResource(periodName(f.period))
    }
}
