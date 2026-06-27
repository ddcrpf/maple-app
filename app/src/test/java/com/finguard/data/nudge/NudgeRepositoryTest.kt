package com.finguard.data.nudge

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class NudgeRepositoryTest {

    private lateinit var repo: FakeNudgeRepository

    @Before
    fun setUp() {
        repo = FakeNudgeRepository()
    }

    @Test
    fun writeNudge_returns_generated_id_when_blank() = runTest {
        val nudge = Nudge(id = "", type = NudgeType.BUDGET_THRESHOLD, payload = "food 70%")
        val id = repo.writeNudge("uid1", nudge)
        assert(id.isNotBlank())
    }

    @Test
    fun writeNudge_preserves_explicit_id() = runTest {
        val nudge = Nudge(id = "nudge-abc", type = NudgeType.APP_OPEN, payload = "Zomato")
        val id = repo.writeNudge("uid1", nudge)
        assertEquals("nudge-abc", id)
    }

    @Test
    fun readNudge_returns_written_nudge() = runTest {
        val nudge = Nudge(id = "n1", type = NudgeType.WEEKLY_PULSE, payload = "weekly")
        repo.writeNudge("uid1", nudge)
        val read = repo.readNudge("uid1", "n1")
        assertNotNull(read)
        assertEquals(NudgeType.WEEKLY_PULSE, read!!.type)
        assertEquals("weekly", read.payload)
    }

    @Test
    fun readNudge_returns_null_for_missing_id() = runTest {
        val result = repo.readNudge("uid1", "nonexistent")
        assertNull(result)
    }

    @Test
    fun nudge_defaults_to_unknown_outcome() = runTest {
        val nudge = Nudge(id = "n2", type = NudgeType.SALARY_DAY)
        repo.writeNudge("uid1", nudge)
        val read = repo.readNudge("uid1", "n2")
        assertEquals(NudgeOutcome.UNKNOWN, read!!.outcome)
    }

    @Test
    fun updateOutcome_transitions_nudge_outcome() = runTest {
        val nudge = Nudge(id = "n3", type = NudgeType.PRE_EMPTIVE, outcome = NudgeOutcome.UNKNOWN)
        repo.writeNudge("uid1", nudge)
        repo.updateOutcome("uid1", "n3", NudgeOutcome.ACTED)
        val updated = repo.readNudge("uid1", "n3")
        assertEquals(NudgeOutcome.ACTED, updated!!.outcome)
    }

    @Test
    fun updateOutcome_to_ignored() = runTest {
        val nudge = Nudge(id = "n4", type = NudgeType.BUDGET_THRESHOLD, outcome = NudgeOutcome.UNKNOWN)
        repo.writeNudge("uid1", nudge)
        repo.updateOutcome("uid1", "n4", NudgeOutcome.IGNORED)
        val updated = repo.readNudge("uid1", "n4")
        assertEquals(NudgeOutcome.IGNORED, updated!!.outcome)
    }

    @Test
    fun nudges_are_scoped_per_uid() = runTest {
        val nudge = Nudge(id = "shared-id", type = NudgeType.BUDGET_THRESHOLD)
        repo.writeNudge("uid1", nudge)
        val uid2Read = repo.readNudge("uid2", "shared-id")
        assertNull(uid2Read)
    }
}

class FakeNudgeRepository : NudgeRepository {
    private val store = mutableMapOf<String, MutableMap<String, Nudge>>()

    override suspend fun writeNudge(uid: String, nudge: Nudge): String {
        val id = nudge.id.ifBlank { java.util.UUID.randomUUID().toString() }
        val doc = nudge.copy(id = id)
        store.getOrPut(uid) { mutableMapOf() }[id] = doc
        return id
    }

    override suspend fun readNudge(uid: String, nudgeId: String): Nudge? {
        return store[uid]?.get(nudgeId)
    }

    override suspend fun updateOutcome(uid: String, nudgeId: String, outcome: NudgeOutcome) {
        val current = store[uid]?.get(nudgeId) ?: return
        store[uid]!![nudgeId] = current.copy(outcome = outcome)
    }
}
