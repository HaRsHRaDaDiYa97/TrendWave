package com.example.trendwave.user.product

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.RatingBar
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.trendwave.R
import com.example.trendwave.common.model.Review
import java.text.SimpleDateFormat
import java.util.Locale

class ReviewAdapter(
    private val reviews: List<Review>,
    private val currentUserId: String?,
    private val onDeleteClick: (Review) -> Unit
) : RecyclerView.Adapter<ReviewAdapter.ReviewViewHolder>() {

    inner class ReviewViewHolder(val view: View) : RecyclerView.ViewHolder(view) {
        private val name: TextView = view.findViewById(R.id.tvReviewUserName)
        private val date: TextView = view.findViewById(R.id.tvReviewDate)
        private val text: TextView = view.findViewById(R.id.tvReviewText)
        private val deleteBtn: ImageButton = view.findViewById(R.id.btnDeleteReview)
        private val ratingBar: RatingBar = view.findViewById(R.id.reviewRatingBar)

        fun bind(review: Review) {
            name.text = review.username
            text.text = review.comment
            ratingBar.rating = review.rating

            val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
            date.text = sdf.format(review.timestamp.toDate())

            // Logic: Only show delete button if current user ID matches review creator ID
            if (currentUserId != null && review.userId == currentUserId) {
                // In ReviewAdapter bind function
                deleteBtn.visibility = if (review.userId == currentUserId) View.VISIBLE else View.GONE
                deleteBtn.setOnClickListener { onDeleteClick(review) }
            } else {
                deleteBtn.visibility = View.GONE
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ReviewViewHolder {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_review, parent, false)
        return ReviewViewHolder(v)
    }

    override fun onBindViewHolder(holder: ReviewViewHolder, position: Int) {
        holder.bind(reviews[position])
    }

    override fun getItemCount() = reviews.size
}