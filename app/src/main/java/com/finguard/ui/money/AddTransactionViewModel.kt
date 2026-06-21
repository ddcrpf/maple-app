package com.finguard.ui.money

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
import java.time.YearMonth
import java.util.UUID
import javax.inject.Inject

data class AddTransactionState(
    val amount: String = "",
    val merchant: String = "",
    val category: String = "other",
    val bank: String = "",
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    val error: String? = null
)

val transactionCategories = listOf(
    "food_delivery",
    "grocery",
    "travel",
    "shopping",
    "health",
    "entertainment",
    "utilities",
    "recharge",
    "other"
)

@HiltViewModel
class AddTransactionViewModel @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firebaseFirestore: FirebaseFirestore
) : ViewModel() {

    private val _state = MutableStateFlow(AddTransactionState())
    val state: StateFlow<AddTransactionState> = _state.asStateFlow()

    fun updateAmount(v: String) {
        _state.value = _state.value.copy(amount = v, error = null)
    }

    fun updateMerchant(v: String) {
        _state.value = _state.value.copy(merchant = v, error = null)
    }

    fun updateCategory(v: String) {
        _state.value = _state.value.copy(category = v)
    }

    fun updateBank(v: String) {
        _state.value = _state.value.copy(bank = v)
    }

    fun saveTransaction() {
        val s = _state.value

        val amountDouble = s.amount.toDoubleOrNull()
        if (amountDouble == null || amountDouble <= 0.0) {
            _state.value = s.copy(error = "Enter a valid amount greater than zero.")
            return
        }
        if (s.merchant.isBlank()) {
            _state.value = s.copy(error = "Merchant name cannot be empty.")
            return
        }

        val uid = firebaseAuth.currentUser?.uid
        if (uid == null) {
            _state.value = s.copy(error = "You are not signed in.")
            return
        }

        _state.value = s.copy(isSaving = true, error = null)

        viewModelScope.launch {
            try {
                val docId = UUID.randomUUID().toString()
                val currentMonth = YearMonth.now().toString()

                val txData = mapOf(
                    "id" to docId,
                    "amount" to amountDouble,
                    "merchant" to s.merchant.trim(),
                    "category" to s.category,
                    "bank" to s.bank.trim(),
                    "type" to "debit",
                    "source" to "manual",
                    "timestamp" to Timestamp.now()
                )

                val txRef = firebaseFirestore
                    .collection("users").document(uid)
                    .collection("transactions").document(docId)

                val budgetRef = firebaseFirestore
                    .collection("users").document(uid)
                    .collection("budgets").document(currentMonth)

                txRef.set(txData).await()
                budgetRef.update("totalSpent", FieldValue.increment(amountDouble)).await()

                _state.value = _state.value.copy(isSaving = false, isSaved = true)
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    isSaving = false,
                    error = e.message ?: "Something went wrong. Please try again."
                )
            }
        }
    }
}
