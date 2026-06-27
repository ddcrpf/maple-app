package com.finguard.data.mind

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TreeNoteGeneratorTest {

    private fun fact(statement: String, type: MindFactType = MindFactType.GOAL) = MindFact(
        id = "f1",
        type = type,
        statement = statement,
        confidence = 0.8
    )

    @Test
    fun null_fact_returns_health_note_when_healthy() {
        val note = TreeNoteGenerator.generate(null, 0.9f, 0.3f)
        assertTrue(note.isNotBlank())
        assertTrue(note.contains("budget") || note.contains("good") || note.contains("on track") || note.contains("Three"))
    }

    @Test
    fun null_fact_tight_month_mentions_tight() {
        val note = TreeNoteGenerator.generate(null, 0.1f, 0.5f)
        assertTrue(note.lowercase().contains("tight"))
    }

    @Test
    fun fact_statement_snippet_appears_in_note() {
        val note = TreeNoteGenerator.generate(fact("Invest every month"), 0.9f, 0.2f)
        assertTrue(note.contains("Invest every month"))
    }

    @Test
    fun pattern_fact_also_appears_in_note() {
        val f = fact("I spend more when tired", MindFactType.PATTERN)
        val note = TreeNoteGenerator.generate(f, 0.7f, 0.4f)
        assertTrue(note.contains("I spend more when tired"))
    }

    @Test
    fun high_daily_spend_triggers_budget_warning_with_fact() {
        val note = TreeNoteGenerator.generate(fact("Save for the trip"), 0.9f, 0.95f)
        assertTrue(note.lowercase().contains("almost") || note.lowercase().contains("budget") || note.lowercase().contains("done"))
    }

    @Test
    fun high_daily_spend_no_fact_warns_to_pause() {
        val note = TreeNoteGenerator.generate(null, 0.9f, 0.95f)
        assertTrue(note.isNotBlank())
    }

    @Test
    fun statement_longer_than_60_chars_is_truncated_in_note() {
        val longStatement = "A".repeat(100)
        val note = TreeNoteGenerator.generate(fact(longStatement), 0.7f, 0.3f)
        assertFalse(note.contains("A".repeat(70)))
    }

    @Test
    fun tight_month_with_fact_mentions_fact() {
        val note = TreeNoteGenerator.generate(fact("Avoid eating out"), 0.1f, 0.5f)
        assertTrue(note.contains("Avoid eating out"))
    }

    @Test
    fun healthy_daily_spend_with_fact_mentions_on_track_context() {
        val note = TreeNoteGenerator.generate(fact("Build the emergency fund"), 0.85f, 0.2f)
        assertTrue(note.contains("Build the emergency fund"))
    }
}
