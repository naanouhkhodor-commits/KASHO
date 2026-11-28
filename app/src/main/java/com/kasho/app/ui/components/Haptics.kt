package com.kasho.app.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalView

enum class HapticEvent { TAP, MEDIUM, SUCCESS, WARNING }

/**
 * Subtle, system-standard haptics through [View.performHapticFeedback]: no VIBRATE permission,
 * short platform effects, and the user's system "touch feedback" setting is respected too.
 *  - TAP: light click for buttons and chips.
 *  - MEDIUM: important actions (add product, record payment).
 *  - SUCCESS: a save completed.
 *  - WARNING: sensitive actions (delete confirmation) and rejected input.
 */
class KashoHaptics(private val view: View?, private val enabled: () -> Boolean) {
    fun tap() = perform(HapticEvent.TAP)
    fun medium() = perform(HapticEvent.MEDIUM)
    fun success() = perform(HapticEvent.SUCCESS)
    fun warning() = perform(HapticEvent.WARNING)

    fun perform(event: HapticEvent) {
        if (!enabled()) return
        recorder?.invoke(event)
        val v = view ?: return
        val constant = when (event) {
            HapticEvent.TAP -> HapticFeedbackConstants.KEYBOARD_TAP
            HapticEvent.MEDIUM -> HapticFeedbackConstants.CONTEXT_CLICK
            HapticEvent.SUCCESS ->
                if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY
            HapticEvent.WARNING ->
                if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
        }
        v.performHapticFeedback(constant)
    }

    companion object {
        /** Test hook: receives every haptic that would be played. */
        @VisibleForTesting
        @Volatile
        var recorder: ((HapticEvent) -> Unit)? = null

        val None = KashoHaptics(null) { false }
    }
}

val LocalHaptics = compositionLocalOf { KashoHaptics.None }

@Composable
fun rememberKashoHaptics(enabled: Boolean): KashoHaptics {
    val view = LocalView.current
    val current = rememberUpdatedState(enabled)
    return remember(view) { KashoHaptics(view) { current.value } }
}
