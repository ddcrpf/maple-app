package com.finguard.ui.guard

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmotionModulationTest {

    @Test
    fun returns_null_below_confidence_threshold() {
        assertNull(EmotionModulator.modulationHint("anxious", 0.6, "food"))
    }

    @Test
    fun returns_null_at_exactly_below_threshold() {
        assertNull(EmotionModulator.modulationHint("stressed", 0.69, "dining"))
    }

    @Test
    fun returns_hint_at_confidence_threshold() {
        assertNotNull(EmotionModulator.modulationHint("anxious", 0.7, "food"))
    }

    @Test
    fun returns_hint_for_stressed_discretionary() {
        val hint = EmotionModulator.modulationHint("stressed", 0.85, "dining")
        assertNotNull(hint)
        assertTrue(hint!!.contains("gentle"))
    }

    @Test
    fun returns_null_for_calm_on_discretionary() {
        assertNull(EmotionModulator.modulationHint("calm", 0.9, "food"))
    }

    @Test
    fun returns_null_for_stressed_on_non_discretionary() {
        assertNull(EmotionModulator.modulationHint("anxious", 0.9, "rent"))
    }

    @Test
    fun hint_does_not_contain_narrated_emotion() {
        val hint = EmotionModulator.modulationHint("anxious", 0.9, "shopping")
        assertNotNull(hint)
        val lower = hint!!.lowercase()
        assertFalse(lower.contains("anxious"))
        assertFalse(lower.contains("stressed"))
        assertFalse(lower.contains("you sound"))
        assertFalse(lower.contains("you seem"))
    }

    @Test
    fun returns_null_when_emotion_is_empty() {
        assertNull(EmotionModulator.modulationHint("", 0.9, "food"))
    }

    @Test
    fun verdict_is_invariant_to_emotion_modulation() {
        val hint = EmotionModulator.modulationHint("frustrated", 0.85, "entertainment")
        assertNotNull(hint)
        val upper = hint!!.uppercase()
        assertFalse(upper.contains("APPROVE"))
        assertFalse(upper.contains("DENY"))
        assertFalse(upper.contains("DEFER"))
    }

    @Test
    fun hint_appears_in_spending_context_under_tone_hint_key() {
        val input = SpendingContextBuilder.Input(
            detectedEmotion = "anxious",
            emotionConfidence = 0.85,
            purchaseCategory = "dining"
        )
        val result = SpendingContextBuilder.assemble(input)
        assertTrue(result.containsKey("toneHint"))
    }

    @Test
    fun no_hint_in_context_for_low_confidence() {
        val input = SpendingContextBuilder.Input(
            detectedEmotion = "anxious",
            emotionConfidence = 0.5,
            purchaseCategory = "food"
        )
        val result = SpendingContextBuilder.assemble(input)
        assertFalse(result.containsKey("toneHint"))
    }
}
