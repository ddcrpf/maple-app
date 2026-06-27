package com.finguard.data.nudge

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

interface NudgeRepository {
    suspend fun writeNudge(uid: String, nudge: Nudge): String
    suspend fun readNudge(uid: String, nudgeId: String): Nudge?
    suspend fun updateOutcome(uid: String, nudgeId: String, outcome: NudgeOutcome)
}

@Singleton
class FirestoreNudgeRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) : NudgeRepository {

    override suspend fun writeNudge(uid: String, nudge: Nudge): String {
        val id = nudge.id.ifBlank { UUID.randomUUID().toString() }
        val doc = nudge.copy(id = id)
        firestore.collection("users").document(uid)
            .collection("nudges").document(id)
            .set(doc.toMap())
            .await()
        return id
    }

    override suspend fun readNudge(uid: String, nudgeId: String): Nudge? {
        val snap = firestore.collection("users").document(uid)
            .collection("nudges").document(nudgeId)
            .get().await()
        return if (snap.exists()) snap.toNudge() else null
    }

    override suspend fun updateOutcome(uid: String, nudgeId: String, outcome: NudgeOutcome) {
        firestore.collection("users").document(uid)
            .collection("nudges").document(nudgeId)
            .update("outcome", outcome.name)
            .await()
    }
}

private fun Nudge.toMap(): Map<String, Any?> = mapOf(
    "id" to id,
    "type" to type.name,
    "payload" to payload,
    "sentAt" to sentAt,
    "outcome" to outcome.name
)

private fun com.google.firebase.firestore.DocumentSnapshot.toNudge(): Nudge = Nudge(
    id = getString("id") ?: id,
    type = NudgeType.valueOf(getString("type") ?: NudgeType.BUDGET_THRESHOLD.name),
    payload = getString("payload") ?: "",
    sentAt = getTimestamp("sentAt") ?: com.google.firebase.Timestamp.now(),
    outcome = NudgeOutcome.valueOf(getString("outcome") ?: NudgeOutcome.UNKNOWN.name)
)
