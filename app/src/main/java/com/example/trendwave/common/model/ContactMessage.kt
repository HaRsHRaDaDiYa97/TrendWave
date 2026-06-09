package com.example.trendwave.common.model

data class ContactMessage(
    val id: String = "",
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val subject: String = "",
    val message: String = "",
    val status: String = "Pending", // Pending, Replied
    val reply: String = "",
    val timestamp: Long = System.currentTimeMillis()
)
