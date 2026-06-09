package com.example.trendwave.user.wishlist

import android.content.Intent
import android.graphics.Paint
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.trendwave.R
import com.example.trendwave.common.model.Product
import com.example.trendwave.databinding.ActivityWishlistBinding
import com.example.trendwave.user.explore.ExploreActivity
import com.example.trendwave.user.home.HomeActivity
import com.example.trendwave.user.product.ProductDetailsActivity
import com.example.trendwave.user.profile.ProfileActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class WishlistActivity : AppCompatActivity() {

    private lateinit var binding: ActivityWishlistBinding
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val wishlistProducts = mutableListOf<Product>()
    private lateinit var adapter: WishlistAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityWishlistBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupRecyclerView()
        setupBottomNav()
        loadWishlist()

        binding.btnBack.setOnClickListener {
            finish()
        }

        binding.btnStartShopping.setOnClickListener {
            startActivity(Intent(this, ExploreActivity::class.java))
            finish()
        }
    }

    private fun setupRecyclerView() {
        adapter = WishlistAdapter(wishlistProducts)
        binding.rvWishlist.layoutManager = GridLayoutManager(this, 2)
        binding.rvWishlist.adapter = adapter
    }

    private fun setupBottomNav() {
        binding.bottomNavigation.selectedItemId = R.id.nav_wishlist
        binding.bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    startActivity(Intent(this, HomeActivity::class.java))
                    finish()
                    true
                }
                R.id.nav_explore -> {
                    startActivity(Intent(this, ExploreActivity::class.java))
                    finish()
                    true
                }
                R.id.nav_wishlist -> true
                R.id.nav_profile -> {
                    startActivity(Intent(this, ProfileActivity::class.java))
                    finish()
                    true
                }
                else -> false
            }
        }
    }

    private fun loadWishlist() {
        val userId = auth.currentUser?.uid ?: return
        
        // Show shimmer
        binding.shimmerWishlist.visibility = View.VISIBLE
        binding.shimmerWishlist.startShimmer()
        binding.rvWishlist.visibility = View.GONE
        binding.emptyWishlistLayout.visibility = View.GONE

        db.collection("users").document(userId).collection("wishlist")
            .get()
            .addOnSuccessListener { querySnapshot ->
                val productIds = querySnapshot.documents.map { it.id }
                if (productIds.isEmpty()) {
                    hideShimmer()
                    showEmptyState(true)
                } else {
                    fetchProducts(productIds)
                }
            }
            .addOnFailureListener {
                hideShimmer()
                showEmptyState(true)
            }
    }

    private fun fetchProducts(productIds: List<String>) {
        db.collection("products")
            .whereIn("id", productIds)
            .get()
            .addOnSuccessListener { querySnapshot ->
                val products = querySnapshot.toObjects(Product::class.java)
                wishlistProducts.clear()
                wishlistProducts.addAll(products)
                adapter.notifyDataSetChanged()
                
                hideShimmer()
                showEmptyState(wishlistProducts.isEmpty())
            }.addOnFailureListener {
                hideShimmer()
                showEmptyState(true)
            }
    }
    
    private fun hideShimmer() {
        binding.shimmerWishlist.stopShimmer()
        binding.shimmerWishlist.visibility = View.GONE
        binding.rvWishlist.visibility = View.VISIBLE
    }

    private fun showEmptyState(isEmpty: Boolean) {
        if (isEmpty) {
            binding.emptyWishlistLayout.visibility = View.VISIBLE
            binding.rvWishlist.visibility = View.GONE
        } else {
            binding.emptyWishlistLayout.visibility = View.GONE
            binding.rvWishlist.visibility = View.VISIBLE
        }
    }

    private fun removeFromWishlist(product: Product) {
        val userId = auth.currentUser?.uid ?: return
        db.collection("users").document(userId).collection("wishlist").document(product.id)
            .delete()
            .addOnSuccessListener {
                wishlistProducts.remove(product)
                adapter.notifyDataSetChanged()
                showEmptyState(wishlistProducts.isEmpty())
                Toast.makeText(this, "Removed from wishlist", Toast.LENGTH_SHORT).show()
            }
    }

    inner class WishlistAdapter(private val list: List<Product>) : RecyclerView.Adapter<WishlistAdapter.VH>() {
        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val iv: ImageView = v.findViewById(R.id.ivProduct)
            val tvName: TextView = v.findViewById(R.id.tvProductName)
            val tvPrice: TextView = v.findViewById(R.id.tvPrice)
            val tvOldPrice: TextView = v.findViewById(R.id.tvOldPrice)
            val tvSale: TextView = v.findViewById(R.id.tvSaleBadge)
            val btnWishlist: ImageButton = v.findViewById(R.id.btnWishlist)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            return VH(LayoutInflater.from(parent.context).inflate(R.layout.item_product_home, parent, false))
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = list[position]
            holder.tvName.text = item.name
            Glide.with(this@WishlistActivity).load(item.thumbnail).into(holder.iv)

            if (item.offerPrice > 0 && item.offerPrice < item.price) {
                holder.tvPrice.text = "₹${item.offerPrice}"
                holder.tvOldPrice.text = "₹${item.price}"
                holder.tvOldPrice.paintFlags = holder.tvOldPrice.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                holder.tvOldPrice.visibility = View.VISIBLE
                holder.tvSale.visibility = View.VISIBLE
            } else {
                holder.tvPrice.text = "₹${item.price}"
                holder.tvOldPrice.visibility = View.GONE
                holder.tvSale.visibility = View.GONE
            }

            holder.btnWishlist.setImageResource(R.drawable.ic_heart)
            holder.btnWishlist.setColorFilter(getColor(android.R.color.holo_red_dark))

            holder.btnWishlist.setOnClickListener {
                removeFromWishlist(item)
            }

            holder.itemView.setOnClickListener {
                val intent = Intent(this@WishlistActivity, ProductDetailsActivity::class.java)
                intent.putExtra("PRODUCT_ID", item.id)
                startActivity(intent)
            }
        }

        override fun getItemCount() = list.size
    }
}
