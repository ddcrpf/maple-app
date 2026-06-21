package com.finguard.ui.maple.showcase

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.finguard.ui.maple.theme.MapleTheme

/**
 * Standalone launcher for the Phase 0 design-system showcase. Lives alongside the
 * main app (separate icon) so the visual language can be reviewed on-device
 * without disturbing the working FinGuard flow. Removed once Maple screens land.
 */
class MapleShowcaseActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MapleTheme(darkTheme = true) {
                MapleShowcaseScreen()
            }
        }
    }
}
