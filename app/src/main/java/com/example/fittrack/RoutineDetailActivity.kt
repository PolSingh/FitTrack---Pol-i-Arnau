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

    // Variable per al view binding que ens permet accedir als elements del layout
    private lateinit var binding: ActivityRoutineDetailBinding
    // Instàncies de Firestore i FirebaseAuth per accedir a la base de dades i l'autenticació
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    
    // Variables que guarden les dades de la rutina que estem visualitzant
    private var routineId = ""
    private var creatorName = ""
    private var routineTitle = ""

    // Variable que guarda l'anunci recompensat carregat, pot ser null si no s'ha carregat
    private var rewardedAd: com.google.android.gms.ads.rewarded.RewardedAd? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Inflem el layout amb el view binding i el posem com a vista principal
        binding = ActivityRoutineDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Obtenim les dades de la rutina que ens arriben de l'activitat anterior per Intent
        routineId = intent.getStringExtra("routineId") ?: ""
        creatorName = intent.getStringExtra("creatorName") ?: "usuari"
        routineTitle = intent.getStringExtra("routineName") ?: "Rutina"
        
        // Mostrem el títol i el nom del creador a la vista
        binding.tvRoutineTitle.text = routineTitle
        binding.tvCreatorName.text = "Creada por $creatorName"
        // Quan es prem el botó de tornar enrere tanquem l'activitat
        binding.btnBack.setOnClickListener { finish() }

        // Si l'usuari actual és el creador de la rutina amaguem el botó de guardar
        // ja que no té sentit guardar la teva pròpia rutina
        if (intent.getStringExtra("creatorId") == auth.currentUser?.uid) {
            binding.btnSaveRoutine.visibility = android.view.View.GONE
        }

        // Carreguem l'anunci recompensat en segon pla mentre l'usuari veu la pantalla
        loadAd()

        // Quan l'usuari prem el botó de guardar gestionem l'anunci i el guardatge
        binding.btnSaveRoutine.setOnClickListener { 
            if (rewardedAd != null) {
                // Si hi ha un anunci carregat el mostrem abans de guardar la rutina
                rewardedAd?.fullScreenContentCallback = object : com.google.android.gms.ads.FullScreenContentCallback() {
                    override fun onAdDismissedFullScreenContent() {
                        // Quan l'usuari tanca l'anunci guardem la rutina i recarreguem un nou anunci
                        saveRoutineToMyProfile()
                        loadAd()
                    }
                }
                // Mostrem l'anunci a pantalla completa
                rewardedAd?.show(this) { _ -> }
            } else {
                // Si no hi ha anunci disponible guardem la rutina directament
                saveRoutineToMyProfile()
            }
        }

        // Carreguem els detalls de la rutina des de Firestore
        loadRoutineDetails()
    }

    // Funció que carrega un anunci recompensat de Google Ads en segon pla
    private fun loadAd() {
        val adRequest = com.google.android.gms.ads.AdRequest.Builder().build()
        // Usem l'ID de prova de Google per als anuncis recompensats durant el desenvolupament
        com.google.android.gms.ads.rewarded.RewardedAd.load(this, "ca-app-pub-3940256099942544/5224354917", adRequest, object : com.google.android.gms.ads.rewarded.RewardedAdLoadCallback() {
            override fun onAdLoaded(ad: com.google.android.gms.ads.rewarded.RewardedAd) { rewardedAd = ad }
            override fun onAdFailedToLoad(error: com.google.android.gms.ads.LoadAdError) { rewardedAd = null }
        })
    }

    // Funció que copia la rutina d'un altre usuari al perfil de l'usuari actual
    private fun saveRoutineToMyProfile() {
        val myUid = auth.currentUser?.uid ?: return
        // Si no tenim l'id de la rutina no podem fer res
        if (routineId.isEmpty()) return
        
        // Obtenim el document de la rutina original de Firestore
        db.collection("routines").document(routineId).get().addOnSuccessListener { doc ->
            val data = doc.data ?: return@addOnSuccessListener
            // Fem una còpia mutable de les dades per poder modificar-les
            val newRoutine = data.toMutableMap()
            // Canviem l'userId per l'uid de l'usuari actual que l'ha guardat
            newRoutine["userId"] = myUid
            // Posem la data actual com a data de creació de la còpia
            newRoutine["createdAt"] = System.currentTimeMillis()
            
            // Afegim la nova rutina a la col·lecció "routines" amb un id auto-generat
            db.collection("routines").add(newRoutine).addOnSuccessListener {
                Toast.makeText(this, "Rutina guardada amb èxit!", Toast.LENGTH_SHORT).show()
                // Desactivem el botó i canviem el text per indicar que ja s'ha guardat
                binding.btnSaveRoutine.isEnabled = false
                binding.btnSaveRoutine.text = "Guardada"
            }
        }
    }

    // Funció que carrega i mostra els exercicis de la rutina des de Firestore
    private fun loadRoutineDetails() {
        if (routineId.isEmpty()) return
        db.collection("routines").document(routineId).get()
            .addOnSuccessListener { doc ->
                // Obtenim la llista d'exercicis del document, si no n'hi ha usem una llista buida
                val exercises = doc.get("exercises") as? List<Map<String, Any>> ?: emptyList()
                val dp = resources.displayMetrics.density
                
                // Eliminem les vistes anteriors del contenidor per tornar-lo a omplir
                binding.containerExercises.removeAllViews()
                
                // Per cada exercici de la rutina creem les vistes corresponents
                exercises.forEach { ex ->
                    val name = ex["name"] as? String ?: "Exercici"
                    val muscle = ex["muscle"] as? String ?: "Múscul"
                    val sets = ex["sets"] as? List<*> ?: emptyList<Any>()
                    
                    // Layout vertical que conté tota la informació d'un exercici
                    val itemLayout = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { bottomMargin = (24 * dp).toInt() }
                    }
                    
                    // Layout horitzontal per a la capçalera amb imatge, nom i fletxa
                    val headerLayout = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        layoutParams = LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                        ).apply { bottomMargin = (12 * dp).toInt() }
                    }
                    
                    // ImageView per a la imatge de l'exercici, de moment posem un avatar per defecte
                    val iv = ImageView(this).apply {
                        layoutParams = LinearLayout.LayoutParams((64 * dp).toInt(), (64 * dp).toInt()).apply {
                            marginEnd = (16 * dp).toInt()
                        }
                        setImageResource(R.drawable.bg_avatar)
                        // Posar aquí la imatge de l'exercici si la tenim
                    }
                    
                    // Layout vertical per al nom i la informació de sèries de l'exercici
                    val textLayout = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        // Pes 1f perquè ocupi tot l'espai disponible entre la imatge i la fletxa
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    
                    // TextView amb el nom de l'exercici en color accent i negreta
                    val tvName = TextView(this).apply {
                        text = name
                        setTextColor(resources.getColor(R.color.ft_accent, null))
                        textSize = 18f
                        setTypeface(null, android.graphics.Typeface.BOLD)
                    }
                    
                    // TextView amb el nombre de sèries i el temps de descans
                    val tvInfo = TextView(this).apply {
                        text = "${sets.size} series  ⏱ Descanso 1min 0s"
                        setTextColor(resources.getColor(R.color.ft_muted, null))
                        textSize = 14f
                        setPadding(0, (4 * dp).toInt(), 0, 0)
                    }
                    
                    textLayout.addView(tvName)
                    textLayout.addView(tvInfo)
                    
                    // Icona de fletxa cap a la dreta que indica que es pot expandir
                    val arrow = ImageView(this).apply {
                        layoutParams = LinearLayout.LayoutParams((24 * dp).toInt(), (24 * dp).toInt())
                        setImageResource(R.drawable.ic_nav_training)
                        // Girem la icona 270 graus per fer-la apuntar cap avall
                        rotation = 270f
                        setColorFilter(Color.parseColor("#888888"))
                    }
                    
                    // Afegim els elements a la capçalera i la capçalera al layout de l'exercici
                    headerLayout.addView(iv)
                    headerLayout.addView(textLayout)
                    headerLayout.addView(arrow)
                    itemLayout.addView(headerLayout)
                    
                    // Descripció de l'exercici amb el grup muscular que treballa
                    val tvDesc = TextView(this).apply {
                        text = "Realitza el moviment de forma controlada per maximitzar l'estimul a $muscle. Manté la tècnica correcta durant totes les repeticions."
                        setTextColor(resources.getColor(R.color.ft_text, null))
                        textSize = 14f
                        setLineSpacing(4f, 1f)
                    }
                    itemLayout.addView(tvDesc)
                    
                    // Línia divisora per separar cada exercici del següent
                    val divider = View(this).apply {
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1).apply {
                            topMargin = (16 * dp).toInt()
                        }
                        setBackgroundColor(resources.getColor(R.color.ft_card, null))
                    }
                    itemLayout.addView(divider)
                    
                    // Afegim el layout complet de l'exercici al contenidor principal
                    binding.containerExercises.addView(itemLayout)
                }
            }
    }
}