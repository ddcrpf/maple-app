package com.finguard.ui.analytics

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.finguard.ui.maple.theme.MapleTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@Composable
fun AnalyticsScreen(viewModel: AnalyticsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item { Spacer(Modifier.height(52.dp)) }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Analytics", style = MapleTheme.type.h2, fontWeight = FontWeight.Bold)
                    Text(
                        "${state.txnCount} transactions",
                        style = MapleTheme.type.body,
                        color = MapleTheme.colors.onCanvasMuted
                    )
                }
                MonthSelector(
                    month = state.month,
                    onPrev = viewModel::previousMonth,
                    onNext = viewModel::nextMonth
                )
            }
        }

        if (state.isLoading) {
            item {
                Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            return@LazyColumn
        }

        if (state.totalSpent == 0.0) {
            item {
                Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "No transactions for this month.\nUse the sync button in Transactions to import recent spending.",
                        style = MapleTheme.type.body,
                        color = MapleTheme.colors.onCanvasMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
            return@LazyColumn
        }

        item { SummaryCard(state) }

        if (state.categoryBreakdown.isNotEmpty()) {
            item { CategorySection(state.categoryBreakdown) }
        }

        if (state.topMerchants.isNotEmpty()) {
            item { MerchantSection(state.topMerchants) }
        }

        if (state.dailySpend.isNotEmpty()) {
            item { DailySpendChart(state.dailySpend, state.month) }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun MonthSelector(month: YearMonth, onPrev: () -> Unit, onNext: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrev, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous month", modifier = Modifier.size(20.dp))
        }
        Text(
            month.format(DateTimeFormatter.ofPattern("MMM yyyy")),
            style = MapleTheme.type.label,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(72.dp),
            textAlign = TextAlign.Center
        )
        IconButton(
            onClick = onNext,
            modifier = Modifier.size(32.dp),
            enabled = month < YearMonth.now()
        ) {
            Icon(Icons.Filled.ChevronRight, contentDescription = "Next month", modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun SummaryCard(state: AnalyticsState) {
    val fraction = if (state.totalBudget > 0) (state.totalSpent / state.totalBudget).toFloat().coerceIn(0f, 1f) else 0f
    val barColor = when {
        fraction > 0.85f -> MapleTheme.colors.caution
        fraction > 0.65f -> Color(0xFFF59E0B)
        else -> Color(0xFF22C55E)
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("Total spent", style = MapleTheme.type.label, color = MapleTheme.colors.onCanvasMuted)
                    Text("₹${state.totalSpent.toLong()}", style = MapleTheme.type.h2, fontWeight = FontWeight.Bold)
                }
                if (state.totalBudget > 0) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text("of budget", style = MapleTheme.type.label, color = MapleTheme.colors.onCanvasMuted)
                        Text(
                            "${(fraction * 100).toInt()}%",
                            style = MapleTheme.type.h2,
                            fontWeight = FontWeight.Bold,
                            color = barColor
                        )
                    }
                }
            }
            if (state.totalBudget > 0) {
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = barColor,
                    trackColor = MapleTheme.colors.barkSoft
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "₹${(state.totalBudget - state.totalSpent).coerceAtLeast(0.0).toLong()} remaining of ₹${state.totalBudget.toLong()}",
                    style = MapleTheme.type.caption,
                    color = MapleTheme.colors.onCanvasMuted
                )
            }
        }
    }
}

@Composable
private fun CategorySection(breakdown: List<CategorySpend>) {
    val maxAmount = breakdown.maxOf { it.amount }

    Column {
        Text("By category", style = MapleTheme.type.title, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                breakdown.forEach { item ->
                    CategoryBar(item = item, maxAmount = maxAmount)
                }
            }
        }
    }
}

@Composable
private fun CategoryBar(item: CategorySpend, maxAmount: Double) {
    val fraction = (item.amount / maxAmount).toFloat()
    val color = categoryColor(item.category)

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(categoryEmoji(item.category), fontSize = 16.sp)
                Text(
                    item.category.replace("_", " ").replaceFirstChar { it.uppercase() },
                    style = MapleTheme.type.body,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    "${item.count}x",
                    style = MapleTheme.type.caption,
                    color = MapleTheme.colors.onCanvasMuted
                )
            }
            Text(
                "₹${item.amount.toLong()}",
                style = MapleTheme.type.body,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MapleTheme.colors.barkSoft)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(color)
            )
        }
    }
}

@Composable
private fun MerchantSection(merchants: List<MerchantSpend>) {
    Column {
        Text("Top merchants", style = MapleTheme.type.title, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                merchants.forEachIndexed { index, merchant ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(28.dp).clip(CircleShape)
                                .background(MapleTheme.colors.surface),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "${index + 1}",
                                style = MapleTheme.type.caption,
                                fontWeight = FontWeight.Bold,
                                color = MapleTheme.colors.onCanvas
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                merchant.merchant.replaceFirstChar { it.uppercase() }.take(28),
                                style = MapleTheme.type.body,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                "${merchant.count} transaction${if (merchant.count > 1) "s" else ""}",
                                style = MapleTheme.type.caption,
                                color = MapleTheme.colors.onCanvasMuted
                            )
                        }
                        Text(
                            "₹${merchant.amount.toLong()}",
                            style = MapleTheme.type.body,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (index < merchants.lastIndex) HorizontalDivider(thickness = 0.5.dp)
                }
            }
        }
    }
}

@Composable
private fun DailySpendChart(dailySpend: Map<Int, Double>, month: YearMonth) {
    val daysInMonth = month.lengthOfMonth()
    val maxSpend = dailySpend.values.maxOrNull()?.takeIf { it > 0 } ?: 1.0

    Column {
        Text("Daily spending", style = MapleTheme.type.title, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(80.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    for (day in 1..daysInMonth) {
                        val amount = dailySpend[day] ?: 0.0
                        val fraction = (amount / maxSpend).toFloat().coerceIn(0f, 1f)
                        val color = when {
                            amount == 0.0 -> MapleTheme.colors.barkSoft
                            fraction > 0.85f -> MapleTheme.colors.caution
                            fraction > 0.5f -> Color(0xFFF59E0B)
                            else -> Color(0xFF22C55E)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(fraction.coerceAtLeast(0.04f))
                                .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                                .background(color)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("1", style = MapleTheme.type.caption, color = MapleTheme.colors.onCanvasMuted)
                    Text("${daysInMonth / 2}", style = MapleTheme.type.caption, color = MapleTheme.colors.onCanvasMuted)
                    Text("$daysInMonth", style = MapleTheme.type.caption, color = MapleTheme.colors.onCanvasMuted)
                }
                if (dailySpend.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    val maxDay = dailySpend.maxByOrNull { it.value }
                    if (maxDay != null) {
                        Text(
                            "Highest spend: Day ${maxDay.key} — ₹${maxDay.value.toLong()}",
                            style = MapleTheme.type.caption,
                            color = MapleTheme.colors.onCanvasMuted
                        )
                    }
                }
            }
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
