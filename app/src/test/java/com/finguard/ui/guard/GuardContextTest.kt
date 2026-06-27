package com.finguard.ui.guard

import com.finguard.data.mind.MindFact
import com.finguard.data.mind.MindFactSource
import com.finguard.data.mind.MindFactType
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GuardContextTest {

    private fun makeVerdict(verdict: String, outcome: String, daysAgo: Int) =
        SpendingContextBuilder.VerdictSnapshot(verdict, outcome, daysAgo)

    private fun makeFact(statement: String, type: MindFactType = MindFactType.GOAL) = MindFact(
        id = "f1", type = type, statement = statement, confidence = 0.8,
        source = MindFactSource.REFLECTION, updatedAt = Timestamp.now()
    )

    private fun baseInput() = SpendingContextBuilder.Input(
        salary = 50000.0,
        salaryDay = 1,
        monthlyBudget = 30000.0,
        totalSpent = 15000.0,
        dailyBudget = 1000.0
    )

    @Test
    fun assemble_contains_salary_field() {
        val result = SpendingContextBuilder.assemble(baseInput())
        assertEquals(50000.0, result["salary"])
    }

    @Test
    fun assemble_contains_recent_verdicts_with_outcome() {
        val input = baseInput().copy(
            recentVerdicts = listOf(
                makeVerdict("APPROVE", "FOLLOWED", 2),
                makeVerdict("DENY", "IGNORED", 5)
            )
        )
        val result = SpendingContextBuilder.assemble(input)
        @Suppress("UNCHECKED_CAST")
        val verdicts = result["recentVerdicts"] as List<Map<String, Any>>
        assertEquals(2, verdicts.size)
        assertEquals("FOLLOWED", verdicts[0]["outcome"])
        assertEquals("IGNORED", verdicts[1]["outcome"])
    }

    @Test
    fun assemble_contains_mind_facts() {
        val input = baseInput().copy(
            mindFacts = listOf(makeFact("Save for Europe trip"), makeFact("I spend when tired", MindFactType.PATTERN))
        )
        val result = SpendingContextBuilder.assemble(input)
        @Suppress("UNCHECKED_CAST")
        val facts = result["mindFacts"] as List<Map<String, Any>>
        assertEquals(2, facts.size)
        assertEquals("Save for Europe trip", facts[0]["statement"])
    }

    @Test
    fun assemble_caps_verdicts_at_5() {
        val input = baseInput().copy(
            recentVerdicts = (1..10).map { makeVerdict("APPROVE", "UNKNOWN", it) }
        )
        val result = SpendingContextBuilder.assemble(input)
        @Suppress("UNCHECKED_CAST")
        val verdicts = result["recentVerdicts"] as List<*>
        assertEquals(5, verdicts.size)
    }

    @Test
    fun assemble_caps_mind_facts_at_5() {
        val input = baseInput().copy(
            mindFacts = (1..8).map { makeFact("fact $it") }
        )
        val result = SpendingContextBuilder.assemble(input)
        @Suppress("UNCHECKED_CAST")
        val facts = result["mindFacts"] as List<*>
        assertEquals(5, facts.size)
    }

    @Test
    fun serialized_size_stays_under_8000_chars_with_full_context() {
        val input = baseInput().copy(
            recentVerdicts = (1..5).map { makeVerdict("APPROVE", "FOLLOWED", it) },
            mindFacts = (1..5).map { makeFact("statement $it".padEnd(80)) },
            recentTransactions = (1..10).map {
                SpendingContextBuilder.TxnSnapshot("Merchant $it", 500.0, "food", it)
            }
        )
        val result = SpendingContextBuilder.assemble(input)
        val size = SpendingContextBuilder.serializedSize(result)
        assertTrue("context size $size exceeds 8000", size < SpendingContextBuilder.MAX_CONTEXT_CHARS)
    }

    @Test
    fun remaining_budget_is_computed_correctly() {
        val input = baseInput().copy(monthlyBudget = 30000.0, totalSpent = 15000.0)
        val result = SpendingContextBuilder.assemble(input)
        assertEquals(15000.0, result["remainingBudget"])
    }

    @Test
    fun remaining_budget_is_never_negative() {
        val input = baseInput().copy(monthlyBudget = 10000.0, totalSpent = 15000.0)
        val result = SpendingContextBuilder.assemble(input)
        assertEquals(0.0, result["remainingBudget"])
    }
}
