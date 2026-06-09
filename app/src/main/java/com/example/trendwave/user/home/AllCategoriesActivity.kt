package com.example.trendwave.user.home

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.trendwave.R
import com.example.trendwave.common.model.Category
import com.example.trendwave.databinding.ActivityAllCategoriesBinding
import com.example.trendwave.user.explore.ExploreActivity
import com.google.firebase.firestore.FirebaseFirestore

class AllCategoriesActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAllCategoriesBinding
    private val db = FirebaseFirestore.getInstance()
    private val categoriesList = mutableListOf<Category>()
    private var filteredList = mutableListOf<Category>()
    private lateinit var adapter: AllCategoriesAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAllCategoriesBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupUI()
        fetchAllCategories()
    }

    private fun setupUI() {
        binding.btnBack.setOnClickListener { finish() }
        
        adapter = AllCategoriesAdapter(filteredList)
        binding.rvAllCategories.layoutManager = GridLayoutManager(this, 3)
        binding.rvAllCategories.adapter = adapter

        binding.etSearchCategory.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                filterCategories(s.toString())
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    private fun filterCategories(query: String) {
        val lowercaseQuery = query.lowercase().trim()
        filteredList.clear()
        if (lowercaseQuery.isEmpty()) {
            filteredList.addAll(categoriesList)
        } else {
            for (category in categoriesList) {
                if (category.name.lowercase().contains(lowercaseQuery)) {
                    filteredList.add(category)
                }
            }
        }
        adapter.notifyDataSetChanged()
        
        binding.emptyState.visibility = if (filteredList.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun fetchAllCategories() {
        binding.progressBar.visibility = View.VISIBLE
        db.collection("categories")
            .get()
            .addOnSuccessListener { docs ->
                binding.progressBar.visibility = View.GONE
                categoriesList.clear()
                categoriesList.addAll(docs.toObjects(Category::class.java))
                
                filteredList.clear()
                filteredList.addAll(categoriesList)
                adapter.notifyDataSetChanged()
                
                binding.emptyState.visibility = if (filteredList.isEmpty()) View.VISIBLE else View.GONE
            }
            .addOnFailureListener {
                binding.progressBar.visibility = View.GONE
                Toast.makeText(this, "Failed to load categories", Toast.LENGTH_SHORT).show()
            }
    }

    inner class AllCategoriesAdapter(private val list: List<Category>) : 
        RecyclerView.Adapter<AllCategoriesAdapter.VH>() {
        
        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val iv: ImageView = v.findViewById(R.id.ivCategory)
            val tv: TextView = v.findViewById(R.id.tvCategoryName)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_category_home, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = list[position]
            holder.tv.text = item.name
            Glide.with(this@AllCategoriesActivity)
                .load(item.image)
                .placeholder(R.drawable.ic_explore)
                .into(holder.iv)
            
            holder.itemView.setOnClickListener {
                val intent = Intent(this@AllCategoriesActivity, ExploreActivity::class.java)
                intent.putExtra("SELECTED_CATEGORY", item.name)
                startActivity(intent)
            }
        }

        override fun getItemCount() = list.size
    }
}
