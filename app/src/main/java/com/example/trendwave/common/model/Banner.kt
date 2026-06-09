package com.example.trendwave.common.model

data class Banner(
    val id: String = "",
    val image: String = "",
    val title: String = "",
    val subtitle: String = "",
    val link: String = "", // Optional: category name or product ID to navigate to
    val active: Boolean = true
)
