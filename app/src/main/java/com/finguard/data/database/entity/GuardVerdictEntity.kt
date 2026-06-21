package com.finguard.data.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

@Entity(
    tableName = "guard_verdicts",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["uid"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class GuardVerdictEntity(
    @PrimaryKey
    val id: String,
    val userId: String,
    val timestamp: Long,
    val userInput: String,
    val userReason: String,
    val inputMode: String,
    val verdict: String,
    val deferDays: Int?,
    val claudeReasoning: String,
    val alternativeSuggestion: String,
    val orderPlaced: Boolean,
    val orderId: String?,
    val orderTotal: Double?,
    val canOrderViaInstamart: Boolean
)

@Entity(
    tableName = "voice_analytics",
    foreignKeys = [
        ForeignKey(
            entity = GuardVerdictEntity::class,
            parentColumns = ["id"],
            childColumns = ["verdictId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class VoiceAnalyticsEntity(
    @PrimaryKey
    val id: String,
    val verdictId: String,
    val speakingRateWPM: Int,
    val pitchVariance: Double,
    val energyLevel: Double,
    val pauseRatio: Double,
    val durationSeconds: Double,
    val detectedEmotion: String,
    val emotionConfidence: Double
)
