package com.finguard.ui.maple.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing

/**
 * Calm, organic motion — "breathing, not buzzing." Durations 350–700ms, ease-out.
 * Screens read these instead of hardcoding numbers so the feel stays consistent.
 */
object MapleMotion {
    const val quick = 350
    const val standard = 500
    const val slow = 700
    /** Ambient loops (idle tree sway, waveform). */
    const val ambient = 4200

    /** Gentle ease-out — most entrances and settles. */
    val easeOut: Easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    /** Soft spring-like overshoot — milestones, verdict cards. */
    val gentleOvershoot: Easing = CubicBezierEasing(0.34f, 1.4f, 0.64f, 1f)
    /** Symmetric ease for ambient breathing loops. */
    val breathe: Easing = CubicBezierEasing(0.4f, 0f, 0.6f, 1f)
}
