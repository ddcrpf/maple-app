package com.finguard.ui.maple.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.finguard.ui.maple.theme.MapleCore
import kotlin.math.sin

/**
 * The Maple loading indicator — a single leaf gently falling, swaying, and
 * rotating, then fading and repeating. Calm and organic; replaces the default
 * CircularProgressIndicator.
 */
@Composable
fun LeafFallLoader(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    color: Color = MapleCore
) {
    val t by rememberInfiniteTransition(label = "leaffall").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1900, easing = LinearEasing), RepeatMode.Restart),
        label = "t"
    )

    Canvas(modifier = modifier.size(size)) {
        val leafW = this.size.width * 0.42f
        val leafH = this.size.height * 0.42f
        val leaf = Size(leafW, leafH)

        // Fall from top to bottom with a gentle horizontal sway.
        val travelY = this.size.height - leafH
        val y = t * travelY
        val sway = sin(t * Math.PI.toFloat() * 2f) * (this.size.width * 0.14f)
        val x = (this.size.width - leafW) / 2f + sway

        // Fade in then out across the fall.
        val alpha = (sin(t * Math.PI.toFloat()).coerceIn(0f, 1f)) * 0.9f + 0.1f
        // Rotate as it tumbles.
        val rotation = t * 200f - 100f

        rotate(rotation, pivot = Offset(x + leafW / 2f, y + leafH / 2f)) {
            drawMapleLeaf(color = color, size = leaf, topLeft = Offset(x, y), alpha = alpha)
        }
    }
}
