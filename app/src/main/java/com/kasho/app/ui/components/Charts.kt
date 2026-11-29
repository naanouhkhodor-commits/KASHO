package com.kasho.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kasho.app.ui.theme.Kasho
import com.kasho.app.ui.glass.glassSurface

data class BarPoint(val label: String, val income: Long, val expense: Long, val highlighted: Boolean = false)

/**
 * Paired income/expense bars. Built from layout (not raw canvas) so the order follows the
 * layout direction automatically: chronological left-to-right in English, right-to-left in Arabic.
 */
@Composable
fun IncomeExpenseBars(points: List<BarPoint>, modifier: Modifier = Modifier, chartHeight: Dp = 120.dp) {
    val max = (points.maxOfOrNull { maxOf(it.income, it.expense) } ?: 0L).coerceAtLeast(1L)
    // Grow-in is decorative: skipped in Smooth Experience and when animations are removed.
    val grow = com.kasho.app.ui.motion.Motion.prefs.decorative
    val anim = remember(points) { Animatable(if (grow) 0f else 1f) }
    LaunchedEffect(points) { if (grow) anim.animateTo(1f, tween(700)) }
    val income = com.kasho.app.ui.appearance.Tokens.section.chartIncome
    val expense = com.kasho.app.ui.appearance.Tokens.section.chartExpense
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
        points.forEach { p ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Row(
                    Modifier.height(chartHeight),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Bar(p.income.toFloat() / max * anim.value, income, p.highlighted)
                    Bar(p.expense.toFloat() / max * anim.value, expense, p.highlighted)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    p.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (p.highlighted) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun Bar(fraction: Float, color: Color, highlighted: Boolean) {
    Box(
        Modifier
            .width(10.dp)
            .fillMaxHeight(fraction.coerceIn(0.015f, 1f))
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(color.copy(alpha = if (highlighted) 1f else 0.6f), color.copy(alpha = if (highlighted) 0.7f else 0.3f)),
                ),
                RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp),
            )
            .background(
                androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.30f), Color.Transparent)),
                RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp),
            ),
    )
}

data class Slice(val value: Long, val color: Color)

@Composable
fun DonutChart(slices: List<Slice>, modifier: Modifier = Modifier, size: Dp = 150.dp, thickness: Dp = 20.dp, center: @Composable () -> Unit = {}) {
    val total = slices.sumOf { it.value }.coerceAtLeast(1L)
    val grow = com.kasho.app.ui.motion.Motion.prefs.decorative
    val anim = remember(slices) { Animatable(if (grow) 0f else 1f) }
    LaunchedEffect(slices) { if (grow) anim.animateTo(1f, tween(800)) }
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val stroke = thickness.toPx()
            val d = this.size.minDimension - stroke
            val topLeft = Offset(stroke / 2, stroke / 2)
            drawArc(track, 0f, 360f, false, topLeft, Size(d, d), style = Stroke(stroke))
            var start = -90f
            val gap = if (slices.size > 1) 2f else 0f
            slices.forEach { s ->
                val sweep = 360f * s.value / total * anim.value
                if (sweep > gap) {
                    drawArc(s.color, start + gap / 2, sweep - gap, false, topLeft, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Butt))
                }
                start += sweep
            }
        }
        // Glass hub in the middle of the ring.
        Box(
            Modifier
                .size(size - thickness * 2 - 12.dp)
                .glassSurface(androidx.compose.foundation.shape.CircleShape, com.kasho.app.ui.glass.GlassLevel.Inset, 0.dp),
        )
        center()
    }
}

@Composable
fun LegendRow(color: Color, label: String, value: String, percent: Int, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Dot(color)
        Spacer(Modifier.width(10.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1)
        Text("$percent%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(10.dp))
        Text(value, style = MaterialTheme.typography.labelLarge)
    }
}
