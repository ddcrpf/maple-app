package com.finguard.data.mind

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MindRepositoryTest {

    private lateinit var repo: FakeMindRepository

    @Before
    fun setUp() {
        repo = FakeMindRepository()
    }

    @Test
    fun writeFact_returns_generated_id_when_blank() = runTest {
        val fact = MindFact(id = "", type = MindFactType.PATTERN, statement = "eats out when stressed")
        val id = repo.writeFact("uid1", fact)
        assertTrue(id.isNotBlank())
    }

    @Test
    fun writeFact_preserves_explicit_id() = runTest {
        val fact = MindFact(id = "fact-123", type = MindFactType.TRIGGER, statement = "Zomato on stress")
        val id = repo.writeFact("uid1", fact)
        assertEquals("fact-123", id)
    }

    @Test
    fun readAll_returns_all_facts_ordered_by_confidence_descending() = runTest {
        repo.writeFact("uid1", MindFact(id = "a", type = MindFactType.PATTERN, statement = "low", confidence = 0.3))
        repo.writeFact("uid1", MindFact(id = "b", type = MindFactType.PATTERN, statement = "high", confidence = 0.9))
        repo.writeFact("uid1", MindFact(id = "c", type = MindFactType.BELIEF, statement = "mid", confidence = 0.6))

        val all = repo.readAll("uid1")
        assertEquals(3, all.size)
        assertTrue(all[0].confidence >= all[1].confidence)
        assertTrue(all[1].confidence >= all[2].confidence)
    }

    @Test
    fun readSlice_filters_by_type_and_orders_by_confidence() = runTest {
        repo.writeFact("uid1", MindFact(id = "p1", type = MindFactType.PATTERN, statement = "A", confidence = 0.7))
        repo.writeFact("uid1", MindFact(id = "p2", type = MindFactType.PATTERN, statement = "B", confidence = 0.4))
        repo.writeFact("uid1", MindFact(id = "g1", type = MindFactType.GOAL, statement = "C", confidence = 0.9))

        val patterns = repo.readSlice("uid1", MindFactType.PATTERN)
        assertEquals(2, patterns.size)
        assertEquals("A", patterns[0].statement)
        assertEquals("B", patterns[1].statement)

        val goals = repo.readSlice("uid1", MindFactType.GOAL)
        assertEquals(1, goals.size)
        assertEquals("C", goals[0].statement)
    }

    @Test
    fun readAll_returns_empty_for_unknown_uid() = runTest {
        val result = repo.readAll("nonexistent-uid")
        assertTrue(result.isEmpty())
    }

    @Test
    fun applyCorrection_sets_source_user_and_raises_confidence() = runTest {
        repo.writeFact("uid1", MindFact(id = "f1", type = MindFactType.BELIEF, statement = "old", confidence = 0.4, source = MindFactSource.REFLECTION))

        repo.applyCorrection("uid1", "f1", "corrected statement")

        val updated = repo.readAll("uid1").first { it.id == "f1" }
        assertEquals("corrected statement", updated.statement)
        assertEquals(MindFactSource.USER, updated.source)
        assertTrue(updated.confidence >= 0.9)
    }

    @Test
    fun deleteFact_removes_fact_from_store() = runTest {
        repo.writeFact("uid1", MindFact(id = "del1", type = MindFactType.PREFERENCE, statement = "to delete"))
        repo.deleteFact("uid1", "del1")
        val all = repo.readAll("uid1")
        assertNull(all.firstOrNull { it.id == "del1" })
    }

    @Test
    fun facts_are_scoped_per_uid() = runTest {
        repo.writeFact("uid1", MindFact(id = "shared", type = MindFactType.BELIEF, statement = "uid1 fact"))
        val uid2Facts = repo.readAll("uid2")
        assertTrue(uid2Facts.isEmpty())
    }

    @Test
    fun mindfact_has_all_required_fields() {
        val fact = MindFact(
            id = "test",
            type = MindFactType.PATTERN,
            statement = "statement",
            confidence = 0.8,
            evidenceRefs = listOf("ep1", "ep2"),
            relatedFactIds = listOf("f2"),
            source = MindFactSource.REFLECTION,
            editableByUser = true
        )
        assertEquals("test", fact.id)
        assertEquals(MindFactType.PATTERN, fact.type)
        assertEquals("statement", fact.statement)
        assertEquals(0.8, fact.confidence, 0.001)
        assertEquals(listOf("ep1", "ep2"), fact.evidenceRefs)
        assertEquals(listOf("f2"), fact.relatedFactIds)
        assertEquals(MindFactSource.REFLECTION, fact.source)
        assertTrue(fact.editableByUser)
        assertNotNull(fact.updatedAt)
    }

    @Test
    fun all_mind_fact_types_are_defined() {
        val types = MindFactType.values()
        assertEquals(5, types.size)
        assertTrue(MindFactType.PATTERN in types)
        assertTrue(MindFactType.TRIGGER in types)
        assertTrue(MindFactType.GOAL in types)
        assertTrue(MindFactType.PREFERENCE in types)
        assertTrue(MindFactType.BELIEF in types)
    }
}
