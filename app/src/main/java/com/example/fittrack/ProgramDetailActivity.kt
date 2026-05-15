package com.fittrack.app.ui.home

import android.os.Bundle
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.fittrack.app.R

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.gms.ads.FullScreenContentCallback

class ProgramDetailActivity : AppCompatActivity() {

    // Variable que guarda l'anunci recompensat carregat, pot ser null si no s'ha carregat encara
    private var rewardedAd: RewardedAd? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_program_detail)

        // Obtenim les dades del programa que ens arriben de l'activitat anterior per Intent
        val programName = intent.getStringExtra("programName") ?: "Programa"
        val programLevel = intent.getStringExtra("programLevel") ?: ""
        val programRoutines = intent.getIntExtra("programRoutines", 0)

        // Quan es prem el botó de tornar enrere tanquem l'activitat
        findViewById<ImageView>(R.id.btnBack).setOnClickListener { finish() }

        // Simulem la imatge del programa amb les primeres paraules del nom en majúscules
        val imageText = programName.split(" ").take(3).joinToString("\n").uppercase()
        findViewById<TextView>(R.id.tvDetailImageText).text = imageText
        
        // Mostrem el títol complet amb el nivell, nom i ubicació del programa
        findViewById<TextView>(R.id.tvDetailTitle).text = "$programLevel $programName (Gimnàs)"
        
        // Carreguem l'anunci recompensat en segon pla mentre l'usuari veu la pantalla
        loadAd()

        // Quan l'usuari prem el botó de guardar el programa gestionem l'anunci i el guardatge
        findViewById<android.widget.Button>(R.id.btnSaveProgram).setOnClickListener {
            if (rewardedAd != null) {
                // Si hi ha un anunci carregat, el mostrem abans de guardar el programa
                rewardedAd?.fullScreenContentCallback = object : FullScreenContentCallback() {
                    override fun onAdDismissedFullScreenContent() {
                        // Quan l'usuari tanca l'anunci guardem el programa i recarreguem un nou anunci
                        saveProgram(programName)
                        loadAd()
                    }
                }
                // Mostrem l'anunci a pantalla completa, el callback de recompensa no el necessitem
                rewardedAd?.show(this) { _ -> }
            } else {
                // Si no hi ha anunci disponible guardem el programa directament sense anunci
                saveProgram(programName)
            }
        }
    }

    // Funció que carrega un anunci recompensat de Google Ads en segon pla
    private fun loadAd() {
        val adRequest = AdRequest.Builder().build()
        // Usem l'ID de prova de Google per als anuncis recompensats durant el desenvolupament
        RewardedAd.load(this, "ca-app-pub-3940256099942544/5224354917", adRequest, object : RewardedAdLoadCallback() {
            override fun onAdLoaded(ad: RewardedAd) {
                // Si l'anunci s'ha carregat correctament el guardem per usar-lo després
                rewardedAd = ad
            }
            override fun onAdFailedToLoad(error: LoadAdError) {
                // Si hi ha un error en carregar l'anunci posem la variable a null
                rewardedAd = null
            }
        })
    }

    // Funció que guarda el programa com a nova rutina a Firestore
    private fun saveProgram(programName: String) {
        // Obtenim l'uid de l'usuari actual, si no n'hi ha sortim de la funció
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val db = FirebaseFirestore.getInstance()
        
        // Creem una llista d'exercicis per defecte amb sèries i pesos predefinits
        val defaultExercises = listOf(
            mapOf(
                "name" to "Press de Banca",
                "muscle" to "Pit",
                // Cada sèrie té reps, pes i un booleà per saber si s'ha completat
                "sets" to listOf(
                    mapOf("reps" to 10, "weight" to 60, "completed" to false),
                    mapOf("reps" to 10, "weight" to 60, "completed" to false),
                    mapOf("reps" to 8, "weight" to 65, "completed" to false)
                )
            ),
            mapOf(
                "name" to "Sentadilla",
                "muscle" to "Cames",
                "sets" to listOf(
                    mapOf("reps" to 12, "weight" to 80, "completed" to false),
                    mapOf("reps" to 10, "weight" to 85, "completed" to false)
                )
            )
        )
        
        // Creem el document de la nova rutina amb les dades del programa i els exercicis per defecte
        val newRoutine = hashMapOf(
            "userId" to uid,
            "name" to programName,
            // Guardem la data de creació com a timestamp en mil·lisegons
            "createdAt" to System.currentTimeMillis(),
            "exercises" to defaultExercises
        )
        
        // Afegim la rutina a la col·lecció "routines" de Firestore amb un id auto-generat
        db.collection("routines").add(newRoutine).addOnSuccessListener {
            // Si s'ha guardat correctament mostrem un Toast informatiu a l'usuari
            android.widget.Toast.makeText(this, "Programa guardat a les teves rutines", android.widget.Toast.LENGTH_SHORT).show()
            // Desactivem el botó i canviem el text per indicar que ja s'ha guardat
            findViewById<android.widget.Button>(R.id.btnSaveProgram).apply {
                text = "Guardat"
                isEnabled = false
            }
        }
    }
}