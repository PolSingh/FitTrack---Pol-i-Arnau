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

    // Variable per al view binding que ens permet accedir als elements del layout
    private lateinit var binding: ActivityProBenefitsBinding
    // Instància de Firestore per guardar el pla de l'usuari a la base de dades
    private val db = FirebaseFirestore.getInstance()
    // Instància de FirebaseAuth per obtenir l'usuari que està connectat
    private val auth = FirebaseAuth.getInstance()

    // Suprimim el warning de mètode deprecated perquè el necessitem per compatibilitat
    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Inflem el layout amb el view binding i el posem com a vista principal
        binding = ActivityProBenefitsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Obtenim el programa generat que ve de l'activitat anterior per Intent
        val program = intent.getSerializableExtra("program") as? GeneratedProgram
        // Obtenim el pla seleccionat, si no n'hi ha posem "free" per defecte
        val plan = intent.getStringExtra("plan") ?: "free"

        binding.btnUpgrade.setOnClickListener {
            // L'usuari vol fer upgrade — torna al paywall per triar PRO/ELITE
            val intent = Intent(this, PaywallActivity::class.java)
            // Passem el programa a la nova activitat per no perdre les dades
            if (program != null) intent.putExtra("program", program)
            startActivity(intent)
            // Tanquem aquesta activitat per no poder tornar-hi amb el botó de retrocés
            finish()
        }

        binding.btnContinueFree.setOnClickListener {
            // Guarda el pla "free" a Firebase i continua el flux
            val uid = auth.currentUser?.uid
            // Només guardem si l'usuari està autenticat, si no saltem directament al flux
            if (uid != null) {
                // Usem SetOptions.merge() per no sobreescriure els altres camps del document
                db.collection("users").document(uid)
                    .set(mapOf("plan" to "free"), SetOptions.merge())
                    .addOnSuccessListener { Log.d("ProBenefitsActivity", "Plan free saved") }
                    .addOnFailureListener { Log.e("ProBenefitsActivity", "Error saving plan: ${it.message}") }
            }
            // Continua el flux independentment del resultat de Firebase
            // Naveguem a EmailPermissionActivity passant el pla i el programa per Intent
            val intent = Intent(this, EmailPermissionActivity::class.java)
            intent.putExtra("plan", "free")
            if (program != null) intent.putExtra("program", program)
            startActivity(intent)
            // Tanquem aquesta activitat per no poder tornar-hi amb el botó de retrocés
            finish()
        }
    }
}