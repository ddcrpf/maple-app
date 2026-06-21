package com.finguard.data.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.finguard.data.database.entity.GuardVerdictEntity
import com.finguard.data.database.entity.VoiceAnalyticsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GuardVerdictDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVerdict(verdict: GuardVerdictEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVoiceAnalytics(analytics: VoiceAnalyticsEntity)

    @Update
    suspend fun updateVerdict(verdict: GuardVerdictEntity)

    @Delete
    suspend fun deleteVerdict(verdict: GuardVerdictEntity)

    @Query("SELECT * FROM guard_verdicts WHERE userId = :userId AND id = :verdictId")
    suspend fun getVerdictById(userId: String, verdictId: String): GuardVerdictEntity?

    @Query("SELECT * FROM guard_verdicts WHERE userId = :userId ORDER BY timestamp DESC")
    fun getVerdictsByUserFlow(userId: String): Flow<List<GuardVerdictEntity>>

    @Query("SELECT * FROM voice_analytics WHERE verdictId = :verdictId")
    suspend fun getVoiceAnalytics(verdictId: String): VoiceAnalyticsEntity?

    @Query("SELECT * FROM voice_analytics WHERE verdictId = :verdictId")
    fun getVoiceAnalyticsFlow(verdictId: String): Flow<VoiceAnalyticsEntity?>

    @Query("DELETE FROM guard_verdicts WHERE userId = :userId AND id = :verdictId")
    suspend fun deleteVerdictById(userId: String, verdictId: String)
}
