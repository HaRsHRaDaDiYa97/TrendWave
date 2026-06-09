package com.example.trendwave.common.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class Address(
    val id: String = "",
    val label: String = "", // Home, Office, etc.
    val fullName: String = "",
    val phoneNumber: String = "",
    val streetAddress: String = "",
    val apartment: String = "",
    val city: String = "",
    val state: String = "",
    val zipCode: String = "",
    val isDefault: Boolean = false
) : Parcelable