package com.finguard.ui.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject

data class CategorySpend(val category: String, val amount: Double, val count: Int)
data class MerchantSpend(val merchant: String, val amount: Double, val count: Int)

data class AnalyticsState(
    val isLoading: Boolean = true,
    val month: YearMonth = YearMonth.now(),
    val totalSpent: Double = 0.0,
    val totalBudget: Double = 0.0,
    val categoryBreakdown: List<CategorySpend> = emptyList(),
    val topMerchants: List<MerchantSpend> = emptyList(),
    val dailySpend: Map<Int, Double> = emptyMap(),
    val txnCount: Int = 0
)

@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) : ViewModel() {

    private val _state = MutableStateFlow(AnalyticsState())
    val state: StateFlow<AnalyticsState> = _state.asStateFlow()

    init { load() }

    fun previousMonth() {
        _state.value = _state.value.copy(month = _state.value.month.minusMonths(1), isLoading = true)
        load()
    }

    fun nextMonth() {
        val next = _state.value.month.plusMonths(1)
        if (next <= YearMonth.now()) {
            _state.value = _state.value.copy(month = next, isLoading = true)
            load()
        }
    }

    fun load() {
        val uid = auth.currentUser?.uid ?: return
        val month = _state.value.month

        viewModelScope.launch {
            try {
                val zone = ZoneId.systemDefault()
                val monthStart = month.atDay(1).atStartOfDay(zone).toInstant()
                val monthEnd = month.atEndOfMonth().atTime(23, 59, 59).atZone(zone).toInstant()

                val txnDocs = firestore.collection("users").document(uid)
                    .collection("transactions")
                    .whereGreaterThanOrEqualTo("timestamp", Timestamp(monthStart.epochSecond, 0))
                    .whereLessThanOrEqualTo("timestamp", Timestamp(monthEnd.epochSecond, 0))
                    .get().await()

                val budgetDoc = firestore.collection("users").document(uid)
                    .collection("budgets").document(month.toString())
                    .get().await()

                val totalBudget = budgetDoc.getDouble("totalBudget") ?: 0.0

                data class RawTxn(val amount: Double, val category: String, val merchant: String, val day: Int, val type: String)

                val transactions = txnDocs.documents.mapNotNull { doc ->
                    val ts = doc.getTimestamp("timestamp")?.toDate()?.time ?: return@mapNotNull null
                    val amount = doc.getDouble("amount") ?: return@mapNotNull null
                    val category = doc.getString("category") ?: "other"
                    val merchant = doc.getString("merchant") ?: "Unknown"
                    val day = Instant.ofEpochMilli(ts).atZone(zone).dayOfMonth
                    val type = doc.getString("type") ?: "debit"
                    RawTxn(amount, category, merchant, day, type)
                }

                val debits = transactions.filter { it.type == "debit" }

                val totalSpent = debits.sumOf { it.amount }

                val categoryBreakdown = debits
                    .groupBy { it.category }
                    .map { (cat, items) -> CategorySpend(cat, items.sumOf { it.amount }, items.size) }
                    .sortedByDescending { it.amount }

                val topMerchants = debits
                    .groupBy { it.merchant.lowercase().trim() }
                    .map { (_, items) ->
                        MerchantSpend(items.first().merchant, items.sumOf { it.amount }, items.size)
                    }
                    .sortedByDescending { it.amount }
                    .take(5)

                val dailySpend = debits
                    .groupBy { it.day }
                    .mapValues { (_, items) -> items.sumOf { it.amount } }

                _state.value = _state.value.copy(
                    isLoading = false,
                    totalSpent = totalSpent,
                    totalBudget = totalBudget,
                    categoryBreakdown = categoryBreakdown,
                    topMerchants = topMerchants,
                    dailySpend = dailySpend,
                    txnCount = debits.size
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false)
            }
        }
    }
}
