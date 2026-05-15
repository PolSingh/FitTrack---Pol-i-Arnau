package com.fittrack.app.ui.home

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.bumptech.glide.Glide
import com.fittrack.app.R
import com.fittrack.app.databinding.ActivityRoutineDetailBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class RoutineDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRoutineDetailBinding
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    
    private var routineId = ""
    private var creatorName = ""
    private var routineTitle = ""

    private var rewardedAd: com.google.android.gms.ads.rewarded.RewardedAd? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRoutineDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        routineId = intent.getStringExtra("routineId") ?: ""
        creatorName = intent.getStringExtra("creatorName") ?: "usuari"
        routineTitle = intent.getStringExtra("routineName") ?: "Rutina"
        
        binding.tvRoutineTitle.text = routineTitle
        binding.tvCreatorName.text = "Creada por $creatorName"
        binding.btnBack.setOnClickListener { finish() }

        if (intent.getStringExtra("creatorId") == auth.currentUser?.uid) {
            binding.btnSaveRoutine.visibility = android.view.View.GONE
        }

        loadAd()

        binding.btnSaveRoutine.setOnClickListener { 
            if (rewardedAd != null) {
                rewardedAd?.fullScreenContentCallback = object : com.google.android.gms.ads.FullScreenContentCallback() {
                    override fun onAdDismissedFullScreenContent() {
                        saveRoutineToMyProfile()
                        loadAd()
                    }
                }
                rewardedAd?.show(this) { _ -> }
            } else {
                saveRoutineToMyProfile()
            }
        }

        loadRoutineDetails()
    }

    private fun loadAd() {
        val adRequest = com.google.android.gms.ads.AdRequest.Builder().build()
        com.google.android.gms.ads.rewarded.RewardedAd.load(this, "ca-app-pub-3940256099942544/5224354917", adRequest, object : com.google.android.gms.ads.rewarded.RewardedAdLoadCallback() {
            override fun onAdLoaded(ad: com.google.android.gms.ads.rewarded.RewardedAd) { rewardedAd = ad }
            override fun onAdFailedToLoad(error: com.google.android.gms.ads.LoadAdError) { rewardedAd = null }
        })
    }

    private fun saveRoutineToMyProfile() {
        val myUid = auth.currentUser?.uid ?: return
        if (routineId.isEmpty()) return
        
        db.collection("routines").document(routineId).get().addOnSuccessListener { doc ->
            val data = doc.data ?: return@addOnSuccessListener
            val newRoutine = data.toMutableMap()
            newRoutine["userId"] = myUid
            newRoutine["createdAt"] = System.currentTimeMillis()
            
            db.collection("routines").add(newRoutine).addOnSuccessListener {
                Toast.makeText(this, "Rutina guardada amb èxit!", Toast.LENGTH_SHORT).show()
                binding.btnSaveRoutine.isEnabled = false
                binding.btnSaveRoutine.text = "Guardada"
            }
        }
    }

    private fun loadRoutineDetails() {
        if (routineId.isEmpty()) return
        db.collection("routines").document(routineId).get()
            .addOnSuccessListener { doc ->
                val exercises = doc.get("exercises") as? List<Map<String, Any>> ?: emptyList()
                val dp = resources.displayMetrics.density
                
                binding.containerExercises.removeAllViews()
                
                exercises.forEach { ex ->
                    val name = ex["name"] as? String ?: "Exercici"
                    val muscle = ex["muscle"] as? String ?: "Múscul"
                    val sets = ex["sets"] as? List<*> ?: emptyList<Any>()
                    
                    val itemLayout = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { bottomMargin = (24 * dp).toInt() }
                    }
                    
                    val headerLayout = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { bottomMargin = (12 * dp).toInt() }
                    }
                    
                    val iv = ImageView(this).apply {
                        layoutParams = LinearLayout.LayoutParams((64 * dp).toInt(), (64 * dp).toInt()).apply {
                            marginEnd = (16 * dp).toInt()
                        }
                        setImageResource(R.drawable.bg_avatar)
                        // Posar aquí la imatge de l'exercici si la tenim
                    }
                    
                    val textLayout = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    
                    val tvName = TextView(this).apply {
                        text = name
                        setTextColor(resources.getColor(R.color.ft_accent, null))
                        textSize = 18f
                        setTypeface(null, android.graphics.Typeface.BOLD)
                    }
                    
                    val tvInfo = TextView(this).apply {
                        text = "${sets.size} series  ⏱ Descanso 1min 0s"
                        setTextColor(resources.getColor(R.color.ft_muted, null))
                        textSize = 14f
                        setPadding(0, (4 * dp).toInt(), 0, 0)
                    }
                    
                    textLayout.addView(tvName)
                    textLayout.addView(tvInfo)
                    
                    val arrow = ImageView(this).apply {
                        layoutParams = LinearLayout.LayoutParams((24 * dp).toInt(), (24 * dp).toInt())
                        setImageResource(R.drawable.ic_nav_training) // dummy icon
                        rotation = 270f
                        setColorFilter(Color.parseColor("#888888"))
                    }
                    
                    headerLayout.addView(iv)
                    headerLayout.addView(textLayout)
                    headerLayout.addView(arrow)
                    
                    itemLayout.addView(headerLayout)
                    
                    // Descripció (dummy o real)
                    val tvDesc = TextView(this).apply {
                        text = "Realitza el moviment de forma controlada per maximitzar l'estimul a $muscle. Manté la tècnica correcta durant totes les repeticions."
                        setTextColor(resources.getColor(R.color.ft_text, null))
                        textSize = 14f
                        setLineSpacing(4f, 1f)
                    }
                    itemLayout.addView(tvDesc)
                    
                    val divider = View(this).apply {
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1).apply {
                            topMargin = (16 * dp).toInt()
                        }
                        setBackgroundColor(resources.getColor(R.color.ft_card, null))
                    }
                    itemLayout.addView(divider)
                    
                    binding.containerExercises.addView(itemLayout)
                }
            }
    }
}
