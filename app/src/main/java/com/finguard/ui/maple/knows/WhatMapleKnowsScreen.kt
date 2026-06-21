package com.finguard.ui.maple.knows

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.finguard.ui.maple.components.MapleCard
import com.finguard.ui.maple.theme.MapleTheme

@Composable
fun WhatMapleKnowsScreen(
    navController: NavController,
    viewModel: WhatMapleKnowsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val colors = MapleTheme.colors
    val space = MapleTheme.space

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = space.lg)
    ) {
        Spacer(Modifier.height(space.xl))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(space.sm)
        ) {
            IconButton(
                onClick = { navController.popBackStack() },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = colors.onCanvas
                )
            }
            Text(
                "Maple ko kya pata hai",
                style = MapleTheme.type.h2,
                color = colors.onCanvas
            )
        }

        Spacer(Modifier.height(space.lg))

        MapleCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                "Yeh sab Maple ne tumhare patterns se seekha — spending, habits, priorities. Kuch galat lage toh edit ya forget kar sakte ho.",
                style = MapleTheme.type.body.copy(fontStyle = FontStyle.Italic),
                color = colors.onCanvasMuted
            )
        }

        Spacer(Modifier.height(space.lg))

        if (state.insights.isEmpty() && !state.isLoading) {
            Text(
                "Abhi Maple ne kuch learn nahi kiya. Thoda use karo, Maple seekhta jayega.",
                style = MapleTheme.type.body.copy(fontStyle = FontStyle.Italic),
                color = colors.onCanvasMuted
            )
        } else {
            state.insights.forEach { insight ->
                InsightCard(
                    insight = insight,
                    onForget = { viewModel.forgetInsight(insight.id) }
                )
                Spacer(Modifier.height(space.md))
            }
        }

        Spacer(Modifier.height(space.xxl))
    }
}

@Composable
private fun InsightCard(
    insight: PersonaInsight,
    onForget: () -> Unit
) {
    val colors = MapleTheme.colors
    val accentColor = categoryAccent(insight.category)

    MapleCard(modifier = Modifier.fillMaxWidth()) {
        Text(insight.category.uppercase(), style = MapleTheme.type.label, color = accentColor)
        Spacer(Modifier.height(6.dp))
        Text(insight.insight, style = MapleTheme.type.title, color = colors.onCanvas)
        Spacer(Modifier.height(4.dp))
        Text(insight.howLearned, style = MapleTheme.type.caption, color = colors.onCanvasMuted)
        if (insight.canEdit) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                InsightChip(label = "Forget", onClick = onForget)
            }
        }
    }
}

@Composable
private fun InsightChip(label: String, onClick: () -> Unit) {
    val colors = MapleTheme.colors
    Box(
        modifier = Modifier
            .border(0.5.dp, colors.barkLine, MapleTheme.shapes.sm)
            .background(colors.barkSoft, MapleTheme.shapes.sm)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MapleTheme.type.caption, color = colors.onCanvasMuted)
    }
}

@Composable
private fun categoryAccent(category: String): Color {
    val colors = MapleTheme.colors
    return when (category) {
        "Spending Pattern" -> colors.mapleGlow
        "Habit" -> colors.sapBright
        "Priority" -> colors.infoSlate
        else -> colors.onCanvasMuted
    }
}
