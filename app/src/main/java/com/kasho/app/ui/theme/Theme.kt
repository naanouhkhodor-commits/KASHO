package com.kasho.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kasho.app.data.settings.ThemeMode
import com.kasho.app.ui.appearance.AppearanceConfig
import com.kasho.app.ui.appearance.ColorMath
import com.kasho.app.ui.appearance.ColorToken
import com.kasho.app.ui.appearance.LocalAppearance
import com.kasho.app.ui.appearance.LocalSectionColors
import com.kasho.app.ui.appearance.SectionColors
import com.kasho.app.ui.appearance.SectionToken
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember

object Palette {
    // Black titanium
    val Titanium950 = Color(0xFF0B0C0E)
    val Titanium900 = Color(0xFF121316)
    val Titanium850 = Color(0xFF17181C)
    val Titanium800 = Color(0xFF1E2024)
    val Titanium700 = Color(0xFF2A2D32)
    // Gray titanium
    val Titanium500 = Color(0xFF7D8189)
    val Titanium400 = Color(0xFF9DA1A8)
    val Titanium300 = Color(0xFFC3C6CB)
    val Titanium200 = Color(0xFFDDDFE2)
    val Titanium100 = Color(0xFFEDEEF0)
    val Titanium50 = Color(0xFFF6F6F8)
    // Burgundy
    val Burgundy900 = Color(0xFF3D0E1A)
    val Burgundy800 = Color(0xFF581427)
    val Burgundy700 = Color(0xFF7A1F35)
    /** Light-mode primary: a deeper, richer burgundy (7.8:1 on light glass). */
    val Burgundy650 = Color(0xFF8C2540)
    val Burgundy500 = Color(0xFFA33350)
    val Burgundy400 = Color(0xFFC9566F)
    /** Dark-mode burgundy for text and icons: ≥ 4.5:1 even over the burgundy backdrop light. */
    val Burgundy300 = Color(0xFFDD7489)
    val Burgundy100 = Color(0xFFF3DCE2)

    val IncomeLight = Color(0xFF1D774F) // ≥ 4.5:1 on light glass
    val IncomeDark = Color(0xFF52C48E)
    val ExpenseLight = Color(0xFFB8324D)
    val ExpenseDark = Color(0xFFEF7189)
    val WarningLight = Color(0xFF9A5B00) // ≥ 4.5:1 on light glass
    val WarningDark = Color(0xFFF0B45A)
}

@Immutable
data class KashoExtraColors(
    val income: Color,
    val expense: Color,
    val warning: Color,
    val neutral: Color,
    val glassTop: Color,
    val glassBottom: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    val backgroundGlow: Color,
    val backgroundGlow2: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val isDark: Boolean,
)

private val LightScheme: ColorScheme = lightColorScheme(
    primary = Palette.Burgundy650,
    onPrimary = Color.White,
    primaryContainer = Palette.Burgundy100,
    onPrimaryContainer = Palette.Burgundy900,
    secondary = Palette.Titanium700,
    onSecondary = Color.White,
    secondaryContainer = Palette.Titanium100,
    onSecondaryContainer = Palette.Titanium900,
    tertiary = Palette.Titanium500,
    background = Color(0xFFF3F1F2),
    onBackground = Palette.Titanium900,
    surface = Color.White,
    onSurface = Palette.Titanium900,
    surfaceVariant = Palette.Titanium100,
    onSurfaceVariant = Color(0xFF5B5F66),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAFAFB),
    surfaceContainer = Palette.Titanium50,
    surfaceContainerHigh = Palette.Titanium100,
    surfaceContainerHighest = Palette.Titanium200,
    outline = Palette.Titanium300,
    outlineVariant = Palette.Titanium200,
    error = Palette.ExpenseLight,
)

private val DarkScheme: ColorScheme = darkColorScheme(
    primary = Palette.Burgundy300,
    onPrimary = Color.White,
    primaryContainer = Palette.Burgundy800,
    onPrimaryContainer = Palette.Burgundy100,
    secondary = Palette.Titanium300,
    onSecondary = Palette.Titanium950,
    secondaryContainer = Palette.Titanium800,
    onSecondaryContainer = Palette.Titanium100,
    tertiary = Palette.Titanium400,
    background = Palette.Titanium950,
    onBackground = Palette.Titanium100,
    surface = Palette.Titanium900,
    onSurface = Palette.Titanium100,
    surfaceVariant = Palette.Titanium800,
    onSurfaceVariant = Palette.Titanium400,
    surfaceContainerLowest = Palette.Titanium950,
    surfaceContainerLow = Palette.Titanium900,
    surfaceContainer = Palette.Titanium850,
    surfaceContainerHigh = Palette.Titanium800,
    surfaceContainerHighest = Palette.Titanium700,
    outline = Color(0xFF3A3D43),
    outlineVariant = Palette.Titanium800,
    error = Palette.ExpenseDark,
)

private val LightExtra = KashoExtraColors(
    income = Palette.IncomeLight,
    expense = Palette.ExpenseLight,
    warning = Palette.WarningLight,
    neutral = Palette.Titanium500,
    glassTop = Color.White.copy(alpha = 0.92f),
    glassBottom = Color.White.copy(alpha = 0.78f),
    glassBorderTop = Color.White,
    glassBorderBottom = Palette.Titanium200.copy(alpha = 0.9f),
    backgroundGlow = Palette.Burgundy100.copy(alpha = 0.55f),
    backgroundGlow2 = Palette.Titanium200.copy(alpha = 0.9f),
    heroStart = Palette.Titanium900,
    heroEnd = Palette.Burgundy800,
    isDark = false,
)

private val DarkExtra = KashoExtraColors(
    income = Palette.IncomeDark,
    expense = Palette.ExpenseDark,
    warning = Palette.WarningDark,
    neutral = Palette.Titanium400,
    glassTop = Palette.Titanium800.copy(alpha = 0.78f),
    glassBottom = Palette.Titanium850.copy(alpha = 0.70f),
    glassBorderTop = Color.White.copy(alpha = 0.12f),
    glassBorderBottom = Color.White.copy(alpha = 0.03f),
    backgroundGlow = Palette.Burgundy800.copy(alpha = 0.35f),
    backgroundGlow2 = Palette.Titanium700.copy(alpha = 0.35f),
    heroStart = Palette.Titanium800,
    heroEnd = Palette.Burgundy800,
    isDark = true,
)

val LocalKashoColors = staticCompositionLocalOf { LightExtra }

object Kasho {
    val colors: KashoExtraColors
        @Composable get() = LocalKashoColors.current
}

private val KashoShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun KashoTheme(
    mode: ThemeMode = ThemeMode.SYSTEM,
    appearance: AppearanceConfig = AppearanceConfig(),
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val resolved = remember(dark, appearance) { resolveAppearance(dark, appearance) }
    // Smooth colour changes when the user switches theme or edits a colour.
    val spec = tween<Color>(350)
    val primary by animateColorAsState(resolved.scheme.primary, spec, label = "primary")
    val background by animateColorAsState(resolved.scheme.background, spec, label = "bg")
    val onSurface by animateColorAsState(resolved.scheme.onSurface, spec, label = "text")
    val scheme = resolved.scheme.copy(primary = primary, background = background, onSurface = onSurface, onBackground = onSurface)
    CompositionLocalProvider(
        LocalKashoColors provides resolved.extra,
        LocalSectionColors provides resolved.sections,
        LocalAppearance provides appearance,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = KashoTypography,
            shapes = KashoShapes,
            content = content,
        )
    }
}

/** The full colour set for one light / dark mode after applying the preset and the user's colours. */
@Immutable
data class ResolvedAppearance(val scheme: ColorScheme, val extra: KashoExtraColors, val sections: SectionColors)

fun resolveAppearance(dark: Boolean, cfg: AppearanceConfig): ResolvedAppearance {
    val base = if (dark) DarkScheme else LightScheme
    val baseExtra = if (dark) DarkExtra else LightExtra
    val preset = cfg.preset
    fun c(t: ColorToken) = cfg.color(t.key, dark)
    fun s(t: SectionToken) = cfg.color(t.key, dark)
    val primary = c(ColorToken.PRIMARY) ?: if (dark) preset.primaryDark else preset.primaryLight
    val background = c(ColorToken.BACKGROUND) ?: (if (dark) preset.backgroundDark else preset.backgroundLight) ?: base.background
    val text = c(ColorToken.TEXT)
    val onSurface = text ?: base.onSurface
    val scheme = base.copy(
        primary = primary,
        secondary = c(ColorToken.SECONDARY) ?: base.secondary,
        background = background,
        onBackground = onSurface,
        onSurface = onSurface,
        onSurfaceVariant = text?.let { ColorMath.mix(it, background, 0.28f) } ?: base.onSurfaceVariant,
        outline = c(ColorToken.BORDER) ?: base.outline,
    )
    // The balance card and avatars follow the theme's button colour (kept dark enough for white text).
    val button = c(ColorToken.BUTTON)
    val heroEnd = when {
        button != null -> ColorMath.darken(button, 0.45f)
        preset.id != com.kasho.app.ui.appearance.ThemePreset.DEFAULT_ID -> preset.accentBottom
        else -> baseExtra.heroEnd
    }.let { h -> var x = h; var i = 0; while (ColorMath.contrast(Color.White, x) < 4.5 && i < 20) { x = ColorMath.darken(x, 0.1f); i++ }; x }
    val extra = baseExtra.copy(
        heroEnd = heroEnd,
        income = s(SectionToken.INCOME) ?: baseExtra.income,
        expense = s(SectionToken.EXPENSE) ?: baseExtra.expense,
        warning = s(SectionToken.ALERT) ?: baseExtra.warning,
    )
    val sections = SectionColors(
        debtTotal = s(SectionToken.DEBT_TOTAL) ?: onSurface,
        debtAmount = s(SectionToken.DEBT_AMOUNT) ?: primary,
        debtTitle = s(SectionToken.DEBT_TITLE) ?: onSurface,
        debtCardTint = s(SectionToken.DEBT_CARD),
        dateText = s(SectionToken.DATE_TEXT) ?: onSurface,
        dateIcon = s(SectionToken.DATE_ICON) ?: primary,
        productName = s(SectionToken.PRODUCT_NAME) ?: onSurface,
        productPrice = s(SectionToken.PRODUCT_PRICE) ?: onSurface,
        chartIncome = s(SectionToken.CHART_INCOME) ?: extra.income,
        chartExpense = s(SectionToken.CHART_EXPENSE) ?: extra.expense,
        settingsIcon = s(SectionToken.SETTINGS_ICON) ?: primary,
        heading = c(ColorToken.HEADING) ?: onSurface,
        icon = c(ColorToken.ICON) ?: onSurface,
    )
    return ResolvedAppearance(scheme, extra, sections)
}
