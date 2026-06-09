package com.example.trendwave.user.checkout

import android.app.Activity
import android.content.Intent
import android.graphics.Color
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
import com.example.trendwave.R
import com.example.trendwave.common.model.Address
import com.example.trendwave.databinding.ActivityShippingAddressesBinding
import com.google.android.material.card.MaterialCardView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class ShippingAddressesActivity : AppCompatActivity() {

    private lateinit var binding: ActivityShippingAddressesBinding
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private val addressList = mutableListOf<Address>()
    private lateinit var adapter: AddressAdapter
    private var addressListener: ListenerRegistration? = null
    private var isSelectMode = false

    private val addAddressLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            // Realtime listener handles updates automatically
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityShippingAddressesBinding.inflate(layoutInflater)
        setContentView(binding.root)

        isSelectMode = intent.getBooleanExtra("isSelectMode", false)

        setupRecyclerView()
        setupListeners()
        listenAddressesRealtime()
    }

    private fun setupRecyclerView() {
        adapter = AddressAdapter(addressList)
        binding.rvAddresses.layoutManager = LinearLayoutManager(this)
        binding.rvAddresses.adapter = adapter
    }

    private fun setupListeners() {
        binding.btnBack.setOnClickListener { 
            setResult(Activity.RESULT_CANCELED)
            finish() 
        }

        binding.btnAddAddress.setOnClickListener {
            addAddressLauncher.launch(Intent(this, AddAddressActivity::class.java))
        }
    }

    // 🔥 REALTIME ADDRESS LISTENER
    private fun listenAddressesRealtime() {
        val userId = auth.currentUser?.uid ?: return

        addressListener?.remove()

        addressListener = db.collection("users")
            .document(userId)
            .collection("addresses")
            .addSnapshotListener { snapshot, _ ->

                if (snapshot == null) return@addSnapshotListener

                val list = snapshot.toObjects(Address::class.java)
                    .sortedWith(compareByDescending<Address> { it.isDefault }.thenBy { it.label })

                addressList.clear()
                addressList.addAll(list)
                adapter.notifyDataSetChanged()

                showEmptyState(addressList.isEmpty())
            }
    }

    private fun showEmptyState(isEmpty: Boolean) {
        binding.emptyAddressLayout.visibility = if (isEmpty) View.VISIBLE else View.GONE
        binding.rvAddresses.visibility = if (isEmpty) View.GONE else View.VISIBLE
    }

    // 🔥 SET DEFAULT (INSTANT)
    private fun setDefaultAddress(address: Address) {
        val userId = auth.currentUser?.uid ?: return

        val batch = db.batch()

        addressList.forEach {
            val ref = db.collection("users").document(userId)
                .collection("addresses").document(it.id)
            batch.update(ref, "isDefault", false)
        }

        val targetRef = db.collection("users").document(userId)
            .collection("addresses").document(address.id)
        batch.update(targetRef, "isDefault", true)

        batch.commit().addOnSuccessListener {
            Toast.makeText(this, "Default address updated", Toast.LENGTH_SHORT).show()
            if (isSelectMode) {
                // If we are in select mode and they just set a new default, 
                // we might want to return that as the selected one automatically or let them click.
                // For now, let's just update the UI and stay.
            }
        }
    }

    private fun removeAddress(address: Address) {
        val userId = auth.currentUser?.uid ?: return
        db.collection("users").document(userId)
            .collection("addresses").document(address.id)
            .delete()
            .addOnSuccessListener {
                Toast.makeText(this, "Address removed", Toast.LENGTH_SHORT).show()
            }
    }

    override fun onDestroy() {
        super.onDestroy()
        addressListener?.remove()
    }

    // 🔥 ADAPTER
    inner class AddressAdapter(private val list: List<Address>) :
        RecyclerView.Adapter<AddressAdapter.VH>() {

        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val card: MaterialCardView = v.findViewById(R.id.addressCard)
            val label: TextView = v.findViewById(R.id.tvAddressLabel)
            val fullAddress: TextView = v.findViewById(R.id.tvFullAddress)
            val defaultBadge: TextView = v.findViewById(R.id.tvDefaultBadge)
            val ivChecked: ImageView = v.findViewById(R.id.ivChecked)
            val btnEdit: TextView = v.findViewById(R.id.btnEdit)
            val btnRemove: TextView = v.findViewById(R.id.btnRemove)
            val btnSetDefault: TextView = v.findViewById(R.id.btnSetDefault)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            VH(LayoutInflater.from(parent.context)
                .inflate(R.layout.item_address, parent, false))

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = list[position]

            holder.label.text = item.label
            holder.fullAddress.text =
                "${item.streetAddress}, ${item.apartment}\n${item.city}, ${item.state} ${item.zipCode}"

            if (item.isDefault) {
                holder.defaultBadge.visibility = View.VISIBLE
                holder.ivChecked.visibility = View.VISIBLE
                holder.btnSetDefault.visibility = View.GONE
                holder.card.strokeColor = Color.parseColor("#10B981")
                holder.card.setCardBackgroundColor(Color.parseColor("#F0FDF4"))
            } else {
                holder.defaultBadge.visibility = View.GONE
                holder.ivChecked.visibility = View.GONE
                holder.btnSetDefault.visibility = View.VISIBLE
                holder.card.strokeColor = Color.parseColor("#E2E8F0")
                holder.card.setCardBackgroundColor(Color.WHITE)
            }

            holder.btnSetDefault.setOnClickListener { setDefaultAddress(item) }
            holder.btnRemove.setOnClickListener { removeAddress(item) }

            holder.btnEdit.setOnClickListener {
                val intent = Intent(this@ShippingAddressesActivity, AddAddressActivity::class.java)
                intent.putExtra("ADDRESS", item)
                addAddressLauncher.launch(intent)
            }

            holder.itemView.setOnClickListener {
                if (isSelectMode) {
                    val intent = Intent()
                    intent.putExtra("SELECTED_ADDRESS", item)
                    setResult(Activity.RESULT_OK, intent)
                    finish()
                }
            }
        }

        override fun getItemCount() = list.size
    }
}