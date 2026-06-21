package com.finguard.ui.goals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.UUID
import javax.inject.Inject
import kotlin.math.ceil

data class Goal(
    val id: String,
    val name: String,
    val emoji: String,
    val targetAmount: Double,
    val currentAmount: Double,
    val targetDate: LocalDate?,
    val monthlySavings: Double,
    val createdAt: Long
) {
    val progressFraction: Float get() = (currentAmount / targetAmount).toFloat().coerceIn(0f, 1f)
    val remaining: Double get() = (targetAmount - currentAmount).coerceAtLeast(0.0)
    val isComplete: Boolean get() = currentAmount >= targetAmount

    fun monthsToGoal(monthlySavingsRate: Double): Double? {
        if (isComplete) return 0.0
        if (monthlySavingsRate <= 0) return null
        return ceil(remaining / monthlySavingsRate)
    }

    fun monthlyNeeded(monthsLeft: Long): Double? {
        if (monthsLeft <= 0) return null
        return ceil(remaining / monthsLeft)
    }
}

data class GoalsState(
    val isLoading: Boolean = true,
    val goals: List<Goal> = emptyList(),
    val monthlySavingsRate: Double = 0.0,
    val showCreateSheet: Boolean = false,
    val showAddMoneyFor: String? = null,
    val createError: String? = null
)

@HiltViewModel
class GoalsViewModel @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) : ViewModel() {

    private val _state = MutableStateFlow(GoalsState())
    val state: StateFlow<GoalsState> = _state.asStateFlow()

    init { load() }

    fun load() {
        val uid = auth.currentUser?.uid ?: return
        viewModelScope.launch {
            try {
                val goalDocs = firestore.collection("users").document(uid)
                    .collection("goals")
                    .orderBy("createdAt")
                    .get().await()

                val budgetDoc = firestore.collection("users").document(uid)
                    .collection("budgets").document(YearMonth.now().toString())
                    .get().await()

                val totalBudget = budgetDoc.getDouble("totalBudget") ?: 0.0
                val totalSpent = budgetDoc.getDouble("totalSpent") ?: 0.0
                val monthlySavingsRate = (totalBudget - totalSpent).coerceAtLeast(0.0)

                val goals = goalDocs.documents.mapNotNull { doc ->
                    val targetDateTs = doc.getTimestamp("targetDate")
                    val targetDate = targetDateTs?.toDate()?.toInstant()
                        ?.atZone(ZoneId.systemDefault())?.toLocalDate()
                    Goal(
                        id = doc.id,
                        name = doc.getString("name") ?: return@mapNotNull null,
                        emoji = doc.getString("emoji") ?: "🎯",
                        targetAmount = doc.getDouble("targetAmount") ?: return@mapNotNull null,
                        currentAmount = doc.getDouble("currentAmount") ?: 0.0,
                        targetDate = targetDate,
                        monthlySavings = doc.getDouble("monthlySavings") ?: 0.0,
                        createdAt = doc.getTimestamp("createdAt")?.toDate()?.time ?: 0L
                    )
                }

                _state.value = _state.value.copy(
                    isLoading = false,
                    goals = goals,
                    monthlySavingsRate = monthlySavingsRate
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false)
            }
        }
    }

    fun createGoal(name: String, emoji: String, targetAmount: Double, targetDate: LocalDate?) {
        val uid = auth.currentUser?.uid ?: run {
            _state.value = _state.value.copy(createError = "Not signed in")
            return
        }
        val id = UUID.randomUUID().toString()
        _state.value = _state.value.copy(createError = null, showCreateSheet = false)
        viewModelScope.launch {
            try {
                val data = mutableMapOf<String, Any>(
                    "name" to name,
                    "emoji" to emoji,
                    "targetAmount" to targetAmount,
                    "currentAmount" to 0.0,
                    "createdAt" to Timestamp.now()
                )
                if (targetDate != null) {
                    val instant = targetDate.atStartOfDay(ZoneId.systemDefault()).toInstant()
                    data["targetDate"] = Timestamp(instant.epochSecond, 0)
                }
                firestore.collection("users").document(uid)
                    .collection("goals").document(id)
                    .set(data).await()
                load()
            } catch (e: Exception) {
                android.util.Log.e("GoalsVM", "createGoal failed: ${e.javaClass.simpleName}: ${e.message}")
                _state.value = _state.value.copy(createError = e.message ?: "Failed to save goal")
            }
        }
    }

    fun addMoney(goalId: String, amount: Double) {
        val uid = auth.currentUser?.uid ?: return
        viewModelScope.launch {
            try {
                firestore.collection("users").document(uid)
                    .collection("goals").document(goalId)
                    .update("currentAmount", FieldValue.increment(amount)).await()
                _state.value = _state.value.copy(showAddMoneyFor = null)
                load()
            } catch (_: Exception) {}
        }
    }

    fun deleteGoal(goalId: String) {
        val uid = auth.currentUser?.uid ?: return
        viewModelScope.launch {
            try {
                firestore.collection("users").document(uid)
                    .collection("goals").document(goalId)
                    .delete().await()
                load()
            } catch (_: Exception) {}
        }
    }

    fun showCreateSheet() { _state.value = _state.value.copy(showCreateSheet = true) }
    fun hideCreateSheet() { _state.value = _state.value.copy(showCreateSheet = false) }
    fun showAddMoney(goalId: String) { _state.value = _state.value.copy(showAddMoneyFor = goalId) }
    fun hideAddMoney() { _state.value = _state.value.copy(showAddMoneyFor = null) }
}
