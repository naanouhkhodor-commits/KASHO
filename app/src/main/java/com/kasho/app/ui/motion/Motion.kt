package com.kasho.app.ui.motion

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * How KASHO animates, decided once per composition root:
 *  - [animate] is false when the user turned animations off in Android
 *    (Settings › Accessibility › Remove animations, i.e. animator duration scale = 0):
 *    every KASHO animation then snaps to its end state.
 *  - [smooth] is the in-app "Smooth Experience" mode: animations stay, but are shorter,
 *    never bounce, and decorative ones (backdrop light drift, chart grow-in) are skipped.
 */
@Immutable
data class MotionPrefs(val animate: Boolean = true, val smooth: Boolean = false) {
    /** Decorative motion that adds nothing functional. */
    val decorative: Boolean get() = animate && !smooth
}

val LocalMotion = staticCompositionLocalOf { MotionPrefs() }

/** True when the system-wide animator duration scale is 0 (animations removed). */
fun systemAnimationsOff(context: Context): Boolean = runCatching {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
}.getOrDefault(false)

object Motion {
    /** Standard durations: short and quick, never decorative-long. */
    const val QUICK = 150
    const val STANDARD = 220
    const val EMPHASIS = 300

    fun <T> tween(prefs: MotionPrefs, millis: Int, easing: Easing = FastOutSlowInEasing): FiniteAnimationSpec<T> = when {
        !prefs.animate -> snap()
        prefs.smooth -> androidx.compose.animation.core.tween((millis * 0.6f).toInt().coerceAtLeast(90), easing = easing)
        else -> androidx.compose.animation.core.tween(millis, easing = easing)
    }

    /** Springs lose their bounce in Smooth Experience and snap when animations are off. */
    fun <T> spring(prefs: MotionPrefs, dampingRatio: Float = Spring.DampingRatioNoBouncy, stiffness: Float = Spring.StiffnessMedium): FiniteAnimationSpec<T> = when {
        !prefs.animate -> snap()
        prefs.smooth -> androidx.compose.animation.core.spring(Spring.DampingRatioNoBouncy, maxOf(stiffness, Spring.StiffnessMediumLow))
        else -> androidx.compose.animation.core.spring(dampingRatio, stiffness)
    }

    val prefs: MotionPrefs @Composable get() = LocalMotion.current

    @Composable fun <T> tween(millis: Int, easing: Easing = FastOutSlowInEasing): FiniteAnimationSpec<T> = tween(prefs, millis, easing)

    @Composable fun <T> spring(dampingRatio: Float = Spring.DampingRatioNoBouncy, stiffness: Float = Spring.StiffnessMedium): FiniteAnimationSpec<T> =
        spring(prefs, dampingRatio, stiffness)
}
