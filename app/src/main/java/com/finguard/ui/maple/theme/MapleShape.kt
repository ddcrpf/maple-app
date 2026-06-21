package com.finguard.ui.maple.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Organic, slightly-soft corners (leaf-edge feel, not hard geometric) and an 8pt
 * spacing scale with generous whitespace to reduce financial stress.
 */

@Immutable
data class MapleShapes(
    val sm: RoundedCornerShape = RoundedCornerShape(10.dp),
    val md: RoundedCornerShape = RoundedCornerShape(16.dp),
    val lg: RoundedCornerShape = RoundedCornerShape(22.dp),
    val xl: RoundedCornerShape = RoundedCornerShape(28.dp)
)

val MapleShape = MapleShapes()

@Immutable
data class MapleSpacing(
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 24.dp,
    val xl: Dp = 32.dp,
    val xxl: Dp = 48.dp
)

val MapleSpace = MapleSpacing()

val LocalMapleShapes = staticCompositionLocalOf { MapleShape }
val LocalMapleSpacing = staticCompositionLocalOf { MapleSpace }
