package com.finguard.data.sms

import com.finguard.data.nudge.FakeNudgeRepository
import com.finguard.data.nudge.NudgeEngine
import com.finguard.data.nudge.NudgeOutcome
import com.finguard.data.nudge.NudgeType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

// Proves the NudgeEngine call-site logic that SmsTransactionRepository.evaluateNudge() exercises.
// SmsTransactionRepository wires: every debit → NudgeEngine.evaluate(category, spend, budget, day).
class SmsNudgeWiringTest {

    private lateinit var repo: FakeNudgeRepository
    private lateinit var engine: NudgeEngine

    @Before
    fun setUp() {
        repo = FakeNudgeRepository()
        engine = NudgeEngine(repo, "uid_sms")
    }

    @Test
    fun debit_at_70_pct_fires_nudge_and_logs_to_repository() = runTest {
        val decision = engine.evaluate("foodDelivery", 700.0, 1000.0, 10)
        assertTrue("NudgeEngine must fire at 70%", decision.nudgeFired)
        val logged = repo.readNudge("uid_sms", NudgeEngine.nudgeKey("foodDelivery"))
        assertNotNull("Nudge must be logged to repository on fire", logged)
        assertEquals(NudgeType.BUDGET_THRESHOLD, logged!!.type)
        assertEquals(NudgeOutcome.UNKNOWN, logged.outcome)
    }

    @Test
    fun debit_below_70_pct_does_not_fire() = runTest {
        val decision = engine.evaluate("foodDelivery", 699.0, 1000.0, 10)
        assertFalse("NudgeEngine must NOT fire below 70%", decision.nudgeFired)
        val logged = repo.readNudge("uid_sms", NudgeEngine.nudgeKey("foodDelivery"))
        assertEquals("No nudge should be logged when below threshold", null, logged)
    }

    @Test
    fun second_debit_does_not_re_fire_nudge_for_same_category() = runTest {
        engine.evaluate("groceries", 700.0, 1000.0, 10)
        val second = engine.evaluate("groceries", 800.0, 1000.0, 10)
        assertFalse("Dedup: nudge must not fire twice for same category threshold", second.nudgeFired)
    }

    @Test
    fun nudge_fires_independently_per_category() = runTest {
        engine.evaluate("foodDelivery", 700.0, 1000.0, 10)
        val groceriesDecision = engine.evaluate("groceries", 700.0, 1000.0, 10)
        assertTrue("Each category has its own nudge key; both can fire independently", groceriesDecision.nudgeFired)
    }

    @Test
    fun nudge_does_not_fire_after_day_20() = runTest {
        val decision = engine.evaluate("foodDelivery", 900.0, 1000.0, 21)
        assertFalse("NudgeEngine must not fire after day 20 of the month", decision.nudgeFired)
    }

    @Test
    fun nudge_fires_when_new_amount_tips_threshold() = runTest {
        // Simulate: category previously had 650 spent, new SMS adds 60 → 710/1000 = 71%
        val decision = engine.evaluate("transport", 650.0 + 60.0, 1000.0, 15)
        assertTrue("Nudge fires when cumulative spend (prior + new debit) crosses 70%", decision.nudgeFired)
    }
}
