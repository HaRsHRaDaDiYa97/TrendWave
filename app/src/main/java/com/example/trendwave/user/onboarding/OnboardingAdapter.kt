package com.example.trendwave.user.onboarding

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.recyclerview.widget.RecyclerView
import com.example.trendwave.R

class OnboardingAdapter(private val items: List<OnboardingItem>) :
    RecyclerView.Adapter<OnboardingAdapter.OnboardingViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): OnboardingViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_onboarding_page, parent, false)
        return OnboardingViewHolder(view)
    }

    override fun onBindViewHolder(holder: OnboardingViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    class OnboardingViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val container: ConstraintLayout = view.findViewById(R.id.pageContainer)
        private val image: ImageView = view.findViewById(R.id.onboardingImage)
        private val title: TextView = view.findViewById(R.id.titleText)
        private val desc: TextView = view.findViewById(R.id.descText)

        fun bind(item: OnboardingItem) {
            image.setImageResource(item.imageRes)
            title.text = item.title
            title.setTextColor(Color.parseColor(item.titleColor))
            desc.text = item.description
            desc.setTextColor(Color.parseColor(item.descColor))
            container.setBackgroundColor(Color.parseColor(item.backgroundColor))
        }
    }
}