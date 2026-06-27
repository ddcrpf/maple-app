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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.finguard.data.mind.MindFact
import com.finguard.data.mind.MindFactSource
import com.finguard.data.mind.MindFactType
import com.finguard.ui.maple.components.MapleCard
import com.finguard.ui.maple.theme.MapleTheme
import kotlin.math.roundToInt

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
                "What your responsible self knows",
                style = MapleTheme.type.h2,
                color = colors.onCanvas
            )
        }

        Spacer(Modifier.height(space.lg))

        MapleCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                "Maple builds a model of you from your patterns. You can correct, confirm, or remove anything that feels wrong.",
                style = MapleTheme.type.body.copy(fontStyle = FontStyle.Italic),
                color = colors.onCanvasMuted
            )
        }

        Spacer(Modifier.height(space.lg))

        if (state.facts.isEmpty() && !state.isLoading) {
            Text(
                "No patterns learned yet. Use Maple for a while and it will start to understand you.",
                style = MapleTheme.type.body.copy(fontStyle = FontStyle.Italic),
                color = colors.onCanvasMuted
            )
        } else {
            state.facts.forEach { fact ->
                MindFactCard(
                    fact = fact,
                    isEditing = state.editingFactId == fact.id,
                    onStartEdit = { viewModel.startEditing(fact.id) },
                    onCancelEdit = { viewModel.cancelEditing() },
                    onCorrect = { newStatement -> viewModel.correctFact(fact.id, newStatement) },
                    onConfirm = { viewModel.confirmFact(fact.id) },
                    onForget = { viewModel.forgetFact(fact.id) }
                )
                Spacer(Modifier.height(space.md))
            }
        }

        Spacer(Modifier.height(space.xxl))
    }
}

@Composable
private fun MindFactCard(
    fact: MindFact,
    isEditing: Boolean,
    onStartEdit: () -> Unit,
    onCancelEdit: () -> Unit,
    onCorrect: (String) -> Unit,
    onConfirm: () -> Unit,
    onForget: () -> Unit
) {
    val colors = MapleTheme.colors
    val accentColor = typeAccent(fact.type)
    val confidencePct = (fact.confidence * 100).roundToInt()
    var editText by remember(fact.id) { mutableStateOf(fact.statement) }

    MapleCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                fact.type.name.lowercase().replaceFirstChar { it.uppercase() },
                style = MapleTheme.type.label,
                color = accentColor
            )
            Text(
                "$confidencePct% sure",
                style = MapleTheme.type.caption,
                color = colors.onCanvasMuted
            )
        }

        Spacer(Modifier.height(6.dp))

        if (isEditing) {
            OutlinedTextField(
                value = editText,
                onValueChange = { editText = it },
                modifier = Modifier.fillMaxWidth(),
                textStyle = MapleTheme.type.body,
                singleLine = false
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                FactChip(label = "Cancel", onClick = onCancelEdit)
                FactChip(label = "Save", onClick = { onCorrect(editText) })
            }
        } else {
            Text(fact.statement, style = MapleTheme.type.title, color = colors.onCanvas)
            if (fact.source == MindFactSource.USER) {
                Spacer(Modifier.height(4.dp))
                Text("You confirmed this", style = MapleTheme.type.caption, color = colors.sapBright)
            }
            if (fact.editableByUser) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    FactChip(label = "Edit", onClick = onStartEdit)
                    FactChip(label = "Confirm", onClick = onConfirm)
                    FactChip(label = "Forget", onClick = onForget)
                }
            }
        }
    }
}

@Composable
private fun FactChip(label: String, onClick: () -> Unit) {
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
private fun typeAccent(type: MindFactType): Color {
    val colors = MapleTheme.colors
    return when (type) {
        MindFactType.PATTERN -> colors.mapleGlow
        MindFactType.TRIGGER -> colors.sapBright
        MindFactType.GOAL -> colors.infoSlate
        MindFactType.PREFERENCE -> colors.onCanvasMuted
        MindFactType.BELIEF -> colors.onCanvas
    }
}
