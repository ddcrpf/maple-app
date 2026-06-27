package com.finguard.data.mind

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

interface MindRepository {
    suspend fun readAll(uid: String): List<MindFact>
    suspend fun readSlice(uid: String, type: MindFactType): List<MindFact>
    suspend fun applyCorrection(uid: String, factId: String, newStatement: String)
    suspend fun writeFact(uid: String, fact: MindFact): String
    suspend fun deleteFact(uid: String, factId: String)
}

@Singleton
class FirestoreMindRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) : MindRepository {

    override suspend fun readAll(uid: String): List<MindFact> {
        val snap = firestore.collection("users").document(uid)
            .collection("mind")
            .orderBy("confidence", Query.Direction.DESCENDING)
            .get().await()
        return snap.documents.mapNotNull { it.toMindFact() }
    }

    override suspend fun readSlice(uid: String, type: MindFactType): List<MindFact> {
        val snap = firestore.collection("users").document(uid)
            .collection("mind")
            .whereEqualTo("type", type.name)
            .orderBy("confidence", Query.Direction.DESCENDING)
            .get().await()
        return snap.documents.mapNotNull { it.toMindFact() }
    }

    override suspend fun applyCorrection(uid: String, factId: String, newStatement: String) {
        firestore.collection("users").document(uid)
            .collection("mind").document(factId)
            .update(
                mapOf(
                    "statement" to newStatement,
                    "source" to MindFactSource.USER.name,
                    "confidence" to 0.95,
                    "editableByUser" to true,
                    "updatedAt" to com.google.firebase.Timestamp.now()
                )
            ).await()
    }

    override suspend fun writeFact(uid: String, fact: MindFact): String {
        val id = fact.id.ifBlank { java.util.UUID.randomUUID().toString() }
        val doc = fact.copy(id = id)
        firestore.collection("users").document(uid)
            .collection("mind").document(id)
            .set(doc.toMap())
            .await()
        return id
    }

    override suspend fun deleteFact(uid: String, factId: String) {
        firestore.collection("users").document(uid)
            .collection("mind").document(factId)
            .delete().await()
    }
}

private fun MindFact.toMap(): Map<String, Any?> = mapOf(
    "id" to id,
    "type" to type.name,
    "statement" to statement,
    "confidence" to confidence,
    "evidenceRefs" to evidenceRefs,
    "relatedFactIds" to relatedFactIds,
    "source" to source.name,
    "editableByUser" to editableByUser,
    "updatedAt" to updatedAt
)

private fun com.google.firebase.firestore.DocumentSnapshot.toMindFact(): MindFact? {
    return try {
        MindFact(
            id = getString("id") ?: id,
            type = MindFactType.valueOf(getString("type") ?: return null),
            statement = getString("statement") ?: return null,
            confidence = getDouble("confidence") ?: 0.5,
            evidenceRefs = (get("evidenceRefs") as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
            relatedFactIds = (get("relatedFactIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
            source = MindFactSource.valueOf(getString("source") ?: MindFactSource.REFLECTION.name),
            editableByUser = getBoolean("editableByUser") ?: true,
            updatedAt = getTimestamp("updatedAt") ?: com.google.firebase.Timestamp.now()
        )
    } catch (e: IllegalArgumentException) {
        null
    }
}
