package com.finguard.ui.guard

object EmotionModulator {

    const val MIN_CONFIDENCE = 0.7

    private val STRESS_EMOTIONS = setOf("anxious", "stressed", "frustrated", "worried", "desperate", "urgent")
    private val DISCRETIONARY_CATEGORIES = setOf("food", "dining", "entertainment", "shopping", "lifestyle", "fashion", "restaurant")

    fun modulationHint(
        detectedEmotion: String,
        emotionConfidence: Double,
        purchaseCategory: String
    ): String? {
        if (emotionConfidence < MIN_CONFIDENCE) return null
        val emotionLower = detectedEmotion.lowercase()
        val categoryLower = purchaseCategory.lowercase()
        val isStressed = STRESS_EMOTIONS.any { emotionLower.contains(it) }
        val isDiscretionary = DISCRETIONARY_CATEGORIES.any { categoryLower.contains(it) }
        if (!isStressed || !isDiscretionary) return null
        return "tone=gentle,firmness=medium"
    }
}
