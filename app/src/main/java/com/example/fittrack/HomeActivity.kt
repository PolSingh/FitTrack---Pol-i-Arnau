package com.fittrack.app.ui.home

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.fittrack.app.R
import com.fittrack.app.databinding.ActivityHomeBinding
import com.fittrack.app.ui.home.fragments.FeedFragment
import com.fittrack.app.ui.home.fragments.TrainingFragment
import com.fittrack.app.ui.home.fragments.ProfileFragment
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore

class HomeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHomeBinding
    // Instància de Firestore per accedir a la base de dades
    private val db = FirebaseFirestore.getInstance()

    // Anunci recompensat carregat, pot ser null si encara no ha carregat o ha fallat
    private var rewardedAd: RewardedAd? = null
    // Etiqueta per identificar els logs d'AdMob al Logcat
    private val TAG = "AdMobFitTrack"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Inicialitzar AdMob abans de fer cap petició d'anunci
        MobileAds.initialize(this) {}
        loadRewardedAd()

        // Només carreguem el fragment inicial si és la primera vegada que es crea l'activitat
        if (savedInstanceState == null) {
            loadFragment(FeedFragment())
        }

        // Quan l'usuari selecciona una pestanya de la barra de navegació inferior, canviem el fragment
        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home     -> { loadFragment(FeedFragment()); true }
                R.id.nav_training -> { loadFragment(TrainingFragment()); true }
                R.id.nav_profile  -> { loadFragment(ProfileFragment()); true }
                else -> false
            }
        }

        // Sembrar dades demo si no hi ha posts reals al feed
        seedDemoDataIfNeeded()
    }

    private fun loadRewardedAd() {
        val adRequest = AdRequest.Builder().build()
        // Carreguem l'anunci recompensat amb l'ID de prova d'AdMob
        RewardedAd.load(this, "ca-app-pub-3940256099942544/5224354917", adRequest, object : RewardedAdLoadCallback() {
            override fun onAdFailedToLoad(adError: LoadAdError) {
                // Si falla la càrrega, registrem l'error i posem l'anunci a null
                Log.d(TAG, adError.toString())
                rewardedAd = null
            }
            override fun onAdLoaded(ad: RewardedAd) {
                Log.d(TAG, "Ad was loaded.")
                rewardedAd = ad
                
                // Configurem els callbacks per saber quan l'anunci es tanca o falla en mostrar-se
                rewardedAd?.fullScreenContentCallback = object : FullScreenContentCallback() {
                    override fun onAdDismissedFullScreenContent() {
                        // Quan l'usuari tanca l'anunci, el posem a null i en carreguem un de nou
                        Log.d(TAG, "Ad dismissed fullscreen content.")
                        rewardedAd = null
                        loadRewardedAd()
                    }
                    override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                        // Si l'anunci falla en mostrar-se, el posem a null i intentem carregar-ne un de nou
                        Log.d(TAG, "Ad failed to show fullscreen content.")
                        rewardedAd = null
                        loadRewardedAd()
                    }
                }
            }
        })
    }

    fun showAdThen(onEarnedReward: () -> Unit) {
        if (rewardedAd != null) {
            // Si l'anunci està carregat el mostrem i donem la recompensa quan acabi
            rewardedAd?.show(this) { _ ->
                Log.d(TAG, "User earned the reward.")
                onEarnedReward()
            }
        } else {
            // Si l'anunci no ha carregat, donem la recompensa igualment i intentem carregar-ne un
            Log.d(TAG, "The rewarded ad wasn't ready yet.")
            onEarnedReward() // Regalem la recompensa si no ha carregat
            loadRewardedAd()
        }
    }

    private fun loadFragment(fragment: Fragment) {
        // Substituïm el contingut del contenidor de fragments pel nou fragment indicat
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
    }

    /** Crida des de ProfileFragment → "Comença a registrar" */
    fun switchToTrainingTab() {
        // Seleccionem la pestanya d'entrenament a la barra de navegació i carreguem el fragment
        binding.bottomNav.selectedItemId = R.id.nav_training
        loadFragment(TrainingFragment())
    }

    /**
     * Crea posts i usuaris demo perquè el feed no estigui buit.
     * Només s'executa una vegada (comprova si ja existeixen).
     */
    private fun seedDemoDataIfNeeded() {
        // Comprovem si ja hem sembrat les dades mirant el document "seeded" a la col·lecció "meta"
        db.collection("meta").document("seeded").get()
            .addOnSuccessListener { doc ->
                // Si ja existeix el document, no cal fer res
                if (doc.exists()) return@addOnSuccessListener

                val now = System.currentTimeMillis()
                // Definim els usuaris demo amb els seus camps bàsics de perfil
                val demoUsers = listOf(
                    mapOf("uid" to "demo_u1", "username" to "polsingh_fit",   "photoUrl" to "", "plan" to "pro",   "followers" to 0L, "following" to 0L),
                    mapOf("uid" to "demo_u2", "username" to "arnau_gains",    "photoUrl" to "", "plan" to "free",  "followers" to 0L, "following" to 0L),
                    mapOf("uid" to "demo_u3", "username" to "fitgirl_bcn",    "photoUrl" to "", "plan" to "elite", "followers" to 0L, "following" to 0L),
                    mapOf("uid" to "demo_u4", "username" to "jordi_strong",   "photoUrl" to "", "plan" to "pro",   "followers" to 0L, "following" to 0L),
                    mapOf("uid" to "demo_u5", "username" to "maria_lifts",    "photoUrl" to "", "plan" to "free",  "followers" to 0L, "following" to 0L)
                )

                // Definim els posts demo amb informació d'entrenaments variats
                val demoPosts = listOf(
                    mapOf("userId" to "demo_u1", "username" to "polsingh_fit",  "workoutName" to "Push — Pit + Tríceps",       "duration" to "1h 15min", "volume" to "4.280 kg", "records" to 1L, "likes" to 13L, "comments" to 0L, "timestamp" to (now - 7200_000)),
                    mapOf("userId" to "demo_u3", "username" to "fitgirl_bcn",   "workoutName" to "Cames i Glutis 🔥",           "duration" to "1h 22min", "volume" to "5.640 kg", "records" to 2L, "likes" to 24L, "comments" to 0L, "timestamp" to (now - 28800_000)),
                    mapOf("userId" to "demo_u2", "username" to "arnau_gains",   "workoutName" to "Full Body Dilluns 💪",        "duration" to "55min",    "volume" to "2.100 kg", "records" to 0L, "likes" to 7L,  "comments" to 0L, "timestamp" to (now - 18000_000)),
                    mapOf("userId" to "demo_u4", "username" to "jordi_strong",  "workoutName" to "Pull — Esquena + Bíceps",     "duration" to "1h 05min", "volume" to "3.890 kg", "records" to 1L, "likes" to 11L, "comments" to 0L, "timestamp" to (now - 86400_000)),
                    mapOf("userId" to "demo_u5", "username" to "maria_lifts",   "workoutName" to "Espatlles i Core",            "duration" to "45min",    "volume" to "1.560 kg", "records" to 0L, "likes" to 18L, "comments" to 0L, "timestamp" to (now - 172800_000)),
                    mapOf("userId" to "demo_u1", "username" to "polsingh_fit",  "workoutName" to "Leg Day — Quàdriceps 🦵",    "duration" to "1h 30min", "volume" to "6.120 kg", "records" to 3L, "likes" to 32L, "comments" to 0L, "timestamp" to (now - 259200_000))
                )

                // Comentaris demo associats als primers posts per la seva posició a la llista
                val demoComments = mapOf(
                    0 to listOf(
                        mapOf("username" to "arnau_gains", "text" to "Bona sessió tio! 💪", "timestamp" to (now - 7000_000)),
                        mapOf("username" to "fitgirl_bcn", "text" to "Quant volum! Impressionant 🔥", "timestamp" to (now - 6500_000))
                    ),
                    1 to listOf(
                        mapOf("username" to "polsingh_fit", "text" to "Les cames ahir, avui no puc caminar 😂", "timestamp" to (now - 27000_000))
                    ),
                    2 to listOf(
                        mapOf("username" to "maria_lifts", "text" to "Full body és la millor rutina per guanyar fuerza!", "timestamp" to (now - 17000_000))
                    )
                )

                // Guardar usuaris demo a Firestore com a perfils públics
                demoUsers.forEach { user ->
                    val uid = user["uid"] as String
                    db.collection("users").document(uid).set(user)
                }

                // Guardar posts demo i els seus comentaris associats
                demoPosts.forEachIndexed { index, post ->
                    db.collection("posts").add(post)
                        .addOnSuccessListener { docRef ->
                            // Afegir comentaris demo als primers posts i actualitzar el comptador
                            demoComments[index]?.forEach { comment ->
                                docRef.collection("comments").add(comment)
                                // Actualitzar comptador de comentaris
                                if (demoComments[index]!!.isNotEmpty()) {
                                    docRef.update("comments", demoComments[index]!!.size.toLong())
                                }
                            }
                        }
                }

                // Marquem el document "seeded" perquè no es torni a executar mai més
                db.collection("meta").document("seeded").set(mapOf("done" to true))
            }
    }
}