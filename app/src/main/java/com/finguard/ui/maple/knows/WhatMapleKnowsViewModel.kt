package com.finguard.ui.maple.knows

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

data class PersonaInsight(
    val id: String,
    val category: String,
    val insight: String,
    val howLearned: String,
    val canEdit: Boolean = true
)

data class WhatMapleKnowsState(
    val isLoading: Boolean = true,
    val insights: List<PersonaInsight> = emptyList()
)

@HiltViewModel
class WhatMapleKnowsViewModel @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firebaseFirestore: FirebaseFirestore
) : ViewModel() {

    private val _state = MutableStateFlow(WhatMapleKnowsState())
    val state: StateFlow<WhatMapleKnowsState> = _state.asStateFlow()

    init {
        loadInsights()
    }

    private fun loadInsights() {
        val uid = firebaseAuth.currentUser?.uid ?: return
        viewModelScope.launch {
            try {
                val docs = firebaseFirestore
                    .collection("users").document(uid)
                    .collection("persona")
                    .get().await()

                val insights = docs.documents.mapNotNull { doc ->
                    PersonaInsight(
                        id = doc.id,
                        category = doc.getString("category") ?: return@mapNotNull null,
                        insight = doc.getString("insight") ?: return@mapNotNull null,
                        howLearned = doc.getString("howLearned") ?: "",
                        canEdit = doc.getBoolean("canEdit") ?: true
                    )
                }

                _state.value = WhatMapleKnowsState(
                    isLoading = false,
                    insights = insights
                )
            } catch (e: Exception) {
                _state.value = WhatMapleKnowsState(
                    isLoading = false,
                    insights = emptyList()
                )
            }
        }
    }

    fun forgetInsight(id: String) {
        val uid = firebaseAuth.currentUser?.uid ?: return
        _state.value = _state.value.copy(
            insights = _state.value.insights.filter { it.id != id }
        )
        viewModelScope.launch {
            try {
                firebaseFirestore
                    .collection("users").document(uid)
                    .collection("persona").document(id)
                    .delete().await()
            } catch (e: Exception) {
                // non-critical
            }
        }
    }
}
