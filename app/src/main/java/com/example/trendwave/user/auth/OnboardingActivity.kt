package com.example.trendwave.user.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.viewpager2.widget.ViewPager2
import com.example.trendwave.R
import com.example.trendwave.user.onboarding.OnboardingAdapter
import com.example.trendwave.user.onboarding.OnboardingItem

class OnboardingActivity : AppCompatActivity() {

    private lateinit var viewPager: ViewPager2

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        viewPager = findViewById(R.id.viewPager)
        val nextButton = findViewById<Button>(R.id.nextButton)
        val skipButton = findViewById<TextView>(R.id.skipButton)

        val onboardingItems = listOf(
            OnboardingItem(
                "Discover Latest\nFashion Trends",
                "Browse curated collections from top global brands and local designers.",
                R.drawable.screen1,
                "#F5F7F8",
                "#001B3D",
                "#6B7280"
            ),
            OnboardingItem(
                "Shop from Trusted\nSellers",
                "Verified boutique owners and brands ensuring high-quality products.",
                R.drawable.screen2,
                "#F5F7F8",
                "#001B3D",
                "#6B7280"
            ),
            OnboardingItem(
                "Fast & Secure\nCheckout",
                "Experience a seamless and safe shopping journey with multiple payment options.",
                R.drawable.screen3,
                "#110E17",
                "#FFFFFF",
                "#9CA3AF",
                true
            )
        )

        viewPager.adapter = OnboardingAdapter(onboardingItems)

        nextButton.setOnClickListener {
            if (viewPager.currentItem + 1 < onboardingItems.size) {
                viewPager.currentItem += 1
            } else {
                navigateToLogin()
            }
        }

        skipButton.setOnClickListener {
            navigateToLogin()
        }
    }

    private fun navigateToLogin() {
        startActivity(Intent(this, LoginActivity::class.java))
        finish()
    }
}