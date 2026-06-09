package com.example.trendwave.admin

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.trendwave.R
import com.example.trendwave.common.model.CartItem
import com.example.trendwave.common.model.Order
import com.example.trendwave.databinding.ActivityAdminOrderDetailsBinding
import com.google.android.material.card.MaterialCardView
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.*

class AdminOrderDetailsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminOrderDetailsBinding
    private val db = FirebaseFirestore.getInstance()
    private var currentOrder: Order? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminOrderDetailsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val orderId = intent.getStringExtra("ORDER_ID")
        if (orderId == null) {
            finish()
            return
        }

        loadOrderDetails(orderId)

        binding.btnBack.setOnClickListener { finish() }
        binding.btnUpdateStatusDetail.setOnClickListener {
            currentOrder?.let { showUpdateStatusDialog(it) }
        }
    }

    private fun loadOrderDetails(orderId: String) {
        db.collection("orders").document(orderId)
            .addSnapshotListener { snapshot, e ->
                if (e != null || snapshot == null) return@addSnapshotListener
                
                val order = snapshot.toObject(Order::class.java)
                if (order != null) {
                    currentOrder = order
                    updateUI(order)
                }
            }
    }

    private fun updateUI(order: Order) {
        binding.tvDetailOrderId.text = "ORDER #${order.orderId.takeLast(8).uppercase()}"
        
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
        binding.tvDetailOrderDate.text = "Placed on ${sdf.format(Date(order.timestamp))}"
        
        binding.tvDetailStatus.text = order.status.uppercase()
        setStatusStyle(binding.tvDetailStatus, binding.detailStatusCard, order.status)
        
        // Customer Info
        order.address?.let { addr ->
            binding.tvDetailCustName.text = addr.fullName
            binding.tvDetailCustPhone.text = addr.phoneNumber
            binding.tvDetailCustAddress.text = "${addr.streetAddress}, ${addr.apartment}\n${addr.city}, ${addr.state} - ${addr.zipCode}"
        }

        // Payment Info
        binding.tvDetailPaymentMethod.text = "Method: ${order.paymentMethod}"
        binding.tvDetailPaymentStatus.text = "Status: ${order.paymentStatus}"

        // Items Recycler
        binding.rvOrderDetailItems.layoutManager = LinearLayoutManager(this)
        binding.rvOrderDetailItems.adapter = OrderItemsAdapter(order.items)

        // Summary Breakdown
        val subtotal = if (order.subtotal > 0) order.subtotal else order.items.sumOf { it.price * it.quantity }
        
        binding.tvDetailSubtotal.text = "₹${String.format("%.2f", subtotal)}"
        binding.tvDetailTotal.text = "₹${String.format("%.2f", order.totalAmount)}"
    }

    private fun setStatusStyle(textView: TextView, card: MaterialCardView, status: String) {
        when (status.lowercase()) {
            "pending" -> {
                card.setCardBackgroundColor(Color.parseColor("#FEF3C7")) // Amber 100
                textView.setTextColor(Color.parseColor("#92400E")) // Amber 800
            }
            "confirmed" -> {
                card.setCardBackgroundColor(Color.parseColor("#DBEAFE")) // Blue 100
                textView.setTextColor(Color.parseColor("#1E40AF")) // Blue 800
            }
            "shipped" -> {
                card.setCardBackgroundColor(Color.parseColor("#F3E8FF")) // Purple 100
                textView.setTextColor(Color.parseColor("#6B21A8")) // Purple 800
            }
            "delivered" -> {
                card.setCardBackgroundColor(Color.parseColor("#DCFCE7")) // Green 100
                textView.setTextColor(Color.parseColor("#166534")) // Green 800
            }
            "cancelled" -> {
                card.setCardBackgroundColor(Color.parseColor("#FEE2E2")) // Red 100
                textView.setTextColor(Color.parseColor("#991B1B")) // Red 800
            }
            else -> {
                card.setCardBackgroundColor(Color.parseColor("#F1F5F9"))
                textView.setTextColor(Color.parseColor("#475569"))
            }
        }
    }

    private fun showUpdateStatusDialog(order: Order) {
        val statuses = arrayOf("Pending", "Confirmed", "Shipped", "Delivered", "Cancelled")
        val builder = AlertDialog.Builder(this)
        builder.setTitle("Update Order Status")
        builder.setItems(statuses) { _, which ->
            val newStatus = statuses[which]
            updateOrderStatus(order.orderId, newStatus)
        }
        builder.show()
    }

    private fun updateOrderStatus(orderId: String, newStatus: String) {
        val updates = mutableMapOf<String, Any>("status" to newStatus)
        if (newStatus == "Delivered") {
            updates["paymentStatus"] = "Paid"
        }

        db.collection("orders").document(orderId)
            .update(updates)
            .addOnSuccessListener {
                Toast.makeText(this, "Status updated", Toast.LENGTH_SHORT).show()
            }
    }

    inner class OrderItemsAdapter(private val items: List<CartItem>) : RecyclerView.Adapter<OrderItemsAdapter.VH>() {
        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val img: ImageView = v.findViewById(R.id.ivOrderDetailItemImg)
            val name: TextView = v.findViewById(R.id.tvOrderDetailItemName)
            val price: TextView = v.findViewById(R.id.tvOrderDetailItemPrice)
            val qty: TextView = v.findViewById(R.id.tvOrderDetailItemQty)
            val total: TextView = v.findViewById(R.id.tvOrderDetailItemTotal)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            return VH(LayoutInflater.from(parent.context).inflate(R.layout.item_order_detail_product, parent, false))
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            holder.name.text = item.productName
            holder.price.text = "₹${item.price.toInt()}"
            holder.qty.text = "Quantity: ${item.quantity}"
            holder.total.text = "₹${(item.price * item.quantity).toInt()}"
            Glide.with(holder.itemView.context).load(item.imageUrl).into(holder.img)
        }

        override fun getItemCount() = items.size
    }
}
