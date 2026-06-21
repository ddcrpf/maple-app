package com.finguard.data.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.finguard.data.database.converter.TimestampConverter
import com.finguard.data.database.dao.*
import com.finguard.data.database.entity.*

@Database(
    entities = [
        UserEntity::class,
        BudgetEntity::class,
        BudgetCategoryEntity::class,
        SpendEntity::class,
        GuardVerdictEntity::class,
        VoiceAnalyticsEntity::class,
        OrderEntity::class,
        OrderItemEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(TimestampConverter::class)
abstract class FinGuardDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun budgetDao(): BudgetDao
    abstract fun spendDao(): SpendDao
    abstract fun guardVerdictDao(): GuardVerdictDao
    abstract fun orderDao(): OrderDao
}
