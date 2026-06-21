package com.finguard.ui.maple.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * The seasonal accent system: a single financial-health value (0..1) maps to a
 * [Season] that tints the tree and secondary accents. Gentle, never garish, never
 * shaming — "tight" is autumnal, not dead.
 */
enum class Season { Thriving, Steady, Careful, Tight }

@Immutable
data class SeasonAccent(
    val season: Season,
    /** Dominant leaf/canopy color. */
    val leaf: Color,
    /** Secondary leaf tone for depth. */
    val leafDeep: Color,
    /** Accent used for highlights/labels in this season. */
    val accent: Color,
    /** Soft glow tint. */
    val glow: Color
)

// "Careful" gold — warm and golden, deliberately NOT brand orange.
private val CarefulGold = Color(0xFFC99A3E)
private val CarefulGoldDeep = Color(0xFF9C7A2E)

fun seasonForHealth(health: Float): Season = when {
    health >= 0.8f -> Season.Thriving
    health >= 0.5f -> Season.Steady
    health >= 0.3f -> Season.Careful
    else -> Season.Tight
}

fun accentForSeason(season: Season): SeasonAccent = when (season) {
    Season.Thriving -> SeasonAccent(
        season = season,
        leaf = SapBright,
        leafDeep = SapGreen,
        accent = SapBright,
        glow = SapBright.copy(alpha = 0.30f)
    )
    Season.Steady -> SeasonAccent(
        season = season,
        leaf = SapGreen,
        leafDeep = SapDeep,
        accent = SapGreen,
        glow = SapGreen.copy(alpha = 0.22f)
    )
    Season.Careful -> SeasonAccent(
        season = season,
        leaf = CarefulGold,
        leafDeep = CarefulGoldDeep,
        accent = CarefulGold,
        glow = CarefulGold.copy(alpha = 0.22f)
    )
    Season.Tight -> SeasonAccent(
        season = season,
        leaf = MapleGlow,
        leafDeep = MapleDeep,
        accent = MapleGlow,
        glow = MapleDeep.copy(alpha = 0.24f)
    )
}

fun accentForHealth(health: Float): SeasonAccent =
    accentForSeason(seasonForHealth(health))
