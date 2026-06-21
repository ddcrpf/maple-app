package com.finguard.domain.model

import com.google.firebase.Timestamp

data class OrderItem(
    val name: String = "",
    val quantity: Int = 0,
    val price: Double = 0.0
)

enum class Platform {
    INSTAMART, FOOD, DINEOUT
}

data class Order(
    val id: String = "",
    val platform: Platform = Platform.INSTAMART,
    val swiggyOrderId: String = "",
    val items: List<OrderItem> = emptyList(),
    val total: Double = 0.0,
    val status: String = "",
    val placedAt: Timestamp = Timestamp.now(),
    val guardVerdictId: String = "",
    val deliveryAddress: String = ""
)
