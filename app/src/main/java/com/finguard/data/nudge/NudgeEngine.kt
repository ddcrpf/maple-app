package com.finguard.data.nudge

import com.google.firebase.Timestamp

class NudgeEngine(
    private val nudgeRepository: NudgeRepository,
    private val uid: String
) {
    sealed class Decision {
        abstract val nudgeKey: String
        val nudgeFired: Boolean get() = this is Fire

        data class Fire(override val nudgeKey: String) : Decision()
        data class Skip(override val nudgeKey: String) : Decision()
    }

    suspend fun evaluate(
        categoryKey: String,
        categorySpend: Double,
        categoryBudget: Double,
        dayOfMonth: Int
    ): Decision {
        val key = nudgeKey(categoryKey)
        if (!shouldCheck(categorySpend, categoryBudget, dayOfMonth)) return Decision.Skip(key)

        val existing = nudgeRepository.readNudge(uid, key)
        if (existing != null) return Decision.Skip(key)

        nudgeRepository.writeNudge(
            uid,
            Nudge(
                id = key,
                type = NudgeType.BUDGET_THRESHOLD,
                payload = "category=$categoryKey spend=$categorySpend budget=$categoryBudget",
                sentAt = Timestamp.now(),
                outcome = NudgeOutcome.UNKNOWN
            )
        )
        return Decision.Fire(key)
    }

    companion object {
        const val THRESHOLD = 0.70f
        const val MAX_DAY = 20

        fun nudgeKey(categoryKey: String): String = "budget_threshold_$categoryKey"

        fun shouldCheck(spend: Double, budget: Double, dayOfMonth: Int): Boolean {
            if (dayOfMonth > MAX_DAY) return false
            if (budget <= 0.0) return false
            return (spend / budget).toFloat() >= THRESHOLD
        }
    }
}
