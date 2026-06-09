package com.example.trendwave.admin

import android.content.Intent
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
import com.example.trendwave.common.model.Order
import com.example.trendwave.databinding.ActivityAdminOrdersBinding
import com.google.android.material.card.MaterialCardView
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.text.SimpleDateFormat
import java.util.*

class AdminOrdersActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminOrdersBinding
    private val db = FirebaseFirestore.getInstance()
    private val ordersList = mutableListOf<Order>()
    private lateinit var adapter: AdminOrderAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminOrdersBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupRecyclerView()
        loadOrders()

        binding.btnBack.setOnClickListener { finish() }
    }

    private fun setupRecyclerView() {
        adapter = AdminOrderAdapter(ordersList)
        binding.rvOrders.layoutManager = LinearLayoutManager(this)
        binding.rvOrders.adapter = adapter
    }

    private fun loadOrders() {
        binding.progressBar.visibility = View.VISIBLE
        db.collection("orders")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, e ->
                binding.progressBar.visibility = View.GONE
                if (e != null) {
                    Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    ordersList.clear()
                    for (doc in snapshot.documents) {
                        val order = doc.toObject(Order::class.java)
                        if (order != null) ordersList.add(order)
                    }
                    adapter.notifyDataSetChanged()
                    
                    binding.emptyLayout.visibility = if (ordersList.isEmpty()) View.VISIBLE else View.GONE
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
                Toast.makeText(this, "Status updated to $newStatus", Toast.LENGTH_SHORT).show()
            }
    }

    private fun showDeleteOrderDialog(order: Order) {
        AlertDialog.Builder(this)
            .setTitle("Delete Order")
            .setMessage("Are you sure you want to delete this order? This action cannot be undone.")
            .setPositiveButton("Delete") { _, _ ->
                deleteOrder(order.orderId)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun deleteOrder(orderId: String) {
        db.collection("orders").document(orderId)
            .delete()
            .addOnSuccessListener {
                Toast.makeText(this, "Order deleted successfully", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Error deleting order: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    inner class AdminOrderAdapter(private val list: List<Order>) : RecyclerView.Adapter<AdminOrderAdapter.VH>() {

        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val tvOrderId: TextView = v.findViewById(R.id.tvOrderId)
            val tvOrderDate: TextView = v.findViewById(R.id.tvOrderDate)
            val tvStatus: TextView = v.findViewById(R.id.tvStatus)
            val statusCard: MaterialCardView = v.findViewById(R.id.statusCard)
            val tvItemsSummary: TextView = v.findViewById(R.id.tvItemsSummary)
            val tvPaymentInfo: TextView = v.findViewById(R.id.tvPaymentInfo)
            val btnUpdateStatus: View = v.findViewById(R.id.btnUpdateStatus)
            val btnViewDetails: View = v.findViewById(R.id.btnViewDetails)
            val ivProductPreview: ImageView = v.findViewById(R.id.ivProductPreview)
            val btnDeleteOrder: ImageView = v.findViewById(R.id.btnDeleteOrder)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_admin_order, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val order = list[position]
            
            holder.tvOrderId.text = "ORDER #${order.orderId.takeLast(8).uppercase()}"
            
            val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
            holder.tvOrderDate.text = sdf.format(Date(order.timestamp))
            
            holder.tvStatus.text = order.status.uppercase()
            setStatusStyle(holder.tvStatus, holder.statusCard, order.status)
            
            holder.tvItemsSummary.text = "${order.items.size} Items • ₹${String.format("%.2f", order.totalAmount)}"
            holder.tvPaymentInfo.text = "Method: ${order.paymentMethod} • Status: ${order.paymentStatus}"
            
            if (order.items.isNotEmpty()) {
                Glide.with(holder.itemView.context)
                    .load(order.items[0].imageUrl)
                    .placeholder(R.drawable.ic_shopping_bag)
                    .into(holder.ivProductPreview)
            }

            holder.btnViewDetails.setOnClickListener {
                val intent = Intent(this@AdminOrdersActivity, AdminOrderDetailsActivity::class.java)
                intent.putExtra("ORDER_ID", order.orderId)
                startActivity(intent)
            }

            holder.btnUpdateStatus.setOnClickListener { showUpdateStatusDialog(order) }
            
            holder.btnDeleteOrder.setOnClickListener { showDeleteOrderDialog(order) }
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

        override fun getItemCount() = list.size
    }
}
