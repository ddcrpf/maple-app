package com.finguard.data.sms

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import com.finguard.R
import com.finguard.data.database.dao.SpendDao
import com.finguard.data.database.entity.SpendEntity
import com.finguard.data.ladder.ActionLadder
import com.finguard.data.ladder.ActionRung
import com.finguard.data.ladder.LadderAction
import com.finguard.data.nudge.NudgeEngine
import com.finguard.data.nudge.NudgeRepository
import com.finguard.ui.MainActivity
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SmsTransactionRepository @Inject constructor(
    private val spendDao: SpendDao,
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val nudgeRepository: NudgeRepository,
    @ApplicationContext private val context: Context
) {
    // Returns true if new, false if duplicate or error
    suspend fun save(parsed: ParsedTransaction, docId: String): Boolean {
        return try {
            val uid = auth.currentUser?.uid ?: return false

            val alreadyExists = spendDao.getSpendById(uid, docId) != null
            if (alreadyExists) return false

            val entity = SpendEntity(
                id = docId,
                userId = uid,
                amount = parsed.amount,
                category = parsed.category,
                description = "${parsed.merchant} via ${parsed.bank}",
                date = parsed.timestamp,
                source = "sms",
                orderId = null,
                guardVerdictId = null
            )

            try {
                spendDao.insert(entity)
            } catch (e: Exception) {
                Log.w("SmsRepo", "Room insert skipped: ${e.message}")
            }

            val month = Instant.ofEpochMilli(parsed.timestamp)
                .atZone(ZoneId.systemDefault())
                .let { YearMonth.of(it.year, it.month).toString() }

            val txnData = mapOf(
                "id" to docId,
                "amount" to parsed.amount,
                "merchant" to parsed.merchant,
                "category" to parsed.category,
                "bank" to parsed.bank,
                "type" to parsed.type,
                "source" to "sms",
                "timestamp" to Timestamp(
                    parsed.timestamp / 1000,
                    ((parsed.timestamp % 1000) * 1_000_000).toInt()
                )
            )

            firestore.collection("users").document(uid)
                .collection("transactions").document(docId)
                .set(txnData)

            firestore.collection("users").document(uid)
                .collection("budgets").document(month)
                .set(mapOf("totalSpent" to FieldValue.increment(parsed.amount)), SetOptions.merge())

            if (parsed.type == "debit") {
                firestore.collection("users").document(uid)
                    .collection("budgets").document(month)
                    .update(mapOf("categories.${parsed.category}.spent" to FieldValue.increment(parsed.amount)))

                evaluateNudge(uid, month, parsed.category, parsed.amount)
            }

            true
        } catch (e: Exception) {
            Log.e("SmsRepo", "Failed to save transaction $docId: ${e.message}")
            false
        }
    }

    private suspend fun evaluateNudge(uid: String, month: String, category: String, newAmount: Double) {
        try {
            val budgetDoc = firestore.collection("users").document(uid)
                .collection("budgets").document(month)
                .get().await()

            @Suppress("UNCHECKED_CAST")
            val categories = budgetDoc.get("categories") as? Map<String, Any>
            @Suppress("UNCHECKED_CAST")
            val catData = categories?.get(category) as? Map<String, Any>
            val categoryBudget = (catData?.get("budget") as? Number)?.toDouble() ?: return
            val categorySpend = (catData?.get("spent") as? Number)?.toDouble() ?: 0.0
            val dayOfMonth = LocalDate.now().dayOfMonth

            val engine = NudgeEngine(nudgeRepository, uid)
            val decision = engine.evaluate(category, categorySpend + newAmount, categoryBudget, dayOfMonth)

            if (decision.nudgeFired && ActionLadder.rungFor(LadderAction.SEND_NUDGE) == ActionRung.SUGGEST) {
                postBudgetNudgeNotification(category, categorySpend + newAmount, categoryBudget)
            }
        } catch (e: Exception) {
            Log.w("SmsRepo", "Nudge evaluation skipped: ${e.message}")
        }
    }

    private fun postBudgetNudgeNotification(category: String, spend: Double, budget: Double) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(CHANNEL_NUDGE, "Budget Alerts", NotificationManager.IMPORTANCE_DEFAULT)
        manager.createNotificationChannel(channel)

        val pct = ((spend / budget) * 100).toInt()
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pi = PendingIntent.getActivity(context, NOTIFICATION_NUDGE_ID, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val notification = NotificationCompat.Builder(context, CHANNEL_NUDGE)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("$pct% of $category budget used")
            .setContentText("You're at $pct% of your $category budget for the month.")
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        manager.notify(NOTIFICATION_NUDGE_ID, notification)
    }

    companion object {
        const val CHANNEL_NUDGE = "maple_budget_nudge"
        const val NOTIFICATION_NUDGE_ID = 3001
    }
}
