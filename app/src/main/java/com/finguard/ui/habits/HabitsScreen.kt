package com.finguard.ui.habits

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import kotlin.math.roundToInt

private val PRESET_HABITS = listOf(
    Triple("Food Delivery", "🛵", 350.0),
    Triple("Cigarettes", "🚬", 15.0),
    Triple("Coffee / Tea outside", "☕", 60.0)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitsScreen(viewModel: HabitsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(title = {
                Column {
                    Text("Habits", fontWeight = FontWeight.Bold)
                    Text(
                        "Track patterns that cost you money",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            })
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { viewModel.showCreateSheet() }) {
                Icon(Icons.Filled.Add, contentDescription = "Add habit")
            }
        }
    ) { padding ->
        if (state.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        if (state.habits.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No habits tracked yet", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Tap + to add a habit and start tracking its financial impact",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            return@Scaffold
        }

        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 80.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(state.habits, key = { it.id }) { habit ->
                HabitCard(habit = habit, onLog = { viewModel.logHabit(habit.id) }, onDelete = { viewModel.deleteHabit(habit.id) })
            }
        }
    }

    if (state.showCreateSheet) {
        CreateHabitSheet(
            onDismiss = { viewModel.hideCreateSheet() },
            onCreate = { name, emoji, limit, avgCost -> viewModel.createHabit(name, emoji, limit, avgCost) },
            error = state.createError
        )
    }
}

@Composable
private fun HabitCard(habit: Habit, onLog: () -> Unit, onDelete: () -> Unit) {
    val exceeded = habit.todayCount > habit.dailyLimit
    val atLimit = habit.todayCount == habit.dailyLimit
    val containerColor = when {
        exceeded -> MaterialTheme.colorScheme.errorContainer
        atLimit -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(habit.emoji, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(habit.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        streakLabel(habit),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete", modifier = Modifier.size(18.dp))
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Today: ${habit.todayCount} / ${habit.dailyLimit}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    if (!exceeded && habit.avgCost > 0) {
                        val saved = (habit.dailyLimit - habit.todayCount) * habit.avgCost
                        Text(
                            "₹${saved.roundToInt()} budget remaining today",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (exceeded && habit.avgCost > 0) {
                        val over = (habit.todayCount - habit.dailyLimit) * habit.avgCost
                        Text(
                            "₹${over.roundToInt()} over budget today",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                Button(
                    onClick = onLog,
                    modifier = Modifier.height(36.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp)
                ) {
                    Text("Log one")
                }
            }

            if (habit.streak > 0) {
                Spacer(Modifier.height(8.dp))
                val moneySaved = habit.streak * habit.dailyLimit * habit.avgCost
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "🔥 ${habit.streak}-day streak" +
                            if (moneySaved > 0) " · ~₹${moneySaved.roundToInt()} saved" else "",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}

private fun streakLabel(habit: Habit): String {
    return when {
        habit.todayCount == 0 -> "Not logged today"
        habit.todayCount <= habit.dailyLimit -> "Within limit today"
        else -> "Exceeded limit today"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateHabitSheet(
    onDismiss: () -> Unit,
    onCreate: (name: String, emoji: String, limit: Int, avgCost: Double) -> Unit,
    error: String?
) {
    var name by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("📌") }
    var limit by remember { mutableStateOf("1") }
    var avgCost by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
                .imePadding()
        ) {
            Text("Track a habit", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "Set a daily limit to stay accountable",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(20.dp))
            Text("Quick add", style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PRESET_HABITS.forEach { (presetName, presetEmoji, presetCost) ->
                    FilterChip(
                        selected = name == presetName,
                        onClick = { name = presetName; emoji = presetEmoji; avgCost = presetCost.roundToInt().toString() },
                        label = { Text("$presetEmoji $presetName", style = MaterialTheme.typography.bodySmall) }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Habit name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = limit,
                    onValueChange = { limit = it },
                    label = { Text("Daily limit") },
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(
                    value = avgCost,
                    onValueChange = { avgCost = it },
                    label = { Text("Avg cost (₹)") },
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            }

            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(Modifier.height(24.dp))
            Button(
                onClick = {
                    onCreate(
                        name,
                        emoji,
                        limit.toIntOrNull() ?: 1,
                        avgCost.toDoubleOrNull() ?: 0.0
                    )
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                enabled = name.isNotBlank()
            ) {
                Text("Start tracking")
            }
        }
    }
}
