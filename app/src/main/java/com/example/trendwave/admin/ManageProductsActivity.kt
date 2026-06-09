package com.example.trendwave.admin

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.trendwave.R
import com.example.trendwave.common.model.Product
import com.example.trendwave.databinding.ActivityManageProductsBinding
import com.google.firebase.firestore.FirebaseFirestore

class ManageProductsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityManageProductsBinding
    private val db = FirebaseFirestore.getInstance()
    private val productsList = mutableListOf<Product>()
    private lateinit var adapter: ProductAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityManageProductsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        setupRecyclerView()
        fetchProducts()

        binding.fabAddProduct.setOnClickListener {
            startActivity(Intent(this, AddProductActivity::class.java))
        }
    }

    private fun setupToolbar() {
        binding.btnBack.setOnClickListener { finish() }
    }

    private fun setupRecyclerView() {
        adapter = ProductAdapter(productsList,
            onEditClick = { product -> 
                val intent = Intent(this, AddProductActivity::class.java)
                intent.putExtra("PRODUCT_ID", product.id)
                startActivity(intent)
            },
            onDeleteClick = { product -> confirmDelete(product) }
        )
        binding.productsRecyclerView.layoutManager = LinearLayoutManager(this)
        binding.productsRecyclerView.adapter = adapter
    }

    private fun fetchProducts() {
        db.collection("products").addSnapshotListener { snapshots, e ->
            if (e != null) {
                Toast.makeText(this, "Error fetching products", Toast.LENGTH_SHORT).show()
                return@addSnapshotListener
            }
            if (snapshots != null) {
                productsList.clear()
                for (doc in snapshots) {
                    val product = doc.toObject(Product::class.java)
                    productsList.add(product)
                }
                adapter.notifyDataSetChanged()
            }
        }
    }

    private fun confirmDelete(product: Product) {
        AlertDialog.Builder(this)
            .setTitle("Delete Product")
            .setMessage("Are you sure you want to delete '${product.name}'?")
            .setPositiveButton("Delete") { _, _ ->
                db.collection("products").document(product.id).delete()
                    .addOnSuccessListener { Toast.makeText(this, "Deleted", Toast.LENGTH_SHORT).show() }
                    .addOnFailureListener { Toast.makeText(this, "Failed: ${it.message}", Toast.LENGTH_SHORT).show() }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    inner class ProductAdapter(
        private val list: List<Product>,
        private val onEditClick: (Product) -> Unit,
        private val onDeleteClick: (Product) -> Unit
    ) : RecyclerView.Adapter<ProductAdapter.VH>() {

        inner class VH(view: View) : RecyclerView.ViewHolder(view) {
            val iv = view.findViewById<ImageView>(R.id.ivProduct)
            val tvName = view.findViewById<TextView>(R.id.tvProductName)
            val tvPrice = view.findViewById<TextView>(R.id.tvProductPrice)
            val tvStock = view.findViewById<TextView>(R.id.tvProductStock)
            val btnEdit = view.findViewById<ImageButton>(R.id.btnEdit)
            val btnDelete = view.findViewById<ImageButton>(R.id.btnDelete)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_product_admin, parent, false)
            return VH(view)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val product = list[position]
            holder.tvName.text = product.name
            holder.tvPrice.text = "₹${product.offerPrice}"
            holder.tvStock.text = "Stock: ${product.stock}"
            
            Glide.with(holder.itemView.context)
                .load(product.thumbnail)
                .placeholder(android.R.drawable.ic_menu_gallery)
                .into(holder.iv)

            holder.btnEdit.setOnClickListener { onEditClick(product) }
            holder.btnDelete.setOnClickListener { onDeleteClick(product) }
        }

        override fun getItemCount() = list.size
    }
}