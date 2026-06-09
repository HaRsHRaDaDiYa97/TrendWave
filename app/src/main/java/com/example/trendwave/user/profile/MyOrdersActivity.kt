package com.example.trendwave.user.profile

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.trendwave.R
import com.example.trendwave.common.model.Order
import com.example.trendwave.databinding.ActivityMyOrdersBinding
import com.google.android.material.card.MaterialCardView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.*

class MyOrdersActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMyOrdersBinding
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val ordersList = mutableListOf<Order>()
    private lateinit var adapter: MyOrdersAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMyOrdersBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupRecyclerView()
        loadUserOrders()

        binding.btnBack.setOnClickListener { finish() }
    }

    private fun setupRecyclerView() {
        adapter = MyOrdersAdapter(ordersList)
        binding.rvMyOrders.layoutManager = LinearLayoutManager(this)
        binding.rvMyOrders.adapter = adapter
    }

    private fun loadUserOrders() {
        val userId = auth.currentUser?.uid ?: return
        binding.progressBar.visibility = View.VISIBLE
        
        db.collection("orders")
            .whereEqualTo("userId", userId)
            .addSnapshotListener { snapshot, e ->
                binding.progressBar.visibility = View.GONE
                if (e != null) {
                    Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    val items = snapshot.toObjects(Order::class.java)
                    items.sortByDescending { it.timestamp }
                    
                    ordersList.clear()
                    ordersList.addAll(items)
                    adapter.notifyDataSetChanged()
                    binding.emptyOrdersLayout.visibility = if (ordersList.isEmpty()) View.VISIBLE else View.GONE
                }
            }
    }

    inner class MyOrdersAdapter(private val list: List<Order>) : RecyclerView.Adapter<MyOrdersAdapter.VH>() {
        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val tvOrderId: TextView = v.findViewById(R.id.tvUserOrderId)
            val tvStatus: TextView = v.findViewById(R.id.tvUserOrderStatus)
            val statusCard: MaterialCardView = v.findViewById(R.id.userStatusCard)
            val tvItems: TextView = v.findViewById(R.id.tvUserOrderItems)
            val tvPayment: TextView = v.findViewById(R.id.tvUserOrderPayment)
            val tvTotal: TextView = v.findViewById(R.id.tvUserOrderTotal)
            val img: ImageView = v.findViewById(R.id.ivUserOrderImg)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            return VH(LayoutInflater.from(parent.context).inflate(R.layout.item_user_order, parent, false))
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val order = list[position]
            holder.tvOrderId.text = "ORDER #${order.orderId.takeLast(8).uppercase()}"
            
            holder.tvStatus.text = order.status.uppercase()
            setStatusStyle(holder.tvStatus, holder.statusCard, order.status)

            holder.tvItems.text = "${order.items.size} ${if (order.items.size > 1) "Items" else "Item"}"
            holder.tvPayment.text = "Payment: ${order.paymentMethod}"
            holder.tvTotal.text = "₹${String.format("%.2f", order.totalAmount)}"

            if (order.items.isNotEmpty()) {
                Glide.with(holder.itemView.context).load(order.items[0].imageUrl).into(holder.img)
            }

            holder.itemView.setOnClickListener {
                val intent = Intent(this@MyOrdersActivity, OrderTrackingActivity::class.java)
                intent.putExtra("ORDER_ID", order.orderId)
                startActivity(intent)
            }
        }

        private fun setStatusStyle(textView: TextView, card: MaterialCardView, status: String) {
            when (status) {
                "Pending" -> {
                    card.setCardBackgroundColor(Color.parseColor("#FEF3C7")) // Yellow/Amber light
                    textView.setTextColor(Color.parseColor("#D97706")) // Amber dark
                }
                "Confirmed" -> {
                    card.setCardBackgroundColor(Color.parseColor("#E0F2FE")) // Blue light
                    textView.setTextColor(Color.parseColor("#0369A1")) // Blue dark
                }
                "Shipped" -> {
                    card.setCardBackgroundColor(Color.parseColor("#F3E8FF")) // Purple light
                    textView.setTextColor(Color.parseColor("#9333EA")) // Purple dark
                }
                "Delivered" -> {
                    card.setCardBackgroundColor(Color.parseColor("#DCFCE7")) // Green light
                    textView.setTextColor(Color.parseColor("#16A34A")) // Green dark
                }
                "Cancelled" -> {
                    card.setCardBackgroundColor(Color.parseColor("#FEE2E2")) // Red light
                    textView.setTextColor(Color.parseColor("#EF4444")) // Red dark
                }
                else -> {
                    card.setCardBackgroundColor(Color.parseColor("#F1F5F9"))
                    textView.setTextColor(Color.BLACK)
                }
            }
        }

        override fun getItemCount() = list.size
    }
}
