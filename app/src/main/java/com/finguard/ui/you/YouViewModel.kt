package com.finguard.ui.you

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import javax.inject.Inject

sealed interface ReflectionState {
    object Idle : ReflectionState
    object Running : ReflectionState
    data class Done(val factsUpdated: Int, val factsRetired: Int) : ReflectionState
    data class Failed(val message: String) : ReflectionState
}

data class YouState(
    val isLoading: Boolean = true,
    val displayName: String = "",
    val salaryDay: Int = 1,
    val inHandSalary: Double = 0.0,
    val savingsTargetPct: Int = 20,
    val firmness: String = "Balanced",
    val language: String = "Hinglish",
    val voiceEnabled: Boolean = true,
    val moodReadEnabled: Boolean = true,
    val dailyBriefingEnabled: Boolean = true,
    val gmailConnected: Boolean = false,
    val gmailConnectedAt: String? = null,
    val calendarConnected: Boolean = false,
    val calendarConnectedAt: String? = null,
    val swiggyConnected: Boolean = false,
    val swiggyConnectedAt: String? = null,
    val reflectionState: ReflectionState = ReflectionState.Idle,
    val lastReflectedAt: String? = null
)

@HiltViewModel
class YouViewModel @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firebaseFirestore: FirebaseFirestore,
    private val okHttpClient: OkHttpClient
) : ViewModel() {

    private val _state = MutableStateFlow(YouState())
    val state: StateFlow<YouState> = _state.asStateFlow()

    private var gmailListener: ListenerRegistration? = null
    private var calendarListener: ListenerRegistration? = null
    private var swiggyListener: ListenerRegistration? = null

    init {
        load()
    }

    override fun onCleared() {
        super.onCleared()
        gmailListener?.remove()
        calendarListener?.remove()
        swiggyListener?.remove()
    }

    private fun load() {
        val user = firebaseAuth.currentUser ?: run {
            _state.value = _state.value.copy(isLoading = false)
            return
        }
        val displayName = user.displayName ?: ""

        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, displayName = displayName)
            loadUserDoc(user.uid)
        }
    }

    private suspend fun loadUserDoc(uid: String) {
        try {
            val doc = firebaseFirestore
                .collection("users").document(uid)
                .get().await()

            val salaryDay = doc.getLong("salaryDay")?.toInt() ?: 1
            val inHandSalary = doc.getDouble("inHandSalary") ?: 0.0
            val savingsTargetPct = doc.getLong("savingsTargetPct")?.toInt() ?: 20
            val firmness = doc.getString("firmness") ?: "Balanced"
            val language = doc.getString("language") ?: "Hinglish"
            val voiceEnabled = doc.getBoolean("voiceEnabled") ?: true
            val moodReadEnabled = doc.getBoolean("moodReadEnabled") ?: true
            val dailyBriefingEnabled = doc.getBoolean("dailyBriefingEnabled") ?: true
            val lastReflectedAt = formatLastReflectedAt(uid)

            _state.value = _state.value.copy(
                isLoading = false,
                salaryDay = salaryDay,
                inHandSalary = inHandSalary,
                savingsTargetPct = savingsTargetPct,
                firmness = firmness,
                language = language,
                voiceEnabled = voiceEnabled,
                moodReadEnabled = moodReadEnabled,
                dailyBriefingEnabled = dailyBriefingEnabled,
                lastReflectedAt = lastReflectedAt
            )

            listenToConnectionState(uid)
        } catch (e: Exception) {
            _state.value = _state.value.copy(isLoading = false)
        }
    }

    private fun listenToConnectionState(uid: String) {
        gmailListener?.remove()
        calendarListener?.remove()
        swiggyListener?.remove()

        gmailListener = firebaseFirestore
            .document("users/$uid/connections/gmail")
            .addSnapshotListener { snap, _ ->
                val connected = snap?.getBoolean("connected") == true
                val connectedAt = snap?.getTimestamp("connectedAt")?.let {
                    java.text.SimpleDateFormat("dd MMM, HH:mm", java.util.Locale.getDefault())
                        .format(it.toDate())
                }
                _state.value = _state.value.copy(
                    gmailConnected = connected,
                    gmailConnectedAt = connectedAt
                )
            }

        calendarListener = firebaseFirestore
            .document("users/$uid/connections/calendar")
            .addSnapshotListener { snap, _ ->
                val connected = snap?.getBoolean("connected") == true
                val connectedAt = snap?.getTimestamp("connectedAt")?.let {
                    java.text.SimpleDateFormat("dd MMM, HH:mm", java.util.Locale.getDefault())
                        .format(it.toDate())
                }
                _state.value = _state.value.copy(
                    calendarConnected = connected,
                    calendarConnectedAt = connectedAt
                )
            }

        swiggyListener = firebaseFirestore
            .document("users/$uid/connections/swiggy")
            .addSnapshotListener { snap, _ ->
                val connected = snap?.getBoolean("connected") == true
                val connectedAt = snap?.getTimestamp("connectedAt")?.let {
                    java.text.SimpleDateFormat("dd MMM, HH:mm", java.util.Locale.getDefault())
                        .format(it.toDate())
                }
                _state.value = _state.value.copy(
                    swiggyConnected = connected,
                    swiggyConnectedAt = connectedAt
                )
            }
    }

    fun runReflection() {
        val user = firebaseAuth.currentUser ?: return
        if (_state.value.reflectionState is ReflectionState.Running) return

        _state.value = _state.value.copy(reflectionState = ReflectionState.Running)

        viewModelScope.launch {
            try {
                val idToken = withContext(Dispatchers.IO) {
                    user.getIdToken(false).await().token
                } ?: throw Exception("Could not obtain Firebase ID token")

                val request = Request.Builder()
                    .url(REFLECTION_ENDPOINT)
                    .post(ByteArray(0).toRequestBody("application/json".toMediaTypeOrNull()))
                    .addHeader("Authorization", "Bearer $idToken")
                    .build()

                val (factsUpdated, factsRetired) = withContext(Dispatchers.IO) {
                    okHttpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful) {
                            throw Exception("Server error ${response.code}")
                        }
                        val body = response.body?.string() ?: "{}"
                        val json = JSONObject(body)
                        Pair(json.optInt("factsUpdated", 0), json.optInt("factsRetired", 0))
                    }
                }

                val refreshedAt = formatLastReflectedAt(user.uid)
                _state.value = _state.value.copy(
                    reflectionState = ReflectionState.Done(factsUpdated, factsRetired),
                    lastReflectedAt = refreshedAt
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    reflectionState = ReflectionState.Failed(e.message ?: "Unknown error")
                )
            }
        }
    }

    private suspend fun formatLastReflectedAt(uid: String): String? {
        return try {
            val doc = firebaseFirestore.collection("users").document(uid).get().await()
            val ts = doc.getTimestamp("lastReflectedAt") ?: return null
            SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(ts.toDate())
        } catch (e: Exception) {
            null
        }
    }

    fun setVoiceEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(voiceEnabled = enabled)
        updateField("voiceEnabled", enabled)
    }

    fun setMoodReadEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(moodReadEnabled = enabled)
        updateField("moodReadEnabled", enabled)
    }

    fun setDailyBriefingEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(dailyBriefingEnabled = enabled)
        updateField("dailyBriefingEnabled", enabled)
    }

    fun setFirmness(firmness: String) {
        _state.value = _state.value.copy(firmness = firmness)
        updateField("firmness", firmness)
    }

    fun setLanguage(language: String) {
        _state.value = _state.value.copy(language = language)
        updateField("language", language)
    }

    fun deleteAccount(onComplete: () -> Unit) {
        val uid = firebaseAuth.currentUser?.uid ?: return
        viewModelScope.launch {
            try {
                firebaseFirestore.collection("users").document(uid).delete().await()
                firebaseAuth.currentUser?.delete()?.await()
                onComplete()
            } catch (e: Exception) {
                // silently fail
            }
        }
    }

    private fun updateField(field: String, value: Any) {
        val uid = firebaseAuth.currentUser?.uid ?: return
        viewModelScope.launch {
            try {
                firebaseFirestore.collection("users").document(uid).update(field, value).await()
            } catch (e: Exception) {
                // optimistic update already applied
            }
        }
    }

    companion object {
        private const val REFLECTION_ENDPOINT =
            "https://asia-south1-fingaurd-1b25e.cloudfunctions.net/runReflection"
    }
}
