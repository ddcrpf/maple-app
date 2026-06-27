package com.finguard.data.persona

import com.finguard.data.mind.FakeMindRepository
import com.finguard.data.mind.MindFact
import com.finguard.data.mind.MindFactType
import com.finguard.ui.money.Transaction
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonaInsightGeneratorTest {

    private fun makeDebit(merchant: String, category: String, amount: Double, timestamp: Long = System.currentTimeMillis()) =
        Transaction(id = "$merchant-$timestamp", amount = amount, merchant = merchant, category = category, timestamp = timestamp, type = "debit")

    @Test
    fun generateMindFacts_returns_empty_for_fewer_than_3_debits() {
        val txns = listOf(makeDebit("Zomato", "food_delivery", 200.0))
        val facts = PersonaInsightGenerator.generateMindFacts(txns)
        assertTrue(facts.isEmpty())
    }

    @Test
    fun generateMindFacts_returns_empty_for_credits_only() {
        val txns = (1..5).map {
            Transaction(id = "c$it", amount = 100.0, merchant = "Bank", category = "income", timestamp = it.toLong(), type = "credit")
        }
        val facts = PersonaInsightGenerator.generateMindFacts(txns)
        assertTrue(facts.isEmpty())
    }

    @Test
    fun generateMindFacts_produces_top_category_pattern() {
        val txns = listOf(
            makeDebit("Zomato", "food_delivery", 500.0),
            makeDebit("Swiggy", "food_delivery", 400.0),
            makeDebit("Amazon", "shopping", 100.0),
            makeDebit("Netflix", "entertainment", 50.0)
        )
        val facts = PersonaInsightGenerator.generateMindFacts(txns)
        val topCat = facts.firstOrNull { it.id == "seed_top_category" }
        assertTrue(topCat != null)
        assertTrue(topCat!!.statement.contains("food delivery"))
        assertEquals(MindFactType.PATTERN, topCat.type)
    }

    @Test
    fun generateMindFacts_detects_frequent_merchant_with_3_or_more_orders() {
        val txns = (1..4).map { makeDebit("Zomato", "food_delivery", 200.0, it.toLong() * 100_000) } +
                listOf(makeDebit("Amazon", "shopping", 100.0))
        val facts = PersonaInsightGenerator.generateMindFacts(txns)
        val merchantFact = facts.firstOrNull { it.id.startsWith("seed_merchant_") }
        assertTrue(merchantFact != null)
        assertTrue(merchantFact!!.statement.contains("Zomato"))
    }

    @Test
    fun generateMindFacts_skips_merchant_with_fewer_than_3_orders() {
        val txns = listOf(
            makeDebit("Zomato", "food_delivery", 200.0, 1L),
            makeDebit("Zomato", "food_delivery", 200.0, 2L),
            makeDebit("Amazon", "shopping", 100.0, 3L)
        )
        val facts = PersonaInsightGenerator.generateMindFacts(txns)
        assertFalse(facts.any { it.id.startsWith("seed_merchant_") })
    }

    @Test
    fun coldStartSeedIfEmpty_writes_when_mind_is_empty() = runTest {
        val repo = FakeMindRepository()
        val txns = (1..5).map { makeDebit("Zomato", "food_delivery", 200.0, it.toLong() * 100_000) }

        PersonaInsightGenerator.coldStartSeedIfEmpty("uid1", txns, repo)

        val facts = repo.readAll("uid1")
        assertTrue(facts.isNotEmpty())
    }

    @Test
    fun coldStartSeedIfEmpty_skips_when_mind_already_has_facts() = runTest {
        val repo = FakeMindRepository()
        repo.writeFact("uid1", MindFact(id = "existing", type = MindFactType.BELIEF, statement = "already there"))
        val txns = (1..5).map { makeDebit("Zomato", "food_delivery", 200.0, it.toLong() * 100_000) }

        PersonaInsightGenerator.coldStartSeedIfEmpty("uid1", txns, repo)

        val facts = repo.readAll("uid1")
        assertEquals(1, facts.size)
        assertEquals("existing", facts.first().id)
    }
}
