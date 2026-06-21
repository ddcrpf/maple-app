package com.finguard.ui.maple.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Maple's color system. Dark-first, warm, autumnal — never beige-washed, never orange.
 * Exposed through [LocalMapleColors] and accessed via `MapleTheme.colors`.
 */

// CANVAS (Bark)
val BarkDeep = Color(0xFF16110D)
val Bark = Color(0xFF1E1813)
val BarkSoft = Color(0xFF2A211A)
val BarkLine = Color(0xFF3A2F26)

// SIGNATURE (Maple Crimson / Garnet)
val MapleCore = Color(0xFF9E2B25)
val MapleDeep = Color(0xFF6F1D1B)
val MapleGlow = Color(0xFFC4453C)

// GROWTH (Sap Green)
val SapGreen = Color(0xFF3E8E5A)
val SapBright = Color(0xFF5CB979)
val SapDeep = Color(0xFF2C6B42)

// LIGHT SURFACES (Cream / Parchment)
val Cream = Color(0xFFFBF7F0)
val Parchment = Color(0xFFF0E9DD)
val InkOnCream = Color(0xFF221C16)

// TEXT (on dark)
val TextPrimary = Color(0xFFF4ECE1)
val TextSecondary = Color(0xFFC9BBA9)
val TextMuted = Color(0xFF8A7B6A)

// SIGNALS
val Caution = Color(0xFFC75B3F)
val InfoSlate = Color(0xFF5A7894)

// LIGHT MODE — Sunny Park palette
val SunCanvas = Color(0xFFFFFCF4)      // warm parchment white, morning sunlight
val SunSurface = Color(0xFFFFF3D8)     // golden cream, sunlit surface
val SunSoft = Color(0xFFFDE8B0)        // warm honey card background
val SunLine = Color(0xFFEACC78)        // golden amber border
val SunText = Color(0xFF1A1008)        // deep warm brown, near-black
val SunTextMuted = Color(0xFF6A4825)   // warm chestnut brown
val SunTextFaint = Color(0xFFA07848)   // golden-brown muted text
val SunGreen = Color(0xFF2D7235)       // park grass green
val SunGreenBright = Color(0xFF43A050) // bright spring leaf green
val SunMapleRed = Color(0xFFA42C16)    // maple leaf red (deeper for light bg contrast)
val SunMapleGlow = Color(0xFFCB4520)   // maple orange-red glow
val SunCaution = Color(0xFFC05010)     // warm amber-orange caution
val SunInfoSlate = Color(0xFF2B5F96)   // sky blue (looking up through maple leaves)

@Immutable
data class MapleColors(
    val barkDeep: Color,
    val bark: Color,
    val barkSoft: Color,
    val barkLine: Color,
    val mapleCore: Color,
    val mapleDeep: Color,
    val mapleGlow: Color,
    val sapGreen: Color,
    val sapBright: Color,
    val sapDeep: Color,
    val cream: Color,
    val parchment: Color,
    val inkOnCream: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val caution: Color,
    val infoSlate: Color,
    val isDark: Boolean,
    /** Primary background for the active mode. */
    val canvas: Color,
    /** Elevated surface for the active mode. */
    val surface: Color,
    /** Hairline divider for the active mode. */
    val line: Color,
    /** Primary text for the active mode. */
    val onCanvas: Color,
    /** Secondary text for the active mode. */
    val onCanvasMuted: Color
)

val MapleDarkColors = MapleColors(
    barkDeep = BarkDeep,
    bark = Bark,
    barkSoft = BarkSoft,
    barkLine = BarkLine,
    mapleCore = MapleCore,
    mapleDeep = MapleDeep,
    mapleGlow = MapleGlow,
    sapGreen = SapGreen,
    sapBright = SapBright,
    sapDeep = SapDeep,
    cream = Cream,
    parchment = Parchment,
    inkOnCream = InkOnCream,
    textPrimary = TextPrimary,
    textSecondary = TextSecondary,
    textMuted = TextMuted,
    caution = Caution,
    infoSlate = InfoSlate,
    isDark = true,
    canvas = Bark,
    surface = BarkSoft,
    line = BarkLine,
    onCanvas = TextPrimary,
    onCanvasMuted = TextSecondary
)

val MapleLightColors = MapleColors(
    // Warm surfaces — golden honey tones
    barkDeep = SunCanvas,
    bark = SunCanvas,
    barkSoft = SunSoft,
    barkLine = SunLine,
    // Maple brand (kept intentionally vivid — it IS the maple)
    mapleCore = SunMapleRed,
    mapleDeep = Color(0xFF7A1E10),
    mapleGlow = SunMapleGlow,
    // Growth greens — park / spring
    sapGreen = SunGreen,
    sapBright = SunGreenBright,
    sapDeep = Color(0xFF1E5228),
    // Inherited light surfaces
    cream = Cream,
    parchment = Parchment,
    inkOnCream = InkOnCream,
    // Text
    textPrimary = SunText,
    textSecondary = SunTextMuted,
    textMuted = SunTextFaint,
    // Signals
    caution = SunCaution,
    infoSlate = SunInfoSlate,
    isDark = false,
    // Semantic aliases
    canvas = SunCanvas,
    surface = SunSurface,
    line = SunLine,
    onCanvas = SunText,
    onCanvasMuted = SunTextMuted
)

val LocalMapleColors = staticCompositionLocalOf { MapleDarkColors }
