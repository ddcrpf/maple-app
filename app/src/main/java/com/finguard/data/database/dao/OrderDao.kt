package com.finguard.data.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.finguard.data.database.entity.OrderEntity
import com.finguard.data.database.entity.OrderItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface OrderDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrder(order: OrderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrderItem(item: OrderItemEntity)

    @Update
    suspend fun updateOrder(order: OrderEntity)

    @Delete
    suspend fun deleteOrder(order: OrderEntity)

    @Query("SELECT * FROM orders WHERE userId = :userId AND id = :orderId")
    suspend fun getOrderById(userId: String, orderId: String): OrderEntity?

    @Query("SELECT * FROM orders WHERE userId = :userId ORDER BY placedAt DESC")
    fun getOrdersByUserFlow(userId: String): Flow<List<OrderEntity>>

    @Query("SELECT * FROM order_items WHERE orderId = :orderId")
    suspend fun getOrderItemsByOrderId(orderId: String): List<OrderItemEntity>

    @Query("DELETE FROM orders WHERE userId = :userId AND id = :orderId")
    suspend fun deleteOrderById(userId: String, orderId: String)

    @Query("SELECT COUNT(*) FROM orders WHERE userId = :userId AND platform = 'INSTAMART'")
    suspend fun getInstamartOrderCount(userId: String): Int
}
