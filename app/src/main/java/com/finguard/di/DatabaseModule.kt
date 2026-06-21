package com.finguard.di

import android.content.Context
import androidx.room.Room
import com.finguard.data.database.FinGuardDatabase
import com.finguard.data.database.dao.BudgetDao
import com.finguard.data.database.dao.GuardVerdictDao
import com.finguard.data.database.dao.OrderDao
import com.finguard.data.database.dao.SpendDao
import com.finguard.data.database.dao.UserDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Singleton
    @Provides
    fun provideFinGuardDatabase(
        @ApplicationContext context: Context
    ): FinGuardDatabase =
        Room.databaseBuilder(context, FinGuardDatabase::class.java, "finguard_db")
            .fallbackToDestructiveMigration()
            .build()

    @Singleton
    @Provides
    fun provideUserDao(database: FinGuardDatabase): UserDao = database.userDao()

    @Singleton
    @Provides
    fun provideBudgetDao(database: FinGuardDatabase): BudgetDao = database.budgetDao()

    @Singleton
    @Provides
    fun provideSpendDao(database: FinGuardDatabase): SpendDao = database.spendDao()

    @Singleton
    @Provides
    fun provideGuardVerdictDao(database: FinGuardDatabase): GuardVerdictDao =
        database.guardVerdictDao()

    @Singleton
    @Provides
    fun provideOrderDao(database: FinGuardDatabase): OrderDao = database.orderDao()
}
