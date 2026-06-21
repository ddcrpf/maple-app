package com.finguard.ui.maple.tree

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import com.finguard.ui.maple.components.drawMapleLeaf
import com.finguard.ui.maple.theme.Bark
import com.finguard.ui.maple.theme.BarkLine
import com.finguard.ui.maple.theme.MapleDeep
import com.finguard.ui.maple.theme.MapleGlow
import com.finguard.ui.maple.theme.MapleMotion
import com.finguard.ui.maple.theme.SapBright
import com.finguard.ui.maple.theme.SeasonAccent
import com.finguard.ui.maple.theme.accentForHealth
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// Fallen-leaf tones — autumnal, deeper than the live canopy.
private val Auburn = Color(0xFF7A3B22)
private val FallenGold = Color(0xFF9A6A2E)

/**
 * "Your Maple" — the soul of the app. A living maple tree that encodes financial
 * health: a full, layered canopy when healthy; sparse and autumnal (never dead)
 * when tight. The branch structure is dendritic on purpose — looked at closely it
 * reads as a second brain.
 *
 * @param health 0..1 financial health. Drives canopy fullness, leaf color/season,
 *   and droop. @param milestone toggle true to celebrate (unfurl + seed confetti).
 */
@Composable
fun YourMaple(
    health: Float,
    modifier: Modifier = Modifier,
    seed: Int = 42,
    animate: Boolean = true,
    milestone: Boolean = false
) {
    val h = health.coerceIn(0f, 1f)
    val accent = accentForHealth(h)

    val transition = rememberInfiniteTransition(label = "tree")
    val swayPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            tween(MapleMotion.ambient, easing = MapleMotion.breathe), RepeatMode.Restart
        ),
        label = "sway"
    )
    val fallPhase by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(5200), RepeatMode.Restart),
        label = "fall"
    )

    val burst by animateFloatAsState(
        targetValue = if (milestone) 1f else 0f,
        animationSpec = tween(MapleMotion.slow, easing = MapleMotion.gentleOvershoot),
        label = "burst"
    )

    Spacer(
        modifier = modifier.drawWithCache {
            // Built once per size / health change — not per frame.
            val tree = buildTree(size.width, size.height, h, seed)
            val base = Offset(size.width / 2f, size.height * 0.98f)
            onDrawBehind {
                val swayDeg = if (animate) sin(swayPhase) * (1.4f + h * 0.9f) else 0f

                val glowStrength = (h * 0.7f + burst * 0.5f).coerceIn(0f, 1f)
                if (glowStrength > 0.05f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accent.glow.copy(alpha = 0.5f * glowStrength), Color.Transparent),
                            center = tree.canopyCenter,
                            radius = size.minDimension * 0.5f
                        ),
                        radius = size.minDimension * 0.5f,
                        center = tree.canopyCenter
                    )
                }

                rotate(degrees = swayDeg, pivot = base) {
                    drawBranches(tree)
                    drawCanopy(tree, h, accent, burst)
                }

                // Fallen leaves rest on the ground — not affected by the sway.
                drawFallenPile(tree)
                drawFallingLeaves(tree, h, accent, fallPhase, animate)
                if (burst > 0.02f) drawSeedConfetti(tree.canopyCenter, size, burst)
            }
        }
    )
}

// ---- geometry -------------------------------------------------------------

private class Seg(val a: Offset, val b: Offset, val depth: Int, val width: Float)
private class LeafInstance(
    val pos: Offset,
    val sizeScale: Float,
    val rot: Float,
    val colorMix: Float,
    val back: Boolean,
    val order: Float
)
private class FallenLeaf(
    val pos: Offset,
    val sizeScale: Float,
    val rot: Float,
    val colorPick: Int
)
private class Tree(
    val segs: List<Seg>,
    val leaves: List<LeafInstance>,
    val fallen: List<FallenLeaf>,
    val anchors: List<Offset>,
    val canopyCenter: Offset,
    val leafBase: Float,
    val maxDepth: Int
)

private const val MAX_DEPTH = 5
private const val MAX_PILE = 80

private fun buildTree(w: Float, hpx: Float, health: Float, seed: Int): Tree {
    val rnd = Random(seed)
    val segs = ArrayList<Seg>()
    val anchors = ArrayList<Offset>()
    val baseX = w / 2f
    val baseY = hpx * 0.98f
    val trunkLen = hpx * 0.22f
    val trunkTop = Offset(baseX, baseY - trunkLen)
    segs.add(Seg(Offset(baseX, baseY), trunkTop, 0, w * 0.055f))

    fun grow(origin: Offset, angle: Float, length: Float, depth: Int, width: Float) {
        val ex = origin.x + cos(angle) * length
        val ey = origin.y + sin(angle) * length
        val droopY = (1f - health) * depth * (hpx * 0.012f)
        val end = Offset(ex, ey + droopY)
        segs.add(Seg(origin, end, depth, width))

        // Anchors across the outer half of the tree, so foliage clusters densely.
        if (depth >= 2) anchors.add(end)
        if (depth >= MAX_DEPTH) return

        val children = if (depth < 2) 3 else 2
        for (i in 0 until children) {
            val spread = 0.55f + rnd.nextFloat() * 0.45f
            val offset = (i - (children - 1) / 2f) * spread
            val jitter = (rnd.nextFloat() - 0.5f) * 0.25f
            val childAngle = angle + offset + jitter
            val childLen = length * (0.68f + rnd.nextFloat() * 0.12f)
            grow(end, childAngle, childLen, depth + 1, width * 0.7f)
        }
    }

    grow(trunkTop, (-Math.PI / 2).toFloat(), trunkLen * 0.95f, 1, w * 0.05f)

    val leafBase = minOf(w, hpx) * 0.060f

    // A dense cluster of leaves around every anchor → a real, full canopy. Fullness
    // comes from the overlapping leaves themselves (back layer forms the mass),
    // never from a backing shape.
    val leaves = ArrayList<LeafInstance>()
    val perCluster = 8
    anchors.forEach { a ->
        for (j in 0 until perCluster) {
            val ang = rnd.nextFloat() * 2f * Math.PI.toFloat()
            val dist = rnd.nextFloat() * leafBase * 1.6f
            val pos = Offset(a.x + cos(ang) * dist, a.y + sin(ang) * dist * 0.95f)
            leaves.add(
                LeafInstance(
                    pos = pos,
                    sizeScale = 0.6f + rnd.nextFloat() * 0.55f,
                    rot = rnd.nextFloat() * 360f,
                    colorMix = rnd.nextFloat(),
                    back = j < perCluster / 2,
                    order = rnd.nextFloat()
                )
            )
        }
    }

    // Fallen pile at the base — grows as health drops. A mound: taller near center.
    val fallen = ArrayList<FallenLeaf>()
    val pileCount = ((1f - health) * MAX_PILE).toInt()
    for (k in 0 until pileCount) {
        val tri = rnd.nextFloat() + rnd.nextFloat() - 1f // triangular, centered 0
        val gx = baseX + tri * (w * 0.36f)
        val heightHere = 1f - abs(tri)                   // mound higher near the middle
        val lift = rnd.nextFloat() * heightHere * (hpx * 0.11f)
        val py = baseY - lift
        fallen.add(
            FallenLeaf(
                pos = Offset(gx, py),
                sizeScale = 0.7f + rnd.nextFloat() * 0.45f,
                rot = rnd.nextFloat() * 360f,
                colorPick = rnd.nextInt(3)
            )
        )
    }
    fallen.sortBy { it.pos.y } // draw back-to-front so the mound stacks naturally

    val cc = if (anchors.isEmpty()) trunkTop else Offset(
        anchors.map { it.x }.average().toFloat(),
        anchors.map { it.y }.average().toFloat()
    )
    return Tree(segs, leaves, fallen, anchors, cc, leafBase, MAX_DEPTH)
}

// ---- drawing --------------------------------------------------------------

private fun DrawScope.drawBranches(tree: Tree) {
    tree.segs.sortedBy { it.depth }.forEach { s ->
        val c = lerp(Bark, BarkLine, (s.depth.toFloat() / tree.maxDepth))
        drawLine(
            color = c,
            start = s.a,
            end = s.b,
            strokeWidth = s.width.coerceAtLeast(1.5f),
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawCanopy(tree: Tree, health: Float, accent: SeasonAccent, burst: Float) {
    val visibleFrac = (0.45f + health * 0.55f).coerceIn(0f, 1f)
    val pop = 1f + burst * 0.16f
    val shown = tree.leaves.filter { it.order <= visibleFrac }

    // The canopy mass is the overlapping leaves themselves — no backing shape.
    // Back layer: larger, darker, fully opaque → forms a solid silhouette.
    // Front layer: crisper, brighter → reads as individual leaves catching light.
    drawLeafLayer(shown.filter { it.back }, tree.leafBase * 1.2f * pop, accent, frontBias = 0f, alpha = 1f)
    drawLeafLayer(shown.filter { !it.back }, tree.leafBase * pop, accent, frontBias = 1f, alpha = 1f)
}

private fun DrawScope.drawLeafLayer(
    leaves: List<LeafInstance>, baseSize: Float, accent: SeasonAccent, frontBias: Float, alpha: Float
) {
    leaves.forEach { leaf ->
        val mix = (leaf.colorMix * 0.6f + frontBias * 0.4f).coerceIn(0f, 1f)
        val color = lerp(accent.leafDeep, accent.leaf, mix)
        val sz = baseSize * leaf.sizeScale
        rotate(leaf.rot, pivot = leaf.pos) {
            drawMapleLeaf(
                color = color,
                size = Size(sz, sz),
                topLeft = Offset(leaf.pos.x - sz / 2f, leaf.pos.y - sz / 2f),
                alpha = alpha
            )
        }
    }
}

private fun DrawScope.drawFallenPile(tree: Tree) {
    tree.fallen.forEach { f ->
        val color = when (f.colorPick) {
            0 -> MapleDeep
            1 -> Auburn
            else -> FallenGold
        }
        val w = tree.leafBase * f.sizeScale
        val h = w * 0.6f // squashed — leaves lying flat on the ground
        rotate(f.rot, pivot = f.pos) {
            drawMapleLeaf(
                color = color,
                size = Size(w, h),
                topLeft = Offset(f.pos.x - w / 2f, f.pos.y - h / 2f),
                alpha = 0.95f
            )
        }
    }
}

private fun DrawScope.drawFallingLeaves(
    tree: Tree, health: Float, accent: SeasonAccent, phase: Float, animate: Boolean
) {
    if (!animate) return
    val count = ((1f - health) * 5f).toInt()
    if (count <= 0) return
    val leafSize = tree.leafBase
    for (i in 0 until count) {
        val offset = i / count.toFloat()
        val t = (phase + offset) % 1f
        val startX = size.width * (0.3f + 0.4f * ((i * 37 % 100) / 100f))
        val x = startX + sin((t * 4f + i) * Math.PI).toFloat() * (size.width * 0.08f)
        val y = tree.canopyCenter.y + t * (size.height - tree.canopyCenter.y) * 0.95f
        val alpha = (sin(t * Math.PI).toFloat()).coerceIn(0f, 1f) * 0.8f
        rotate(t * 240f, pivot = Offset(x, y)) {
            drawMapleLeaf(
                color = accent.leafDeep,
                size = Size(leafSize, leafSize),
                topLeft = Offset(x - leafSize / 2f, y - leafSize / 2f),
                alpha = alpha
            )
        }
    }
}

private fun DrawScope.drawSeedConfetti(center: Offset, size: Size, burst: Float) {
    val n = 10
    val maxRadius = size.minDimension * 0.38f
    val alpha = (1f - burst).coerceAtLeast(0f)
    for (i in 0 until n) {
        // Stagger each seed slightly so the burst feels organic, not mechanical.
        val stagger = (i * 0.07f).coerceAtMost(0.35f)
        val progress = ((burst - stagger) / (1f - stagger)).coerceIn(0f, 1f)
        val a = (i / n.toFloat()) * 2f * Math.PI.toFloat()
        val radius = maxRadius * progress
        val pos = Offset(center.x + cos(a) * radius, center.y + sin(a) * radius * 0.75f)

        // Wing length shrinks slightly as burst completes for a natural arc feel.
        val wingLen = size.minDimension * 0.058f * (1f - progress * 0.25f)
        val wingWidth = wingLen * 0.38f

        // Alternate between sapBright and mapleGlow.
        val wingColor = if (i % 2 == 0) SapBright else MapleGlow
        val nucleusColor = if (i % 2 == 0) MapleGlow else SapBright

        rotate(Math.toDegrees(a.toDouble()).toFloat() + 90f, pivot = pos) {
            // Elongated wing — the samara (helicopter seed) shape.
            drawOval(
                color = wingColor.copy(alpha = alpha * 0.92f),
                topLeft = Offset(pos.x - wingWidth / 2f, pos.y - wingLen / 2f),
                size = Size(wingWidth, wingLen)
            )
            // Nucleus at the base of the wing.
            drawCircle(
                color = nucleusColor.copy(alpha = alpha * 0.98f),
                radius = wingWidth * 0.55f,
                center = Offset(pos.x, pos.y + wingLen * 0.35f)
            )
        }
    }
}
