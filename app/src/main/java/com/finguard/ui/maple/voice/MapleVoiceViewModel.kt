package com.finguard.ui.maple.voice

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

sealed class VoiceSessionState {
    object Idle : VoiceSessionState()
    object Connecting : VoiceSessionState()
    data class Listening(
        val partialTranscript: String = "",
        val amplitude: Float = 0f
    ) : VoiceSessionState()
    object Processing : VoiceSessionState()
    data class Response(
        val transcript: String,
        val verdict: String,
        val reasoning: String,
        val alternative: String
    ) : VoiceSessionState()
    data class Error(val message: String) : VoiceSessionState()
}

@HiltViewModel
class MapleVoiceViewModel @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firebaseFirestore: FirebaseFirestore,
    private val okHttpClient: OkHttpClient
) : ViewModel() {

    private val wsUrl = "wss://fingaurd-guard-uxn7lw6xza-uc.a.run.app/guard"

    private val _sessionState = MutableStateFlow<VoiceSessionState>(VoiceSessionState.Idle)
    val sessionState: StateFlow<VoiceSessionState> = _sessionState.asStateFlow()

    private var voiceRecorder: VoiceRecorder? = null
    private var wsClient: GuardWebSocketClient? = null
    private var audioPlayer: AudioPlayer? = null
    private var currentTranscript: String = ""

    fun startListening(context: Context) {
        _sessionState.value = VoiceSessionState.Connecting

        viewModelScope.launch {
            try {
                audioPlayer?.release()
                audioPlayer = AudioPlayer().apply {
                    initialize()
                }

                voiceRecorder = VoiceRecorder { chunk ->
                    wsClient?.sendAudioChunk(chunk)
                    val current = _sessionState.value
                    if (current is VoiceSessionState.Listening) {
                        val amplitude = voiceRecorder?.getWaveformAmplitude(chunk) ?: 0f
                        _sessionState.value = current.copy(amplitude = amplitude)
                    }
                }

                wsClient = GuardWebSocketClient(wsUrl, okHttpClient, firebaseAuth)

                wsClient?.setListeners(
                    onTranscriptPartial = { text ->
                        currentTranscript = text
                        val current = _sessionState.value
                        if (current is VoiceSessionState.Listening) {
                            _sessionState.value = current.copy(partialTranscript = text)
                        }
                    },
                    onTranscriptFinal = { text ->
                        currentTranscript = text
                    },
                    onVoiceAnalytics = { _ -> },
                    onThinking = {
                        _sessionState.value = VoiceSessionState.Processing
                    },
                    onVerdict = { verdict ->
                        _sessionState.value = VoiceSessionState.Response(
                            transcript = currentTranscript,
                            verdict = verdict.verdict,
                            reasoning = verdict.reasoning,
                            alternative = verdict.alternative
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
                                            "userInput" to "",
                                            "userReason" to "",
                                            "claudeReasoning" to verdict.reasoning,
                                            "deferDays" to (verdict.deferDays ?: 0),
                                            "alternativeSuggestion" to verdict.alternative,
                                            "detectedEmotion" to verdict.detectedEmotion,
                                            "emotionConfidence" to verdict.emotionConfidence
                                        )).await()
                                } catch (e: Exception) {
                                    Log.e("MapleVoice", "Failed to save verdict", e)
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
                        Log.e("MapleVoice", "Error $code: $message")
                        _sessionState.value = VoiceSessionState.Error(message)
                    }
                )

                wsClient?.connect()?.let { result ->
                    result.onSuccess {
                        val spendingContext = buildSpendingContext()
                        wsClient?.startGuard(userInput = "", userReason = "", spendingContext = spendingContext)
                        voiceRecorder?.startRecording()
                        _sessionState.value = VoiceSessionState.Listening()
                    }
                    result.onFailure { error ->
                        _sessionState.value = VoiceSessionState.Error(
                            error.message ?: "Failed to connect"
                        )
                    }
                } ?: run {
                    _sessionState.value = VoiceSessionState.Error("WebSocket client not initialized")
                }
            } catch (e: Exception) {
                Log.e("MapleVoice", "Error in startListening", e)
                _sessionState.value = VoiceSessionState.Error(e.message ?: "Unknown error")
            }
        }
    }

    fun stopListening() {
        voiceRecorder?.stopRecording()
        wsClient?.endAudio()
        _sessionState.value = VoiceSessionState.Processing
    }

    fun reset() {
        voiceRecorder?.stopRecording()
        voiceRecorder = null
        wsClient?.disconnect()
        wsClient = null
        audioPlayer?.release()
        audioPlayer = null
        currentTranscript = ""
        _sessionState.value = VoiceSessionState.Idle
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
            Log.e("MapleVoice", "Failed to build spending context", e)
            null
        }
    }

    override fun onCleared() {
        super.onCleared()
        reset()
    }
}
