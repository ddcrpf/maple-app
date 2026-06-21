package com.finguard.ui.grow

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.finguard.ui.maple.components.MapleButton
import com.finguard.ui.maple.components.MapleCard
import com.finguard.ui.maple.components.OrganicProgress
import com.finguard.ui.maple.theme.MapleTheme
import com.finguard.ui.maple.theme.Season
import com.finguard.ui.maple.theme.accentForHealth
import com.finguard.ui.maple.theme.seasonForHealth
import com.finguard.ui.maple.tree.YourMaple
import com.finguard.ui.navigation.Route

@Composable
fun GrowScreen(
    navController: NavController,
    viewModel: GrowViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val colors = MapleTheme.colors
    val type = MapleTheme.type
    val space = MapleTheme.space

    val health = state.health
    val accent = accentForHealth(health)
    val season = seasonForHealth(health)
    val seasonLabel = when (season) {
        Season.Thriving -> "Thriving"
        Season.Steady -> "Steady"
        Season.Careful -> "Careful"
        Season.Tight -> "Tight"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = space.lg)
    ) {
        Spacer(Modifier.height(space.xl))

        // Section 1 — Your Maple
        YourMaple(
            health = health,
            animate = true,
            milestone = state.showMilestone,
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
        )

        Spacer(Modifier.height(space.md))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(seasonLabel, style = type.title, color = accent.accent)
            Text(
                "${(health * 100).toInt()}% healthy",
                style = type.body,
                color = colors.onCanvasMuted
            )
        }

        Spacer(Modifier.height(space.sm))
        OrganicProgress(progress = health, accent = accent.leaf)

        if (state.showMilestone) {
            Spacer(Modifier.height(space.md))
            MapleCard {
                Text(
                    "Milestone! Maple's flourishing — ek goal poora hua.",
                    style = type.body,
                    color = colors.sapBright
                )
            }
        }

        Spacer(Modifier.height(space.xl))

        // Section 2 — Goals
        Text("GOALS", style = type.label, color = colors.onCanvasMuted)
        Spacer(Modifier.height(space.sm))

        if (state.goals.isEmpty()) {
            MapleButton(
                text = "Pehla goal add karo",
                onClick = { navController.navigate(Route.GOALS) },
                ghost = true
            )
        } else {
            state.goals.forEach { goal ->
                GoalCard(goal = goal, health = health)
                Spacer(Modifier.height(space.md))
            }
        }

        Spacer(Modifier.height(space.md))

        // Section 3 — Habits
        Text("HABITS", style = type.label, color = colors.onCanvasMuted)
        Spacer(Modifier.height(space.sm))

        if (state.habits.isEmpty()) {
            MapleCard {
                Text(
                    "Abhi koi habit track nahi ho rahi. Shuru karte hain.",
                    style = type.body,
                    color = colors.onCanvasMuted
                )
            }
        } else {
            state.habits.forEach { habit ->
                HabitCard(habit = habit)
                Spacer(Modifier.height(space.md))
            }
        }

        Spacer(Modifier.height(space.md))

        // Section 4 — Savings summary
        SavingsSummaryCard(totalSaved = state.totalSaved)

        Spacer(Modifier.height(80.dp))
    }
}

@Composable
private fun GoalCard(goal: Goal, health: Float) {
    val colors = MapleTheme.colors
    val type = MapleTheme.type
    val space = MapleTheme.space
    val accent = accentForHealth(health)

    val progress = if (goal.targetAmount > 0)
        (goal.savedAmount / goal.targetAmount).toFloat().coerceIn(0f, 1f)
    else 0f

    val isCompleted = goal.savedAmount >= goal.targetAmount

    MapleCard {
        Text(goal.name, style = type.title, color = colors.onCanvas)
        Spacer(Modifier.height(space.xs))

        if (isCompleted) {
            Text("Completed", style = type.bodyEmphasis, color = colors.sapBright)
        } else {
            val projection = projectionMonths(goal.targetAmount, goal.savedAmount)
            Text(
                "Is pace pe: $projection months mein poora",
                style = type.body.copy(fontStyle = FontStyle.Italic),
                color = colors.onCanvasMuted
            )
            Spacer(Modifier.height(space.sm))
            OrganicProgress(progress = progress, accent = accent.leaf, height = 10.dp)
            Spacer(Modifier.height(space.xs))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "₹${formatAmount(goal.savedAmount)} saved",
                    style = type.caption,
                    color = colors.onCanvasMuted
                )
                Text(
                    "₹${formatAmount(goal.targetAmount)} target",
                    style = type.caption,
                    color = colors.onCanvasMuted
                )
            }
        }
    }
}

@Composable
private fun HabitCard(habit: Habit) {
    val colors = MapleTheme.colors
    val type = MapleTheme.type
    val space = MapleTheme.space

    val streakColor = if (habit.streakDays >= 3) colors.sapBright else colors.onCanvasMuted
    val streakLine = buildString {
        append("${habit.streakDays}-din streak")
        if (habit.savedThisWeek > 0) {
            append(" · ₹${formatAmount(habit.savedThisWeek)} saved this week")
        }
    }

    val habitProgress = (habit.streakDays % 30) / 30f

    val encouragement = buildHabitEncouragement(habit)

    MapleCard {
        Text(habit.name, style = type.title, color = colors.onCanvas)
        Spacer(Modifier.height(space.xs))
        Text(streakLine, style = type.body, color = streakColor)
        Spacer(Modifier.height(space.sm))
        OrganicProgress(progress = habitProgress, accent = colors.sapBright, height = 10.dp)
        Spacer(Modifier.height(space.xs))
        Text(
            encouragement,
            style = type.body.copy(fontStyle = FontStyle.Italic),
            color = colors.onCanvasMuted
        )
    }
}

@Composable
private fun SavingsSummaryCard(totalSaved: Double) {
    val colors = MapleTheme.colors
    val type = MapleTheme.type
    val space = MapleTheme.space

    MapleCard(contentPadding = PaddingValues(space.lg)) {
        Text("SAVINGS THIS MONTH", style = type.label, color = colors.onCanvasMuted)
        Spacer(Modifier.height(space.xs))
        Text(
            "₹${formatAmount(totalSaved)}",
            style = type.heroNumber,
            color = colors.sapBright
        )
        Spacer(Modifier.height(space.xs))
        Text("saved this month", style = type.body, color = colors.onCanvasMuted)
    }
}

private fun projectionMonths(target: Double, saved: Double): String {
    val remaining = target - saved
    if (remaining <= 0.0) return "0"
    // Assume a warm default monthly contribution of 2,500 if we have no tracking data.
    val avgMonthly = 2500.0
    val months = remaining / avgMonthly
    return String.format("%.1f", months)
}

private fun formatAmount(amount: Double): String {
    return if (amount >= 1_00_000.0) {
        String.format("%.1fL", amount / 1_00_000.0)
    } else if (amount >= 1_000.0) {
        val thousands = (amount / 1_000.0)
        if (thousands == thousands.toLong().toDouble()) {
            "${thousands.toLong()}k"
        } else {
            String.format("%.1fk", thousands)
        }
    } else {
        amount.toLong().toString()
    }
}

private fun buildHabitEncouragement(habit: Habit): String {
    return when {
        habit.savedThisWeek > 0 ->
            "${habit.name} ${habit.streakDays} din se nahi — ₹${formatAmount(habit.savedThisWeek)} saved. Keep going."
        habit.streakDays >= 7 ->
            "${habit.streakDays} din ho gaye — consistency is the compound interest of habits."
        habit.streakDays >= 3 ->
            "Acha chal raha hai. ${habit.streakDays} din ki streak — keep it going."
        else ->
            "Har din ek step hai. Chote steps, bade results."
    }
}
