package com.finguard.data.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey
    val id: String,
    val userId: String,
    val month: String,
    val salary: Double,
    val alreadySpentOnSalaryDay: Double,
    val totalBudget: Double,
    val totalSpent: Double,
    val dailyBudget: Double,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "budget_categories")
data class BudgetCategoryEntity(
    @PrimaryKey
    val id: String,
    val budgetId: String,
    val categoryName: String,
    val budget: Double,
    val spent: Double,
    val maxOrders: Int?,
    val ordersUsed: Int?
)
