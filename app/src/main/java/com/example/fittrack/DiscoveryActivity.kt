package com.fittrack.app.ui.onboarding

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import com.fittrack.app.databinding.ActivityDiscoveryBinding
import com.fittrack.app.ui.home.HomeActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

class DiscoveryActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDiscoveryBinding
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDiscoveryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnContinue.setOnClickListener {
            val uid = auth.currentUser?.uid
            if (uid != null) {
                // Marquem l'onboarding com a completat a Firestore amb SetOptions.merge()
                // per no sobreescriure els altres camps que ja té el document
                db.collection("users").document(uid)
                    .set(mapOf("onboardingCompleted" to true), SetOptions.merge())
                    .addOnSuccessListener { Log.d("DiscoveryActivity", "onboardingCompleted saved") }
                    .addOnFailureListener { Log.e("DiscoveryActivity", "Error: ${it.message}") }
            }
            // Anem a HomeActivity i esborrem tot el back stack perquè l'usuari
            // no pugui tornar enrere a l'onboarding prement el botó "enrere"
            startActivity(Intent(this, HomeActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            })
        }
    }
}