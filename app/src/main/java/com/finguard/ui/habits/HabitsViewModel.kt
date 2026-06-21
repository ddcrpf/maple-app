package com.finguard.ui.habits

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
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.UUID
import javax.inject.Inject

data class Habit(
    val id: String,
    val name: String,
    val emoji: String,
    val dailyLimit: Int,
    val avgCost: Double,
    val streak: Int,
    val todayCount: Int,
    val todayDate: String
)

data class HabitsState(
    val isLoading: Boolean = true,
    val habits: List<Habit> = emptyList(),
    val showCreateSheet: Boolean = false,
    val createError: String? = null
)

@HiltViewModel
class HabitsViewModel @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) : ViewModel() {

    private val _state = MutableStateFlow(HabitsState())
    val state: StateFlow<HabitsState> = _state.asStateFlow()

    init { load() }

    fun load() {
        val uid = auth.currentUser?.uid ?: return
        viewModelScope.launch {
            try {
                val docs = firestore.collection("users").document(uid)
                    .collection("habits").get().await()
                val today = LocalDate.now().toString()
                val habits = docs.documents.mapNotNull { doc ->
                    val storedDate = doc.getString("todayDate") ?: today
                    val storedCount = (doc.getLong("todayCount") ?: 0).toInt()
                    val storedStreak = (doc.getLong("streak") ?: 0).toInt()
                    val limit = (doc.getLong("dailyLimit") ?: 1).toInt()

                    val (streak, todayCount) = rolloverIfNeeded(
                        storedDate, storedCount, storedStreak, limit, today, uid, doc.id
                    )

                    Habit(
                        id = doc.id,
                        name = doc.getString("name") ?: return@mapNotNull null,
                        emoji = doc.getString("emoji") ?: "📌",
                        dailyLimit = limit,
                        avgCost = doc.getDouble("avgCost") ?: 0.0,
                        streak = streak,
                        todayCount = todayCount,
                        todayDate = today
                    )
                }
                _state.value = _state.value.copy(isLoading = false, habits = habits)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false)
            }
        }
    }

    private suspend fun rolloverIfNeeded(
        storedDate: String,
        storedCount: Int,
        storedStreak: Int,
        limit: Int,
        today: String,
        uid: String,
        habitId: String
    ): Pair<Int, Int> {
        if (storedDate == today) return storedStreak to storedCount

        val stored = LocalDate.parse(storedDate)
        val todayDate = LocalDate.parse(today)
        val daysDiff = ChronoUnit.DAYS.between(stored, todayDate)

        val newStreak = when {
            storedCount <= limit && daysDiff == 1L -> storedStreak + 1
            else -> 0
        }

        firestore.collection("users").document(uid)
            .collection("habits").document(habitId)
            .update(mapOf("streak" to newStreak, "todayCount" to 0, "todayDate" to today))

        return newStreak to 0
    }

    fun logHabit(habitId: String) {
        val uid = auth.currentUser?.uid ?: return
        val habit = _state.value.habits.find { it.id == habitId } ?: return
        val today = LocalDate.now().toString()

        val newCount = habit.todayCount + 1
        val newStreak = if (newCount > habit.dailyLimit) 0 else habit.streak

        _state.value = _state.value.copy(
            habits = _state.value.habits.map {
                if (it.id == habitId) it.copy(todayCount = newCount, streak = newStreak) else it
            }
        )

        viewModelScope.launch {
            try {
                firestore.collection("users").document(uid)
                    .collection("habits").document(habitId)
                    .update(mapOf(
                        "todayCount" to newCount,
                        "todayDate" to today,
                        "streak" to newStreak
                    ))
            } catch (e: Exception) {
                // revert optimistic update
                _state.value = _state.value.copy(
                    habits = _state.value.habits.map {
                        if (it.id == habitId) habit else it
                    }
                )
            }
        }
    }

    fun createHabit(name: String, emoji: String, dailyLimit: Int, avgCost: Double) {
        val uid = auth.currentUser?.uid ?: return
        if (name.isBlank()) {
            _state.value = _state.value.copy(createError = "Name is required")
            return
        }
        _state.value = _state.value.copy(showCreateSheet = false, createError = null)

        val id = UUID.randomUUID().toString()
        val today = LocalDate.now().toString()
        val habit = Habit(id, name.trim(), emoji, dailyLimit, avgCost, 0, 0, today)

        _state.value = _state.value.copy(habits = _state.value.habits + habit)

        viewModelScope.launch {
            try {
                firestore.collection("users").document(uid)
                    .collection("habits").document(id)
                    .set(mapOf(
                        "name" to habit.name,
                        "emoji" to habit.emoji,
                        "dailyLimit" to habit.dailyLimit,
                        "avgCost" to habit.avgCost,
                        "streak" to 0,
                        "todayCount" to 0,
                        "todayDate" to today
                    ))
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    habits = _state.value.habits.filter { it.id != id },
                    createError = e.message
                )
            }
        }
    }

    fun deleteHabit(habitId: String) {
        val uid = auth.currentUser?.uid ?: return
        _state.value = _state.value.copy(
            habits = _state.value.habits.filter { it.id != habitId }
        )
        viewModelScope.launch {
            firestore.collection("users").document(uid)
                .collection("habits").document(habitId).delete()
        }
    }

    fun showCreateSheet() { _state.value = _state.value.copy(showCreateSheet = true, createError = null) }
    fun hideCreateSheet() { _state.value = _state.value.copy(showCreateSheet = false, createError = null) }
}
