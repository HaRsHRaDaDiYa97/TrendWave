package com.example.trendwave.user.checkout

import android.app.Activity
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.trendwave.common.model.Address
import com.example.trendwave.databinding.ActivityAddAddressBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class AddAddressActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAddAddressBinding
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private var existingAddress: Address? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddAddressBinding.inflate(layoutInflater)
        setContentView(binding.root)

        existingAddress = intent.getParcelableExtra("ADDRESS")
        if (existingAddress != null) {
            setupEditMode(existingAddress!!)
        }

        binding.btnBack.setOnClickListener { finish() }
        binding.btnSaveAddress.setOnClickListener { saveAddress() }
    }

    private fun setupEditMode(address: Address) {
        binding.tvTitle.text = "Edit Address"
        binding.etLabel.setText(address.label)
        binding.etFullName.setText(address.fullName)
        binding.etPhone.setText(address.phoneNumber)
        binding.etStreet.setText(address.streetAddress)
        binding.etApartment.setText(address.apartment)
        binding.etCity.setText(address.city)
        binding.etState.setText(address.state)
        binding.etZipCode.setText(address.zipCode)
        binding.switchDefault.isChecked = address.isDefault
    }

    private fun saveAddress() {
        val label = binding.etLabel.text.toString().trim()
        val fullName = binding.etFullName.text.toString().trim()
        val phone = binding.etPhone.text.toString().trim()
        val street = binding.etStreet.text.toString().trim()
        val city = binding.etCity.text.toString().trim()
        val state = binding.etState.text.toString().trim()
        val zip = binding.etZipCode.text.toString().trim()
        val isDefault = binding.switchDefault.isChecked

        if (label.isEmpty() || fullName.isEmpty() || street.isEmpty() || city.isEmpty() || state.isEmpty() || zip.isEmpty()) {
            Toast.makeText(this, "Please fill all required fields", Toast.LENGTH_SHORT).show()
            return
        }

        val userId = auth.currentUser?.uid ?: return
        val addressRef = if (existingAddress != null) {
            db.collection("users").document(userId).collection("addresses").document(existingAddress!!.id)
        } else {
            db.collection("users").document(userId).collection("addresses").document()
        }

        val addressId = addressRef.id
        val address = Address(
            id = addressId,
            label = label,
            fullName = fullName,
            phoneNumber = phone,
            streetAddress = street,
            apartment = binding.etApartment.text.toString().trim(),
            city = city,
            state = state,
            zipCode = zip,
            isDefault = isDefault
        )

        if (isDefault) {
            // Need to reset others if this one is default
            db.collection("users").document(userId).collection("addresses")
                .whereEqualTo("isDefault", true)
                .get()
                .addOnSuccessListener { docs ->
                    val batch = db.batch()
                    docs.forEach { batch.update(it.reference, "isDefault", false) }
                    batch.set(addressRef, address)
                    batch.commit().addOnSuccessListener { finishSuccess() }
                }
        } else {
            addressRef.set(address).addOnSuccessListener { finishSuccess() }
        }
    }

    private fun finishSuccess() {
        Toast.makeText(this, "Address saved", Toast.LENGTH_SHORT).show()
        setResult(Activity.RESULT_OK)
        finish()
    }
}