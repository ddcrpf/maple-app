package com.finguard.data.mind

object TreeNoteGenerator {

    fun generate(topFact: MindFact?, health: Float, dailySpendFraction: Float): String {
        val h = health.coerceIn(0f, 1f)
        val d = dailySpendFraction.coerceIn(0f, 1f)

        if (topFact != null) {
            return buildPersonalNote(topFact, h, d)
        }
        return healthNote(h, d)
    }

    private fun buildPersonalNote(fact: MindFact, health: Float, dailySpend: Float): String {
        val snippet = fact.statement.take(60).trimEnd()
        return when {
            dailySpend > 0.9f -> "Today's almost done, budget-wise. \"$snippet\""
            dailySpend > 0.6f -> "Over half today's budget used. Keeping an eye on: \"$snippet\""
            health >= 0.8f -> "On track. Your tree reflects: \"$snippet\""
            health >= 0.5f -> "Holding steady. Rooted in: \"$snippet\""
            health >= 0.3f -> "Getting tight — stay close to: \"$snippet\""
            else -> "Tight month. Don't lose sight of: \"$snippet\""
        }
    }

    private fun healthNote(health: Float, dailySpend: Float): String = when {
        dailySpend > 0.9f && health >= 0.5f -> "Almost at today's limit — still a good month overall."
        dailySpend > 0.9f -> "Today is heavy. Pause before the next one."
        health >= 0.8f -> "Three days on-budget. Something quiet and good."
        health >= 0.5f -> "Balance holds. Keep going."
        health >= 0.3f -> "Getting tight, but recovery is within reach."
        else -> "Tight month. Rent is covered. I have the rest."
    }
}
