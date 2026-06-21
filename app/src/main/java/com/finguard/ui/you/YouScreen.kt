package com.finguard.ui.you

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.google.firebase.auth.FirebaseAuth
import com.finguard.ui.maple.components.MapleButton
import com.finguard.ui.maple.components.MapleCard
import com.finguard.ui.maple.theme.MapleTheme
import com.finguard.ui.navigation.Route
import kotlinx.coroutines.launch
import java.math.RoundingMode

@Composable
fun YouScreen(
    navController: NavController,
    viewModel: YouViewModel = hiltViewModel(),
    isDarkTheme: Boolean = false,
    onThemeChange: (Boolean) -> Unit = {}
) {
    val state by viewModel.state.collectAsState()
    val colors = MapleTheme.colors
    val space = MapleTheme.space
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var showDeleteDialog by remember { mutableStateOf(false) }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete account & data?") },
            text = { Text("This will permanently delete your account and all associated data. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    viewModel.deleteAccount {
                        navController.navigate(Route.ONBOARDING) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                }) {
                    Text("Delete", color = colors.caution)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.canvas)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = space.lg),
            verticalArrangement = Arrangement.spacedBy(space.sm)
        ) {
            Spacer(Modifier.height(space.xl))

            Text("YOU", style = MapleTheme.type.label, color = colors.onCanvasMuted)
            Spacer(Modifier.height(space.xs))
            Text(
                "Namaste, ${state.displayName}",
                style = MapleTheme.type.h1,
                color = colors.onCanvas
            )

            Spacer(Modifier.height(space.md))

            SectionHeader("PROFILE")
            MapleCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(space.md)
                ) {
                    AvatarPlaceholder(name = state.displayName)
                    Column(verticalArrangement = Arrangement.spacedBy(space.xxs)) {
                        Text(
                            state.displayName,
                            style = MapleTheme.type.bodyEmphasis,
                            color = colors.onCanvas
                        )
                        Text(
                            FirebaseAuth.getInstance().currentUser?.email ?: "—",
                            style = MapleTheme.type.caption,
                            color = colors.onCanvasMuted
                        )
                    }
                }
                Spacer(Modifier.height(space.md))
                SettingsRow("Name", state.displayName)
                SettingsRow("How Maple calls you", state.displayName.split(" ").firstOrNull() ?: state.displayName)
                SettingsRow("Email", FirebaseAuth.getInstance().currentUser?.email ?: "—")
            }

            Spacer(Modifier.height(space.xs))

            SectionHeader("MONEY SETUP")
            MapleCard {
                SettingsRow("Salary day", "${state.salaryDay}th of month")
                SettingsRow("In-hand salary", "₹${formatAmount(state.inHandSalary)}")
                SettingsRow("Savings target", "${state.savingsTargetPct}%")
                SettingsRow("Monthly budget", "Calculated automatically")
                Spacer(Modifier.height(space.md))
                MapleButton(
                    text = "Re-read my payslip",
                    onClick = { navController.navigate(Route.PAYSLIP_UPLOAD) },
                    ghost = true
                )
            }

            Spacer(Modifier.height(space.xs))

            SectionHeader("MAPLE'S BEHAVIOUR")
            MapleCard {
                SettingsChipRow(
                    label = "Firmness",
                    options = listOf("Balanced", "Strict", "Relaxed"),
                    selected = state.firmness,
                    onSelect = { viewModel.setFirmness(it) }
                )
                Spacer(Modifier.height(space.xs))
                SettingsChipRow(
                    label = "Language",
                    options = listOf("English", "Hinglish"),
                    selected = state.language,
                    onSelect = { viewModel.setLanguage(it) }
                )
                Spacer(Modifier.height(space.xs))
                SettingsToggleRow(
                    label = "Voice on",
                    enabled = state.voiceEnabled,
                    onToggle = { viewModel.setVoiceEnabled(it) }
                )
                Column {
                    SettingsToggleRow(
                        label = "Read my mood from voice",
                        enabled = state.moodReadEnabled,
                        onToggle = { viewModel.setMoodReadEnabled(it) }
                    )
                    Text(
                        "Maple adjusts tone if you sound stressed",
                        style = MapleTheme.type.caption,
                        color = colors.onCanvasMuted,
                        modifier = Modifier.padding(start = space.xs, bottom = space.xxs)
                    )
                }
                SettingsToggleRow(
                    label = "Daily briefing",
                    enabled = state.dailyBriefingEnabled,
                    onToggle = { viewModel.setDailyBriefingEnabled(it) }
                )
                ThemeToggleRow(
                    label = "Light mode",
                    enabled = !isDarkTheme,
                    onToggle = { onThemeChange(!isDarkTheme) }
                )
            }

            Spacer(Modifier.height(space.xs))

            SectionHeader("PRIVACY")
            MapleCard {
                Text(
                    "Raw bank messages never leave your phone — only structured data like " +
                        "{merchant, amount, category} syncs. Your voice input is processed " +
                        "on-device unless you've opted into cloud AI.",
                    style = MapleTheme.type.body,
                    color = colors.onCanvasMuted
                )
                Spacer(Modifier.height(space.md))
                MapleButton(
                    text = "Export my data",
                    onClick = {
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Data export coming soon")
                        }
                    },
                    ghost = true
                )
                Spacer(Modifier.height(space.sm))
                DangerButton(
                    text = "Delete account & data",
                    onClick = { showDeleteDialog = true }
                )
            }

            Spacer(Modifier.height(space.xs))

            SectionHeader("ABOUT")
            MapleCard {
                SettingsRow("Version", "1.0.0 (Phase 1-3)")
                SettingsRow("Made with", "Chai aur code")
                Spacer(Modifier.height(space.md))
                Text(
                    "Maple started as a question: what if the responsible part of your brain " +
                        "had a face? It does now.",
                    style = MapleTheme.type.body.copy(fontStyle = FontStyle.Italic),
                    color = colors.onCanvasMuted
                )
            }

            Spacer(Modifier.height(80.dp))
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun AvatarPlaceholder(name: String) {
    val colors = MapleTheme.colors
    val initial = name.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    Box(
        modifier = Modifier
            .size(56.dp)
            .background(color = colors.barkSoft, shape = CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(initial, style = MapleTheme.type.h2, color = colors.mapleGlow)
    }
}

@Composable
private fun SectionHeader(text: String) {
    Spacer(Modifier.height(MapleTheme.space.sm))
    Text(text, style = MapleTheme.type.label, color = MapleTheme.colors.onCanvasMuted)
    Spacer(Modifier.height(MapleTheme.space.xs))
}

@Composable
private fun SettingsRow(label: String, value: String) {
    val colors = MapleTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MapleTheme.type.body, color = colors.onCanvasMuted)
        Text(value, style = MapleTheme.type.bodyEmphasis, color = colors.onCanvas)
    }
}

@Composable
private fun SettingsChipRow(
    label: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    val colors = MapleTheme.colors
    val space = MapleTheme.space
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(label, style = MapleTheme.type.body, color = colors.onCanvasMuted)
        Spacer(Modifier.height(space.xs))
        Row(horizontalArrangement = Arrangement.spacedBy(space.xs)) {
            options.forEach { option ->
                val isSelected = option == selected
                Box(
                    modifier = Modifier
                        .border(
                            0.5.dp,
                            if (isSelected) colors.mapleCore else colors.barkLine,
                            MapleTheme.shapes.sm
                        )
                        .background(
                            if (isSelected) colors.mapleCore.copy(alpha = 0.12f) else colors.barkSoft,
                            MapleTheme.shapes.sm
                        )
                        .clickable { onSelect(option) }
                        .padding(horizontal = space.sm, vertical = space.xs),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        option,
                        style = MapleTheme.type.caption,
                        color = if (isSelected) colors.mapleCore else colors.onCanvasMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    label: String,
    enabled: Boolean,
    onToggle: ((Boolean) -> Unit)? = null
) {
    val colors = MapleTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .then(
                if (onToggle != null) Modifier.clickable { onToggle(!enabled) }
                else Modifier
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MapleTheme.type.body, color = colors.onCanvasMuted)
        if (onToggle != null) {
            Switch(
                checked = enabled,
                onCheckedChange = onToggle
            )
        } else {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(
                        color = if (enabled) colors.sapBright else colors.textMuted,
                        shape = CircleShape
                    )
            )
        }
    }
}

@Composable
private fun ThemeToggleRow(label: String, enabled: Boolean, onToggle: () -> Unit) {
    val colors = MapleTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clickable(onClick = onToggle),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MapleTheme.type.body, color = colors.onCanvasMuted)
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(
                    color = if (enabled) colors.sapBright else colors.textMuted,
                    shape = CircleShape
                )
        )
    }
}

@Composable
private fun DangerButton(text: String, onClick: () -> Unit) {
    val colors = MapleTheme.colors
    val shapes = MapleTheme.shapes
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .border(BorderStroke(1.dp, colors.caution.copy(alpha = 0.5f)), shapes.md)
            .background(color = colors.canvas, shape = shapes.md)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MapleTheme.type.title,
            color = colors.caution,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
    }
}

private fun formatAmount(amount: Double): String =
    if (amount >= 1000) "${(amount / 1000).toBigDecimal().setScale(1, RoundingMode.HALF_UP)}k"
    else amount.toLong().toString()
