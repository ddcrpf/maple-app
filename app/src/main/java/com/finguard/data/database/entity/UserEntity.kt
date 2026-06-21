package com.finguard.data.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.google.firebase.Timestamp

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey
    val uid: String,
    val displayName: String,
    val email: String,
    val createdAt: Long,
    val salary: Double,
    val salaryDay: Int,
    val city: String,
    val currency: String,
    val onboardingComplete: Boolean
)
