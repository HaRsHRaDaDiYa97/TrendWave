package com.example.trendwave.user.profile

import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.trendwave.R
import com.example.trendwave.common.model.CartItem
import com.example.trendwave.common.model.Order
import com.example.trendwave.databinding.ActivityOrderTrackingBinding
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.*

class OrderTrackingActivity : AppCompatActivity() {

    private lateinit var binding: ActivityOrderTrackingBinding
    private val db = FirebaseFirestore.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityOrderTrackingBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val orderId = intent.getStringExtra("ORDER_ID") ?: run {
            finish()
            return
        }
        
        loadOrder(orderId)

        binding.btnBack.setOnClickListener { finish() }
    }

    private fun loadOrder(orderId: String) {
        db.collection("orders").document(orderId)
            .addSnapshotListener { snapshot, _ ->
                val order = snapshot?.toObject(Order::class.java)
                if (order != null) {
                    updateUI(order)
                }
            }
    }

    private fun updateUI(order: Order) {
        binding.tvTrackOrderId.text = "ORDER #${order.orderId.takeLast(8).uppercase()}"
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        binding.tvTrackOrderDate.text = "Placed on ${sdf.format(Date(order.timestamp))}"
        
        // Update Timeline
        updateTimeline(order.status)

        // Shipping Address
        order.address?.let { addr ->
            binding.tvTrackAddress.text = "${addr.fullName}\n${addr.streetAddress}, ${addr.city}\n${addr.state} - ${addr.zipCode}"
        }

        // Items
        binding.rvTrackItems.layoutManager = LinearLayoutManager(this)
        binding.rvTrackItems.adapter = TrackingItemsAdapter(order.items)

        // Price Breakdown
        // If subtotal wasn't saved in older orders, calculate it
        val calculatedSubtotal = if (order.subtotal > 0) order.subtotal else order.items.sumOf { it.price * it.quantity }
        val shipping = if (order.shippingCharge > 0) order.shippingCharge else if (order.totalAmount > calculatedSubtotal) order.totalAmount - calculatedSubtotal else 0.0
        
        binding.tvTrackSubtotal.text = "₹${String.format("%.2f", calculatedSubtotal)}"
        binding.tvTrackShipping.text = if (shipping > 0) "₹${String.format("%.2f", shipping)}" else "FREE"
        binding.tvTrackTotal.text = "₹${String.format("%.2f", order.totalAmount)}"
    }

    private fun updateTimeline(status: String) {
        val activeColor = Color.parseColor("#4F46E5") // Brand Primary
        val inactiveColor = Color.parseColor("#E2E8F0") // Slate Light
        
        // Reset all to inactive
        binding.dotPlaced.imageTintList = ColorStateList.valueOf(activeColor)
        binding.linePlaced.setBackgroundColor(inactiveColor)
        
        binding.dotConfirmed.imageTintList = ColorStateList.valueOf(inactiveColor)
        binding.lineConfirmed.setBackgroundColor(inactiveColor)
        
        binding.dotShipped.imageTintList = ColorStateList.valueOf(inactiveColor)
        binding.lineShipped.setBackgroundColor(inactiveColor)
        
        binding.dotDelivered.imageTintList = ColorStateList.valueOf(inactiveColor)

        // Progress logic
        when (status) {
            "Pending" -> { }
            "Confirmed" -> {
                binding.linePlaced.setBackgroundColor(activeColor)
                binding.dotConfirmed.imageTintList = ColorStateList.valueOf(activeColor)
            }
            "Shipped" -> {
                binding.linePlaced.setBackgroundColor(activeColor)
                binding.dotConfirmed.imageTintList = ColorStateList.valueOf(activeColor)
                binding.lineConfirmed.setBackgroundColor(activeColor)
                binding.dotShipped.imageTintList = ColorStateList.valueOf(activeColor)
            }
            "Delivered" -> {
                binding.linePlaced.setBackgroundColor(activeColor)
                binding.dotConfirmed.imageTintList = ColorStateList.valueOf(activeColor)
                binding.lineConfirmed.setBackgroundColor(activeColor)
                binding.dotShipped.imageTintList = ColorStateList.valueOf(activeColor)
                binding.lineShipped.setBackgroundColor(activeColor)
                binding.dotDelivered.imageTintList = ColorStateList.valueOf(activeColor)
            }
        }
    }

    inner class TrackingItemsAdapter(private val items: List<CartItem>) : RecyclerView.Adapter<TrackingItemsAdapter.VH>() {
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
            holder.qty.text = "Qty: ${item.quantity}"
            holder.total.text = "₹${(item.price * item.quantity).toInt()}"
            Glide.with(holder.itemView.context).load(item.imageUrl).into(holder.img)
        }

        override fun getItemCount() = items.size
    }
}
