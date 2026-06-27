package com.finguard.data.nudge

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class NudgeEngineTest {

    private lateinit var repo: FakeNudgeRepository
    private lateinit var engine: NudgeEngine

    @Before
    fun setUp() {
        repo = FakeNudgeRepository()
        engine = NudgeEngine(repo, "uid1")
    }

    // --- Pure shouldCheck tests (no coroutines needed) ---

    @Test
    fun shouldCheck_returns_false_at_69_percent() {
        assertFalse(NudgeEngine.shouldCheck(690.0, 1000.0, 10))
    }

    @Test
    fun shouldCheck_returns_true_at_exactly_70_percent() {
        assertTrue(NudgeEngine.shouldCheck(700.0, 1000.0, 10))
    }

    @Test
    fun shouldCheck_returns_true_above_70_percent() {
        assertTrue(NudgeEngine.shouldCheck(900.0, 1000.0, 10))
    }

    @Test
    fun shouldCheck_returns_false_after_day_20() {
        assertFalse(NudgeEngine.shouldCheck(700.0, 1000.0, 21))
    }

    @Test
    fun shouldCheck_returns_true_on_day_20() {
        assertTrue(NudgeEngine.shouldCheck(700.0, 1000.0, 20))
    }

    @Test
    fun shouldCheck_returns_false_when_budget_is_zero() {
        assertFalse(NudgeEngine.shouldCheck(100.0, 0.0, 10))
    }

    // --- Full evaluate tests (with repository dedup) ---

    @Test
    fun evaluate_fires_at_70_percent() = runTest {
        val decision = engine.evaluate("food", 700.0, 1000.0, 10)
        assertTrue(decision.nudgeFired)
    }

    @Test
    fun evaluate_does_not_fire_at_69_percent() = runTest {
        val decision = engine.evaluate("food", 690.0, 1000.0, 10)
        assertFalse(decision.nudgeFired)
    }

    @Test
    fun evaluate_does_not_repeat_nudge_at_71_percent() = runTest {
        engine.evaluate("food", 700.0, 1000.0, 10) // fires first
        val second = engine.evaluate("food", 710.0, 1000.0, 10) // should dedup
        assertFalse(second.nudgeFired)
    }

    @Test
    fun evaluate_logs_nudge_to_repository_when_fired() = runTest {
        engine.evaluate("food", 700.0, 1000.0, 10)
        val logged = repo.readNudge("uid1", NudgeEngine.nudgeKey("food"))
        assertTrue(logged != null)
        assertEquals(NudgeOutcome.UNKNOWN, logged!!.outcome)
        assertEquals(NudgeType.BUDGET_THRESHOLD, logged.type)
    }

    @Test
    fun evaluate_nudge_key_is_category_scoped() = runTest {
        engine.evaluate("food", 700.0, 1000.0, 10)
        val decisionTravel = engine.evaluate("travel", 700.0, 1000.0, 10)
        assertTrue(decisionTravel.nudgeFired)
    }

    @Test
    fun evaluate_does_not_fire_after_day_20() = runTest {
        val decision = engine.evaluate("food", 900.0, 1000.0, 21)
        assertFalse(decision.nudgeFired)
    }
}
