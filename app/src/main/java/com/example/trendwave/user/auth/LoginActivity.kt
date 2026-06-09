package com.example.trendwave.user.auth

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.util.Patterns
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.example.trendwave.R
import com.example.trendwave.databinding.ActivityLoginBinding
import com.example.trendwave.user.home.HomeActivity
import com.example.trendwave.admin.AdminDashboardActivity
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var googleClient: GoogleSignInClient
    private val db = FirebaseFirestore.getInstance()

    private val launcher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            try {
                val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
                val account = task.getResult(com.google.android.gms.common.api.ApiException::class.java)

                val idToken = account?.idToken
                if (idToken != null) {
                    firebaseAuthWithGoogle(idToken)
                } else {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(this, "Google Token missing", Toast.LENGTH_SHORT).show()
                }
            } catch (e: com.google.android.gms.common.api.ApiException) {
                binding.progressBar.visibility = View.GONE
                Log.e("GoogleSignIn", "Status Code: ${e.statusCode}, Message: ${e.message}")
                Toast.makeText(this, "Google Error: ${e.statusCode}. Check SHA-1/Internet.", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                binding.progressBar.visibility = View.GONE
                Log.e("GoogleSignIn", "General Exception", e)
                Toast.makeText(this, "Login Failed: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        auth = FirebaseAuth.getInstance()

        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build()

        googleClient = GoogleSignIn.getClient(this, gso)

        binding.loginBtn.setOnClickListener { loginUser() }
        binding.googleSignInBtn.setOnClickListener {
            binding.progressBar.visibility = View.VISIBLE
            googleClient.signOut().addOnCompleteListener {
                launcher.launch(googleClient.signInIntent)
            }
        }
        binding.signUpText.setOnClickListener {
            startActivity(Intent(this, SignupActivity::class.java))
        }
    }

    private fun loginUser() {
        val email = binding.emailInput.text.toString().trim()
        val pass = binding.passwordInput.text.toString().trim()

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.emailInput.error = "Valid email required"
            return
        }

        if (pass.length < 6) {
            binding.passwordInput.error = "Password must be 6+ chars"
            return
        }

        binding.progressBar.visibility = View.VISIBLE

        auth.signInWithEmailAndPassword(email, pass)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    checkUserRole()
                } else {
                    binding.progressBar.visibility = View.GONE
                    val errorMsg = task.exception?.message ?: "Login failed"
                    Log.e("AuthError", "Email Login Failed", task.exception)
                    Toast.makeText(this, "Auth Error: $errorMsg", Toast.LENGTH_LONG).show()
                }
            }
    }

    private fun firebaseAuthWithGoogle(idToken: String) {
        val credential = GoogleAuthProvider.getCredential(idToken, null)

        auth.signInWithCredential(credential)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    createUserIfNotExists()
                } else {
                    binding.progressBar.visibility = View.GONE
                    val errorMsg = task.exception?.message ?: "Google auth failed"
                    Log.e("AuthError", "Google Auth Failed", task.exception)
                    Toast.makeText(this, "Google Auth Error: $errorMsg", Toast.LENGTH_LONG).show()
                }
            }
    }

    private fun createUserIfNotExists() {
        val user = auth.currentUser ?: return
        val docRef = db.collection("users").document(user.uid)

        docRef.get().addOnSuccessListener { document ->
            if (!document.exists()) {
                val userMap = hashMapOf(
                    "name" to (user.displayName ?: ""),
                    "email" to (user.email ?: ""),
                    "role" to "user"
                )
                docRef.set(userMap)
                    .addOnSuccessListener { checkUserRole() }
                    .addOnFailureListener { e ->
                        binding.progressBar.visibility = View.GONE
                        Log.e("FirestoreError", "Failed to create user doc", e)
                        Toast.makeText(this, "Database Error (Set): ${e.message}", Toast.LENGTH_LONG).show()
                    }
            } else {
                checkUserRole()
            }
        }.addOnFailureListener { e ->
            binding.progressBar.visibility = View.GONE
            Log.e("FirestoreError", "Failed to check user existence", e)
            Toast.makeText(this, "Database Error (Get): ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun checkUserRole() {
        val uid = auth.currentUser?.uid ?: return

        db.collection("users").document(uid).get()
            .addOnSuccessListener { document ->
                binding.progressBar.visibility = View.GONE
                if (document.exists()) {
                    val role = document.getString("role")
                    if (role == "admin") {
                        Toast.makeText(this, "Admin Login", Toast.LENGTH_SHORT).show()
                        startActivity(Intent(this, AdminDashboardActivity::class.java))
                    } else {
                        Toast.makeText(this, "User Login", Toast.LENGTH_SHORT).show()
                        startActivity(Intent(this, HomeActivity::class.java))
                    }
                    finishAffinity()
                } else {
                    Log.e("AuthError", "User doc does not exist for UID: $uid")
                    Toast.makeText(this, "User data record not found!", Toast.LENGTH_LONG).show()
                }
            }
            .addOnFailureListener { e ->
                binding.progressBar.visibility = View.GONE
                Log.e("FirestoreError", "Failed to fetch user role", e)
                Toast.makeText(this, "Database Error (Role): ${e.message}", Toast.LENGTH_LONG).show()
            }
    }
}