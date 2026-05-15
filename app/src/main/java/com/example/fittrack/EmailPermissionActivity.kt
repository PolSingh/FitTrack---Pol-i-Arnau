package com.fittrack.app.ui.onboarding

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.fittrack.app.databinding.ActivityEmailPermissionBinding

class EmailPermissionActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEmailPermissionBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEmailPermissionBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Tant si l'usuari accepta com si salta, anem a la mateixa pantalla
        // en un cas real aquí guardaríem la preferència de l'usuari a Firestore
        binding.btnAllow.setOnClickListener {
            next()
        }

        binding.btnSkip.setOnClickListener {
            next()
        }
    }

    // Anem al següent pas de l'onboarding: sincronització de contactes
    private fun next() {
        startActivity(Intent(this, ContactSyncActivity::class.java))
        finish()
    }
}