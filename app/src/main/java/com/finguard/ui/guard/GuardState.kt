package com.finguard.ui.guard

import com.finguard.ui.voice.GuardWebSocketClient

sealed class GuardUiState {
    object Idle : GuardUiState()

    data class Recording(
        val waveformAmplitude: Float = 0f,
        val transcript: String = ""
    ) : GuardUiState()

    data class Processing(
        val step: Int = 0, // 0: Understanding, 1: Analyzing, 2: Thinking
        val transcript: String = ""
    ) : GuardUiState()

    data class VerdictDisplay(
        val verdict: GuardWebSocketClient.VerdictData,
        val voiceAnalytics: GuardWebSocketClient.VoiceAnalyticsData,
        val transcript: String
    ) : GuardUiState()

    data class Ordering(
        val progress: Int = 0 // 0-4 representing each step
    ) : GuardUiState()

    data class Error(
        val message: String,
        val code: String? = null
    ) : GuardUiState()
}

data class GuardUiModel(
    val state: GuardUiState = GuardUiState.Idle,
    val userInput: String = "",
    val userReason: String = ""
)
