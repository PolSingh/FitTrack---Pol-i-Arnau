package com.fittrack.app.ui.home.fragments

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.fittrack.app.R
import com.fittrack.app.databinding.FragmentProfileBinding
import com.fittrack.app.ui.auth.AuthActivity
import com.fittrack.app.ui.home.EditProfileActivity
import com.fittrack.app.ui.home.WorkoutDetailActivity
import com.fittrack.app.ui.home.fragments.FeedAdapter
import com.fittrack.app.ui.home.fragments.FeedPost
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query

class ProfileFragment : Fragment() {

    // Variable nullable per al binding, usem el patró _binding per evitar memory leaks
    private var _binding: FragmentProfileBinding? = null
    // Propietat que accedeix al binding sempre que no sigui null, si ho és peta
    private val binding get() = _binding!!
    // Instàncies de Firestore i FirebaseAuth per accedir a la base de dades i l'autenticació
    private val db   = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    // Dades per al chart (últims 3 mesos)
    // Llista que guarda els entrenaments del chart com a mapes de clau-valor
    private val chartWorkouts = mutableListOf<Map<String, Any>>()
    // Variable que guarda quina pestanya del chart està activa, per defecte és "volume"
    private var activeChartTab = "volume"  // "duration" | "volume" | "reps"

    // Launcher per detectar quan torna de EditProfileActivity i refrescar
    // Quan el resultat és OK, recarreguem el perfil per mostrar els canvis
    private val editProfileLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            loadProfile()
        }
    }

    // Inflem el layout del fragment i retornem la vista arrel
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Quan es prem el botó de configuració mostrem el menú d'opcions
        binding.btnSettings.setOnClickListener { showSettingsMenu() }
        // Quan es prem el botó d'editar obrim l'EditProfileActivity amb el launcher
        binding.btnEdit.setOnClickListener {
            editProfileLauncher.launch(Intent(requireContext(), EditProfileActivity::class.java))
        }
        // Quan es prem el botó de compartir enviem un text amb el nom de l'app
        binding.btnShare.setOnClickListener {
            val text = "Segueix-me a FitTrack! 💪"
            val i = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
            startActivity(Intent.createChooser(i, "Compartir perfil"))
        }

        // Grid d'informació: cada targeta obre la seva activitat corresponent
        binding.cardStats.setOnClickListener {
            startActivity(Intent(requireContext(), com.fittrack.app.ui.home.StatsActivity::class.java))
        }
        binding.cardMedidas.setOnClickListener {
            startActivity(Intent(requireContext(), com.fittrack.app.ui.home.MedidasActivity::class.java))
        }
        // El calendari encara no està implementat, mostrem un Toast provisional
        binding.cardCalendario.setOnClickListener {
            Toast.makeText(requireContext(), "Calendari — aviat!", Toast.LENGTH_SHORT).show()
        }
        binding.cardExercises.setOnClickListener {
            startActivity(Intent(requireContext(), com.fittrack.app.ui.home.ExercisesActivity::class.java))
        }

        // Seguidors / Seguint clicables: obren la llista de seguidors/seguint
        binding.layoutFollowers.setOnClickListener { openFollowersList(0) }
        binding.layoutFollowing.setOnClickListener { openFollowersList(1) }

        // Funció local per canviar la pestanya activa del chart i actualitzar els estils
        fun selectTab(tab: String) {
            activeChartTab = tab
            // Agafem els drawables per al fons de la pestanya activa i inactiva
            val active   = resources.getDrawable(R.drawable.bg_tab_active,   null)
            val inactive = resources.getDrawable(R.drawable.bg_tab_inactive, null)
            // Posem el fons correcte a cada pestanya segons quina és l'activa
            binding.tabDuration.background  = if (tab == "duration") active else inactive
            binding.tabVolume.background    = if (tab == "volume")   active else inactive
            binding.tabReps.background      = if (tab == "reps")     active else inactive
            // Canviem el color del text: blanc si és activa, gris si és inactiva
            binding.tabDuration.setTextColor(if (tab == "duration") resources.getColor(R.color.white, null) else resources.getColor(R.color.ft_text, null))
            binding.tabVolume.setTextColor(  if (tab == "volume")   resources.getColor(R.color.white, null) else resources.getColor(R.color.ft_text, null))
            binding.tabReps.setTextColor(    if (tab == "reps")     resources.getColor(R.color.white, null) else resources.getColor(R.color.ft_text, null))
            // Redibuixem el chart amb les dades de la pestanya seleccionada
            drawChart()
        }
        // Assignem el listener de clic a cada pestanya del chart
        binding.tabDuration.setOnClickListener { selectTab("duration") }
        binding.tabVolume.setOnClickListener   { selectTab("volume")   }
        binding.tabReps.setOnClickListener     { selectTab("reps")     }
        // Seleccionem la pestanya de volum per defecte en iniciar el fragment
        selectTab("volume")

        // Quan es prem el text de "Comença a registrar" canviem a la pestanya d'entrenament
        binding.tvStartTracking.setOnClickListener {
            (requireActivity() as? com.fittrack.app.ui.home.HomeActivity)?.switchToTrainingTab()
        }

        // Carreguem el perfil i l'historial d'entrenaments en crear la vista
        loadProfile()
        loadWorkoutHistory()
    }

    // Funció que obre la llista de seguidors/seguint passant l'uid, el nom i la pestanya inicial
    private fun openFollowersList(tab: Int) {
        val uid      = auth.currentUser?.uid ?: return
        val username = binding.tvUsernameMain.text?.toString() ?: "usuari"
        val intent   = Intent(requireContext(), com.fittrack.app.ui.home.FollowersListActivity::class.java)
        intent.putExtra("userId",   uid)
        intent.putExtra("username", username)
        // Passem quina pestanya volem que es mostri primer (0 = seguidors, 1 = seguint)
        intent.putExtra("startTab", tab)
        startActivity(intent)
    }

    // Quan el fragment torna a ser visible recarreguem el perfil i l'historial
    override fun onResume() {
        super.onResume()
        loadProfile()
        loadWorkoutHistory()
    }

    // Funció que carrega les dades del perfil de l'usuari des de Firestore
    private fun loadProfile() {
        val uid = auth.currentUser?.uid ?: return

        // Obtenim el document de l'usuari de la col·lecció "users"
        db.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                // Si el fragment ja no està afegit a l'activitat no fem res per evitar errors
                if (!isAdded) return@addOnSuccessListener
                // Obtenim el nom d'usuari, si no n'hi ha usem el de l'email o "usuari"
                val username  = doc.getString("username")
                    ?: auth.currentUser?.email?.substringBefore("@") ?: "usuari"
                val photoUrl  = doc.getString("photoUrl") ?: ""
                val followers = (doc.getLong("followers") ?: 0).toInt()
                val following = (doc.getLong("following") ?: 0).toInt()
                val plan      = doc.getString("plan") ?: "free"

                // Actualitzem les vistes amb les dades obtingudes de Firestore
                binding.tvUsernameHeader.text = username
                binding.tvUsernameMain.text   = username
                binding.tvFollowers.text      = followers.toString()
                binding.tvFollowing.text      = following.toString()

                // Biografia: la mostrem si té contingut, la amaguem si és buida
                val bio = doc.getString("bio") ?: ""
                if (bio.isNotEmpty()) {
                    binding.tvBio.text       = bio
                    binding.tvBio.visibility = View.VISIBLE
                } else {
                    binding.tvBio.visibility = View.GONE
                }

                // Avatar: suporta URL normal i Base64
                // Posem la primera lletra del nom com a avatar de text per defecte
                binding.tvAvatar.text = username.firstOrNull()?.uppercaseChar()?.toString() ?: "U"
                if (photoUrl.isNotEmpty()) {
                    // Si hi ha foto, mostrem la imatge i amaguem el text de l'avatar
                    binding.ivProfilePhoto.visibility = View.VISIBLE
                    binding.tvAvatar.visibility       = View.GONE
                    if (photoUrl.startsWith("data:image")) {
                        // Si la foto és en Base64 la decodifiquem i la carreguem amb Glide
                        try {
                            val base64Data = photoUrl.substringAfter(",")
                            val bytes = android.util.Base64.decode(base64Data, android.util.Base64.DEFAULT)
                            val bmp = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            Glide.with(this).load(bmp).circleCrop().into(binding.ivProfilePhoto)
                        } catch (e: Exception) {
                            // Si hi ha un error amb el Base64 mostrem la lletra de l'avatar
                            binding.ivProfilePhoto.visibility = View.GONE
                            binding.tvAvatar.visibility       = View.VISIBLE
                        }
                    } else {
                        // Si és una URL normal, la carreguem directament amb Glide en cercle
                        Glide.with(this).load(photoUrl).circleCrop().into(binding.ivProfilePhoto)
                    }
                } else {
                    // Si no hi ha foto mostrem la lletra de l'avatar i amaguem la imatge
                    binding.ivProfilePhoto.visibility = View.GONE
                    binding.tvAvatar.visibility       = View.VISIBLE
                }

                // Mostrem la badge del pla de l'usuari (PRO o ELITE) si no és gratuït
                val planText = when (plan) {
                    "pro"   -> "⚡ PRO"
                    "elite" -> "👑 ELITE"
                    else    -> null
                }
                if (planText != null) {
                    binding.tvPlanBadge.text = planText
                    binding.tvPlanBadge.visibility = View.VISIBLE
                } else {
                    binding.tvPlanBadge.visibility = View.GONE
                }
            }

        // Obtenim tots els entrenaments de l'usuari per calcular les estadístiques
        db.collection("workouts")
            .whereEqualTo("userId", uid)
            .get()
            .addOnSuccessListener { docs ->
                if (!isAdded) return@addOnSuccessListener
                val count       = docs.size()
                // Sumem el volum total de tots els entrenaments
                val totalVolume = docs.sumOf { it.getDouble("volumeKg") ?: 0.0 }
                // Sumem el total de sèries de tots els entrenaments
                val totalSets   = docs.sumOf { (it.getLong("totalSets") ?: 0).toInt() }

                // Actualitzem les vistes d'estadístiques amb els valors calculats
                binding.tvWorkoutCount.text   = count.toString()
                binding.tvStatWorkouts.text   = count.toString()
                binding.tvStatVolume.text     = "${"%.0f".format(totalVolume)} kg"
                binding.tvStatSets.text       = totalSets.toString()
            }
    }

    // Funció que carrega l'historial d'entrenaments per al chart i la llista
    private fun loadWorkoutHistory() {
        val uid = auth.currentUser?.uid ?: return

        // Dades per al chart segueixen venint de workouts
        db.collection("workouts")
            .whereEqualTo("userId", uid)
            .get()
            .addOnSuccessListener { docs ->
                if (!isAdded) return@addOnSuccessListener

                // Buidem la llista i afegim els 10 entrenaments més recents ordenats per data
                chartWorkouts.clear()
                val sortedWorkouts = docs.documents.sortedByDescending { it.getLong("timestamp") ?: 0L }
                sortedWorkouts.take(10).forEach { doc ->
                    chartWorkouts.add(mapOf(
                        "name"     to (doc.getString("name")      ?: "Entrenament"),
                        "duration" to (doc.getLong("durationSeconds") ?: 0L),
                        "volume"   to (doc.getDouble("volumeKg")  ?: 0.0),
                        // Estimem les reps multiplicant les sèries per 8 com a valor mig
                        "reps"     to ((doc.getLong("totalSets")   ?: 0L).toInt() * 8),
                        "date"     to (doc.getLong("timestamp")   ?: 0L)
                    ))
                }
                // Redibuixem el chart amb les noves dades
                drawChart()
            }

        // Llista d'entrenaments: carreguem des de 'posts' per veure likes/comentaris
        db.collection("posts")
            .whereEqualTo("userId", uid)
            .get()
            .addOnSuccessListener { docs ->
                if (!isAdded) return@addOnSuccessListener
                
                // Ordenem els posts per data de més recent a més antic
                val sortedPosts = docs.documents.sortedByDescending { it.getLong("timestamp") ?: 0L }
                
                // Si no hi ha posts mostrem el missatge buit i amaguem el RecyclerView
                if (sortedPosts.isEmpty()) {
                    binding.emptyWorkouts.visibility = View.VISIBLE
                    binding.rvWorkouts.visibility    = View.GONE
                } else {
                    binding.emptyWorkouts.visibility = View.GONE
                    binding.rvWorkouts.visibility    = View.VISIBLE

                    // Convertim els documents de Firestore en objectes FeedPost
                    val feedPosts = sortedPosts.map { doc ->
                        FeedPost(
                            id = doc.id,
                            userId = doc.getString("userId") ?: "",
                            username = doc.getString("username") ?: "usuari",
                            avatarLetter = (doc.getString("username")?.firstOrNull()?.uppercaseChar()?.toString() ?: "U"),
                            userPhotoUrl = doc.getString("userPhotoUrl") ?: "",
                            timeAgo = formatTimeAgo(doc.getLong("timestamp") ?: 0L),
                            workoutName = doc.getString("workoutName") ?: "Entrenament",
                            duration = doc.getString("duration") ?: "",
                            volume = doc.getString("volume") ?: "",
                            records = (doc.getLong("records") ?: 0).toInt(),
                            likes = doc.getLong("likes") ?: 0,
                            comments = doc.getLong("comments") ?: 0,
                            postPhoto = doc.getString("postPhoto") ?: ""
                        )
                    }
                    
                    // Carreguem els posts que l'usuari actual ha donat like per marcar-los
                    val myUid = auth.currentUser?.uid ?: ""
                    val myLikedPostIds = mutableSetOf<String>()
                    
                    // Obtenim els likes de l'usuari i construïm l'adapter del RecyclerView
                    db.collection("likes").whereEqualTo("userId", myUid).get()
                        .addOnCompleteListener { likeTask ->
                            // Afegim al conjunt els ids dels posts que l'usuari ha likat
                            likeTask.result?.forEach { myLikedPostIds.add(it.getString("postId") ?: "") }
                            
                            if (!isAdded) return@addOnCompleteListener
                            
                            // Configurem el RecyclerView amb l'adapter de posts del perfil
                            binding.rvWorkouts.layoutManager = LinearLayoutManager(requireContext())
                            binding.rvWorkouts.adapter = FeedAdapter(
                                feedPosts.toMutableList(),
                                myLikedPostIds,
                                mutableSetOf(), // no "following" needed for own posts
                                onLike = { post -> handleProfilePostLike(post, myLikedPostIds) },
                                onComment = { post -> showProfileCommentsDialog(post) },
                                onFollow = { _ -> },
                                onShare = { post ->
                                    // Compartim el nom de l'entrenament amb altres apps
                                    val text = "Mira el meu entrenament '${post.workoutName}' a FitTrack!"
                                    val i = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(android.content.Intent.EXTRA_TEXT, text)
                                    }
                                    startActivity(android.content.Intent.createChooser(i, "Compartir"))
                                },
                                onPostClick = { _ -> }
                            )
                        }
                }
            }
    }

    // Funció que gestiona el like/unlike d'un post del perfil
    private fun handleProfilePostLike(post: FeedPost, likedSet: MutableSet<String>) {
        val uid = auth.currentUser?.uid ?: return
        // L'id del like combina l'uid de l'usuari i l'id del post per ser únic
        val likeId = "${uid}_${post.id}"
        if (likedSet.contains(post.id)) {
            // Si ja hem donat like, l'eliminem i decrementem el comptador del post
            db.collection("likes").document(likeId).delete()
            db.collection("posts").document(post.id).update("likes", com.google.firebase.firestore.FieldValue.increment(-1))
            likedSet.remove(post.id)
        } else {
            // Si no hem donat like, el creem i incrementem el comptador del post
            db.collection("likes").document(likeId).set(mapOf("userId" to uid, "postId" to post.id))
            db.collection("posts").document(post.id).update("likes", com.google.firebase.firestore.FieldValue.increment(1))
            likedSet.add(post.id)
        }
        // Recarreguem l'historial per actualitzar el nombre de likes a la vista
        loadWorkoutHistory()
    }

    // Funció que mostra el diàleg de comentaris d'un post del perfil
    private fun showProfileCommentsDialog(post: FeedPost) {
        // Inflem el layout del diàleg de comentaris
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_comments, null)
        val rvComments = dialogView.findViewById<RecyclerView>(R.id.rvComments)
        val etComment  = dialogView.findViewById<android.widget.EditText>(R.id.etComment)
        val btnSend    = dialogView.findViewById<android.view.View>(R.id.btnSendComment)

        // Llista mutable que guarda els comentaris com a parells (nom d'usuari, text)
        val commentsList = mutableListOf<Pair<String, String>>()
        // Adapter inline per mostrar els comentaris al RecyclerView
        val commentsAdapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            inner class VH(v: android.view.View) : RecyclerView.ViewHolder(v)
            override fun onCreateViewHolder(p: ViewGroup, t: Int) =
                VH(LayoutInflater.from(p.context).inflate(R.layout.item_comment, p, false))
            override fun getItemCount() = commentsList.size
            override fun onBindViewHolder(h: RecyclerView.ViewHolder, pos: Int) {
                // Posem el nom d'usuari i el text de cada comentari a les seves vistes
                h.itemView.findViewById<TextView>(R.id.tvCommentUsername).text = commentsList[pos].first
                h.itemView.findViewById<TextView>(R.id.tvCommentText).text     = commentsList[pos].second
            }
        }
        rvComments.layoutManager = LinearLayoutManager(requireContext())
        rvComments.adapter = commentsAdapter

        // Escoltador en temps real per actualitzar els comentaris quan n'arriba un de nou
        val commentsListener = db.collection("posts").document(post.id).collection("comments")
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.ASCENDING)
            .addSnapshotListener { snap, _ ->
                commentsList.clear()
                snap?.documents?.forEach { doc ->
                    commentsList.add((doc.getString("username") ?: "usuari") to (doc.getString("text") ?: ""))
                }
                commentsAdapter.notifyDataSetChanged()
            }

        // Construïm el diàleg i quan es tanca eliminem l'escoltador de Firestore
        val dialog = androidx.appcompat.app.AlertDialog.Builder(requireContext(), R.style.FitTrackDialog)
            .setView(dialogView)
            .setOnDismissListener { commentsListener.remove() }
            .create()

        // Quan es prem el botó d'enviar guardem el comentari a Firestore
        btnSend.setOnClickListener {
            val text = etComment.text?.toString()?.trim() ?: ""
            // Si el camp és buit no enviem res
            if (text.isEmpty()) return@setOnClickListener
            val uid = auth.currentUser?.uid ?: return@setOnClickListener
            // Obtenim el nom d'usuari per mostrar-lo al comentari
            db.collection("users").document(uid).get().addOnSuccessListener { userDoc ->
                val username = userDoc.getString("username") ?: auth.currentUser?.email?.substringBefore("@") ?: "usuari"
                val comment = mapOf("userId" to uid, "username" to username, "text" to text, "timestamp" to System.currentTimeMillis())
                // Afegim el comentari a la subcolecció "comments" del post
                db.collection("posts").document(post.id).collection("comments").add(comment)
                // Incrementem el comptador de comentaris del post
                db.collection("posts").document(post.id).update("comments", com.google.firebase.firestore.FieldValue.increment(1))
                // Buidem el camp de text després d'enviar
                etComment.text?.clear()
            }
        }
        dialog.show()
    }
    
    // Funció que converteix un timestamp en text relatiu (fa X min, fa X h, fa X dies)
    private fun formatTimeAgo(ts: Long): String {
        val diff = System.currentTimeMillis() - ts
        return when {
            diff < 3600000 -> "fa ${diff / 60000} min"
            diff < 86400000 -> "fa ${diff / 3600000} h"
            else -> "fa ${diff / 86400000} dies"
        }
    }

    // Funció que dibuixa el chart de barres amb les dades de la pestanya activa
    private fun drawChart() {
        if (!isAdded) return
        val container = binding.containerChart
        val labels    = binding.containerChartLabels
        // Eliminem les vistes anteriors del chart per tornar-lo a dibuixar
        container.removeAllViews()
        labels.removeAllViews()

        val dp         = resources.displayMetrics.density
        val now        = System.currentTimeMillis()
        val weekMs     = 7L * 24 * 3600 * 1000
        val numWeeks   = 12
        // Calculem el timestamp d'inici (ara menys 12 setmanes)
        val startMs    = now - numWeeks * weekMs

        // Agregació setmanal: agrupem els entrenaments per setmana en un array de 12 posicions
        val buckets = FloatArray(numWeeks) { 0f }
        chartWorkouts.forEach { w ->
            val ts = w["date"] as? Long ?: 0L
            if (ts >= startMs) {
                // Calculem a quina setmana pertany l'entrenament i el posem al bucket correcte
                val weeksAgo = ((now - ts) / weekMs).toInt().coerceIn(0, numWeeks - 1)
                val idx      = numWeeks - 1 - weeksAgo
                // Sumem el valor corresponent a la pestanya activa
                buckets[idx] += when (activeChartTab) {
                    "duration" -> ((w["duration"] as? Long ?: 0L) / 60f)
                    "volume"   -> (w["volume"]    as? Double ?: 0.0).toFloat()
                    "reps"     -> (w["reps"]       as? Int ?: 0).toFloat()
                    else       -> 0f
                }
            }
        }

        // Obtenim el valor màxim del chart, com a mínim 1 per evitar divisió per zero
        val maxVal   = buckets.maxOrNull()?.coerceAtLeast(1f) ?: 1f
        val totalVal = buckets.sum()

        // Actualitzem les etiquetes de l'eix Y amb el valor màxim formatat
        binding.tvYMax.text = when (activeChartTab) {
            "duration" -> "${(maxVal / 60).toInt()}h"
            "volume"   -> if (maxVal >= 1000) "${ "%.0f".format(maxVal / 1000) }k kg" else "${ "%.0f".format(maxVal) } kg"
            else       -> maxVal.toInt().toString()
        }
        binding.tvYMin.text = when (activeChartTab) {
            "duration" -> "0h"
            "volume"   -> "0k kg"
            else       -> "0"
        }

        // Mostrem el valor total del període al indicador del chart
        binding.tvChartValue.text = when (activeChartTab) {
            "duration" -> { val h = (totalVal / 60).toInt(); val m = (totalVal % 60).toInt()
                            if (h > 0) "${h}h ${m}min" else "${m}min" }
            "volume"   -> if (totalVal >= 1000) "${ "%.1f".format(totalVal / 1000) }k kg"
                          else                  "${ "%.0f".format(totalVal) } kg"
            else       -> totalVal.toInt().toString()
        }

        // Mostrem el temps transcorregut des de l'últim entrenament
        val lastTs = chartWorkouts.maxOfOrNull { it["date"] as? Long ?: 0L } ?: 0L
        if (lastTs > 0) {
            val elapsed = now - lastTs
            binding.tvChartChange.text = when {
                elapsed < 86_400_000          -> "fa ${elapsed / 3_600_000}h"
                elapsed < 7 * 86_400_000      -> "fa ${elapsed / 86_400_000} dies"
                else                          -> "fa ${elapsed / (7 * 86_400_000)} setmanes"
            }
        } else {
            binding.tvChartChange.text = ""
        }

        // Dibuixem les barres del chart, una per cada setmana
        val chartH = (112 * dp).toInt()
        buckets.forEachIndexed { _, v ->
            // Calculem l'alçada de la barra proporcionalment al valor màxim
            val barH = ((v / maxVal) * chartH).toInt().coerceAtLeast(if (v > 0f) (4 * dp).toInt() else 0)
            // Creem una columna vertical per contenir la barra
            val col  = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                gravity     = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            }
            // Creem la vista de la barra amb l'alçada calculada i el drawable de fons
            val bar  = View(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams((8 * dp).toInt(), barH)
                    .apply { bottomMargin = (2 * dp).toInt() }
                setBackgroundResource(R.drawable.bg_bar_chart)
                // Si el valor és 0 la barra és transparent per no mostrar res
                if (v == 0f) setBackgroundColor(android.graphics.Color.TRANSPARENT)
            }
            col.addView(bar)
            container.addView(col)
        }

        // Afegim les etiquetes de l'eix X cada 2 setmanes per no saturar el chart
        val fmt  = java.text.SimpleDateFormat("d MMM", java.util.Locale.getDefault())
        val step = 2
        for (i in 0 until numWeeks step step) {
            val ts  = startMs + i * weekMs
            // Creem un TextView amb la data formatada i el posem a la fila d'etiquetes
            val lbl = TextView(requireContext()).apply {
                text      = fmt.format(java.util.Date(ts))
                textSize  = 8f
                setTextColor(resources.getColor(R.color.ft_muted, null))
                gravity   = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, step.toFloat())
            }
            labels.addView(lbl)
        }
    }

    // Data class privada per guardar les dades d'un entrenament de la llista
    private data class WorkoutItem(val name: String, val date: String, val dur: String, val vol: String)

    // Funció que configura l'adapter de la llista d'entrenaments amb els items rebuts
    private fun setupWorkoutAdapter(items: List<Triple<String, String, String>>) {
        val username = binding.tvUsernameMain.text?.toString() ?: "usuari"
        // Convertim els Triple en WorkoutItem separant les estadístiques pel separador " · "
        val workoutItems = items.map { (name, date, stats) ->
            val parts = stats.split(" · ")
            WorkoutItem(name, date, parts.getOrElse(0) { "" }, parts.getOrElse(1) { "" })
        }
        binding.rvWorkouts.layoutManager = LinearLayoutManager(requireContext())
        // Adapter inline per mostrar cada entrenament de l'historial
        binding.rvWorkouts.adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            inner class VH(v: View) : RecyclerView.ViewHolder(v)
            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
                val v = LayoutInflater.from(parent.context).inflate(R.layout.item_workout_history, parent, false)
                return VH(v)
            }
            override fun getItemCount() = workoutItems.size
            override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                val item = workoutItems[position]
                val v = holder.itemView
                // Posem la primera lletra del nom d'usuari com a avatar
                v.findViewById<TextView>(R.id.tvWorkoutAvatar).text   = username.firstOrNull()?.uppercaseChar()?.toString() ?: "U"
                v.findViewById<TextView>(R.id.tvWorkoutUsername).text  = username
                v.findViewById<TextView>(R.id.tvWorkoutDate).text      = item.date
                v.findViewById<TextView>(R.id.tvWorkoutName).text      = item.name
                v.findViewById<TextView>(R.id.tvWorkoutTime).text      = item.dur
                v.findViewById<TextView>(R.id.tvWorkoutStats).text     = item.vol
                // Quan es prem el botó de més opcions mostrem el nom de l'entrenament
                v.findViewById<android.widget.ImageButton>(R.id.btnWorkoutMore).setOnClickListener {
                    Toast.makeText(requireContext(), item.name, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // Funció que converteix els segons en un text llegible d'hores i minuts
    private fun formatDuration(secs: Long): String {
        val h = secs / 3600
        val m = (secs % 3600) / 60
        return if (h > 0) "${h}h ${m}min" else "${m}min"
    }

    // Funció que mostra el menú de configuració amb l'opció de tancar sessió
    private fun showSettingsMenu() {
        AlertDialog.Builder(requireContext(), R.style.FitTrackDialog)
            .setTitle("Configuració")
            .setItems(arrayOf("Tancar sessió")) { _, which ->
                if (which == 0) {
                    // Tanquem la sessió de Firebase i naveguem a la pantalla d'autenticació
                    auth.signOut()
                    startActivity(Intent(requireContext(), AuthActivity::class.java))
                    requireActivity().finish()
                }
            }
            .show()
    }

    // Quan es destrueix la vista posem el binding a null per evitar memory leaks
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}