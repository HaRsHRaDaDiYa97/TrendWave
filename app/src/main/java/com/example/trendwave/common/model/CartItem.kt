package com.example.trendwave.common.model

import com.google.firebase.firestore.Exclude

data class CartItem(
    val productId: String = "",
    val variantId: String? = null,
    val productName: String = "",
    val quantity: Int = 0,
    val price: Double = 0.0,
    val imageUrl: String = "",
    @get:Exclude @set:Exclude var product: Product? = null
)
