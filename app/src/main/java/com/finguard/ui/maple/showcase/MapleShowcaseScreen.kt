package com.finguard.ui.maple.showcase

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.finguard.ui.maple.components.LeafFallLoader
import com.finguard.ui.maple.components.LeafMark
import com.finguard.ui.maple.components.MapleButton
import com.finguard.ui.maple.components.MapleCard
import com.finguard.ui.maple.components.OrganicProgress
import com.finguard.ui.maple.theme.MapleTheme
import com.finguard.ui.maple.theme.accentForHealth
import com.finguard.ui.maple.tree.YourMaple

/**
 * Phase 0 visual language showcase — the theme, core components, and the living
 * tree in one scrollable surface so the design system can be reviewed before it's
 * replicated across screens.
 */
@Composable
fun MapleShowcaseScreen() {
    val colors = MapleTheme.colors
    val space = MapleTheme.space

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = space.lg, vertical = space.xl),
        verticalArrangement = Arrangement.spacedBy(space.xl)
    ) {
        Header()
        TreeSection()
        TypeSection()
        ColorSection()
        ComponentSection()
        Spacer(Modifier.height(space.xl))
    }
}

@Composable
private fun Header() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        LeafMark(size = 34.dp, color = MapleTheme.colors.mapleGlow)
        Spacer(Modifier.size(10.dp))
        Text("Maple", style = MapleTheme.type.h1, color = MapleTheme.colors.onCanvas)
        Spacer(Modifier.fillMaxWidth().weight(1f))
        Text("Phase 0", style = MapleTheme.type.label, color = MapleTheme.colors.mapleGlow)
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MapleTheme.type.label, color = MapleTheme.colors.onCanvasMuted)
}

@Composable
private fun TreeSection() {
    var milestone by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(MapleTheme.space.md)) {
        SectionLabel("YOUR MAPLE — FINANCIAL HEALTH AS A LIVING TREE")
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MapleTheme.space.sm)
        ) {
            TreeTile("Thriving", 0.95f, milestone, Modifier.weight(1f))
            TreeTile("Steady", 0.65f, false, Modifier.weight(1f))
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MapleTheme.space.sm)
        ) {
            TreeTile("Careful", 0.40f, false, Modifier.weight(1f))
            TreeTile("Tight", 0.15f, false, Modifier.weight(1f))
        }
        MapleButton(
            text = if (milestone) "Celebrating…" else "Trigger a milestone",
            onClick = { milestone = !milestone }
        )
    }
}

@Composable
private fun TreeTile(label: String, health: Float, milestone: Boolean, modifier: Modifier = Modifier) {
    MapleCard(modifier = modifier, contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)) {
        YourMaple(
            health = health,
            milestone = milestone,
            modifier = Modifier.fillMaxWidth().height(150.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text(label, style = MapleTheme.type.title, color = MapleTheme.colors.onCanvas)
        Text(
            "health ${(health * 100).toInt()}%",
            style = MapleTheme.type.caption,
            color = MapleTheme.colors.onCanvasMuted
        )
    }
}

@Composable
private fun TypeSection() {
    Column(verticalArrangement = Arrangement.spacedBy(MapleTheme.space.sm)) {
        SectionLabel("TYPE — FRAUNCES + INTER, NUMBERS ARE HERO")
        MapleCard {
            Text("₹417", style = MapleTheme.type.heroNumber, color = MapleTheme.colors.onCanvas)
            Text("left to spend today", style = MapleTheme.type.body, color = MapleTheme.colors.onCanvasMuted)
            Spacer(Modifier.height(12.dp))
            Text("Display 40", style = MapleTheme.type.display, color = MapleTheme.colors.onCanvas)
            Text("Heading one", style = MapleTheme.type.h1, color = MapleTheme.colors.onCanvas)
            Text("Heading two", style = MapleTheme.type.h2, color = MapleTheme.colors.onCanvas)
            Text("Title / 18", style = MapleTheme.type.title, color = MapleTheme.colors.onCanvas)
            Text(
                "Body — Saw the ₹400 last night, already sorted. Skip one delivery this week and you're back on track.",
                style = MapleTheme.type.body, color = MapleTheme.colors.onCanvasMuted
            )
            Text(
                "Firm because it cares.",
                style = MapleTheme.type.body.copy(fontStyle = FontStyle.Italic),
                color = MapleTheme.colors.mapleGlow
            )
        }
    }
}

@Composable
private fun ColorSection() {
    val c = MapleTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(MapleTheme.space.sm)) {
        SectionLabel("COLOR — BARK · MAPLE CRIMSON · SAP GREEN")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Swatch("Bark", c.bark, Modifier.weight(1f))
            Swatch("Soft", c.barkSoft, Modifier.weight(1f))
            Swatch("Crimson", c.mapleCore, Modifier.weight(1f))
            Swatch("Glow", c.mapleGlow, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Swatch("Sap", c.sapGreen, Modifier.weight(1f))
            Swatch("Bright", c.sapBright, Modifier.weight(1f))
            Swatch("Cream", c.cream, Modifier.weight(1f))
            Swatch("Caution", c.caution, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Swatch(name: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(color)
        )
        Spacer(Modifier.height(4.dp))
        Text(name, style = MapleTheme.type.caption, color = MapleTheme.colors.onCanvasMuted)
    }
}

@Composable
private fun ComponentSection() {
    Column(verticalArrangement = Arrangement.spacedBy(MapleTheme.space.md)) {
        SectionLabel("COMPONENTS")
        MapleCard {
            Text("Organic progress", style = MapleTheme.type.title, color = MapleTheme.colors.onCanvas)
            Spacer(Modifier.height(12.dp))
            OrganicProgress(progress = 0.78f, accent = accentForHealth(0.9f).leaf)
            Spacer(Modifier.height(10.dp))
            OrganicProgress(progress = 0.45f, accent = accentForHealth(0.45f).leaf)
            Spacer(Modifier.height(10.dp))
            OrganicProgress(progress = 0.18f, accent = accentForHealth(0.15f).leaf)
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MapleButton("Primary", onClick = {}, modifier = Modifier.weight(1f))
            MapleButton("Ghost", onClick = {}, ghost = true, modifier = Modifier.weight(1f))
        }
        MapleCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LeafFallLoader(size = 44.dp, color = MapleTheme.colors.mapleGlow)
                Spacer(Modifier.size(12.dp))
                Column {
                    Text("Reading your payslip…", style = MapleTheme.type.title, color = MapleTheme.colors.onCanvas)
                    Text("the leaf-fall loader", style = MapleTheme.type.caption, color = MapleTheme.colors.onCanvasMuted)
                }
            }
        }
    }
}
