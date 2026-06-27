package com.finguard.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.finguard.ui.dashboard.BudgetReplan
import com.finguard.ui.dashboard.DashboardViewModel
import com.finguard.ui.dashboard.MapleQuestion
import com.finguard.ui.dashboard.VerdictSummary
import com.finguard.ui.maple.components.LeafMark
import com.finguard.ui.maple.components.MapleCard
import com.finguard.ui.maple.components.OrganicProgress
import com.finguard.ui.maple.theme.MapleTheme
import com.finguard.ui.maple.theme.SeasonAccent
import com.finguard.ui.maple.theme.accentForHealth
import com.finguard.ui.maple.tree.MapleMode
import com.finguard.ui.maple.tree.YourMaple
import com.finguard.ui.navigation.Route
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun HomeScreen(
    navController: NavController,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val colors = MapleTheme.colors
    val space = MapleTheme.space

    val today = LocalDate.now().dayOfMonth
    val todaySpent = state.spendByDay[today] ?: 0.0
    val todayRemaining = (state.dailyBudget - todaySpent).coerceAtLeast(0.0)
    val todayProgress = if (state.dailyBudget > 0)
        (todaySpent / state.dailyBudget).toFloat().coerceIn(0f, 1f)
    else 0f
    val health = if (state.totalBudget > 0)
        (state.monthlyRemaining / state.totalBudget).toFloat().coerceIn(0f, 1f)
    else 0.7f
    val accent = accentForHealth(health)

    val dayOfMonth = LocalDate.now().dayOfMonth
    val daysSinceSalary = if (dayOfMonth >= state.salaryDay)
        dayOfMonth - state.salaryDay
    else
        dayOfMonth + (LocalDate.now().lengthOfMonth() - state.salaryDay)
    val monthProgress = if (state.salary > 0)
        (state.totalSpent / state.salary).toFloat().coerceIn(0f, 1f)
    else 0f

    val dailySpendFraction = if (state.dailyBudget > 0)
        (todaySpent / state.dailyBudget).toFloat().coerceIn(0f, 1f)
    else 0f
    val monthlySpendFraction = if (state.totalBudget > 0)
        (state.totalSpent / state.totalBudget).toFloat().coerceIn(0f, 1f)
    else 0f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = space.lg)
        ) {
            Spacer(Modifier.height(space.lg))
            CompactHeaderRow(state.userName)
            Spacer(Modifier.height(space.sm))

            // Primary surface: the tree fills the viewport
            TreeViewport(
                health = health,
                spendFraction = dailySpendFraction,
                treeNote = state.treeNote,
                navController = navController,
                accent = accent
            )

            // Below-fold: demoted data sections
            Spacer(Modifier.height(space.lg))
            DailyBudgetSection(todayRemaining, state.dailyBudget, todayProgress, accent)
            Spacer(Modifier.height(space.lg))
            MonthlyPulseSection(
                totalSpent = state.totalSpent,
                salary = state.salary,
                daysSinceSalary = daysSinceSalary,
                monthProgress = monthProgress,
                accent = accent
            )
            Spacer(Modifier.height(space.lg))
            MonthlyTreeRow(health = health, spendFraction = monthlySpendFraction)

            val replan = state.budgetReplan
            if (replan != null) {
                Spacer(Modifier.height(space.lg))
                BudgetReplanCard(replan)
            }
            val question = state.mapleQuestion
            if (question != null) {
                Spacer(Modifier.height(space.lg))
                MapleQuestionCard(
                    question = question,
                    onDismiss = { viewModel.dismissQuestion() },
                    onAnswer = { navController.navigate(Route.WHAT_MAPLE_KNOWS) }
                )
            }
            Spacer(Modifier.height(space.lg))
            QuickActionsRow(navController)
            if (state.recentVerdicts.isNotEmpty()) {
                Spacer(Modifier.height(space.lg))
                RecentAsksSection(state.recentVerdicts)
            }
            Spacer(Modifier.height(space.xxl))
        }
    }
}

@Composable
private fun CompactHeaderRow(name: String) {
    val colors = MapleTheme.colors
    val hour = LocalTime.now().hour
    val greeting = when (hour) {
        in 5..11 -> "Morning"
        in 12..16 -> "Afternoon"
        in 17..20 -> "Evening"
        else -> "Night"
    }
    val date = LocalDate.now().format(DateTimeFormatter.ofPattern("d MMMM"))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            if (name.isNotEmpty()) "$greeting, $name" else greeting,
            style = MapleTheme.type.bodyEmphasis,
            color = colors.onCanvas
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(date, style = MapleTheme.type.caption, color = colors.onCanvasMuted)
            LeafMark(size = 20.dp, color = colors.mapleCore.copy(alpha = 0.50f))
        }
    }
}

@Composable
private fun TreeViewport(
    health: Float,
    spendFraction: Float,
    treeNote: String,
    navController: NavController,
    accent: SeasonAccent
) {
    val colors = MapleTheme.colors
    val space = MapleTheme.space

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(420.dp)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        colors.mapleCore.copy(alpha = 0.06f),
                        Color.Transparent
                    )
                )
            )
            .clickable { navController.navigate(Route.GROW) }
    ) {
        YourMaple(
            health = health,
            spendFraction = spendFraction,
            mode = MapleMode.DAILY,
            animate = true,
            milestone = false,
            modifier = Modifier
                .fillMaxWidth()
                .height(420.dp)
        )
    }

    Spacer(Modifier.height(space.sm))
    Text(
        treeNote.ifBlank { defaultTreeNote(health) },
        style = MapleTheme.type.body.copy(fontStyle = FontStyle.Italic),
        color = colors.onCanvasMuted
    )
    Spacer(Modifier.height(space.xxs))
    Text(
        "GROW",
        style = MapleTheme.type.caption,
        color = accent.accent,
        modifier = Modifier.fillMaxWidth(),
        textAlign = androidx.compose.ui.text.style.TextAlign.End
    )
}

@Composable
private fun MonthlyTreeRow(health: Float, spendFraction: Float) {
    val colors = MapleTheme.colors
    val space = MapleTheme.space

    MapleCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(space.md)
        ) {
            YourMaple(
                health = health,
                spendFraction = spendFraction,
                mode = MapleMode.MONTHLY,
                animate = false,
                milestone = false,
                modifier = Modifier.size(80.dp)
            )
            Column {
                Text("This month", style = MapleTheme.type.label, color = colors.onCanvasMuted)
                Spacer(Modifier.height(2.dp))
                Text(
                    "Monthly picture",
                    style = MapleTheme.type.caption,
                    color = colors.onCanvasMuted
                )
            }
        }
    }
}

internal fun defaultTreeNote(health: Float): String = when {
    health >= 0.8f -> "Three days on-budget. Something quiet and good."
    health >= 0.5f -> "Balance holds. Keep going."
    health >= 0.3f -> "Getting tight, but recovery is within reach."
    else -> "Tight month. Rent is covered. I've got the rest."
}

@Composable
private fun DailyBudgetSection(
    todayRemaining: Double,
    dailyBudget: Double,
    progress: Float,
    accent: SeasonAccent
) {
    val colors = MapleTheme.colors
    val space = MapleTheme.space
    val spent = (dailyBudget * progress).toLong()

    MapleCard(modifier = Modifier.fillMaxWidth()) {
        Text("Today", style = MapleTheme.type.label, color = colors.onCanvasMuted)
        Spacer(Modifier.height(space.xs))
        Text(
            "₹${todayRemaining.toLong()} left",
            style = MapleTheme.type.heroNumber,
            color = colors.onCanvas
        )
        Spacer(Modifier.height(space.sm))
        OrganicProgress(progress = progress, accent = accent.leaf)
        Spacer(Modifier.height(space.xs))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("spent ₹$spent", style = MapleTheme.type.caption, color = colors.onCanvasMuted)
            Text("budget ₹${dailyBudget.toLong()}", style = MapleTheme.type.caption, color = colors.onCanvasMuted)
        }
    }
}

@Composable
private fun MonthlyPulseSection(
    totalSpent: Double,
    salary: Double,
    daysSinceSalary: Int,
    monthProgress: Float,
    accent: SeasonAccent
) {
    val colors = MapleTheme.colors
    val space = MapleTheme.space

    MapleCard(modifier = Modifier.fillMaxWidth()) {
        Text("Month", style = MapleTheme.type.label, color = colors.onCanvasMuted)
        Spacer(Modifier.height(space.xs))
        Text(
            "₹${totalSpent.toLong()} of ₹${salary.toLong()}",
            style = MapleTheme.type.bodyEmphasis,
            color = colors.onCanvas
        )
        Spacer(Modifier.height(space.xxs))
        Text(
            "$daysSinceSalary days since salary day",
            style = MapleTheme.type.caption,
            color = colors.onCanvasMuted
        )
        Spacer(Modifier.height(space.sm))
        OrganicProgress(progress = monthProgress, accent = accent.leaf)
    }
}

@Composable
private fun BudgetReplanCard(replan: BudgetReplan) {
    val colors = MapleTheme.colors
    MapleCard(modifier = Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(48.dp)
                    .background(colors.sapBright, MapleTheme.shapes.sm)
            )
            Column {
                Text(replan.message, style = MapleTheme.type.title, color = colors.sapBright)
                Spacer(Modifier.height(4.dp))
                Text(
                    replan.detail,
                    style = MapleTheme.type.body.copy(fontStyle = FontStyle.Italic),
                    color = colors.onCanvas
                )
            }
        }
    }
}

@Composable
private fun MapleQuestionCard(
    question: MapleQuestion,
    onDismiss: () -> Unit,
    onAnswer: () -> Unit
) {
    val colors = MapleTheme.colors
    MapleCard(modifier = Modifier.fillMaxWidth()) {
        Text("MAPLE'S QUESTION", style = MapleTheme.type.label, color = colors.mapleGlow)
        Spacer(Modifier.height(6.dp))
        Text(question.text, style = MapleTheme.type.body, color = colors.onCanvas)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IntelChip(label = "Later", onClick = onDismiss)
            IntelChip(label = "Answer", onClick = onAnswer)
        }
    }
}

@Composable
private fun IntelChip(label: String, onClick: () -> Unit) {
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
private fun QuickActionsRow(navController: NavController) {
    val space = MapleTheme.space

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(space.sm)
    ) {
        QuickChip(label = "Add spend", modifier = Modifier.weight(1f), onClick = { navController.navigate(Route.ADD_TRANSACTION) })
        QuickChip(label = "Ask Maple", modifier = Modifier.weight(1f), onClick = { navController.navigate(Route.MAPLE_VOICE) })
        QuickChip(label = "Today", modifier = Modifier.weight(1f), onClick = { navController.navigate(Route.MONEY) })
    }
}

@Composable
private fun QuickChip(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = MapleTheme.colors
    Box(
        modifier = modifier
            .height(42.dp)
            .border(0.5.dp, colors.barkLine, MapleTheme.shapes.sm)
            .background(colors.surface, MapleTheme.shapes.sm)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MapleTheme.type.label, color = colors.onCanvasMuted, maxLines = 1)
    }
}

@Composable
private fun RecentAsksSection(verdicts: List<VerdictSummary>) {
    val colors = MapleTheme.colors
    val space = MapleTheme.space

    Text("RECENT ASKS", style = MapleTheme.type.label, color = colors.onCanvasMuted)
    Spacer(Modifier.height(space.sm))
    verdicts.forEach { verdict ->
        RecentAskRow(verdict)
        Spacer(Modifier.height(space.sm))
    }
}

@Composable
private fun RecentAskRow(verdict: VerdictSummary) {
    val colors = MapleTheme.colors
    val space = MapleTheme.space
    val time = Instant.ofEpochMilli(verdict.timestamp)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("d MMM, h:mm a"))
    val outcomeColor = when (verdict.verdict) {
        "APPROVE" -> colors.sapBright
        "DENY" -> colors.caution
        else -> colors.textMuted
    }
    val outcomeLabel = when (verdict.verdict) {
        "APPROVE" -> "Handled"
        "DENY" -> "Hold"
        else -> "Noted"
    }

    MapleCard(contentPadding = PaddingValues(horizontal = space.md, vertical = space.sm)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    verdict.transcript.ifBlank { "Voice query" }.take(52),
                    style = MapleTheme.type.bodyEmphasis,
                    color = colors.onCanvas
                )
                Text(time, style = MapleTheme.type.caption, color = colors.onCanvasMuted)
            }
            Spacer(Modifier.size(space.sm))
            Text(outcomeLabel, style = MapleTheme.type.label, color = outcomeColor)
        }
    }
}
