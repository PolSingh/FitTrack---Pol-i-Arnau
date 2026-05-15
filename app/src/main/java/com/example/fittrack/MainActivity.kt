package com.fittrack.app.ui

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.fittrack.app.ui.auth.AuthActivity
import com.fittrack.app.ui.home.HomeActivity
import com.fittrack.app.ui.onboarding.WelcomeSliderActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Obtenim l'usuari actual de Firebase, serà null si no ha iniciat sessió
        val user = FirebaseAuth.getInstance().currentUser

        if (user == null) {
            // Si no hi ha usuari autenticat, el redirigim a la pantalla d'autenticació
            startActivity(Intent(this, AuthActivity::class.java))
            finish()
            return
        }

        // Si l'usuari està autenticat, consultem el seu document a Firestore per saber on enviar-lo
        FirebaseFirestore.getInstance()
            .collection("users")
            .document(user.uid)
            .get()
            .addOnSuccessListener { doc ->
                // Comprovem si l'usuari ja té nom d'usuari o ha completat l'onboarding
                val hasUsername = doc.exists() && doc.getString("username") != null
                val onboardingDone = doc.getBoolean("onboardingCompleted") == true
                if (hasUsername || onboardingDone) {
                    // Si ja ha fet l'onboarding, anem directament a la pantalla principal
                    startActivity(Intent(this, HomeActivity::class.java))
                } else {
                    // Si no ha fet l'onboarding, el portem al slider de benvinguda
                    startActivity(Intent(this, WelcomeSliderActivity::class.java))
                }
                finish()
            }
            .addOnFailureListener {
                // Si hi ha un error llegint Firestore, redirigim a la pantalla d'autenticació per seguretat
                startActivity(Intent(this, AuthActivity::class.java))
                finish()
            }
    }
}