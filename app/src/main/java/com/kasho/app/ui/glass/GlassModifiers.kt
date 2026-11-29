package com.kasho.app.ui.glass

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class GlassLevel {
    /** Regular frosted card on the backdrop. */
    Surface,

    /** Denser glass for overlays that sit above other glass (dialogs, menus, sheets). */
    Strong,

    /** Burgundy accent glass (primary buttons, FAB, selected states). */
    Accent,

    /**
     * A well inside another glass surface (product rows, chart areas, stat tiles).
     * Fill only: no rim, no sheen, no shadow, so nested glass never draws lines inside cards.
     */
    Inset,
}

/**
 * Soft drop shadow drawn OUTSIDE the shape only.
 *
 * Platform elevation shadows are rendered beneath the whole outline; under translucent glass
 * they show through the frosted fill as a dark ring along the inner edge. Here the shape's
 * interior is clipped out before the blurred shadow is painted, so glass stays clean.
 * Uses a hardware shadow layer (API 28+); older devices simply get no shadow.
 */
fun Modifier.glassShadow(shape: Shape, elevation: Dp, color: Color): Modifier {
    if (elevation <= 0.dp || Build.VERSION.SDK_INT < 28) return this
    return this.drawBehind {
        val outline = shape.createOutline(size, layoutDirection, this)
        val path = Path().apply { addOutline(outline) }
        val radius = elevation.toPx()
        clipPath(path, ClipOp.Difference) {
            drawIntoCanvas { canvas ->
                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = android.graphics.Color.TRANSPARENT
                    setShadowLayer(radius, 0f, radius * 0.35f, color.toArgb())
                }
                // A solid fill is needed for the shadow layer; the fill itself is clipped away.
                paint.color = color.copy(alpha = 1f).toArgb()
                canvas.nativeCanvas.drawPath(path.asAndroidPath(), paint)
            }
        }
    }
}

/**
 * The layered glass material, drawn in a single pass per layer and without an extra clip
 * (clip + shaped background used to antialias the edge twice and let the backdrop bleed
 * through as a fringe):
 *   outer shadow -> frosted fill -> tint -> specular sheen -> content -> pressed veil -> rim light.
 */
@Composable
fun Modifier.glassSurface(
    shape: Shape,
    level: GlassLevel = GlassLevel.Surface,
    elevation: Dp = Glass.elevation.low,
    pressed: Boolean = false,
    tint: Color? = null,
    rim: Color? = null,
): Modifier {
    val c = Glass.colors
    val fill: List<Color> = when (level) {
        GlassLevel.Surface -> listOf(c.fillTop, c.fillBottom)
        GlassLevel.Strong -> listOf(c.fillStrongTop, c.fillStrongBottom)
        GlassLevel.Accent -> listOf(c.accentTop, c.accentBottom)
        GlassLevel.Inset -> listOf(c.insetFill, c.insetFill)
    }
    val sheen = when (level) {
        GlassLevel.Accent -> Color.White.copy(alpha = 0.20f)
        GlassLevel.Inset -> Color.Transparent
        else -> c.sheen
    }
    val rimBrush: Brush? = when {
        rim != null -> Brush.verticalGradient(listOf(rim, rim.copy(alpha = rim.alpha * 0.55f)))
        level == GlassLevel.Inset -> null
        level == GlassLevel.Accent -> Brush.verticalGradient(listOf(c.accentRim, c.accentRim.copy(alpha = 0.05f)))
        else -> Brush.verticalGradient(listOf(c.rimTop, c.rimBottom))
    }
    val tintColor = tint?.copy(alpha = if (c.isDark) 0.14f else 0.10f)
    val pressedVeil = c.pressedOverlay
    val stroke = 1.dp
    // Smooth Experience skips the blurred shadow layer (the costliest part of glass while scrolling).
    val shadowed = if (level == GlassLevel.Inset || !Glass.effects.shadows) this else this.glassShadow(shape, elevation, c.shadow)
    return shadowed.drawWithContent {
        val outline: Outline = shape.createOutline(size, layoutDirection, this)
        drawOutline(outline, Brush.verticalGradient(fill))
        if (tintColor != null) drawOutline(outline, tintColor)
        if (sheen.alpha > 0f) {
            drawOutline(outline, Brush.verticalGradient(listOf(sheen, Color.Transparent), startY = 0f, endY = size.height * 0.5f))
        }
        drawContent()
        if (pressed) drawOutline(outline, pressedVeil)
        if (rimBrush != null) {
            // Stroke inset by half its width so the rim sits exactly on the fill's edge.
            val inset = stroke.toPx() / 2f
            val innerSize = androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2)
            val inner = shape.createOutline(innerSize, layoutDirection, this)
            translate(left = inset, top = inset) { drawOutline(inner, rimBrush, style = Stroke(stroke.toPx())) }
        }
    }
}

