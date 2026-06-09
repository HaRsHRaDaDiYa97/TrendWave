package com.example.trendwave

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.example.trendwave.admin.AdminDashboardActivity
import com.example.trendwave.user.auth.OnboardingActivity
import com.example.trendwave.user.home.HomeActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private val db = FirebaseFirestore.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        
        auth = FirebaseAuth.getInstance()
        
        val currentUser = auth.currentUser
        if (currentUser != null) {
            // Fetch user role from Firestore to determine where to go
            db.collection("users").document(currentUser.uid).get()
                .addOnSuccessListener { document ->
                    if (document.exists()) {
                        val role = document.getString("role")
                        if (role == "admin") {
                            startActivity(Intent(this, AdminDashboardActivity::class.java))
                        } else {
                            startActivity(Intent(this, HomeActivity::class.java))
                        }
                    } else {
                        // User exists in Auth but not in Firestore, send to onboarding/login
                        startActivity(Intent(this, OnboardingActivity::class.java))
                    }
                    finish()
                }
                .addOnFailureListener {
                    Toast.makeText(this, "Session error: ${it.message}", Toast.LENGTH_SHORT).show()
                    startActivity(Intent(this, OnboardingActivity::class.java))
                    finish()
                }
            return
        }

        // No user logged in
        startActivity(Intent(this, OnboardingActivity::class.java))
        finish()
    }
}