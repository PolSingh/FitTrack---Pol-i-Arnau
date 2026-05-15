package com.fittrack.app.ui.home

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.fittrack.app.R
import com.fittrack.app.databinding.ActivityUserProfileBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.util.Calendar

class UserProfileActivity : AppCompatActivity() {

    private lateinit var binding: ActivityUserProfileBinding
    private val db   = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private var targetUserId   = ""
    private var targetUsername = ""
    // Indica si l'usuari autenticat ja segueix el perfil que s'està visitant
    private var isFollowing    = false
    // Conjunt amb els ids dels posts que l'usuari actual ja ha donat like
    private val myLikedPostIds = mutableSetOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityUserProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Obtenim les dades de l'usuari a visitar passades per l'intent
        targetUserId   = intent.getStringExtra("userId")   ?: ""
        targetUsername = intent.getStringExtra("username") ?: "usuari"

        binding.btnBack.setOnClickListener { finish() }
        binding.tvHeaderUsername.text = targetUsername
        binding.btnShareProfile.setOnClickListener { shareProfile() }
        binding.btnMore.setOnClickListener { showNotifyMenu() }
        binding.btnFollowUser.setOnClickListener { toggleFollow() }

        binding.layoutFollowers.setOnClickListener {
            openFollowersList(targetUserId, targetUsername, startTab = 0)
        }
        binding.layoutFollowing.setOnClickListener {
            openFollowersList(targetUserId, targetUsername, startTab = 1)
        }

        loadUserProfile()
        loadUserPosts()
        loadUserRoutines()
        loadWeeklyChart()
        checkIfFollowing()
        loadMyLikes()
    }

    private fun loadMyLikes() {
        val myUid = auth.currentUser?.uid ?: return
        // Carreguem els likes de l'usuari actual per saber quins posts ja ha votat
        db.collection("likes").whereEqualTo("userId", myUid).get()
            .addOnSuccessListener { docs -> docs.forEach { myLikedPostIds.add(it.getString("postId") ?: "") } }
    }

    private fun showNotifyMenu() {
        val myUid = auth.currentUser?.uid ?: return
        val notifyRef = db.collection("users").document(myUid)
            .collection("notify_users").document(targetUserId)
        // Comprovem si ja estem notificant aquest usuari per mostrar l'opció correcta
        notifyRef.get().addOnSuccessListener { doc ->
            val isNotifying = doc.exists()
            val options = if (isNotifying)
                arrayOf("🔔 Deixar de notificar entrenaments")
            else
                arrayOf("🔔 Notificar entrenaments")
            AlertDialog.Builder(this, R.style.FitTrackDialog)
                .setTitle(targetUsername)
                .setItems(options) { _, _ ->
                    if (isNotifying) {
                        notifyRef.delete()
                        Toast.makeText(this, "Notificacions desactivades", Toast.LENGTH_SHORT).show()
                    } else {
                        notifyRef.set(mapOf("since" to System.currentTimeMillis()))
                        Toast.makeText(this, "🔔 Rebràs notificacions de $targetUsername", Toast.LENGTH_SHORT).show()
                    }
                }.show()
        }
    }

    private fun loadUserProfile() {
        if (targetUserId.isEmpty()) return
        db.collection("users").document(targetUserId).get()
            .addOnSuccessListener { doc ->
                val username      = doc.getString("username") ?: targetUsername
                val photoUrl      = doc.getString("photoUrl") ?: ""
                val bio           = doc.getString("bio") ?: ""
                val website       = doc.getString("website") ?: ""
                val followers     = doc.getLong("followers") ?: 0
                val following     = doc.getLong("following") ?: 0
                val workoutCount  = doc.getLong("workoutCount") ?: 0

                binding.tvHeaderUsername.text = username
                binding.tvUsername.text       = username
                binding.tvFollowers.text      = formatCount(followers)
                binding.tvFollowing.text      = formatCount(following)
                binding.tvWorkoutCount.text   = formatCount(workoutCount)
                binding.tvAvatar.text         = username.firstOrNull()?.uppercaseChar()?.toString() ?: "U"

                if (bio.isNotEmpty()) {
                    binding.tvBio.text       = bio
                    binding.tvBio.visibility = View.VISIBLE
                } else {
                    binding.tvBio.visibility = View.GONE
                }

                if (website.isNotEmpty()) {
                    binding.tvWebsite.text       = website
                    binding.tvWebsite.visibility = View.VISIBLE
                } else {
                    binding.tvWebsite.visibility = View.GONE
                }

                // Si l'usuari té foto de perfil la carreguem amb Glide en format circular
                if (photoUrl.isNotEmpty()) {
                    binding.ivPhoto.visibility  = View.VISIBLE
                    binding.tvAvatar.visibility = View.GONE
                    if (photoUrl.startsWith("data:image")) {
                        try {
                            // La foto pot estar en base64, la decodifiquem a Bitmap
                            val base64Data = photoUrl.substringAfter(",")
                            val bytes = android.util.Base64.decode(base64Data, android.util.Base64.DEFAULT)
                            val bmp = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            Glide.with(this).load(bmp).circleCrop().into(binding.ivPhoto)
                        } catch (e: Exception) {
                            binding.ivPhoto.visibility  = View.GONE
                            binding.tvAvatar.visibility = View.VISIBLE
                        }
                    } else {
                        Glide.with(this).load(photoUrl).circleCrop().into(binding.ivPhoto)
                    }
                }

                // Amaga botó si és el propi usuari
                if (targetUserId == auth.currentUser?.uid) {
                    binding.btnFollowUser.visibility = View.GONE
                }
            }
    }

    private fun loadUserRoutines() {
        if (targetUserId.isEmpty()) return
        db.collection("routines")
            .whereEqualTo("userId", targetUserId)
            .get()
            .addOnSuccessListener { docs ->
                binding.containerRoutines.removeAllViews()
                val dp = resources.displayMetrics.density

                // Ordenem les rutines per data de creació, la més recent primer
                val sorted = docs.documents.sortedByDescending { it.getLong("createdAt") ?: 0L }

                sorted.forEach { doc ->
                    val name = doc.getString("name") ?: "Rutina"
                    
                    // Create an aesthetic card like in ExploreActivity
                    val card = androidx.cardview.widget.CardView(this).apply {
                        val w = (160 * dp).toInt()
                        layoutParams = LinearLayout.LayoutParams(w, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                            marginEnd = (12 * dp).toInt()
                        }
                        setCardBackgroundColor(resources.getColor(R.color.ft_card, null))
                        radius = 16 * dp
                        cardElevation = 0f
                        val outValue = android.util.TypedValue()
                        theme.resolveAttribute(android.R.attr.selectableItemBackground, outValue, true)
                        foreground = getDrawable(outValue.resourceId)
                        
                        setOnClickListener {
                            val intent = Intent(this@UserProfileActivity, RoutineDetailActivity::class.java).apply {
                                putExtra("routineId", doc.id)
                                putExtra("routineName", name)
                                putExtra("creatorName", targetUsername)
                                putExtra("creatorId", targetUserId)
                            }
                            startActivity(intent)
                        }
                    }
                    
                    val linearLayout = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                    }
                    
                    val frameLayout = android.widget.FrameLayout(this).apply {
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (120 * dp).toInt())
                        setBackgroundColor(Color.WHITE)
                        
                        val tvIcon = TextView(this@UserProfileActivity).apply {
                            layoutParams = android.widget.FrameLayout.LayoutParams(
                                android.widget.FrameLayout.LayoutParams.MATCH_PARENT, 
                                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT
                            ).apply {
                                topMargin = (16 * dp).toInt()
                                leftMargin = (12 * dp).toInt()
                            }
                            // Mostrem les primeres 3 paraules del nom en majúscules com a imatge de la rutina
                            text = name.split(" ").take(3).joinToString("\n").uppercase()
                            setTextColor(resources.getColor(R.color.ft_accent, null))
                            textSize = 18f
                            setTypeface(null, android.graphics.Typeface.BOLD_ITALIC)
                        }
                        addView(tvIcon)
                    }
                    
                    val titleContainer = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding((12 * dp).toInt(), (12 * dp).toInt(), (12 * dp).toInt(), (12 * dp).toInt())
                        
                        addView(TextView(this@UserProfileActivity).apply {
                            text = name
                            textSize = 14f
                            setTextColor(resources.getColor(R.color.ft_text, null))
                            setTypeface(null, android.graphics.Typeface.BOLD)
                            maxLines = 1
                            ellipsize = android.text.TextUtils.TruncateAt.END
                        })
                    }
                    
                    linearLayout.addView(frameLayout)
                    linearLayout.addView(titleContainer)
                    card.addView(linearLayout)
                    binding.containerRoutines.addView(card)
                }
            }
    }

    private fun loadWeeklyChart() {
        if (targetUserId.isEmpty()) return
        val weekAgo = System.currentTimeMillis() - 7 * 24 * 3600 * 1000L

        db.collection("workouts")
            .whereEqualTo("userId", targetUserId)
            .get()
            .addOnSuccessListener { docs ->
                // Suma de durades per dia, filtre client-side (evita índex composite)
                val minutesByDay = IntArray(7)
                val cal = Calendar.getInstance()
                docs.filter { (it.getLong("timestamp") ?: 0L) >= weekAgo }
                    .forEach { doc ->
                        cal.timeInMillis = doc.getLong("timestamp") ?: 0L
                        // Convertim el dia de la setmana de Java (dg=1) al nostre ordre (dl=0)
                        val dayOfWeek = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7  // 0=Dl
                        val mins = ((doc.getLong("durationSeconds") ?: 0L) / 60).toInt()
                        minutesByDay[dayOfWeek] += mins
                    }
                val totalMins  = minutesByDay.sum()
                val totalHours = totalMins / 60
                // Mostrem hores si supera 1h, si no mostrem minuts
                binding.tvWeeklyHours.text = if (totalHours > 0) "${totalHours}h" else "${totalMins}min"
                drawBarChart(minutesByDay)
            }
    }

    private fun drawBarChart(minutesByDay: IntArray) {
        binding.containerBarChart.removeAllViews()
        val dp   = resources.displayMetrics.density
        // Agafem el valor màxim per calcular les altures proporcionals de les barres
        val maxV = minutesByDay.maxOrNull()?.coerceAtLeast(1) ?: 1
        val days = listOf("Dl", "Dm", "Dc", "Dj", "Dv", "Ds", "Dg")

        minutesByDay.forEachIndexed { i, mins ->
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity     = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            }

            val barHeightPct = if (maxV > 0) mins.toFloat() / maxV else 0f
            val barMaxH = (80 * dp).toInt()
            val barH    = (barMaxH * barHeightPct).toInt().coerceAtLeast(if (mins > 0) (4 * dp).toInt() else 0)

            val bar = View(this).apply {
                layoutParams = LinearLayout.LayoutParams((16 * dp).toInt(), barH).apply {
                    bottomMargin = (4 * dp).toInt()
                }
                setBackgroundColor(resources.getColor(R.color.ft_accent, null))
                // Cantonades rodones
                background = resources.getDrawable(R.drawable.bg_bar_chart, null)
                    ?: background
                if (mins == 0) setBackgroundColor(Color.TRANSPARENT)
            }
            col.addView(bar)

            col.addView(TextView(this).apply {
                text = days[i]
                textSize = 9f
                setTextColor(resources.getColor(R.color.ft_muted, null))
                gravity = Gravity.CENTER
            })
            binding.containerBarChart.addView(col)
        }
    }

    private fun checkIfFollowing() {
        val myUid = auth.currentUser?.uid ?: return
        if (targetUserId == myUid) {
            binding.btnFollowUser.visibility = View.GONE
            return
        }
        // Comprovem si existeix el document de follow per saber l'estat actual
        db.collection("follows").document("${myUid}_${targetUserId}").get()
            .addOnSuccessListener { doc ->
                isFollowing = doc.exists()
                updateFollowButton()
            }
    }

    private fun updateFollowButton() {
        binding.btnFollowUser.text = if (isFollowing) "Seguint ✓" else "Seguir"
    }

    private fun toggleFollow() {
        val myUid    = auth.currentUser?.uid ?: return
        val followId = "${myUid}_${targetUserId}"

        if (isFollowing) {
            db.collection("follows").document(followId).delete()
            db.collection("users").document(targetUserId).update("followers", FieldValue.increment(-1))
            db.collection("users").document(myUid).update("following", FieldValue.increment(-1))
            isFollowing = false
            Toast.makeText(this, "Deixat de seguir $targetUsername", Toast.LENGTH_SHORT).show()
        } else {
            db.collection("follows").document(followId)
                .set(mapOf("followerId" to myUid, "followingId" to targetUserId))
            db.collection("users").document(targetUserId).update("followers", FieldValue.increment(1))
            db.collection("users").document(myUid).update("following", FieldValue.increment(1))
            isFollowing = true
            Toast.makeText(this, "Ara segueixes $targetUsername!", Toast.LENGTH_SHORT).show()
        }
        updateFollowButton()
        loadUserProfile()
    }

    private fun loadUserPosts() {
        if (targetUserId.isEmpty()) return
        db.collection("posts")
            .whereEqualTo("userId", targetUserId)
            .get()
            .addOnSuccessListener { docs ->
                val sorted = docs.documents.sortedByDescending { it.getLong("timestamp") ?: 0L }

                if (sorted.isEmpty()) {
                    binding.emptyPosts.visibility   = View.VISIBLE
                    binding.rvUserPosts.visibility  = View.GONE
                    return@addOnSuccessListener
                }
                binding.emptyPosts.visibility  = View.GONE
                binding.rvUserPosts.visibility = View.VISIBLE

                data class PostItem(
                    val id: String, val userId: String, val username: String,
                    val workoutName: String, val duration: String, val volume: String,
                    val timeAgo: String, var likes: Long, var comments: Long
                )
                val items = sorted.map { doc ->
                    val ts      = doc.getLong("timestamp") ?: 0L
                    val elapsed = System.currentTimeMillis() - ts
                    // Formatem el temps transcorregut en minuts, hores o dies
                    val timeAgo = when {
                        elapsed < 3_600_000  -> "fa ${elapsed / 60_000}min"
                        elapsed < 86_400_000 -> "fa ${elapsed / 3_600_000}h"
                        else                 -> "fa ${elapsed / 86_400_000}d"
                    }
                    PostItem(
                        id          = doc.id,
                        userId      = doc.getString("userId") ?: "",
                        username    = targetUsername,
                        workoutName = doc.getString("workoutName") ?: "Entrenament",
                        duration    = doc.getString("duration") ?: "",
                        volume      = doc.getString("volume") ?: "",
                        timeAgo     = timeAgo,
                        likes       = doc.getLong("likes") ?: 0L,
                        comments    = doc.getLong("comments") ?: 0L
                    )
                }.toMutableList()

                binding.rvUserPosts.layoutManager = LinearLayoutManager(this)
                binding.rvUserPosts.adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
                    inner class VH(v: View) : RecyclerView.ViewHolder(v)
                    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
                        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_feed_post, parent, false))
                    override fun getItemCount() = items.size
                    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                        val item = items[position]
                        val v    = holder.itemView
                        v.findViewById<TextView>(R.id.tvAvatar).text      = item.username.firstOrNull()?.uppercaseChar()?.toString() ?: "U"
                        v.findViewById<TextView>(R.id.tvUsername).text    = item.username
                        v.findViewById<TextView>(R.id.tvTimeAgo).text     = item.timeAgo
                        v.findViewById<TextView>(R.id.tvWorkoutName).text = item.workoutName
                        v.findViewById<TextView>(R.id.tvDuration).text    = item.duration
                        v.findViewById<TextView>(R.id.tvVolume).text      = item.volume
                        v.findViewById<TextView>(R.id.tvRecords).text     = ""
                        v.findViewById<TextView>(R.id.tvLikes).text       = item.likes.toString()
                        v.findViewById<TextView>(R.id.tvComments).text    = item.comments.toString()
                        v.findViewById<View>(R.id.btnFollow).visibility   = View.GONE

                        // Pintem la icona de like en vermell si ja l'hem donat, gris si no
                        val liked = myLikedPostIds.contains(item.id)
                        v.findViewById<ImageView>(R.id.ivLikeIcon)
                            .setColorFilter(if (liked) 0xFFE53935.toInt() else 0xFF9E9E9E.toInt())
                        v.findViewById<View>(R.id.btnLike).setOnClickListener {
                            val myUid = auth.currentUser?.uid ?: return@setOnClickListener
                            val likeId = "${myUid}_${item.id}"
                            if (myLikedPostIds.contains(item.id)) {
                                db.collection("likes").document(likeId).delete()
                                db.collection("posts").document(item.id).update("likes", FieldValue.increment(-1))
                                myLikedPostIds.remove(item.id); item.likes--
                            } else {
                                db.collection("likes").document(likeId).set(mapOf("userId" to myUid, "postId" to item.id))
                                db.collection("posts").document(item.id).update("likes", FieldValue.increment(1))
                                myLikedPostIds.add(item.id); item.likes++
                                // Enviem notificació al propietari del post si no és el propi usuari
                                if (item.userId != myUid) {
                                    db.collection("users").document(myUid).get().addOnSuccessListener { d ->
                                        val myUser = d.getString("username") ?: "usuari"
                                        db.collection("notifications").document(item.userId)
                                            .collection("items").add(mapOf(
                                                "type" to "like", "fromUserId" to myUid,
                                                "fromUsername" to myUser, "postId" to item.id,
                                                "text" to "", "timestamp" to System.currentTimeMillis(), "read" to false))
                                    }
                                }
                            }
                            notifyItemChanged(position)
                        }

                        v.findViewById<View>(R.id.btnComment).setOnClickListener {
                            showCommentDialog(item.id, item.userId)
                        }

                        v.findViewById<View>(R.id.tvWorkoutName).setOnClickListener {
                            val intent = Intent(v.context, WorkoutDetailActivity::class.java)
                            intent.putExtra("postId", item.id)
                            v.context.startActivity(intent)
                        }
                    }
                }
            }
    }

    private fun showCommentDialog(postId: String, postOwnerId: String) {
        val myUid = auth.currentUser?.uid ?: return
        val dialogView  = LayoutInflater.from(this).inflate(R.layout.dialog_comments, null)
        val rvComments  = dialogView.findViewById<RecyclerView>(R.id.rvComments)
        val etComment   = dialogView.findViewById<EditText>(R.id.etComment)
        val btnSend     = dialogView.findViewById<View>(R.id.btnSendComment)

        val commentsList = mutableListOf<Pair<String, String>>()
        val commentsAdapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            inner class VH(v: View) : RecyclerView.ViewHolder(v)
            override fun onCreateViewHolder(p: ViewGroup, t: Int) =
                VH(LayoutInflater.from(p.context).inflate(R.layout.item_comment, p, false))
            override fun getItemCount() = commentsList.size
            override fun onBindViewHolder(h: RecyclerView.ViewHolder, pos: Int) {
                h.itemView.findViewById<TextView>(R.id.tvCommentUsername).text = commentsList[pos].first
                h.itemView.findViewById<TextView>(R.id.tvCommentText).text     = commentsList[pos].second
            }
        }
        rvComments.layoutManager = LinearLayoutManager(this)
        rvComments.adapter = commentsAdapter

        // Escoltador en temps real per actualitzar els comentaris sense recarregar
        val listener = db.collection("posts").document(postId)
            .collection("comments").orderBy("timestamp", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, _ ->
                commentsList.clear()
                snap?.documents?.forEach { doc ->
                    commentsList.add((doc.getString("username") ?: "usuari") to (doc.getString("text") ?: ""))
                }
                commentsAdapter.notifyDataSetChanged()
                if (commentsList.isNotEmpty()) rvComments.scrollToPosition(commentsList.size - 1)
            }

        val dialog = AlertDialog.Builder(this, R.style.FitTrackDialog)
            .setView(dialogView)
            // Eliminem l'escoltador quan es tanca el diàleg per evitar fuites de memòria
            .setOnDismissListener { listener.remove() }
            .create()

        btnSend.setOnClickListener {
            val text = etComment.text?.toString()?.trim() ?: ""
            if (text.isEmpty()) return@setOnClickListener
            db.collection("users").document(myUid).get().addOnSuccessListener { userDoc ->
                val username = userDoc.getString("username")
                    ?: auth.currentUser?.email?.substringBefore("@") ?: "usuari"
                db.collection("posts").document(postId).collection("comments")
                    .add(mapOf("userId" to myUid, "username" to username, "text" to text, "timestamp" to System.currentTimeMillis()))
                db.collection("posts").document(postId).update("comments", FieldValue.increment(1))
                etComment.text?.clear()
                // Notificació al propietari si el comentari no és del mateix usuari
                if (postOwnerId != myUid) {
                    db.collection("notifications").document(postOwnerId)
                        .collection("items").add(mapOf(
                            "type" to "comment", "fromUserId" to myUid,
                            "fromUsername" to username, "postId" to postId,
                            "text" to text, "timestamp" to System.currentTimeMillis(), "read" to false))
                }
            }
        }
        dialog.show()
    }

    private fun shareProfile() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "Mira el perfil de $targetUsername a FitTrack!")
        }
        startActivity(Intent.createChooser(intent, "Compartir perfil"))
    }

    private fun openFollowersList(userId: String, username: String, startTab: Int) {
        val intent = Intent(this, FollowersListActivity::class.java)
        intent.putExtra("userId", userId)
        intent.putExtra("username", username)
        intent.putExtra("startTab", startTab)
        startActivity(intent)
    }

    // Formata un número llarg en format llegible (K per milers, M per milions)
    private fun formatCount(n: Long): String = when {
        n >= 1_000_000 -> "${"%.1f".format(n / 1_000_000f)}M"
        n >= 1_000     -> "${"%.1f".format(n / 1_000f)}K"
        else           -> n.toString()
    }
}