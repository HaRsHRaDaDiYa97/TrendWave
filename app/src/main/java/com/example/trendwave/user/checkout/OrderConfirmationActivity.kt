package com.example.trendwave.user.checkout

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.trendwave.databinding.ActivityOrderConfirmationBinding
import com.example.trendwave.user.home.HomeActivity
import com.example.trendwave.user.profile.OrderTrackingActivity

class OrderConfirmationActivity : AppCompatActivity() {

    private lateinit var binding: ActivityOrderConfirmationBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityOrderConfirmationBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val orderId = intent.getStringExtra("ORDER_ID") ?: ""

        binding.tvOrderMessage.text = "Thank you for shopping with TrendWave! Your order #$orderId has been placed successfully and is being processed."

        binding.btnContinueShopping.setOnClickListener {
            val intent = Intent(this, HomeActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
        }

        binding.btnTrackOrder.setOnClickListener {
            val intent = Intent(this, OrderTrackingActivity::class.java)
            intent.putExtra("ORDER_ID", orderId)
            startActivity(intent)
            finish()
        }
    }
}
