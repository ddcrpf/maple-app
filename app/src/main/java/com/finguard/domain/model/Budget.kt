package com.finguard.domain.model

import com.google.firebase.Timestamp

data class BudgetCategory(
    val budget: Double = 0.0,
    val spent: Double = 0.0,
    val maxOrders: Int? = null,
    val ordersUsed: Int? = null
)

data class Budget(
    val month: String = "",
    val salary: Double = 65000.0,
    val alreadySpentOnSalaryDay: Double = 0.0,
    val categories: Map<String, BudgetCategory> = emptyMap(),
    val totalBudget: Double = 65000.0,
    val totalSpent: Double = 0.0,
    val dailyBudget: Double = 417.0,
    val createdAt: Timestamp = Timestamp.now(),
    val updatedAt: Timestamp = Timestamp.now()
)

object DefaultBudgetAllocations {
    fun getDefault(salary: Double = 65000.0): Map<String, BudgetCategory> = mapOf(
        "rent" to BudgetCategory(budget = (salary * 0.3076)),
        "electricity" to BudgetCategory(budget = (salary * 0.0385)),
        "phone" to BudgetCategory(budget = (salary * 0.0154)),
        "subscriptions" to BudgetCategory(budget = (salary * 0.0077)),
        "groceries" to BudgetCategory(budget = (salary * 0.0923)),
        "foodDelivery" to BudgetCategory(budget = (salary * 0.0308), maxOrders = 4),
        "health" to BudgetCategory(budget = (salary * 0.0923)),
        "transport" to BudgetCategory(budget = (salary * 0.0538)),
        "personal" to BudgetCategory(budget = (salary * 0.0462)),
        "emergency" to BudgetCategory(budget = (salary * 0.0308)),
        "savings" to BudgetCategory(budget = (salary * 0.1538))
    )
}
