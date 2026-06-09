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
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.trendwave.R
import com.example.trendwave.common.model.Category
import com.example.trendwave.databinding.ActivityManageCategoriesBinding
import com.google.firebase.firestore.FirebaseFirestore
import java.io.ByteArrayOutputStream
import java.util.UUID

class ManageCategoriesActivity : AppCompatActivity() {

    private lateinit var binding: ActivityManageCategoriesBinding
    private val db = FirebaseFirestore.getInstance()
    private val categoriesList = mutableListOf<Category>()
    private lateinit var adapter: CategoryAdapter
    
    private var selectedImageUri: Uri? = null
    private var ivPreview: ImageView? = null
    private var progressDialog: AlertDialog? = null

    private val imagePickerLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            selectedImageUri = result.data?.data
            ivPreview?.let {
                Glide.with(this).load(selectedImageUri).into(it)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityManageCategoriesBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        setupRecyclerView()
        fetchCategories()

        binding.fabAddCategory.setOnClickListener {
            showCategoryDialog(null)
        }
    }

    private fun setupToolbar() {
        binding.btnBack.setOnClickListener { finish() }
    }

    private fun setupRecyclerView() {
        adapter = CategoryAdapter(categoriesList, 
            onEditClick = { category -> showCategoryDialog(category) },
            onDeleteClick = { category -> confirmDelete(category) }
        )
        binding.categoriesRecyclerView.layoutManager = LinearLayoutManager(this)
        binding.categoriesRecyclerView.adapter = adapter
    }

    private fun fetchCategories() {
        db.collection("categories").addSnapshotListener { snapshots, e ->
            if (e != null) {
                Toast.makeText(this, "Error fetching categories", Toast.LENGTH_SHORT).show()
                return@addSnapshotListener
            }
            if (snapshots != null) {
                categoriesList.clear()
                for (doc in snapshots) {
                    val category = doc.toObject(Category::class.java)
                    categoriesList.add(category)
                }
                adapter.notifyDataSetChanged()
            }
        }
    }

    private fun showCategoryDialog(category: Category?) {
        val builder = AlertDialog.Builder(this)
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_add_category, null)
        val etName = view.findViewById<EditText>(R.id.etDialogCategoryName)
        ivPreview = view.findViewById(R.id.ivCategoryPreview)
        val btnSelect = view.findViewById<Button>(R.id.btnSelectCategoryImage)

        selectedImageUri = null
        if (category != null) {
            etName.setText(category.name)
            Glide.with(this).load(category.image).into(ivPreview!!)
        }

        btnSelect.setOnClickListener {
            val intent = Intent(Intent.ACTION_GET_CONTENT).apply { type = "image/*" }
            imagePickerLauncher.launch(intent)
        }

        builder.setView(view)
            .setTitle(if (category == null) "Add Category" else "Edit Category")
            .setPositiveButton(if (category == null) "Add" else "Update", null)
            .setNegativeButton("Cancel", null)

        val dialog = builder.create()
        dialog.show()

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val name = etName.text.toString().trim()
            if (name.isEmpty()) {
                Toast.makeText(this, "Enter name", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (category == null && selectedImageUri == null) {
                Toast.makeText(this, "Select image", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            dialog.dismiss()
            processAndSave(category, name)
        }
    }

    private fun processAndSave(oldCategory: Category?, name: String) {
        showLoading("Saving...")
        Thread {
            try {
                val imageStr = if (selectedImageUri != null) {
                    uriToBase64(selectedImageUri!!)
                } else {
                    oldCategory?.image ?: ""
                }

                runOnUiThread {
                    val id = oldCategory?.id ?: db.collection("categories").document().id
                    val category = Category(id = id, name = name, image = imageStr)

                    db.collection("categories").document(id).set(category)
                        .addOnSuccessListener {
                            hideLoading()
                            Toast.makeText(this, "Saved successfully", Toast.LENGTH_SHORT).show()
                        }
                        .addOnFailureListener {
                            hideLoading()
                            Toast.makeText(this, "Error: ${it.message}", Toast.LENGTH_SHORT).show()
                        }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    hideLoading()
                    Toast.makeText(this, "Conversion failed", Toast.LENGTH_SHORT).show()
                }
            }
        }.start()
    }

    private fun confirmDelete(category: Category) {
        AlertDialog.Builder(this)
            .setTitle("Delete Category")
            .setMessage("Are you sure you want to delete '${category.name}'?")
            .setPositiveButton("Delete") { _, _ ->
                db.collection("categories").document(category.id).delete()
                    .addOnSuccessListener { Toast.makeText(this, "Deleted", Toast.LENGTH_SHORT).show() }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun uriToBase64(uri: Uri): String {
        val inputStream = contentResolver.openInputStream(uri)
        val bitmap = BitmapFactory.decodeStream(inputStream)
        val outputStream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 25, outputStream)
        val byteArray = outputStream.toByteArray()
        return "data:image/jpeg;base64," + Base64.encodeToString(byteArray, Base64.NO_WRAP)
    }

    private fun showLoading(msg: String) {
        val pb = ProgressBar(this).apply { setPadding(40, 40, 40, 40) }
        progressDialog = AlertDialog.Builder(this).setView(pb).setMessage(msg).setCancelable(false).show()
    }

    private fun hideLoading() { progressDialog?.dismiss() }

    inner class CategoryAdapter(
        private val list: List<Category>,
        private val onEditClick: (Category) -> Unit,
        private val onDeleteClick: (Category) -> Unit
    ) : RecyclerView.Adapter<CategoryAdapter.VH>() {

        inner class VH(view: View) : RecyclerView.ViewHolder(view) {
            val iv = view.findViewById<ImageView>(R.id.ivCategory)
            val tv = view.findViewById<TextView>(R.id.tvCategoryName)
            val btnEdit = view.findViewById<View>(R.id.btnEdit)
            val btnDelete = view.findViewById<View>(R.id.btnDelete)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_category_admin, parent, false)
            return VH(view)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val category = list[position]
            holder.tv.text = category.name
            Glide.with(holder.itemView.context).load(category.image).into(holder.iv)
            holder.btnEdit.setOnClickListener { onEditClick(category) }
            holder.btnDelete.setOnClickListener { onDeleteClick(category) }
        }

        override fun getItemCount() = list.size
    }
}