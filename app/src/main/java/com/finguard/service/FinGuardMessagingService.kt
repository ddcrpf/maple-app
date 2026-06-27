package com.finguard.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.finguard.R
import com.finguard.ui.MainActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class FinGuardMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        FirebaseFirestore.getInstance()
            .collection("users").document(uid)
            .update("fcmToken", token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val spec = NotificationPayloadBuilder.buildSpec(message.data)
        if (spec != null) {
            showTypedNotification(spec)
            return
        }
        val title = message.notification?.title ?: return
        val body = message.notification?.body ?: return
        showNotification(CHANNEL_BRIEFING, "Maple", title, body, NOTIFICATION_BRIEFING)
    }

    private fun showTypedNotification(spec: NotificationPayloadBuilder.Spec) {
        showNotification(spec.channelId, spec.channelName, spec.title, spec.body, spec.notificationId)
    }

    private fun showNotification(
        channelId: String,
        channelName: String,
        title: String,
        body: String,
        notificationId: Int
    ) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val channel = NotificationChannel(channelId, channelName, NotificationManager.IMPORTANCE_HIGH)
        manager.createNotificationChannel(channel)

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, notificationId, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        manager.notify(notificationId, notification)
    }

    companion object {
        const val CHANNEL_BRIEFING = "maple_briefing"
        private const val NOTIFICATION_BRIEFING = 1001
    }
}

object NotificationPayloadBuilder {

    data class Spec(
        val channelId: String,
        val channelName: String,
        val title: String,
        val body: String,
        val notificationId: Int
    )

    fun buildSpec(data: Map<String, String>): Spec? = when (data["type"]) {
        "SALARY_DAY" -> Spec(
            channelId = "maple_salary_day",
            channelName = "Salary Day",
            title = data["title"] ?: "Salary day — fresh start",
            body = data["body"] ?: "Budget reset. Let's make it count.",
            notificationId = 2001
        )
        "WEEKLY_PULSE" -> Spec(
            channelId = "maple_weekly_pulse",
            channelName = "Weekly Pulse",
            title = data["title"] ?: "Weekly check-in",
            body = data["body"] ?: "How's the week looking?",
            notificationId = 2002
        )
        "BUDGET_WARNING" -> Spec(
            channelId = "maple_budget_warning",
            channelName = "Budget Alert",
            title = data["title"] ?: "Heads up",
            body = data["body"] ?: "You're close to your limit for this category.",
            notificationId = 2003
        )
        else -> null
    }
}
