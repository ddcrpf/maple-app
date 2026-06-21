package com.finguard.ui.maple.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.finguard.ui.maple.theme.MapleTheme

/** Warm-tinted soft shadow: rgba(22,17,13,0.35). */
private val WarmShadow = Color(0x59160F0D)

/**
 * MapleCard — barkSoft fill, lg radius, warm soft shadow (no hard border for
 * elevation), an optional barkLine hairline, and the faint bark grain on dark.
 */
@Composable
fun MapleCard(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = MapleTheme.shapes.lg,
    hairline: Boolean = true,
    grain: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MapleTheme.colors
    var m = modifier
        .shadow(elevation = 16.dp, shape = shape, ambientColor = WarmShadow, spotColor = WarmShadow)
        .background(color = colors.surface, shape = shape)
    if (grain && colors.isDark) m = m.barkGrain()
    if (hairline) m = m.border(0.5.dp, colors.line, shape)

    Column(modifier = m.padding(contentPadding), content = content)
}
