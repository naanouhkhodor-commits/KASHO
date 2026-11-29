package com.kasho.app.ui.glass

import com.kasho.app.ui.appearance.Tokens
import com.kasho.app.ui.motion.Motion
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import com.kasho.app.ui.components.HapticEvent
import com.kasho.app.ui.components.LocalHaptics
import com.kasho.app.ui.theme.Kasho

// ---------------------------------------------------------------------------------------------
// Interaction
// ---------------------------------------------------------------------------------------------

@Composable
private fun rememberPressScale(interaction: MutableInteractionSource, pressedScale: Float = 0.97f): Float {
    val pressed by interaction.collectIsPressedAsState()
    val s by animateFloatAsState(
        if (pressed) pressedScale else 1f,
        Motion.spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    return s
}

// ---------------------------------------------------------------------------------------------
// GlassCard
// ---------------------------------------------------------------------------------------------

/** Multi-layer glass card. Clickable cards sink on press and give a light haptic tick. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: Shape? = null,
    corner: Dp? = null,
    padding: Dp = 15.dp,
    level: GlassLevel = GlassLevel.Surface,
    elevation: Dp = Glass.elevation.low,
    /** Optional colour tint of the glass (e.g. the user's debt-card colour). */
    tint: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val s = shape ?: corner?.let { RoundedCornerShape(it) } ?: Glass.shapes.large
    val ui = Tokens.ui
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale = if (onClick != null) rememberPressScale(interaction, 0.985f) else 1f
    Column(
        modifier
            .then(if (onClick != null) Modifier.graphicsLayer { scaleX = scale; scaleY = scale } else Modifier)
            .glassSurface(s, level, elevation, pressed = onClick != null && pressed, tint = tint)
            .then(
                if (onClick != null) {
                    Modifier.clickable(interaction, indication = null) { haptics.tap(); onClick() }
                } else {
                    Modifier
                },
            )
            .padding(padding * ui.card * ui.spacing),
        content = content,
    )
}

/** Hero glass (balance card): deep titanium-to-burgundy body with a strong specular highlight. */
@Composable
fun HeroCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val k = Kasho.colors
    val g = Glass.colors
    val shape = Glass.shapes.extraLarge
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val scale = if (onClick != null) rememberPressScale(interaction, 0.985f) else 1f
    Column(
        modifier
            .then(if (onClick != null) Modifier.graphicsLayer { scaleX = scale; scaleY = scale } else Modifier)
            .glassShadow(shape, if (Glass.effects.shadows) Glass.elevation.high else 0.dp, g.shadow)
            .clip(shape)
            .background(Brush.linearGradient(listOf(k.heroStart, k.heroEnd)), shape)
            .background(
                Brush.radialGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent), radius = 700f),
                shape,
            )
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Transparent, Color.Black.copy(alpha = 0.18f))), shape)
            .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.38f), Color.White.copy(alpha = 0.04f), Color.White.copy(alpha = 0.16f))), shape)
            .then(if (onClick != null) Modifier.clickable(interaction, indication = null) { haptics.tap(); onClick() } else Modifier)
            .padding(18.dp),
        content = content,
    )
}

// ---------------------------------------------------------------------------------------------
// Buttons
// ---------------------------------------------------------------------------------------------

enum class GlassButtonVariant { Primary, Secondary, Danger, Text }

@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    variant: GlassButtonVariant = GlassButtonVariant.Primary,
    shape: Shape? = null,
    haptic: HapticEvent? = HapticEvent.TAP,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val haptics = LocalHaptics.current
    val c = Glass.colors
    val s = shape ?: Glass.shapes.medium
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale = rememberPressScale(interaction)
    val contentColor = when (variant) {
        GlassButtonVariant.Primary -> c.onAccent
        GlassButtonVariant.Secondary -> MaterialTheme.colorScheme.primary
        GlassButtonVariant.Danger -> c.dangerTint
        GlassButtonVariant.Text -> MaterialTheme.colorScheme.primary
    }
    val surface = when (variant) {
        GlassButtonVariant.Primary -> Modifier.glassSurface(s, GlassLevel.Accent, Glass.elevation.low, pressed)
        GlassButtonVariant.Secondary -> Modifier.glassSurface(s, GlassLevel.Surface, 2.dp, pressed)
        GlassButtonVariant.Danger -> Modifier.glassSurface(s, GlassLevel.Surface, 2.dp, pressed, tint = c.dangerTint)
        GlassButtonVariant.Text -> Modifier.clip(s)
    }
    Row(
        modifier
            .heightIn(min = (if (variant == GlassButtonVariant.Text) 40.dp else 46.dp) * Tokens.ui.button)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .alpha(if (enabled) 1f else 0.45f)
            .then(surface)
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button) {
                haptic?.let { haptics.perform(it) }
                onClick()
            }
            .padding(contentPadding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            androidx.compose.material3.ProvideTextStyle(MaterialTheme.typography.labelLarge.copy(color = contentColor)) {
                content()
            }
        }
    }
}

@Composable
fun GlassSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit,
) = GlassButton(onClick, modifier, enabled, GlassButtonVariant.Secondary, shape, contentPadding = contentPadding, content = content)

@Composable
fun GlassTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit,
) = GlassButton(onClick, modifier, enabled, GlassButtonVariant.Text, contentPadding = contentPadding, content = content)

@Composable
fun GlassDangerButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) = GlassButton(onClick, modifier, enabled, GlassButtonVariant.Danger, haptic = HapticEvent.WARNING, content = content)

/** Round glass icon button (top bars, product/payment actions). */
@Composable
fun GlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 40.dp,
    tint: Color? = null,
    haptic: HapticEvent? = HapticEvent.TAP,
    level: GlassLevel = GlassLevel.Surface,
    content: @Composable () -> Unit,
) {
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale = rememberPressScale(interaction, 0.92f)
    Box(
        modifier
            .size(size * Tokens.ui.button)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .alpha(if (enabled) 1f else 0.4f)
            .glassSurface(CircleShape, level, 2.dp, pressed, tint = if (level == GlassLevel.Accent) null else tint)
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button) {
                haptic?.let { haptics.perform(it) }
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides (tint ?: Tokens.section.icon)) { content() }
    }
}

// ---------------------------------------------------------------------------------------------
// Chip, Tab, Switch
// ---------------------------------------------------------------------------------------------

@Composable
fun GlassChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tint: Color = MaterialTheme.colorScheme.primary,
) {
    val haptics = LocalHaptics.current
    val shape = Glass.shapes.pill
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale = rememberPressScale(interaction, 0.95f)
    val textColor by animateColorAsState(if (selected) tint else MaterialTheme.colorScheme.onSurface, Motion.tween(180), label = "chip")
    Row(
        modifier
            .heightIn(min = 36.dp * Tokens.ui.button)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .glassSurface(
                shape, GlassLevel.Surface, if (selected) 4.dp else 0.dp, pressed,
                tint = if (selected) tint else null,
                rim = if (selected) tint.copy(alpha = 0.6f) else null,
            )
            .clickable(interaction, indication = null, role = Role.Button) { haptics.tap(); onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, style = MaterialTheme.typography.labelLarge, color = textColor, maxLines = 1)
    }
}

/** Segmented glass tabs with a sliding accent-glass indicator (mirrors correctly in RTL). */
@Composable
fun GlassTab(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHaptics.current
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .glassSurface(Glass.shapes.pill, GlassLevel.Surface, Glass.elevation.low)
            .padding(4.dp),
    ) {
        val itemWidth = maxWidth / options.size.coerceAtLeast(1)
        val offset by animateDpAsState(itemWidth * selected, Motion.spring(dampingRatio = 0.82f, stiffness = 500f), label = "tab")
        Box(
            Modifier
                .offset { IntOffset(offset.roundToPx(), 0) } // read in layout: no recomposition per frame
                .width(itemWidth)
                .height(38.dp)
                .glassSurface(Glass.shapes.pill, GlassLevel.Accent, 4.dp),
        )
        Row(Modifier.fillMaxWidth()) {
            options.forEachIndexed { i, label ->
                val isSel = i == selected
                val color by animateColorAsState(
                    if (isSel) Glass.colors.onAccent else MaterialTheme.colorScheme.onSurfaceVariant, Motion.tween(200), label = "tabText",
                )
                Box(
                    Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(Glass.shapes.pill)
                        .clickable(role = Role.Tab) { if (!isSel) { haptics.tap(); onSelect(i) } },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, style = MaterialTheme.typography.labelLarge, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Glass toggle: frosted track that fills with accent glass, bright thumb with depth. */
@Composable
fun GlassSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val haptics = LocalHaptics.current
    val c = Glass.colors
    val thumbOffset by animateDpAsState(if (checked) 20.dp else 0.dp, Motion.spring(dampingRatio = 0.7f, stiffness = 600f), label = "thumb")
    Box(
        modifier
            .size(width = 48.dp, height = 28.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .toggleable(checked, enabled = enabled && onCheckedChange != null, role = Role.Switch) {
                haptics.tap(); onCheckedChange?.invoke(it)
            }
            .glassSurface(
                Glass.shapes.pill,
                if (checked) GlassLevel.Accent else GlassLevel.Surface,
                0.dp,
                tint = if (checked) null else MaterialTheme.colorScheme.onSurface,
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .padding(3.dp)
                .offset { IntOffset(thumbOffset.roundToPx(), 0) }
                .size(22.dp)
                .glassShadow(CircleShape, if (Glass.effects.shadows) 4.dp else 0.dp, c.shadow)
                .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFE6E7EA))), CircleShape),
        )
    }
}

private fun Modifier.matchParentSizeCompat(): Modifier = this.fillMaxWidth().fillMaxHeight()

// ---------------------------------------------------------------------------------------------
// Text field
// ---------------------------------------------------------------------------------------------

@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    prefix: (@Composable () -> Unit)? = null,
    suffix: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    singleLine: Boolean = false,
    minLines: Int = 1,
    shape: Shape? = null,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
) {
    val c = Glass.colors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        label = label,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        prefix = prefix,
        suffix = suffix,
        supportingText = supportingText,
        isError = isError,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        singleLine = singleLine,
        minLines = minLines,
        shape = shape ?: Glass.shapes.medium,
        textStyle = textStyle,
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = c.insetFill, // fields sit inside glass cards: a calm well, not a second milky layer
            focusedContainerColor = c.fillStrongTop,
            errorContainerColor = c.insetFill,
            disabledContainerColor = c.fillBottom,
            unfocusedBorderColor = if (c.isDark) c.rimTop else c.rimBottom,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
        ),
    )
}

// ---------------------------------------------------------------------------------------------
// Progress & charts
// ---------------------------------------------------------------------------------------------

/** Inset glass track with a glowing liquid fill. */
@Composable
fun GlassProgress(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 8.dp) {
    val animated by animateFloatAsState(fraction.coerceIn(0f, 1f), Motion.tween(650), label = "progress")
    val c = Glass.colors
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(Glass.shapes.pill)
            .background(if (c.isDark) Color.Black.copy(alpha = 0.35f) else Color.Black.copy(alpha = 0.06f)),
    ) {
        Box(
            Modifier
                .fillMaxWidth(animated)
                .fillMaxHeight()
                .clip(Glass.shapes.pill)
                .background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.75f), color)))
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent))),
        )
    }
}

/** Glass panel for charts: header + an inset well that the chart is drawn into. */
@Composable
fun GlassChartContainer(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Glass.colors
    GlassCard(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            trailing?.invoke()
        }
        Spacer(Modifier.height(14.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .glassSurface(Glass.shapes.medium, GlassLevel.Inset, 0.dp)
                .padding(14.dp),
            content = content,
        )
    }
}

