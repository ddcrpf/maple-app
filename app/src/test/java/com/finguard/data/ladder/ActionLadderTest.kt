package com.finguard.data.ladder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionLadderTest {

    @Test
    fun default_rung_is_suggest() {
        assertEquals(ActionRung.SUGGEST, ActionLadder.DEFAULT_RUNG)
    }

    @Test
    fun observe_spending_pattern_is_notice_rung() {
        assertEquals(ActionRung.NOTICE, ActionLadder.rungFor(LadderAction.OBSERVE_SPENDING_PATTERN))
    }

    @Test
    fun send_nudge_is_suggest_rung() {
        assertEquals(ActionRung.SUGGEST, ActionLadder.rungFor(LadderAction.SEND_NUDGE))
    }

    @Test
    fun trigger_guard_prompt_is_suggest_rung() {
        assertEquals(ActionRung.SUGGEST, ActionLadder.rungFor(LadderAction.TRIGGER_GUARD_PROMPT))
    }

    @Test
    fun defer_purchase_is_suggest_rung() {
        assertEquals(ActionRung.SUGGEST, ActionLadder.rungFor(LadderAction.DEFER_PURCHASE))
    }

    @Test
    fun correct_fact_requires_user_confirm() {
        assertTrue(ActionLadder.requiresUserConfirm(LadderAction.CORRECT_FACT))
    }

    @Test
    fun delete_fact_requires_user_confirm() {
        assertTrue(ActionLadder.requiresUserConfirm(LadderAction.DELETE_FACT))
    }

    @Test
    fun log_verdict_is_autonomous() {
        assertTrue(ActionLadder.isAutonomous(LadderAction.LOG_VERDICT))
    }

    @Test
    fun record_transaction_is_autonomous() {
        assertTrue(ActionLadder.isAutonomous(LadderAction.RECORD_TRANSACTION))
    }

    @Test
    fun all_act_and_report_actions_are_reversible() {
        assertTrue(ActionLadder.allActAndReportActionsAreReversible())
    }

    @Test
    fun send_nudge_does_not_require_confirm() {
        assertFalse(ActionLadder.requiresUserConfirm(LadderAction.SEND_NUDGE))
    }

    @Test
    fun send_nudge_is_not_autonomous() {
        assertFalse(ActionLadder.isAutonomous(LadderAction.SEND_NUDGE))
    }

    @Test
    fun can_act_autonomously_only_for_reversible_act_and_report() {
        assertTrue(ActionLadder.canActAutonomously(LadderAction.LOG_VERDICT))
        assertTrue(ActionLadder.canActAutonomously(LadderAction.RECORD_TRANSACTION))
        assertFalse(ActionLadder.canActAutonomously(LadderAction.SEND_NUDGE))
        assertFalse(ActionLadder.canActAutonomously(LadderAction.CORRECT_FACT))
    }
}
