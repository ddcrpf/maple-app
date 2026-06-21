package com.finguard.ui.maple.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.finguard.ui.maple.theme.MapleCore

/**
 * The Maple leaf mark — a single-color geometric maple leaf. Reused as logo,
 * faint watermark, the tree's growth unit, and the loading indicator.
 *
 * Vertices are normalized (0..1, y-down, tip at top, stem at bottom) and mirrored
 * for symmetry, so the shape scales cleanly to any size.
 */
private val LEAF_POINTS: List<Offset> = listOf(
    Offset(0.50f, 0.03f), // top tip
    Offset(0.55f, 0.22f),
    Offset(0.72f, 0.17f), // upper-right point
    Offset(0.66f, 0.33f),
    Offset(0.92f, 0.40f), // mid-right point
    Offset(0.74f, 0.47f),
    Offset(0.84f, 0.66f), // lower-right point
    Offset(0.62f, 0.60f),
    Offset(0.60f, 0.82f), // base-right
    Offset(0.53f, 0.78f),
    Offset(0.53f, 0.97f), // stem bottom-right
    Offset(0.47f, 0.97f), // stem bottom-left
    Offset(0.47f, 0.78f),
    Offset(0.40f, 0.82f), // base-left
    Offset(0.38f, 0.60f),
    Offset(0.16f, 0.66f), // lower-left point
    Offset(0.26f, 0.47f),
    Offset(0.08f, 0.40f), // mid-left point
    Offset(0.34f, 0.33f),
    Offset(0.28f, 0.17f), // upper-left point
    Offset(0.45f, 0.22f)
)

/** Builds the leaf [Path] sized to [size], offset by [topLeft]. */
fun mapleLeafPath(size: Size, topLeft: Offset = Offset.Zero): Path {
    val path = Path()
    LEAF_POINTS.forEachIndexed { i, p ->
        val x = topLeft.x + p.x * size.width
        val y = topLeft.y + p.y * size.height
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

/** Draws the leaf within [DrawScope] — convenient for the tree and loaders. */
fun DrawScope.drawMapleLeaf(
    color: Color,
    size: Size,
    topLeft: Offset = Offset.Zero,
    alpha: Float = 1f
) {
    drawPath(path = mapleLeafPath(size, topLeft), color = color, alpha = alpha)
}

@Composable
fun LeafMark(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    color: Color = MapleCore
) {
    Canvas(modifier = modifier.size(size)) {
        drawMapleLeaf(color = color, size = this.size)
    }
}
