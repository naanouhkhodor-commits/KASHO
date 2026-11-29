package com.kasho.app.ui.glass

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kasho.app.ui.theme.Kasho
import com.kasho.app.ui.motion.LocalMotion
import com.kasho.app.ui.motion.MotionPrefs
import com.kasho.app.ui.motion.systemAnimationsOff
import com.kasho.app.ui.theme.Palette

/**
 * KASHO Liquid Glass design system.
 *
 * Glass is built from layers, never from plain transparency:
 *  1. a lit backdrop (titanium + burgundy light pools) that gives the glass something to refract,
 *  2. a frosted fill (vertical gradient, more opaque than it looks so text stays readable),
 *  3. a specular sheen on the upper part of the surface,
 *  4. a rim light (bright top edge fading to a dark bottom edge),
 *  5. a soft, tinted depth shadow.
 * Real backdrop blur is used only where content scrolls underneath glass (navigation bar) and
 * behind dialogs / sheets (system window blur), both on Android 12+ with lighter fallbacks.
 */
@Immutable
data class GlassColors(
    val isDark: Boolean,
    val backdropBase: Color,
    val backdropLight1: Color,
    val backdropLight2: Color,
    val backdropLight3: Color,
    val fillTop: Color,
    val fillBottom: Color,
    val fillStrongTop: Color,
    val fillStrongBottom: Color,
    val insetFill: Color,
    val sheen: Color,
    val rimTop: Color,
    val rimBottom: Color,
    val shadow: Color,
    val pressedOverlay: Color,
    val accentTop: Color,
    val accentBottom: Color,
    val accentRim: Color,
    val onAccent: Color,
    val dangerTint: Color,
    val scrim: Color,
    val blurTint: Color,
)

@Immutable
data class GlassShapes(
    val small: Shape = RoundedCornerShape(12.dp),
    val medium: Shape = RoundedCornerShape(18.dp),
    val large: Shape = RoundedCornerShape(22.dp),
    val extraLarge: Shape = RoundedCornerShape(28.dp),
    val pill: Shape = RoundedCornerShape(50),
)

/** Depth levels: the shadow under a glass layer. */
@Immutable
data class GlassElevation(
    val flat: Dp = 0.dp,
    val low: Dp = 6.dp,
    val medium: Dp = 14.dp,
    val high: Dp = 24.dp,
)

/**
 * Which expensive effects are allowed on this device.
 * [backdropBlur]: RenderEffect blur of content behind glass (API 31+, not low-RAM, not reduced).
 * [windowBlur]: system blur behind dialogs and sheets (API 31+ and enabled by the device).
 */
@Immutable
data class GlassEffects(
    val backdropBlur: Boolean,
    val windowBlur: Boolean,
    val blurRadius: Dp = 24.dp,
    val reduced: Boolean,
    /** Soft blurred depth shadows under glass (off in Smooth Experience / on low-end devices). */
    val shadows: Boolean = !reduced,
)

private fun darkGlass() = GlassColors(
    isDark = true,
    backdropBase = Color(0xFF060709),
    backdropLight1 = Palette.Burgundy700.copy(alpha = 0.30f),
    backdropLight2 = Palette.Titanium500.copy(alpha = 0.14f),
    backdropLight3 = Palette.Burgundy400.copy(alpha = 0.16f),
    fillTop = Color.White.copy(alpha = 0.085f),
    fillBottom = Color.White.copy(alpha = 0.035f),
    fillStrongTop = Color(0xFF202227).copy(alpha = 0.985f),
    fillStrongBottom = Color(0xFF141519).copy(alpha = 0.985f),
    insetFill = Color.White.copy(alpha = 0.045f),
    sheen = Color.White.copy(alpha = 0.07f),
    rimTop = Color.White.copy(alpha = 0.24f),
    rimBottom = Color.White.copy(alpha = 0.04f),
    shadow = Color.Black.copy(alpha = 0.65f),
    pressedOverlay = Color.White.copy(alpha = 0.06f),
    accentTop = Color(0xFFB23C58),
    accentBottom = Color(0xFF6A1A2E),
    accentRim = Color.White.copy(alpha = 0.32f),
    onAccent = Color.White,
    dangerTint = Palette.ExpenseDark,
    scrim = Color.Black.copy(alpha = 0.55f),
    blurTint = Color(0xFF0B0C0F).copy(alpha = 0.62f),
)

private fun lightGlass() = GlassColors(
    isDark = false,
    backdropBase = Color(0xFFF3F1F2), // warm pearl
    backdropLight1 = Palette.Burgundy400.copy(alpha = 0.14f),
    backdropLight2 = Color.White.copy(alpha = 0.95f),
    backdropLight3 = Palette.Titanium300.copy(alpha = 0.55f),
    fillTop = Color.White.copy(alpha = 0.88f),
    fillBottom = Color.White.copy(alpha = 0.70f),
    fillStrongTop = Color.White.copy(alpha = 0.995f),
    fillStrongBottom = Color(0xFFF4F4F6).copy(alpha = 0.995f),
    insetFill = Palette.Titanium900.copy(alpha = 0.035f),
    sheen = Color.White.copy(alpha = 0.70f),
    rimTop = Color.White,
    rimBottom = Palette.Titanium300.copy(alpha = 0.45f),
    shadow = Color(0xFF5E1627).copy(alpha = 0.10f), // soft warm shadow
    pressedOverlay = Palette.Titanium900.copy(alpha = 0.05f),
    accentTop = Color(0xFFA3324F),
    accentBottom = Color(0xFF6E1A30),
    accentRim = Color.White.copy(alpha = 0.40f),
    onAccent = Color.White,
    dangerTint = Palette.ExpenseLight,
    scrim = Palette.Titanium900.copy(alpha = 0.30f),
    blurTint = Color.White.copy(alpha = 0.70f),
)

val LocalGlassColors = staticCompositionLocalOf { lightGlass() }
val LocalGlassShapes = staticCompositionLocalOf { GlassShapes() }
val LocalGlassElevation = staticCompositionLocalOf { GlassElevation() }
val LocalGlassEffects = staticCompositionLocalOf { GlassEffects(backdropBlur = false, windowBlur = false, reduced = true) }

object Glass {
    val colors: GlassColors @Composable get() = LocalGlassColors.current
    val shapes: GlassShapes @Composable get() = LocalGlassShapes.current
    val elevation: GlassElevation @Composable get() = LocalGlassElevation.current
    val effects: GlassEffects @Composable get() = LocalGlassEffects.current
}

/** Provides the glass tokens. Must sit inside KashoTheme (it follows its light/dark decision). */
@Composable
fun GlassTheme(smooth: Boolean, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = Kasho.colors.isDark
    val lowRam = remember(context) { isLowEndDevice(context) }
    // Read once per composition root: the system "remove animations" switch.
    val systemNoAnim = remember(context) { systemAnimationsOff(context) }
    val effects = remember(smooth, lowRam) {
        val capable = Build.VERSION.SDK_INT >= 31 && !lowRam && !smooth
        GlassEffects(backdropBlur = capable, windowBlur = capable, reduced = smooth || lowRam)
    }
    val motion = remember(smooth, lowRam, systemNoAnim) { MotionPrefs(animate = !systemNoAnim, smooth = smooth || lowRam) }
    val colors = remember(dark) { if (dark) darkGlass() else lightGlass() }
    CompositionLocalProvider(
        LocalGlassColors provides colors,
        LocalGlassEffects provides effects,
        LocalMotion provides motion,
        content = content,
    )
}

/** Low-RAM devices get the light fallback automatically (no RenderEffect blur). */
fun isLowEndDevice(context: Context): Boolean {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
    return am.isLowRamDevice || Runtime.getRuntime().availableProcessors() <= 2
}
