package com.kasho.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import com.kasho.app.ui.theme.Kasho

/** Screen background: solid base with two very soft glows (titanium + burgundy). */
@Composable
fun KashoBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val base = MaterialTheme.colorScheme.background
    val glow = Kasho.colors.backgroundGlow
    val glow2 = Kasho.colors.backgroundGlow2
    Box(
        modifier
            .fillMaxSize()
            .background(base)
            .drawBehind {
                drawCircle(
                    Brush.radialGradient(listOf(glow, Color.Transparent), center = Offset(size.width * 0.95f, 0f), radius = size.width * 0.9f),
                    radius = size.width * 0.9f,
                    center = Offset(size.width * 0.95f, 0f),
                )
                drawCircle(
                    Brush.radialGradient(listOf(glow2, Color.Transparent), center = Offset(0f, size.height * 0.55f), radius = size.width * 0.8f),
                    radius = size.width * 0.8f,
                    center = Offset(0f, size.height * 0.55f),
                )
            },
        content = content,
    )
}

/** Light "liquid glass" surface: translucent gradient fill + hairline highlight border. */
fun Modifier.glass(shape: Shape, top: Color, bottom: Color, borderTop: Color, borderBottom: Color): Modifier =
    this
        .clip(shape)
        .background(Brush.verticalGradient(listOf(top, bottom)), shape)
        .border(1.dp, Brush.verticalGradient(listOf(borderTop, borderBottom)), shape)

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: Shape = RoundedCornerShape(24.dp),
    padding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Kasho.colors
    Column(
        modifier
            .glass(shape, c.glassTop, c.glassBottom, c.glassBorderTop, c.glassBorderBottom)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(padding),
        content = content,
    )
}

/** Premium hero surface (balance card): titanium-to-burgundy gradient with a soft sheen. */
@Composable
fun HeroCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val c = Kasho.colors
    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier
            .clip(shape)
            .background(Brush.linearGradient(listOf(c.heroStart, c.heroEnd)), shape)
            .drawBehind {
                drawCircle(
                    Brush.radialGradient(
                        listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(size.width * 0.15f, 0f),
                        radius = size.width * 0.7f,
                    ),
                    radius = size.width * 0.7f,
                    center = Offset(size.width * 0.15f, 0f),
                )
            }
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.02f))), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(22.dp),
        content = content,
    )
}
