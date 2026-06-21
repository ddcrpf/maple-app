package com.finguard.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finguard.ui.navigation.Route
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

@HiltViewModel
class SplashViewModel @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firebaseFirestore: FirebaseFirestore
) : ViewModel() {

    val startDestination: StateFlow<String?> = flow {
        val user = firebaseAuth.currentUser
        if (user == null) {
            emit(Route.ONBOARDING)
            return@flow
        }
        val doc = firebaseFirestore.collection("users").document(user.uid).get().await()
        val complete = doc.getBoolean("onboardingComplete") ?: false
        emit(if (complete) Route.HOME else Route.ONBOARDING)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)
}
