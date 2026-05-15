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

    private var rewardedAd: RewardedAd? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_program_detail)

        val programName = intent.getStringExtra("programName") ?: "Programa"
        val programLevel = intent.getStringExtra("programLevel") ?: ""
        val programRoutines = intent.getIntExtra("programRoutines", 0)

        findViewById<ImageView>(R.id.btnBack).setOnClickListener { finish() }

        val imageText = programName.split(" ").take(3).joinToString("\n").uppercase()
        findViewById<TextView>(R.id.tvDetailImageText).text = imageText
        
        findViewById<TextView>(R.id.tvDetailTitle).text = "$programLevel $programName (Gimnàs)"
        
        loadAd()

        findViewById<android.widget.Button>(R.id.btnSaveProgram).setOnClickListener {
            if (rewardedAd != null) {
                rewardedAd?.fullScreenContentCallback = object : FullScreenContentCallback() {
                    override fun onAdDismissedFullScreenContent() {
                        saveProgram(programName)
                        loadAd()
                    }
                }
                rewardedAd?.show(this) { _ -> }
            } else {
                saveProgram(programName)
            }
        }
    }

    private fun loadAd() {
        val adRequest = AdRequest.Builder().build()
        RewardedAd.load(this, "ca-app-pub-3940256099942544/5224354917", adRequest, object : RewardedAdLoadCallback() {
            override fun onAdLoaded(ad: RewardedAd) {
                rewardedAd = ad
            }
            override fun onAdFailedToLoad(error: LoadAdError) {
                rewardedAd = null
            }
        })
    }

    private fun saveProgram(programName: String) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val db = FirebaseFirestore.getInstance()
        
        val defaultExercises = listOf(
            mapOf(
                "name" to "Press de Banca",
                "muscle" to "Pit",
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
        
        val newRoutine = hashMapOf(
            "userId" to uid,
            "name" to programName,
            "createdAt" to System.currentTimeMillis(),
            "exercises" to defaultExercises
        )
        
        db.collection("routines").add(newRoutine).addOnSuccessListener {
            android.widget.Toast.makeText(this, "Programa guardat a les teves rutines", android.widget.Toast.LENGTH_SHORT).show()
            findViewById<android.widget.Button>(R.id.btnSaveProgram).apply {
                text = "Guardat"
                isEnabled = false
            }
        }
    }
}
