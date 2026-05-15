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

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private val db   = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    // Dades per al chart (últims 3 mesos)
    private val chartWorkouts = mutableListOf<Map<String, Any>>()
    private var activeChartTab = "volume"  // "duration" | "volume" | "reps"

    // Launcher per detectar quan torna de EditProfileActivity i refrescar
    private val editProfileLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            loadProfile()
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnSettings.setOnClickListener { showSettingsMenu() }
        binding.btnEdit.setOnClickListener {
            editProfileLauncher.launch(Intent(requireContext(), EditProfileActivity::class.java))
        }
        binding.btnShare.setOnClickListener {
            val text = "Segueix-me a FitTrack! 💪"
            val i = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
            startActivity(Intent.createChooser(i, "Compartir perfil"))
        }

        // Grid d'informació
        binding.cardStats.setOnClickListener {
            startActivity(Intent(requireContext(), com.fittrack.app.ui.home.StatsActivity::class.java))
        }
        binding.cardMedidas.setOnClickListener {
            startActivity(Intent(requireContext(), com.fittrack.app.ui.home.MedidasActivity::class.java))
        }
        binding.cardCalendario.setOnClickListener {
            Toast.makeText(requireContext(), "Calendari — aviat!", Toast.LENGTH_SHORT).show()
        }
        binding.cardExercises.setOnClickListener {
            startActivity(Intent(requireContext(), com.fittrack.app.ui.home.ExercisesActivity::class.java))
        }

        // Seguidors / Seguint clicables
        binding.layoutFollowers.setOnClickListener { openFollowersList(0) }
        binding.layoutFollowing.setOnClickListener { openFollowersList(1) }

        // Tabs de la gràfica
        fun selectTab(tab: String) {
            activeChartTab = tab
            val active   = resources.getDrawable(R.drawable.bg_tab_active,   null)
            val inactive = resources.getDrawable(R.drawable.bg_tab_inactive, null)
            binding.tabDuration.background  = if (tab == "duration") active else inactive
            binding.tabVolume.background    = if (tab == "volume")   active else inactive
            binding.tabReps.background      = if (tab == "reps")     active else inactive
            binding.tabDuration.setTextColor(if (tab == "duration") resources.getColor(R.color.white, null) else resources.getColor(R.color.ft_text, null))
            binding.tabVolume.setTextColor(  if (tab == "volume")   resources.getColor(R.color.white, null) else resources.getColor(R.color.ft_text, null))
            binding.tabReps.setTextColor(    if (tab == "reps")     resources.getColor(R.color.white, null) else resources.getColor(R.color.ft_text, null))
            drawChart()
        }
        binding.tabDuration.setOnClickListener { selectTab("duration") }
        binding.tabVolume.setOnClickListener   { selectTab("volume")   }
        binding.tabReps.setOnClickListener     { selectTab("reps")     }
        selectTab("volume")  // Tab inicial = Volum (com a la captura)

        // "Comença a registrar" → pestanya Entrenament
        binding.tvStartTracking.setOnClickListener {
            (requireActivity() as? com.fittrack.app.ui.home.HomeActivity)?.switchToTrainingTab()
        }

        loadProfile()
        loadWorkoutHistory()
    }

    private fun openFollowersList(tab: Int) {
        val uid      = auth.currentUser?.uid ?: return
        val username = binding.tvUsernameMain.text?.toString() ?: "usuari"
        val intent   = Intent(requireContext(), com.fittrack.app.ui.home.FollowersListActivity::class.java)
        intent.putExtra("userId",   uid)
        intent.putExtra("username", username)
        intent.putExtra("startTab", tab)
        startActivity(intent)
    }

    override fun onResume() {
        super.onResume()
        loadProfile()
        loadWorkoutHistory()
    }

    private fun loadProfile() {
        val uid = auth.currentUser?.uid ?: return

        db.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                if (!isAdded) return@addOnSuccessListener
                val username  = doc.getString("username")
                    ?: auth.currentUser?.email?.substringBefore("@") ?: "usuari"
                val photoUrl  = doc.getString("photoUrl") ?: ""
                val followers = (doc.getLong("followers") ?: 0).toInt()
                val following = (doc.getLong("following") ?: 0).toInt()
                val plan      = doc.getString("plan") ?: "free"

                binding.tvUsernameHeader.text = username
                binding.tvUsernameMain.text   = username
                binding.tvFollowers.text      = followers.toString()
                binding.tvFollowing.text      = following.toString()

                // Biografia
                val bio = doc.getString("bio") ?: ""
                if (bio.isNotEmpty()) {
                    binding.tvBio.text       = bio
                    binding.tvBio.visibility = View.VISIBLE
                } else {
                    binding.tvBio.visibility = View.GONE
                }

                // Avatar: suporta URL normal i Base64
                binding.tvAvatar.text = username.firstOrNull()?.uppercaseChar()?.toString() ?: "U"
                if (photoUrl.isNotEmpty()) {
                    binding.ivProfilePhoto.visibility = View.VISIBLE
                    binding.tvAvatar.visibility       = View.GONE
                    if (photoUrl.startsWith("data:image")) {
                        try {
                            val base64Data = photoUrl.substringAfter(",")
                            val bytes = android.util.Base64.decode(base64Data, android.util.Base64.DEFAULT)
                            val bmp = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            Glide.with(this).load(bmp).circleCrop().into(binding.ivProfilePhoto)
                        } catch (e: Exception) {
                            binding.ivProfilePhoto.visibility = View.GONE
                            binding.tvAvatar.visibility       = View.VISIBLE
                        }
                    } else {
                        Glide.with(this).load(photoUrl).circleCrop().into(binding.ivProfilePhoto)
                    }
                } else {
                    binding.ivProfilePhoto.visibility = View.GONE
                    binding.tvAvatar.visibility       = View.VISIBLE
                }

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

        db.collection("workouts")
            .whereEqualTo("userId", uid)
            .get()
            .addOnSuccessListener { docs ->
                if (!isAdded) return@addOnSuccessListener
                val count       = docs.size()
                val totalVolume = docs.sumOf { it.getDouble("volumeKg") ?: 0.0 }
                val totalSets   = docs.sumOf { (it.getLong("totalSets") ?: 0).toInt() }

                binding.tvWorkoutCount.text   = count.toString()
                binding.tvStatWorkouts.text   = count.toString()
                binding.tvStatVolume.text     = "${"%.0f".format(totalVolume)} kg"
                binding.tvStatSets.text       = totalSets.toString()
            }
    }

    private fun loadWorkoutHistory() {
        val uid = auth.currentUser?.uid ?: return

        // Dades per al chart segueixen venint de workouts
        db.collection("workouts")
            .whereEqualTo("userId", uid)
            .get()
            .addOnSuccessListener { docs ->
                if (!isAdded) return@addOnSuccessListener

                chartWorkouts.clear()
                val sortedWorkouts = docs.documents.sortedByDescending { it.getLong("timestamp") ?: 0L }
                sortedWorkouts.take(10).forEach { doc ->
                    chartWorkouts.add(mapOf(
                        "name"     to (doc.getString("name")      ?: "Entrenament"),
                        "duration" to (doc.getLong("durationSeconds") ?: 0L),
                        "volume"   to (doc.getDouble("volumeKg")  ?: 0.0),
                        "reps"     to ((doc.getLong("totalSets")   ?: 0L).toInt() * 8),
                        "date"     to (doc.getLong("timestamp")   ?: 0L)
                    ))
                }
                drawChart()
            }

        // Llista d'entrenaments: carreguem des de 'posts' per veure likes/comentaris
        db.collection("posts")
            .whereEqualTo("userId", uid)
            .get()
            .addOnSuccessListener { docs ->
                if (!isAdded) return@addOnSuccessListener
                
                val sortedPosts = docs.documents.sortedByDescending { it.getLong("timestamp") ?: 0L }
                
                if (sortedPosts.isEmpty()) {
                    binding.emptyWorkouts.visibility = View.VISIBLE
                    binding.rvWorkouts.visibility    = View.GONE
                } else {
                    binding.emptyWorkouts.visibility = View.GONE
                    binding.rvWorkouts.visibility    = View.VISIBLE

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
                    
                    // Load my liked posts first, then build the full FeedAdapter
                    val myUid = auth.currentUser?.uid ?: ""
                    val myLikedPostIds = mutableSetOf<String>()
                    
                    db.collection("likes").whereEqualTo("userId", myUid).get()
                        .addOnCompleteListener { likeTask ->
                            likeTask.result?.forEach { myLikedPostIds.add(it.getString("postId") ?: "") }
                            
                            if (!isAdded) return@addOnCompleteListener
                            
                            binding.rvWorkouts.layoutManager = LinearLayoutManager(requireContext())
                            binding.rvWorkouts.adapter = FeedAdapter(
                                feedPosts.toMutableList(),
                                myLikedPostIds,
                                mutableSetOf(), // no "following" needed for own posts
                                onLike = { post -> handleProfilePostLike(post, myLikedPostIds) },
                                onComment = { post -> showProfileCommentsDialog(post) },
                                onFollow = { _ -> },
                                onShare = { post ->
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

    private fun handleProfilePostLike(post: FeedPost, likedSet: MutableSet<String>) {
        val uid = auth.currentUser?.uid ?: return
        val likeId = "${uid}_${post.id}"
        if (likedSet.contains(post.id)) {
            db.collection("likes").document(likeId).delete()
            db.collection("posts").document(post.id).update("likes", com.google.firebase.firestore.FieldValue.increment(-1))
            likedSet.remove(post.id)
        } else {
            db.collection("likes").document(likeId).set(mapOf("userId" to uid, "postId" to post.id))
            db.collection("posts").document(post.id).update("likes", com.google.firebase.firestore.FieldValue.increment(1))
            likedSet.add(post.id)
        }
        loadWorkoutHistory()
    }

    private fun showProfileCommentsDialog(post: FeedPost) {
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_comments, null)
        val rvComments = dialogView.findViewById<RecyclerView>(R.id.rvComments)
        val etComment  = dialogView.findViewById<android.widget.EditText>(R.id.etComment)
        val btnSend    = dialogView.findViewById<android.view.View>(R.id.btnSendComment)

        val commentsList = mutableListOf<Pair<String, String>>()
        val commentsAdapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            inner class VH(v: android.view.View) : RecyclerView.ViewHolder(v)
            override fun onCreateViewHolder(p: ViewGroup, t: Int) =
                VH(LayoutInflater.from(p.context).inflate(R.layout.item_comment, p, false))
            override fun getItemCount() = commentsList.size
            override fun onBindViewHolder(h: RecyclerView.ViewHolder, pos: Int) {
                h.itemView.findViewById<TextView>(R.id.tvCommentUsername).text = commentsList[pos].first
                h.itemView.findViewById<TextView>(R.id.tvCommentText).text     = commentsList[pos].second
            }
        }
        rvComments.layoutManager = LinearLayoutManager(requireContext())
        rvComments.adapter = commentsAdapter

        val commentsListener = db.collection("posts").document(post.id).collection("comments")
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.ASCENDING)
            .addSnapshotListener { snap, _ ->
                commentsList.clear()
                snap?.documents?.forEach { doc ->
                    commentsList.add((doc.getString("username") ?: "usuari") to (doc.getString("text") ?: ""))
                }
                commentsAdapter.notifyDataSetChanged()
            }

        val dialog = androidx.appcompat.app.AlertDialog.Builder(requireContext(), R.style.FitTrackDialog)
            .setView(dialogView)
            .setOnDismissListener { commentsListener.remove() }
            .create()

        btnSend.setOnClickListener {
            val text = etComment.text?.toString()?.trim() ?: ""
            if (text.isEmpty()) return@setOnClickListener
            val uid = auth.currentUser?.uid ?: return@setOnClickListener
            db.collection("users").document(uid).get().addOnSuccessListener { userDoc ->
                val username = userDoc.getString("username") ?: auth.currentUser?.email?.substringBefore("@") ?: "usuari"
                val comment = mapOf("userId" to uid, "username" to username, "text" to text, "timestamp" to System.currentTimeMillis())
                db.collection("posts").document(post.id).collection("comments").add(comment)
                db.collection("posts").document(post.id).update("comments", com.google.firebase.firestore.FieldValue.increment(1))
                etComment.text?.clear()
            }
        }
        dialog.show()
    }
    
    private fun formatTimeAgo(ts: Long): String {
        val diff = System.currentTimeMillis() - ts
        return when {
            diff < 3600000 -> "fa ${diff / 60000} min"
            diff < 86400000 -> "fa ${diff / 3600000} h"
            else -> "fa ${diff / 86400000} dies"
        }
    }

    private fun drawChart() {
        if (!isAdded) return
        val container = binding.containerChart
        val labels    = binding.containerChartLabels
        container.removeAllViews()
        labels.removeAllViews()

        val dp         = resources.displayMetrics.density
        val now        = System.currentTimeMillis()
        val weekMs     = 7L * 24 * 3600 * 1000
        val numWeeks   = 12
        val startMs    = now - numWeeks * weekMs

        // Agregació setmanal
        val buckets = FloatArray(numWeeks) { 0f }
        chartWorkouts.forEach { w ->
            val ts = w["date"] as? Long ?: 0L
            if (ts >= startMs) {
                val weeksAgo = ((now - ts) / weekMs).toInt().coerceIn(0, numWeeks - 1)
                val idx      = numWeeks - 1 - weeksAgo
                buckets[idx] += when (activeChartTab) {
                    "duration" -> ((w["duration"] as? Long ?: 0L) / 60f)
                    "volume"   -> (w["volume"]    as? Double ?: 0.0).toFloat()
                    "reps"     -> (w["reps"]       as? Int ?: 0).toFloat()
                    else       -> 0f
                }
            }
        }

        val maxVal   = buckets.maxOrNull()?.coerceAtLeast(1f) ?: 1f
        val totalVal = buckets.sum()

        // Eix Y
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

        // Indicador: valor total del període
        binding.tvChartValue.text = when (activeChartTab) {
            "duration" -> { val h = (totalVal / 60).toInt(); val m = (totalVal % 60).toInt()
                            if (h > 0) "${h}h ${m}min" else "${m}min" }
            "volume"   -> if (totalVal >= 1000) "${ "%.1f".format(totalVal / 1000) }k kg"
                          else                  "${ "%.0f".format(totalVal) } kg"
            else       -> totalVal.toInt().toString()
        }

        // Temps des de l'últim entrenament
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

        // Barres
        val chartH = (112 * dp).toInt()
        buckets.forEachIndexed { _, v ->
            val barH = ((v / maxVal) * chartH).toInt().coerceAtLeast(if (v > 0f) (4 * dp).toInt() else 0)
            val col  = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                gravity     = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            }
            val bar  = View(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams((8 * dp).toInt(), barH)
                    .apply { bottomMargin = (2 * dp).toInt() }
                setBackgroundResource(R.drawable.bg_bar_chart)
                if (v == 0f) setBackgroundColor(android.graphics.Color.TRANSPARENT)
            }
            col.addView(bar)
            container.addView(col)
        }

        // Etiquetes eix X (cada 2 setmanes → 6 etiquetes)
        val fmt  = java.text.SimpleDateFormat("d MMM", java.util.Locale.getDefault())
        val step = 2
        for (i in 0 until numWeeks step step) {
            val ts  = startMs + i * weekMs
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

    // items: (name, date, durStr, volStr)
    private data class WorkoutItem(val name: String, val date: String, val dur: String, val vol: String)

    private fun setupWorkoutAdapter(items: List<Triple<String, String, String>>) {
        val username = binding.tvUsernameMain.text?.toString() ?: "usuari"
        val workoutItems = items.map { (name, date, stats) ->
            val parts = stats.split(" · ")
            WorkoutItem(name, date, parts.getOrElse(0) { "" }, parts.getOrElse(1) { "" })
        }
        binding.rvWorkouts.layoutManager = LinearLayoutManager(requireContext())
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
                v.findViewById<TextView>(R.id.tvWorkoutAvatar).text   = username.firstOrNull()?.uppercaseChar()?.toString() ?: "U"
                v.findViewById<TextView>(R.id.tvWorkoutUsername).text  = username
                v.findViewById<TextView>(R.id.tvWorkoutDate).text      = item.date
                v.findViewById<TextView>(R.id.tvWorkoutName).text      = item.name
                v.findViewById<TextView>(R.id.tvWorkoutTime).text      = item.dur
                v.findViewById<TextView>(R.id.tvWorkoutStats).text     = item.vol
                v.findViewById<android.widget.ImageButton>(R.id.btnWorkoutMore).setOnClickListener {
                    Toast.makeText(requireContext(), item.name, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun formatDuration(secs: Long): String {
        val h = secs / 3600
        val m = (secs % 3600) / 60
        return if (h > 0) "${h}h ${m}min" else "${m}min"
    }

    private fun showSettingsMenu() {
        AlertDialog.Builder(requireContext(), R.style.FitTrackDialog)
            .setTitle("Configuració")
            .setItems(arrayOf("Tancar sessió")) { _, which ->
                if (which == 0) {
                    auth.signOut()
                    startActivity(Intent(requireContext(), AuthActivity::class.java))
                    requireActivity().finish()
                }
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
