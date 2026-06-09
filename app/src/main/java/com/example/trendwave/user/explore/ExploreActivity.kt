package com.example.trendwave.user.explore

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.trendwave.R
import com.example.trendwave.common.model.Product
import com.example.trendwave.databinding.ActivityExploreBinding
import com.example.trendwave.user.home.HomeActivity
import com.example.trendwave.user.product.ProductDetailsActivity
import com.example.trendwave.user.profile.ProfileActivity
import com.example.trendwave.user.wishlist.WishlistActivity
import com.google.android.material.chip.Chip
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class ExploreActivity : AppCompatActivity() {

    private lateinit var binding: ActivityExploreBinding
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private val productsList = mutableListOf<Product>()
    private val filteredList = mutableListOf<Product>()
    private val wishlistSet = mutableSetOf<String>()
    private lateinit var adapter: ExploreProductAdapter

    private var currentSearchQuery = ""
    private var selectedCategory: String? = null
    private var minPrice: Float = 0f
    private var maxPrice: Float = 10000f
    private var sortBy: String = "Default"

    private val filterLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            val data = result.data
            selectedCategory = data?.getStringExtra("CATEGORY")
            minPrice = data?.getFloatExtra("MIN_PRICE", 0f) ?: 0f
            maxPrice = data?.getFloatExtra("MAX_PRICE", 10000f) ?: 10000f
            sortBy = data?.getStringExtra("SORT_BY") ?: "Default"

            applyFiltersAndSort()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityExploreBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val initialCategory = intent.getStringExtra("SELECTED_CATEGORY")
        if (initialCategory != null) {
            selectedCategory = initialCategory
        }

        setupRecyclerView()
        setupListeners()
        setupBottomNav()
        loadWishlistAndProducts()
    }

    private fun setupRecyclerView() {
        adapter = ExploreProductAdapter(filteredList)
        binding.rvExploreProducts.layoutManager = GridLayoutManager(this, 2)
        binding.rvExploreProducts.adapter = adapter
    }

    private fun setupListeners() {
        binding.btnBack.setOnClickListener { finish() }

        binding.btnFilter.setOnClickListener {
            val intent = Intent(this, FilterActivity::class.java).apply {
                putExtra("SELECTED_CATEGORY", selectedCategory)
                putExtra("MIN_PRICE", minPrice)
                putExtra("MAX_PRICE", maxPrice)
                putExtra("SORT_BY", sortBy)
            }
            filterLauncher.launch(intent)
        }

        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                currentSearchQuery = s.toString()
                binding.btnClearSearch.visibility = if (currentSearchQuery.isNotEmpty()) View.VISIBLE else View.GONE
                applyFiltersAndSort()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.btnClearSearch.setOnClickListener {
            binding.etSearch.setText("")
        }
        
        binding.tvSort.setOnClickListener {
            sortBy = if (sortBy == "Price: Low to High") "Price: High to Low" else "Price: Low to High"
            binding.tvSort.text = "SORT BY: ${sortBy.uppercase()} ▾"
            applyFiltersAndSort()
        }
    }

    private fun loadWishlistAndProducts() {
        val userId = auth.currentUser?.uid ?: ""

        // Show shimmer
        binding.shimmerExplore.visibility = View.VISIBLE
        binding.shimmerExplore.startShimmer()
        binding.rvExploreProducts.visibility = View.GONE

        db.collection("users").document(userId).collection("wishlist")
            .addSnapshotListener { docs, e ->
                if (e != null) return@addSnapshotListener
                wishlistSet.clear()
                docs?.forEach { wishlistSet.add(it.id) }
                adapter.notifyDataSetChanged()
            }

        db.collection("products").limit(100).get().addOnSuccessListener { docs ->
            val list = docs.toObjects(Product::class.java)
            productsList.clear()
            productsList.addAll(list)
            
            // Hide shimmer and show data
            binding.shimmerExplore.stopShimmer()
            binding.shimmerExplore.visibility = View.GONE
            binding.rvExploreProducts.visibility = View.VISIBLE
            
            applyFiltersAndSort()
        }.addOnFailureListener {
            binding.shimmerExplore.stopShimmer()
            binding.shimmerExplore.visibility = View.GONE
        }
    }

    private fun applyFiltersAndSort() {
        updateFilterChips()

        var result = productsList.filter { product ->
            val matchesSearch = product.name.contains(currentSearchQuery, ignoreCase = true) ||
                    product.categoryName.contains(currentSearchQuery, ignoreCase = true) ||
                    product.brand.contains(currentSearchQuery, ignoreCase = true)

            val matchesCategory = selectedCategory == null || product.categoryName.equals(selectedCategory, ignoreCase = true)

            val finalPrice = if (product.offerPrice > 0) product.offerPrice else product.price
            val matchesPrice = finalPrice >= minPrice && finalPrice <= maxPrice

            matchesSearch && matchesCategory && matchesPrice
        }

        result = when (sortBy) {
            "Price: Low to High" -> result.sortedBy { if (it.offerPrice > 0) it.offerPrice else it.price }
            "Price: High to Low" -> result.sortedByDescending { if (it.offerPrice > 0) it.offerPrice else it.price }
            "Newest" -> result.sortedByDescending { it.id }
            else -> result
        }

        filteredList.clear()
        filteredList.addAll(result)
        adapter.notifyDataSetChanged()

        binding.tvResultsCount.text = "${filteredList.size} Results Found"
        binding.emptyState.visibility = if (filteredList.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun updateFilterChips() {
        binding.chipContainer.removeAllViews()

        selectedCategory?.let { category ->
            addFilterChip("Category: $category") {
                selectedCategory = null
                applyFiltersAndSort()
            }
        }

        if (minPrice > 0f || maxPrice < 10000f) {
            addFilterChip("Price: ₹${minPrice.toInt()} - ₹${maxPrice.toInt()}") {
                minPrice = 0f
                maxPrice = 10000f
                applyFiltersAndSort()
            }
        }

        if (sortBy != "Default") {
            addFilterChip("Sort: $sortBy") {
                sortBy = "Default"
                binding.tvSort.text = "SORT BY: DEFAULT ▾"
                applyFiltersAndSort()
            }
        }

        binding.filtersScroll.visibility = if (binding.chipContainer.childCount > 0) View.VISIBLE else View.GONE
    }

    private fun addFilterChip(text: String, onRemove: () -> Unit) {
        val chip = Chip(this).apply {
            this.text = text
            isCloseIconVisible = true
            setCloseIconResource(android.R.drawable.ic_menu_close_clear_cancel)

            setChipBackgroundColorResource(android.R.color.black)
            setTextColor(Color.WHITE)
            closeIconTint = ColorStateList.valueOf(Color.WHITE)
            chipStrokeWidth = 0f

            setOnCloseIconClickListener { onRemove() }
        }
        binding.chipContainer.addView(chip)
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

    private fun setupBottomNav() {
        binding.bottomNavigation.selectedItemId = R.id.nav_explore
        binding.bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> { startActivity(Intent(this, HomeActivity::class.java)); finish(); true }
                R.id.nav_explore -> true
                R.id.nav_wishlist -> { startActivity(Intent(this, WishlistActivity::class.java)); finish(); true }
                R.id.nav_profile -> { startActivity(Intent(this, ProfileActivity::class.java)); finish(); true }
                else -> false
            }
        }
    }

    inner class ExploreProductAdapter(private val list: List<Product>) : RecyclerView.Adapter<ExploreProductAdapter.VH>() {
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
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_product_home, parent, false)
            return VH(view)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = list[position]
            holder.tvName.text = item.name
            Glide.with(this@ExploreActivity).load(item.thumbnail).into(holder.iv)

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
                val intent = Intent(this@ExploreActivity, ProductDetailsActivity::class.java)
                intent.putExtra("PRODUCT_ID", item.id)
                startActivity(intent)
            }
        }

        override fun getItemCount() = list.size
    }
}
