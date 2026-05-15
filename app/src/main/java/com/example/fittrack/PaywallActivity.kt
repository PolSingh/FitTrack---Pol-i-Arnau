package com.fittrack.app.ui.onboarding

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import com.fittrack.app.databinding.ActivityPaywallBinding
import com.fittrack.app.viewmodel.GeneratedProgram
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

class PaywallActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPaywallBinding
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private var isNavigating = false

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPaywallBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val program = intent.getSerializableExtra("program") as? GeneratedProgram

        binding.btnFree.setOnClickListener {
            if (!isNavigating) selectPlan("free", program)
        }
        binding.btnPro.setOnClickListener {
            if (!isNavigating) selectPlan("pro", program)
        }
        binding.btnElite.setOnClickListener {
            if (!isNavigating) selectPlan("elite", program)
        }
    }

    private fun selectPlan(plan: String, program: GeneratedProgram?) {
        if (isNavigating) return
        isNavigating = true
        setButtonsEnabled(false)
        showLoading(true)

        val uid = auth.currentUser?.uid

        if (uid == null) {
            Log.w("PaywallActivity", "No user logged in, navigating anyway")
            showLoading(false)
            navigateNext(plan, program)
            return
        }

        // Guardar el pla a Firebase. Si falla, naveguem igualment.
        db.collection("users").document(uid)
            .set(mapOf("plan" to plan), SetOptions.merge())
            .addOnSuccessListener {
                Log.d("PaywallActivity", "Plan saved: $plan")
                showLoading(false)
                navigateNext(plan, program)
            }
            .addOnFailureListener { e ->
                Log.e("PaywallActivity", "Error saving plan: ${e.message}")
                showLoading(false)
                navigateNext(plan, program)
            }
    }

    private fun setButtonsEnabled(enabled: Boolean) {
        binding.btnFree.isEnabled = enabled
        binding.btnPro.isEnabled = enabled
        binding.btnElite.isEnabled = enabled
    }

    private fun showLoading(show: Boolean) {
        // Mostrem/amaguem el progressBar si existeix al layout, si no, ignorem
        try {
            binding.root.findViewWithTag<View>("paywallProgress")?.visibility =
                if (show) View.VISIBLE else View.GONE
        } catch (_: Exception) {}
    }

    private fun navigateNext(plan: String, program: GeneratedProgram?) {
        when (plan) {
            "free" -> {
                // Pla gratuït: mostra pantalla de beneficis PRO (cross-sell)
                val intent = Intent(this, ProBenefitsActivity::class.java)
                intent.putExtra("plan", plan)
                if (program != null) intent.putExtra("program", program)
                startActivity(intent)
            }
            else -> {
                // Pla PRO o ELITE: continua el flux d'onboarding
                val intent = Intent(this, EmailPermissionActivity::class.java)
                intent.putExtra("plan", plan)
                if (program != null) intent.putExtra("program", program)
                startActivity(intent)
            }
        }
        finish()
    }
}