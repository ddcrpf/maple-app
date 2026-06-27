package com.finguard.ui.guard

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GoalLinkedVerdictTest {

    private fun goal(name: String, target: Double, current: Double) =
        GoalConflictDetector.GoalSnapshot(name, target, current)

    @Test
    fun conflict_detected_for_significant_purchase_against_active_goal() {
        val result = GoalConflictDetector.detect(
            1000.0,
            listOf(goal("Europe Trip", 100_000.0, 98_000.0))
        )
        assertNotNull(result)
        assertTrue(result!!.contains("1000"))
        assertTrue(result.contains("Europe Trip"))
    }

    @Test
    fun conflict_string_matches_expected_format() {
        val result = GoalConflictDetector.detect(
            2500.0,
            listOf(goal("Emergency Fund", 50_000.0, 49_000.0))
        )
        assertNotNull(result)
        assertTrue(result!!.startsWith("this is Rs 2500 from your Emergency Fund fund"))
    }

    @Test
    fun no_conflict_when_goals_list_is_empty() {
        assertNull(GoalConflictDetector.detect(5000.0, emptyList()))
    }

    @Test
    fun no_conflict_when_purchase_is_zero() {
        assertNull(GoalConflictDetector.detect(0.0, listOf(goal("Trip", 100_000.0, 0.0))))
    }

    @Test
    fun no_conflict_when_purchase_is_trivial_relative_to_remaining() {
        // remaining=50000, 5% threshold = 2500; purchase=100 < 2500 → no conflict
        assertNull(GoalConflictDetector.detect(100.0, listOf(goal("Trip", 100_000.0, 50_000.0))))
    }

    @Test
    fun conflict_picks_goal_with_smallest_remaining() {
        val goals = listOf(
            goal("Far Goal", 500_000.0, 0.0),
            goal("Close Goal", 10_000.0, 9_500.0)
        )
        val result = GoalConflictDetector.detect(500.0, goals)
        assertNotNull(result)
        assertTrue(result!!.contains("Close Goal"))
    }

    @Test
    fun no_conflict_when_all_goals_are_complete() {
        val goals = listOf(goal("Done Goal", 10_000.0, 10_000.0))
        assertNull(GoalConflictDetector.detect(5000.0, goals))
    }

    @Test
    fun conflict_detected_in_context_via_spending_builder() {
        val input = SpendingContextBuilder.Input(
            purchaseAmount = 3000.0,
            activeGoals = listOf(SpendingContextBuilder.GoalSnapshot("Laptop", 80_000.0, 78_000.0))
        )
        val result = SpendingContextBuilder.assemble(input)
        assertTrue(result.containsKey("goalConflict"))
        val conflict = result["goalConflict"] as String
        assertTrue(conflict.contains("Laptop"))
    }
}
