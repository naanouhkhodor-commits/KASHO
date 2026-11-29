package com.kasho.app.ui.screens.debts

import androidx.compose.ui.platform.LocalContext
import com.kasho.app.ui.components.Labels
import com.kasho.app.ui.components.DateField
import com.kasho.app.core.util.Dates
import java.time.LocalDate
import com.kasho.app.ui.glass.*

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kasho.app.R
import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.core.money.Money
import com.kasho.app.core.money.MoneyFormatter
import com.kasho.app.data.db.entity.DebtProductEntity
import com.kasho.app.domain.DebtMath
import com.kasho.app.ui.components.KashoBackground
import com.kasho.app.ui.components.LocalHaptics
import com.kasho.app.ui.components.DualDisplay
import com.kasho.app.ui.components.OtherAmount
import com.kasho.app.ui.theme.Kasho
import com.kasho.app.ui.theme.Palette

private const val LRI = "\u2066"
private const val PDI = "⁩"

@Composable
fun SectionTitle(title: String, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

/** Status pill: open / partially paid / settled / overdue. */
@Composable
fun StatusChip(status: DebtMath.Status) {
    val (label, color) = when (status) {
        DebtMath.Status.OPEN -> R.string.status_open to MaterialTheme.colorScheme.primary
        DebtMath.Status.PARTIAL -> R.string.status_partial to Kasho.colors.warning
        DebtMath.Status.SETTLED -> R.string.status_settled to Kasho.colors.income
        DebtMath.Status.OVERDUE -> R.string.status_overdue to Kasho.colors.expense
    }
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 3.dp),
    ) {
        Text(stringResource(label), style = MaterialTheme.typography.labelMedium, color = color)
    }
}

/** Three aligned figures: total / paid / remaining. */
@Composable
fun DebtFigures(
    summary: DebtMath.Summary,
    currency: CurrencyCode,
    large: Boolean = false,
    hidden: Boolean = false,
    dual: DualDisplay? = null,
    other: ((Long) -> OtherAmount?)? = null,
) {
    val style = if (large) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleSmall
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Figure(Modifier.weight(1f), stringResource(R.string.debt_total), summary.total, currency, MaterialTheme.colorScheme.onSurface, style, hidden, dual, other)
        Figure(Modifier.weight(1f), stringResource(R.string.debt_paid), summary.paid, currency, Kasho.colors.income, style, hidden, dual, other)
        Figure(
            Modifier.weight(1f), stringResource(R.string.remaining), summary.remaining, currency,
            if (summary.remaining == 0L) Kasho.colors.income else MaterialTheme.colorScheme.primary, style, hidden, dual, other,
        )
    }
}

@Composable
private fun Figure(
    modifier: Modifier,
    label: String,
    minor: Long,
    currency: CurrencyCode,
    color: Color,
    style: androidx.compose.ui.text.TextStyle,
    hidden: Boolean,
    dual: DualDisplay?,
    other: ((Long) -> OtherAmount?)?,
) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Text(
            if (hidden) "••••" else MoneyFormatter.format(minor, currency),
            style = style, color = color, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        val o = if (hidden || dual == null) null else other?.invoke(minor)
        if (o != null) {
            Text(dual!!.formatPlain(o.minor, o.currency), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Product label: blank names come from the v1 migration and mean "original amount". */
@Composable
fun productName(name: String): String = name.ifBlank { stringResource(R.string.product_original_amount) }

fun quantityTimesPrice(quantityMilli: Long, unitPriceMinor: Long, currency: CurrencyCode): String =
    LRI + DebtMath.formatQuantity(quantityMilli) + " × " + MoneyFormatter.format(unitPriceMinor, currency) + PDI

/** Small tinted round glass action (product / payment edit and delete). */
@Composable
fun RoundAction(icon: ImageVector, description: String, tint: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    GlassIconButton(onClick = onClick, modifier = modifier, size = 34.dp, tint = tint, haptic = null) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(17.dp))
    }
}

/**
 * One product line inside the debt's single products box: name, date, quantity × price,
 * line total, and compact edit / delete buttons. Lines are separated by a thin divider
 * ([showDivider]) instead of each having its own box.
 */
@Composable
fun ProductRow(
    name: String,
    quantityMilli: Long,
    unitPriceMinor: Long,
    totalMinor: Long,
    currency: CurrencyCode,
    onEdit: (() -> Unit)?,
    onDelete: (() -> Unit)?,
    modifier: Modifier = Modifier,
    other: OtherAmount? = null,
    dual: DualDisplay? = null,
    date: LocalDate? = null,
    showDivider: Boolean = false,
) {
    val haptics = LocalHaptics.current
    val context = LocalContext.current
    if (showDivider) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .height(1.dp)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
        )
    }
    Row(
        modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 0.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(productName(name), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(date?.let { Labels.date(context, it) }, quantityTimesPrice(quantityMilli, unitPriceMinor, currency)).joinToString("  ·  "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("product_meta"),
            )
        }
        Column(Modifier.padding(horizontal = 6.dp), horizontalAlignment = Alignment.End) {
            Text(MoneyFormatter.format(totalMinor, currency), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            if (other != null && dual != null) {
                Text(dual.formatPlain(other.minor, other.currency), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
        if (onEdit != null) {
            RoundAction(Icons.Filled.Edit, stringResource(R.string.edit_product), MaterialTheme.colorScheme.primary, { haptics.tap(); onEdit() })
            Spacer(Modifier.width(4.dp))
        }
        if (onDelete != null) {
            RoundAction(Icons.Filled.DeleteOutline, stringResource(R.string.delete_product), Kasho.colors.expense, { haptics.warning(); onDelete() })
        }
    }
}

/** Values typed in the product form, already validated. [date] is the day the product was taken. */
data class ProductDraft(val name: String, val quantityMilli: Long, val unitPriceMinor: Long, val date: LocalDate = Dates.today())

/**
 * Inline glass form to add or edit a product (no pop-up windows: one-handed friendly).
 * Shows the line total live: quantity × unit price.
 */
@Composable
fun ProductForm(
    currency: CurrencyCode,
    initial: ProductDraft?,
    onSave: (ProductDraft) -> Unit,
    onCancel: () -> Unit,
    externalError: String? = null,
    dual: DualDisplay? = null,
    other: ((Long) -> OtherAmount?)? = null,
    /** Date proposed for a new product (today by default). */
    defaultDate: LocalDate = Dates.today(),
) {
    val haptics = LocalHaptics.current
    var name by rememberSaveable(initial) { mutableStateOf(initial?.name ?: "") }
    var dateDay by rememberSaveable(initial) { mutableStateOf((initial?.date ?: defaultDate).toEpochDay()) }
    var qty by rememberSaveable(initial) { mutableStateOf(initial?.let { DebtMath.formatQuantity(it.quantityMilli) } ?: "1") }
    var price by rememberSaveable(initial) { mutableStateOf(initial?.let { Money.toPlainInput(it.unitPriceMinor, currency) } ?: "") }
    var error by rememberSaveable(initial) { mutableStateOf<Int?>(null) }
    val qtyMilli = DebtMath.parseQuantity(qty)
    val priceMinor = Money.parse(price, currency)
    val lineTotal = if (qtyMilli != null && priceMinor != null) runCatching { DebtMath.lineTotal(qtyMilli, priceMinor, currency) }.getOrNull() else null

    GlassCard(Modifier.fillMaxWidth().testTag("product_form"), padding = 12.dp, corner = 20.dp) {
        Text(
            stringResource(if (initial == null) R.string.add_product else R.string.edit_product),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(10.dp))
        GlassField(name, { name = it; error = null }, stringResource(R.string.product_name), Modifier.testTag("product_name"), isError = error == R.string.err_product_name)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassField(
                qty, { qty = it; error = null }, stringResource(R.string.quantity), Modifier.weight(0.8f).testTag("product_qty"),
                keyboardType = KeyboardType.Decimal, ltr = true, isError = error == R.string.err_quantity,
            )
            GlassField(
                price, { price = it; error = null }, stringResource(R.string.unit_price), Modifier.weight(1.2f).testTag("product_price"),
                keyboardType = KeyboardType.Decimal, ltr = true, suffix = currency.name, isError = error == R.string.err_amount,
            )
        }
        Spacer(Modifier.height(8.dp))
        DateField(stringResource(R.string.product_date), LocalDate.ofEpochDay(dateDay), { it?.let { d -> dateDay = d.toEpochDay() } }, Modifier.testTag("product_date"))
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.product_total), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(lineTotal?.let { MoneyFormatter.format(it, currency) } ?: "—", style = MaterialTheme.typography.titleMedium)
                val o = lineTotal?.let { other?.invoke(it) }
                if (o != null && dual != null) {
                    Text(dual.format(o), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        val shownError = error?.let { stringResource(it) } ?: externalError
        if (shownError != null) {
            Text(shownError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassTextButton(onClick = { haptics.tap(); onCancel() }, modifier = Modifier.weight(1f).heightIn(min = 42.dp)) {
                Text(stringResource(R.string.cancel))
            }
            GlassButton(
                onClick = {
                    error = when {
                        name.isBlank() -> R.string.err_product_name
                        qtyMilli == null -> R.string.err_quantity
                        priceMinor == null || priceMinor <= 0 || lineTotal == null || lineTotal <= 0 -> R.string.err_amount
                        else -> null
                    }
                    if (error != null) {
                        haptics.warning()
                    } else {
                        haptics.medium()
                        onSave(ProductDraft(name.trim(), qtyMilli!!, priceMinor!!, LocalDate.ofEpochDay(dateDay)))
                    }
                },
                modifier = Modifier.weight(1f).heightIn(min = 42.dp).testTag("product_save"),
                shape = RoundedCornerShape(14.dp),
            ) { Text(stringResource(if (initial == null) R.string.add else R.string.save)) }
        }
    }
}

@Composable
fun GlassField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    ltr: Boolean = false,
    suffix: String? = null,
    isError: Boolean = false,
    singleLine: Boolean = true,
    supporting: String? = null,
) {
    GlassTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1) },
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        isError = isError,
        suffix = suffix?.let { { Text(it) } },
        supportingText = supporting?.let { { Text(it) } },
        shape = RoundedCornerShape(16.dp),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = if (singleLine) ImeAction.Next else ImeAction.Default),
        textStyle = if (ltr) MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr) else MaterialTheme.typography.bodyLarge,
    )
}

/** Animated container used to slide inline forms in and out. */
@Composable
fun Reveal(visible: Boolean, content: @Composable () -> Unit) {
    val motion = com.kasho.app.ui.motion.Motion.prefs
    AnimatedVisibility(
        visible,
        enter = fadeIn(com.kasho.app.ui.motion.Motion.tween(motion, 200)) + expandVertically(com.kasho.app.ui.motion.Motion.tween(motion, 220)),
        exit = fadeOut(com.kasho.app.ui.motion.Motion.tween(motion, 150)) + shrinkVertically(com.kasho.app.ui.motion.Motion.tween(motion, 180)),
    ) { content() }
}

/** Initial-letter avatar for the person. */
@Composable
fun PersonAvatar(name: String, size: Dp = 52.dp, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(Kasho.colors.heroStart, Kasho.colors.heroEnd)))
            .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(name.trim().take(1).uppercase(), style = MaterialTheme.typography.titleLarge, color = Color.White)
    }
}
