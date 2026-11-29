package com.kasho.app.ui.screens.today

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kasho.app.R
import com.kasho.app.core.util.Dates
import com.kasho.app.ui.components.ActivityRow
import com.kasho.app.ui.components.AmountInput
import com.kasho.app.ui.components.ConfirmDialog
import com.kasho.app.ui.components.DateField
import com.kasho.app.ui.components.DualAmount
import com.kasho.app.ui.components.DualDisplay
import com.kasho.app.ui.components.EmptyState
import com.kasho.app.ui.components.KashoBackground
import com.kasho.app.ui.components.KashoTextField
import com.kasho.app.ui.components.KashoTopBar
import com.kasho.app.ui.components.Labels
import com.kasho.app.ui.components.LocalHaptics
import com.kasho.app.ui.components.OtherAmount
import com.kasho.app.ui.components.SectionHeader
import com.kasho.app.ui.components.SelectChip
import com.kasho.app.ui.components.WalletPicker
import com.kasho.app.ui.components.WarningBanner
import com.kasho.app.ui.glass.GlassButton
import com.kasho.app.ui.glass.GlassCard
import com.kasho.app.ui.glass.GlassIconButton
import com.kasho.app.ui.navigation.Routes
import com.kasho.app.ui.navigation.kashoViewModel
import com.kasho.app.ui.theme.Kasho

/**
 * Daily expenses in as few steps as possible: type the amount, (optionally) a name,
 * tap a category, Add. The date is today unless changed. The day's total and its
 * expenses sit right below, each one editable (tap) or deletable (bin, with confirmation).
 */
@Composable
fun TodayScreen(nav: NavHostController) {
    val vm = kashoViewModel(key = "today") { QuickExpenseViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val form by vm.form.collectAsStateWithLifecycle()
    val haptics = LocalHaptics.current
    val context = LocalContext.current
    var confirmDelete by remember { mutableStateOf<Long?>(null) }
    var justAdded by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        vm.events.collect { e ->
            when (e) {
                QuickEvent.Added -> { haptics.success(); justAdded++ }
                QuickEvent.Deleted -> haptics.success()
            }
        }
    }

    KashoBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            KashoTopBar(stringResource(R.string.daily_expenses), onBack = { nav.popBackStack() })
            val s = state ?: return@Column
            val d = s.data
            val dual = DualDisplay.from(d)
            val isToday = s.day == Dates.today()
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // The day's total first: the number people look for.
                item(key = "total") {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text(
                            if (isToday) stringResource(R.string.spent_today) else stringResource(R.string.spent_on, Labels.date(context, s.day)),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                        DualAmount(
                            s.total, s.base,
                            other = s.secondaryTotal?.let { t -> s.secondary?.let { OtherAmount(t, it) } },
                            dual = dual,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Kasho.colors.expense,
                            hidden = d.settings.hideBalances,
                            modifier = Modifier.testTag("today_total"),
                        )
                        Text(
                            context.resources.getQuantityString(R.plurals.expenses_count, s.items.size, s.items.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (s.missing.isNotEmpty()) {
                    item(key = "missing") {
                        WarningBanner(
                            text = stringResource(R.string.missing_rates_warning, s.missing.joinToString { it.name }),
                            action = stringResource(R.string.set_rates),
                            onAction = { nav.navigate(Routes.RATES) },
                        )
                    }
                }

                item(key = "form") {
                    val walletId = form.walletId ?: s.walletId
                    val currency = walletId?.let { d.walletById[it]?.currency } ?: s.currency
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AmountInput(
                            value = form.amount,
                            onValueChange = vm::setAmount,
                            currency = currency,
                            onCurrencyClick = null,
                            accent = Kasho.colors.expense,
                            isError = form.amountError,
                            errorText = stringResource(R.string.err_amount),
                        )
                        KashoTextField(
                            value = form.title,
                            onValueChange = vm::setTitle,
                            label = stringResource(R.string.expense_name),
                            supporting = stringResource(R.string.optional_title_hint),
                            modifier = Modifier.testTag("quick_title"),
                        )
                        // One row of categories, most used first: one tap, no dialog.
                        val selected = form.categoryId ?: s.suggestedCategoryId
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 2.dp)) {
                            items(s.categories, key = { it.id }) { c ->
                                SelectChip(
                                    label = Labels.categoryName(context, c),
                                    selected = c.id == selected,
                                    onClick = { vm.setCategory(c.id) },
                                    icon = com.kasho.app.ui.components.KashoIcons.category(c.iconKey),
                                    tint = androidx.compose.ui.graphics.Color(c.colorArgb),
                                    modifier = Modifier.testTag("quick_cat_${c.id}"),
                                )
                            }
                        }
                        DateField(stringResource(R.string.date), form.date, { it?.let(vm::setDate) })
                        form.error?.takeIf { !form.amountError }?.let {
                            Text(Labels.error(context, it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                        }
                        GlassButton(
                            onClick = { vm.add { cid -> Labels.categoryName(context, cid?.let { d.categoryById[it] }) } },
                            enabled = !form.saving,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("quick_add_button"),
                            shape = RoundedCornerShape(18.dp),
                        ) {
                            Text(stringResource(R.string.add_expense), style = MaterialTheme.typography.titleMedium)
                        }
                        // Rarely needed extras stay one tap away.
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            com.kasho.app.ui.glass.GlassTextButton(onClick = { nav.navigate(Routes.entry("EXPENSE")) }, modifier = Modifier.testTag("more_details")) {
                                Text(stringResource(R.string.more_details))
                            }
                            com.kasho.app.ui.glass.GlassTextButton(onClick = { nav.navigate(Routes.entry("INCOME")) }, modifier = Modifier.testTag("add_income_link")) {
                                Text(stringResource(R.string.add_income), color = Kasho.colors.income)
                            }
                        }
                        if (justAdded > 0) {
                            Text(
                                stringResource(R.string.expense_added),
                                style = MaterialTheme.typography.bodySmall,
                                color = Kasho.colors.income,
                                modifier = Modifier.align(Alignment.CenterHorizontally).testTag("quick_added"),
                            )
                        }
                    }
                }

                item(key = "header") {
                    SectionHeader(stringResource(if (isToday) R.string.todays_expenses else R.string.expenses_that_day))
                }
                if (s.items.isEmpty()) {
                    item(key = "empty") {
                        GlassCard(Modifier.fillMaxWidth()) {
                            EmptyState(
                                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                                title = stringResource(R.string.no_expenses_today),
                                message = stringResource(R.string.no_expenses_today_hint),
                            )
                        }
                    }
                } else {
                    item(key = "list") {
                        GlassCard(Modifier.fillMaxWidth(), padding = 8.dp) {
                            s.items.forEach { item ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        ActivityRow(item, d, d.settings.hideBalances) {
                                            nav.navigate(Routes.entry("EXPENSE", item.recordId))
                                        }
                                    }
                                    GlassIconButton(
                                        onClick = { haptics.warning(); confirmDelete = item.recordId },
                                        modifier = Modifier.padding(start = 4.dp).testTag("quick_delete_${item.recordId}"),
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete), modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
                item(key = "bottom") { Spacer(Modifier.navigationBarsPadding()) }
            }
        }
    }

    confirmDelete?.let { id ->
        ConfirmDialog(
            title = stringResource(R.string.delete_record_title),
            text = stringResource(R.string.delete_record_text),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = { confirmDelete = null; vm.delete(id) },
            onDismiss = { confirmDelete = null },
        )
    }
}
