package com.finguard.ui.you

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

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
    val dailyBriefingEnabled: Boolean = true
)

@HiltViewModel
class YouViewModel @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firebaseFirestore: FirebaseFirestore
) : ViewModel() {

    private val _state = MutableStateFlow(YouState())
    val state: StateFlow<YouState> = _state.asStateFlow()

    init {
        load()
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

            _state.value = _state.value.copy(
                isLoading = false,
                salaryDay = salaryDay,
                inHandSalary = inHandSalary,
                savingsTargetPct = savingsTargetPct,
                firmness = firmness,
                language = language,
                voiceEnabled = voiceEnabled,
                moodReadEnabled = moodReadEnabled,
                dailyBriefingEnabled = dailyBriefingEnabled
            )
        } catch (e: Exception) {
            _state.value = _state.value.copy(isLoading = false)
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
}
