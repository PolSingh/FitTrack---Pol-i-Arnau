package com.fittrack.app.ui.onboarding

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import com.fittrack.app.databinding.ActivityProBenefitsBinding
import com.fittrack.app.viewmodel.GeneratedProgram
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

class ProBenefitsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProBenefitsBinding
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProBenefitsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val program = intent.getSerializableExtra("program") as? GeneratedProgram
        val plan = intent.getStringExtra("plan") ?: "free"

        binding.btnUpgrade.setOnClickListener {
            // L'usuari vol fer upgrade — torna al paywall per triar PRO/ELITE
            val intent = Intent(this, PaywallActivity::class.java)
            if (program != null) intent.putExtra("program", program)
            startActivity(intent)
            finish()
        }

        binding.btnContinueFree.setOnClickListener {
            // Guarda el pla "free" a Firebase i continua el flux
            val uid = auth.currentUser?.uid
            if (uid != null) {
                db.collection("users").document(uid)
                    .set(mapOf("plan" to "free"), SetOptions.merge())
                    .addOnSuccessListener { Log.d("ProBenefitsActivity", "Plan free saved") }
                    .addOnFailureListener { Log.e("ProBenefitsActivity", "Error saving plan: ${it.message}") }
            }
            // Continua el flux independentment del resultat de Firebase
            val intent = Intent(this, EmailPermissionActivity::class.java)
            intent.putExtra("plan", "free")
            if (program != null) intent.putExtra("program", program)
            startActivity(intent)
            finish()
        }
    }
}