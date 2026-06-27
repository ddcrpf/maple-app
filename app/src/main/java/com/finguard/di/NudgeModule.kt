package com.finguard.di

import com.finguard.data.nudge.FirestoreNudgeRepository
import com.finguard.data.nudge.NudgeRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class NudgeModule {

    @Binds
    @Singleton
    abstract fun bindNudgeRepository(impl: FirestoreNudgeRepository): NudgeRepository
}
