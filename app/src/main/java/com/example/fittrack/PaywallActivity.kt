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

    // Variable per al view binding que ens permet accedir als elements del layout
    private lateinit var binding: ActivityPaywallBinding
    // Instància de Firestore per guardar el pla de l'usuari a la base de dades
    private val db = FirebaseFirestore.getInstance()
    // Instància de FirebaseAuth per obtenir l'usuari que està connectat
    private val auth = FirebaseAuth.getInstance()
    // Variable per controlar que no es pugui navegar dues vegades a la vegada
    private var isNavigating = false

    // Suprimim el warning de mètode deprecated perquè el necessitem per compatibilitat
    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Inflem el layout amb el view binding i el posem com a vista principal
        binding = ActivityPaywallBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Obtenim el programa generat que ve de l'activitat anterior per Intent
        val program = intent.getSerializableExtra("program") as? GeneratedProgram

        // Quan l'usuari prem el botó gratuït, si no estem navegant, seleccionem el pla free
        binding.btnFree.setOnClickListener {
            if (!isNavigating) selectPlan("free", program)
        }
        // Quan l'usuari prem el botó PRO, si no estem navegant, seleccionem el pla pro
        binding.btnPro.setOnClickListener {
            if (!isNavigating) selectPlan("pro", program)
        }
        // Quan l'usuari prem el botó ELITE, si no estem navegant, seleccionem el pla elite
        binding.btnElite.setOnClickListener {
            if (!isNavigating) selectPlan("elite", program)
        }
    }

    // Funció que gestiona la selecció del pla i el guarda a Firebase
    private fun selectPlan(plan: String, program: GeneratedProgram?) {
        // Si ja estem navegant sortim per evitar doble clics
        if (isNavigating) return
        isNavigating = true
        // Desactivem els botons per evitar que l'usuari pugui clicar mentre es carrega
        setButtonsEnabled(false)
        // Mostrem l'indicador de càrrega mentre guardem el pla
        showLoading(true)

        // Obtenim l'uid de l'usuari actual, si no n'hi ha serà null
        val uid = auth.currentUser?.uid

        // Si l'usuari no està autenticat, naveguem igualment sense guardar res
        if (uid == null) {
            Log.w("PaywallActivity", "No user logged in, navigating anyway")
            showLoading(false)
            navigateNext(plan, program)
            return
        }

        // Guardar el pla a Firebase. Si falla, naveguem igualment.
        // Usem SetOptions.merge() per no sobreescriure els altres camps del document
        db.collection("users").document(uid)
            .set(mapOf("plan" to plan), SetOptions.merge())
            .addOnSuccessListener {
                // Si s'ha guardat correctament, amaguem la càrrega i naveguem
                Log.d("PaywallActivity", "Plan saved: $plan")
                showLoading(false)
                navigateNext(plan, program)
            }
            .addOnFailureListener { e ->
                // Si hi ha un error, ho registrem però naveguem igualment per no bloquejar l'usuari
                Log.e("PaywallActivity", "Error saving plan: ${e.message}")
                showLoading(false)
                navigateNext(plan, program)
            }
    }

    // Funció que activa o desactiva els tres botons de selecció de pla
    private fun setButtonsEnabled(enabled: Boolean) {
        binding.btnFree.isEnabled = enabled
        binding.btnPro.isEnabled = enabled
        binding.btnElite.isEnabled = enabled
    }

    // Funció que mostra o amaga el progressBar de càrrega si existeix al layout
    private fun showLoading(show: Boolean) {
        // Fem servir try-catch per si la vista no existeix al layout no peti l'aplicació
        try {
            binding.root.findViewWithTag<View>("paywallProgress")?.visibility =
                if (show) View.VISIBLE else View.GONE
        } catch (_: Exception) {}
    }

    // Funció que navega a la pantalla corresponent segons el pla seleccionat
    private fun navigateNext(plan: String, program: GeneratedProgram?) {
        when (plan) {
            "free" -> {
                // Pla gratuït: mostra pantalla de beneficis PRO (cross-sell)
                val intent = Intent(this, ProBenefitsActivity::class.java)
                // Passem el pla i el programa a la nova activitat per Intent
                intent.putExtra("plan", plan)
                if (program != null) intent.putExtra("program", program)
                startActivity(intent)
            }
            else -> {
                // Pla PRO o ELITE: continua el flux d'onboarding
                val intent = Intent(this, EmailPermissionActivity::class.java)
                // Passem el pla i el programa a la nova activitat per Intent
                intent.putExtra("plan", plan)
                if (program != null) intent.putExtra("program", program)
                startActivity(intent)
            }
        }
        // Tanquem l'activitat actual per no poder tornar enrere amb el botó de retrocés
        finish()
    }
}