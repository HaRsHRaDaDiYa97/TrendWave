package com.example.trendwave.user.explore

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import com.example.trendwave.databinding.ActivityFilterBinding
import com.google.android.material.chip.Chip
import com.google.firebase.firestore.FirebaseFirestore

class FilterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityFilterBinding
    private val db = FirebaseFirestore.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFilterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // 1. Get current states from Intent
        val currentCategory = intent.getStringExtra("SELECTED_CATEGORY")
        val currentMin = intent.getFloatExtra("MIN_PRICE", 0f)
        val currentMax = intent.getFloatExtra("MAX_PRICE", 2000f)
        val currentSort = intent.getStringExtra("SORT_BY") ?: "Default"

        // 2. Load Categories from Admin Database
        loadCategoriesFromFirestore(currentCategory)

        // 3. Setup other UI (Price/Sort)
        setupPriceAndSortUI(currentMin, currentMax, currentSort)

        binding.btnClose.setOnClickListener { finish() }

        binding.btnReset.setOnClickListener {
            binding.cgCategories.clearCheck()
            binding.cgSort.check(binding.chipDefault.id)
            binding.priceRangeSlider.setValues(0f, 2000f)
        }

        binding.priceRangeSlider.addOnChangeListener { slider, _, _ ->
            binding.tvMinPrice.text = "₹${slider.values[0].toInt()}"
            binding.tvMaxPrice.text = "₹${slider.values[1].toInt()}"
        }

        binding.btnApply.setOnClickListener {
            val selectedCatId = binding.cgCategories.checkedChipId
            val category = if (selectedCatId != View.NO_ID) {
                findViewById<Chip>(selectedCatId).text.toString()
            } else null

            val selectedSortId = binding.cgSort.checkedChipId
            val sortBy = if (selectedSortId != View.NO_ID) {
                findViewById<Chip>(selectedSortId).text.toString()
            } else "Default"

            val resultIntent = Intent().apply {
                putExtra("CATEGORY", category)
                putExtra("MIN_PRICE", binding.priceRangeSlider.values[0])
                putExtra("MAX_PRICE", binding.priceRangeSlider.values[1])
                putExtra("SORT_BY", sortBy)
            }
            setResult(RESULT_OK, resultIntent)
            finish()
        }
    }

    private fun loadCategoriesFromFirestore(selectedCat: String?) {
        db.collection("categories").get().addOnSuccessListener { documents ->
            binding.cgCategories.removeAllViews()
            for (doc in documents) {
                // Use 'name' to match the Category model used in ManageCategoriesActivity
                val catName = doc.getString("name") ?: continue

                val chip = Chip(this).apply {
                    text = catName
                    isCheckable = true
                    id = View.generateViewId() // Required for singleSelection to work

                    // Style your chips so they are visible
                    setChipBackgroundColorResource(com.example.trendwave.R.color.chip_background_selector)

                    // If the activity was opened with this category, check it
                    if (catName == selectedCat) {
                        isChecked = true
                    }
                }
                binding.cgCategories.addView(chip)
            }
        }
    }

    private fun setupPriceAndSortUI(min: Float, max: Float, sort: String) {
        binding.priceRangeSlider.setValues(min, max)
        binding.tvMinPrice.text = "₹${min.toInt()}"
        binding.tvMaxPrice.text = "₹${max.toInt()}"

        // Set Sort Choice
        for (i in 0 until binding.cgSort.childCount) {
            val chip = binding.cgSort.getChildAt(i) as? Chip
            if (chip?.text == sort) chip.isChecked = true
        }
    }
}