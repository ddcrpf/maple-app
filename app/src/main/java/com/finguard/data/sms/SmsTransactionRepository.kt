package com.finguard.data.sms

import android.util.Log
import com.finguard.data.database.dao.SpendDao
import com.finguard.data.database.entity.SpendEntity
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SmsTransactionRepository @Inject constructor(
    private val spendDao: SpendDao,
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) {
    // Returns true if new, false if duplicate or error
    suspend fun save(parsed: ParsedTransaction, docId: String): Boolean {
        return try {
            val uid = auth.currentUser?.uid ?: return false

            // Use Room as the dedup check (fast, local, no network)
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

            // Room insert may fail if UserEntity doesn't exist — catch and skip Room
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

            // Fire-and-forget — no await so sync doesn't hang on network
            firestore.collection("users").document(uid)
                .collection("transactions").document(docId)
                .set(txnData)

            firestore.collection("users").document(uid)
                .collection("budgets").document(month)
                .set(mapOf("totalSpent" to FieldValue.increment(parsed.amount)), SetOptions.merge())

            true
        } catch (e: Exception) {
            Log.e("SmsRepo", "Failed to save transaction $docId: ${e.message}")
            false
        }
    }
}
