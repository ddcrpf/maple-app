package com.finguard.ui.history

import android.Manifest
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Sync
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
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.MultiplePermissionsState
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun HistoryScreen(viewModel: HistoryViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    val smsPermissions = rememberMultiplePermissionsState(
        listOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS)
    )
    var showDebugLog by remember { mutableStateOf(false) }

    LaunchedEffect(state.syncResult) {
        if (state.syncResult != null) {
            kotlinx.coroutines.delay(6000)
            viewModel.clearSyncResult()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(52.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Transactions", style = MapleTheme.type.h2, fontWeight = FontWeight.Bold)
                Text(
                    "Auto-captured from bank SMS",
                    style = MapleTheme.type.body,
                    color = MapleTheme.colors.onCanvasMuted
                )
            }
            if (smsPermissions.allPermissionsGranted) {
                IconButton(
                    onClick = { viewModel.syncRecentSms() },
                    enabled = !state.isSyncing
                ) {
                    if (state.isSyncing) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.Sync, contentDescription = "Sync SMS", tint = MapleTheme.colors.mapleCore)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (!smsPermissions.allPermissionsGranted) {
            SmsPermissionCard(smsPermissions)
            Spacer(Modifier.height(12.dp))
        }

        // Sync result banner
        state.syncResult?.let { result ->
            SyncResultBanner(
                result = result,
                showDebug = showDebugLog,
                onToggleDebug = { showDebugLog = !showDebugLog }
            )
            Spacer(Modifier.height(12.dp))
        }

        when {
            state.isLoading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            state.transactions.isEmpty() -> {
                EmptyState(smsPermissions.allPermissionsGranted)
            }
            else -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.transactions) { txn ->
                        TransactionRow(txn)
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }
}

@Composable
private fun SyncResultBanner(result: SyncResult, showDebug: Boolean, onToggleDebug: () -> Unit) {
    val color = when {
        result.added > 0 -> MapleTheme.colors.surface
        else -> MapleTheme.colors.barkSoft
    }
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = color)) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                when {
                    result.scanned == 0 -> "No SMS in the last hour"
                    result.added > 0 -> "Synced: ${result.added} new transaction${if (result.added > 1) "s" else ""} added"
                    else -> "Nothing new — ${result.scanned} SMS scanned, 0 spending SMS found"
                },
                style = MapleTheme.type.body,
                fontWeight = FontWeight.Medium
            )
            if (result.skipped > 0) {
                Text("${result.skipped} already saved (skipped)", style = MapleTheme.type.caption, color = MapleTheme.colors.onCanvasMuted)
            }
            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = onToggleDebug,
                modifier = Modifier.padding(0.dp),
                contentPadding = PaddingValues(0.dp)
            ) {
                Text(
                    if (showDebug) "Hide SMS log" else "Show SMS log (${result.scanned} messages)",
                    style = MapleTheme.type.caption
                )
            }
            if (showDebug) {
                Spacer(Modifier.height(4.dp))
                result.debugMessages.forEach { line ->
                    Text(
                        line,
                        style = MapleTheme.type.caption,
                        color = if (line.startsWith("[MATCH]")) MapleTheme.colors.mapleCore
                                else MapleTheme.colors.onCanvasMuted.copy(alpha = 0.6f),
                        modifier = Modifier.padding(vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
private fun SmsPermissionCard(smsPermissions: MultiplePermissionsState) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MapleTheme.colors.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Enable SMS tracking", style = MapleTheme.type.label, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                "Allow FinGuard to read bank SMS so your spending is captured automatically.",
                style = MapleTheme.type.caption,
                color = MapleTheme.colors.onCanvas.copy(alpha = 0.8f)
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = { smsPermissions.launchMultiplePermissionRequest() }, modifier = Modifier.fillMaxWidth()) {
                Text("Grant SMS permission")
            }
        }
    }
}

@Composable
private fun EmptyState(smsGranted: Boolean) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (smsGranted) "No transactions yet" else "SMS access needed",
                style = MapleTheme.type.title,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (smsGranted)
                    "Tap the sync icon above to scan recent messages, or transactions will appear automatically from new bank SMS."
                else
                    "Grant SMS permission above to start tracking your spending.",
                style = MapleTheme.type.caption,
                color = MapleTheme.colors.onCanvasMuted
            )
        }
    }
}

@Composable
private fun TransactionRow(txn: TransactionItem) {
    val categoryColor = categoryColor(txn.category)
    val time = Instant.ofEpochMilli(txn.timestamp)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("d MMM, h:mm a"))

    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(categoryColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Text(categoryEmoji(txn.category), style = MapleTheme.type.label)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    txn.merchant.replaceFirstChar { it.uppercase() },
                    style = MapleTheme.type.body,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    "${txn.category.replace("_", " ").replaceFirstChar { it.uppercase() }} · $time",
                    style = MapleTheme.type.caption,
                    color = MapleTheme.colors.onCanvasMuted
                )
                if (txn.bank.isNotEmpty()) {
                    Text(
                        txn.bank,
                        style = MapleTheme.type.caption,
                        color = MapleTheme.colors.onCanvasMuted.copy(alpha = 0.6f)
                    )
                }
            }
            Text(
                "-₹${txn.amount.toLong()}",
                style = MapleTheme.type.label,
                fontWeight = FontWeight.Bold,
                color = MapleTheme.colors.caution
            )
        }
    }
}

private fun categoryColor(category: String): Color = when (category) {
    "food_delivery" -> Color(0xFFFF6B35)
    "grocery" -> Color(0xFF22C55E)
    "travel" -> Color(0xFF3B82F6)
    "fuel" -> Color(0xFF8B5CF6)
    "tobacco" -> Color(0xFF6B7280)
    "entertainment" -> Color(0xFFEC4899)
    "utilities" -> Color(0xFF14B8A6)
    "shopping" -> Color(0xFFF59E0B)
    "health" -> Color(0xFFEF4444)
    "food" -> Color(0xFFFF6B35)
    "recharge" -> Color(0xFF06B6D4)
    "transfer" -> Color(0xFF64748B)
    else -> Color(0xFF9CA3AF)
}

private fun categoryEmoji(category: String): String = when (category) {
    "food_delivery" -> "🛵"
    "grocery" -> "🛒"
    "travel" -> "🚌"
    "fuel" -> "⛽"
    "tobacco" -> "🚬"
    "entertainment" -> "🎬"
    "utilities" -> "💡"
    "shopping" -> "🛍"
    "health" -> "💊"
    "food" -> "🍽"
    "recharge" -> "📱"
    "transfer" -> "↔️"
    "atm" -> "🏧"
    else -> "💳"
}
