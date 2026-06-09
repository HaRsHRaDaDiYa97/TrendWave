package com.example.trendwave.admin

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.RatingBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.trendwave.R
import com.example.trendwave.common.model.Review
import com.example.trendwave.common.model.Product
import com.example.trendwave.databinding.ActivityManageReviewsBinding
import com.google.android.material.button.MaterialButton
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.text.SimpleDateFormat
import java.util.*

class ManageReviewsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityManageReviewsBinding
    private val db = FirebaseFirestore.getInstance()
    private val reviewList = mutableListOf<AdminReviewItem>()
    private lateinit var adapter: ReviewAdapter
    private val productCache = mutableMapOf<String, Product>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityManageReviewsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        setupRecyclerView()
        loadAllReviews()
    }

    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener { finish() }
    }

    private fun setupRecyclerView() {
        adapter = ReviewAdapter(reviewList) { item ->
            showDeleteConfirmation(item)
        }
        binding.rvReviews.layoutManager = LinearLayoutManager(this)
        binding.rvReviews.adapter = adapter
    }

    private fun loadAllReviews() {
        binding.progressBar.visibility = View.VISIBLE
        // Temporarily removed .orderBy() to avoid the "Missing Index" error.
        // We will sort the list locally in Kotlin instead.
        db.collectionGroup("reviews")
            .get()
            .addOnSuccessListener { querySnapshot ->
                binding.progressBar.visibility = View.GONE
                reviewList.clear()
                for (doc in querySnapshot.documents) {
                    val review = doc.toObject(Review::class.java)?.copy(id = doc.id)
                    if (review != null) {
                        val productId = doc.reference.parent.parent?.id ?: ""
                        reviewList.add(AdminReviewItem(review, productId))
                    }
                }
                
                // Sort locally by timestamp descending
                reviewList.sortByDescending { it.review.timestamp }
                
                adapter.notifyDataSetChanged()
                binding.tvEmpty.visibility = if (reviewList.isEmpty()) View.VISIBLE else View.GONE
                
                fetchMissingProductDetails()
            }
            .addOnFailureListener { e ->
                binding.progressBar.visibility = View.GONE
                Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun fetchMissingProductDetails() {
        val uniqueProductIds = reviewList.map { it.productId }.distinct().filter { !productCache.containsKey(it) }
        
        uniqueProductIds.forEach { pid ->
            db.collection("products").document(pid).get()
                .addOnSuccessListener { doc ->
                    val product = doc.toObject(Product::class.java)
                    if (product != null) {
                        productCache[pid] = product
                        adapter.notifyDataSetChanged()
                    }
                }
        }
    }

    private fun showDeleteConfirmation(item: AdminReviewItem) {
        AlertDialog.Builder(this)
            .setTitle("Delete Review")
            .setMessage("Are you sure you want to delete this review from ${item.review.username}?")
            .setPositiveButton("Delete") { _, _ ->
                deleteReview(item)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun deleteReview(item: AdminReviewItem) {
        db.collection("products").document(item.productId)
            .collection("reviews").document(item.review.id)
            .delete()
            .addOnSuccessListener {
                val index = reviewList.indexOf(item)
                if (index != -1) {
                    reviewList.removeAt(index)
                    adapter.notifyItemRemoved(index)
                }
                Toast.makeText(this, "Review deleted", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener {
                Toast.makeText(this, "Failed: ${it.message}", Toast.LENGTH_SHORT).show()
            }
    }

    data class AdminReviewItem(val review: Review, val productId: String)

    inner class ReviewAdapter(
        private val list: List<AdminReviewItem>,
        private val onDelete: (AdminReviewItem) -> Unit
    ) : RecyclerView.Adapter<ReviewAdapter.VH>() {

        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val ivProduct: ImageView = v.findViewById(R.id.ivAdminReviewProduct)
            val userName: TextView = v.findViewById(R.id.tvAdminReviewUser)
            val productName: TextView = v.findViewById(R.id.tvAdminReviewProduct)
            val ratingBar: RatingBar = v.findViewById(R.id.rbAdminReview)
            val tvDate: TextView = v.findViewById(R.id.tvAdminReviewDate)
            val comment: TextView = v.findViewById(R.id.tvAdminReviewComment)
            val btnDelete: MaterialButton = v.findViewById(R.id.btnDeleteReview)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            return VH(LayoutInflater.from(parent.context).inflate(R.layout.item_admin_review, parent, false))
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = list[position]
            holder.userName.text = item.review.username
            holder.ratingBar.rating = item.review.rating
            holder.comment.text = item.review.comment
            
            val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
            holder.tvDate.text = item.review.timestamp.toDate().let { sdf.format(it) }

            val product = productCache[item.productId]
            if (product != null) {
                holder.productName.text = product.name
                Glide.with(holder.itemView.context)
                    .load(product.thumbnail)
                    .placeholder(R.drawable.ic_shopping_bag)
                    .into(holder.ivProduct)
            } else {
                holder.productName.text = "Loading product..."
                holder.ivProduct.setImageResource(R.drawable.ic_shopping_bag)
            }

            holder.btnDelete.setOnClickListener { onDelete(item) }
        }

        override fun getItemCount() = list.size
    }
}
