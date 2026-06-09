package com.example.trendwave.user.cart

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.trendwave.R
import com.example.trendwave.common.model.CartItem
import com.example.trendwave.common.model.Product
import com.example.trendwave.databinding.ActivityCartBinding
import com.example.trendwave.user.checkout.CheckoutActivity
import com.example.trendwave.user.explore.ExploreActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class CartActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCartBinding
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val cartList = mutableListOf<CartItem>()
    private lateinit var adapter: CartAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCartBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupRecyclerView()
        setupListeners()
        loadCartItems()
    }

    private fun setupRecyclerView() {
        adapter = CartAdapter(cartList)
        binding.rvCart.layoutManager = LinearLayoutManager(this)
        binding.rvCart.adapter = adapter
    }

    private fun setupListeners() {
        binding.btnBack.setOnClickListener { finish() }
        binding.btnExplore.setOnClickListener {
            startActivity(Intent(this, ExploreActivity::class.java))
            finish()
        }
        binding.btnCheckout.setOnClickListener {
            if (cartList.isNotEmpty()) {
                startActivity(Intent(this, CheckoutActivity::class.java))
            }
        }
    }

    private fun loadCartItems() {
        val userId = auth.currentUser?.uid ?: return
        
        db.collection("users").document(userId).collection("cart")
            .addSnapshotListener { querySnapshot, e ->
                if (e != null) return@addSnapshotListener
                
                val items = querySnapshot?.toObjects(CartItem::class.java) ?: emptyList()
                if (items.isEmpty()) {
                    cartList.clear()
                    adapter.notifyDataSetChanged()
                    updateSummary()
                    showEmptyState(true)
                } else {
                    fetchProductDetails(items)
                }
            }
    }

    private fun fetchProductDetails(items: List<CartItem>) {
        val productIds = items.map { it.productId }.distinct()
        if (productIds.isEmpty()) {
            cartList.clear()
            adapter.notifyDataSetChanged()
            updateSummary()
            showEmptyState(true)
            return
        }

        db.collection("products")
            .whereIn("id", productIds)
            .get()
            .addOnSuccessListener { querySnapshot ->
                val products = querySnapshot.toObjects(Product::class.java)
                val productMap = products.associateBy { it.id }
                
                cartList.clear()
                items.forEach { item ->
                    item.product = productMap[item.productId]
                    if (item.product != null) {
                        cartList.add(item)
                    }
                }
                adapter.notifyDataSetChanged()
                updateSummary()
                showEmptyState(cartList.isEmpty())
            }
    }

    private fun updateSummary() {
        var subtotal = 0.0
        cartList.forEach { item ->
            val p = item.product
            if (p != null) {
                val variant = p.variants.find { it.variantId == item.variantId }
                val price = variant?.price ?: (if (p.offerPrice > 0) p.offerPrice else p.price)
                subtotal += price * item.quantity
            }
        }
        
        binding.tvSubtotal.text = "₹${"%.2f".format(subtotal)}"
        binding.tvTotal.text = "₹${"%.2f".format(subtotal)}"
        binding.tvCartCount.text = "${cartList.size} Items"
    }

    private fun showEmptyState(isEmpty: Boolean) {
        binding.emptyCartLayout.visibility = if (isEmpty) View.VISIBLE else View.GONE
        binding.rvCart.visibility = if (isEmpty) View.GONE else View.VISIBLE
        binding.bottomSection.visibility = if (isEmpty) View.GONE else View.VISIBLE
    }

    private fun updateQuantity(item: CartItem, delta: Int) {
        val userId = auth.currentUser?.uid ?: return
        val newQty = item.quantity + delta
        
        if (newQty <= 0) return
        
        val p = item.product ?: return
        val variant = p.variants.find { it.variantId == item.variantId }
        val stock = variant?.stock ?: p.stock
        
        if (newQty > stock) {
            Toast.makeText(this, "Only $stock items available in stock", Toast.LENGTH_SHORT).show()
            return
        }

        val cartItemId = if (item.variantId != null) "${item.productId}_${item.variantId}" else item.productId
        db.collection("users").document(userId).collection("cart").document(cartItemId)
            .update("quantity", newQty)
    }

    private fun removeItem(item: CartItem) {
        val userId = auth.currentUser?.uid ?: return
        val cartItemId = if (item.variantId != null) "${item.productId}_${item.variantId}" else item.productId
        db.collection("users").document(userId).collection("cart").document(cartItemId)
            .delete()
            .addOnSuccessListener {
                Toast.makeText(this, "Item removed", Toast.LENGTH_SHORT).show()
            }
    }

    inner class CartAdapter(private val list: List<CartItem>) : RecyclerView.Adapter<CartAdapter.VH>() {
        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val iv: ImageView = v.findViewById(R.id.ivProduct)
            val tvName: TextView = v.findViewById(R.id.tvProductName)
            val tvBrand: TextView = v.findViewById(R.id.tvBrand)
            val tvPrice: TextView = v.findViewById(R.id.tvPrice)
            val tvQty: TextView = v.findViewById(R.id.tvQuantity)
            val tvStock: TextView = v.findViewById(R.id.tvStock)
            val btnPlus: ImageButton = v.findViewById(R.id.btnPlus)
            val btnMinus: ImageButton = v.findViewById(R.id.btnMinus)
            val btnRemove: ImageButton = v.findViewById(R.id.btnRemove)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            return VH(LayoutInflater.from(parent.context).inflate(R.layout.item_cart, parent, false))
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = list[position]
            val product = item.product ?: return
            
            val variant = product.variants.find { it.variantId == item.variantId }
            
            holder.tvName.text = if (variant != null) {
                "${product.name} (${variant.size}/${variant.color})"
            } else {
                product.name
            }
            
            holder.tvBrand.text = product.brand
            
            val price = variant?.price ?: (if (product.offerPrice > 0) product.offerPrice else product.price)
            holder.tvPrice.text = "₹${price}"
            holder.tvQty.text = item.quantity.toString()
            
            val stock = variant?.stock ?: product.stock
            holder.tvStock.text = "In Stock: $stock"
            holder.tvStock.visibility = View.VISIBLE
            
            Glide.with(holder.itemView.context).load(product.thumbnail).into(holder.iv)

            holder.btnPlus.setOnClickListener { updateQuantity(item, 1) }
            holder.btnMinus.setOnClickListener { updateQuantity(item, -1) }
            holder.btnRemove.setOnClickListener { removeItem(item) }
        }

        override fun getItemCount() = list.size
    }
}
