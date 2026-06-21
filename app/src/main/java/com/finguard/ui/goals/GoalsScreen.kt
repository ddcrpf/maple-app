package com.finguard.ui.goals

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.roundToLong

@Composable
fun GoalsScreen(navController: NavController? = null, viewModel: GoalsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()

    if (state.showCreateSheet) {
        CreateGoalSheet(
            onDismiss = viewModel::hideCreateSheet,
            onCreate = { name, emoji, amount, date -> viewModel.createGoal(name, emoji, amount, date) },
            error = state.createError
        )
    }

    state.showAddMoneyFor?.let { goalId ->
        AddMoneySheet(
            onDismiss = viewModel::hideAddMoney,
            onAdd = { amount -> viewModel.addMoney(goalId, amount) }
        )
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = viewModel::showCreateSheet) {
                Icon(Icons.Filled.Add, contentDescription = "Add goal")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(52.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Savings Goals", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    if (state.monthlySavingsRate > 0) {
                        Text(
                            "Saving ~₹${state.monthlySavingsRate.roundToLong()} this month",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF22C55E)
                        )
                    } else {
                        Text(
                            "Set up your budget to track savings",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            when {
                state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                state.goals.isEmpty() -> EmptyGoalsState(onAdd = viewModel::showCreateSheet)
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    items(state.goals) { goal ->
                        GoalCard(
                            goal = goal,
                            monthlySavingsRate = state.monthlySavingsRate,
                            onAddMoney = { viewModel.showAddMoney(goal.id) },
                            onDelete = { viewModel.deleteGoal(goal.id) }
                        )
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
    }
}

@Composable
private fun EmptyGoalsState(onAdd: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("🎯", fontSize = 48.sp)
            Spacer(Modifier.height(16.dp))
            Text("No goals yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(
                "Create a goal — MacBook, vacation, emergency fund — and track your progress.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))
            Button(onClick = onAdd) { Text("Create first goal") }
        }
    }
}

@Composable
private fun GoalCard(
    goal: Goal,
    monthlySavingsRate: Double,
    onAddMoney: () -> Unit,
    onDelete: () -> Unit
) {
    val progressColor = when {
        goal.isComplete -> Color(0xFF22C55E)
        goal.progressFraction > 0.6f -> Color(0xFF3B82F6)
        else -> MaterialTheme.colorScheme.primary
    }

    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(goal.emoji, fontSize = 32.sp)
                    Column {
                        Text(goal.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "₹${goal.currentAmount.roundToLong()} of ₹${goal.targetAmount.roundToLong()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(Modifier.height(16.dp))

            // Progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(goal.progressFraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(5.dp))
                        .background(progressColor)
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "${(goal.progressFraction * 100).toInt()}% saved",
                style = MaterialTheme.typography.labelSmall,
                color = progressColor,
                fontWeight = FontWeight.SemiBold
            )

            if (goal.isComplete) {
                Spacer(Modifier.height(12.dp))
                Text("Goal reached!", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF22C55E), fontWeight = FontWeight.Bold)
            } else {
                Spacer(Modifier.height(12.dp))
                InsightRow(goal = goal, monthlySavingsRate = monthlySavingsRate)
            }

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onAddMoney,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Add money")
            }
        }
    }
}

@Composable
private fun InsightRow(goal: Goal, monthlySavingsRate: Double) {
    val today = LocalDate.now()

    val timelineText: String
    val nudgeText: String?

    if (goal.targetDate != null) {
        val monthsLeft = ChronoUnit.MONTHS.between(YearMonth.now(), YearMonth.from(goal.targetDate)).coerceAtLeast(1)
        val needed = goal.monthlyNeeded(monthsLeft)
        timelineText = "Target: ${goal.targetDate.format(DateTimeFormatter.ofPattern("MMM yyyy"))}"
        nudgeText = if (needed != null) {
            if (monthlySavingsRate >= needed)
                "On track — saving ₹${monthlySavingsRate.roundToLong()}/month, need ₹${needed.roundToLong()}"
            else
                "Need ₹${needed.roundToLong()}/month — save ₹${(needed - monthlySavingsRate).roundToLong()} more"
        } else null
    } else {
        val months = goal.monthsToGoal(monthlySavingsRate)
        timelineText = if (months != null && months > 0) {
            val targetMonth = YearMonth.now().plusMonths(months.toLong())
            "At this rate: ${targetMonth.format(DateTimeFormatter.ofPattern("MMM yyyy"))} (~${months.roundToLong()} months)"
        } else {
            "Set up budget to see timeline"
        }
        nudgeText = if (monthlySavingsRate > 0 && months != null) {
            val fasterMonths = ceil(goal.remaining / (monthlySavingsRate * 1.2)).roundToLong()
            val extra = (monthlySavingsRate * 0.2).roundToLong()
            "Save ₹$extra more/month → reach it in $fasterMonths months instead"
        } else null
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(timelineText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (nudgeText != null) {
            Text(nudgeText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
        Text(
            "₹${goal.remaining.roundToLong()} still needed",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateGoalSheet(
    onDismiss: () -> Unit,
    onCreate: (name: String, emoji: String, amount: Double, date: LocalDate?) -> Unit,
    error: String? = null
) {
    var name by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("🎯") }
    var amount by remember { mutableStateOf("") }
    var hasDate by remember { mutableStateOf(false) }
    fun String.toCleanDouble() = replace(",", "").replace("₹", "").trim().toDoubleOrNull()
    var targetYear by remember { mutableStateOf(LocalDate.now().year.toString()) }
    var targetMonth by remember { mutableStateOf((LocalDate.now().monthValue + 6).let { if (it > 12) it - 12 else it }.toString()) }

    val emojiOptions = listOf("🎯", "💻", "✈️", "🏠", "🚗", "📱", "🎓", "💍", "🏖️", "🛡️")

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 48.dp)
                .imePadding()
        ) {
            Text("New goal", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(20.dp))

            // Emoji picker
            Text("Pick an icon", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                emojiOptions.forEach { e ->
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (emoji == e) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        TextButton(onClick = { emoji = e }, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(0.dp)) {
                            Text(e, fontSize = 20.sp)
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Goal name (e.g. MacBook, Goa trip)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                label = { Text("Target amount (₹)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = hasDate, onCheckedChange = { hasDate = it })
                Spacer(Modifier.width(12.dp))
                Text("Set a target date", style = MaterialTheme.typography.bodyMedium)
            }
            if (hasDate) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = targetMonth,
                        onValueChange = { targetMonth = it },
                        label = { Text("Month (1-12)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = targetYear,
                        onValueChange = { targetYear = it },
                        label = { Text("Year") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            val targetDate = if (hasDate) {
                val m = targetMonth.toIntOrNull()?.coerceIn(1, 12) ?: 1
                val y = targetYear.toIntOrNull() ?: LocalDate.now().year
                runCatching { LocalDate.of(y, m, 1) }.getOrNull()
            } else null

            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(Modifier.height(if (error != null) 8.dp else 24.dp))
            Button(
                onClick = {
                    val amt = amount.toCleanDouble() ?: return@Button
                    if (name.isBlank()) return@Button
                    onCreate(name.trim(), emoji, amt, targetDate)
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                enabled = name.isNotBlank() && amount.toCleanDouble() != null
            ) {
                Text("Create goal", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddMoneySheet(onDismiss: () -> Unit, onAdd: (Double) -> Unit) {
    var amount by remember { mutableStateOf("") }
    fun String.toCleanDouble() = replace(",", "").replace("₹", "").trim().toDoubleOrNull()

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .padding(bottom = 48.dp)
                .imePadding()
        ) {
            Text("Add money to goal", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                label = { Text("Amount (₹)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    val amt = amount.toCleanDouble() ?: return@Button
                    if (amt > 0) onAdd(amt)
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                enabled = (amount.toCleanDouble() ?: 0.0) > 0
            ) {
                Text("Add ₹${amount.ifBlank { "0" }}", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
