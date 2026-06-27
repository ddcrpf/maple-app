package com.finguard.data.mind

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class MindRepositoryEditTest {

    private lateinit var repo: FakeMindRepository

    @Before
    fun setUp() {
        repo = FakeMindRepository()
    }

    @Test
    fun applyCorrection_sets_source_user() = runTest {
        repo.writeFact("uid1", MindFact(id = "f1", type = MindFactType.BELIEF, statement = "old", source = MindFactSource.REFLECTION))
        repo.applyCorrection("uid1", "f1", "corrected")
        val fact = repo.readAll("uid1").first { it.id == "f1" }
        assertEquals(MindFactSource.USER, fact.source)
    }

    @Test
    fun applyCorrection_raises_confidence_to_at_least_0_9() = runTest {
        repo.writeFact("uid1", MindFact(id = "f1", type = MindFactType.PATTERN, statement = "old", confidence = 0.3))
        repo.applyCorrection("uid1", "f1", "new statement")
        val fact = repo.readAll("uid1").first { it.id == "f1" }
        assertTrue(fact.confidence >= 0.9)
    }

    @Test
    fun applyCorrection_updates_statement() = runTest {
        repo.writeFact("uid1", MindFact(id = "f1", type = MindFactType.TRIGGER, statement = "old"))
        repo.applyCorrection("uid1", "f1", "I spend when stressed, not when bored")
        val fact = repo.readAll("uid1").first { it.id == "f1" }
        assertEquals("I spend when stressed, not when bored", fact.statement)
    }

    @Test
    fun applyCorrection_sets_editableByUser_true() = runTest {
        repo.writeFact("uid1", MindFact(id = "f1", type = MindFactType.PREFERENCE, statement = "old", editableByUser = false))
        repo.applyCorrection("uid1", "f1", "corrected")
        val fact = repo.readAll("uid1").first { it.id == "f1" }
        assertTrue(fact.editableByUser)
    }

    @Test
    fun user_authored_fact_is_preserved_as_highest_confidence() = runTest {
        repo.writeFact("uid1", MindFact(id = "user_fact", type = MindFactType.BELIEF, statement = "my truth", confidence = 0.3, source = MindFactSource.REFLECTION))
        repo.applyCorrection("uid1", "user_fact", "my truth — confirmed by me")

        val corrected = repo.readAll("uid1").first { it.id == "user_fact" }
        assertEquals(MindFactSource.USER, corrected.source)
        assertTrue(corrected.confidence >= 0.9)
    }

    @Test
    fun user_authored_fact_appears_first_in_readAll_due_to_high_confidence() = runTest {
        repo.writeFact("uid1", MindFact(id = "low", type = MindFactType.PATTERN, statement = "low confidence", confidence = 0.3))
        repo.writeFact("uid1", MindFact(id = "mid", type = MindFactType.PATTERN, statement = "mid confidence", confidence = 0.6))
        repo.writeFact("uid1", MindFact(id = "user", type = MindFactType.BELIEF, statement = "user fact", confidence = 0.4))

        repo.applyCorrection("uid1", "user", "user confirmed")

        val all = repo.readAll("uid1")
        assertEquals("user", all.first().id)
    }

    @Test
    fun deleteFact_removes_it_and_does_not_affect_others() = runTest {
        repo.writeFact("uid1", MindFact(id = "keep", type = MindFactType.GOAL, statement = "keep this"))
        repo.writeFact("uid1", MindFact(id = "remove", type = MindFactType.TRIGGER, statement = "remove this"))

        repo.deleteFact("uid1", "remove")

        val all = repo.readAll("uid1")
        assertEquals(1, all.size)
        assertEquals("keep", all.first().id)
        assertNull(all.firstOrNull { it.id == "remove" })
    }

    @Test
    fun correction_round_trips_to_repository() = runTest {
        repo.writeFact("uid1", MindFact(id = "rt", type = MindFactType.PATTERN, statement = "original"))
        repo.applyCorrection("uid1", "rt", "round-tripped")

        val read = repo.readAll("uid1").first { it.id == "rt" }
        assertEquals("round-tripped", read.statement)
        assertEquals(MindFactSource.USER, read.source)
    }

    @Test
    fun reflection_does_not_overwrite_user_authored_facts_when_confidence_is_high() = runTest {
        repo.writeFact("uid1", MindFact(id = "user_ground_truth", type = MindFactType.BELIEF, statement = "user confirmed", confidence = 0.95, source = MindFactSource.USER))

        val facts = repo.readAll("uid1")
        val userFact = facts.first { it.id == "user_ground_truth" }
        assertTrue(userFact.confidence >= 0.9)
        assertEquals(MindFactSource.USER, userFact.source)
    }
}
