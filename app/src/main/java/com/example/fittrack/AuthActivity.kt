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
    // Variable per saber si estem en mode login o registre
    private var isLogin = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAuthBinding.inflate(layoutInflater)
        setContentView(binding.root)

        updateMode()

        // Botó per canviar entre login i registre
        binding.btnToggleMode.setOnClickListener {
            isLogin = !isLogin
            updateMode()
        }

        binding.btnAction.setOnClickListener {
            val email = binding.etEmail.text.toString().trim()
            val pass = binding.etPassword.text.toString().trim()
            // Comprovem que l'usuari ha omplert els dos camps abans de continuar
            if (email.isEmpty() || pass.isEmpty()) {
                Toast.makeText(this, "Omple tots els camps", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            // Mostrem el loading i desactivem el botó per evitar que es premi dues vegades
            binding.progressBar.visibility = View.VISIBLE
            binding.btnAction.isEnabled = false
            if (isLogin) doLogin(email, pass) else doRegister(email, pass)
        }
    }

    // Actualitza els textos de la pantalla segons si estem en mode login o registre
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
                // Login correcte: comprovem si l'usuari ja ha fet l'onboarding
                // mirant si té el camp "username" al document de Firestore
                val uid = auth.currentUser?.uid ?: return@addOnSuccessListener
                db.collection("users").document(uid).get()
                    .addOnSuccessListener { doc ->
                        binding.progressBar.visibility = View.GONE
                        binding.btnAction.isEnabled = true
                        // Si ja té username anem a Home, si no cal fer l'onboarding primer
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
                        // Si falla la consulta a Firestore enviem a onboarding per si de cas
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

                // Pre-creem el document de l'usuari a Firestore amb les dades bàsiques
                // el username i la resta es completaran durant l'onboarding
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