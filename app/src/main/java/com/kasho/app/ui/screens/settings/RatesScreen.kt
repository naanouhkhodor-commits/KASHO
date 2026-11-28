package com.kasho.app.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kasho.app.R
import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.core.money.ExchangeRates
import com.kasho.app.core.money.Money
import com.kasho.app.core.money.MoneyFormatter
import com.kasho.app.core.util.Dates
import com.kasho.app.ui.components.GlassCard
import com.kasho.app.ui.components.KashoBackground
import com.kasho.app.ui.components.KashoTopBar
import com.kasho.app.ui.components.Labels
import com.kasho.app.ui.components.PillTabs
import com.kasho.app.ui.navigation.appContainer
import com.kasho.app.ui.theme.Kasho
import kotlinx.coroutines.launch
import java.math.BigDecimal

@Composable
fun RatesScreen(nav: NavHostController) {
    val container = appContainer()
    val data by container.data.collectAsStateWithLifecycle()
    val entries by container.rates.entries.collectAsStateWithLifecycle(emptyList())
    val d = data ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var edit by remember { mutableStateOf<CurrencyCode?>(null) }
    val base = d.base
    val updated = entries.associate { it.currency to it.updatedAt }

    KashoBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            KashoTopBar(stringResource(R.string.exchange_rates), onBack = { nav.popBackStack() })
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    GlassCard(Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.base_currency_is, base.name), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(stringResource(R.string.rates_explain), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (!d.rates.has(base)) {
                            Spacer(Modifier.height(6.dp))
                            Text(stringResource(R.string.base_rate_missing), style = MaterialTheme.typography.bodySmall, color = Kasho.colors.warning)
                        }
                    }
                }
                items(CurrencyCode.entries.filter { it != base }) { c ->
                    val rate = d.rates.rate(c, base)
                    GlassCard(Modifier.fillMaxWidth(), onClick = { edit = c }, padding = 14.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${c.name} · ${stringResource(Labels.currencyName(c))}", style = MaterialTheme.typography.titleSmall)
                                if (rate != null) {
                                    // Show tiny rates inverted (1 USD = 89,500 LBP reads better than 0.000011).
                                    val line = if (rate < BigDecimal("0.01")) {
                                        "1 ${base.name} = ${MoneyFormatter.formatRate(BigDecimal.ONE.divide(rate, ExchangeRates.MC))} ${c.name}"
                                    } else {
                                        "1 ${c.name} = ${MoneyFormatter.formatRate(rate)} ${base.name}"
                                    }
                                    Text(
                                        line,
                                        style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    updated[c]?.let {
                                        Text(
                                            stringResource(R.string.updated_on, Labels.date(context, Dates.toLocalDate(it))),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                } else {
                                    Text(stringResource(R.string.rate_not_set), style = MaterialTheme.typography.bodySmall, color = Kasho.colors.warning)
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.edit), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }

    edit?.let { c ->
        RateDialog(c, base, d.rates, onDismiss = { edit = null }) { rateInBase ->
            scope.launch { container.rates.setRate(c, base, rateInBase) }
        }
    }
}

@Composable
private fun RateDialog(
    currency: CurrencyCode,
    base: CurrencyCode,
    rates: ExchangeRates,
    onDismiss: () -> Unit,
    onSave: (BigDecimal) -> Unit,
) {
    // Direction 0: "1 currency = x base"; 1: "1 base = x currency" (handy for LBP, EGP, TRY...).
    val current = rates.rate(currency, base)
    var direction by rememberSaveable { mutableIntStateOf(if (current != null && current < BigDecimal("0.01")) 1 else 0) }
    var text by rememberSaveable {
        mutableStateOf(
            current?.let {
                (if (direction == 0) it else BigDecimal.ONE.divide(it, ExchangeRates.MC)).stripTrailingZeros().toPlainString()
            } ?: "",
        )
    }
    var error by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.set_rate_for, currency.name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PillTabs(
                    listOf("1 ${currency.name} → ${base.name}", "1 ${base.name} → ${currency.name}"),
                    direction,
                    { new ->
                        val v = parseRate(text)
                        if (v != null && new != direction) text = BigDecimal.ONE.divide(v, ExchangeRates.MC).stripTrailingZeros().toPlainString()
                        direction = new
                    },
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; error = false },
                    singleLine = true,
                    prefix = { Text(if (direction == 0) "1 ${currency.name} = " else "1 ${base.name} = ") },
                    suffix = { Text(if (direction == 0) base.name else currency.name) },
                    isError = error,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(16.dp),
                    textStyle = MaterialTheme.typography.titleMedium.copy(textDirection = TextDirection.Ltr),
                )
                Text(stringResource(R.string.rate_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val v = parseRate(text)
                if (v == null) {
                    error = true
                } else {
                    onSave(if (direction == 0) v else BigDecimal.ONE.divide(v, ExchangeRates.MC))
                    onDismiss()
                }
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private fun parseRate(input: String): BigDecimal? {
    val s = Money.normalizeDigits(input).replace('٫', '.').replace(",", "").trim()
    val v = s.toBigDecimalOrNull() ?: return null
    return v.takeIf { it.signum() > 0 }
}
