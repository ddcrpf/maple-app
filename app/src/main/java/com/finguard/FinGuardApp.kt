package com.finguard

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import com.finguard.data.ladder.ActionLadder
import com.finguard.data.ladder.ActionRung
import com.finguard.data.ladder.LadderAction
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.finguard.data.usage.AndroidUsageStatsSource
import com.finguard.data.usage.UsageWatcher
import com.finguard.service.SwiggyWatchWorker
import com.finguard.ui.MainActivity
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltAndroidApp
class FinGuardApp : Application() {

    @Inject lateinit var usageWatcher: UsageWatcher
    @Inject lateinit var usageStatsSource: AndroidUsageStatsSource

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        startUsagePolling()
        scheduleUsageWatcher()
    }

    private fun scheduleUsageWatcher() {
        val request = PeriodicWorkRequestBuilder<SwiggyWatchWorker>(15, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "swiggy_watch",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    private fun startUsagePolling() {
        appScope.launch {
            while (true) {
                delay(USAGE_POLL_INTERVAL_MS)
                checkUsageAndNotify()
            }
        }
    }

    internal fun checkUsageAndNotify() {
        val pkg = usageWatcher.check(usageStatsSource) ?: return
        if (ActionLadder.rungFor(LadderAction.TRIGGER_GUARD_PROMPT) != ActionRung.SUGGEST) return
        postUsageSuggestNotification(pkg)
        Log.d("UsageWatcher", "Target app detected: $pkg, suggest prompt queued")
    }

    private fun postUsageSuggestNotification(pkg: String) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(CHANNEL_USAGE, "Spending Moments", NotificationManager.IMPORTANCE_DEFAULT)
        manager.createNotificationChannel(channel)

        val appName = PACKAGE_LABELS[pkg] ?: pkg
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pi = PendingIntent.getActivity(this, NOTIFICATION_USAGE_ID, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val notification = NotificationCompat.Builder(this, CHANNEL_USAGE)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Opening $appName?")
            .setContentText("Check your budget before you order — tap to ask Maple.")
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        manager.notify(NOTIFICATION_USAGE_ID, notification)
    }

    companion object {
        private const val USAGE_POLL_INTERVAL_MS = 15 * 60 * 1000L
        const val CHANNEL_USAGE = "maple_usage_suggest"
        const val NOTIFICATION_USAGE_ID = 3002

        private val PACKAGE_LABELS = mapOf(
            "in.swiggy.android" to "Swiggy",
            "app.zomato" to "Zomato",
            "com.amazon.mShop.android.shopping" to "Amazon",
            "com.grofers.customerapp" to "Blinkit"
        )
    }
}
