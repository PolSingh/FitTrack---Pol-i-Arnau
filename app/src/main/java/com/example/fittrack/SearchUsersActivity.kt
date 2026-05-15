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

    private lateinit var binding: ActivitySearchUsersBinding
    private val db   = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val results = mutableListOf<UserResult>()
    private lateinit var adapter: SearchAdapter

    data class UserResult(
        val uid: String,
        val username: String,
        val bio: String,
        var isFollowing: Boolean = false
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySearchUsersBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBack.setOnClickListener { finish() }

        adapter = SearchAdapter(results) { user -> toggleFollow(user) }
        binding.rvResults.layoutManager = LinearLayoutManager(this)
        binding.rvResults.adapter = adapter

        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
            override fun onTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {
                val query = s?.toString()?.trim() ?: ""
                if (query.length >= 2) searchUsers(query)
                else {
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

    private fun searchUsers(query: String) {
        val myUid = auth.currentUser?.uid ?: return
        val end   = query + "\uf8ff"   // Firestore prefix-range trick

        db.collection("users")
            .whereGreaterThanOrEqualTo("username", query)
            .whereLessThanOrEqualTo("username", end)
            .limit(20)
            .get()
            .addOnSuccessListener { docs ->
                results.clear()
                // Carrega els follows actuals per saber quins ja seguim
                db.collection("users").document(myUid)
                    .collection("following").get()
                    .addOnSuccessListener { followDocs ->
                        val followingIds = followDocs.documents.map { it.id }.toSet()
                        docs.forEach { doc ->
                            if (doc.id == myUid) return@forEach
                            results.add(
                                UserResult(
                                    uid        = doc.id,
                                    username   = doc.getString("username") ?: "",
                                    bio        = doc.getString("bio") ?: "",
                                    isFollowing = doc.id in followingIds
                                )
                            )
                        }
                        adapter.notifyDataSetChanged()
                        binding.rvResults.visibility = if (results.isEmpty()) View.GONE else View.VISIBLE
                        binding.tvSearchHint.visibility = View.VISIBLE
                        binding.tvSearchHint.text = if (results.isEmpty())
                            "Cap usuari trobat per \"$query\""
                        else ""
                    }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Error cercant: ${it.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun toggleFollow(user: UserResult) {
        val myUid = auth.currentUser?.uid ?: return
        val db    = FirebaseFirestore.getInstance()

        if (user.isFollowing) {
            // Unfollow
            db.collection("users").document(myUid)
                .collection("following").document(user.uid).delete()
            db.collection("users").document(user.uid)
                .collection("followers").document(myUid).delete()
            db.collection("users").document(user.uid)
                .update("followersCount", FieldValue.increment(-1))
            user.isFollowing = false
        } else {
            // Follow
            db.collection("users").document(myUid)
                .collection("following").document(user.uid).set(mapOf("since" to System.currentTimeMillis()))
            db.collection("users").document(user.uid)
                .collection("followers").document(myUid).set(mapOf("since" to System.currentTimeMillis()))
            db.collection("users").document(user.uid)
                .update("followersCount", FieldValue.increment(1))
            user.isFollowing = true
        }
        adapter.notifyDataSetChanged()
    }
}

class SearchAdapter(
    private val items: List<SearchUsersActivity.UserResult>,
    private val onFollow: (SearchUsersActivity.UserResult) -> Unit
) : RecyclerView.Adapter<SearchAdapter.VH>() {

    inner class VH(val view: View) : RecyclerView.ViewHolder(view)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_search_result, parent, false)
        return VH(v)
    }

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val user = items[position]
        val v    = holder.view

        v.findViewById<TextView>(R.id.tvResultAvatar).text =
            user.username.firstOrNull()?.uppercaseChar()?.toString() ?: "U"
        v.findViewById<TextView>(R.id.tvResultUsername).text = user.username

        val tvBio = v.findViewById<TextView>(R.id.tvResultBio)
        if (user.bio.isNotEmpty()) {
            tvBio.text       = user.bio
            tvBio.visibility = View.VISIBLE
        } else {
            tvBio.visibility = View.GONE
        }

        val btn = v.findViewById<Button>(R.id.btnFollowResult)
        btn.text = if (user.isFollowing) "Seguint" else "Seguir"
        btn.setOnClickListener { onFollow(user) }

        // Clic a la fila → obre el perfil
        v.setOnClickListener {
            val ctx = v.context
            val intent = android.content.Intent(ctx, com.fittrack.app.ui.home.UserProfileActivity::class.java)
            intent.putExtra("userId", user.uid)
            intent.putExtra("username", user.username)
            ctx.startActivity(intent)
        }
    }
}
