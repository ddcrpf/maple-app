package com.finguard.di

import android.content.Context
import com.finguard.data.usage.AndroidUsageStatsSource
import com.finguard.data.usage.UsageWatcher
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object UsageModule {

    @Provides
    @Singleton
    fun provideUsageWatcher(): UsageWatcher = UsageWatcher()

    @Provides
    @Singleton
    fun provideAndroidUsageStatsSource(@ApplicationContext ctx: Context): AndroidUsageStatsSource =
        AndroidUsageStatsSource(ctx)
}
