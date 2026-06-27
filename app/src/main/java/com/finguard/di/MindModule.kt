package com.finguard.di

import com.finguard.data.mind.FirestoreMindRepository
import com.finguard.data.mind.MindRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class MindModule {

    @Binds
    @Singleton
    abstract fun bindMindRepository(impl: FirestoreMindRepository): MindRepository
}
