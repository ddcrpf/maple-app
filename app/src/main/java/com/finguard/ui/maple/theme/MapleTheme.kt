package com.finguard.ui.maple.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember

/**
 * MapleTheme — the design-system entry point. Provides Maple color/type/shape/
 * spacing tokens through CompositionLocals, and keeps a minimal Material3 theme
 * underneath (mapped to Maple colors) so Material components don't look default.
 *
 * Access tokens anywhere via `MapleTheme.colors`, `MapleTheme.type`,
 * `MapleTheme.shapes`, `MapleTheme.space`.
 */
@Composable
fun MapleTheme(
    darkTheme: Boolean? = null,    // null = follow system
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = darkTheme ?: systemDark
    val colors = if (useDark) MapleDarkColors else MapleLightColors

    val materialColors = remember(colors) {
        if (useDark) {
            darkColorScheme(
                primary = colors.mapleCore,
                onPrimary = colors.textPrimary,
                secondary = colors.sapGreen,
                background = colors.canvas,
                onBackground = colors.onCanvas,
                surface = colors.surface,
                onSurface = colors.onCanvas,
                error = colors.caution
            )
        } else {
            lightColorScheme(
                primary = colors.mapleCore,
                onPrimary = colors.cream,
                secondary = colors.sapGreen,
                background = colors.canvas,
                onBackground = colors.onCanvas,
                surface = colors.surface,
                onSurface = colors.onCanvas,
                error = colors.caution
            )
        }
    }

    CompositionLocalProvider(
        LocalMapleColors provides colors,
        LocalMapleTypography provides MapleType,
        LocalMapleShapes provides MapleShape,
        LocalMapleSpacing provides MapleSpace,
        LocalContentColor provides colors.onCanvas
    ) {
        MaterialTheme(
            colorScheme = materialColors,
            typography = Typography()
        ) {
            content()
        }
    }
}

object MapleTheme {
    val colors: MapleColors
        @Composable @ReadOnlyComposable get() = LocalMapleColors.current
    val type: MapleTypography
        @Composable @ReadOnlyComposable get() = LocalMapleTypography.current
    val shapes: MapleShapes
        @Composable @ReadOnlyComposable get() = LocalMapleShapes.current
    val space: MapleSpacing
        @Composable @ReadOnlyComposable get() = LocalMapleSpacing.current
}
