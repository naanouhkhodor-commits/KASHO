package com.kasho.app.ui.screens.debts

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
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.kasho.app.ui.theme.Kasho
import com.kasho.app.ui.theme.Palette

private const val LRI = "⁦"
private const val PDI = "⁩"

/**
 * Debt-section backdrop: the app background plus soft, blurred burgundy and titanium light
 * pools. The translucent cards on top of it read as liquid glass while text stays crisp
 * (only the backdrop is blurred, never the content).
 */
@Composable
fun DebtBackdrop(content: @Composable BoxScope.() -> Unit) {
    val dark = Kasho.colors.isDark
    KashoBackground {
        Box(
            Modifier
                .fillMaxSize()
                .then(if (Build.VERSION.SDK_INT >= 31) Modifier.blur(70.dp) else Modifier),
        ) {
            Box(
                Modifier.size(260.dp).offset(x = (-70).dp, y = 140.dp).background(
                    Palette.Burgundy700.copy(alpha = if (dark) 0.35f else 0.16f), CircleShape,
                ),
            )
            Box(
                Modifier.size(300.dp).align(Alignment.CenterEnd).offset(x = 110.dp, y = 60.dp).background(
                    (if (dark) Palette.Titanium500 else Palette.Titanium300).copy(alpha = if (dark) 0.22f else 0.55f), CircleShape,
                ),
            )
            Box(
                Modifier.size(220.dp).align(Alignment.BottomStart).offset(x = 40.dp, y = 40.dp).background(
                    Palette.Burgundy400.copy(alpha = if (dark) 0.18f else 0.10f), CircleShape,
                ),
            )
        }
        content()
    }
}

/** Liquid-glass card: translucent fill, top light sheen and a hairline specular border. */
@Composable
fun LiquidCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: Dp = 16.dp,
    corner: Dp = 26.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Kasho.colors
    val shape = RoundedCornerShape(corner)
    val sheen = Color.White.copy(alpha = if (c.isDark) 0.07f else 0.45f)
    Column(
        modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(c.glassTop, c.glassBottom)), shape)
            .drawBehind {
                drawRect(Brush.verticalGradient(listOf(sheen, Color.Transparent), endY = size.height * 0.45f))
            }
            .border(1.dp, Brush.verticalGradient(listOf(c.glassBorderTop, c.glassBorderBottom)), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(padding),
        content = content,
    )
}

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
fun DebtFigures(summary: DebtMath.Summary, currency: CurrencyCode, large: Boolean = false, hidden: Boolean = false) {
    val style = if (large) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleSmall
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Figure(Modifier.weight(1f), stringResource(R.string.debt_total), summary.total, currency, MaterialTheme.colorScheme.onSurface, style, hidden)
        Figure(Modifier.weight(1f), stringResource(R.string.debt_paid), summary.paid, currency, Kasho.colors.income, style, hidden)
        Figure(
            Modifier.weight(1f), stringResource(R.string.remaining), summary.remaining, currency,
            if (summary.remaining == 0L) Kasho.colors.income else MaterialTheme.colorScheme.primary, style, hidden,
        )
    }
}

@Composable
private fun Figure(modifier: Modifier, label: String, minor: Long, currency: CurrencyCode, color: Color, style: androidx.compose.ui.text.TextStyle, hidden: Boolean) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Text(
            if (hidden) "••••" else MoneyFormatter.format(minor, currency),
            style = style, color = color, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Product label: blank names come from the v1 migration and mean "original amount". */
@Composable
fun productName(name: String): String = name.ifBlank { stringResource(R.string.product_original_amount) }

fun quantityTimesPrice(quantityMilli: Long, unitPriceMinor: Long, currency: CurrencyCode): String =
    LRI + DebtMath.formatQuantity(quantityMilli) + " × " + MoneyFormatter.format(unitPriceMinor, currency) + PDI

/** Small tinted round action button (separate visual language from debt-level actions). */
@Composable
fun RoundAction(icon: ImageVector, description: String, tint: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(
        onClick = onClick,
        modifier = modifier.size(40.dp),
        colors = IconButtonDefaults.iconButtonColors(containerColor = tint.copy(alpha = 0.12f), contentColor = tint),
    ) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(20.dp))
    }
}

/** One product line with its own edit and delete buttons. */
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
) {
    val haptics = LocalHaptics.current
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.04f))
            .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(productName(name), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                quantityTimesPrice(quantityMilli, unitPriceMinor, currency),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(MoneyFormatter.format(totalMinor, currency), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 8.dp))
        if (onEdit != null) {
            RoundAction(Icons.Filled.Edit, stringResource(R.string.edit_product), MaterialTheme.colorScheme.primary, { haptics.tap(); onEdit() })
            Spacer(Modifier.width(6.dp))
        }
        if (onDelete != null) {
            RoundAction(Icons.Filled.DeleteOutline, stringResource(R.string.delete_product), Kasho.colors.expense, { haptics.warning(); onDelete() })
        }
    }
}

/** Values typed in the product form, already validated. */
data class ProductDraft(val name: String, val quantityMilli: Long, val unitPriceMinor: Long)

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
) {
    val haptics = LocalHaptics.current
    var name by rememberSaveable(initial) { mutableStateOf(initial?.name ?: "") }
    var qty by rememberSaveable(initial) { mutableStateOf(initial?.let { DebtMath.formatQuantity(it.quantityMilli) } ?: "1") }
    var price by rememberSaveable(initial) { mutableStateOf(initial?.let { Money.toPlainInput(it.unitPriceMinor, currency) } ?: "") }
    var error by rememberSaveable(initial) { mutableStateOf<Int?>(null) }
    val qtyMilli = DebtMath.parseQuantity(qty)
    val priceMinor = Money.parse(price, currency)
    val lineTotal = if (qtyMilli != null && priceMinor != null) runCatching { DebtMath.lineTotal(qtyMilli, priceMinor, currency) }.getOrNull() else null

    LiquidCard(Modifier.fillMaxWidth().testTag("product_form"), padding = 14.dp, corner = 22.dp) {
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
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.product_total), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text(lineTotal?.let { MoneyFormatter.format(it, currency) } ?: "—", style = MaterialTheme.typography.titleMedium)
        }
        val shownError = error?.let { stringResource(it) } ?: externalError
        if (shownError != null) {
            Text(shownError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TextButton(onClick = { haptics.tap(); onCancel() }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                Text(stringResource(R.string.cancel))
            }
            Button(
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
                        onSave(ProductDraft(name.trim(), qtyMilli!!, priceMinor!!))
                    }
                },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("product_save"),
                shape = RoundedCornerShape(16.dp),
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
    OutlinedTextField(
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
    AnimatedVisibility(visible, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) { content() }
}

/** Initial-letter avatar for the person. */
@Composable
fun PersonAvatar(name: String, size: Dp = 52.dp) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(Kasho.colors.heroStart, Kasho.colors.heroEnd)))
            .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(name.trim().take(1).uppercase(), style = MaterialTheme.typography.titleLarge, color = Color.White)
    }
}
