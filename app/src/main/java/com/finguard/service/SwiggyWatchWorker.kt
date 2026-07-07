package com.finguard.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.finguard.data.usage.AndroidUsageStatsSource
import com.finguard.data.usage.UsageWatcher
import com.finguard.ui.MainActivity

class SwiggyWatchWorker(
    private val context: Context,
    workerParams: WorkerParameters
) : Worker(context, workerParams) {

    override fun doWork(): Result {
        val watcher = UsageWatcher()
        val source = AndroidUsageStatsSource(context)
        val detectedPackage = watcher.check(source) ?: return Result.success()

        context.getSharedPreferences("maple_usage", Context.MODE_PRIVATE)
            .edit()
            .putString("last_detected_package", detectedPackage)
            .putLong("last_detected_at", System.currentTimeMillis())
            .apply()

        sendInterceptNotification(detectedPackage)
        return Result.success()
    }

    private fun sendInterceptNotification(packageName: String) {
        val appName = when (packageName) {
            "in.swiggy.android" -> "Swiggy"
            "app.zomato" -> "Zomato"
            "com.grofers.customerapp" -> "Blinkit"
            else -> "a delivery app"
        }

        val channelId = "maple_intercept"
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(channelId, "Maple Guard", NotificationManager.IMPORTANCE_HIGH)
            )
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("trigger_guard", true)
            putExtra("trigger_source", packageName)
        }
        val pi = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Opening $appName?")
            .setContentText("Tap to check in with Maple first.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        nm.notify(1001, notification)
    }
}
