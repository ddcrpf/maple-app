package com.finguard.data.mind

class FakeMindRepository : MindRepository {
    private val store = mutableMapOf<String, MutableMap<String, MindFact>>()

    override suspend fun readAll(uid: String): List<MindFact> =
        (store[uid]?.values ?: emptyList<MindFact>()).sortedByDescending { it.confidence }

    override suspend fun readSlice(uid: String, type: MindFactType): List<MindFact> =
        (store[uid]?.values ?: emptyList<MindFact>())
            .filter { it.type == type }
            .sortedByDescending { it.confidence }

    override suspend fun applyCorrection(uid: String, factId: String, newStatement: String) {
        val current = store[uid]?.get(factId) ?: return
        store[uid]!![factId] = current.copy(
            statement = newStatement,
            source = MindFactSource.USER,
            confidence = 0.95,
            editableByUser = true
        )
    }

    override suspend fun writeFact(uid: String, fact: MindFact): String {
        val id = fact.id.ifBlank { java.util.UUID.randomUUID().toString() }
        store.getOrPut(uid) { mutableMapOf() }[id] = fact.copy(id = id)
        return id
    }

    override suspend fun deleteFact(uid: String, factId: String) {
        store[uid]?.remove(factId)
    }
}
