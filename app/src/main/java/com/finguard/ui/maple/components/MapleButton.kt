package com.finguard.ui.maple.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text
import com.finguard.ui.maple.theme.MapleTheme

/**
 * MapleButton — primary (mapleCore fill with a soft crimson glow) and ghost
 * (hairline outline). Calm press feedback; full-width by default for the warm,
 * confident CTA feel.
 */
@Composable
fun MapleButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    ghost: Boolean = false,
    enabled: Boolean = true
) {
    val colors = MapleTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val fill = when {
        ghost -> Color.Transparent
        pressed -> colors.mapleDeep
        else -> colors.mapleCore
    }
    val contentColor = if (ghost) colors.onCanvas else colors.textPrimary
    val alpha = if (enabled) 1f else 0.4f

    var m = modifier
        .fillMaxWidth()
        .height(54.dp)
    if (!ghost) {
        m = m.shadow(
            elevation = if (pressed) 2.dp else 10.dp,
            shape = MapleTheme.shapes.md,
            ambientColor = colors.mapleCore.copy(alpha = 0.5f),
            spotColor = colors.mapleCore.copy(alpha = 0.5f)
        )
    }
    m = m.background(color = fill.copy(alpha = fill.alpha * alpha), shape = MapleTheme.shapes.md)
    if (ghost) {
        m = m.border(BorderStroke(1.dp, colors.line), MapleTheme.shapes.md)
    }
    m = m.clickable(
        interactionSource = interaction,
        indication = null,
        enabled = enabled,
        onClick = onClick
    )

    Box(modifier = m, contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = MapleTheme.type.title,
            color = contentColor.copy(alpha = alpha),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
    }
}
