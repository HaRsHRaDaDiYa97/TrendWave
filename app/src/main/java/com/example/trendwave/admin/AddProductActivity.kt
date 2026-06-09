package com.example.trendwave.admin

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.trendwave.R
import com.example.trendwave.common.model.Product
import com.example.trendwave.common.model.ProductVariant
import com.example.trendwave.databinding.ActivityAddProductBinding
import com.google.firebase.firestore.FirebaseFirestore
import java.io.ByteArrayOutputStream
import java.util.UUID

class AddProductActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAddProductBinding
    private val db = FirebaseFirestore.getInstance()
    private val categories = mutableListOf<Pair<String, String>>()
    
    private var thumbnailUri: Uri? = null
    private var thumbnailBase64: String? = null
    private val galleryUris = mutableListOf<Uri>()
    private val galleryBase64List = mutableListOf<String>()
    
    private val variantsList = mutableListOf<ProductVariant>()
    private lateinit var variantAdapter: VariantAdapter
    
    private lateinit var imageAdapter: ProductImagesAdapter
    
    private var existingProductId: String? = null
    private var currentRating: Float = 0f
    private var currentReviewCount: Int = 0

    private val thumbnailPicker = registerForActivityResult(ActivityResultContracts.GetContent()) {
        it?.let {
            thumbnailUri = it
            Glide.with(this).load(it).into(binding.ivThumbnailPreview)
            thumbnailBase64 = null
        }
    }

    private val galleryPicker = registerForActivityResult(ActivityResultContracts.GetMultipleContents()) {
        if (it.isNotEmpty()) {
            galleryUris.clear()
            galleryUris.addAll(it)
            galleryBase64List.clear()
            imageAdapter.notifyDataSetChanged()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddProductBinding.inflate(layoutInflater)
        setContentView(binding.root)

        existingProductId = intent.getStringExtra("PRODUCT_ID")

        binding.btnBack.setOnClickListener { finish() }
        if (existingProductId != null) {
            binding.toolbar.title = "" // Clear default title to avoid overlap with custom TextView if any
            // The custom TextView inside toolbar doesn't have an ID, but we can manage UI through existing binding
        }

        setupRecyclerViews()

        loadCategories {
            if (existingProductId != null) loadProductData(existingProductId!!)
        }

        binding.btnSelectThumbnail.setOnClickListener { thumbnailPicker.launch("image/*") }
        binding.btnSelectImages.setOnClickListener { galleryPicker.launch("image/*") }
        binding.btnAddVariant.setOnClickListener { showVariantDialog(null) }
        binding.btnAddProduct.setOnClickListener { validateAndProcess() }
    }

    private fun setupRecyclerViews() {
        // Variants
        variantAdapter = VariantAdapter(variantsList, 
            onEdit = { variant -> showVariantDialog(variant) },
            onDelete = { variant -> 
                variantsList.remove(variant)
                variantAdapter.notifyDataSetChanged()
            }
        )
        binding.rvVariants.layoutManager = LinearLayoutManager(this)
        binding.rvVariants.adapter = variantAdapter

        // Images
        imageAdapter = ProductImagesAdapter(galleryUris)
        binding.rvProductImages.adapter = imageAdapter
    }

    private fun loadCategories(onComplete: () -> Unit) {
        db.collection("categories").get().addOnSuccessListener { docs ->
            categories.clear()
            val names = mutableListOf<String>()
            for (doc in docs) {
                val catId = doc.id
                val catName = doc.getString("name") ?: ""
                categories.add(catId to catName)
                names.add(catName)
            }
            binding.categorySpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, names)
            onComplete()
        }
    }

    private fun loadProductData(id: String) {
        binding.adminProgressBar.visibility = View.VISIBLE
        db.collection("products").document(id).get().addOnSuccessListener { doc ->
            binding.adminProgressBar.visibility = View.GONE
            val product = doc.toObject(Product::class.java) ?: return@addOnSuccessListener
            
            binding.etProductName.setText(product.name)
            binding.etBrand.setText(product.brand)
            binding.etMRP.setText(product.price.toString())
            binding.etOfferPrice.setText(product.offerPrice.toString())
            binding.etSKU.setText(product.sku)
            binding.etStock.setText(product.stock.toString())
            binding.etMinStock.setText(product.minStock.toString())
            binding.etDescription.setText(product.description)
            
            binding.switchFeatured.isChecked = product.isFeatured
            binding.switchActive.isChecked = product.isActive
            
            currentRating = product.rating
            currentReviewCount = product.reviewCount
            
            thumbnailBase64 = product.thumbnail
            Glide.with(this).load(product.thumbnail).into(binding.ivThumbnailPreview)
            
            galleryBase64List.clear()
            galleryBase64List.addAll(product.images)
            
            variantsList.clear()
            variantsList.addAll(product.variants)
            variantAdapter.notifyDataSetChanged()
            
            val catIndex = categories.indexOfFirst { it.first == product.categoryId }
            if (catIndex != -1) binding.categorySpinner.setSelection(catIndex)
        }
    }

    private fun showVariantDialog(variant: ProductVariant?) {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_add_variant, null)
        val etSize = view.findViewById<EditText>(R.id.etVariantSize)
        val etColor = view.findViewById<EditText>(R.id.etVariantColor)
        val etPrice = view.findViewById<EditText>(R.id.etVariantPrice)
        val etStock = view.findViewById<EditText>(R.id.etVariantStock)
        val etSku = view.findViewById<EditText>(R.id.etVariantSku)

        variant?.let {
            etSize.setText(it.size)
            etColor.setText(it.color)
            etPrice.setText(it.price.toString())
            etStock.setText(it.stock.toString())
            etSku.setText(it.sku)
        }

        AlertDialog.Builder(this)
            .setTitle(if (variant == null) "Add Variant" else "Edit Variant")
            .setView(view)
            .setPositiveButton("Save") { _, _ ->
                val size = etSize.text.toString().trim()
                val color = etColor.text.toString().trim()
                val price = etPrice.text.toString().toDoubleOrNull() ?: 0.0
                val stock = etStock.text.toString().toIntOrNull() ?: 0
                val sku = etSku.text.toString().trim()

                if (size.isEmpty() || color.isEmpty() || price <= 0) {
                    Toast.makeText(this, "Size, Color and Price are required", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                val newVariant = ProductVariant(
                    variantId = variant?.variantId ?: UUID.randomUUID().toString(),
                    size = size,
                    color = color,
                    price = price,
                    stock = stock,
                    sku = sku
                )

                if (variant == null) {
                    variantsList.add(newVariant)
                } else {
                    val index = variantsList.indexOf(variant)
                    if (index != -1) variantsList[index] = newVariant
                }
                variantAdapter.notifyDataSetChanged()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun validateAndProcess() {
        val name = binding.etProductName.text.toString().trim()
        val price = binding.etMRP.text.toString().toDoubleOrNull() ?: 0.0

        if (name.isEmpty() || price <= 0) {
            Toast.makeText(this, "Valid name and price required", Toast.LENGTH_SHORT).show()
            return
        }

        binding.adminProgressBar.visibility = View.VISIBLE
        binding.btnAddProduct.isEnabled = false

        Thread {
            try {
                val finalThumb = if (thumbnailUri != null) uriToBase64(thumbnailUri!!) else thumbnailBase64 ?: ""
                val finalGallery = if (galleryUris.isNotEmpty()) galleryUris.map { uriToBase64(it) } else galleryBase64List

                runOnUiThread {
                    saveToFirestore(finalThumb, finalGallery)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    binding.adminProgressBar.visibility = View.GONE
                    binding.btnAddProduct.isEnabled = true
                    Toast.makeText(this, "Error processing images", Toast.LENGTH_SHORT).show()
                }
            }
        }.start()
    }

    private fun saveToFirestore(thumb: String, gallery: List<String>) {
        val id = existingProductId ?: db.collection("products").document().id
        val catPosition = binding.categorySpinner.selectedItemPosition
        
        if (catPosition == -1) {
            Toast.makeText(this, "Please select a category", Toast.LENGTH_SHORT).show()
            binding.adminProgressBar.visibility = View.GONE
            binding.btnAddProduct.isEnabled = true
            return
        }
        
        val cat = categories[catPosition]

        val product = Product(
            id = id,
            name = binding.etProductName.text.toString().trim(),
            brand = binding.etBrand.text.toString().trim(),
            price = binding.etMRP.text.toString().toDoubleOrNull() ?: 0.0,
            offerPrice = binding.etOfferPrice.text.toString().toDoubleOrNull() ?: 0.0,
            sku = binding.etSKU.text.toString().trim(),
            stock = binding.etStock.text.toString().toIntOrNull() ?: 0,
            minStock = binding.etMinStock.text.toString().toIntOrNull() ?: 0,
            description = binding.etDescription.text.toString().trim(),
            thumbnail = thumb,
            images = gallery,
            categoryId = cat.first,
            categoryName = cat.second,
            isFeatured = binding.switchFeatured.isChecked,
            isActive = binding.switchActive.isChecked,
            variants = variantsList.toList(),
            rating = currentRating,
            reviewCount = currentReviewCount,
            updatedAt = System.currentTimeMillis()
        )

        db.collection("products").document(id).set(product).addOnSuccessListener {
            Toast.makeText(this, "Product Saved", Toast.LENGTH_SHORT).show()
            finish()
        }.addOnFailureListener {
            binding.adminProgressBar.visibility = View.GONE
            binding.btnAddProduct.isEnabled = true
            Toast.makeText(this, "Save failed: ${it.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun uriToBase64(uri: Uri): String {
        val inputStream = contentResolver.openInputStream(uri)
        val bitmap = BitmapFactory.decodeStream(inputStream)
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 25, out)
        return "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    // ========== ADAPTERS ==========

    inner class VariantAdapter(
        private val list: List<ProductVariant>,
        private val onEdit: (ProductVariant) -> Unit,
        private val onDelete: (ProductVariant) -> Unit
    ) : RecyclerView.Adapter<VariantAdapter.VH>() {
        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val tvInfo = v.findViewById<TextView>(android.R.id.text1)
            val btnEdit = v.findViewById<ImageButton>(R.id.btnEditVariant)
            val btnDelete = v.findViewById<ImageButton>(R.id.btnDeleteVariant)
        }
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_variant_admin, parent, false)
            return VH(v)
        }
        override fun onBindViewHolder(holder: VH, position: Int) {
            val v = list[position]
            holder.tvInfo.text = "${v.size} / ${v.color} - ₹${v.price} (Stock: ${v.stock})"
            holder.btnEdit?.setOnClickListener { onEdit(v) }
            holder.btnDelete?.setOnClickListener { onDelete(v) }
            holder.itemView.setOnClickListener { onEdit(v) }
        }
        override fun getItemCount() = list.size
    }

    inner class ProductImagesAdapter(private val list: List<Uri>) : RecyclerView.Adapter<ProductImagesAdapter.VH>() {
        inner class VH(val iv: ImageView) : RecyclerView.ViewHolder(iv)
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val iv = ImageView(parent.context).apply { layoutParams = ViewGroup.LayoutParams(200, 200); scaleType = ImageView.ScaleType.CENTER_CROP }
            return VH(iv)
        }
        override fun onBindViewHolder(holder: VH, position: Int) {
            Glide.with(holder.itemView.context).load(list[position]).into(holder.iv)
        }
        override fun getItemCount() = list.size
    }
}