package com.finguard.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finguard.data.database.dao.BudgetDao
import com.finguard.data.database.dao.UserDao
import com.finguard.data.database.entity.BudgetCategoryEntity
import com.finguard.data.database.entity.BudgetEntity
import com.finguard.data.database.entity.UserEntity
import com.finguard.domain.model.DefaultBudgetAllocations
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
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

data class OnboardingUiState(
    val name: String = "",
    val salary: String = "",
    val salaryDay: Int = 29,
    val alreadySpent: String = "0",
    val isLoading: Boolean = false,
    val error: String? = null,
    val isSuccess: Boolean = false
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firebaseFirestore: FirebaseFirestore,
    private val userDao: UserDao,
    private val budgetDao: BudgetDao
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    fun updateName(name: String) {
        _uiState.value = _uiState.value.copy(name = name)
    }

    fun updateSalary(salary: String) {
        _uiState.value = _uiState.value.copy(salary = salary)
    }

    fun updateSalaryDay(day: Int) {
        _uiState.value = _uiState.value.copy(salaryDay = day)
    }

    fun updateAlreadySpent(amount: String) {
        _uiState.value = _uiState.value.copy(alreadySpent = amount)
    }

    fun setError(error: String) {
        _uiState.value = _uiState.value.copy(error = error, isLoading = false)
    }

    fun signInWithGoogle(idToken: String) {
        viewModelScope.launch {
            try {
                _uiState.value = _uiState.value.copy(isLoading = true, error = null)

                val credential = GoogleAuthProvider.getCredential(idToken, null)
                firebaseAuth.signInWithCredential(credential).await()

                completeOnboarding()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = "Sign-in failed: ${e.message}"
                )
            }
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            try {
                _uiState.value = _uiState.value.copy(isLoading = true, error = null)

                val currentUser = firebaseAuth.currentUser ?: throw Exception("No authenticated user")

                // Mark as success immediately - save data in background
                _uiState.value = _uiState.value.copy(isSuccess = true, isLoading = false)

                // Save to Firestore in background (non-blocking)
                saveToDatabaseInBackground(currentUser.uid)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = "Error: ${e.message}"
                )
            }
        }
    }

    private fun saveToDatabaseInBackground(userId: String) {
        viewModelScope.launch {
            try {
                val name = _uiState.value.name.ifBlank { "User" }
                val salary = _uiState.value.salary.toDoubleOrNull() ?: 65000.0
                val salaryDay = _uiState.value.salaryDay
                val alreadySpent = _uiState.value.alreadySpent.toDoubleOrNull() ?: 0.0

                val userDocPath = "users/$userId"
                val userDoc = mapOf(
                    "displayName" to name,
                    "email" to firebaseAuth.currentUser?.email,
                    "createdAt" to com.google.firebase.Timestamp.now(),
                    "salary" to salary,
                    "salaryDay" to salaryDay,
                    "city" to "Gurgaon",
                    "currency" to "INR",
                    "onboardingComplete" to true
                )

                firebaseFirestore.document(userDocPath).set(userDoc).await()

                val userEntity = UserEntity(
                    uid = userId,
                    displayName = name,
                    email = firebaseAuth.currentUser?.email ?: "",
                    createdAt = System.currentTimeMillis() / 1000,
                    salary = salary,
                    salaryDay = salaryDay,
                    city = "Gurgaon",
                    currency = "INR",
                    onboardingComplete = true
                )
                userDao.insert(userEntity)

                val currentMonth = YearMonth.now().toString()
                createBudgetForMonth(userId, currentMonth, salary, alreadySpent)

                _uiState.value = _uiState.value.copy(isLoading = false, isSuccess = true)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = e.message ?: "Onboarding failed"
                )
            }
        }
    }

    private suspend fun createBudgetForMonth(
        userId: String,
        month: String,
        salary: Double,
        alreadySpent: Double
    ) {
        val budgetId = UUID.randomUUID().toString()
        val allocations = DefaultBudgetAllocations.getDefault(salary)
        val totalBudget = allocations.values.sumOf { it.budget }
        val remainingDays = daysLeftInMonth()
        val dailyBudget = (totalBudget - alreadySpent) / remainingDays

        val budgetEntity = BudgetEntity(
            id = budgetId,
            userId = userId,
            month = month,
            salary = salary,
            alreadySpentOnSalaryDay = alreadySpent,
            totalBudget = totalBudget,
            totalSpent = alreadySpent,
            dailyBudget = dailyBudget,
            createdAt = System.currentTimeMillis() / 1000,
            updatedAt = System.currentTimeMillis() / 1000
        )
        budgetDao.insertBudget(budgetEntity)

        val budgetDocPath = "users/$userId/budgets/$month"
        val budgetDoc = mapOf(
            "month" to month,
            "salary" to salary,
            "alreadySpentOnSalaryDay" to alreadySpent,
            "totalBudget" to totalBudget,
            "totalSpent" to alreadySpent,
            "dailyBudget" to dailyBudget,
            "createdAt" to com.google.firebase.Timestamp.now(),
            "updatedAt" to com.google.firebase.Timestamp.now(),
            "categories" to allocations.mapValues {
                mapOf(
                    "budget" to it.value.budget,
                    "spent" to 0.0,
                    "maxOrders" to (it.value.maxOrders ?: 0),
                    "ordersUsed" to 0
                )
            }
        )
        firebaseFirestore.document(budgetDocPath).set(budgetDoc).await()

        allocations.forEach { (categoryName, allocation) ->
            val categoryId = UUID.randomUUID().toString()
            val categoryEntity = BudgetCategoryEntity(
                id = categoryId,
                budgetId = budgetId,
                categoryName = categoryName,
                budget = allocation.budget,
                spent = 0.0,
                maxOrders = allocation.maxOrders,
                ordersUsed = allocation.ordersUsed
            )
            budgetDao.insertCategory(categoryEntity)
        }
    }

    private fun daysLeftInMonth(): Int {
        val today = LocalDate.now()
        val lastDayOfMonth = today.withDayOfMonth(today.lengthOfMonth())
        return (lastDayOfMonth.dayOfMonth - today.dayOfMonth + 1).coerceAtLeast(1)
    }
}
