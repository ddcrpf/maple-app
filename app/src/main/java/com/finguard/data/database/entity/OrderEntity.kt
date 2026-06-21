package com.finguard.data.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

@Entity(
    tableName = "orders",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["uid"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class OrderEntity(
    @PrimaryKey
    val id: String,
    val userId: String,
    val platform: String,
    val swiggyOrderId: String,
    val total: Double,
    val status: String,
    val placedAt: Long,
    val guardVerdictId: String,
    val deliveryAddress: String
)

@Entity(
    tableName = "order_items",
    foreignKeys = [
        ForeignKey(
            entity = OrderEntity::class,
            parentColumns = ["id"],
            childColumns = ["orderId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class OrderItemEntity(
    @PrimaryKey
    val id: String,
    val orderId: String,
    val name: String,
    val quantity: Int,
    val price: Double
)
