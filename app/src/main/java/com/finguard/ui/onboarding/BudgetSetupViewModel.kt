package com.finguard.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finguard.data.database.dao.BudgetDao
import com.finguard.data.database.entity.BudgetCategoryEntity
import com.finguard.data.database.entity.BudgetEntity
import com.finguard.domain.model.BudgetCategory
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class BudgetSetupViewModel @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firebaseFirestore: FirebaseFirestore,
    private val budgetDao: BudgetDao
) : ViewModel() {

    val inHandSalary = MutableStateFlow("")
    val rent = MutableStateFlow("")
    val savings = MutableStateFlow("")
    val foodDeliveryBudget = MutableStateFlow("")

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isSuccess = MutableStateFlow(false)
    val isSuccess: StateFlow<Boolean> = _isSuccess.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun setInHandSalary(v: String) { inHandSalary.value = v }
    fun setRent(v: String) { rent.value = v }
    fun setSavings(v: String) { savings.value = v }
    fun setFoodDelivery(v: String) { foodDeliveryBudget.value = v }

    fun saveBudget() {
        val uid = firebaseAuth.currentUser?.uid ?: return
        val inHand = inHandSalary.value.toDoubleOrNull() ?: 65000.0
        val rentAmt = rent.value.toDoubleOrNull() ?: 0.0
        val savingsAmt = savings.value.toDoubleOrNull() ?: 0.0
        val foodDeliveryAmt = foodDeliveryBudget.value.toDoubleOrNull() ?: 2000.0

        val daysInMonth = YearMonth.now().lengthOfMonth().toDouble()
        val discretionary = (inHand - rentAmt - savingsAmt).coerceAtLeast(0.0)
        val dailyBudget = discretionary / daysInMonth

        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            try {
                val month = YearMonth.now().toString()
                val budgetId = UUID.randomUUID().toString()

                val categories = buildCategories(inHand, rentAmt, savingsAmt, foodDeliveryAmt)

                val budgetDoc = mapOf(
                    "month" to month,
                    "salary" to inHand,
                    "alreadySpentOnSalaryDay" to 0.0,
                    "totalBudget" to inHand,
                    "totalSpent" to 0.0,
                    "dailyBudget" to dailyBudget,
                    "createdAt" to com.google.firebase.Timestamp.now(),
                    "updatedAt" to com.google.firebase.Timestamp.now(),
                    "categories" to categories.mapValues {
                        mapOf(
                            "budget" to it.value.budget,
                            "spent" to 0.0,
                            "maxOrders" to (it.value.maxOrders ?: 0),
                            "ordersUsed" to 0
                        )
                    }
                )

                firebaseFirestore.document("users/$uid/budgets/$month").set(budgetDoc).await()

                val budgetEntity = BudgetEntity(
                    id = budgetId,
                    userId = uid,
                    month = month,
                    salary = inHand,
                    alreadySpentOnSalaryDay = 0.0,
                    totalBudget = inHand,
                    totalSpent = 0.0,
                    dailyBudget = dailyBudget,
                    createdAt = System.currentTimeMillis() / 1000,
                    updatedAt = System.currentTimeMillis() / 1000
                )
                budgetDao.insertBudget(budgetEntity)

                categories.forEach { (name, category) ->
                    budgetDao.insertCategory(
                        BudgetCategoryEntity(
                            id = UUID.randomUUID().toString(),
                            budgetId = budgetId,
                            categoryName = name,
                            budget = category.budget,
                            spent = 0.0,
                            maxOrders = category.maxOrders,
                            ordersUsed = 0
                        )
                    )
                }

                _isSuccess.value = true
            } catch (e: Exception) {
                _error.value = e.message ?: "Failed to save budget"
            } finally {
                _isLoading.value = false
            }
        }
    }

    private fun buildCategories(
        inHand: Double,
        rent: Double,
        savings: Double,
        foodDelivery: Double
    ): Map<String, BudgetCategory> {
        val remaining = (inHand - rent - savings).coerceAtLeast(0.0)
        return mapOf(
            "rent" to BudgetCategory(budget = rent),
            "savings" to BudgetCategory(budget = savings),
            "foodDelivery" to BudgetCategory(budget = foodDelivery, maxOrders = 4),
            "groceries" to BudgetCategory(budget = remaining * 0.20),
            "transport" to BudgetCategory(budget = remaining * 0.15),
            "electricity" to BudgetCategory(budget = remaining * 0.07),
            "subscriptions" to BudgetCategory(budget = remaining * 0.04),
            "health" to BudgetCategory(budget = remaining * 0.10),
            "personal" to BudgetCategory(budget = remaining * 0.14),
            "emergency" to BudgetCategory(budget = remaining * 0.10)
        )
    }

    private fun daysLeftInMonth(): Int {
        val today = LocalDate.now()
        return (today.lengthOfMonth() - today.dayOfMonth + 1).coerceAtLeast(1)
    }
}
