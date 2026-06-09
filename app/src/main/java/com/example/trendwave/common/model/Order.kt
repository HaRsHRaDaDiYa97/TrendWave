package com.example.trendwave.common.model

data class Order(
    val orderId: String = "",
    val userId: String = "",
    val items: List<CartItem> = emptyList(),
    val address: Address? = null,
    val subtotal: Double = 0.0,
    val shippingCharge: Double = 0.0,
    val totalAmount: Double = 0.0,
    val paymentMethod: String = "", // "COD" or "Online"
    val paymentStatus: String = "Pending", // "Pending", "Paid", "Failed"
    val status: String = "Pending", // "Pending", "Confirmed", "Shipped", "Delivered", "Cancelled"
    val transactionId: String = "",
    val timestamp: Long = System.currentTimeMillis()
)