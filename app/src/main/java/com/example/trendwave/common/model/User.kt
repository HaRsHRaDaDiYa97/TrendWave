package com.example.trendwave.common.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class User(
    val uid: String = "",
    var name: String = "",
    var email: String = "",
    var phone: String = "",
    var city: String = "",
    var state: String = "",
    var photoUrl: String = "", // Will store as Base64 string
    val isAdmin: Boolean = false
) : Parcelable