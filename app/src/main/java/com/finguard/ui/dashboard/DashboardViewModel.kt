package com.finguard.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finguard.data.mind.MindFactType
import com.finguard.data.mind.MindRepository
import com.finguard.data.mind.TreeNoteGenerator
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject

enum class QuestionType { Priorities, Consumption }

data class MapleQuestion(
    val id: String,
    val text: String,
    val type: QuestionType
)

data class BudgetReplan(
    val message: String,
    val detail: String
)

data class VerdictSummary(
    val id: String,
    val timestamp: Long,
    val verdict: String,
    val transcript: String,
    val reasoning: String,
    val outcome: String = "UNKNOWN"
)

data class DashboardState(
    val isLoading: Boolean = true,
    val userName: String = "",
    val dailyBudget: Double = 0.0,
    val monthlyRemaining: Double = 0.0,
    val totalBudget: Double = 0.0,
    val totalSpent: Double = 0.0,
    val salary: Double = 0.0,
    val salaryDay: Int = 1,
    val recentVerdicts: List<VerdictSummary> = emptyList(),
    val verdictsByDay: Map<Int, String> = emptyMap(),
    val spendByDay: Map<Int, Double> = emptyMap(),
    val mapleQuestion: MapleQuestion? = null,
    val budgetReplan: BudgetReplan? = null,
    val treeNote: String = ""
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firebaseFirestore: FirebaseFirestore,
    private val mindRepository: MindRepository
) : ViewModel() {

    private val _state = MutableStateFlow(DashboardState())
    val state: StateFlow<DashboardState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        val uid = firebaseAuth.currentUser?.uid ?: return
        val userName = firebaseAuth.currentUser?.displayName?.split(" ")?.firstOrNull() ?: "there"
        val month = YearMonth.now().toString()

        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, userName = userName)
            loadBudget(uid, month)
            loadVerdicts(uid)
            loadTransactions(uid)
            loadUserProfile(uid)
            val health = if (_state.value.totalBudget > 0)
                (_state.value.monthlyRemaining / _state.value.totalBudget).toFloat().coerceIn(0f, 1f)
            else 0.7f
            val todaySpent = _state.value.spendByDay[LocalDate.now().dayOfMonth] ?: 0.0
            val dailySpendFraction = if (_state.value.dailyBudget > 0)
                (todaySpent / _state.value.dailyBudget).toFloat().coerceIn(0f, 1f)
            else 0f
            loadIntelligence(uid, health)
            loadTreeNote(uid, health, dailySpendFraction)
        }
    }

    fun dismissQuestion() {
        val uid = firebaseAuth.currentUser?.uid ?: return
        _state.value = _state.value.copy(mapleQuestion = null)
        viewModelScope.launch {
            try {
                firebaseFirestore
                    .collection("users").document(uid)
                    .collection("mapleQuestion").document("current")
                    .update("dismissed", true)
            } catch (e: Exception) {
                // non-critical
            }
        }
    }

    private suspend fun loadBudget(uid: String, month: String) {
        try {
            val budgetDoc = firebaseFirestore
                .collection("users").document(uid)
                .collection("budgets").document(month)
                .get().await()
            val dailyBudget = budgetDoc.getDouble("dailyBudget") ?: 0.0
            val totalBudget = budgetDoc.getDouble("totalBudget") ?: 0.0
            val totalSpent = budgetDoc.getDouble("totalSpent") ?: 0.0
            val salary = budgetDoc.getDouble("salary") ?: 0.0
            _state.value = _state.value.copy(
                isLoading = false,
                dailyBudget = dailyBudget,
                totalBudget = totalBudget,
                totalSpent = totalSpent,
                salary = salary,
                monthlyRemaining = (totalBudget - totalSpent).coerceAtLeast(0.0)
            )
        } catch (e: Exception) {
            _state.value = _state.value.copy(isLoading = false)
        }
    }

    private suspend fun loadVerdicts(uid: String) {
        try {
            val verdictDocs = firebaseFirestore
                .collection("users").document(uid)
                .collection("guardVerdicts")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(20)
                .get().await()
            val verdicts = verdictDocs.documents.mapNotNull { doc ->
                val ts = doc.getDate("timestamp")?.time ?: return@mapNotNull null
                VerdictSummary(
                    id = doc.id,
                    timestamp = ts,
                    verdict = doc.getString("verdict") ?: "",
                    transcript = doc.getString("userInput") ?: "",
                    reasoning = doc.getString("claudeReasoning") ?: "",
                    outcome = doc.getString("outcome") ?: "UNKNOWN"
                )
            }
            val verdictsByDay = verdicts
                .groupBy { v ->
                    Instant.ofEpochMilli(v.timestamp)
                        .atZone(ZoneId.systemDefault())
                        .toLocalDate().dayOfMonth
                }
                .mapValues { (_, dayVerdicts) ->
                    when {
                        dayVerdicts.any { it.verdict == "DENY" } -> "DENY"
                        dayVerdicts.any { it.verdict == "DEFER" } -> "DEFER"
                        dayVerdicts.any { it.verdict == "APPROVE" } -> "APPROVE"
                        else -> ""
                    }
                }
            _state.value = _state.value.copy(
                recentVerdicts = verdicts.take(3),
                verdictsByDay = verdictsByDay
            )
        } catch (e: Exception) {
            // verdicts are non-critical, ignore failure
        }
    }

    private suspend fun loadIntelligence(uid: String, health: Float) {
        if (health < 0.35f) {
            _state.value = _state.value.copy(
                budgetReplan = BudgetReplan(
                    message = "Main sambhal leta hoon",
                    detail = "Goal timeline 2 hafte extend hua — but rent aur zaroori kharche cover hain. Kuch karna nahi tumhe."
                )
            )
        }

        try {
            val questionDoc = firebaseFirestore
                .collection("users").document(uid)
                .collection("mapleQuestion").document("current")
                .get().await()

            if (!questionDoc.exists()) {
                val defaultQuestion = MapleQuestion(
                    id = "q1",
                    text = "Ek cheez batao jo tum tight month mein bhi kabhi sacrifice nahi karoge?",
                    type = QuestionType.Priorities
                )
                firebaseFirestore
                    .collection("users").document(uid)
                    .collection("mapleQuestion").document("current")
                    .set(
                        mapOf(
                            "id" to defaultQuestion.id,
                            "text" to defaultQuestion.text,
                            "type" to defaultQuestion.type.name,
                            "dismissed" to false
                        )
                    ).await()
                _state.value = _state.value.copy(mapleQuestion = defaultQuestion)
            } else {
                val dismissed = questionDoc.getBoolean("dismissed") ?: false
                if (!dismissed) {
                    val typeStr = questionDoc.getString("type") ?: "Priorities"
                    val questionType = try {
                        QuestionType.valueOf(typeStr)
                    } catch (e: IllegalArgumentException) {
                        QuestionType.Priorities
                    }
                    _state.value = _state.value.copy(
                        mapleQuestion = MapleQuestion(
                            id = questionDoc.getString("id") ?: "q1",
                            text = questionDoc.getString("text") ?: "",
                            type = questionType
                        )
                    )
                }
            }
        } catch (e: Exception) {
            // question is non-critical
        }
    }

    private suspend fun loadUserProfile(uid: String) {
        try {
            val doc = firebaseFirestore.collection("users").document(uid).get().await()
            val salaryDay = doc.getLong("salaryDay")?.toInt() ?: 1
            _state.value = _state.value.copy(salaryDay = salaryDay)
        } catch (e: Exception) {
            // non-critical
        }
    }

    private suspend fun loadTreeNote(uid: String, health: Float, dailySpendFraction: Float) {
        try {
            val facts = mindRepository.readAll(uid)
            val topFact = facts.firstOrNull {
                it.type == MindFactType.GOAL || it.type == MindFactType.PATTERN
            }
            val note = TreeNoteGenerator.generate(topFact, health, dailySpendFraction)
            _state.value = _state.value.copy(treeNote = note)
        } catch (e: Exception) {
            // treeNote is non-critical; UI falls back to defaultTreeNote(health)
        }
    }

    private suspend fun loadTransactions(uid: String) {
        try {
            val monthStart = YearMonth.now().atDay(1)
                .atStartOfDay(ZoneId.systemDefault()).toInstant()
            val txnDocs = firebaseFirestore
                .collection("users").document(uid)
                .collection("transactions")
                .whereGreaterThanOrEqualTo("timestamp", com.google.firebase.Timestamp(monthStart.epochSecond, 0))
                .get().await()
            val spendByDay = txnDocs.documents
                .mapNotNull { doc ->
                    val ts = doc.getTimestamp("timestamp")?.toDate()?.time ?: return@mapNotNull null
                    val amount = doc.getDouble("amount") ?: 0.0
                    val day = Instant.ofEpochMilli(ts)
                        .atZone(ZoneId.systemDefault())
                        .toLocalDate().dayOfMonth
                    day to amount
                }
                .groupBy({ it.first }, { it.second })
                .mapValues { (_, amounts) -> amounts.sum() }
            _state.value = _state.value.copy(spendByDay = spendByDay)
        } catch (e: Exception) {
            // transactions are non-critical, ignore failure
        }
    }
}
