package com.finguard.ui.money

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.finguard.ui.maple.components.LeafFallLoader
import com.finguard.ui.maple.components.MapleCard
import com.finguard.ui.maple.components.OrganicProgress
import com.finguard.ui.maple.theme.MapleTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// ---- Tab definition ---------------------------------------------------------

private enum class MoneyTab { Transactions, Insights }

// ---- Screen entry point -----------------------------------------------------

@Composable
fun MoneyScreen(viewModel: MoneyViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    val colors = MapleTheme.colors
    val space = MapleTheme.space
    var activeTab by remember { mutableStateOf(MoneyTab.Transactions) }

    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.startSmsScan()
    }
    val onScanClick: () -> Unit = {
        val hasPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) viewModel.startSmsScan()
        else permissionLauncher.launch(Manifest.permission.READ_SMS)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        Spacer(Modifier.height(space.xl))

        Row(modifier = Modifier.padding(horizontal = space.lg)) {
            Text(text = "MONEY", style = MapleTheme.type.label, color = colors.onCanvasMuted)
        }

        Spacer(Modifier.height(space.md))

        SegmentedToggle(
            activeTab = activeTab,
            onSelect = { activeTab = it },
            modifier = Modifier.padding(horizontal = space.lg)
        )

        Spacer(Modifier.height(space.md))

        if (state.isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                LeafFallLoader(size = 56.dp)
            }
        } else {
            when (activeTab) {
                MoneyTab.Transactions -> TransactionsContent(
                    state = state,
                    onScanClick = onScanClick
                )
                MoneyTab.Insights -> InsightsContent(state)
            }
        }
    }
}

// ---- Segmented toggle -------------------------------------------------------

@Composable
private fun SegmentedToggle(
    activeTab: MoneyTab,
    onSelect: (MoneyTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MapleTheme.colors
    val space = MapleTheme.space
    val tabs = MoneyTab.values()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.barkSoft)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        tabs.forEach { tab ->
            val isActive = tab == activeTab
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isActive) colors.barkLine else Color.Transparent)
                    .clickable { onSelect(tab) }
                    .padding(vertical = space.xs, horizontal = space.sm),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tab.name,
                    style = MapleTheme.type.label,
                    color = if (isActive) colors.onCanvas else colors.onCanvasMuted
                )
            }
        }
    }
}

// ---- Transactions tab -------------------------------------------------------

@Composable
private fun TransactionsContent(state: MoneyState, onScanClick: () -> Unit) {
    val space = MapleTheme.space
    val colors = MapleTheme.colors

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = space.lg),
        verticalArrangement = Arrangement.spacedBy(space.md)
    ) {
        item {
            SmsScanBanner(scanStatus = state.scanStatus, onScanClick = onScanClick)
        }

        if (state.transactions.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = space.xxl),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Abhi tak koi transaction nahi.\nMessages scan karo ya kharcha add karo.",
                        style = MapleTheme.type.body,
                        color = colors.onCanvasMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            val grouped = groupByDay(state.transactions)
            grouped.forEach { (label, dayTransactions) ->
                item(key = "header_$label") {
                    DayHeaderRow(
                        label = label,
                        total = dayTransactions.filter { it.type == "debit" }.sumOf { it.amount }
                    )
                }
                item(key = "card_$label") {
                    DayTransactionCard(transactions = dayTransactions)
                }
            }
        }

        item { Spacer(Modifier.height(space.xl)) }
    }
}

// ---- SMS Scan Banner --------------------------------------------------------

@Composable
private fun SmsScanBanner(scanStatus: ScanStatus, onScanClick: () -> Unit) {
    val colors = MapleTheme.colors
    val space = MapleTheme.space

    when (scanStatus) {
        is ScanStatus.Idle -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.5.dp, colors.barkLine, MapleTheme.shapes.sm)
                    .background(colors.barkSoft, MapleTheme.shapes.sm)
                    .clickable(onClick = onScanClick)
                    .padding(horizontal = space.md, vertical = space.sm),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "Messages se transactions fetch karo",
                        style = MapleTheme.type.label,
                        color = colors.onCanvas
                    )
                    Text(
                        "Salary date se aaj tak sab bank + CC",
                        style = MapleTheme.type.caption,
                        color = colors.onCanvasMuted
                    )
                }
                Text("→", style = MapleTheme.type.title, color = colors.mapleGlow)
            }
        }

        is ScanStatus.Scanning -> {
            MapleCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(space.md)
                ) {
                    LeafFallLoader(size = 32.dp)
                    Column {
                        Text("Scan chal raha hai...", style = MapleTheme.type.bodyEmphasis, color = colors.onCanvas)
                        Text(scanStatus.message, style = MapleTheme.type.caption, color = colors.onCanvasMuted)
                    }
                }
            }
        }

        is ScanStatus.Done -> {
            MapleCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Transactions updated", style = MapleTheme.type.bodyEmphasis, color = colors.sapBright)
                        Text(scanStatus.summary, style = MapleTheme.type.caption, color = colors.onCanvasMuted)
                    }
                    Text(
                        "Re-scan",
                        style = MapleTheme.type.caption,
                        color = colors.mapleGlow,
                        modifier = Modifier
                            .border(0.5.dp, colors.barkLine, MapleTheme.shapes.sm)
                            .background(colors.barkSoft, MapleTheme.shapes.sm)
                            .clickable(onClick = onScanClick)
                            .padding(horizontal = space.sm, vertical = space.xxs)
                    )
                }
            }
        }

        is ScanStatus.Error -> {
            MapleCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Scan nahi hua", style = MapleTheme.type.bodyEmphasis, color = colors.caution)
                        Text(scanStatus.message, style = MapleTheme.type.caption, color = colors.onCanvasMuted)
                    }
                    Text(
                        "Retry",
                        style = MapleTheme.type.caption,
                        color = colors.mapleGlow,
                        modifier = Modifier
                            .border(0.5.dp, colors.barkLine, MapleTheme.shapes.sm)
                            .background(colors.barkSoft, MapleTheme.shapes.sm)
                            .clickable(onClick = onScanClick)
                            .padding(horizontal = space.sm, vertical = space.xxs)
                    )
                }
            }
        }
    }
}

@Composable
private fun DayHeaderRow(label: String, total: Double) {
    val colors = MapleTheme.colors
    val space = MapleTheme.space
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = space.xxs),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label.uppercase(Locale.getDefault()), style = MapleTheme.type.label, color = colors.onCanvasMuted)
        if (total > 0) {
            Text(formatRupee(total), style = MapleTheme.type.number, color = colors.onCanvasMuted)
        }
    }
}

@Composable
private fun DayTransactionCard(transactions: List<Transaction>) {
    val colors = MapleTheme.colors
    val space = MapleTheme.space

    MapleCard {
        transactions.forEachIndexed { index, txn ->
            if (index > 0) {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.5.dp)
                        .background(colors.line)
                )
            }
            TransactionRow(txn = txn)
            if (index < transactions.lastIndex) {
                Spacer(Modifier.height(space.sm))
            }
        }
    }
}

@Composable
private fun TransactionRow(txn: Transaction) {
    val colors = MapleTheme.colors
    val space = MapleTheme.space
    val isCredit = txn.type == "credit"
    val isLargeDebit = !isCredit && txn.amount >= 1000.0

    val amountColor = when {
        isCredit -> colors.sapBright
        isLargeDebit -> colors.caution
        else -> colors.onCanvas
    }
    val amountPrefix = if (isCredit) "+" else ""
    val badgeBg = if (isCredit) colors.sapGreen.copy(alpha = 0.18f) else colors.barkSoft

    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(badgeBg),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = categoryIcon(txn.category, isCredit),
                style = MapleTheme.type.label,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.width(space.sm))
        Column(modifier = Modifier.weight(1f)) {
            Text(txn.merchant, style = MapleTheme.type.bodyEmphasis, color = colors.onCanvas)
            val subtitle = buildString {
                append(txn.category)
                if (txn.bank.isNotBlank()) append(" · ${txn.bank}")
            }
            Text(subtitle, style = MapleTheme.type.caption, color = colors.onCanvasMuted)
        }
        Text(
            text = "$amountPrefix${formatRupee(txn.amount)}",
            style = MapleTheme.type.number,
            color = amountColor,
            textAlign = TextAlign.End
        )
    }
}

// ---- Insights tab -----------------------------------------------------------

@Composable
private fun InsightsContent(state: MoneyState) {
    val space = MapleTheme.space
    val colors = MapleTheme.colors

    val sortedCategories = state.spendByCategory
        .entries
        .sortedByDescending { it.value }
        .take(6)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = space.lg),
        verticalArrangement = Arrangement.spacedBy(space.md)
    ) {
        item {
            SpendBreakdownBar(sortedCategories = sortedCategories, total = state.totalSpent)
        }

        if (sortedCategories.isNotEmpty()) {
            item {
                Spacer(Modifier.height(space.xs))
                Text(
                    text = "Maple's read",
                    style = MapleTheme.type.label,
                    color = colors.onCanvasMuted,
                    modifier = Modifier.padding(vertical = space.xxs)
                )
            }

            items(sortedCategories, key = { it.key }) { (category, amount) ->
                val pct = if (state.totalSpent > 0) (amount / state.totalSpent * 100).toInt() else 0
                InsightCard(
                    category = category,
                    amount = amount,
                    percentage = pct,
                    note = insightNote(category, amount, pct)
                )
            }
        }

        item { MonthlySummaryCard(state = state) }
        item { Spacer(Modifier.height(space.xl)) }
    }
}

@Composable
private fun SpendBreakdownBar(
    sortedCategories: List<Map.Entry<String, Double>>,
    total: Double
) {
    val colors = MapleTheme.colors
    val space = MapleTheme.space

    val segmentColors = listOf(
        colors.sapGreen,
        colors.sapBright,
        colors.mapleGlow,
        colors.infoSlate,
        colors.caution,
        colors.textMuted
    )

    MapleCard {
        Text("Spending breakdown", style = MapleTheme.type.label, color = colors.onCanvasMuted)
        Spacer(Modifier.height(space.sm))

        if (total > 0 && sortedCategories.isNotEmpty()) {
            val fractions = sortedCategories.map { (_, amt) -> (amt / total).toFloat() }

            androidx.compose.foundation.Canvas(
                modifier = Modifier.fillMaxWidth().height(20.dp)
            ) {
                drawStackedBar(
                    fractions = fractions,
                    colors = segmentColors.take(fractions.size),
                    width = size.width,
                    height = size.height
                )
            }

            Spacer(Modifier.height(space.sm))
            LegendRow(categories = sortedCategories, segmentColors = segmentColors)
        } else {
            Text("No spend data yet.", style = MapleTheme.type.body, color = colors.onCanvasMuted)
        }
    }
}

private fun DrawScope.drawStackedBar(
    fractions: List<Float>,
    colors: List<Color>,
    width: Float,
    height: Float
) {
    val radius = height / 2f
    var x = 0f

    fractions.forEachIndexed { i, frac ->
        val segW = (width * frac).coerceAtLeast(0f)
        if (segW <= 0f) return@forEachIndexed
        val color = colors.getOrNull(i) ?: Color.Gray
        val isFirst = i == 0
        val isLast = i == fractions.lastIndex

        val path = Path().apply {
            val left = x
            val right = x + segW
            val top = 0f
            val bottom = height

            moveTo(left + if (isFirst) radius else 0f, top)
            lineTo(right - if (isLast) radius else 0f, top)
            if (isLast) {
                arcTo(
                    rect = androidx.compose.ui.geometry.Rect(right - height, top, right, bottom),
                    startAngleDegrees = -90f,
                    sweepAngleDegrees = 180f,
                    forceMoveTo = false
                )
            } else {
                lineTo(right, top)
                lineTo(right, bottom)
            }
            lineTo(left + if (isFirst) 0f else 0f, bottom)
            if (isFirst) {
                arcTo(
                    rect = androidx.compose.ui.geometry.Rect(left, top, left + height, bottom),
                    startAngleDegrees = 90f,
                    sweepAngleDegrees = 180f,
                    forceMoveTo = false
                )
            } else {
                lineTo(left, bottom)
                lineTo(left, top)
            }
            close()
        }
        drawPath(path, color = color)
        x += segW
    }
}

@Composable
private fun LegendRow(
    categories: List<Map.Entry<String, Double>>,
    segmentColors: List<Color>
) {
    val colors = MapleTheme.colors
    val space = MapleTheme.space

    Column(verticalArrangement = Arrangement.spacedBy(space.xxs)) {
        categories.forEachIndexed { i, (category, amount) ->
            val dotColor = segmentColors.getOrNull(i) ?: colors.textMuted
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(space.xs)
            ) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dotColor))
                Text(
                    text = category,
                    style = MapleTheme.type.caption,
                    color = colors.onCanvasMuted,
                    modifier = Modifier.weight(1f)
                )
                Text(formatRupee(amount), style = MapleTheme.type.caption, color = colors.onCanvasMuted)
            }
        }
    }
}

@Composable
private fun InsightCard(category: String, amount: Double, percentage: Int, note: String) {
    val colors = MapleTheme.colors
    val space = MapleTheme.space

    MapleCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Text(category, style = MapleTheme.type.title, color = colors.onCanvas)
            Column(horizontalAlignment = Alignment.End) {
                Text(formatRupee(amount), style = MapleTheme.type.number, color = colors.onCanvas)
                Text("$percentage% of spend", style = MapleTheme.type.caption, color = colors.onCanvasMuted)
            }
        }
        Spacer(Modifier.height(space.xs))
        Text(
            text = note,
            style = MapleTheme.type.body.copy(fontStyle = FontStyle.Italic),
            color = colors.onCanvas
        )
    }
}

@Composable
private fun MonthlySummaryCard(state: MoneyState) {
    val colors = MapleTheme.colors
    val space = MapleTheme.space
    val budget = state.monthlyBudget
    val spent = state.totalSpent
    val progress = if (budget > 0) (spent / budget).toFloat().coerceIn(0f, 1f) else 0f
    val pct = (progress * 100).toInt()

    val progressColor = when {
        progress >= 0.9f -> colors.caution
        progress >= 0.7f -> colors.mapleGlow
        else -> colors.sapGreen
    }

    MapleCard {
        Text("This month", style = MapleTheme.type.label, color = colors.onCanvasMuted)
        Spacer(Modifier.height(space.sm))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column {
                Text(formatRupee(spent), style = MapleTheme.type.h2, color = colors.onCanvas)
                Text("spent of ${formatRupee(budget)}", style = MapleTheme.type.caption, color = colors.onCanvasMuted)
            }
            Text("$pct%", style = MapleTheme.type.number, color = progressColor)
        }
        Spacer(Modifier.height(space.sm))
        OrganicProgress(progress = progress, accent = progressColor, height = 14.dp)
    }
}

// ---- Helpers ----------------------------------------------------------------

private fun groupByDay(transactions: List<Transaction>): List<Pair<String, List<Transaction>>> {
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val yesterday = today.minusDays(1)
    val fmt = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())

    return transactions
        .groupBy { txn -> Instant.ofEpochMilli(txn.timestamp).atZone(zone).toLocalDate() }
        .entries
        .sortedByDescending { it.key }
        .map { (date, txns) ->
            val label = when (date) {
                today -> "Today"
                yesterday -> "Yesterday"
                else -> date.format(fmt)
            }
            label to txns.sortedByDescending { it.timestamp }
        }
}

private fun formatRupee(amount: Double): String {
    val long = amount.toLong()
    return if (long >= 1_00_000) "₹%.1fL".format(long.toDouble() / 1_00_000.0)
    else if (long >= 1_000) "₹%,d".format(long)
    else "₹$long"
}

private fun categoryIcon(category: String, isCredit: Boolean = false): String {
    if (isCredit) return "+"
    return when (category.lowercase(Locale.getDefault())) {
        "food", "grocery", "groceries", "food_delivery" -> "F"
        "transport", "travel" -> "T"
        "shopping" -> "S"
        "health", "medical" -> "H"
        "entertainment" -> "E"
        "utilities", "recharge" -> "U"
        "atm" -> "C"
        else -> "•"
    }
}

private fun insightNote(category: String, amount: Double, pct: Int): String {
    val amt = formatRupee(amount)
    return when (category.lowercase(Locale.getDefault())) {
        "food", "grocery", "groceries", "food_delivery" ->
            "Food at $amt this month — $pct% of everything. Delivery ya groceries, kahan ja raha hai zyada?"
        "transport", "travel" ->
            if (pct > 20) "Transport pe $pct% ja raha hai — $amt so far. Mostly rides ya fuel?"
            else "Transport steady hai at $amt. Nothing to worry about here."
        "shopping" -> "Shopping at $amt this month ($pct%). Ek bada buy ya kai chote? Either way, worth a look."
        "health", "medical" -> "Health spend at $amt. Cut mat karo — bas month to month track karo."
        "entertainment" -> "Entertainment at $amt ($pct% of spend). Thodi khushi theek hai. Bas creep mat hone do."
        "utilities", "recharge" -> "Utilities at $amt. Predictable. No action needed."
        else -> "$amt on $category this month — $pct% of total spend."
    }
}
