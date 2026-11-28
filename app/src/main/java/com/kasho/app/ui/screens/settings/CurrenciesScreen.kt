package com.kasho.app.ui.screens.settings

import com.kasho.app.ui.glass.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.core.money.MoneyFormatter
import com.kasho.app.core.util.Dates
import com.kasho.app.ui.components.CurrencyPickerDialog
import com.kasho.app.ui.components.DualDisplay
import com.kasho.app.ui.components.FieldSurface
import com.kasho.app.ui.components.KashoBackground
import com.kasho.app.ui.components.KashoTopBar
import com.kasho.app.ui.components.Labels
import com.kasho.app.ui.components.ListRow
import com.kasho.app.ui.components.SelectChip
import com.kasho.app.ui.navigation.Routes
import com.kasho.app.ui.navigation.appContainer
import kotlinx.coroutines.launch

/**
 * Dual-currency settings: primary currency, optional secondary currency, the rate between
 * them, and how many decimals to show for the secondary currency.
 */
@Composable
fun CurrenciesScreen(nav: NavHostController) {
    val container = appContainer()
    val data by container.data.collectAsStateWithLifecycle()
    val entries by container.rates.entries.collectAsStateWithLifecycle(emptyList())
    val d = data ?: return
    val s = d.settings
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pickPrimary by remember { mutableStateOf(false) }
    var pickSecondary by remember { mutableStateOf(false) }
    var editRate by remember { mutableStateOf(false) }
    val primary = s.baseCurrency
    val secondary = s.currencyPair.secondary

    KashoBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            KashoTopBar(stringResource(R.string.currencies), onBack = { nav.popBackStack() })
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(stringResource(R.string.currencies_explain), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                GlassCard(Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.primary_currency), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.base_currency_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    FieldSurface(Modifier.testTag("primary_currency"), onClick = { pickPrimary = true }) {
                        Text("${primary.name} · ${stringResource(Labels.currencyName(primary))}", style = MaterialTheme.typography.bodyLarge)
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(stringResource(R.string.secondary_currency), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.secondary_currency_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    FieldSurface(Modifier.testTag("secondary_currency"), onClick = { pickSecondary = true }) {
                        Text(
                            secondary?.let { "${it.name} · ${stringResource(Labels.currencyName(it))}" } ?: stringResource(R.string.no_secondary),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }

                if (secondary != null) {
                    val rate = d.rates.rate(primary, secondary)
                    val updated = entries.filter { it.currency == primary || it.currency == secondary }.maxOfOrNull { it.updatedAt }
                    GlassCard(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.exchange_rate), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    rate?.let { DualDisplay.rateLabel(primary, secondary, it) } ?: stringResource(R.string.rate_not_set),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (rate == null) com.kasho.app.ui.theme.Kasho.colors.warning else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("pair_rate"),
                                )
                                if (rate != null && updated != null) {
                                    Text(
                                        stringResource(R.string.updated_on, Labels.date(context, Dates.toLocalDate(updated))),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            GlassIconButton(onClick = { editRate = true }, modifier = Modifier.testTag("edit_pair_rate"), tint = MaterialTheme.colorScheme.primary) {
                                Icon(Icons.Filled.Edit, stringResource(R.string.edit))
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.rate_frozen_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    GlassCard(Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.secondary_decimals), style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(R.string.secondary_decimals_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SelectChip(stringResource(R.string.decimals_auto), s.secondaryDecimals == null, { scope.launch { container.settings.setSecondaryDecimals(null) } })
                            (0..3).forEach { n ->
                                SelectChip(n.toString(), s.secondaryDecimals == n, { scope.launch { container.settings.setSecondaryDecimals(n) } })
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        val oneHundred = 100L * java.math.BigInteger.TEN.pow(primary.decimals).toLong()
                        val conv = d.rates.convert(oneHundred, primary, secondary)
                        if (conv != null) {
                            Text(
                                MoneyFormatter.format(oneHundred, primary) + "  =  " +
                                    MoneyFormatter.format(conv, secondary, displayDecimals = s.secondaryDecimals),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }

                GlassCard(Modifier.fillMaxWidth(), padding = 8.dp) {
                    ListRow(
                        stringResource(R.string.exchange_rates),
                        subtitle = stringResource(R.string.exchange_rates_hint),
                        icon = Icons.Filled.CurrencyExchange,
                        onClick = { nav.navigate(Routes.RATES) },
                    )
                }
            }
        }
    }

    if (pickPrimary) {
        CurrencyPickerDialog(primary, { c -> scope.launch { container.settings.setBaseCurrency(c) } }) { pickPrimary = false }
    }
    if (pickSecondary) {
        SecondaryPickerDialog(secondary, primary, onSelect = { c -> scope.launch { container.settings.setSecondaryCurrency(c) } }) { pickSecondary = false }
    }
    if (editRate && secondary != null) {
        RateDialog(secondary, primary, d.rates, onDismiss = { editRate = false }) { rateInPrimary ->
            scope.launch { container.rates.setRate(secondary, primary, rateInPrimary) }
        }
    }
}

@Composable
private fun SecondaryPickerDialog(selected: CurrencyCode?, primary: CurrencyCode, onSelect: (CurrencyCode?) -> Unit, onDismiss: () -> Unit) {
    GlassDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.secondary_currency)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ListRow(stringResource(R.string.no_secondary), onClick = { onSelect(null); onDismiss() }, trailing = {
                    if (selected == null) Text("✓", color = MaterialTheme.colorScheme.primary)
                })
                CurrencyCode.entries.filter { it != primary }.forEach { c ->
                    ListRow("${c.name} · ${stringResource(Labels.currencyName(c))}", onClick = { onSelect(c); onDismiss() }, trailing = {
                        if (c == selected) Text("✓", color = MaterialTheme.colorScheme.primary)
                    })
                }
            }
        },
        confirmButton = { GlassTextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

