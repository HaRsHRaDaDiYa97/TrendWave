package com.example.trendwave.user.auth

import android.app.ProgressDialog
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.util.Patterns
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.example.trendwave.R
import com.example.trendwave.common.model.User
import com.example.trendwave.databinding.ActivitySignupBinding
import com.example.trendwave.user.home.HomeActivity
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore

class SignupActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySignupBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var dialog: ProgressDialog
    private lateinit var googleSignInClient: GoogleSignInClient
    private val db = FirebaseFirestore.getInstance()

    private val googleLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(ApiException::class.java)
            val idToken = account?.idToken
            if (idToken != null) {
                firebaseAuthWithGoogle(idToken)
            } else {
                Toast.makeText(this, "Google token is missing.", Toast.LENGTH_SHORT).show()
            }
        } catch (e: ApiException) {
            Log.e("GoogleSignup", "Status Code: ${e.statusCode}, Message: ${e.message}")
            Toast.makeText(this, "Google Error: ${e.statusCode}. Check SHA-1/Internet.", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySignupBinding.inflate(layoutInflater)
        setContentView(binding.root)

        auth = FirebaseAuth.getInstance()
        dialog = ProgressDialog(this)
        dialog.setMessage("Creating account...")
        dialog.setCancelable(false)

        binding.btnCreateAccount.setOnClickListener { validateAndSignup() }
        binding.tvLoginLink.setOnClickListener { finish() }
        binding.btnBack.setOnClickListener { finish() }

        setupGoogleSignIn()
    }

    private fun setupGoogleSignIn() {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build()

        googleSignInClient = GoogleSignIn.getClient(this, gso)

        binding.btnGoogleSignup.setOnClickListener {
            googleSignInClient.signOut().addOnCompleteListener {
                googleLauncher.launch(googleSignInClient.signInIntent)
            }
        }
    }

    private fun validateAndSignup() {
        val name = binding.nameInput.text.toString().trim()
        val email = binding.emailInput.text.toString().trim()
        val pass = binding.passInput.text.toString().trim()

        if (name.isEmpty()) {
            binding.nameInput.error = "Enter name"
            return
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.emailInput.error = "Valid email required"
            return
        }
        if (pass.length < 6) {
            binding.passInput.error = "Password must be 6+ chars"
            return
        }
        if (!binding.termsCheckbox.isChecked) {
            Toast.makeText(this, "Please accept terms", Toast.LENGTH_SHORT).show()
            return
        }

        dialog.show()

        auth.createUserWithEmailAndPassword(email, pass)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val user = auth.currentUser
                    val profileUpdates = UserProfileChangeRequest.Builder()
                        .setDisplayName(name)
                        .build()
                    user?.updateProfile(profileUpdates)?.addOnCompleteListener {
                        saveUserToFirestore(user?.uid ?: "", name, email)
                    }
                } else {
                    dialog.dismiss()
                    val errorMsg = task.exception?.message ?: "Signup failed"
                    Log.e("AuthError", "Signup Failed", task.exception)
                    Toast.makeText(this, "Auth Error: $errorMsg", Toast.LENGTH_LONG).show()
                }
            }
    }

    private fun firebaseAuthWithGoogle(idToken: String) {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        dialog.show()
        auth.signInWithCredential(credential).addOnCompleteListener { task ->
            if (task.isSuccessful) {
                val user = auth.currentUser
                saveUserToFirestore(user?.uid ?: "", user?.displayName ?: "", user?.email ?: "")
            } else {
                dialog.dismiss()
                val errorMsg = task.exception?.message ?: "Auth failed"
                Log.e("AuthError", "Google Auth Failed", task.exception)
                Toast.makeText(this, "Auth Error: $errorMsg", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun saveUserToFirestore(uid: String, name: String, email: String) {
        val userMap = hashMapOf(
            "uid" to uid,
            "name" to name,
            "email" to email,
            "role" to "user"
        )

        db.collection("users").document(uid)
            .set(userMap)
            .addOnSuccessListener {
                dialog.dismiss()
                navigateToHome()
            }
            .addOnFailureListener { e ->
                dialog.dismiss()
                Log.e("FirestoreError", "Failed to save user data", e)
                Toast.makeText(this, "Database Error: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun navigateToHome() {
        Toast.makeText(this, "Success!", Toast.LENGTH_SHORT).show()
        val intent = Intent(this, HomeActivity::class.java)
        startActivity(intent)
        finishAffinity()
    }
}