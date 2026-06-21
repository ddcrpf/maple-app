package com.finguard

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class FinGuardApp : Application() {
    override fun onCreate() {
        super.onCreate()
    }
}
