package com.finguard.ui.maple.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlin.random.Random

/**
 * A barely-there bark/paper grain — the premium touch on dark surfaces. Draws a
 * field of tiny low-opacity specks (<=4% opacity), deterministically seeded so it
 * doesn't shimmer on recomposition. Cheap: points are computed once per size.
 */
fun Modifier.barkGrain(
    density: Int = 1400,
    maxAlpha: Float = 0.04f,
    seed: Int = 7
): Modifier = this.drawWithCache {
    val rnd = Random(seed)
    val count = (density * (size.width * size.height) / (1080f * 1920f)).toInt().coerceIn(120, 4000)
    val specks = Array(count) {
        Triple(
            Offset(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height),
            rnd.nextFloat() * 1.1f + 0.3f,
            rnd.nextFloat() * maxAlpha
        )
    }
    onDrawWithContent {
        drawContent()
        specks.forEach { (pos, radius, alpha) ->
            drawCircle(color = Color.White, radius = radius, center = pos, alpha = alpha)
        }
    }
}
