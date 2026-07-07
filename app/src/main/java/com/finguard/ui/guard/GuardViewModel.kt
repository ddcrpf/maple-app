package com.finguard.ui.guard

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finguard.data.mind.MindFact
import com.finguard.data.mind.MindFactType
import com.finguard.data.mind.MindRepository
import com.finguard.ui.voice.AudioPlayer
import com.finguard.ui.voice.GuardWebSocketClient
import com.finguard.ui.voice.VoiceRecorder
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.gson.Gson
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import okhttp3.OkHttpClient
import org.json.JSONObject
import java.time.YearMonth
import javax.inject.Inject

@HiltViewModel
class GuardViewModel @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firebaseFirestore: FirebaseFirestore,
    private val okHttpClient: OkHttpClient,
    private val mindRepository: MindRepository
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
        return try {
            val input = buildContextInput(uid)
            JSONObject(Gson().toJson(SpendingContextBuilder.assemble(input)))
        } catch (e: Exception) {
            Log.e("Guard", "Failed to build spending context", e)
            null
        }
    }

    private suspend fun buildContextInput(uid: String): SpendingContextBuilder.Input {
        val month = YearMonth.now().toString()
        val now = System.currentTimeMillis()
        val budgetDoc = firebaseFirestore.collection("users").document(uid)
            .collection("budgets").document(month).get().await()
        val userDoc = firebaseFirestore.collection("users").document(uid).get().await()
        val swiggyConnected = try {
            val swiggyDoc = firebaseFirestore
                .document("users/$uid/connections/swiggy")
                .get().await()
            swiggyDoc.getBoolean("connected") == true
        } catch (e: Exception) {
            false
        }
        val cats = budgetDoc.get("categories") as? Map<*, *>
        val categoryBreakdown = mutableMapOf<String, Double>()
        cats?.forEach { (k, v) ->
            val spent = ((v as? Map<*, *>)?.get("spent") as? Double) ?: 0.0
            if (spent > 0) categoryBreakdown[k.toString()] = spent
        }
        return SpendingContextBuilder.Input(
            salary = userDoc.getDouble("inHandSalary") ?: budgetDoc.getDouble("salary") ?: 0.0,
            salaryDay = userDoc.getLong("salaryDay")?.toInt() ?: 1,
            monthlyBudget = budgetDoc.getDouble("totalBudget") ?: 0.0,
            totalSpent = budgetDoc.getDouble("totalSpent") ?: 0.0,
            dailyBudget = budgetDoc.getDouble("dailyBudget") ?: 0.0,
            categoryBreakdown = categoryBreakdown,
            recentTransactions = fetchTransactions(uid, now),
            recentVerdicts = fetchVerdicts(uid, now),
            mindFacts = fetchMindFacts(uid),
            activeGoals = fetchGoals(uid),
            swiggyConnected = swiggyConnected,
        )
    }

    private suspend fun fetchTransactions(uid: String, nowMs: Long): List<SpendingContextBuilder.TxnSnapshot> {
        val docs = firebaseFirestore.collection("users").document(uid)
            .collection("transactions")
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(10).get().await()
        return docs.documents.mapNotNull { doc ->
            val ts = doc.getTimestamp("timestamp")?.toDate()?.time ?: return@mapNotNull null
            SpendingContextBuilder.TxnSnapshot(
                merchant = doc.getString("merchant") ?: "",
                amount = doc.getDouble("amount") ?: 0.0,
                category = doc.getString("category") ?: "other",
                daysAgo = ((nowMs - ts) / 86_400_000L).toInt()
            )
        }
    }

    private suspend fun fetchVerdicts(uid: String, nowMs: Long): List<SpendingContextBuilder.VerdictSnapshot> {
        val docs = firebaseFirestore.collection("users").document(uid)
            .collection("guardVerdicts")
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(5).get().await()
        return docs.documents.mapNotNull { doc ->
            val ts = doc.getTimestamp("timestamp")?.toDate()?.time ?: return@mapNotNull null
            SpendingContextBuilder.VerdictSnapshot(
                verdict = doc.getString("verdict") ?: "",
                outcome = doc.getString("outcome") ?: "UNKNOWN",
                daysAgo = ((nowMs - ts) / 86_400_000L).toInt()
            )
        }
    }

    private suspend fun fetchMindFacts(uid: String): List<MindFact> = try {
        mindRepository.readAll(uid)
            .filter { it.type == MindFactType.GOAL || it.type == MindFactType.PATTERN }
            .take(5)
    } catch (e: Exception) { emptyList() }

    private suspend fun fetchGoals(uid: String): List<SpendingContextBuilder.GoalSnapshot> {
        val docs = firebaseFirestore.collection("users").document(uid)
            .collection("goals").get().await()
        return docs.documents.mapNotNull { doc ->
            val name = doc.getString("name") ?: return@mapNotNull null
            val target = doc.getDouble("targetAmount") ?: return@mapNotNull null
            val current = doc.getDouble("currentAmount") ?: 0.0
            SpendingContextBuilder.GoalSnapshot(name, target, current)
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceRecorder?.stopRecording()
        wsClient?.disconnect()
        audioPlayer?.release()
    }
}
