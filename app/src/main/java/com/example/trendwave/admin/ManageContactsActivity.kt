package com.example.trendwave.admin

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.trendwave.R
import com.example.trendwave.common.model.ContactMessage
import com.example.trendwave.databinding.ActivityManageContactsBinding
import com.google.android.material.button.MaterialButton
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query

class ManageContactsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityManageContactsBinding
    private val db = FirebaseFirestore.getInstance()
    private val contactList = mutableListOf<ContactMessage>()
    private lateinit var adapter: ContactAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityManageContactsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        setupRecyclerView()
        loadContacts()
    }

    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener { finish() }
    }

    private fun setupRecyclerView() {
        adapter = ContactAdapter(contactList, { contact ->
            showReplyDialog(contact)
        }, { contact ->
            deleteContact(contact)
        })
        binding.rvContacts.layoutManager = LinearLayoutManager(this)
        binding.rvContacts.adapter = adapter
    }

    private fun loadContacts() {
        binding.progressBar.visibility = View.VISIBLE
        db.collection("contacts")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, e ->
                binding.progressBar.visibility = View.GONE
                if (e != null || snapshot == null) return@addSnapshotListener
                
                contactList.clear()
                contactList.addAll(snapshot.toObjects(ContactMessage::class.java))
                adapter.notifyDataSetChanged()
            }
    }

    private fun showReplyDialog(contact: ContactMessage) {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_reply_contact, null)
        val etReply = dialogView.findViewById<EditText>(R.id.etAdminReply)
        
        AlertDialog.Builder(this)
            .setTitle("Reply to ${contact.name}")
            .setView(dialogView)
            .setPositiveButton("Send Reply") { _, _ ->
                val replyText = etReply.text.toString().trim()
                if (replyText.isNotEmpty()) {
                    sendReply(contact, replyText)
                } else {
                    Toast.makeText(this, "Reply cannot be empty", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun sendReply(contact: ContactMessage, replyText: String) {
        db.collection("contacts").document(contact.id)
            .update(mapOf(
                "status" to "Replied",
                "reply" to replyText
            ))
            .addOnSuccessListener {
                Toast.makeText(this, "Reply saved. Opening Email Client...", Toast.LENGTH_SHORT).show()
                openEmailClient(contact.email, contact.subject, replyText)
            }
    }

    private fun openEmailClient(email: String, subject: String, body: String) {
        val fullBody = "Hello,\n\n$body\n\nBest Regards,\nTrendWave Team"
        val fullSubject = "Re: $subject - TrendWave Support"
        
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "message/rfc822"
            putExtra(Intent.EXTRA_EMAIL, arrayOf(email))
            putExtra(Intent.EXTRA_SUBJECT, fullSubject)
            putExtra(Intent.EXTRA_TEXT, fullBody)
        }
        
        try {
            startActivity(Intent.createChooser(intent, "Choose Email App"))
        } catch (e: Exception) {
            // Fallback to simple mailto if chooser fails
            val mailtoIntent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:$email?subject=${Uri.encode(fullSubject)}&body=${Uri.encode(fullBody)}")
            }
            try {
                startActivity(mailtoIntent)
            } catch (ex: Exception) {
                Toast.makeText(this, "No email client found", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun deleteContact(contact: ContactMessage) {
        AlertDialog.Builder(this)
            .setTitle("Delete Message")
            .setMessage("Are you sure you want to delete this message?")
            .setPositiveButton("Delete") { _, _ ->
                db.collection("contacts").document(contact.id).delete()
                    .addOnSuccessListener {
                        Toast.makeText(this, "Message deleted", Toast.LENGTH_SHORT).show()
                    }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    inner class ContactAdapter(
        private val list: List<ContactMessage>,
        private val onReply: (ContactMessage) -> Unit,
        private val onDelete: (ContactMessage) -> Unit
    ) : RecyclerView.Adapter<ContactAdapter.VH>() {

        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val name: TextView = v.findViewById(R.id.tvAdminContactName)
            val email: TextView = v.findViewById(R.id.tvAdminContactEmail)
            val status: TextView = v.findViewById(R.id.tvAdminContactStatus)
            val subject: TextView = v.findViewById(R.id.tvAdminContactSubject)
            val message: TextView = v.findViewById(R.id.tvAdminContactMessage)
            val replyContainer: View = v.findViewById(R.id.replyContainer)
            val replyText: TextView = v.findViewById(R.id.tvAdminReplyText)
            val btnReply: MaterialButton = v.findViewById(R.id.btnReplyContact)
            val btnDelete: MaterialButton = v.findViewById(R.id.btnDeleteContact)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            return VH(LayoutInflater.from(parent.context).inflate(R.layout.item_admin_contact, parent, false))
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = list[position]
            holder.name.text = item.name
            holder.email.text = item.email
            holder.subject.text = "Subject: ${item.subject}"
            holder.message.text = item.message
            holder.status.text = item.status

            if (item.status == "Replied") {
                holder.status.text = "Replied"
                holder.status.setTextColor(android.graphics.Color.parseColor("#10B981")) // Green
                holder.status.setBackgroundResource(R.drawable.status_bg_green)
                holder.replyContainer.visibility = View.VISIBLE
                holder.replyText.text = item.reply
                holder.btnReply.text = "Reply Again"
            } else {
                holder.status.text = "Pending"
                holder.status.setTextColor(android.graphics.Color.parseColor("#2563EB")) // Blue
                holder.status.setBackgroundResource(R.drawable.status_bg_blue)
                holder.replyContainer.visibility = View.GONE
                holder.btnReply.text = "Reply"
            }

            holder.btnReply.setOnClickListener { onReply(item) }
            holder.btnDelete.setOnClickListener { onDelete(item) }
        }

        override fun getItemCount() = list.size
    }
}
