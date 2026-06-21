package com.finguard.ui.voice

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class GuardWebSocketClient(
    private val wsUrl: String,
    private val okHttpClient: OkHttpClient,
    private val firebaseAuth: FirebaseAuth
) {
    private var webSocket: WebSocket? = null
    private var listeners = WebSocketListeners()

    data class WebSocketListeners(
        var onTranscriptPartial: ((String) -> Unit)? = null,
        var onTranscriptFinal: ((String) -> Unit)? = null,
        var onVoiceAnalytics: ((VoiceAnalyticsData) -> Unit)? = null,
        var onThinking: (() -> Unit)? = null,
        var onVerdict: ((VerdictData) -> Unit)? = null,
        var onAudioChunk: ((ByteArray) -> Unit)? = null,
        var onAudioComplete: (() -> Unit)? = null,
        var onError: ((String, String) -> Unit)? = null
    )

    data class VoiceAnalyticsData(
        val speakingRateWPM: Int,
        val pitchVariance: Double,
        val energyLevel: Double,
        val pauseRatio: Double,
        val durationSeconds: Double,
        val detectedEmotion: String,
        val emotionConfidence: Double
    )

    data class VerdictData(
        val verdict: String, // APPROVE, DENY, DEFER
        val deferDays: Int?,
        val reasoning: String,
        val alternative: String,
        val verdictId: String,
        val detectedEmotion: String,
        val emotionConfidence: Double
    )

    suspend fun connect(): Result<Unit> = suspendCancellableCoroutine { continuation ->
        try {
            val currentUser = firebaseAuth.currentUser
                ?: throw Exception("User not authenticated")

            // Get Firebase ID token asynchronously
            currentUser.getIdToken(false).addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val idToken = task.result?.token
                        ?: throw Exception("No token in result")

                    val url = "$wsUrl?token=$idToken"
                    val request = Request.Builder().url(url).build()

                    webSocket = okHttpClient.newWebSocket(request, object : WebSocketListener() {
                        override fun onOpen(webSocket: WebSocket, response: okhttp3.Response) {
                            continuation.resume(Result.success(Unit))
                        }

                        override fun onMessage(webSocket: WebSocket, text: String) {
                            handleJsonMessage(text)
                        }

                        override fun onMessage(webSocket: WebSocket, bytes: okio.ByteString) {
                            listeners.onAudioChunk?.invoke(bytes.toByteArray())
                        }

                        override fun onFailure(webSocket: WebSocket, t: Throwable, response: okhttp3.Response?) {
                            if (!continuation.isCancelled) {
                                continuation.resumeWithException(t)
                            }
                            listeners.onError?.invoke("CONNECTION_ERROR", t.message ?: "Unknown error")
                        }

                        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                            // Connection closed
                        }
                    })
                } else {
                    val exception = task.exception ?: Exception("Failed to get token")
                    continuation.resumeWithException(exception)
                    listeners.onError?.invoke("AUTH_ERROR", exception.message ?: "Failed to get Firebase token")
                }
            }
        } catch (e: Exception) {
            continuation.resumeWithException(e)
        }
    }

    private fun handleJsonMessage(jsonText: String) {
        try {
            val json = JSONObject(jsonText)
            val type = json.getString("type")

            when (type) {
                "TRANSCRIPT_PARTIAL" -> {
                    val text = json.getString("text")
                    listeners.onTranscriptPartial?.invoke(text)
                }
                "TRANSCRIPT_FINAL" -> {
                    val text = json.getString("text")
                    listeners.onTranscriptFinal?.invoke(text)
                }
                "VOICE_ANALYTICS" -> {
                    val data = json.getJSONObject("data")
                    listeners.onVoiceAnalytics?.invoke(
                        VoiceAnalyticsData(
                            speakingRateWPM = data.getInt("speakingRateWPM"),
                            pitchVariance = data.getDouble("pitchVariance"),
                            energyLevel = data.getDouble("energyLevel"),
                            pauseRatio = data.getDouble("pauseRatio"),
                            durationSeconds = data.getDouble("durationSeconds"),
                            detectedEmotion = data.getString("detectedEmotion"),
                            emotionConfidence = data.getDouble("emotionConfidence")
                        )
                    )
                }
                "THINKING" -> {
                    listeners.onThinking?.invoke()
                }
                "VERDICT" -> {
                    listeners.onVerdict?.invoke(
                        VerdictData(
                            verdict = json.getString("verdict"),
                            deferDays = if (json.has("deferDays") && !json.isNull("deferDays")) {
                                json.getInt("deferDays")
                            } else null,
                            reasoning = json.getString("reasoning"),
                            alternative = json.getString("alternative"),
                            verdictId = json.getString("verdictId"),
                            detectedEmotion = json.getString("detectedEmotion"),
                            emotionConfidence = json.getDouble("emotionConfidence")
                        )
                    )
                }
                "AUDIO_COMPLETE" -> {
                    listeners.onAudioComplete?.invoke()
                }
                "ERROR" -> {
                    listeners.onError?.invoke(
                        json.getString("code"),
                        json.getString("message")
                    )
                }
            }
        } catch (e: Exception) {
            listeners.onError?.invoke("MESSAGE_PARSE_ERROR", e.message ?: "Unknown error")
        }
    }

    fun startGuard(userInput: String, userReason: String, spendingContext: org.json.JSONObject? = null) {
        if (webSocket == null) {
            listeners.onError?.invoke("NOT_CONNECTED", "WebSocket not initialized")
            return
        }

        val message = JSONObject().apply {
            put("type", "START_GUARD")
            put("userInput", userInput)
            put("userReason", userReason)
            if (spendingContext != null) put("spendingContext", spendingContext)
        }
        try {
            webSocket?.send(message.toString())
        } catch (e: Exception) {
            listeners.onError?.invoke("SEND_ERROR", "Failed to send startGuard: ${e.message}")
        }
    }

    fun sendAudioChunk(chunk: ByteArray) {
        webSocket?.send(okio.ByteString.of(*chunk))
    }

    fun endAudio() {
        val message = JSONObject().apply {
            put("type", "END_AUDIO")
        }
        webSocket?.send(message.toString())
    }

    fun confirmOrder(verdictId: String) {
        val message = JSONObject().apply {
            put("type", "CONFIRM_ORDER")
            put("verdictId", verdictId)
        }
        webSocket?.send(message.toString())
    }

    fun cancel() {
        val message = JSONObject().apply {
            put("type", "CANCEL")
        }
        webSocket?.send(message.toString())
    }

    fun setListeners(
        onTranscriptPartial: ((String) -> Unit)? = null,
        onTranscriptFinal: ((String) -> Unit)? = null,
        onVoiceAnalytics: ((VoiceAnalyticsData) -> Unit)? = null,
        onThinking: (() -> Unit)? = null,
        onVerdict: ((VerdictData) -> Unit)? = null,
        onAudioChunk: ((ByteArray) -> Unit)? = null,
        onAudioComplete: (() -> Unit)? = null,
        onError: ((String, String) -> Unit)? = null
    ) {
        listeners = WebSocketListeners(
            onTranscriptPartial = onTranscriptPartial,
            onTranscriptFinal = onTranscriptFinal,
            onVoiceAnalytics = onVoiceAnalytics,
            onThinking = onThinking,
            onVerdict = onVerdict,
            onAudioChunk = onAudioChunk,
            onAudioComplete = onAudioComplete,
            onError = onError
        )
    }

    fun disconnect() {
        webSocket?.close(1000, "Client disconnecting")
        webSocket = null
    }
}
