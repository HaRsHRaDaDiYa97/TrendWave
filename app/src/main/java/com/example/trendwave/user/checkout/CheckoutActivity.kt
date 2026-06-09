package com.example.trendwave.user.checkout

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.trendwave.R
import com.example.trendwave.common.model.Address
import com.example.trendwave.common.model.CartItem
import com.example.trendwave.common.model.Order
import com.example.trendwave.databinding.ActivityCheckoutBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import com.razorpay.Checkout
import com.razorpay.PaymentResultListener
import org.json.JSONObject

class CheckoutActivity : AppCompatActivity(), PaymentResultListener {

    private lateinit var binding: ActivityCheckoutBinding
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private var selectedAddress: Address? = null
    private var totalAmount = 0.0
    private var subtotal = 0.0
    private val shippingCharge = 40.0 // Delivery fee
    private val cartItems = mutableListOf<CartItem>()
    private lateinit var itemsAdapter: CheckoutItemAdapter

    private val addressSelectorLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) {
            selectedAddress = it.data?.getParcelableExtra("SELECTED_ADDRESS")
            updateAddressUI()
        } else {
            refreshCurrentAddress()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCheckoutBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupRecyclerView()
        loadDefaultAddress()
        loadCartItems()

        binding.btnBack.setOnClickListener { finish() }
        binding.btnChangeAddress.setOnClickListener { 
            val intent = Intent(this, ShippingAddressesActivity::class.java)
            intent.putExtra("isSelectMode", true)
            addressSelectorLauncher.launch(intent)
        }

        binding.btnPlaceOrder.setOnClickListener {
            if (selectedAddress == null) {
                Toast.makeText(this, "Please select a shipping address", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            setLoading(true)

            if (binding.rgPayment.checkedRadioButtonId == binding.rbOnline.id) {
                startRazorpayPayment()
            } else {
                createOrder("COD", "Pending", "cod_success")
            }
        }
    }

    private fun setLoading(isLoading: Boolean) {
        if (isLoading) {
            binding.btnPlaceOrder.text = ""
            binding.btnPlaceOrder.isEnabled = false
            binding.progressBar.visibility = View.VISIBLE
        } else {
            binding.btnPlaceOrder.text = "Place Order"
            binding.btnPlaceOrder.isEnabled = true
            binding.progressBar.visibility = View.GONE
        }
    }

    private fun setupRecyclerView() {
        itemsAdapter = CheckoutItemAdapter(cartItems)
        binding.rvCheckoutItems.layoutManager = LinearLayoutManager(this)
        binding.rvCheckoutItems.adapter = itemsAdapter
    }

    private fun loadDefaultAddress() {
        val userId = auth.currentUser?.uid ?: return
        db.collection("users").document(userId).collection("addresses")
            .whereEqualTo("isDefault", true)
            .limit(1).get()
            .addOnSuccessListener { 
                if(!it.isEmpty){
                    selectedAddress = it.documents[0].toObject(Address::class.java)
                    updateAddressUI()
                }
            }
    }

    private fun refreshCurrentAddress() {
        val userId = auth.currentUser?.uid ?: return
        val currentId = selectedAddress?.id
        
        if (currentId != null) {
            db.collection("users").document(userId).collection("addresses")
                .document(currentId).get()
                .addOnSuccessListener { doc ->
                    if (doc.exists()) {
                        selectedAddress = doc.toObject(Address::class.java)
                        updateAddressUI()
                    } else {
                        loadDefaultAddress()
                    }
                }
        } else {
            loadDefaultAddress()
        }
    }

    private fun updateAddressUI() {
        selectedAddress?.let {
            binding.tvAddressLabel.text = it.label
            binding.tvAddressDetail.text = "${it.streetAddress}, ${it.city}, ${it.state} ${it.zipCode}"
        }
    }

    private fun loadCartItems() {
        val userId = auth.currentUser?.uid ?: return
        db.collection("users").document(userId).collection("cart").get()
            .addOnSuccessListener { querySnapshot ->
                cartItems.clear()
                subtotal = 0.0
                for(doc in querySnapshot.documents){
                    val item = doc.toObject(CartItem::class.java)
                    if (item != null) {
                        cartItems.add(item)
                        // item.price already stores the sale/offer price if set during addToCart
                        subtotal += item.price * item.quantity
                    }
                }
                itemsAdapter.notifyDataSetChanged()
                updateSummaryUI()
            }
    }
    
    private fun updateSummaryUI(){
        totalAmount = subtotal + shippingCharge

        binding.tvItemsLabel.text = "Items (${cartItems.size})"
        binding.tvSubtotal.text = "₹${String.format("%.2f", subtotal)}"
        binding.tvTotal.text = "₹${String.format("%.2f", totalAmount)}"
        // Making sure the shipping text reflects our constant
        // Assuming there's a view for shipping, if not I'll just rely on the layout's static text if it matches
    }

    private fun startRazorpayPayment() {
        val activity: Activity = this
        val co = Checkout()
        co.setKeyID("rzp_test_RECMjyRF0o9vji")

        try {
            val options = JSONObject()
            options.put("name", "TrendWave")
            options.put("description", "Order Payment")
            options.put("theme.color", "#4F46E5") // Use primary color
            options.put("currency", "INR")
            options.put("amount", (totalAmount * 100).toInt())

            val prefill = JSONObject()
            prefill.put("email", auth.currentUser?.email)
            options.put("prefill", prefill)
            
            co.open(activity, options)
        } catch (e: Exception) {
            setLoading(false)
            Toast.makeText(activity, "Error in payment: " + e.message, Toast.LENGTH_LONG).show()
        }
    }

    override fun onPaymentSuccess(razorpayPaymentID: String?) {
        createOrder("Online", "Paid", razorpayPaymentID ?: "")
    }

    override fun onPaymentError(code: Int, response: String?) {
        setLoading(false)
        Toast.makeText(this, "Payment failed: $response", Toast.LENGTH_LONG).show()
    }

    private fun createOrder(paymentMethod: String, paymentStatus: String, transactionId: String) {
        val orderId = "TW-" + System.currentTimeMillis()
        val userId = auth.currentUser?.uid ?: ""
        
        val order = Order(
            orderId = orderId,
            userId = userId,
            items = cartItems,
            address = selectedAddress,
            subtotal = subtotal,
            shippingCharge = shippingCharge,
            totalAmount = totalAmount,
            paymentMethod = paymentMethod,
            paymentStatus = paymentStatus,
            status = "Pending",
            transactionId = transactionId,
            timestamp = System.currentTimeMillis()
        )

        val batch = db.batch()

        // 1. Create the order
        val orderRef = db.collection("orders").document(orderId)
        batch.set(orderRef, order)

        // 2. Reduce stock for each item
        for (item in cartItems) {
            val productRef = db.collection("products").document(item.productId)
            batch.update(productRef, "stock", FieldValue.increment(-item.quantity.toLong()))
        }

        // 3. Clear cart
        db.collection("users").document(userId).collection("cart").get()
            .addOnSuccessListener { snapshot ->
                for (doc in snapshot.documents) {
                    batch.delete(doc.reference)
                }

                batch.commit().addOnSuccessListener {
                    setLoading(false)
                    val intent = Intent(this, OrderConfirmationActivity::class.java)
                    intent.putExtra("ORDER_ID", orderId)
                    startActivity(intent)
                    finishAffinity()
                }.addOnFailureListener { e ->
                    setLoading(false)
                    Toast.makeText(this, "Order failed: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
    }

    inner class CheckoutItemAdapter(private val items: List<CartItem>) : RecyclerView.Adapter<CheckoutItemAdapter.VH>() {
        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val image: ImageView = v.findViewById(R.id.ivProduct)
            val name: TextView = v.findViewById(R.id.tvProductName)
            val price: TextView = v.findViewById(R.id.tvPrice)
            val quantity: TextView = v.findViewById(R.id.tvQuantity)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_checkout_summary, parent, false)
            return VH(view)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = items[position]
            holder.name.text = item.productName
            holder.price.text = "₹${item.price.toInt()}" // Use sale price stored in item
            holder.quantity.text = "Qty: ${item.quantity}"
            Glide.with(holder.itemView.context).load(item.imageUrl).into(holder.image)
        }

        override fun getItemCount() = items.size
    }
}
