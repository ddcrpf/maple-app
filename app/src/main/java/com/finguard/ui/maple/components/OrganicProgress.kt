package com.finguard.ui.maple.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.finguard.ui.maple.theme.MapleMotion
import com.finguard.ui.maple.theme.MapleTheme
import kotlin.math.sin

/**
 * Organic progress — a capsule "sap fill" with a gently breathing leading edge,
 * not a default LinearProgressIndicator. [progress] is 0..1; [accent] is the
 * season color so it reads as the tree's life filling.
 */
@Composable
fun OrganicProgress(
    progress: Float,
    accent: Color,
    modifier: Modifier = Modifier,
    height: Dp = 14.dp,
    animateEdge: Boolean = true
) {
    val colors = MapleTheme.colors
    val p = progress.coerceIn(0f, 1f)

    val phase by rememberInfiniteTransition(label = "sap").animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            tween(MapleMotion.ambient, easing = MapleMotion.breathe),
            RepeatMode.Restart
        ),
        label = "phase"
    )

    Canvas(modifier = modifier.fillMaxWidth().height(height)) {
        val h = size.height
        val r = h / 2f

        drawCapsule(0f, size.width, h, colors.line.copy(alpha = 0.6f))
        if (p <= 0f) return@Canvas

        val baseW = (size.width * p).coerceAtLeast(h)
        val wobble = if (animateEdge) sin(phase) * (h * 0.18f) else 0f
        val fillW = (baseW + wobble).coerceIn(h, size.width)

        drawPath(
            path = Path().apply {
                addRoundRect(RoundRect(0f, 0f, fillW, h, r, r))
            },
            brush = Brush.horizontalGradient(
                colors = listOf(accent.copy(alpha = 0.85f), accent),
                startX = 0f, endX = fillW
            )
        )
        drawCircle(
            color = accent.copy(alpha = 0.35f),
            radius = r * 1.6f,
            center = Offset(fillW - r, h / 2f)
        )
    }
}

private fun DrawScope.drawCapsule(left: Float, right: Float, height: Float, color: Color) {
    val r = height / 2f
    drawPath(
        Path().apply { addRoundRect(RoundRect(left, 0f, right, height, r, r)) },
        color = color
    )
}
