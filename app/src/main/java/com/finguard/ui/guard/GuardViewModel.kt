package com.finguard.ui.guard

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finguard.ui.voice.AudioPlayer
import com.finguard.ui.voice.GuardWebSocketClient
import com.finguard.ui.voice.VoiceRecorder
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import java.time.YearMonth
import javax.inject.Inject

@HiltViewModel
class GuardViewModel @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firebaseFirestore: FirebaseFirestore,
    private val okHttpClient: OkHttpClient
) : ViewModel() {

    private val _uiState = MutableStateFlow<GuardUiState>(GuardUiState.Idle)
    val uiState: StateFlow<GuardUiState> = _uiState.asStateFlow()

    private var voiceRecorder: VoiceRecorder? = null
    private var wsClient: GuardWebSocketClient? = null
    private var audioPlayer: AudioPlayer? = null

    private var verdictId: String? = null
    private var userInput: String = ""
    private var userReason: String = ""
    private var currentTranscript: String = ""

    private val wsUrl = "wss://fingaurd-guard-uxn7lw6xza-uc.a.run.app/guard"

    fun initializeAudioSystem(context: Context) {
        audioPlayer?.release()
        audioPlayer = AudioPlayer().apply {
            initialize()
            setOnPlaybackCompleteListener {
                handlePlaybackComplete()
            }
        }
    }

    fun startGuard(context: Context, userInput: String, userReason: String) {
        this.userInput = userInput
        this.userReason = userReason
        this.currentTranscript = ""

        viewModelScope.launch {
            try {
                // Initialize voice recorder
                voiceRecorder = VoiceRecorder { chunk ->
                    // Send audio chunk to WebSocket
                    wsClient?.sendAudioChunk(chunk)
                    // Update waveform
                    if (_uiState.value is GuardUiState.Recording) {
                        val amplitude = voiceRecorder?.getWaveformAmplitude(chunk) ?: 0f
                        _uiState.value = GuardUiState.Recording(
                            waveformAmplitude = amplitude,
                            transcript = currentTranscript
                        )
                    }
                }

                // Initialize WebSocket client
                wsClient = GuardWebSocketClient(wsUrl, okHttpClient, firebaseAuth)

                // Set up listeners
                wsClient?.setListeners(
                    onTranscriptPartial = { text ->
                        currentTranscript = text
                        if (_uiState.value is GuardUiState.Recording) {
                            _uiState.value = GuardUiState.Recording(
                                transcript = text
                            )
                        }
                    },
                    onTranscriptFinal = { text ->
                        currentTranscript = text
                        if (_uiState.value is GuardUiState.Recording) {
                            _uiState.value = GuardUiState.Recording(
                                transcript = text
                            )
                        }
                    },
                    onVoiceAnalytics = { analytics ->
                        // Just received analytics, state update in next THINKING
                        Log.d("Guard", "Voice Analytics: ${analytics.detectedEmotion}")
                    },
                    onThinking = {
                        _uiState.value = GuardUiState.Processing(step = 2, transcript = currentTranscript)
                    },
                    onVerdict = { verdict ->
                        verdictId = verdict.verdictId
                        val mockAnalytics = GuardWebSocketClient.VoiceAnalyticsData(
                            speakingRateWPM = 150,
                            pitchVariance = 0.5,
                            energyLevel = 0.6,
                            pauseRatio = 0.1,
                            durationSeconds = 3.0,
                            detectedEmotion = verdict.detectedEmotion,
                            emotionConfidence = verdict.emotionConfidence
                        )
                        _uiState.value = GuardUiState.VerdictDisplay(
                            verdict = verdict,
                            voiceAnalytics = mockAnalytics,
                            transcript = currentTranscript
                        )
                        val uid = firebaseAuth.currentUser?.uid
                        if (uid != null) {
                            viewModelScope.launch {
                                try {
                                    firebaseFirestore
                                        .collection("users").document(uid)
                                        .collection("guardVerdicts").document(verdict.verdictId)
                                        .set(mapOf(
                                            "id" to verdict.verdictId,
                                            "timestamp" to Timestamp.now(),
                                            "verdict" to verdict.verdict,
                                            "userInput" to userInput,
                                            "userReason" to userReason,
                                            "claudeReasoning" to verdict.reasoning,
                                            "deferDays" to (verdict.deferDays ?: 0),
                                            "alternativeSuggestion" to verdict.alternative,
                                            "detectedEmotion" to verdict.detectedEmotion,
                                            "emotionConfidence" to verdict.emotionConfidence
                                        )).await()
                                } catch (e: Exception) {
                                    Log.e("Guard", "Failed to save verdict", e)
                                }
                            }
                        }
                    },
                    onAudioChunk = { chunk ->
                        audioPlayer?.playAudioChunk(chunk)
                    },
                    onAudioComplete = {
                        audioPlayer?.notifyPlaybackComplete()
                    },
                    onError = { code, message ->
                        Log.e("Guard", "Error: $code - $message")
                        _uiState.value = GuardUiState.Error(
                            message = message,
                            code = code
                        )
                    }
                )

                // Connect WebSocket
                wsClient?.connect()?.let { result ->
                    result.onSuccess {
                        // Initialize guard session (sends START_GUARD to prepare backend)
                        val spendingContext = buildSpendingContext()
                        wsClient?.startGuard(userInput, userReason, spendingContext)
                        // Now show Recording state and start capturing audio
                        voiceRecorder?.startRecording()
                        _uiState.value = GuardUiState.Recording(transcript = "")
                        // Audio will continue recording until user calls stopRecording()
                    }
                    result.onFailure { error ->
                        _uiState.value = GuardUiState.Error(
                            message = "Failed to connect: ${error.message}",
                            code = "CONNECTION_ERROR"
                        )
                    }
                } ?: run {
                    _uiState.value = GuardUiState.Error(
                        message = "WebSocket client not initialized",
                        code = "CLIENT_NOT_INITIALIZED"
                    )
                }
            } catch (e: Exception) {
                Log.e("Guard", "Error in startGuard", e)
                _uiState.value = GuardUiState.Error(
                    message = e.message ?: "Unknown error",
                    code = "STARTUP_ERROR"
                )
            }
        }
    }

    fun stopRecording() {
        voiceRecorder?.stopRecording()
        wsClient?.endAudio()
        // Transition to processing state - backend will send verdict when ready
        _uiState.value = GuardUiState.Processing(step = 0, transcript = currentTranscript)
    }

    fun confirmOrder() {
        verdictId?.let {
            _uiState.value = GuardUiState.Ordering(progress = 0)
            wsClient?.confirmOrder(it)
        }
    }

    fun cancel() {
        voiceRecorder?.stopRecording()
        wsClient?.cancel()
        wsClient?.disconnect()
        _uiState.value = GuardUiState.Idle
    }

    private fun handlePlaybackComplete() {
        val currentState = _uiState.value
        if (currentState is GuardUiState.VerdictDisplay) {
            // Wait a bit then go back to idle
            viewModelScope.launch {
                kotlinx.coroutines.delay(2000)
                cancel()
            }
        }
    }

    private suspend fun buildSpendingContext(): JSONObject? {
        val uid = firebaseAuth.currentUser?.uid ?: return null
        val month = YearMonth.now().toString()
        return try {
            val budgetDoc = firebaseFirestore
                .collection("users").document(uid)
                .collection("budgets").document(month)
                .get().await()
            val txnDocs = firebaseFirestore
                .collection("users").document(uid)
                .collection("transactions")
                .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .limit(10)
                .get().await()
            val userDoc = firebaseFirestore
                .collection("users").document(uid)
                .get().await()

            JSONObject().apply {
                put("salary", userDoc.getDouble("inHandSalary") ?: budgetDoc.getDouble("salary") ?: 0.0)
                put("salaryDay", userDoc.getLong("salaryDay")?.toInt() ?: 1)
                put("monthlyBudget", budgetDoc.getDouble("totalBudget") ?: 0.0)
                put("totalSpent", budgetDoc.getDouble("totalSpent") ?: 0.0)
                put("remainingBudget", ((budgetDoc.getDouble("totalBudget") ?: 0.0) - (budgetDoc.getDouble("totalSpent") ?: 0.0)).coerceAtLeast(0.0))
                put("dailyBudget", budgetDoc.getDouble("dailyBudget") ?: 0.0)

                val cats = budgetDoc.get("categories") as? Map<*, *>
                val catObj = JSONObject()
                cats?.forEach { (k, v) ->
                    val catMap = v as? Map<*, *>
                    val spent = (catMap?.get("spent") as? Double) ?: 0.0
                    if (spent > 0) catObj.put(k.toString(), spent)
                }
                put("categoryBreakdown", catObj)

                val txnArr = JSONArray()
                val now = System.currentTimeMillis()
                txnDocs.documents.take(10).forEach { doc ->
                    val ts = doc.getTimestamp("timestamp")?.toDate()?.time ?: return@forEach
                    val daysAgo = ((now - ts) / 86_400_000L).toInt()
                    txnArr.put(JSONObject().apply {
                        put("merchant", doc.getString("merchant") ?: "")
                        put("amount", doc.getDouble("amount") ?: 0.0)
                        put("category", doc.getString("category") ?: "other")
                        put("daysAgo", daysAgo)
                    })
                }
                put("recentTransactions", txnArr)
            }
        } catch (e: Exception) {
            Log.e("Guard", "Failed to build spending context", e)
            null
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceRecorder?.stopRecording()
        wsClient?.disconnect()
        audioPlayer?.release()
    }
}
