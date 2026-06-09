package com.example.trendwave.admin

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.trendwave.R
import com.example.trendwave.common.model.Order
import com.example.trendwave.databinding.ActivityAdminDashboardBinding
import com.example.trendwave.user.auth.LoginActivity
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.formatter.ValueFormatter
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.*

class AdminDashboardActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminDashboardBinding
    private lateinit var auth: FirebaseAuth
    private val db = FirebaseFirestore.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminDashboardBinding.inflate(layoutInflater)
        setContentView(binding.root)

        auth = FirebaseAuth.getInstance()

        setupClickListeners()
        loadDashboardStats()
    }

    private fun setupClickListeners() {
        binding.manageOrdersCard.setOnClickListener {
            startActivity(Intent(this, AdminOrdersActivity::class.java))
        }

        binding.manageBannersCard.setOnClickListener {
            startActivity(Intent(this, ManageBannersActivity::class.java))
        }

        binding.addProductCard.setOnClickListener {
            startActivity(Intent(this, ManageProductsActivity::class.java))
        }

        binding.addCategoryBtn.setOnClickListener {
            startActivity(Intent(this, ManageCategoriesActivity::class.java))
        }

        binding.manageContactsCard.setOnClickListener {
            startActivity(Intent(this, ManageContactsActivity::class.java))
        }

        binding.manageUsersCard.setOnClickListener {
            startActivity(Intent(this, ManageUsersActivity::class.java))
        }

        binding.manageReviewsCard.setOnClickListener {
            startActivity(Intent(this, ManageReviewsActivity::class.java))
        }

        binding.adminLogoutBtn.setOnClickListener {
            auth.signOut()
            startActivity(Intent(this, LoginActivity::class.java))
            finishAffinity()
        }
    }

    private fun loadDashboardStats() {
        // 1. Total Products Count
        db.collection("products").get().addOnSuccessListener { 
            binding.tvTotalProducts.text = it.size().toString()
        }

        // 2. Total Users Count
        db.collection("users").get().addOnSuccessListener {
            binding.tvTotalUsers.text = it.size().toString()
        }

        // 3. Orders and Revenue
        db.collection("orders").addSnapshotListener { snapshot, e ->
            if (e != null || snapshot == null) return@addSnapshotListener

            val orders = snapshot.toObjects(Order::class.java)
            binding.tvTotalOrders.text = orders.size.toString()

            var totalRevenue = 0.0
            val revenueMap = mutableMapOf<String, Double>()
            val sdf = SimpleDateFormat("dd/MM", Locale.getDefault())

            // Process orders for revenue and chart
            orders.filter { it.status != "Cancelled" }.forEach { order ->
                totalRevenue += order.totalAmount
                
                val dateKey = sdf.format(Date(order.timestamp))
                revenueMap[dateKey] = (revenueMap[dateKey] ?: 0.0) + order.totalAmount
            }

            binding.tvTotalRevenue.text = "₹${String.format("%.2f", totalRevenue)}"
            setupRevenueChart(revenueMap)
        }
    }

    private fun setupRevenueChart(revenueData: Map<String, Double>) {
        val entries = mutableListOf<Entry>()
        val labels = mutableListOf<String>()

        val primaryColor = ContextCompat.getColor(this, R.color.blue_primary)
        val textPrimaryColor = ContextCompat.getColor(this, R.color.text_primary)
        val textSecondaryColor = ContextCompat.getColor(this, R.color.text_secondary)
        val dividerColor = ContextCompat.getColor(this, R.color.divider)

        // Sort data by date (simple approach for recent days)
        val sortedDates = revenueData.keys.sortedBy { it } 
        
        sortedDates.forEachIndexed { index, date ->
            entries.add(Entry(index.toFloat(), revenueData[date]!!.toFloat()))
            labels.add(date)
        }

        val dataSet = LineDataSet(entries, "Daily Revenue").apply {
            color = primaryColor
            setCircleColor(primaryColor)
            lineWidth = 2.5f
            circleRadius = 5f
            setDrawCircleHole(true)
            circleHoleColor = ContextCompat.getColor(this@AdminDashboardActivity, R.color.surface)
            valueTextSize = 10f
            valueTextColor = textPrimaryColor
            setDrawFilled(true)
            fillDrawable = ContextCompat.getDrawable(this@AdminDashboardActivity, R.drawable.chart_gradient)
            mode = LineDataSet.Mode.CUBIC_BEZIER
        }

        val lineData = LineData(dataSet)
        binding.revenueChart.apply {
            data = lineData
            description.isEnabled = false
            legend.isEnabled = false
            setTouchEnabled(true)
            setScaleEnabled(false)
            setPinchZoom(false)
            
            xAxis.apply {
                position = XAxis.XAxisPosition.BOTTOM
                textColor = textSecondaryColor
                gridColor = dividerColor
                valueFormatter = object : ValueFormatter() {
                    override fun getFormattedValue(value: Float): String {
                        val index = value.toInt()
                        return if (index >= 0 && index < labels.size) {
                            labels[index]
                        } else {
                            ""
                        }
                    }
                }
                granularity = 1f
                setDrawGridLines(false)
                axisLineColor = dividerColor
            }
            
            axisLeft.apply {
                textColor = textSecondaryColor
                gridColor = dividerColor
                setDrawGridLines(true)
                axisLineColor = Color.TRANSPARENT
            }
            
            axisRight.isEnabled = false
            animateX(1000)
            invalidate()
        }
    }
}
