package com.fittrack.app.ui.home

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.fittrack.app.R
import com.fittrack.app.databinding.ActivityFollowersListBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

class FollowersListActivity : AppCompatActivity() {

    private lateinit var binding: ActivityFollowersListBinding
    // Instàncies de Firestore i FirebaseAuth per accedir a la base de dades i obtenir l'usuari actual
    private val db   = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    // Pestanya activa: 0 = Seguidors, 1 = Seguint
    private var currentTab = 0 // 0 = Seguidors, 1 = Seguint

    // ID de l'usuari del qual volem veure seguidors o seguits
    private var targetUserId = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFollowersListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Obtenim les dades passades per Intent: usuari objectiu, nom d'usuari i pestanya inicial
        targetUserId = intent.getStringExtra("userId") ?: auth.currentUser?.uid ?: ""
        val username = intent.getStringExtra("username") ?: "usuari"
        currentTab   = intent.getIntExtra("startTab", 0)

        binding.tvTitle.text = username
        // Quan es prem el botó de tornar enrere tanquem l'activitat
        binding.btnBack.setOnClickListener { finish() }

        // Quan es clica cada pestanya canviem la vista corresponent
        binding.tabFollowers.setOnClickListener { switchTab(0) }
        binding.tabFollowing.setOnClickListener { switchTab(1) }

        // Mostrem la pestanya inicial rebuda per Intent
        switchTab(currentTab)
    }

    private fun switchTab(tab: Int) {
        currentTab = tab
        // Actualitzem el color i la negreta de les pestanyes per indicar quina està activa
        binding.tabFollowers.setTextColor(getColor(if (tab == 0) R.color.ft_accent else R.color.ft_muted))
        binding.tabFollowers.setTypeface(null, if (tab == 0) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
        binding.tabFollowing.setTextColor(getColor(if (tab == 1) R.color.ft_accent else R.color.ft_muted))
        binding.tabFollowing.setTypeface(null, if (tab == 1) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
        // Carreguem la llista corresponent a la pestanya seleccionada
        if (tab == 0) loadFollowers() else loadFollowing()
    }

    /** Carrega usuaris que segueixen targetUserId */
    private fun loadFollowers() {
        // Busquem tots els documents de "follows" on el camp followingId és el nostre usuari objectiu
        db.collection("follows")
            .whereEqualTo("followingId", targetUserId)
            .get()
            .addOnSuccessListener { docs ->
                // Extraiem els IDs dels seguidors i els passem per carregar les seves dades
                val userIds = docs.mapNotNull { it.getString("followerId") }
                fetchAndShowUsers(userIds)
            }
    }

    /** Carrega usuaris que targetUserId segueix */
    private fun loadFollowing() {
        // Busquem tots els documents de "follows" on el camp followerId és el nostre usuari objectiu
        db.collection("follows")
            .whereEqualTo("followerId", targetUserId)
            .get()
            .addOnSuccessListener { docs ->
                // Extraiem els IDs dels usuaris seguits i els passem per carregar les seves dades
                val userIds = docs.mapNotNull { it.getString("followingId") }
                fetchAndShowUsers(userIds)
            }
    }

    private fun fetchAndShowUsers(userIds: List<String>) {
        // Si la llista és buida no mostrem res
        if (userIds.isEmpty()) {
            binding.rvUsers.adapter = null
            return
        }

        val users = mutableListOf<Map<String, String>>()
        // Contador per saber quan han acabat totes les consultes asíncrones
        var loaded = 0

        // Per cada ID d'usuari fem una consulta per obtenir el nom i el pla
        userIds.forEach { uid ->
            db.collection("users").document(uid).get()
                .addOnSuccessListener { doc ->
                    val username = doc.getString("username") ?: uid
                    val plan     = doc.getString("plan") ?: "free"
                    users.add(mapOf("uid" to uid, "username" to username, "plan" to plan))
                    loaded++
                    // Quan totes les consultes han acabat, muntem l'adapter
                    if (loaded == userIds.size) {
                        setupAdapter(users)
                    }
                }
                .addOnFailureListener {
                    // Si hi ha un error, comptem igualment per no bloquejar la càrrega
                    loaded++
                    if (loaded == userIds.size) setupAdapter(users)
                }
        }
    }

    private fun setupAdapter(users: List<Map<String, String>>) {
        val myUid = auth.currentUser?.uid ?: ""
        binding.rvUsers.layoutManager = LinearLayoutManager(this)
        // Creem un adapter anònim directament aquí perquè és senzill i no cal una classe separada
        binding.rvUsers.adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            inner class VH(v: View) : RecyclerView.ViewHolder(v)
            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
                // Inflem el layout de cada fila d'usuari
                val v = LayoutInflater.from(parent.context).inflate(R.layout.item_user_row, parent, false)
                return VH(v)
            }
            override fun getItemCount() = users.size
            override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                val user     = users[position]
                val uid      = user["uid"] ?: ""
                val username = user["username"] ?: ""
                val plan     = user["plan"] ?: "free"
                val v        = holder.itemView

                // Posem la inicial del nom en majúscula com a avatar de text
                v.findViewById<TextView>(R.id.tvUserAvatar).text = username.firstOrNull()?.uppercaseChar()?.toString() ?: "U"
                v.findViewById<TextView>(R.id.tvUserName).text   = username
                // Mostrem l'etiqueta de pla (PRO, ELITE) o res si és gratuït
                v.findViewById<TextView>(R.id.tvUserPlan).text   = when (plan) { "pro" -> "⚡ PRO"; "elite" -> "👑 ELITE"; else -> "" }

                val btnFollow = v.findViewById<android.widget.Button>(R.id.btnFollowItem)
                if (uid == myUid) {
                    // No mostrem el botó de seguir si la fila correspon al propi usuari
                    btnFollow.visibility = View.GONE
                } else {
                    btnFollow.visibility = View.VISIBLE
                    // Comprova si ja el segueixo consultant el document de follows
                    db.collection("follows").document("${myUid}_${uid}").get()
                        .addOnSuccessListener { doc ->
                            // Actualitzem el text del botó segons si ja el seguim o no
                            btnFollow.text = if (doc.exists()) "✓ Seguint" else "+ Seguir"
                            btnFollow.setOnClickListener {
                                if (doc.exists()) {
                                    // Si ja el seguim, deixem de seguir-lo i actualitzem els comptadors
                                    db.collection("follows").document("${myUid}_${uid}").delete()
                                    db.collection("users").document(uid).update("followers", FieldValue.increment(-1))
                                    db.collection("users").document(myUid).update("following", FieldValue.increment(-1))
                                    btnFollow.text = "+ Seguir"
                                    Toast.makeText(this@FollowersListActivity, "Deixat de seguir $username", Toast.LENGTH_SHORT).show()
                                } else {
                                    // Si no el seguim, comencem a seguir-lo i actualitzem els comptadors
                                    db.collection("follows").document("${myUid}_${uid}")
                                        .set(mapOf("followerId" to myUid, "followingId" to uid))
                                    db.collection("users").document(uid).update("followers", FieldValue.increment(1))
                                    db.collection("users").document(myUid).update("following", FieldValue.increment(1))
                                    btnFollow.text = "✓ Seguint"
                                    Toast.makeText(this@FollowersListActivity, "✅ Seguint $username", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                }

                // Clic al nom → obre UserProfileActivity per veure el perfil d'aquest usuari
                v.setOnClickListener {
                    val intent = Intent(this@FollowersListActivity, UserProfileActivity::class.java)
                    intent.putExtra("userId", uid)
                    intent.putExtra("username", username)
                    startActivity(intent)
                }
            }
        }
    }
}