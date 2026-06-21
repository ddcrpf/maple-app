package com.finguard.domain.model

import com.google.firebase.Timestamp

data class Spend(
    val id: String = "",
    val amount: Double = 0.0,
    val category: String = "",
    val description: String = "",
    val date: Timestamp = Timestamp.now(),
    val source: SpendSource = SpendSource.MANUAL,
    val orderId: String? = null,
    val guardVerdictId: String? = null
)

enum class SpendSource {
    MANUAL, VOICE, SWIGGY_ORDER
}
