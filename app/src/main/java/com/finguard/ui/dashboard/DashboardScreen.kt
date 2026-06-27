package com.finguard.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.finguard.ui.maple.theme.MapleTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.finguard.ui.navigation.Route
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun DashboardScreen(
    navController: NavController,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(Unit) { viewModel.load() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(52.dp))

        // Greeting
        val greeting = when (LocalDate.now().dayOfWeek.value) {
            6, 7 -> "Weekend"
            else -> "Hey"
        }
        Text(
            "$greeting, ${state.userName}",
            style = MapleTheme.type.h2,
            fontWeight = FontWeight.Bold
        )
        Text(
            LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM")),
            style = MapleTheme.type.body,
            color = MapleTheme.colors.onCanvasMuted
        )

        Spacer(Modifier.height(24.dp))

        // Budget card
        if (!state.isLoading && state.dailyBudget > 0) {
            BudgetCard(state)
        } else if (state.isLoading) {
            Card(modifier = Modifier.fillMaxWidth().height(100.dp)) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        } else {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Budget not set up yet", style = MapleTheme.type.title)
                    Spacer(Modifier.height(4.dp))
                    TextButton(onClick = { navController.navigate(Route.PAYSLIP_UPLOAD) }) {
                        Text("Set up your budget")
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        // Calendar heatmap
        Text("This month", style = MapleTheme.type.title, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        CalendarHeatmap(verdictsByDay = state.verdictsByDay, spendByDay = state.spendByDay, dailyBudget = state.dailyBudget)

        Spacer(Modifier.height(24.dp))

        // Recent verdicts
        if (state.recentVerdicts.isNotEmpty()) {
            Text("Recent decisions", style = MapleTheme.type.title, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            state.recentVerdicts.forEach { verdict ->
                VerdictCard(verdict)
                Spacer(Modifier.height(8.dp))
            }
        }

        Spacer(Modifier.height(24.dp))

        // Goals shortcut
        Card(
            modifier = Modifier.fillMaxWidth().clickable { navController.navigate(Route.GOALS) },
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MapleTheme.colors.barkSoft)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("🎯", style = MapleTheme.type.h2)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Savings Goals", style = MapleTheme.type.label, fontWeight = FontWeight.SemiBold)
                    Text("Track progress towards your targets", style = MapleTheme.type.caption, color = MapleTheme.colors.onCanvas.copy(alpha = 0.7f))
                }
                Text("→", style = MapleTheme.type.title, color = MapleTheme.colors.onCanvas)
            }
        }

        Spacer(Modifier.height(12.dp))

        // Habits shortcut
        Card(
            modifier = Modifier.fillMaxWidth().clickable { navController.navigate(Route.HABITS) },
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MapleTheme.colors.barkSoft)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("🔥", style = MapleTheme.type.h2)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Habits", style = MapleTheme.type.label, fontWeight = FontWeight.SemiBold)
                    Text("Track patterns that cost you money", style = MapleTheme.type.caption, color = MapleTheme.colors.onCanvas.copy(alpha = 0.7f))
                }
                Text("→", style = MapleTheme.type.title, color = MapleTheme.colors.onCanvas)
            }
        }

        Spacer(Modifier.height(24.dp))

        // Guard button
        Button(
            onClick = { navController.navigate(Route.GUARD) },
            modifier = Modifier.fillMaxWidth().height(64.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Text("Ask the Guard", style = MapleTheme.type.title, fontWeight = FontWeight.SemiBold)
        }

        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun BudgetCard(state: DashboardState) {
    val spentFraction = if (state.totalBudget > 0) {
        ((state.totalBudget - state.monthlyRemaining) / state.totalBudget).toFloat().coerceIn(0f, 1f)
    } else 0f

    val barColor = when {
        spentFraction > 0.85f -> MapleTheme.colors.caution
        spentFraction > 0.65f -> Color(0xFFF59E0B)
        else -> Color(0xFF22C55E)
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Daily budget", style = MapleTheme.type.label, color = MapleTheme.colors.onCanvasMuted)
                    Text(
                        "₹${state.dailyBudget.toLong()}",
                        style = MapleTheme.type.h2,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Monthly remaining", style = MapleTheme.type.label, color = MapleTheme.colors.onCanvasMuted)
                    Text(
                        "₹${state.monthlyRemaining.toLong()}",
                        style = MapleTheme.type.h2,
                        fontWeight = FontWeight.SemiBold,
                        color = barColor
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { spentFraction },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = barColor,
                trackColor = MapleTheme.colors.barkSoft
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "₹${(state.totalBudget - state.monthlyRemaining).toLong()} of ₹${state.totalBudget.toLong()} used",
                style = MapleTheme.type.caption,
                color = MapleTheme.colors.onCanvasMuted
            )
        }
    }
}

@Composable
private fun CalendarHeatmap(verdictsByDay: Map<Int, String>, spendByDay: Map<Int, Double> = emptyMap(), dailyBudget: Double = 0.0) {
    val today = LocalDate.now()
    val month = YearMonth.now()
    val firstDayOffset = month.atDay(1).dayOfWeek.value % 7
    val daysInMonth = month.lengthOfMonth()

    val dayLabels = listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa")

    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            dayLabels.forEach { label ->
                Text(label, style = MapleTheme.type.caption, color = MapleTheme.colors.onCanvasMuted, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
        Spacer(Modifier.height(6.dp))

        val totalCells = firstDayOffset + daysInMonth
        val rows = (totalCells + 6) / 7

        repeat(rows) { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                repeat(7) { col ->
                    val cellIndex = row * 7 + col
                    val day = cellIndex - firstDayOffset + 1
                    if (day < 1 || day > daysInMonth) {
                        Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                    } else {
                        val isToday = day == today.dayOfMonth
                        val isFuture = day > today.dayOfMonth
                        val verdict = verdictsByDay[day]

                        val daySpend = spendByDay[day] ?: 0.0
                        val spendRatio = if (dailyBudget > 0) daySpend / dailyBudget else 0.0
                        val bgColor = when {
                            isToday -> MapleTheme.colors.mapleCore
                            isFuture -> MapleTheme.colors.barkSoft.copy(alpha = 0.3f)
                            verdict == "DENY" -> MapleTheme.colors.caution.copy(alpha = 0.25f)
                            spendRatio > 1.0 -> MapleTheme.colors.caution.copy(alpha = 0.3f)
                            verdict == "DEFER" -> Color(0xFFF59E0B).copy(alpha = 0.25f)
                            spendRatio > 0.75 -> Color(0xFFF59E0B).copy(alpha = 0.3f)
                            verdict == "APPROVE" -> Color(0xFF22C55E).copy(alpha = 0.25f)
                            daySpend > 0 -> Color(0xFF22C55E).copy(alpha = 0.2f)
                            else -> MapleTheme.colors.barkSoft.copy(alpha = 0.5f)
                        }
                        val textColor = if (isToday) MapleTheme.colors.cream else MapleTheme.colors.onCanvas

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(2.dp)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(bgColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                day.toString(),
                                style = MapleTheme.type.caption,
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                color = textColor
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        // Legend
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LegendDot(Color(0xFF22C55E).copy(alpha = 0.25f), "Approved")
            LegendDot(MapleTheme.colors.caution.copy(alpha = 0.25f), "Denied")
            LegendDot(Color(0xFFF59E0B).copy(alpha = 0.25f), "Deferred")
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MapleTheme.type.caption, color = MapleTheme.colors.onCanvasMuted)
    }
}

@Composable
private fun VerdictCard(verdict: VerdictSummary) {
    val verdictColor = when (verdict.verdict) {
        "APPROVE" -> Color(0xFF22C55E)
        "DENY" -> MapleTheme.colors.caution
        else -> Color(0xFFF59E0B)
    }

    val time = Instant.ofEpochMilli(verdict.timestamp)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("d MMM, h:mm a"))

    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).background(verdictColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    verdict.verdict.take(1),
                    style = MapleTheme.type.label,
                    fontWeight = FontWeight.Bold,
                    color = verdictColor
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    verdict.transcript.ifBlank { "Voice query" }.take(50),
                    style = MapleTheme.type.body,
                    fontWeight = FontWeight.Medium
                )
                Text(time, style = MapleTheme.type.caption, color = MapleTheme.colors.onCanvasMuted)
            }
            Text(
                verdict.verdict,
                style = MapleTheme.type.caption,
                fontWeight = FontWeight.Bold,
                color = verdictColor
            )
        }
    }
}
