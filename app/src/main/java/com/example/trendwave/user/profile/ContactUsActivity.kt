package com.example.trendwave.user.profile

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.trendwave.common.model.ContactMessage
import com.example.trendwave.databinding.ActivityContactUsBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class ContactUsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityContactUsBinding
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityContactUsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        prefillUserData()

        binding.btnSendMessage.setOnClickListener {
            sendMessage()
        }
    }

    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener {
            finish()
        }
    }

    private fun prefillUserData() {
        val user = auth.currentUser
        if (user != null) {
            binding.etName.setText(user.displayName)
            binding.etEmail.setText(user.email)
        }
    }

    private fun sendMessage() {
        val name = binding.etName.text.toString().trim()
        val email = binding.etEmail.text.toString().trim()
        val subject = binding.etSubject.text.toString().trim()
        val message = binding.etMessage.text.toString().trim()

        if (name.isEmpty() || email.isEmpty() || subject.isEmpty() || message.isEmpty()) {
            Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show()
            return
        }

        binding.progressBar.visibility = View.VISIBLE
        binding.btnSendMessage.isEnabled = false

        val msgId = db.collection("contacts").document().id
        val contactMsg = ContactMessage(
            id = msgId,
            userId = auth.currentUser?.uid ?: "",
            name = name,
            email = email,
            subject = subject,
            message = message,
            status = "Pending",
            timestamp = System.currentTimeMillis()
        )

        db.collection("contacts").document(msgId)
            .set(contactMsg)
            .addOnSuccessListener {
                binding.progressBar.visibility = View.GONE
                Toast.makeText(this, "Message sent successfully!", Toast.LENGTH_LONG).show()
                finish()
            }
            .addOnFailureListener {
                binding.progressBar.visibility = View.GONE
                binding.btnSendMessage.isEnabled = true
                Toast.makeText(this, "Error: ${it.message}", Toast.LENGTH_SHORT).show()
            }
    }
}
