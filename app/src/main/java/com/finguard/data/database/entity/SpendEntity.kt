package com.finguard.data.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

@Entity(
    tableName = "spends",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["uid"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class SpendEntity(
    @PrimaryKey
    val id: String,
    val userId: String,
    val amount: Double,
    val category: String,
    val description: String,
    val date: Long,
    val source: String,
    val orderId: String?,
    val guardVerdictId: String?
)
