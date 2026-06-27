package com.finguard.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class GuardVerdictOutcomeTest {

    @Test
    fun verdict_defaults_to_unknown_outcome() {
        val verdict = GuardVerdict()
        assertEquals(VerdictOutcome.UNKNOWN, verdict.outcome)
    }

    @Test
    fun verdict_outcome_transitions_unknown_to_followed() {
        val verdict = GuardVerdict(outcome = VerdictOutcome.UNKNOWN)
        val updated = verdict.copy(outcome = VerdictOutcome.FOLLOWED)
        assertEquals(VerdictOutcome.FOLLOWED, updated.outcome)
    }

    @Test
    fun verdict_outcome_transitions_unknown_to_ignored() {
        val verdict = GuardVerdict(outcome = VerdictOutcome.UNKNOWN)
        val updated = verdict.copy(outcome = VerdictOutcome.IGNORED)
        assertEquals(VerdictOutcome.IGNORED, updated.outcome)
    }

    @Test
    fun verdict_outcome_is_independent_of_verdict_decision() {
        val approved = GuardVerdict(verdict = Verdict.APPROVE, outcome = VerdictOutcome.UNKNOWN)
        val denied = GuardVerdict(verdict = Verdict.DENY, outcome = VerdictOutcome.UNKNOWN)
        val deferred = GuardVerdict(verdict = Verdict.DEFER, outcome = VerdictOutcome.UNKNOWN)

        assertEquals(VerdictOutcome.UNKNOWN, approved.outcome)
        assertEquals(VerdictOutcome.UNKNOWN, denied.outcome)
        assertEquals(VerdictOutcome.UNKNOWN, deferred.outcome)

        assertEquals(VerdictOutcome.FOLLOWED, approved.copy(outcome = VerdictOutcome.FOLLOWED).outcome)
        assertEquals(VerdictOutcome.IGNORED, denied.copy(outcome = VerdictOutcome.IGNORED).outcome)
    }

    @Test
    fun all_verdict_outcome_values_are_defined() {
        val outcomes = VerdictOutcome.values()
        assertEquals(3, outcomes.size)
        assert(VerdictOutcome.UNKNOWN in outcomes)
        assert(VerdictOutcome.FOLLOWED in outcomes)
        assert(VerdictOutcome.IGNORED in outcomes)
    }
}
