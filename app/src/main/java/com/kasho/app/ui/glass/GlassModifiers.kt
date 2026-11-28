package com.kasho.app.ui.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class GlassLevel {
    /** Regular frosted card on the backdrop. */
    Surface,

    /** Denser glass for overlays that sit above other glass (dialogs, menus, sheets). */
    Strong,

    /** Burgundy accent glass (primary buttons, FAB, selected states). */
    Accent,
}

/**
 * The layered glass material: depth shadow -> frosted fill -> specular sheen -> rim light.
 * Pure drawing (no blur, no offscreen buffers), so it is cheap enough for every card in a list.
 */
@Composable
fun Modifier.glassSurface(
    shape: Shape,
    level: GlassLevel = GlassLevel.Surface,
    elevation: Dp = Glass.elevation.low,
    pressed: Boolean = false,
    tint: Color? = null,
): Modifier {
    val c = Glass.colors
    val (top, bottom) = when (level) {
        GlassLevel.Surface -> c.fillTop to c.fillBottom
        GlassLevel.Strong -> c.fillStrongTop to c.fillStrongBottom
        GlassLevel.Accent -> c.accentTop to c.accentBottom
    }
    val rimTop = if (level == GlassLevel.Accent) c.accentRim else c.rimTop
    val sheen = if (level == GlassLevel.Accent) Color.White.copy(alpha = 0.22f) else c.sheen
    val pressedOverlay = c.pressedOverlay
    return this
        .then(
            if (elevation > 0.dp) {
                Modifier.shadow(elevation, shape, clip = false, ambientColor = c.shadow, spotColor = c.shadow)
            } else {
                Modifier
            },
        )
        .clip(shape)
        .background(Brush.verticalGradient(listOf(top, bottom)), shape)
        .then(if (tint != null) Modifier.background(tint.copy(alpha = 0.10f), shape) else Modifier)
        .drawWithContent {
            // Specular sheen: soft light on the upper 45% of the glass.
            drawRect(Brush.verticalGradient(listOf(sheen, Color.Transparent), endY = size.height * 0.45f))
            drawContent()
            if (pressed) drawRect(pressedOverlay)
        }
        .border(1.dp, Brush.linearGradient(listOf(rimTop, c.rimBottom, rimTop.copy(alpha = rimTop.alpha * 0.35f))), shape)
}
