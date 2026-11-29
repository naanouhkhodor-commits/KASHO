@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.kasho.app.ui.screens.debts

import com.kasho.app.ui.glass.GlassIconButton
import androidx.compose.foundation.layout.Box
import com.kasho.app.data.export.ShareFiles
import com.kasho.app.data.export.DebtPdf
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.PictureAsPdf
import com.kasho.app.ui.appearance.Tokens
import androidx.compose.material.icons.filled.PriceCheck
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Payments
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Chat
import com.kasho.app.domain.PaymentMethod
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

    var editingProduct by rememberSaveable { mutableStateOf<Long?>(null) }
    var payForm by rememberSaveable { mutableStateOf(openPayment) }
    // "Settle in full" opens the same payment form with the whole remaining amount filled in,
    // so the person still picks how it was paid (cash, Whish Money, OMT…).
    var payFull by rememberSaveable { mutableStateOf(false) }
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

    // ---- PDF statement: share (Drive, WhatsApp, e-mail…) or save to a chosen place ----
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    var pdfMenu by remember { mutableStateOf(false) }
    val pdfName = "KASHO-" + debt.personName.replace(Regex("[^\\p{L}\\p{N}]+"), "-").trim('-').ifEmpty { "debt" } + "-${Dates.today()}.pdf"
    val savePdf = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        if (uri != null) scope.launch {
            val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(uri)?.use { DebtPdf.write(context, debt, products, payments, rtl, it) } }.isSuccess
            }
            message = context.getString(if (ok) R.string.pdf_saved else R.string.err_backup_write)
            if (ok) haptics.success() else haptics.warning()
        }
    }
    fun sharePdf() = scope.launch {
        val file = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                ShareFiles.newFile(context, pdfName).also { f -> f.outputStream().use { DebtPdf.write(context, debt, products, payments, rtl, it) } }
            }.getOrNull()
        }
        if (file == null) message = context.getString(R.string.err_backup_write)
        else runCatching { ShareFiles.share(context, file, "application/pdf", context.getString(R.string.share_pdf)) }
    }

    KashoBackground {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            KashoTopBar(debt.personName, onBack = { nav.popBackStack() }, actions = {
                Box {
                    GlassIconButton(onClick = { haptics.tap(); pdfMenu = true }, modifier = Modifier.padding(end = 8.dp).testTag("debt_pdf")) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = stringResource(R.string.pdf_statement), modifier = Modifier.size(20.dp))
                    }
                    com.kasho.app.ui.glass.GlassMenu(pdfMenu, { pdfMenu = false }) {
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(stringResource(R.string.share_pdf)) },
                            leadingIcon = { Icon(Icons.Filled.Share, null) },
                            onClick = { pdfMenu = false; sharePdf() },
                            modifier = Modifier.testTag("pdf_share"),
                        )
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(stringResource(R.string.save_pdf)) },
                            leadingIcon = { Icon(Icons.Filled.SaveAlt, null) },
                            onClick = { pdfMenu = false; savePdf.launch(pdfName) },
                            modifier = Modifier.testTag("pdf_save"),
                        )
                    }
                }
            })
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // ---- Person ----
                item { PersonCard(debt, d, status, summary.remaining) }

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
                                    onClick = { haptics.tap(); editingPayment = null; payFull = false; payForm = true },
                                    modifier = Modifier.weight(1f).heightIn(min = 46.dp).testTag("record_payment"),
                                    shape = RoundedCornerShape(16.dp),
                                ) { Text(stringResource(R.string.record_payment), maxLines = 1) }
                                GlassSecondaryButton(
                                    onClick = { haptics.tap(); editingPayment = null; payFull = true; payForm = true },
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
                            debt = debt, d = d, remaining = summary.remaining, existing = null, prefillFull = payFull,
                            onCancel = { payForm = false },
                            onSave = { amount, walletId, date, note, method, setError ->
                                run(success = { if (amount == summary.remaining) haptics.success() else haptics.medium(); payForm = false }, onError = setError) {
                                    container.debts.addPayment(debt.id, amount, walletId, Dates.toEpochMillis(date), note, method)
                                }
                            },
                        )
                    }
                }

                // ---- Products: one box, one line per product, add line at the bottom ----
                item { SectionTitle(stringResource(R.string.products) + " (${products.size})") }
                item {
                    GlassCard(Modifier.fillMaxWidth().testTag("products_box"), padding = 12.dp) {
                        products.forEachIndexed { i, p ->
                            if (editingProduct == p.id) {
                                if (i > 0) Spacer(Modifier.height(6.dp))
                                ProductForm(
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
                                Spacer(Modifier.height(6.dp))
                            } else {
                                ProductRow(
                                    p.productName, p.quantityMilli, p.unitPriceMinor, p.totalPriceMinor, debt.currency,
                                    other = debtOther(p.totalPriceMinor), dual = dual,
                                    onEdit = { productError = null; editingProduct = p.id },
                                    onDelete = { confirm = Confirm.DeleteProduct(p.id, p.productName) },
                                    date = Dates.toLocalDate(if (p.date != 0L) p.date else debt.date),
                                    showDivider = i > 0,
                                )
                            }
                        }
                        if (editingProduct == null) {
                            Spacer(Modifier.height(8.dp))
                            ProductForm(
                                currency = debt.currency,
                                initial = null,
                                onSave = { draft ->
                                    run(success = { productError = null }, onError = { productError = it }) {
                                        container.debts.addProduct(debt.id, ProductInput(draft.name, draft.quantityMilli, draft.unitPriceMinor, Dates.toEpochMillis(draft.date)))
                                    }
                                },
                                onCancel = null,
                                externalError = productError,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.products_total), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Text(MoneyFormatter.format(summary.total, debt.currency), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                // ---- Payments ----
                item {
                    SectionTitle(stringResource(R.string.payment_history) + " (${payments.size})") {
                        if (!summary.isSettled) {
                            GlassTextButton(onClick = { haptics.tap(); editingPayment = null; payFull = false; payForm = true }) {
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
                                onSave = { amount, _, date, note, method, setError ->
                                    run(success = { haptics.medium(); editingPayment = null }, onError = setError) {
                                        container.debts.updatePayment(p.id, amount, Dates.toEpochMillis(date), note, method)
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
        null -> Unit
    }
}

@Composable
private fun PersonCard(debt: DebtEntity, d: FinanceData, status: DebtMath.Status, remaining: Long) {
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    GlassCard(Modifier.fillMaxWidth(), padding = 18.dp, tint = Tokens.section.debtCardTint) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PersonAvatar(debt.personName, modifier = Modifier.sharedElement("debt-avatar-${debt.id}"))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(debt.personName, style = MaterialTheme.typography.titleLarge, color = Tokens.section.debtTitle)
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
        debt.note?.let { InfoLine(stringResource(R.string.note), it) }
        debt.phone?.let { phone ->
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                GlassSecondaryButton(
                    onClick = {
                        haptics.tap()
                        runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))) }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 42.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Filled.Call, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(phone, style = MaterialTheme.typography.labelLarge.copy(textDirection = TextDirection.Ltr), maxLines = 1)
                }
                // WhatsApp: opens a chat with a ready-to-send reminder (the user presses send).
                val whatsappGreen = Color(0xFF1FA855)
                GlassSecondaryButton(
                    onClick = {
                        haptics.tap()
                        val msg = if (remaining > 0) {
                            context.getString(R.string.whatsapp_reminder, debt.personName, MoneyFormatter.format(remaining, debt.currency))
                        } else {
                            context.getString(R.string.whatsapp_settled, debt.personName)
                        }
                        ExternalApps.openWhatsApp(context, phone, msg)
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.heightIn(min = 42.dp).testTag("whatsapp_button"),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, null, tint = whatsappGreen, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.whatsapp), color = whatsappGreen, maxLines = 1)
                }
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
            val m = PaymentMethod.fromCode(p.method)
            com.kasho.app.ui.components.IconTile(m?.let { methodIcon(it) } ?: Icons.Filled.PriceCheck, m?.let { methodColor(it) } ?: Kasho.colors.income, size = 34.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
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
                        (PaymentMethod.fromCode(p.method)?.let { " · " + stringResource(methodLabel(it)) } ?: "") +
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

/** Icon and colour badge of each payment method (generic icons, not the companies' trademarks). */
fun methodIcon(m: PaymentMethod): androidx.compose.ui.graphics.vector.ImageVector = when (m) {
    PaymentMethod.CASH -> Icons.Filled.Payments
    PaymentMethod.WHISH -> Icons.Filled.PhoneAndroid
    PaymentMethod.OMT -> Icons.Filled.CurrencyExchange
    PaymentMethod.BANK -> Icons.Filled.AccountBalance
    PaymentMethod.OTHER -> Icons.Filled.MoreHoriz
}

fun methodColor(m: PaymentMethod): Color = when (m) {
    PaymentMethod.CASH -> Color(0xFF2E9E6B)
    PaymentMethod.WHISH -> Color(0xFFD6336C)
    PaymentMethod.OMT -> Color(0xFFE0A100)
    PaymentMethod.BANK -> Color(0xFF3F7BD9)
    PaymentMethod.OTHER -> Color(0xFF8A8F98)
}

/** Label of a payment method. */
fun methodLabel(m: PaymentMethod): Int = when (m) {
    PaymentMethod.CASH -> R.string.method_cash
    PaymentMethod.WHISH -> R.string.method_whish
    PaymentMethod.OMT -> R.string.method_omt
    PaymentMethod.BANK -> R.string.method_bank
    PaymentMethod.OTHER -> R.string.method_other
}

/**
 * Inline payment form (new or edit): amount (with a one-tap "Full amount"), how it was paid
 * (cash, Whish Money, OMT, bank transfer, other — with a button to open the payment app),
 * date and wallet. Larger than remaining is refused with a clear message.
 */
@Composable
private fun PaymentForm(
    debt: DebtEntity,
    d: FinanceData,
    remaining: Long,
    existing: DebtPaymentEntity?,
    onCancel: () -> Unit,
    onSave: (amount: Long, walletId: Long?, date: LocalDate, note: String?, method: String, setError: (String) -> Unit) -> Unit,
    prefillFull: Boolean = false,
) {
    val haptics = LocalHaptics.current
    val context = LocalContext.current
    var amount by rememberSaveable(existing?.id, prefillFull) {
        mutableStateOf(
            existing?.let { Money.toPlainInput(it.amountMinor, debt.currency) }
                ?: if (prefillFull) Money.toPlainInput(remaining, debt.currency) else "",
        )
    }
    var method by rememberSaveable(existing?.id) { mutableStateOf(existing?.method ?: PaymentMethod.CASH.code) }
    var date by remember(existing?.id) { mutableStateOf(existing?.let { Dates.toLocalDate(it.date) } ?: Dates.today()) }
    var note by rememberSaveable(existing?.id) { mutableStateOf(existing?.note ?: "") }
    var affectsWallet by rememberSaveable { mutableStateOf(true) }
    var walletId by rememberSaveable { mutableStateOf(debt.walletId ?: d.settings.defaultWalletId ?: d.activeWallets.firstOrNull()?.id) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    val owedToMe = debt.direction == DebtDirection.OWED_TO_ME
    val selected = PaymentMethod.fromCode(method) ?: PaymentMethod.CASH

    GlassCard(Modifier.fillMaxWidth().testTag("payment_form"), corner = 20.dp, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(if (existing == null) R.string.record_payment else R.string.edit_payment),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            Text(
                stringResource(R.string.remaining_amount, MoneyFormatter.format(remaining, debt.currency)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassField(
                amount, { amount = it; error = null }, stringResource(R.string.amount), Modifier.weight(1f).testTag("payment_amount"),
                keyboardType = KeyboardType.Decimal, ltr = true, suffix = debt.currency.name, isError = error != null,
            )
            SelectChip(
                stringResource(R.string.full_amount),
                Money.parse(amount, debt.currency) == remaining,
                { haptics.tap(); amount = Money.toPlainInput(remaining, debt.currency); error = null },
                modifier = Modifier.testTag("pay_full"),
            )
        }
        com.kasho.app.ui.screens.entry.ConversionPreview(
            amount, debt.currency, d,
            existing?.let { listOf(it.baseCurrency?.name, it.baseRate, it.secondCurrency?.name, it.secondRate) },
        )
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.payment_method), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            PaymentMethod.entries.forEach { m ->
                SelectChip(
                    stringResource(methodLabel(m)), m == selected,
                    { haptics.tap(); method = m.code; info = null },
                    modifier = Modifier.testTag("method_${m.code}"),
                    icon = methodIcon(m),
                    tint = methodColor(m),
                )
            }
        }
        if (selected.appKeyword != null) {
            Spacer(Modifier.height(8.dp))
            val name = stringResource(methodLabel(selected))
            GlassSecondaryButton(
                onClick = {
                    haptics.tap()
                    // Whish / OMT don't offer a link that opens their transfer screen with a number filled in,
                    // so the person's number is copied first: paste it in the transfer screen.
                    val number = debt.phone?.trim()?.takeIf { it.isNotEmpty() }
                    if (number != null) {
                        val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        cm.setPrimaryClip(android.content.ClipData.newPlainText(debt.personName, number))
                    }
                    info = if (ExternalApps.openPaymentApp(context, selected)) {
                        number?.let { context.getString(R.string.number_copied, it) }
                    } else {
                        context.getString(R.string.app_not_installed, name)
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp).testTag("open_payment_app"),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.open_app, name))
            }
            info?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp)) }
        }
        Spacer(Modifier.height(8.dp))
        DateField(stringResource(R.string.date), date, { it?.let { v -> date = v } })
        Spacer(Modifier.height(8.dp))
        GlassField(note, { note = it }, stringResource(R.string.note_optional))
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp)) }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassTextButton(onClick = { haptics.tap(); onCancel() }, modifier = Modifier.weight(1f).heightIn(min = 42.dp)) { Text(stringResource(R.string.cancel)) }
            GlassButton(
                onClick = {
                    val minor = Money.parse(amount, debt.currency)
                    when {
                        minor == null || minor <= 0 -> { haptics.warning(); error = context.getString(R.string.err_amount) }
                        minor > remaining -> {
                            haptics.warning()
                            error = context.getString(R.string.err_payment_exceeds_with, MoneyFormatter.format(remaining, debt.currency))
                        }
                        else -> onSave(minor, null, date, note, method) { error = it } // spending app: payments don't move a wallet
                    }
                },
                modifier = Modifier.weight(1f).heightIn(min = 42.dp).testTag("payment_save"),
                shape = RoundedCornerShape(14.dp),
            ) { Text(stringResource(R.string.save)) }
        }
    }
}
