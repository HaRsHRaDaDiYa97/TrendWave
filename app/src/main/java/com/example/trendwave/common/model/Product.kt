package com.example.trendwave.common.model

data class Product(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val brand: String = "",
    val categoryId: String = "",
    val categoryName: String = "",
    val price: Double = 0.0,
    val offerPrice: Double = 0.0,
    val currency: String = "INR",
    val sku: String = "",
    val images: List<String> = emptyList(),
    val thumbnail: String = "",
    val stock: Int = 0,
    val minStock: Int = 0,
    val rating: Float = 0f,
    val reviewCount: Int = 0,
    val isFeatured: Boolean = false,
    val isActive: Boolean = true,
    val tags: List<String> = emptyList(),
    val variants: List<ProductVariant> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class ProductVariant(
    val variantId: String = "",
    val size: String = "",
    val color: String = "",
    val price: Double = 0.0,
    val stock: Int = 0,
    val sku: String = ""
)