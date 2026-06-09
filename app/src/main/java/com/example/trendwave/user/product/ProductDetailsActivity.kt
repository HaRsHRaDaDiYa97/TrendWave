package com.example.trendwave.user.product

import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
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
import com.example.trendwave.common.model.Product
import com.example.trendwave.common.model.ProductVariant
import com.example.trendwave.common.model.Review
import com.example.trendwave.common.model.CartItem
import com.example.trendwave.databinding.ActivityProductDetailsBinding
import com.example.trendwave.user.cart.CartActivity
import com.example.trendwave.user.checkout.CheckoutActivity
import com.google.android.material.card.MaterialCardView
import com.google.android.material.tabs.TabLayoutMediator
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query

class ProductDetailsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProductDetailsBinding
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private var isWishlisted = false
    private var isInCart = false
    private lateinit var currentProduct: Product
    private var selectedVariant: ProductVariant? = null

    private lateinit var reviewAdapter: ReviewAdapter
    private val reviewList = mutableListOf<Review>()
    
    private lateinit var variantAdapter: VariantSelectionAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProductDetailsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val productId = intent.getStringExtra("PRODUCT_ID") ?: return finish()

        binding.toolbar.setNavigationOnClickListener { finish() }

        setupReviewSection(productId)
        setupVariantSection()
        fetchProductDetails(productId)
        checkWishlistStatus(productId)
        checkCartStatus()
        listenForReviews(productId)

        binding.btnWishlist.setOnClickListener { toggleWishlist() }

        binding.btnAddToCart.setOnClickListener {
            if (isInCart) startActivity(Intent(this, CartActivity::class.java))
            else addToCart()
        }

        binding.btnCheckout.setOnClickListener {
            if (currentProduct.variants.isNotEmpty() && selectedVariant == null) {
                Toast.makeText(this, "Please select a variant", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val intent = Intent(this, CheckoutActivity::class.java)
            intent.putExtra("PRODUCT_ID", currentProduct.id)
            selectedVariant?.let { intent.putExtra("VARIANT_ID", it.variantId) }
            startActivity(intent)
        }

        binding.btnSubmitReview.setOnClickListener {
            submitReview(productId)
        }
    }

    private fun setupReviewSection(productId: String) {
        reviewAdapter = ReviewAdapter(reviewList, auth.currentUser?.uid) { review ->
            deleteReview(productId, review.id)
        }
        binding.rvReviews.layoutManager = LinearLayoutManager(this)
        binding.rvReviews.adapter = reviewAdapter
    }
    
    private fun setupVariantSection() {
        variantAdapter = VariantSelectionAdapter { variant ->
            selectedVariant = variant
            updatePriceAndStockUI()
            checkCartStatus() // Re-check cart status for this specific variant
        }
        binding.rvVariantSelection.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        binding.rvVariantSelection.adapter = variantAdapter
    }

    private fun updatePriceAndStockUI() {
        if (!::currentProduct.isInitialized) return

        val price = selectedVariant?.price ?: currentProduct.price
        val stock = selectedVariant?.stock ?: currentProduct.stock
        val offerPrice = if (selectedVariant != null) 0.0 else currentProduct.offerPrice

        // Pricing
        if (offerPrice > 0 && offerPrice < price) {
            binding.tvPrice.text = "₹${offerPrice.toInt()}"
            binding.tvOldPrice.text = "₹${price.toInt()}"
            binding.tvOldPrice.paintFlags = binding.tvOldPrice.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            binding.tvOldPrice.visibility = View.VISIBLE
        } else {
            binding.tvPrice.text = "₹${price.toInt()}"
            binding.tvOldPrice.visibility = View.GONE
        }

        // Stock status
        if (stock <= 0) {
            binding.tvStockBadgeDetail.visibility = View.VISIBLE
            binding.tvStockBadgeDetail.text = "OUT OF STOCK"
        } else {
            binding.tvStockBadgeDetail.visibility = View.GONE
        }
        
        updateCartButtonUI(stock)
    }

    private fun listenForReviews(productId: String) {
        db.collection("products").document(productId).collection("reviews")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, e ->
                if (e != null) return@addSnapshotListener

                if (snapshot != null) {
                    reviewList.clear()
                    var totalRating = 0f
                    for (doc in snapshot.documents) {
                        val review = doc.toObject(Review::class.java)?.copy(id = doc.id)
                        review?.let { 
                            reviewList.add(it) 
                            totalRating += it.rating
                        }
                    }
                    reviewAdapter.notifyDataSetChanged()
                    
                    if (reviewList.isNotEmpty()) {
                        val avgRating = totalRating / reviewList.size
                        updateProductRating(productId, avgRating, reviewList.size)
                        
                        // Update UI immediately for ratings
                        binding.rbAverage.rating = avgRating
                        binding.tvAverageRating.text = String.format("%.1f", avgRating)
                        binding.tvDetailReviewCount.text = "(${reviewList.size} Reviews)"
                    } else {
                        binding.rbAverage.rating = 0f
                        binding.tvAverageRating.text = "0.0"
                        binding.tvDetailReviewCount.text = "(0 Reviews)"
                    }
                }
            }
    }

    private fun updateProductRating(productId: String, avgRating: Float, count: Int) {
        db.collection("products").document(productId)
            .update(mapOf(
                "rating" to avgRating,
                "reviewCount" to count
            ))
    }

    private fun submitReview(productId: String) {
        val user = auth.currentUser
        val commentText = binding.etReview.text.toString().trim()
        val userRating = binding.rbUserRating.rating

        if (user == null) {
            Toast.makeText(this, "Please login to write a review", Toast.LENGTH_SHORT).show()
            return
        }

        if (userRating == 0f) {
            Toast.makeText(this, "Please select at least 1 star", Toast.LENGTH_SHORT).show()
            return
        }

        if (commentText.isEmpty()) {
            Toast.makeText(this, "Please write a comment", Toast.LENGTH_SHORT).show()
            return
        }

        val newReview = Review(
            userId = user.uid,
            username = user.displayName ?: "User",
            rating = userRating,
            comment = commentText,
            timestamp = Timestamp.now()
        )

        db.collection("products").document(productId).collection("reviews")
            .add(newReview)
            .addOnSuccessListener {
                binding.etReview.setText("")
                binding.rbUserRating.rating = 0f
                Toast.makeText(this, "Review posted successfully!", Toast.LENGTH_SHORT).show()
            }
    }

    private fun deleteReview(productId: String, reviewId: String) {
        db.collection("products").document(productId).collection("reviews")
            .document(reviewId)
            .delete()
            .addOnSuccessListener {
                Toast.makeText(this, "Review deleted", Toast.LENGTH_SHORT).show()
            }
    }

    private fun fetchProductDetails(id: String) {
        db.collection("products").document(id).addSnapshotListener { doc, _ ->
            if (doc != null && doc.exists()) {
                currentProduct = doc.toObject(Product::class.java) ?: return@addSnapshotListener
                displayProduct(currentProduct)
            }
        }
    }

    private fun checkWishlistStatus(productId: String) {
        val userId = auth.currentUser?.uid ?: return
        db.collection("users").document(userId).collection("wishlist")
            .document(productId)
            .addSnapshotListener { doc, _ ->
                isWishlisted = doc?.exists() == true
                updateWishlistUI()
            }
    }

    private fun checkCartStatus() {
        val userId = auth.currentUser?.uid ?: return
        if (!::currentProduct.isInitialized) return
        
        val cartItemId = if (selectedVariant != null) "${currentProduct.id}_${selectedVariant!!.variantId}" else currentProduct.id
        
        db.collection("users").document(userId).collection("cart").document(cartItemId)
            .addSnapshotListener { doc, _ ->
                isInCart = doc?.exists() == true
                val stock = selectedVariant?.stock ?: currentProduct.stock
                updateCartButtonUI(stock)
            }
    }

    private fun updateCartButtonUI(stock: Int) {
        if (!::currentProduct.isInitialized) return
        
        if (stock <= 0) {
            binding.btnAddToCart.text = "OUT OF STOCK"
            binding.btnAddToCart.isEnabled = false
            binding.btnAddToCart.setBackgroundColor(Color.LTGRAY)
            binding.btnCheckout.isEnabled = false
            binding.btnCheckout.setBackgroundColor(Color.LTGRAY)
            return
        }

        binding.btnAddToCart.isEnabled = true
        binding.btnCheckout.isEnabled = true
        binding.btnCheckout.setBackgroundColor(Color.parseColor("#0F172A"))

        if (isInCart) {
            binding.btnAddToCart.text = "GO TO CART"
            binding.btnAddToCart.setBackgroundColor(Color.parseColor("#10B981"))
            binding.btnAddToCart.setTextColor(Color.WHITE)
            binding.btnAddToCart.setStrokeColorResource(android.R.color.transparent)
        } else {
            binding.btnAddToCart.text = "ADD TO CART"
            binding.btnAddToCart.setBackgroundColor(Color.TRANSPARENT)
            binding.btnAddToCart.setTextColor(Color.parseColor("#0F172A"))
            binding.btnAddToCart.setStrokeColorResource(android.R.color.black)
        }
    }

    private fun toggleWishlist() {
        val userId = auth.currentUser?.uid ?: return
        if (!::currentProduct.isInitialized) return
        val docRef = db.collection("users").document(userId).collection("wishlist").document(currentProduct.id)
        if (isWishlisted) docRef.delete() else docRef.set(mapOf("addedAt" to System.currentTimeMillis()))
    }

    private fun updateWishlistUI() {
        if (isWishlisted) {
            binding.btnWishlist.setImageResource(R.drawable.ic_heart)
            binding.btnWishlist.setColorFilter(Color.RED)
        } else {
            binding.btnWishlist.setImageResource(R.drawable.ic_heart_outline)
            binding.btnWishlist.setColorFilter(Color.parseColor("#0F172A"))
        }
    }

    private fun addToCart() {
        val userId = auth.currentUser?.uid ?: return
        if (!::currentProduct.isInitialized) return
        
        val stock = selectedVariant?.stock ?: currentProduct.stock
        if (stock <= 0) {
            Toast.makeText(this, "Product out of stock", Toast.LENGTH_SHORT).show()
            return
        }
        
        if (currentProduct.variants.isNotEmpty() && selectedVariant == null) {
            Toast.makeText(this, "Please select a variant", Toast.LENGTH_SHORT).show()
            return
        }

        val cartItemId = if (selectedVariant != null) "${currentProduct.id}_${selectedVariant!!.variantId}" else currentProduct.id
        val cartRef = db.collection("users").document(userId).collection("cart").document(cartItemId)
        
        val cartItem = CartItem(
            productId = currentProduct.id,
            variantId = selectedVariant?.variantId,
            productName = currentProduct.name + (selectedVariant?.let { " (${it.size}/${it.color})" } ?: ""),
            quantity = 1,
            price = selectedVariant?.price ?: (if (currentProduct.offerPrice > 0) currentProduct.offerPrice else currentProduct.price),
            imageUrl = currentProduct.thumbnail
        )
        cartRef.set(cartItem).addOnSuccessListener {
            Toast.makeText(this, "Added to cart", Toast.LENGTH_SHORT).show()
        }
    }

    private fun displayProduct(product: Product) {
        binding.tvProductName.text = product.name
        binding.tvBrand.text = product.brand
        binding.tvDescription.text = product.description

        // Variants
        if (product.variants.isNotEmpty()) {
            binding.layoutVariants.visibility = View.VISIBLE
            variantAdapter.setVariants(product.variants)
        } else {
            binding.layoutVariants.visibility = View.GONE
        }

        updatePriceAndStockUI()
        checkCartStatus()

        // Rating
        binding.rbAverage.rating = product.rating
        binding.tvAverageRating.text = String.format("%.1f", product.rating)
        binding.tvDetailReviewCount.text = "(${product.reviewCount} Reviews)"

        val images = product.images.ifEmpty { listOf(product.thumbnail) }
        binding.ivProductSlider.adapter = ImageSliderAdapter(images)
        TabLayoutMediator(binding.sliderIndicator, binding.ivProductSlider) { _, _ -> }.attach()
    }

    inner class ImageSliderAdapter(private val images: List<String>) : RecyclerView.Adapter<ImageSliderAdapter.VH>() {
        inner class VH(val iv: ImageView) : RecyclerView.ViewHolder(iv)
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val iv = ImageView(parent.context).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            return VH(iv)
        }
        override fun onBindViewHolder(holder: VH, position: Int) {
            Glide.with(holder.itemView.context).load(images[position]).into(holder.iv)
        }
        override fun getItemCount() = images.size
    }

    inner class VariantSelectionAdapter(private val onVariantSelected: (ProductVariant) -> Unit) : 
        RecyclerView.Adapter<VariantSelectionAdapter.VariantVH>() {
        
        private var variants: List<ProductVariant> = emptyList()
        private var selectedPosition = -1

        fun setVariants(newVariants: List<ProductVariant>) {
            this.variants = newVariants
            notifyDataSetChanged()
        }

        inner class VariantVH(view: View) : RecyclerView.ViewHolder(view) {
            val card = view.findViewById<MaterialCardView>(R.id.cardVariant)
            val tvSize = view.findViewById<TextView>(R.id.tvVariantSize)
            val tvColor = view.findViewById<TextView>(R.id.tvVariantColor)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VariantVH {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_variant_selection, parent, false)
            return VariantVH(view)
        }

        override fun onBindViewHolder(holder: VariantVH, position: Int) {
            val variant = variants[position]
            holder.tvSize.text = variant.size
            holder.tvColor.text = variant.color

            val isSelected = selectedPosition == position
            holder.card.strokeColor = if (isSelected) Color.parseColor("#0F172A") else Color.parseColor("#E2E8F0")
            holder.card.strokeWidth = if (isSelected) 4 else 2
            
            holder.itemView.setOnClickListener {
                val previousSelected = selectedPosition
                selectedPosition = holder.adapterPosition
                notifyItemChanged(previousSelected)
                notifyItemChanged(selectedPosition)
                onVariantSelected(variant)
            }
        }

        override fun getItemCount() = variants.size
    }
}
