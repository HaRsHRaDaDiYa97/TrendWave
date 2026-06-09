package com.example.trendwave.user.onboarding

data class OnboardingItem(
    val title: String,
    val description: String,
    val imageRes: Int,
    val backgroundColor: String,
    val titleColor: String,
    val descColor: String,
    val isDark: Boolean = false
)