package com.finguard.data.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.finguard.data.database.entity.BudgetCategoryEntity
import com.finguard.data.database.entity.BudgetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBudget(budget: BudgetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: BudgetCategoryEntity)

    @Update
    suspend fun updateBudget(budget: BudgetEntity)

    @Update
    suspend fun updateCategory(category: BudgetCategoryEntity)

    @Delete
    suspend fun deleteBudget(budget: BudgetEntity)

    @Query("SELECT * FROM budgets WHERE userId = :userId AND month = :month")
    suspend fun getBudgetByMonth(userId: String, month: String): BudgetEntity?

    @Query("SELECT * FROM budgets WHERE userId = :userId AND month = :month")
    fun getBudgetByMonthFlow(userId: String, month: String): Flow<BudgetEntity?>

    @Query("SELECT * FROM budget_categories WHERE budgetId = :budgetId")
    suspend fun getCategoriesByBudgetId(budgetId: String): List<BudgetCategoryEntity>

    @Query("SELECT * FROM budget_categories WHERE budgetId = :budgetId")
    fun getCategoriesByBudgetIdFlow(budgetId: String): Flow<List<BudgetCategoryEntity>>

    @Query("DELETE FROM budgets WHERE userId = :userId AND month = :month")
    suspend fun deleteBudgetByMonth(userId: String, month: String)

    @Query("SELECT * FROM budgets WHERE userId = :userId ORDER BY month DESC LIMIT 1")
    suspend fun getLatestBudget(userId: String): BudgetEntity?

    @Query("SELECT * FROM budgets WHERE userId = :userId ORDER BY month DESC LIMIT 1")
    fun getLatestBudgetFlow(userId: String): Flow<BudgetEntity?>
}
