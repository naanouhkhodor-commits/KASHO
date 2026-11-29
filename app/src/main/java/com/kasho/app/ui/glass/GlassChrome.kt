@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.kasho.app.ui.glass

import com.kasho.app.ui.appearance.Tokens
import com.kasho.app.ui.motion.Motion
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kasho.app.ui.components.LocalHaptics
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild

/** Backdrop-blur source shared by the navigation chrome (Haze). */
val LocalHazeState = compositionLocalOf<HazeState?> { null }

/** Shared-element scopes for screen transitions (null outside the nav host). */
val LocalSharedScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalNavAnimatedScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** Marks an element that morphs between screens (e.g. a debt's avatar from list to details). */
@Composable
fun Modifier.sharedElement(key: String): Modifier {
    if (!Motion.prefs.decorative) return this
    val shared = LocalSharedScope.current ?: return this
    val animated = LocalNavAnimatedScope.current ?: return this
    return with(shared) {
        this@sharedElement.sharedElement(rememberSharedContentState(key), animated)
    }
}

/**
 * The lit backdrop behind all glass. Three soft light pools (burgundy, titanium, deep burgundy)
 * drift to new positions when the screen changes ("dynamic lighting"): a spring animation on
 * navigation only, no continuous animation, so it costs nothing while idle.
 */
@Composable
fun GlassBackdrop(lightKey: Int, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val c = Glass.colors
    val presets = remember {
        listOf(
            floatArrayOf(0.92f, 0.04f, 0.04f, 0.52f, 0.30f, 0.98f),
            floatArrayOf(0.10f, 0.08f, 0.96f, 0.45f, 0.70f, 0.95f),
            floatArrayOf(0.80f, 0.20f, 0.10f, 0.70f, 0.95f, 0.85f),
            floatArrayOf(0.20f, 0.00f, 0.90f, 0.30f, 0.40f, 1.00f),
            floatArrayOf(0.60f, 0.06f, 0.00f, 0.80f, 0.90f, 0.60f),
        )
    }
    val p = presets[Math.floorMod(lightKey, presets.size)]
    // Decorative drift only: Smooth Experience and "remove animations" keep the light still.
    val spec: androidx.compose.animation.core.AnimationSpec<Float> =
        if (Motion.prefs.decorative) spring(dampingRatio = 1f, stiffness = Spring.StiffnessVeryLow) else androidx.compose.animation.core.snap()
    val x1 by animateFloatAsState(p[0], spec, label = "l1x")
    val y1 by animateFloatAsState(p[1], spec, label = "l1y")
    val x2 by animateFloatAsState(p[2], spec, label = "l2x")
    val y2 by animateFloatAsState(p[3], spec, label = "l2y")
    val x3 by animateFloatAsState(p[4], spec, label = "l3x")
    val y3 by animateFloatAsState(p[5], spec, label = "l3y")
    Box(
        modifier
            .fillMaxSize()
            .background(c.backdropBase)
            .drawBehind {
                val r = size.maxDimension
                fun pool(color: Color, x: Float, y: Float, radius: Float) {
                    val center = Offset(size.width * x, size.height * y)
                    drawCircle(Brush.radialGradient(listOf(color, Color.Transparent), center, radius), radius, center)
                }
                pool(c.backdropLight1, x1, y1, r * 0.62f)
                pool(c.backdropLight2, x2, y2, r * 0.55f)
                pool(c.backdropLight3, x3, y3, r * 0.50f)
                // Gentle vignette for depth.
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, c.backdropBase.copy(alpha = 0.35f)), startY = size.height * 0.6f))
            },
        content = content,
    )
}

/** Haze-backed real blur for chrome when allowed; dense frosted fallback otherwise. */
@Composable
fun Modifier.glassChromeBlur(): Modifier {
    val haze = LocalHazeState.current
    val effects = Glass.effects
    val c = Glass.colors
    return if (haze != null && effects.backdropBlur) {
        this.hazeChild(haze, HazeStyle(backgroundColor = c.backdropBase, tint = HazeTint(c.blurTint), blurRadius = effects.blurRadius, noiseFactor = 0.08f))
    } else {
        this.background(Brush.verticalGradient(listOf(c.fillStrongTop, c.fillStrongBottom)))
    }
}

/** Bottom space a tab screen leaves so its last items scroll clear of the floating glass bar. */
@Composable
fun glassBarSpace(): androidx.compose.ui.unit.Dp =
    104.dp + androidx.compose.foundation.layout.WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

data class GlassNavItem(val route: String, val label: String, val icon: ImageVector)

/**
 * Floating glass navigation bar. Content scrolls underneath and is blurred through it
 * (Android 12+); the selected item sits on a sliding accent-glass capsule.
 */
@Composable
fun GlassNavigationBar(items: List<GlassNavItem>, selectedRoute: String?, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val shape = Glass.shapes.extraLarge
    val haptics = LocalHaptics.current
    Box(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .glassShadow(shape, if (Glass.effects.shadows) Glass.elevation.high else 0.dp, Glass.colors.shadow)
                .clip(shape)
                .glassChromeBlur()
                .border(1.dp, Brush.verticalGradient(listOf(Glass.colors.rimTop, Glass.colors.rimBottom)), shape)
                .padding(6.dp),
        ) {
            items.forEach { item ->
                val selected = item.route == selectedRoute
                val interaction = remember { MutableInteractionSource() }
                val pressed by interaction.collectIsPressedAsState()
                val scale by animateFloatAsState(if (pressed) 0.92f else 1f, Motion.spring(stiffness = Spring.StiffnessMedium), label = "nav")
                val sel by animateFloatAsState(if (selected) 1f else 0f, Motion.spring(dampingRatio = 0.8f, stiffness = 500f), label = "navSel")
                Column(
                    Modifier
                        .weight(1f)
                        .graphicsLayer { scaleX = scale; scaleY = scale }
                        .clip(Glass.shapes.extraLarge)
                        .clickable(interaction, indication = null, role = Role.Tab) {
                            if (!selected) { haptics.tap(); onSelect(item.route) }
                        }
                        .testTag("tab_${item.route}")
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Box(
                            Modifier
                                .size(width = 48.dp, height = 28.dp)
                                .graphicsLayer { alpha = sel; scaleX = 0.7f + 0.3f * sel }
                                .glassSurface(Glass.shapes.pill, GlassLevel.Accent, 0.dp),
                        )
                        Icon(
                            item.icon, contentDescription = null, modifier = Modifier.size(20.dp * Tokens.ui.icon),
                            tint = if (selected) Glass.colors.onAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        item.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Accent-glass floating action button with press depth and haptics. */
@Composable
fun GlassFab(onClick: () -> Unit, modifier: Modifier = Modifier, contentDescription: String? = null, content: @Composable RowScope.() -> Unit) {
    GlassButton(
        onClick = onClick,
        modifier = modifier.then(
            if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier,
        ),
        shape = Glass.shapes.large,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        content = content,
    )
}
