package com.finguard.data.persona

import com.finguard.ui.money.Transaction
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import java.time.Instant
import java.time.ZoneId
import java.util.Calendar

class PersonaInsightGenerator(
    private val firestore: FirebaseFirestore
) {
    suspend fun generate(transactions: List<Transaction>, uid: String) {
        val debits = transactions.filter { it.type == "debit" }
        if (debits.size < 3) return  // not enough data yet

        val insights = mutableListOf<Pair<String, Map<String, Any>>>()

        // 1. Top spending category
        val topCategory = debits.groupBy { it.category }
            .maxByOrNull { (_, txns) -> txns.sumOf { it.amount } }
        if (topCategory != null) {
            val (cat, txns) = topCategory
            val total = txns.sumOf { it.amount }
            insights.add("insight_top_category" to mapOf(
                "category" to "Spending Pattern",
                "insight" to "Your top spend this month is ${cat.replace("_", " ")}",
                "howLearned" to "Maple analyzed ${debits.size} transactions — ${cat.replace("_", " ")} accounts for ₹${total.toLong()}",
                "canEdit" to true
            ))
        }

        // 2. Time-of-day pattern
        val zone = ZoneId.systemDefault()
        val eveningCount = debits.count { txn ->
            val hour = Instant.ofEpochMilli(txn.timestamp).atZone(zone).hour
            hour >= 18
        }
        if (eveningCount.toFloat() / debits.size > 0.55f) {
            insights.add("insight_time_of_day" to mapOf(
                "category" to "Spending Pattern",
                "insight" to "You tend to spend in the evenings",
                "howLearned" to "${(eveningCount.toFloat() / debits.size * 100).toInt()}% of your purchases happen after 6pm",
                "canEdit" to true
            ))
        }

        // 3. Food delivery frequency
        val foodDeliveryCount = debits.count { it.category == "food_delivery" }
        if (foodDeliveryCount >= 4) {
            insights.add("insight_food_delivery" to mapOf(
                "category" to "Habit",
                "insight" to "Food delivery is a recurring habit",
                "howLearned" to "You've ordered food delivery $foodDeliveryCount times this month",
                "canEdit" to true
            ))
        }

        // 4. Merchant loyalty — any merchant appearing 3+ times
        val frequentMerchant = debits.groupBy { it.merchant }
            .filter { (_, txns) -> txns.size >= 3 }
            .maxByOrNull { (_, txns) -> txns.size }
        if (frequentMerchant != null) {
            val (merchant, txns) = frequentMerchant
            insights.add("insight_merchant_loyalty" to mapOf(
                "category" to "Habit",
                "insight" to "You're a regular at $merchant",
                "howLearned" to "Maple noticed ${txns.size} orders from $merchant this month",
                "canEdit" to true
            ))
        }

        // 5. Weekend vs weekday spend
        val weekendSpend = debits.filter { txn ->
            val cal = Calendar.getInstance().apply { timeInMillis = txn.timestamp }
            val dow = cal.get(Calendar.DAY_OF_WEEK)
            dow == Calendar.SATURDAY || dow == Calendar.SUNDAY
        }.sumOf { it.amount }
        val weekdaySpend = debits.filter { txn ->
            val cal = Calendar.getInstance().apply { timeInMillis = txn.timestamp }
            val dow = cal.get(Calendar.DAY_OF_WEEK)
            dow != Calendar.SATURDAY && dow != Calendar.SUNDAY
        }.sumOf { it.amount }

        val weekendDays = 2f * 4  // approx 8 weekend days in a month
        val weekdayDays = 22f
        val avgWeekend = if (weekendDays > 0) weekendSpend / weekendDays else 0.0
        val avgWeekday = if (weekdayDays > 0) weekdaySpend / weekdayDays else 0.0
        if (avgWeekend > avgWeekday * 1.4 && weekendSpend > 0) {
            val pct = ((avgWeekend / avgWeekday - 1) * 100).toInt()
            insights.add("insight_weekend_spike" to mapOf(
                "category" to "Spending Pattern",
                "insight" to "Your weekend spending is noticeably higher",
                "howLearned" to "Average weekend spend is ${pct}% higher than weekdays",
                "canEdit" to true
            ))
        }

        // Write all insights to Firestore (merge so re-runs update rather than duplicate)
        insights.forEach { (id, data) ->
            try {
                firestore.collection("users").document(uid)
                    .collection("persona").document(id)
                    .set(data, SetOptions.merge())
                    .await()
            } catch (e: Exception) {
                // non-critical — insights are best-effort
            }
        }
    }
}
