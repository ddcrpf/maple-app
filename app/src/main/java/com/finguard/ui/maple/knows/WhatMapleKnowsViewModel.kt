package com.finguard.ui.maple.knows

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finguard.data.mind.MindFact
import com.finguard.data.mind.MindRepository
import com.google.firebase.auth.FirebaseAuth
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class WhatMapleKnowsState(
    val isLoading: Boolean = true,
    val facts: List<MindFact> = emptyList(),
    val editingFactId: String? = null
)

@HiltViewModel
class WhatMapleKnowsViewModel @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val mindRepository: MindRepository
) : ViewModel() {

    private val _state = MutableStateFlow(WhatMapleKnowsState())
    val state: StateFlow<WhatMapleKnowsState> = _state.asStateFlow()

    init {
        loadFacts()
    }

    private fun loadFacts() {
        val uid = firebaseAuth.currentUser?.uid ?: run {
            _state.value = WhatMapleKnowsState(isLoading = false)
            return
        }
        viewModelScope.launch {
            try {
                val facts = mindRepository.readAll(uid)
                _state.value = WhatMapleKnowsState(isLoading = false, facts = facts)
            } catch (e: Exception) {
                _state.value = WhatMapleKnowsState(isLoading = false)
            }
        }
    }

    fun startEditing(factId: String) {
        _state.value = _state.value.copy(editingFactId = factId)
    }

    fun cancelEditing() {
        _state.value = _state.value.copy(editingFactId = null)
    }

    fun correctFact(factId: String, newStatement: String) {
        val uid = firebaseAuth.currentUser?.uid ?: return
        _state.value = _state.value.copy(
            editingFactId = null,
            facts = _state.value.facts.map { fact ->
                if (fact.id == factId) {
                    fact.copy(
                        statement = newStatement,
                        source = com.finguard.data.mind.MindFactSource.USER,
                        confidence = 0.95,
                        editableByUser = true
                    )
                } else {
                    fact
                }
            }
        )
        viewModelScope.launch {
            try {
                mindRepository.applyCorrection(uid, factId, newStatement)
            } catch (e: Exception) {
                // non-critical
            }
        }
    }

    fun confirmFact(factId: String) {
        val uid = firebaseAuth.currentUser?.uid ?: return
        val fact = _state.value.facts.firstOrNull { it.id == factId } ?: return
        val confirmedStatement = fact.statement
        correctFact(factId, confirmedStatement)
        viewModelScope.launch {
            try {
                mindRepository.applyCorrection(uid, factId, confirmedStatement)
            } catch (e: Exception) {
                // non-critical
            }
        }
    }

    fun forgetFact(factId: String) {
        val uid = firebaseAuth.currentUser?.uid ?: return
        _state.value = _state.value.copy(facts = _state.value.facts.filter { it.id != factId })
        viewModelScope.launch {
            try {
                mindRepository.deleteFact(uid, factId)
            } catch (e: Exception) {
                // non-critical
            }
        }
    }
}
