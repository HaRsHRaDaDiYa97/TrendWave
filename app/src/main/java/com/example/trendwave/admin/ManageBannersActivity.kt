package com.example.trendwave.admin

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
import com.example.trendwave.common.model.Banner
import com.example.trendwave.databinding.ActivityManageBannersBinding
import com.google.android.material.switchmaterial.SwitchMaterial
import com.google.firebase.firestore.FirebaseFirestore
import java.io.ByteArrayOutputStream
import java.util.*

class ManageBannersActivity : AppCompatActivity() {

    private lateinit var binding: ActivityManageBannersBinding
    private val db = FirebaseFirestore.getInstance()
    private val bannerList = mutableListOf<Banner>()
    private lateinit var adapter: BannerAdminAdapter

    private var selectedImageUri: Uri? = null
    private var ivPreview: ImageView? = null
    private var existingImageBase64: String? = null

    private val imagePicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            selectedImageUri = it
            ivPreview?.let { view -> Glide.with(this).load(it).into(view) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityManageBannersBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.toolbar.setNavigationOnClickListener { finish() }

        setupRecyclerView()
        loadBanners()

        binding.fabAddBanner.setOnClickListener { showBannerDialog(null) }
    }

    private fun setupRecyclerView() {
        adapter = BannerAdminAdapter(bannerList,
            onEdit = { showBannerDialog(it) },
            onDelete = { deleteBanner(it) },
            onToggle = { banner, isActive -> updateBannerStatus(banner, isActive) }
        )
        binding.rvBanners.layoutManager = LinearLayoutManager(this)
        binding.rvBanners.adapter = adapter
    }

    private fun loadBanners() {
        binding.progressBar.visibility = View.VISIBLE
        db.collection("banners").addSnapshotListener { snapshot, _ ->
            if (!isFinishing && !isDestroyed) {
                binding.progressBar.visibility = View.GONE
                if (snapshot != null) {
                    bannerList.clear()
                    bannerList.addAll(snapshot.toObjects(Banner::class.java))
                    adapter.notifyDataSetChanged()
                }
            }
        }
    }

    private fun showBannerDialog(banner: Banner?) {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_add_banner, null)
        val etTitle = view.findViewById<EditText>(R.id.etTitle)
        val etSubtitle = view.findViewById<EditText>(R.id.etSubtitle)
        val etLink = view.findViewById<EditText>(R.id.etLink)
        ivPreview = view.findViewById(R.id.ivBannerPreview)
        val btnSelect = view.findViewById<Button>(R.id.btnSelectImage)

        selectedImageUri = null
        existingImageBase64 = banner?.image

        banner?.let {
            etTitle.setText(it.title)
            etSubtitle.setText(it.subtitle)
            etLink.setText(it.link)
            Glide.with(this).load(it.image).into(ivPreview!!)
        }

        btnSelect.setOnClickListener { imagePicker.launch("image/*") }

        AlertDialog.Builder(this)
            .setTitle(if (banner == null) "Add New Banner" else "Edit Banner")
            .setView(view)
            .setPositiveButton("Save", null)
            .setNegativeButton("Cancel", null)
            .show()
            .apply {
                getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                    val title = etTitle.text.toString().trim()
                    val subtitle = etSubtitle.text.toString().trim()
                    val link = etLink.text.toString().trim()

                    if (selectedImageUri == null && existingImageBase64 == null) {
                        Toast.makeText(this@ManageBannersActivity, "Please select an image", Toast.LENGTH_SHORT).show()
                        return@setOnClickListener
                    }

                    saveBanner(banner?.id, title, subtitle, link, this)
                }
            }
    }

    private fun saveBanner(id: String?, title: String, subtitle: String, link: String, dialog: AlertDialog) {
        binding.progressBar.visibility = View.VISIBLE
        
        Thread {
            try {
                val imageBase64 = if (selectedImageUri != null) {
                    uriToBase64(selectedImageUri!!)
                } else {
                    existingImageBase64 ?: ""
                }

                runOnUiThread {
                    val bannerId = id ?: db.collection("banners").document().id
                    val banner = Banner(
                        id = bannerId,
                        title = title,
                        subtitle = subtitle,
                        link = link,
                        image = imageBase64,
                        active = true
                    )

                    db.collection("banners").document(bannerId).set(banner)
                        .addOnSuccessListener {
                            binding.progressBar.visibility = View.GONE
                            dialog.dismiss()
                            Toast.makeText(this, "Banner saved", Toast.LENGTH_SHORT).show()
                        }
                        .addOnFailureListener {
                            binding.progressBar.visibility = View.GONE
                            Toast.makeText(this, "Failed: ${it.message}", Toast.LENGTH_SHORT).show()
                        }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(this, "Error processing image", Toast.LENGTH_SHORT).show()
                }
            }
        }.start()
    }

    private fun updateBannerStatus(banner: Banner, isActive: Boolean) {
        db.collection("banners").document(banner.id).update("active", isActive)
    }

    private fun deleteBanner(banner: Banner) {
        AlertDialog.Builder(this)
            .setTitle("Delete Banner")
            .setMessage("Are you sure you want to delete this banner?")
            .setPositiveButton("Delete") { _, _ ->
                db.collection("banners").document(banner.id).delete()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun uriToBase64(uri: Uri): String {
        val inputStream = contentResolver.openInputStream(uri)
        val bitmap = BitmapFactory.decodeStream(inputStream)
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 25, out)
        return "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    inner class BannerAdminAdapter(
        private val list: List<Banner>,
        private val onEdit: (Banner) -> Unit,
        private val onDelete: (Banner) -> Unit,
        private val onToggle: (Banner, Boolean) -> Unit
    ) : RecyclerView.Adapter<BannerAdminAdapter.VH>() {

        inner class VH(v: View) : RecyclerView.ViewHolder(v) {
            val iv = v.findViewById<ImageView>(R.id.ivBanner)
            val tvTitle = v.findViewById<TextView>(R.id.tvTitle)
            val tvSubtitle = v.findViewById<TextView>(R.id.tvSubtitle)
            val btnEdit = v.findViewById<ImageButton>(R.id.btnEdit)
            val btnDelete = v.findViewById<ImageButton>(R.id.btnDelete)
            val swActive = v.findViewById<SwitchMaterial>(R.id.switchActive)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            VH(LayoutInflater.from(parent.context).inflate(R.layout.item_banner_admin, parent, false))

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = list[position]
            holder.tvTitle.text = item.title
            holder.tvSubtitle.text = item.subtitle
            
            // Remove listener before setting checked state to avoid unwanted calls
            holder.swActive.setOnCheckedChangeListener(null)
            holder.swActive.isChecked = item.active
            
            Glide.with(holder.itemView).load(item.image).placeholder(R.drawable.screen1).into(holder.iv)

            holder.btnEdit.setOnClickListener { onEdit(item) }
            holder.btnDelete.setOnClickListener { onDelete(item) }
            holder.swActive.setOnCheckedChangeListener { _, isChecked -> onToggle(item, isChecked) }
        }

        override fun getItemCount() = list.size
    }
}
