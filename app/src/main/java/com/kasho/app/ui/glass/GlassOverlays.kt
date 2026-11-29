@file:OptIn(ExperimentalMaterial3Api::class)

package com.kasho.app.ui.glass

import com.kasho.app.ui.motion.Motion
import android.os.Build
import android.view.View
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider

/**
 * Real blur of whatever is behind the current window (dialog / bottom sheet), using the
 * platform cross-window blur (Android 12+). Silently skipped when the device or the user's
 * battery saver disables it; the denser glass fill keeps text readable either way.
 */
@Composable
fun WindowBlurBehind(radius: Dp = 28.dp, dim: Float = 0.32f) {
    val effects = Glass.effects
    val view = LocalView.current
    val px = with(LocalDensity.current) { radius.roundToPx() }
    DisposableEffect(view, effects.windowBlur) {
        if (Build.VERSION.SDK_INT >= 31 && effects.windowBlur) {
            runCatching { applyBlurBehind(view, px, dim) }
        }
        onDispose { }
    }
}

private fun applyBlurBehind(view: View, radiusPx: Int, dim: Float) {
    if (Build.VERSION.SDK_INT < 31) return
    val wm = view.context.getSystemService(WindowManager::class.java) ?: return
    if (!wm.isCrossWindowBlurEnabled) return
    val window = (view.parent as? DialogWindowProvider)?.window
    if (window != null) {
        window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND or WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        window.attributes = window.attributes.apply { blurBehindRadius = radiusPx }
        window.setDimAmount(dim)
        return
    }
    val root = view.rootView
    val lp = root.layoutParams as? WindowManager.LayoutParams ?: return
    lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
    lp.blurBehindRadius = radiusPx
    wm.updateViewLayout(root, lp)
}

/** Entry animation shared by glass overlays: quick fade + gentle scale-up. */
@Composable
private fun rememberEntry(): Animatable<Float, *> {
    val motion = Motion.prefs
    val a = remember { Animatable(if (motion.animate) 0f else 1f) }
    LaunchedEffect(Unit) { if (motion.animate) a.animateTo(1f, Motion.tween(motion, 200)) }
    return a
}

/**
 * Glass dialog. Same slots as Material's AlertDialog so every confirmation, form and picker
 * in the app shares one look: dense frosted panel, rim light, blur behind the window.
 */
@Composable
fun GlassDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
) {
    GlassPanelDialog(onDismissRequest, modifier) {
        if (icon != null) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) { icon() }
            }
            Spacer(Modifier.height(14.dp))
        }
        if (title != null) {
            ProvideTextStyle(MaterialTheme.typography.titleLarge) { title() }
            Spacer(Modifier.height(12.dp))
        }
        if (text != null) {
            Box(Modifier.weight(1f, fill = false)) {
                ProvideTextStyle(MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)) { text() }
            }
            Spacer(Modifier.height(18.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
            dismissButton?.invoke()
            confirmButton()
        }
    }
}

/** Glass dialog shell with free content (date pickers, custom forms). */
@Composable
fun GlassPanelDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    maxWidth: Dp = 520.dp,
    outerPadding: Dp = 20.dp,
    innerPadding: Dp = 24.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        WindowBlurBehind()
        val entry = rememberEntry()
        Box(Modifier.fillMaxWidth().padding(horizontal = outerPadding, vertical = 24.dp), contentAlignment = Alignment.Center) {
            Column(
                modifier
                    .widthIn(max = maxWidth)
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = entry.value
                        val s = 0.94f + 0.06f * entry.value
                        scaleX = s; scaleY = s
                    }
                    .glassSurface(Glass.shapes.extraLarge, GlassLevel.Strong, Glass.elevation.high)
                    .padding(innerPadding),
                content = content,
            )
        }
    }
}

/** Glass bottom sheet: dense frosted container, glass drag handle, blur behind. */
@Composable
fun GlassBottomSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Glass.colors
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = c.fillStrongTop,
        scrimColor = c.scrim,
        tonalElevation = 0.dp,
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .size(width = 42.dp, height = 5.dp)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f), Glass.shapes.pill),
            )
        },
    ) {
        WindowBlurBehind()
        Column(
            Modifier
                .fillMaxWidth()
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(c.sheen.copy(alpha = c.sheen.alpha * 0.6f), Color.Transparent))),
            content = content,
        )
    }
}

/** Glass drop-down menu (sort options, selectors). */
@Composable
fun GlassMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(0.dp, 4.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Glass.colors
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier.heightIn(max = 420.dp),
        offset = offset,
        shape = Glass.shapes.medium,
        containerColor = c.fillStrongTop,
        tonalElevation = 0.dp,
        shadowElevation = Glass.elevation.medium,
        border = BorderStroke(1.dp, if (c.isDark) c.rimTop else c.rimBottom),
        content = content,
    )
}
