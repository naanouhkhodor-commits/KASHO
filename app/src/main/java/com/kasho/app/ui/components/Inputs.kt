@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.kasho.app.ui.components

import com.kasho.app.ui.appearance.Tokens
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kasho.app.R
import com.kasho.app.core.money.CurrencyCode
import com.kasho.app.core.util.Dates
import com.kasho.app.data.db.entity.CategoryEntity
import com.kasho.app.data.db.entity.WalletEntity
import com.kasho.app.ui.theme.Kasho
import com.kasho.app.ui.glass.Glass
import com.kasho.app.ui.glass.GlassButton
import com.kasho.app.ui.glass.GlassCard
import com.kasho.app.ui.glass.GlassChip
import com.kasho.app.ui.glass.GlassDialog
import com.kasho.app.ui.glass.GlassLevel
import com.kasho.app.ui.glass.GlassPanelDialog
import com.kasho.app.ui.glass.GlassTextButton
import com.kasho.app.ui.glass.GlassTextField
import com.kasho.app.ui.glass.glassSurface
import androidx.compose.material3.DatePickerDefaults
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Large amount entry. Numbers are always laid out LTR so the decimal separator and
 * digits never jump around in Arabic.
 */
@Composable
fun AmountInput(
    value: String,
    onValueChange: (String) -> Unit,
    currency: CurrencyCode,
    onCurrencyClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.onSurface,
    label: String = stringResource(R.string.amount),
    isError: Boolean = false,
    errorText: String? = null,
) {
    GlassCard(modifier.fillMaxWidth(), padding = 16.dp) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.text.BasicTextField(
                value = value,
                onValueChange = { raw ->
                    val cleaned = com.kasho.app.core.money.Money.normalizeDigits(raw)
                        .replace('٫', '.')
                        .filter { it.isDigit() || it == '.' || it == ',' }
                    if (cleaned.length <= 18) onValueChange(cleaned)
                },
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 6.dp)
                    .testTag("amount_input")
                    .semantics { contentDescription = label },
                textStyle = MaterialTheme.typography.displaySmall.copy(
                    color = if (isError) MaterialTheme.colorScheme.error else accent,
                    textDirection = TextDirection.Ltr,
                    fontWeight = FontWeight.SemiBold,
                ),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
                decorationBox = { inner ->
                    if (value.isEmpty()) {
                        Text(
                            "0",
                            style = MaterialTheme.typography.displaySmall.copy(textDirection = TextDirection.Ltr),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        )
                    }
                    inner()
                },
            )
            CurrencyChip(currency, onCurrencyClick)
        }
        LbpThousandsHint(value, currency)
        if (isError && errorText != null) {
            Text(errorText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

/** For LBP typed in thousands: shows what the typed number really means, e.g. "= 100,000 LBP". */
@Composable
fun LbpThousandsHint(text: String, currency: CurrencyCode, modifier: Modifier = Modifier) {
    if (com.kasho.app.core.money.Money.inputFactor(currency) == 1L) return
    val minor = com.kasho.app.core.money.Money.parse(text, currency)
    Text(
        if (minor != null && minor > 0) stringResource(R.string.lbp_thousands_equals, com.kasho.app.core.money.MoneyFormatter.format(minor, currency))
        else stringResource(R.string.lbp_thousands_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.testTag("lbp_hint"),
    )
}

@Composable
fun CurrencyChip(currency: CurrencyCode, onClick: (() -> Unit)?) {
    val haptics = LocalHaptics.current
    Row(
        Modifier
            .glassSurface(RoundedCornerShape(50), GlassLevel.Inset, 0.dp, tint = MaterialTheme.colorScheme.primary)
            .then(if (onClick != null) Modifier.clickable { haptics.tap(); onClick() } else Modifier)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(currency.name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        if (onClick != null) {
            Icon(Icons.Filled.ExpandMore, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
fun CurrencyPickerDialog(
    selected: CurrencyCode,
    onSelect: (CurrencyCode) -> Unit,
    onDismiss: () -> Unit,
) {
    GlassDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.choose_currency)) },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(CurrencyCode.entries) { c ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(c); onDismiss() }
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(c.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.width(52.dp))
                        Text(stringResource(Labels.currencyName(c)), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        if (c == selected) Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        },
        confirmButton = { GlassTextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

/** Clickable field showing a date and opening the Material date picker. */
@Composable
fun DateField(
    label: String,
    date: LocalDate?,
    onDateChange: (LocalDate?) -> Unit,
    modifier: Modifier = Modifier,
    clearable: Boolean = false,
    placeholder: String = stringResource(R.string.not_set),
) {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    FieldSurface(modifier = modifier, onClick = { open = true }) {
        Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = Tokens.section.dateIcon)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                date?.let { Labels.relativeDayShort(context, it) } ?: placeholder,
                style = MaterialTheme.typography.bodyLarge,
                color = Tokens.section.dateText,
            )
        }
        if (clearable && date != null) {
            IconButton(onClick = { onDateChange(null) }) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.clear))
            }
        }
    }
    if (open) {
        GlassDatePickerDialog(date ?: Dates.today(), onPick = { onDateChange(it); open = false }, onDismiss = { open = false })
    }
}

/** Glass date picker dialog shared by every date field. */
@Composable
fun GlassDatePickerDialog(date: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    // The Material date picker works in UTC midnight millis; convert explicitly.
    val state = rememberDatePickerState(
        initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    GlassPanelDialog(onDismissRequest = onDismiss, maxWidth = 420.dp, outerPadding = 8.dp, innerPadding = 6.dp) {
        DatePicker(
            state = state,
            showModeToggle = false,
            colors = DatePickerDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.heightIn(max = 520.dp),
        )
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            GlassTextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            GlassButton(onClick = {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) } ?: onDismiss()
            }) { Text(stringResource(R.string.ok)) }
        }
    }
}

@Composable
fun FieldSurface(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    val haptics = LocalHaptics.current
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .glassSurface(RoundedCornerShape(20.dp), GlassLevel.Inset, 0.dp, rim = if (Glass.colors.isDark) Glass.colors.rimTop else Glass.colors.rimBottom)
            .then(if (onClick != null) Modifier.clickable { haptics.tap(); onClick() } else Modifier)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
fun KashoTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    isError: Boolean = false,
    supporting: String? = null,
    ltr: Boolean = false,
) {
    GlassTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        isError = isError,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = if (singleLine) ImeAction.Next else ImeAction.Default),
        supportingText = supporting?.let { { Text(it) } },
        textStyle = if (ltr) MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr) else MaterialTheme.typography.bodyLarge,
    )
}

/** Selectable glass chip with optional icon. */
@Composable
fun SelectChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    tint: Color = MaterialTheme.colorScheme.primary,
) = GlassChip(label, selected, onClick, modifier, icon, tint)

@Composable
fun CategoryPicker(
    categories: List<CategoryEntity>,
    selectedId: Long?,
    onSelect: (Long) -> Unit,
    onAddNew: (() -> Unit)?,
) {
    val context = LocalContext.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        categories.forEach { c ->
            SelectChip(
                label = Labels.categoryName(context, c),
                selected = c.id == selectedId,
                onClick = { onSelect(c.id) },
                icon = KashoIcons.category(c.iconKey),
                tint = Color(c.colorArgb),
            )
        }
        if (onAddNew != null) {
            SelectChip(
                label = stringResource(R.string.new_category),
                selected = false,
                onClick = onAddNew,
                icon = Icons.Filled.Add,
            )
        }
    }
}

@Composable
fun WalletPicker(
    wallets: List<WalletEntity>,
    selectedId: Long?,
    onSelect: (Long) -> Unit,
    balances: Map<Long, Long> = emptyMap(),
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        wallets.forEach { w ->
            SelectChip(
                label = "${w.name} · ${w.currency.name}",
                selected = w.id == selectedId,
                onClick = { onSelect(w.id) },
                icon = KashoIcons.wallet(w.iconKey),
            )
        }
    }
}

/** Simple dialog to type a positive amount (used by budgets, goals, rates, payments). */
@Composable
fun AmountDialog(
    title: String,
    currency: CurrencyCode,
    initial: String = "",
    message: String? = null,
    confirmLabel: String = stringResource(R.string.save),
    validate: (Long) -> String? = { null },
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }
    val invalid = stringResource(R.string.err_amount)
    GlassDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                if (message != null) {
                    Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.size(12.dp))
                }
                GlassTextField(
                    value = text,
                    onValueChange = { text = it; error = null },
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } } ?: if (com.kasho.app.core.money.Money.inputFactor(currency) != 1L) ({ LbpThousandsHint(text, currency) }) else null,
                    suffix = { Text(currency.name) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = MaterialTheme.typography.titleLarge.copy(textDirection = TextDirection.Ltr, textAlign = TextAlign.Start, fontSize = 22.sp),
                )
            }
        },
        confirmButton = {
            GlassButton(onClick = {
                val minor = com.kasho.app.core.money.Money.parse(text, currency)
                if (minor == null || minor <= 0) {
                    error = invalid
                } else {
                    error = validate(minor)
                    if (error == null) {
                        onConfirm(minor)
                        onDismiss()
                    }
                }
            }) { Text(confirmLabel) }
        },
        dismissButton = { GlassTextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun AccentLabel(text: String, color: Color = Kasho.colors.neutral) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = color)
}
