package com.finguard.ui.guard

object GoalConflictDetector {

    data class GoalSnapshot(
        val name: String,
        val targetAmount: Double,
        val currentAmount: Double
    ) {
        val remaining: Double get() = (targetAmount - currentAmount).coerceAtLeast(0.0)
        val isComplete: Boolean get() = currentAmount >= targetAmount
    }

    fun detect(purchaseAmount: Double, goals: List<GoalSnapshot>): String? {
        if (purchaseAmount <= 0.0 || goals.isEmpty()) return null
        val active = goals.filter { !it.isComplete }
        if (active.isEmpty()) return null
        val closest = active.minBy { it.remaining }
        if (purchaseAmount < closest.remaining * 0.05) return null
        return "this is Rs ${purchaseAmount.toLong()} from your ${closest.name} fund"
    }
}
