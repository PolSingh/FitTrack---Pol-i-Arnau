package com.fittrack.app.ui.home

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.fittrack.app.R
import com.fittrack.app.databinding.ActivitySearchUsersBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

class SearchUsersActivity : AppCompatActivity() {

    // Variable per al view binding que ens permet accedir als elements del layout
    private lateinit var binding: ActivitySearchUsersBinding
    // Instàncies de Firestore i FirebaseAuth per accedir a la base de dades i l'autenticació
    private val db   = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    // Llista mutable que guarda els resultats de la cerca d'usuaris
    private val results = mutableListOf<UserResult>()
    // Adapter del RecyclerView que mostra els resultats de la cerca
    private lateinit var adapter: SearchAdapter

    // Data class que representa un usuari trobat a la cerca
    data class UserResult(
        val uid: String,
        val username: String,
        val bio: String,
        // Variable que indica si ja estem seguint aquest usuari, per defecte false
        var isFollowing: Boolean = false
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Inflem el layout amb el view binding i el posem com a vista principal
        binding = ActivitySearchUsersBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Quan es prem el botó de tornar enrere tanquem l'activitat
        binding.btnBack.setOnClickListener { finish() }

        // Creem l'adapter passant la llista de resultats i la funció de seguir/deixar de seguir
        adapter = SearchAdapter(results) { user -> toggleFollow(user) }
        binding.rvResults.layoutManager = LinearLayoutManager(this)
        binding.rvResults.adapter = adapter

        // Afegim un TextWatcher per detectar quan l'usuari escriu al camp de cerca
        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {
                val query = s?.toString()?.trim() ?: ""
                // Només cerquem si hi ha almenys 2 caràcters per evitar cerques massa genèriques
                if (query.length >= 2) searchUsers(query)
                else {
                    // Si hi ha menys de 2 caràcters buidem els resultats i mostrem el missatge d'ajuda
                    results.clear()
                    adapter.notifyDataSetChanged()
                    binding.rvResults.visibility   = View.GONE
                    binding.tvSearchHint.visibility = View.VISIBLE
                    binding.tvSearchHint.text = "Escriu el nom d'usuari per buscar"
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    // Funció que cerca usuaris a Firestore que el nom comenci per la consulta donada
    private fun searchUsers(query: String) {
        val myUid = auth.currentUser?.uid ?: return
        // Truc de Firestore per fer cerca per prefix: afegim el caràcter \uf8ff al final
        val end   = query + "\uf8ff"

        // Cerquem usuaris el nom dels quals estigui entre "query" i "query\uf8ff"
        db.collection("users")
            .whereGreaterThanOrEqualTo("username", query)
            .whereLessThanOrEqualTo("username", end)
            .limit(20)
            .get()
            .addOnSuccessListener { docs ->
                results.clear()
                // Carrega els follows actuals per saber quins usuaris ja seguim
                db.collection("users").document(myUid)
                    .collection("following").get()
                    .addOnSuccessListener { followDocs ->
                        // Creem un conjunt amb els ids dels usuaris que ja seguim per consulta ràpida
                        val followingIds = followDocs.documents.map { it.id }.toSet()
                        docs.forEach { doc ->
                            // Saltem el nostre propi perfil per no aparèixer als resultats
                            if (doc.id == myUid) return@forEach
                            results.add(
                                UserResult(
                                    uid        = doc.id,
                                    username   = doc.getString("username") ?: "",
                                    bio        = doc.getString("bio") ?: "",
                                    // Comprovem si l'usuari trobat ja el seguim
                                    isFollowing = doc.id in followingIds
                                )
                            )
                        }
                        adapter.notifyDataSetChanged()
                        // Mostrem el RecyclerView si hi ha resultats, si no el amaguem
                        binding.rvResults.visibility = if (results.isEmpty()) View.GONE else View.VISIBLE
                        binding.tvSearchHint.visibility = View.VISIBLE
                        // Mostrem el missatge "cap usuari trobat" si la llista és buida
                        binding.tvSearchHint.text = if (results.isEmpty())
                            "Cap usuari trobat per \"$query\""
                        else ""
                    }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Error cercant: ${it.message}", Toast.LENGTH_SHORT).show()
            }
    }

    // Funció que gestiona el seguir/deixar de seguir un usuari dels resultats
    private fun toggleFollow(user: UserResult) {
        val myUid = auth.currentUser?.uid ?: return
        val db    = FirebaseFirestore.getInstance()

        if (user.isFollowing) {
            // Unfollow: eliminem l'usuari de la nostra llista de "following"
            db.collection("users").document(myUid)
                .collection("following").document(user.uid).delete()
            // Eliminem el nostre uid de la llista de "followers" de l'altre usuari
            db.collection("users").document(user.uid)
                .collection("followers").document(myUid).delete()
            // Decrementem el comptador de seguidors de l'altre usuari
            db.collection("users").document(user.uid)
                .update("followersCount", FieldValue.increment(-1))
            user.isFollowing = false
        } else {
            // Follow: afegim l'usuari a la nostra llista de "following" amb la data d'inici
            db.collection("users").document(myUid)
                .collection("following").document(user.uid).set(mapOf("since" to System.currentTimeMillis()))
            // Afegim el nostre uid a la llista de "followers" de l'altre usuari
            db.collection("users").document(user.uid)
                .collection("followers").document(myUid).set(mapOf("since" to System.currentTimeMillis()))
            // Incrementem el comptador de seguidors de l'altre usuari
            db.collection("users").document(user.uid)
                .update("followersCount", FieldValue.increment(1))
            user.isFollowing = true
        }
        // Notifiquem l'adapter per actualitzar el botó de seguir/deixar de seguir
        adapter.notifyDataSetChanged()
    }
}

// Adapter del RecyclerView que mostra la llista de resultats de cerca d'usuaris
class SearchAdapter(
    private val items: List<SearchUsersActivity.UserResult>,
    // Callback que s'executa quan l'usuari prem el botó de seguir/deixar de seguir
    private val onFollow: (SearchUsersActivity.UserResult) -> Unit
) : RecyclerView.Adapter<SearchAdapter.VH>() {

    // ViewHolder que guarda la referència a la vista de cada element de la llista
    inner class VH(val view: View) : RecyclerView.ViewHolder(view)

    // Inflem el layout de cada element de la llista i el retornem dins d'un ViewHolder
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_search_result, parent, false)
        return VH(v)
    }

    // Retornem el nombre total d'elements que té la llista de resultats
    override fun getItemCount() = items.size

    // Assignem les dades de cada usuari a les vistes corresponents
    override fun onBindViewHolder(holder: VH, position: Int) {
        val user = items[position]
        val v    = holder.view

        // Mostrem la primera lletra del nom d'usuari com a avatar de text
        v.findViewById<TextView>(R.id.tvResultAvatar).text =
            user.username.firstOrNull()?.uppercaseChar()?.toString() ?: "U"
        v.findViewById<TextView>(R.id.tvResultUsername).text = user.username

        // Mostrem la bio si n'hi ha, si no amaguem el TextView per no deixar espai buit
        val tvBio = v.findViewById<TextView>(R.id.tvResultBio)
        if (user.bio.isNotEmpty()) {
            tvBio.text       = user.bio
            tvBio.visibility = View.VISIBLE
        } else {
            tvBio.visibility = View.GONE
        }

        // Canviem el text del botó segons si ja seguim l'usuari o no
        val btn = v.findViewById<Button>(R.id.btnFollowResult)
        btn.text = if (user.isFollowing) "Seguint" else "Seguir"
        // Quan es prem el botó cridem el callback de seguir/deixar de seguir
        btn.setOnClickListener { onFollow(user) }

        // Clic a la fila → obre el perfil públic de l'usuari seleccionat
        v.setOnClickListener {
            val ctx = v.context
            val intent = android.content.Intent(ctx, com.fittrack.app.ui.home.UserProfileActivity::class.java)
            intent.putExtra("userId", user.uid)
            intent.putExtra("username", user.username)
            ctx.startActivity(intent)
        }
    }
}