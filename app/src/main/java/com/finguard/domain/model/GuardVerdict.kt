package com.finguard.domain.model

import com.google.firebase.Timestamp

data class VoiceAnalytics(
    val speakingRateWPM: Int = 0,
    val pitchVariance: Double = 0.0,
    val energyLevel: Double = 0.0,
    val pauseRatio: Double = 0.0,
    val durationSeconds: Double = 0.0,
    val detectedEmotion: Emotion = Emotion.CALM,
    val emotionConfidence: Double = 0.0
)

enum class Emotion {
    CALM, EAGER, DESPERATE, UNCERTAIN, URGENT
}

enum class Verdict {
    APPROVE, DENY, DEFER
}

enum class VerdictOutcome {
    UNKNOWN, FOLLOWED, IGNORED
}

enum class InputMode {
    VOICE, TEXT
}

data class GuardVerdict(
    val id: String = "",
    val timestamp: Timestamp = Timestamp.now(),
    val userInput: String = "",
    val userReason: String = "",
    val inputMode: InputMode = InputMode.VOICE,
    val voiceAnalytics: VoiceAnalytics? = null,
    val verdict: Verdict = Verdict.DENY,
    val deferDays: Int? = null,
    val claudeReasoning: String = "",
    val alternativeSuggestion: String = "",
    val orderPlaced: Boolean = false,
    val orderId: String? = null,
    val orderTotal: Double? = null,
    val canOrderViaInstamart: Boolean = false,
    val outcome: VerdictOutcome = VerdictOutcome.UNKNOWN
)
