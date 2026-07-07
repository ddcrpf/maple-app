package com.finguard.ui.guard

import com.finguard.data.mind.MindFact
import com.google.gson.Gson

object SpendingContextBuilder {

    const val MAX_CONTEXT_CHARS = 8000

    data class TxnSnapshot(
        val merchant: String,
        val amount: Double,
        val category: String,
        val daysAgo: Int
    )

    data class VerdictSnapshot(
        val verdict: String,
        val outcome: String,
        val daysAgo: Int
    )

    data class GoalSnapshot(
        val name: String,
        val targetAmount: Double,
        val currentAmount: Double
    )

    data class ContextEventSnapshot(
        val kind: String,
        val title: String,
        val daysFromNow: Int
    )

    data class Input(
        val salary: Double = 0.0,
        val salaryDay: Int = 1,
        val monthlyBudget: Double = 0.0,
        val totalSpent: Double = 0.0,
        val dailyBudget: Double = 0.0,
        val categoryBreakdown: Map<String, Double> = emptyMap(),
        val recentTransactions: List<TxnSnapshot> = emptyList(),
        val recentVerdicts: List<VerdictSnapshot> = emptyList(),
        val mindFacts: List<MindFact> = emptyList(),
        val activeGoals: List<GoalSnapshot> = emptyList(),
        val recentContext: List<ContextEventSnapshot> = emptyList(),
        val purchaseAmount: Double = 0.0,
        val purchaseCategory: String = "",
        val detectedEmotion: String = "",
        val emotionConfidence: Double = 0.0,
        val swiggyConnected: Boolean = false,
    )

    fun assemble(input: Input): Map<String, Any> {
        val result = mutableMapOf<String, Any>()

        result["salary"] = input.salary
        result["salaryDay"] = input.salaryDay
        result["monthlyBudget"] = input.monthlyBudget
        result["totalSpent"] = input.totalSpent
        result["remainingBudget"] = (input.monthlyBudget - input.totalSpent).coerceAtLeast(0.0)
        result["dailyBudget"] = input.dailyBudget
        result["categoryBreakdown"] = input.categoryBreakdown
        result["swiggyConnected"] = input.swiggyConnected

        result["recentTransactions"] = input.recentTransactions.take(10).map { txn ->
            mapOf("merchant" to txn.merchant, "amount" to txn.amount, "category" to txn.category, "daysAgo" to txn.daysAgo)
        }

        result["recentVerdicts"] = input.recentVerdicts.take(5).map { v ->
            mapOf("verdict" to v.verdict, "outcome" to v.outcome, "daysAgo" to v.daysAgo)
        }

        result["mindFacts"] = input.mindFacts.take(5).map { f ->
            mapOf("type" to f.type.name, "statement" to f.statement, "confidence" to f.confidence)
        }

        if (input.recentContext.isNotEmpty()) {
            result["recentContext"] = input.recentContext.take(5).map { e ->
                mapOf("kind" to e.kind, "title" to e.title, "daysFromNow" to e.daysFromNow)
            }
        }

        val conflict = GoalConflictDetector.detect(
            input.purchaseAmount,
            input.activeGoals.map { GoalConflictDetector.GoalSnapshot(it.name, it.targetAmount, it.currentAmount) }
        )
        if (conflict != null) result["goalConflict"] = conflict

        val hint = EmotionModulator.modulationHint(input.detectedEmotion, input.emotionConfidence, input.purchaseCategory)
        if (hint != null) result["toneHint"] = hint

        return result
    }

    fun serializedSize(context: Map<String, Any>): Int = Gson().toJson(context).length
}
