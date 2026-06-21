package com.finguard.ui.grow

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
import java.time.YearMonth
import javax.inject.Inject

data class Goal(
    val id: String,
    val name: String,
    val targetAmount: Double,
    val savedAmount: Double
)

data class Habit(
    val id: String,
    val name: String,
    val streakDays: Int,
    val savedThisWeek: Double
)

data class GrowState(
    val isLoading: Boolean = true,
    val health: Float = 0.7f,
    val goals: List<Goal> = emptyList(),
    val habits: List<Habit> = emptyList(),
    val totalSaved: Double = 0.0,
    val showMilestone: Boolean = false
)

@HiltViewModel
class GrowViewModel @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firebaseFirestore: FirebaseFirestore
) : ViewModel() {

    private val _state = MutableStateFlow(GrowState())
    val state: StateFlow<GrowState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        val uid = firebaseAuth.currentUser?.uid ?: return
        val month = YearMonth.now().toString()

        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true)
            loadBudget(uid, month)
            loadGoals(uid)
            loadHabits(uid)
        }
    }

    private suspend fun loadBudget(uid: String, month: String) {
        try {
            val doc = firebaseFirestore
                .collection("users").document(uid)
                .collection("budgets").document(month)
                .get().await()
            val totalBudget = doc.getDouble("totalBudget") ?: 0.0
            val totalSpent = doc.getDouble("totalSpent") ?: 0.0
            val totalSavedField = doc.getDouble("totalSaved")
            val health = if (totalBudget > 0)
                ((totalBudget - totalSpent) / totalBudget).toFloat().coerceIn(0f, 1f)
            else 0.7f
            val totalSaved = totalSavedField ?: (totalBudget - totalSpent).coerceAtLeast(0.0)
            _state.value = _state.value.copy(
                isLoading = false,
                health = health,
                totalSaved = totalSaved
            )
        } catch (e: Exception) {
            _state.value = _state.value.copy(isLoading = false)
        }
    }

    private suspend fun loadGoals(uid: String) {
        try {
            val docs = firebaseFirestore
                .collection("users").document(uid)
                .collection("goals")
                .get().await()
            val goals = docs.documents.mapNotNull { doc ->
                val name = doc.getString("name") ?: return@mapNotNull null
                val target = doc.getDouble("targetAmount") ?: return@mapNotNull null
                val saved = doc.getDouble("savedAmount") ?: 0.0
                Goal(id = doc.id, name = name, targetAmount = target, savedAmount = saved)
            }
            val hasMilestone = goals.any { it.savedAmount >= it.targetAmount }
            _state.value = _state.value.copy(goals = goals, showMilestone = hasMilestone)
        } catch (e: Exception) {
            _state.value = _state.value.copy(goals = emptyList())
        }
    }

    private suspend fun loadHabits(uid: String) {
        try {
            val docs = firebaseFirestore
                .collection("users").document(uid)
                .collection("habits")
                .get().await()
            val habits = docs.documents.mapNotNull { doc ->
                val name = doc.getString("name") ?: return@mapNotNull null
                val streak = doc.getLong("streakDays")?.toInt() ?: 0
                val saved = doc.getDouble("savedThisWeek") ?: 0.0
                Habit(id = doc.id, name = name, streakDays = streak, savedThisWeek = saved)
            }
            _state.value = _state.value.copy(habits = habits)
        } catch (e: Exception) {
            _state.value = _state.value.copy(habits = emptyList())
        }
    }
}
