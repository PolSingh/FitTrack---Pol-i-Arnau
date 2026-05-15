package com.fittrack.app.ui.home.fragments

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.fittrack.app.R
import com.fittrack.app.databinding.FragmentFeedBinding
import com.fittrack.app.ui.home.UserProfileActivity
import com.fittrack.app.ui.home.WorkoutDetailActivity
import com.fittrack.app.ui.home.SearchUsersActivity
import com.fittrack.app.ui.home.NotificationsActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query

// Data class que representa una publicació del feed amb tota la informació que es mostrarà a la targeta
data class FeedPost(
    val id: String = "",
    val userId: String = "",
    val username: String = "",
    val avatarLetter: String = "",
    val userPhotoUrl: String = "",
    val timeAgo: String = "",
    val workoutName: String = "",
    val duration: String = "",
    val volume: String = "",
    val records: Int = 0,
    val likes: Long = 0,
    val comments: Long = 0,
    val postPhoto: String = ""
)

class FeedFragment : Fragment() {

    // Binding amb doble variable per evitar fuites de memòria quan el fragment es destrueix
    private var _binding: FragmentFeedBinding? = null
    private val binding get() = _binding!!
    // Instàncies de Firestore i FirebaseAuth per accedir a la base de dades i saber qui és l'usuari
    private val db   = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    // Llista de publicacions que es mostraran al feed
    private val posts         = mutableListOf<FeedPost>()
    // Conjunt amb els IDs de les publicacions a les quals l'usuari ja ha donat like
    private val likedPostIds  = mutableSetOf<String>()
    // Conjunt amb els IDs dels usuaris que l'usuari actual ja segueix
    private val followedUserIds = mutableSetOf<String>()

    private lateinit var adapter: FeedAdapter
    // Referència al listener en temps real de Firestore per poder-lo eliminar quan calgui
    private var feedListener: ListenerRegistration? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentFeedBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Creem l'adapter passant la llista i les funcions que s'executaran per cada acció de l'usuari
        adapter = FeedAdapter(posts, likedPostIds, followedUserIds,
            onLike    = { post -> handleLike(post) },
            onComment = { post -> showCommentsDialog(post) },
            onFollow  = { post -> handleFollow(post) },
            onShare   = { post -> handleShare(post) },
            onPostClick = { post ->
                // Quan es clica una publicació obrim el detall de l'entrenament
                val intent = Intent(requireContext(), WorkoutDetailActivity::class.java)
                intent.putExtra("postId", post.id)
                startActivity(intent)
            }
        )
        binding.rvFeed.layoutManager = LinearLayoutManager(requireContext())
        binding.rvFeed.adapter = adapter

        // Botó de lupa → obre la pantalla de cerca d'usuaris
        binding.btnSearch.setOnClickListener {
            startActivity(Intent(requireContext(), SearchUsersActivity::class.java))
        }
        // Botó de campaneta → obre la pantalla de notificacions
        binding.btnNotifications.setOnClickListener {
            startActivity(Intent(requireContext(), NotificationsActivity::class.java))
        }

        // Carreguem primer l'estat de likes i follows per mostrar-ho correctament al feed
        loadMyState()
    }

    /** Carrega likes i follows actuals de l'usuari, després inicia el feed */
    private fun loadMyState() {
        val uid = auth.currentUser?.uid ?: return
        // Contador per saber quan han acabat les dues consultes asíncrones
        var loaded = 0
        val needed = 2

        // Obtenim totes les publicacions a les quals l'usuari ha donat like
        db.collection("likes").whereEqualTo("userId", uid).get()
            .addOnCompleteListener { task ->
                task.result?.forEach { likedPostIds.add(it.getString("postId") ?: "") }
                // Quan les dues consultes han acabat, iniciem el feed en temps real
                if (++loaded == needed) startRealtimeFeed()
            }

        // Obtenim tots els usuaris que l'usuari actual segueix
        db.collection("follows").whereEqualTo("followerId", uid).get()
            .addOnCompleteListener { task ->
                task.result?.forEach { followedUserIds.add(it.getString("followingId") ?: "") }
                // Quan les dues consultes han acabat, iniciem el feed en temps real
                if (++loaded == needed) startRealtimeFeed()
            }
    }

    private fun startRealtimeFeed() {
        // Escoltem els canvis en temps real de les últimes 30 publicacions ordenades per data
        feedListener = db.collection("posts")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(30)
            .addSnapshotListener { snapshot, error ->
                if (!isAdded || error != null) return@addSnapshotListener
                val now = System.currentTimeMillis()
                posts.clear()
                snapshot?.documents?.forEach { doc ->
                    val ts = doc.getLong("timestamp") ?: 0L
                    val elapsed = now - ts
                    // Calculem el temps transcorregut des de la publicació de forma llegible
                    val timeAgo = when {
                        elapsed < 3_600_000   -> "fa ${elapsed / 60_000}min"
                        elapsed < 86_400_000  -> "fa ${elapsed / 3_600_000}h"
                        elapsed < 604_800_000 -> "fa ${elapsed / 86_400_000}d"
                        else -> java.text.SimpleDateFormat("dd MMM", java.util.Locale.getDefault()).format(java.util.Date(ts))
                    }
                    val username = doc.getString("username") ?: "usuari"
                    val userPhotoUrl = doc.getString("userPhotoUrl") ?: ""
                    // Construïm l'objecte FeedPost amb les dades del document de Firestore
                    posts.add(FeedPost(
                        id          = doc.id,
                        userId      = doc.getString("userId") ?: "",
                        username    = username,
                        // Agafem la primera lletra del nom en majúscula per a l'avatar de text
                        avatarLetter= username.firstOrNull()?.uppercaseChar()?.toString() ?: "U",
                        userPhotoUrl= userPhotoUrl,
                        timeAgo     = timeAgo,
                        workoutName = doc.getString("workoutName") ?: "Entrenament",
                        duration    = doc.getString("duration") ?: "—",
                        volume      = doc.getString("volume") ?: "—",
                        records     = (doc.getLong("records") ?: 0L).toInt(),
                        likes       = doc.getLong("likes") ?: 0L,
                        comments    = doc.getLong("comments") ?: 0L,
                        postPhoto   = doc.getString("postPhoto") ?: ""
                    ))
                }
                // Mostrem o amaguem el missatge de feed buit segons si hi ha publicacions
                binding.emptyState.visibility = if (posts.isEmpty()) View.VISIBLE else View.GONE
                binding.rvFeed.visibility     = if (posts.isEmpty()) View.GONE   else View.VISIBLE
                adapter.notifyDataSetChanged()
            }
    }

    private fun handleLike(post: FeedPost) {
        val uid    = auth.currentUser?.uid ?: return
        // L'ID del like es forma amb l'UID de l'usuari i l'ID del post per ser únic
        val likeId = "${uid}_${post.id}"
        if (likedPostIds.contains(post.id)) {
            // Si ja tenia like el traiem: esborrem el document i decrementem el comptador
            db.collection("likes").document(likeId).delete()
            db.collection("posts").document(post.id).update("likes", FieldValue.increment(-1))
            likedPostIds.remove(post.id)
        } else {
            // Si no tenia like l'afegim: creem el document i incrementem el comptador
            db.collection("likes").document(likeId).set(mapOf("userId" to uid, "postId" to post.id))
            db.collection("posts").document(post.id).update("likes", FieldValue.increment(1))
            likedPostIds.add(post.id)
            // Enviem una notificació al propietari del post si no és el mateix usuari
            if (post.userId != uid) {
                db.collection("users").document(uid).get().addOnSuccessListener { myDoc ->
                    val myUsername = myDoc.getString("username") ?: "usuari"
                    db.collection("notifications").document(post.userId)
                        .collection("items").add(mapOf(
                            "type"         to "like",
                            "fromUserId"   to uid,
                            "fromUsername" to myUsername,
                            "postId"       to post.id,
                            "text"         to "",
                            "timestamp"    to System.currentTimeMillis(),
                            "read"         to false
                        ))
                }
            }
        }
        adapter.notifyDataSetChanged()
    }

    private fun handleFollow(post: FeedPost) {
        val myUid  = auth.currentUser?.uid ?: return
        // No podem seguir-nos a nosaltres mateixos ni a usuaris sense ID
        if (post.userId == myUid || post.userId.isEmpty()) return
        val followId = "${myUid}_${post.userId}"
        if (followedUserIds.contains(post.userId)) {
            // Si ja el seguíem, deixem de seguir-lo i actualitzem els comptadors d'ambdós usuaris
            db.collection("follows").document(followId).delete()
            db.collection("users").document(post.userId).update("followers", FieldValue.increment(-1))
            db.collection("users").document(myUid).update("following", FieldValue.increment(-1))
            followedUserIds.remove(post.userId)
            Toast.makeText(requireContext(), "Deixat de seguir ${post.username}", Toast.LENGTH_SHORT).show()
        } else {
            // Si no el seguíem, comencem a seguir-lo i actualitzem els comptadors
            db.collection("follows").document(followId).set(mapOf("followerId" to myUid, "followingId" to post.userId))
            db.collection("users").document(post.userId).update("followers", FieldValue.increment(1))
            db.collection("users").document(myUid).update("following", FieldValue.increment(1))
            followedUserIds.add(post.userId)
            Toast.makeText(requireContext(), "✅ Ara segueixes ${post.username}!", Toast.LENGTH_SHORT).show()
        }
        adapter.notifyDataSetChanged()
    }

    private fun handleShare(post: FeedPost) {
        // Creem un Intent de compartir amb un text predefinit que inclou el nom del workout i l'usuari
        val text = "He vist '${post.workoutName}' de ${post.username} a FitTrack! 💪"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(intent, "Compartir entrenament"))
    }

    private fun showCommentsDialog(post: FeedPost) {
        // Inflem el layout del diàleg de comentaris
        val dialogView  = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_comments, null)
        val rvComments  = dialogView.findViewById<RecyclerView>(R.id.rvComments)
        val etComment   = dialogView.findViewById<EditText>(R.id.etComment)
        val btnSend     = dialogView.findViewById<View>(R.id.btnSendComment)
        val tvTitle     = dialogView.findViewById<TextView>(R.id.tvCommentsTitle)
        tvTitle.text    = "Comentaris (${post.username})"

        // Llista que guardará els comentaris com a parells (nom d'usuari, text del comentari)
        val commentsList = mutableListOf<Pair<String, String>>()
        // Adapter anònim per mostrar els comentaris dins del RecyclerView del diàleg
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
        rvComments.layoutManager = LinearLayoutManager(requireContext())
        rvComments.adapter = commentsAdapter

        // Escoltem els comentaris en temps real ordenats del més antic al més nou
        val commentsListener = db.collection("posts").document(post.id)
            .collection("comments")
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, _ ->
                commentsList.clear()
                snap?.documents?.forEach { doc ->
                    commentsList.add((doc.getString("username") ?: "usuari") to (doc.getString("text") ?: ""))
                }
                commentsAdapter.notifyDataSetChanged()
                // Fem scroll automàtic fins a l'últim comentari
                if (commentsList.isNotEmpty()) rvComments.scrollToPosition(commentsList.size - 1)
            }

        // Quan es tanca el diàleg eliminem el listener per no consumir recursos innecessàriament
        val dialog = AlertDialog.Builder(requireContext(), R.style.FitTrackDialog)
            .setView(dialogView)
            .setOnDismissListener { commentsListener.remove() }
            .create()

        btnSend.setOnClickListener {
            val text = etComment.text?.toString()?.trim() ?: ""
            // No enviem comentaris buits
            if (text.isEmpty()) return@setOnClickListener
            val uid = auth.currentUser?.uid ?: return@setOnClickListener
            // Obtenim el nom de l'usuari actual per guardar-lo amb el comentari
            db.collection("users").document(uid).get().addOnSuccessListener { userDoc ->
                val username = userDoc.getString("username")
                    ?: auth.currentUser?.email?.substringBefore("@") ?: "usuari"
                val comment = mapOf("userId" to uid, "username" to username, "text" to text,
                    "timestamp" to System.currentTimeMillis())
                // Guardem el comentari i incrementem el comptador de comentaris del post
                db.collection("posts").document(post.id).collection("comments").add(comment)
                db.collection("posts").document(post.id).update("comments", FieldValue.increment(1))
                etComment.text?.clear()
                // Enviem una notificació al propietari del post si no és el mateix usuari
                if (post.userId.isNotEmpty() && post.userId != uid) {
                    db.collection("notifications").document(post.userId)
                        .collection("items").add(mapOf(
                            "type"         to "comment",
                            "fromUserId"   to uid,
                            "fromUsername" to username,
                            "postId"       to post.id,
                            "text"         to text,
                            "timestamp"    to System.currentTimeMillis(),
                            "read"         to false
                        ))
                }
            }
        }
        dialog.show()
    }

    override fun onDestroyView() {
        // Eliminem el listener del feed per evitar fuites de memòria quan el fragment es destrueix
        feedListener?.remove()
        super.onDestroyView()
        _binding = null
    }
}

// ──────────────────────────────────────────────────────────────
class FeedAdapter(
    private val posts: List<FeedPost>,
    private val likedIds: Set<String>,
    private val followedIds: Set<String>,
    private val onLike:      (FeedPost) -> Unit,
    private val onComment:   (FeedPost) -> Unit,
    private val onFollow:    (FeedPost) -> Unit,
    private val onShare:     (FeedPost) -> Unit,
    private val onPostClick: (FeedPost) -> Unit
) : RecyclerView.Adapter<FeedAdapter.VH>() {

    // ViewHolder que guarda la referència a la vista de cada publicació del feed
    inner class VH(val view: View) : RecyclerView.ViewHolder(view)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_feed_post, parent, false))

    override fun getItemCount() = posts.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val p = posts[position]
        val v = holder.view

        val avatarTv = v.findViewById<TextView>(R.id.tvAvatar)
        val avatarIv = v.findViewById<ImageView?>(R.id.ivAvatarPhoto)
        avatarTv.text = p.avatarLetter

        // Mostra foto de perfil de l'usuari (Base64 o URL)
        if (p.userPhotoUrl.isNotEmpty() && avatarIv != null) {
            avatarIv.visibility = View.VISIBLE
            avatarTv.visibility = View.GONE
            if (p.userPhotoUrl.startsWith("data:image")) {
                try {
                    // Decodifiquem la imatge en Base64 i la carreguem amb Glide en format circular
                    val b64 = p.userPhotoUrl.substringAfter(",")
                    val bytes = android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
                    val bmp = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    com.bumptech.glide.Glide.with(v.context).load(bmp).circleCrop().into(avatarIv)
                } catch (e: Exception) {
                    // Si hi ha un error descodificant, tornem a mostrar la lletra de l'avatar
                    avatarIv.visibility = View.GONE
                    avatarTv.visibility = View.VISIBLE
                }
            } else {
                // Si és una URL normal la carreguem directament amb Glide en format circular
                com.bumptech.glide.Glide.with(v.context).load(p.userPhotoUrl).circleCrop().into(avatarIv)
            }
        } else {
            // Si no hi ha foto mostrem la lletra de l'avatar
            avatarIv?.visibility = View.GONE
            avatarTv.visibility = View.VISIBLE
        }

        // Omplim les dades bàsiques de la publicació
        v.findViewById<TextView>(R.id.tvUsername).text    = p.username
        v.findViewById<TextView>(R.id.tvTimeAgo).text     = p.timeAgo
        v.findViewById<TextView>(R.id.tvWorkoutName).text = p.workoutName
        v.findViewById<TextView>(R.id.tvDuration).text    = p.duration
        v.findViewById<TextView>(R.id.tvVolume).text      = p.volume
        // Només mostrem els rècords si n'hi ha algun
        v.findViewById<TextView>(R.id.tvRecords).text     = if (p.records > 0) "${p.records} rèc." else ""

        // Foto del post: la mostrem si existeix, tant en Base64 com en URL
        val ivPostPhoto = v.findViewById<ImageView>(R.id.ivPostPhoto)
        if (p.postPhoto.isNotEmpty()) {
            ivPostPhoto.visibility = View.VISIBLE
            if (p.postPhoto.startsWith("data:image")) {
                try {
                    // Decodifiquem la foto del post en Base64 i la carreguem amb Glide
                    val b64bytes = android.util.Base64.decode(
                        p.postPhoto.substringAfter(","), android.util.Base64.DEFAULT)
                    val bmp = android.graphics.BitmapFactory.decodeByteArray(b64bytes, 0, b64bytes.size)
                    com.bumptech.glide.Glide.with(v.context).load(bmp).centerCrop().into(ivPostPhoto)
                } catch (e: Exception) {
                    ivPostPhoto.visibility = View.GONE
                }
            } else {
                com.bumptech.glide.Glide.with(v.context).load(p.postPhoto).centerCrop().into(ivPostPhoto)
            }
        } else {
            ivPostPhoto.visibility = View.GONE
        }
        // Mostrem el nombre de likes i comentaris
        v.findViewById<TextView>(R.id.tvLikes).text       = p.likes.toString()
        v.findViewById<TextView>(R.id.tvComments).text    = p.comments.toString()

        // Like: posem la icona en vermell si l'usuari ja ha donat like, en gris si no
        val liked     = likedIds.contains(p.id)
        val likeColor = if (liked) 0xFFE53935.toInt() else 0xFF9E9E9E.toInt()
        v.findViewById<ImageView>(R.id.ivLikeIcon).setColorFilter(likeColor)

        // Botó de seguir: l'amaguem si el post és del propi usuari, si no mostrem l'estat correcte
        val followTv  = v.findViewById<TextView>(R.id.btnFollow)
        val myUid     = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
        if (p.userId == myUid || p.userId.isEmpty()) {
            followTv.visibility = View.GONE
        } else {
            followTv.visibility = View.VISIBLE
            followTv.text = if (followedIds.contains(p.userId)) "✓ Seguint" else "+ Seguir"
        }

        // Assignem els listeners de clic a cada botó d'acció de la publicació
        v.findViewById<View>(R.id.btnLike).setOnClickListener      { onLike(p) }
        v.findViewById<View>(R.id.btnComment).setOnClickListener   { onComment(p) }
        v.findViewById<View>(R.id.btnSharePost).setOnClickListener { onShare(p) }
        v.findViewById<View>(R.id.btnFollow).setOnClickListener    { onFollow(p) }
        // Clic al nom de l'usuari → obrim el perfil d'aquest usuari
        v.findViewById<View>(R.id.tvUsername).setOnClickListener {
            val ctx = v.context
            val intent = Intent(ctx, UserProfileActivity::class.java)
            intent.putExtra("userId", p.userId)
            intent.putExtra("username", p.username)
            ctx.startActivity(intent)
        }
        // Clic al nom/stats del workout → detall de l'entrenament
        v.findViewById<View>(R.id.tvWorkoutName).setOnClickListener { onPostClick(p) }
        v.findViewById<View>(R.id.tvDuration).setOnClickListener   { onPostClick(p) }
        v.findViewById<View>(R.id.tvVolume).setOnClickListener     { onPostClick(p) }
    }
}