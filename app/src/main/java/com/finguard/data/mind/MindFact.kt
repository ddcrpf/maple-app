package com.finguard.data.mind

import com.google.firebase.Timestamp

enum class MindFactType {
    PATTERN, TRIGGER, GOAL, PREFERENCE, BELIEF
}

enum class MindFactSource {
    REFLECTION, USER
}

data class MindFact(
    val id: String = "",
    val type: MindFactType = MindFactType.BELIEF,
    val statement: String = "",
    val confidence: Double = 0.5,
    val evidenceRefs: List<String> = emptyList(),
    val relatedFactIds: List<String> = emptyList(),
    val source: MindFactSource = MindFactSource.REFLECTION,
    val editableByUser: Boolean = true,
    val updatedAt: Timestamp = Timestamp.now()
)
