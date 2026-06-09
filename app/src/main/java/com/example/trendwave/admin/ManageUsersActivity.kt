package com.example.trendwave.admin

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
import com.example.trendwave.common.model.User
import com.example.trendwave.databinding.ActivityManageUsersBinding
import com.google.firebase.firestore.FirebaseFirestore

class ManageUsersActivity : AppCompatActivity() {

    private lateinit var binding: ActivityManageUsersBinding
    private val db = FirebaseFirestore.getInstance()
    private val userList = mutableListOf<User>()
    private lateinit var adapter: UserAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityManageUsersBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        setupRecyclerView()
        loadUsers()
    }

    private fun setupToolbar() {
        binding.btnBack.setOnClickListener { finish() }
    }

    private fun setupRecyclerView() {
        adapter = UserAdapter(userList) { user ->
            showDeleteConfirmation(user)
        }
        binding.rvUsers.layoutManager = LinearLayoutManager(this)
        binding.rvUsers.adapter = adapter
    }

    private fun loadUsers() {
        binding.progressBar.visibility = View.VISIBLE
        db.collection("users").get()
            .addOnSuccessListener {
                binding.progressBar.visibility = View.GONE
                userList.clear()
                userList.addAll(it.toObjects(User::class.java))
                adapter.notifyDataSetChanged()
            }
            .addOnFailureListener {
                binding.progressBar.visibility = View.GONE
                Toast.makeText(this, "Failed to load users: ${it.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun showDeleteConfirmation(user: User) {
        AlertDialog.Builder(this)
            .setTitle("Delete User")
            .setMessage("Are you sure you want to delete ${user.name}?")
            .setPositiveButton("Delete") { _, _ ->
                deleteUser(user)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun deleteUser(user: User) {
        db.collection("users").document(user.uid).delete()
            .addOnSuccessListener {
                val index = userList.indexOf(user)
                if (index != -1) {
                    userList.removeAt(index)
                    adapter.notifyItemRemoved(index)
                }
                Toast.makeText(this, "User deleted successfully", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener {
                Toast.makeText(this, "Failed to delete user: ${it.message}", Toast.LENGTH_SHORT).show()
            }
    }

    inner class UserAdapter(private val list: MutableList<User>, private val onDelete: (User) -> Unit) : RecyclerView.Adapter<UserAdapter.VH>() {
        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val photo: ImageView = v.findViewById(R.id.ivUserPhoto)
            val name: TextView = v.findViewById(R.id.tvUserName)
            val email: TextView = v.findViewById(R.id.tvUserEmail)
            val delete: ImageButton = v.findViewById(R.id.btnDeleteUser)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            return VH(LayoutInflater.from(parent.context).inflate(R.layout.item_admin_user, parent, false))
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = list[position]
            holder.name.text = item.name
            holder.email.text = item.email
            if (item.photoUrl.isNotEmpty()) {
                Glide.with(holder.itemView.context).load(item.photoUrl).into(holder.photo)
            } else {
                holder.photo.setImageResource(R.drawable.user_avatar)
            }
            holder.delete.setOnClickListener { onDelete(item) }
        }

        override fun getItemCount() = list.size
    }
}
