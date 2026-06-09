package com.example.trendwave.user.profile

import android.content.Intent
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
import com.example.trendwave.common.model.Order
import com.example.trendwave.common.model.User
import com.example.trendwave.databinding.ActivityProfileBinding
import com.example.trendwave.user.auth.LoginActivity
import com.example.trendwave.user.checkout.ShippingAddressesActivity
import com.example.trendwave.user.explore.ExploreActivity
import com.example.trendwave.user.home.HomeActivity
import com.example.trendwave.user.wishlist.WishlistActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class ProfileActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProfileBinding
    private lateinit var auth: FirebaseAuth
    private val db = FirebaseFirestore.getInstance()
    private val recentOrders = mutableListOf<Order>()
    private lateinit var orderAdapter: RecentOrderAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        auth = FirebaseAuth.getInstance()

        setupToolbar()
        setupRecentOrders()
        setupBottomNav()
        loadUserData()
        loadRecentOrders()

        binding.btnEditProfile.setOnClickListener { openEditProfile() }
        binding.btnEditPhoto.setOnClickListener { openEditProfile() }
        
        binding.btnViewAllOrders.setOnClickListener {
            startActivity(Intent(this, MyOrdersActivity::class.java))
        }

        binding.btnMyWishlist.setOnClickListener {
            startActivity(Intent(this, WishlistActivity::class.java))
        }

        binding.btnShippingAddresses.setOnClickListener {
            startActivity(Intent(this, ShippingAddressesActivity::class.java))
        }

        binding.btnAboutUs.setOnClickListener { 
            startActivity(Intent(this, AboutUsActivity::class.java))
        }
        
        binding.btnContactUs.setOnClickListener { 
            startActivity(Intent(this, ContactUsActivity::class.java))
        }

        binding.btnLogout.setOnClickListener {
            auth.signOut()
            val intent = Intent(this, LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        }
    }

    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener { finish() }
    }

    private fun setupBottomNav() {
        binding.bottomNavigation.selectedItemId = R.id.nav_profile
        binding.bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    startActivity(Intent(this, HomeActivity::class.java))
                    false
                }
                R.id.nav_explore -> {
                    startActivity(Intent(this, ExploreActivity::class.java))
                    false
                }
                R.id.nav_wishlist -> {
                    startActivity(Intent(this, WishlistActivity::class.java))
                    false
                }
                R.id.nav_profile -> true
                else -> false
            }
        }
    }

    private fun setupRecentOrders() {
        orderAdapter = RecentOrderAdapter(recentOrders)
        binding.rvRecentOrders.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        binding.rvRecentOrders.adapter = orderAdapter
    }

    private fun openEditProfile() {
        startActivity(Intent(this, EditProfileActivity::class.java))
    }

    override fun onResume() {
        super.onResume()
        loadUserData()
        loadRecentOrders()
    }

    private fun loadUserData() {
        val uid = auth.currentUser?.uid ?: return
        db.collection("users").document(uid).get().addOnSuccessListener { doc ->
            val user = doc.toObject(User::class.java)
            user?.let {
                binding.userName.text = it.name
                binding.userEmail.text = it.email
                if (it.photoUrl.isNotEmpty()) {
                    Glide.with(this).load(it.photoUrl).placeholder(R.drawable.user_avatar).into(binding.ivProfilePhoto)
                }
            }
        }
    }

    private fun loadRecentOrders() {
        val uid = auth.currentUser?.uid ?: return

        // Start Shimmer
        binding.shimmerRecentOrders.visibility = View.VISIBLE
        binding.shimmerRecentOrders.startShimmer()
        binding.rvRecentOrders.visibility = View.GONE

        db.collection("orders")
            .whereEqualTo("userId", uid)
            .get()
            .addOnSuccessListener { docs ->
                val items = docs.toObjects(Order::class.java)
                items.sortByDescending { it.timestamp }
                
                recentOrders.clear()
                recentOrders.addAll(items.take(5))
                orderAdapter.notifyDataSetChanged()
                
                // Hide Shimmer and show list
                binding.shimmerRecentOrders.stopShimmer()
                binding.shimmerRecentOrders.visibility = View.GONE
                
                if (recentOrders.isNotEmpty()) {
                    binding.rvRecentOrders.visibility = View.VISIBLE
                }
            }
            .addOnFailureListener {
                binding.shimmerRecentOrders.stopShimmer()
                binding.shimmerRecentOrders.visibility = View.GONE
            }
    }

    inner class RecentOrderAdapter(private val orders: List<Order>) : RecyclerView.Adapter<RecentOrderAdapter.VH>() {
        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val iv = v.findViewById<ImageView>(R.id.ivOrderProduct)
            val tvName = v.findViewById<TextView>(R.id.tvOrderName)
            val tvId = v.findViewById<TextView>(R.id.tvOrderId)
            val tvPrice = v.findViewById<TextView>(R.id.tvOrderPrice)
            val tvStatus = v.findViewById<TextView>(R.id.tvOrderStatus)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            return VH(LayoutInflater.from(parent.context).inflate(R.layout.item_recent_order, parent, false))
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val order = orders[position]
            val firstItem = order.items.firstOrNull()
            
            holder.tvName.text = firstItem?.productName ?: "Order"
            holder.tvId.text = "ORDER #${order.orderId.takeLast(6).uppercase()}"
            holder.tvPrice.text = "₹${order.totalAmount.toInt()}"
            holder.tvStatus.text = order.status.uppercase()
            
            setStatusColors(holder.tvStatus, order.status)
            
            Glide.with(holder.itemView.context).load(firstItem?.imageUrl).into(holder.iv)

            holder.itemView.setOnClickListener {
                val intent = Intent(holder.itemView.context, OrderTrackingActivity::class.java)
                intent.putExtra("ORDER_ID", order.orderId)
                holder.itemView.context.startActivity(intent)
            }
        }

        private fun setStatusColors(textView: TextView, status: String) {
            when (status.lowercase()) {
                "pending" -> {
                    textView.setBackgroundResource(R.drawable.bg_status_pending)
                    textView.setTextColor(android.graphics.Color.parseColor("#B45309"))
                }
                "confirmed" -> {
                    textView.setBackgroundResource(R.drawable.bg_status_confirmed)
                    textView.setTextColor(android.graphics.Color.parseColor("#1D4ED8"))
                }
                "shipped" -> {
                    textView.setBackgroundResource(R.drawable.bg_status_shipped)
                    textView.setTextColor(android.graphics.Color.parseColor("#7E22CE"))
                }
                "delivered" -> {
                    textView.setBackgroundResource(R.drawable.bg_status_delivered)
                    textView.setTextColor(android.graphics.Color.parseColor("#15803D"))
                }
                "cancelled" -> {
                    textView.setBackgroundResource(R.drawable.bg_status_cancelled)
                    textView.setTextColor(android.graphics.Color.parseColor("#B91C1C"))
                }
                else -> {
                    textView.setBackgroundResource(R.drawable.status_badge_bg)
                    textView.setTextColor(android.graphics.Color.WHITE)
                }
            }
        }

        override fun getItemCount() = orders.size
    }
}
