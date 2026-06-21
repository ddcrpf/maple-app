package com.finguard.data.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.finguard.data.database.entity.SpendEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SpendDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(spend: SpendEntity)

    @Update
    suspend fun update(spend: SpendEntity)

    @Delete
    suspend fun delete(spend: SpendEntity)

    @Query("SELECT * FROM spends WHERE userId = :userId AND id = :spendId")
    suspend fun getSpendById(userId: String, spendId: String): SpendEntity?

    @Query("SELECT * FROM spends WHERE userId = :userId ORDER BY date DESC")
    fun getSpendsByUserFlow(userId: String): Flow<List<SpendEntity>>

    @Query("SELECT * FROM spends WHERE userId = :userId ORDER BY date DESC LIMIT :limit")
    fun getRecentSpends(userId: String, limit: Int = 10): Flow<List<SpendEntity>>

    @Query("SELECT * FROM spends WHERE userId = :userId AND category = :category ORDER BY date DESC")
    fun getSpendsByCategory(userId: String, category: String): Flow<List<SpendEntity>>

    @Query("DELETE FROM spends WHERE userId = :userId AND id = :spendId")
    suspend fun deleteSpendById(userId: String, spendId: String)

    @Query("SELECT SUM(amount) FROM spends WHERE userId = :userId AND category = :category AND date >= :startDate AND date <= :endDate")
    suspend fun getTotalSpentInCategory(
        userId: String,
        category: String,
        startDate: Long,
        endDate: Long
    ): Double?
}
