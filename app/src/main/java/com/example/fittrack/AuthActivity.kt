package com.fittrack.app.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.fittrack.app.databinding.ActivityAuthBinding
import com.fittrack.app.ui.home.HomeActivity
import com.fittrack.app.ui.onboarding.OnboardingActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class AuthActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAuthBinding
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()
    private var isLogin = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAuthBinding.inflate(layoutInflater)
        setContentView(binding.root)

        updateMode()

        binding.btnToggleMode.setOnClickListener {
            isLogin = !isLogin
            updateMode()
        }

        binding.btnAction.setOnClickListener {
            val email = binding.etEmail.text.toString().trim()
            val pass = binding.etPassword.text.toString().trim()
            if (email.isEmpty() || pass.isEmpty()) {
                Toast.makeText(this, "Omple tots els camps", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            binding.progressBar.visibility = View.VISIBLE
            binding.btnAction.isEnabled = false
            if (isLogin) doLogin(email, pass) else doRegister(email, pass)
        }
    }

    private fun updateMode() {
        if (isLogin) {
            binding.tvTitle.text = "Benvingut de nou"
            binding.tvSubtitle.text = "Inicia sessió per continuar"
            binding.btnAction.text = "Iniciar sessió"
            binding.btnToggleMode.text = "Nou aquí? Registra't"
        } else {
            binding.tvTitle.text = "Crea el teu compte"
            binding.tvSubtitle.text = "Comença el teu viatge fitness"
            binding.btnAction.text = "Registrar-se"
            binding.btnToggleMode.text = "Ja tens compte? Inicia sessió"
        }
    }

    private fun doLogin(email: String, pass: String) {
        auth.signInWithEmailAndPassword(email, pass)
            .addOnSuccessListener {
                // LOGIN: comprova si ja ha fet l'onboarding
                val uid = auth.currentUser?.uid ?: return@addOnSuccessListener
                db.collection("users").document(uid).get()
                    .addOnSuccessListener { doc ->
                        binding.progressBar.visibility = View.GONE
                        binding.btnAction.isEnabled = true
                        if (doc.exists() && doc.getString("username") != null) {
                            startActivity(Intent(this, HomeActivity::class.java))
                        } else {
                            startActivity(Intent(this, OnboardingActivity::class.java))
                        }
                        finish()
                    }
                    .addOnFailureListener {
                        binding.progressBar.visibility = View.GONE
                        binding.btnAction.isEnabled = true
                        startActivity(Intent(this, OnboardingActivity::class.java))
                        finish()
                    }
            }
            .addOnFailureListener {
                binding.progressBar.visibility = View.GONE
                binding.btnAction.isEnabled = true
                Toast.makeText(this, "Error: ${it.message}", Toast.LENGTH_LONG).show()
            }
    }

    private fun doRegister(email: String, pass: String) {
        auth.createUserWithEmailAndPassword(email, pass)
            .addOnSuccessListener {
                val uid = auth.currentUser?.uid

                // Pre-crea document d'usuari a Firestore
                if (uid != null) {
                    db.collection("users").document(uid).set(
                        mapOf(
                            "email"         to email,
                            "contactSynced" to false,
                            "createdAt"     to System.currentTimeMillis()
                        )
                    )
                }

                binding.progressBar.visibility = View.GONE
                binding.btnAction.isEnabled = true
                Toast.makeText(this, "Benvingut/da a FitTrack!", Toast.LENGTH_SHORT).show()
                startActivity(Intent(this, OnboardingActivity::class.java))
                finish()
            }
            .addOnFailureListener {
                binding.progressBar.visibility = View.GONE
                binding.btnAction.isEnabled = true
                Toast.makeText(this, "Error: ${it.message}", Toast.LENGTH_LONG).show()
            }
    }
}
