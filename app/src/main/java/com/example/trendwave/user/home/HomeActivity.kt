package com.example.trendwave.user.home

import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.CompositePageTransformer
import androidx.viewpager2.widget.MarginPageTransformer
import com.bumptech.glide.Glide
import com.example.trendwave.R
import com.example.trendwave.common.model.Banner
import com.example.trendwave.common.model.Category
import com.example.trendwave.common.model.Product
import com.example.trendwave.databinding.ActivityHomeBinding
import com.example.trendwave.user.cart.CartActivity
import com.example.trendwave.user.explore.ExploreActivity
import com.example.trendwave.user.product.ProductDetailsActivity
import com.example.trendwave.user.profile.ProfileActivity
import com.example.trendwave.user.wishlist.WishlistActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlin.math.abs

class HomeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHomeBinding
    private lateinit var auth: FirebaseAuth
    private val db = FirebaseFirestore.getInstance()
    private val wishlistSet = mutableSetOf<String>()
    
    private val bannerList = mutableListOf<Banner>()
    private val sliderHandler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        auth = FirebaseAuth.getInstance()

        setupHeader()
        setupBottomNav()
        setupBanners()
        setupCategories()
        loadWishlistAndProducts()
    }

    private fun setupHeader() {
        binding.userNameTxt.text = auth.currentUser?.displayName ?: "User"
        binding.cartBtn.setOnClickListener {
            startActivity(Intent(this, CartActivity::class.java))
        }
        binding.searchBtn.setOnClickListener {
            startActivity(Intent(this, ExploreActivity::class.java))
        }
    }

    private fun setupBottomNav() {
        binding.bottomNavigation.selectedItemId = R.id.nav_home
        binding.bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> true
                R.id.nav_explore -> {
                    startActivity(Intent(this, ExploreActivity::class.java))
                    false
                }
                R.id.nav_wishlist -> {
                    startActivity(Intent(this, WishlistActivity::class.java))
                    false
                }
                R.id.nav_profile -> {
                    startActivity(Intent(this, ProfileActivity::class.java))
                    false
                }
                else -> false
            }
        }
    }

    private fun setupBanners() {
        val transformer = CompositePageTransformer().apply {
            addTransformer(MarginPageTransformer(40))
            addTransformer { page, position ->
                val r = 1 - abs(position)
                page.scaleY = 0.85f + r * 0.15f
            }
        }
        binding.bannerViewPager.setPageTransformer(transformer)

        db.collection("banners").whereEqualTo("active", true).addSnapshotListener { docs, _ ->
            if (docs != null) {
                bannerList.clear()
                bannerList.addAll(docs.toObjects(Banner::class.java))
                
                if (bannerList.isNotEmpty()) {
                    val adapter = BannerSliderAdapter(bannerList)
                    binding.bannerViewPager.adapter = adapter
                     startAutoSlider()
                }
            }
        }
    }

    private fun startAutoSlider() {
        sliderHandler.removeCallbacksAndMessages(null)
        val runnable = object : Runnable {
            override fun run() {
                if (bannerList.isNotEmpty()) {
                    val currentItem = binding.bannerViewPager.currentItem
                    val nextItem = (currentItem + 1) % bannerList.size
                    binding.bannerViewPager.setCurrentItem(nextItem, true)
                    sliderHandler.postDelayed(this, 5000)
                }
            }
        }
        sliderHandler.postDelayed(runnable, 5000)
    }

    private fun setupCategories() {
        binding.rvCategories.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        
        // See All Click
        binding.tvSeeAllCategories.setOnClickListener {
            startActivity(Intent(this, AllCategoriesActivity::class.java))
        }

        // Show shimmer by default
        binding.shimmerCategories.visibility = View.VISIBLE
        binding.shimmerCategories.startShimmer()
        binding.rvCategories.visibility = View.GONE

        db.collection("categories").limit(10).get().addOnSuccessListener { docs ->
            val list = docs.toObjects(Category::class.java)
            binding.rvCategories.adapter = CategoryAdapter(list)
            
            // Hide shimmer and show data
            binding.shimmerCategories.stopShimmer()
            binding.shimmerCategories.visibility = View.GONE
            binding.rvCategories.visibility = View.VISIBLE
        }.addOnFailureListener {
            binding.shimmerCategories.stopShimmer()
            binding.shimmerCategories.visibility = View.GONE
        }
    }

    private fun loadWishlistAndProducts() {
        val userId = auth.currentUser?.uid ?: run {
            setupTrendingProducts()
            return
        }
        
        db.collection("users").document(userId).collection("wishlist")
            .addSnapshotListener { docs, e ->
                if (e != null) return@addSnapshotListener
                wishlistSet.clear()
                docs?.forEach { wishlistSet.add(it.id) }
                if (binding.rvTrending.adapter != null) {
                    binding.rvTrending.adapter?.notifyDataSetChanged()
                }
            }
            
        setupTrendingProducts()
    }

    private fun setupTrendingProducts() {
        binding.rvTrending.layoutManager = GridLayoutManager(this, 2)
        
        // Show shimmer by default
        binding.shimmerTrending.visibility = View.VISIBLE
        binding.shimmerTrending.startShimmer()
        binding.rvTrending.visibility = View.GONE

        db.collection("products").limit(20).get().addOnSuccessListener { docs ->
            val list = docs.toObjects(Product::class.java)
            binding.rvTrending.adapter = ProductAdapter(list)
            
            // Hide shimmer and show data
            binding.shimmerTrending.stopShimmer()
            binding.shimmerTrending.visibility = View.GONE
            binding.rvTrending.visibility = View.VISIBLE
        }.addOnFailureListener {
            binding.shimmerTrending.stopShimmer()
            binding.shimmerTrending.visibility = View.GONE
        }
    }

    private fun toggleWishlist(product: Product) {
        val userId = auth.currentUser?.uid ?: return
        val docRef = db.collection("users").document(userId).collection("wishlist").document(product.id)

        if (wishlistSet.contains(product.id)) {
            docRef.delete().addOnSuccessListener {
                Toast.makeText(this, "Removed from wishlist", Toast.LENGTH_SHORT).show()
            }
        } else {
            docRef.set(mapOf("addedAt" to System.currentTimeMillis())).addOnSuccessListener {
                Toast.makeText(this, "Added to wishlist", Toast.LENGTH_SHORT).show()
            }
        }
    }

    inner class BannerSliderAdapter(private val banners: List<Banner>) : RecyclerView.Adapter<BannerSliderAdapter.VH>() {
        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val iv: ImageView = v.findViewById(R.id.ivBanner)
            val title: TextView = v.findViewById(R.id.tvTitle)
            val subtitle: TextView = v.findViewById(R.id.tvSubtitle)
        }
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_banner_home, parent, false)
            return VH(v)
        }
        override fun onBindViewHolder(holder: VH, position: Int) {
            val b = banners[position]
            holder.title.text = b.title
            holder.subtitle.text = b.subtitle
            Glide.with(this@HomeActivity).load(b.image).into(holder.iv)
            
            holder.itemView.setOnClickListener {
                if (b.link.isNotEmpty()) {
                    val intent = Intent(this@HomeActivity, ExploreActivity::class.java)
                    intent.putExtra("SELECTED_CATEGORY", b.link)
                    startActivity(intent)
                }
            }
        }
        override fun getItemCount() = banners.size
    }

    inner class CategoryAdapter(private val list: List<Category>) : RecyclerView.Adapter<CategoryAdapter.VH>() {
        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val iv: ImageView = v.findViewById(R.id.ivCategory)
            val tv: TextView = v.findViewById(R.id.tvCategoryName)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            return VH(LayoutInflater.from(parent.context).inflate(R.layout.item_category_home, parent, false))
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = list[position]
            holder.tv.text = item.name
            Glide.with(this@HomeActivity).load(item.image).into(holder.iv)
            holder.itemView.setOnClickListener { 
                val intent = Intent(this@HomeActivity, ExploreActivity::class.java)
                intent.putExtra("SELECTED_CATEGORY", item.name)
                startActivity(intent)
            }
        }

        override fun getItemCount() = list.size
    }

    inner class ProductAdapter(private val list: List<Product>) : RecyclerView.Adapter<ProductAdapter.VH>() {
        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val iv: ImageView = v.findViewById(R.id.ivProduct)
            val tvName: TextView = v.findViewById(R.id.tvProductName)
            val tvPrice: TextView = v.findViewById(R.id.tvPrice)
            val tvOldPrice: TextView = v.findViewById(R.id.tvOldPrice)
            val tvSale: TextView = v.findViewById(R.id.tvSaleBadge)
            val tvStock: TextView = v.findViewById(R.id.tvStockBadge)
            val tvRating: TextView = v.findViewById(R.id.tvRating)
            val tvReviewCount: TextView = v.findViewById(R.id.tvReviewCount)
            val btnWishlist: ImageButton = v.findViewById(R.id.btnWishlist)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            return VH(LayoutInflater.from(parent.context).inflate(R.layout.item_product_home, parent, false))
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = list[position]
            holder.tvName.text = item.name
            Glide.with(this@HomeActivity).load(item.thumbnail).into(holder.iv)

            holder.tvRating.text = String.format("%.1f", item.rating)
            holder.tvReviewCount.text = "(${item.reviewCount})"

            if (item.stock <= 0) {
                holder.tvStock.visibility = View.VISIBLE
                holder.tvStock.text = "OUT OF STOCK"
            } else {
                holder.tvStock.visibility = View.GONE
            }

            if (item.offerPrice > 0 && item.offerPrice < item.price) {
                holder.tvPrice.text = "₹${item.offerPrice.toInt()}"
                holder.tvOldPrice.text = "₹${item.price.toInt()}"
                holder.tvOldPrice.paintFlags = holder.tvOldPrice.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                holder.tvOldPrice.visibility = View.VISIBLE
                holder.tvSale.visibility = View.VISIBLE
            } else {
                holder.tvPrice.text = "₹${item.price.toInt()}"
                holder.tvOldPrice.visibility = View.GONE
                holder.tvSale.visibility = View.GONE
            }

            if (wishlistSet.contains(item.id)) {
                holder.btnWishlist.setImageResource(R.drawable.ic_heart)
                holder.btnWishlist.setColorFilter(Color.RED)
            } else {
                holder.btnWishlist.setImageResource(R.drawable.ic_heart_outline)
                holder.btnWishlist.setColorFilter(Color.parseColor("#0F172A"))
            }

            holder.btnWishlist.setOnClickListener { toggleWishlist(item) }

            holder.itemView.setOnClickListener {
                val intent = Intent(this@HomeActivity, ProductDetailsActivity::class.java)
                intent.putExtra("PRODUCT_ID", item.id)
                startActivity(intent)
            }
        }

        override fun getItemCount() = list.size
    }
    
    override fun onDestroy() {
        super.onDestroy()
        sliderHandler.removeCallbacksAndMessages(null)
    }
}
