package com.kasho.app.ui.screens.debts

import com.kasho.app.ui.glass.*
import com.kasho.app.ui.components.KashoBackground

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.kasho.app.R
import com.kasho.app.core.money.Money
import com.kasho.app.core.money.MoneyFormatter
import com.kasho.app.core.util.Dates
import com.kasho.app.data.db.entity.DebtDirection
import com.kasho.app.data.db.entity.DebtEntity
import com.kasho.app.data.db.entity.DebtPaymentEntity
import com.kasho.app.data.repository.FinanceData
import com.kasho.app.data.repository.ProductInput
import com.kasho.app.domain.DebtMath
import com.kasho.app.ui.components.ConfirmDialog
import com.kasho.app.ui.components.DateField
import com.kasho.app.ui.components.KashoProgress
import com.kasho.app.ui.components.KashoTopBar
import com.kasho.app.ui.components.Labels
import com.kasho.app.ui.components.LocalHaptics
import com.kasho.app.ui.components.SelectChip
import com.kasho.app.ui.components.WalletPicker
import com.kasho.app.ui.navigation.Routes
import com.kasho.app.ui.navigation.appContainer
import com.kasho.app.ui.theme.Kasho
import kotlinx.coroutines.launch
import java.time.LocalDate

private sealed interface Confirm {
    data class DeleteProduct(val id: Long, val name: String) : Confirm
    data class DeletePayment(val id: Long) : Confirm
    data object DeleteDebt : Confirm
    data object Settle : Confirm
}

@Composable
fun DebtDetailScreen(nav: NavHostController, id: Long, openPayment: Boolean) {
    val container = appContainer()
    val data by container.data.collectAsStateWithLifecycle()
    val d = data ?: return
    val debt = d.debtById[id]
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHaptics.current

    var addingProduct by rememberSaveable { mutableStateOf(false) }
    var editingProduct by rememberSaveable { mutableStateOf<Long?>(null) }
    var payForm by rememberSaveable { mutableStateOf(openPayment) }
    var editingPayment by rememberSaveable { mutableStateOf<Long?>(null) }
    var confirm by remember { mutableStateOf<Confirm?>(null) }
    var productError by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    if (debt == null) {
        LaunchedEffect(Unit) { nav.popBackStack() }
        return
    }
    val summary = d.debtSummary(debt)
    val now = System.currentTimeMillis()
    val status = DebtMath.status(summary, debt.dueDate, now)
    val products = d.productsByDebt[debt.id].orEmpty()
    val payments = d.payments.filter { it.debtId == debt.id }
    val dual = com.kasho.app.ui.components.DualDisplay.from(d)
    // Every amount of this debt converts with the rate frozen when the debt was created.
    val debtOther: (Long) -> com.kasho.app.ui.components.OtherAmount? = { m ->
        dual.frozen(m, debt.currency, debt.baseCurrency, debt.baseRate, debt.secondCurrency, debt.secondRate)
    }
    val debtRate = dual.frozenRate(debt.currency, debt.baseCurrency, debt.baseRate, debt.secondCurrency, debt.secondRate)

    /** Runs a repository change; reports errors in place and plays the matching haptic. */
    fun run(success: () -> Unit = {}, onError: (String) -> Unit = { message = it }, block: suspend () -> Unit) {
        scope.launch {
            runCatching { block() }
                .onSuccess { message = null; success() }
                .onFailure { haptics.warning(); onError(Labels.error(context, it)) }
        }
    }

    KashoBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            KashoTopBar(debt.personName, onBack = { nav.popBackStack() })
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // ---- Person ----
                item { PersonCard(debt, d, status) }

                // ---- Totals + payment actions ----
                item {
                    GlassCard(Modifier.fillMaxWidth(), padding = 18.dp) {
                        DebtFigures(summary, debt.currency, large = true, dual = dual.takeIf { it.enabled }, other = debtOther)
                        if (debtRate != null) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                stringResource(R.string.debt_rate_used, com.kasho.app.ui.components.DualDisplay.rateLabel(debt.currency, debtRate.first, debtRate.second)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        KashoProgress(summary.fraction, color = if (summary.isSettled) Kasho.colors.income else MaterialTheme.colorScheme.primary)
                        if (!summary.isSettled) {
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GlassButton(
                                    onClick = { haptics.tap(); editingPayment = null; payForm = true },
                                    modifier = Modifier.weight(1f).heightIn(min = 46.dp).testTag("record_payment"),
                                    shape = RoundedCornerShape(16.dp),
                                ) { Text(stringResource(R.string.record_payment), maxLines = 1) }
                                GlassSecondaryButton(
                                    onClick = { haptics.tap(); confirm = Confirm.Settle },
                                    modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                                    shape = RoundedCornerShape(16.dp),
                                ) { Text(stringResource(R.string.settle_full)) }
                            }
                        } else {
                            Spacer(Modifier.height(8.dp))
                            Text(stringResource(R.string.fully_settled), style = MaterialTheme.typography.titleSmall, color = Kasho.colors.income)
                        }
                    }
                }
                message?.let { m ->
                    item { Text(m, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 4.dp)) }
                }

                // ---- Payment form ----
                if (payForm && editingPayment == null && !summary.isSettled) {
                    item {
                        PaymentForm(
                            debt = debt, d = d, remaining = summary.remaining, existing = null,
                            onCancel = { payForm = false },
                            onSave = { amount, walletId, date, note, setError ->
                                run(success = { haptics.medium(); payForm = false }, onError = setError) {
                                    container.debts.addPayment(debt.id, amount, walletId, Dates.toEpochMillis(date), note)
                                }
                            },
                        )
                    }
                }

                // ---- Products ----
                item {
                    SectionTitle(
                        stringResource(R.string.products) + " (${products.size})",
                    ) {
                        GlassTextButton(onClick = { haptics.tap(); editingProduct = null; productError = null; addingProduct = true }, modifier = Modifier.testTag("detail_add_product")) {
                            Icon(Icons.Filled.Add, null)
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.add_product))
                        }
                    }
                }
                if (addingProduct) {
                    item {
                        ProductForm(
                            debt.currency, null,
                            dual = dual, other = debtOther,
                            onSave = { p ->
                                run(success = { addingProduct = false; productError = null }, onError = { productError = it }) {
                                    container.debts.addProduct(debt.id, ProductInput(p.name, p.quantityMilli, p.unitPriceMinor, Dates.toEpochMillis(p.date)))
                                }
                            },
                            onCancel = { addingProduct = false; productError = null },
                            externalError = productError,
                        )
                    }
                }
                item {
                    // All products in ONE box: one line each, separated by thin dividers.
                    GlassCard(Modifier.fillMaxWidth().testTag("products_box"), padding = 12.dp) {
                        products.forEachIndexed { i, p ->
                            if (editingProduct == p.id) {
                                ProductForm(
                                    dual = dual, other = debtOther,
                                    currency = debt.currency,
                                    initial = ProductDraft(
                                        p.productName.ifBlank { context.getString(R.string.product_original_amount) }, p.quantityMilli, p.unitPriceMinor,
                                        Dates.toLocalDate(if (p.date != 0L) p.date else debt.date),
                                    ),
                                    onSave = { draft ->
                                        run(success = { editingProduct = null; productError = null }, onError = { productError = it }) {
                                            container.debts.updateProduct(p.id, ProductInput(draft.name, draft.quantityMilli, draft.unitPriceMinor, Dates.toEpochMillis(draft.date)))
                                        }
                                    },
                                    onCancel = { editingProduct = null; productError = null },
                                    externalError = productError,
                                )
                            } else {
                                ProductRow(
                                    p.productName, p.quantityMilli, p.unitPriceMinor, p.totalPriceMinor, debt.currency,
                                    other = debtOther(p.totalPriceMinor), dual = dual,
                                    onEdit = { addingProduct = false; productError = null; editingProduct = p.id },
                                    onDelete = { confirm = Confirm.DeleteProduct(p.id, p.productName) },
                                    date = Dates.toLocalDate(if (p.date != 0L) p.date else debt.date),
                                    showDivider = i > 0,
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.products_total), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Text(MoneyFormatter.format(summary.total, debt.currency), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                // ---- Payments ----
                item {
                    SectionTitle(stringResource(R.string.payment_history) + " (${payments.size})") {
                        if (!summary.isSettled) {
                            GlassTextButton(onClick = { haptics.tap(); editingPayment = null; payForm = true }) {
                                Icon(Icons.Filled.Add, null)
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.record_payment))
                            }
                        }
                    }
                }
                if (payments.isEmpty()) {
                    item {
                        Text(
                            stringResource(R.string.no_payments_yet),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                } else {
                    items(payments, key = { "pay${it.id}" }) { p ->
                        if (editingPayment == p.id) {
                            PaymentForm(
                                debt = debt, d = d, remaining = summary.remaining + p.amountMinor, existing = p,
                                onCancel = { editingPayment = null },
                                onSave = { amount, _, date, note, setError ->
                                    run(success = { haptics.medium(); editingPayment = null }, onError = setError) {
                                        container.debts.updatePayment(p.id, amount, Dates.toEpochMillis(date), note)
                                    }
                                },
                            )
                        } else {
                            PaymentRow(p, debt, d, onEdit = { payForm = false; editingPayment = p.id }, onDelete = { confirm = Confirm.DeletePayment(p.id) })
                        }
                    }
                }

                // ---- Debt management (kept apart from product/payment actions) ----
                item {
                    Spacer(Modifier.height(6.dp))
                    GlassCard(Modifier.fillMaxWidth()) {
                        SectionTitle(stringResource(R.string.manage_debt))
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlassSecondaryButton(
                                onClick = { haptics.tap(); nav.navigate(Routes.debtEdit(debt.id, debt.direction.name)) },
                                modifier = Modifier.weight(1f).heightIn(min = 46.dp).testTag("edit_debt"),
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Icon(Icons.Filled.EditNote, null)
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.edit_debt))
                            }
                            GlassDangerButton(
                                onClick = { confirm = Confirm.DeleteDebt },
                                modifier = Modifier.weight(1f).heightIn(min = 46.dp).testTag("delete_debt"),
                            ) {
                                Icon(Icons.Filled.DeleteForever, null)
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.delete_debt))
                            }
                        }
                    }
                }
            }
        }
    }

    when (val c = confirm) {
        is Confirm.DeleteProduct -> ConfirmDialog(
            title = stringResource(R.string.delete_product_title),
            text = stringResource(R.string.delete_product_text, c.name.ifBlank { stringResource(R.string.product_original_amount) }),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = { run(success = { haptics.warning() }) { container.debts.deleteProduct(c.id) } },
            onDismiss = { confirm = null },
        )
        is Confirm.DeletePayment -> ConfirmDialog(
            title = stringResource(R.string.delete_payment_title),
            text = stringResource(R.string.delete_payment_text),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = { run(success = { haptics.warning() }) { container.debts.deletePayment(c.id) } },
            onDismiss = { confirm = null },
        )
        Confirm.DeleteDebt -> ConfirmDialog(
            title = stringResource(R.string.delete_debt_title),
            text = stringResource(R.string.delete_debt_text_products),
            confirmLabel = stringResource(R.string.delete_debt),
            onConfirm = { run(success = { haptics.warning() }) { container.debts.deleteDebt(debt.id) } },
            onDismiss = { confirm = null },
        )
        Confirm.Settle -> ConfirmDialog(
            title = stringResource(R.string.settle_full),
            text = stringResource(R.string.settle_confirm, MoneyFormatter.format(summary.remaining, debt.currency)),
            confirmLabel = stringResource(R.string.settle_full),
            destructive = false,
            onConfirm = {
                run(success = { haptics.success() }) {
                    container.debts.settle(debt.id, debt.walletId ?: d.settings.defaultWalletId, Dates.toEpochMillis(Dates.today()))
                }
            },
            onDismiss = { confirm = null },
        )
        null -> Unit
    }
}

@Composable
private fun PersonCard(debt: DebtEntity, d: FinanceData, status: DebtMath.Status) {
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    GlassCard(Modifier.fillMaxWidth(), padding = 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PersonAvatar(debt.personName, modifier = Modifier.sharedElement("debt-avatar-${debt.id}"))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(debt.personName, style = MaterialTheme.typography.titleLarge)
                Text(
                    stringResource(if (debt.direction == DebtDirection.OWED_TO_ME) R.string.owes_you else R.string.you_owe),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StatusChip(status)
        }
        Spacer(Modifier.height(14.dp))
        InfoLine(stringResource(R.string.debt_date), Labels.date(context, Dates.toLocalDate(debt.date)))
        debt.dueDate?.let {
            InfoLine(
                stringResource(R.string.due_date),
                Labels.date(context, Dates.toLocalDate(it)),
                if (status == DebtMath.Status.OVERDUE) Kasho.colors.expense else null,
            )
        }
        debt.walletId?.let { w -> d.walletById[w]?.let { InfoLine(stringResource(R.string.wallet), it.name) } }
        debt.note?.let { InfoLine(stringResource(R.string.note), it) }
        debt.phone?.let { phone ->
            Spacer(Modifier.height(10.dp))
            GlassSecondaryButton(
                onClick = {
                    haptics.tap()
                    runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))) }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Icon(Icons.Filled.Call, null)
                Spacer(Modifier.width(8.dp))
                Text(phone, style = MaterialTheme.typography.labelLarge.copy(textDirection = TextDirection.Ltr))
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String, color: Color? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = color ?: MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun PaymentRow(p: DebtPaymentEntity, debt: DebtEntity, d: FinanceData, onEdit: () -> Unit, onDelete: () -> Unit) {
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    GlassCard(Modifier.fillMaxWidth(), padding = 12.dp, corner = 20.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Text(MoneyFormatter.format(p.amountMinor, debt.currency), style = MaterialTheme.typography.titleSmall, color = Kasho.colors.income)
                val dual = com.kasho.app.ui.components.DualDisplay.from(d)
                dual.frozen(p.amountMinor, debt.currency, p.baseCurrency, p.baseRate, p.secondCurrency, p.secondRate)?.let { o ->
                    val r = dual.frozenRate(debt.currency, p.baseCurrency, p.baseRate, p.secondCurrency, p.secondRate)
                    Text(
                        dual.format(o) + (r?.let { "  ·  " + com.kasho.app.ui.components.DualDisplay.rateLabel(debt.currency, it.first, it.second) } ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    Labels.date(context, Dates.toLocalDate(p.date)) +
                        (p.walletId?.let { d.walletById[it]?.name }?.let { " · $it" } ?: "") +
                        (p.note?.let { " · $it" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            RoundAction(Icons.Filled.Edit, stringResource(R.string.edit_payment), MaterialTheme.colorScheme.primary, { haptics.tap(); onEdit() })
            Spacer(Modifier.width(6.dp))
            RoundAction(Icons.Filled.DeleteOutline, stringResource(R.string.delete_payment), Kasho.colors.expense, { haptics.warning(); onDelete() })
        }
    }
}

/** Inline payment form (new or edit). Larger than remaining is refused with a clear message. */
@Composable
private fun PaymentForm(
    debt: DebtEntity,
    d: FinanceData,
    remaining: Long,
    existing: DebtPaymentEntity?,
    onCancel: () -> Unit,
    onSave: (amount: Long, walletId: Long?, date: LocalDate, note: String?, setError: (String) -> Unit) -> Unit,
) {
    val haptics = LocalHaptics.current
    val context = LocalContext.current
    var amount by rememberSaveable(existing?.id) { mutableStateOf(existing?.let { Money.toPlainInput(it.amountMinor, debt.currency) } ?: "") }
    var date by remember(existing?.id) { mutableStateOf(existing?.let { Dates.toLocalDate(it.date) } ?: Dates.today()) }
    var note by rememberSaveable(existing?.id) { mutableStateOf(existing?.note ?: "") }
    var affectsWallet by rememberSaveable { mutableStateOf(true) }
    var walletId by rememberSaveable { mutableStateOf(debt.walletId ?: d.settings.defaultWalletId ?: d.activeWallets.firstOrNull()?.id) }
    var error by remember { mutableStateOf<String?>(null) }
    val owedToMe = debt.direction == DebtDirection.OWED_TO_ME

    GlassCard(Modifier.fillMaxWidth().testTag("payment_form"), corner = 22.dp) {
        Text(
            stringResource(if (existing == null) R.string.record_payment else R.string.edit_payment),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            stringResource(R.string.remaining_amount, MoneyFormatter.format(remaining, debt.currency)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        GlassField(
            amount, { amount = it; error = null }, stringResource(R.string.amount), Modifier.testTag("payment_amount"),
            keyboardType = KeyboardType.Decimal, ltr = true, suffix = debt.currency.name, isError = error != null,
        )
        Spacer(Modifier.height(8.dp))
        com.kasho.app.ui.screens.entry.ConversionPreview(
            amount, debt.currency, d,
            existing?.let { listOf(it.baseCurrency?.name, it.baseRate, it.secondCurrency?.name, it.secondRate) },
        )
        Spacer(Modifier.height(6.dp))
        SelectChip(stringResource(R.string.pay_full_remaining), false, { haptics.tap(); amount = Money.toPlainInput(remaining, debt.currency); error = null })
        Spacer(Modifier.height(10.dp))
        DateField(stringResource(R.string.date), date, { it?.let { v -> date = v } })
        if (existing == null) {
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(if (owedToMe) R.string.add_to_wallet else R.string.take_from_wallet),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                GlassSwitch(affectsWallet, { haptics.tap(); affectsWallet = it })
            }
            if (affectsWallet && d.activeWallets.size > 1) {
                WalletPicker(d.activeWallets, walletId, { haptics.tap(); walletId = it })
            }
        }
        Spacer(Modifier.height(10.dp))
        GlassField(note, { note = it }, stringResource(R.string.note_optional))
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp)) }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassTextButton(onClick = { haptics.tap(); onCancel() }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(stringResource(R.string.cancel)) }
            GlassButton(
                onClick = {
                    val minor = Money.parse(amount, debt.currency)
                    when {
                        minor == null || minor <= 0 -> { haptics.warning(); error = context.getString(R.string.err_amount) }
                        minor > remaining -> {
                            haptics.warning()
                            error = context.getString(R.string.err_payment_exceeds_with, MoneyFormatter.format(remaining, debt.currency))
                        }
                        else -> onSave(minor, if (affectsWallet) walletId else null, date, note) { error = it }
                    }
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("payment_save"),
                shape = RoundedCornerShape(16.dp),
            ) { Text(stringResource(R.string.save)) }
        }
    }
}

