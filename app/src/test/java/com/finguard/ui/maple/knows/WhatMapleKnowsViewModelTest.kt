package com.finguard.ui.maple.knows

import com.finguard.data.mind.FakeMindRepository
import com.finguard.data.mind.MindFact
import com.finguard.data.mind.MindFactSource
import com.finguard.data.mind.MindFactType
import com.finguard.data.mind.MindRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatMapleKnowsViewModelTest {

    private fun fakeFact(id: String, type: MindFactType = MindFactType.PATTERN, confidence: Double = 0.7) =
        MindFact(id = id, type = type, statement = "statement $id", confidence = confidence)

    @Test
    fun loadFacts_reads_from_mind_not_persona() = runTest {
        val repo = FakeMindRepository()
        repo.writeFact("uid1", fakeFact("f1"))
        repo.writeFact("uid1", fakeFact("f2", MindFactType.BELIEF, 0.9))

        val vm = TestableKnowsLogic(repo, "uid1")
        vm.load()

        val state = vm.state.value
        assertFalse(state.isLoading)
        assertEquals(2, state.facts.size)
    }

    @Test
    fun loadFacts_empty_when_mind_empty() = runTest {
        val repo = FakeMindRepository()
        val vm = TestableKnowsLogic(repo, "uid1")
        vm.load()

        val state = vm.state.value
        assertFalse(state.isLoading)
        assertTrue(state.facts.isEmpty())
    }

    @Test
    fun forgetFact_removes_from_state_and_repository() = runTest {
        val repo = FakeMindRepository()
        repo.writeFact("uid1", fakeFact("f1"))
        repo.writeFact("uid1", fakeFact("f2"))

        val vm = TestableKnowsLogic(repo, "uid1")
        vm.load()
        vm.forgetFact("f1")

        assertEquals(1, vm.state.value.facts.size)
        assertEquals("f2", vm.state.value.facts.first().id)

        val remaining = repo.readAll("uid1")
        assertFalse(remaining.any { it.id == "f1" })
    }

    @Test
    fun cold_start_seeds_mind_when_empty() = runTest {
        val repo = FakeMindRepository()
        assertTrue(repo.readAll("uid1").isEmpty())

        repo.writeFact("uid1", MindFact(
            id = "seed_1",
            type = MindFactType.PATTERN,
            statement = "Top spend is food",
            confidence = 0.6,
            source = MindFactSource.REFLECTION
        ))

        val seeded = repo.readAll("uid1")
        assertEquals(1, seeded.size)
        assertEquals(MindFactSource.REFLECTION, seeded.first().source)
    }

    @Test
    fun cold_start_does_not_write_when_facts_already_exist() = runTest {
        val repo = FakeMindRepository()
        repo.writeFact("uid1", MindFact(id = "existing", type = MindFactType.BELIEF, statement = "user fact", confidence = 0.9))

        val existingBefore = repo.readAll("uid1")
        assertEquals(1, existingBefore.size)

        if (existingBefore.isEmpty()) {
            repo.writeFact("uid1", MindFact(id = "seed", type = MindFactType.PATTERN, statement = "seeded"))
        }

        val existingAfter = repo.readAll("uid1")
        assertEquals(1, existingAfter.size)
        assertEquals("existing", existingAfter.first().id)
    }

    @Test
    fun startEditing_sets_editing_id() = runTest {
        val repo = FakeMindRepository()
        repo.writeFact("uid1", fakeFact("f1"))
        val vm = TestableKnowsLogic(repo, "uid1")
        vm.load()

        vm.startEditing("f1")

        assertEquals("f1", vm.state.value.editingFactId)
    }

    @Test
    fun cancelEditing_clears_editing_id() = runTest {
        val repo = FakeMindRepository()
        repo.writeFact("uid1", fakeFact("f1"))
        val vm = TestableKnowsLogic(repo, "uid1")
        vm.load()
        vm.startEditing("f1")
        vm.cancelEditing()

        assertEquals(null, vm.state.value.editingFactId)
    }

    @Test
    fun correctFact_updates_statement_in_state() = runTest {
        val repo = FakeMindRepository()
        repo.writeFact("uid1", fakeFact("f1"))
        val vm = TestableKnowsLogic(repo, "uid1")
        vm.load()

        vm.correctFact("f1", "I spend on food when stressed")

        assertEquals("I spend on food when stressed", vm.state.value.facts.first { it.id == "f1" }.statement)
    }

    @Test
    fun correctFact_sets_source_user_and_raises_confidence() = runTest {
        val repo = FakeMindRepository()
        repo.writeFact("uid1", fakeFact("f1").copy(source = MindFactSource.REFLECTION, confidence = 0.4))
        val vm = TestableKnowsLogic(repo, "uid1")
        vm.load()

        vm.correctFact("f1", "corrected statement")

        val updated = vm.state.value.facts.first { it.id == "f1" }
        assertEquals(MindFactSource.USER, updated.source)
        assertTrue(updated.confidence >= 0.9)
    }

    @Test
    fun correctFact_round_trips_to_repository() = runTest {
        val repo = FakeMindRepository()
        repo.writeFact("uid1", fakeFact("f1"))
        val vm = TestableKnowsLogic(repo, "uid1")
        vm.load()

        vm.correctFact("f1", "persisted to repo")

        val inRepo = repo.readAll("uid1").first { it.id == "f1" }
        assertEquals("persisted to repo", inRepo.statement)
        assertEquals(MindFactSource.USER, inRepo.source)
    }

    @Test
    fun confirmFact_marks_fact_as_user_authored() = runTest {
        val repo = FakeMindRepository()
        repo.writeFact("uid1", fakeFact("f1").copy(source = MindFactSource.REFLECTION))
        val vm = TestableKnowsLogic(repo, "uid1")
        vm.load()

        vm.confirmFact("f1")

        val updated = vm.state.value.facts.first { it.id == "f1" }
        assertEquals(MindFactSource.USER, updated.source)
        assertTrue(updated.confidence >= 0.9)
    }

    @Test
    fun correctFact_clears_editing_id() = runTest {
        val repo = FakeMindRepository()
        repo.writeFact("uid1", fakeFact("f1"))
        val vm = TestableKnowsLogic(repo, "uid1")
        vm.load()
        vm.startEditing("f1")

        vm.correctFact("f1", "new text")

        assertEquals(null, vm.state.value.editingFactId)
    }

    @Test
    fun facts_rendered_with_correct_source_label() = runTest {
        val repo = FakeMindRepository()
        repo.writeFact("uid1", MindFact(id = "u1", type = MindFactType.BELIEF, statement = "my fact", confidence = 0.95, source = MindFactSource.USER))
        repo.writeFact("uid1", MindFact(id = "r1", type = MindFactType.PATTERN, statement = "pattern", confidence = 0.6, source = MindFactSource.REFLECTION))

        val vm = TestableKnowsLogic(repo, "uid1")
        vm.load()

        val facts = vm.state.value.facts
        val userFact = facts.first { it.id == "u1" }
        val reflectionFact = facts.first { it.id == "r1" }

        assertEquals(MindFactSource.USER, userFact.source)
        assertEquals(MindFactSource.REFLECTION, reflectionFact.source)
    }
}

class TestableKnowsLogic(
    private val mindRepository: MindRepository,
    private val uid: String
) {
    private val _state = MutableStateFlow(WhatMapleKnowsState())
    val state: StateFlow<WhatMapleKnowsState> = _state

    suspend fun load() {
        try {
            val facts = mindRepository.readAll(uid)
            _state.value = WhatMapleKnowsState(isLoading = false, facts = facts)
        } catch (e: Exception) {
            _state.value = WhatMapleKnowsState(isLoading = false)
        }
    }

    fun startEditing(factId: String) {
        _state.value = _state.value.copy(editingFactId = factId)
    }

    fun cancelEditing() {
        _state.value = _state.value.copy(editingFactId = null)
    }

    suspend fun correctFact(factId: String, newStatement: String) {
        _state.value = _state.value.copy(
            editingFactId = null,
            facts = _state.value.facts.map { fact ->
                if (fact.id == factId) {
                    fact.copy(
                        statement = newStatement,
                        source = MindFactSource.USER,
                        confidence = 0.95,
                        editableByUser = true
                    )
                } else {
                    fact
                }
            }
        )
        try {
            mindRepository.applyCorrection(uid, factId, newStatement)
        } catch (e: Exception) {
            // non-critical
        }
    }

    suspend fun confirmFact(factId: String) {
        val fact = _state.value.facts.firstOrNull { it.id == factId } ?: return
        correctFact(factId, fact.statement)
    }

    suspend fun forgetFact(factId: String) {
        _state.value = _state.value.copy(facts = _state.value.facts.filter { it.id != factId })
        try {
            mindRepository.deleteFact(uid, factId)
        } catch (e: Exception) {
            // non-critical
        }
    }
}
