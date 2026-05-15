package com.fittrack.app.ui.home

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.fittrack.app.R
import com.fittrack.app.databinding.ActivityNotificationsBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

data class AppNotification(
    val id: String = "",
    val type: String = "",          // "like" | "comment" | "new_post" | "follow"
    val fromUserId: String = "",
    val fromUsername: String = "",
    val postId: String = "",
    val text: String = "",
    val timestamp: Long = 0L,
    var read: Boolean = false
)

class NotificationsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityNotificationsBinding
    private val db   = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val notifs = mutableListOf<AppNotification>()
    private lateinit var adapter: NotifAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityNotificationsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBack.setOnClickListener { finish() }

        adapter = NotifAdapter(notifs) { notif -> openPost(notif) }
        binding.rvNotifications.layoutManager = LinearLayoutManager(this)
        binding.rvNotifications.adapter = adapter

        binding.btnMarkAll.setOnClickListener { markAllRead() }

        loadNotifications()
    }

    private fun loadNotifications() {
        val uid = auth.currentUser?.uid ?: return
        db.collection("notifications").document(uid)
            .collection("items")
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(50)
            .get()
            .addOnSuccessListener { docs ->
                notifs.clear()
                docs.forEach { doc ->
                    notifs.add(
                        AppNotification(
                            id            = doc.id,
                            type          = doc.getString("type")          ?: "",
                            fromUserId    = doc.getString("fromUserId")    ?: "",
                            fromUsername  = doc.getString("fromUsername")  ?: "",
                            postId        = doc.getString("postId")        ?: "",
                            text          = doc.getString("text")          ?: "",
                            timestamp     = doc.getLong("timestamp")       ?: 0L,
                            read          = doc.getBoolean("read")         ?: false
                        )
                    )
                }
                binding.rvNotifications.visibility    = if (notifs.isEmpty()) View.GONE  else View.VISIBLE
                binding.emptyNotifications.visibility = if (notifs.isEmpty()) View.VISIBLE else View.GONE
                adapter.notifyDataSetChanged()
            }
    }

    private fun markAllRead() {
        val uid = auth.currentUser?.uid ?: return
        notifs.forEach { n ->
            if (!n.read) {
                db.collection("notifications").document(uid)
                    .collection("items").document(n.id)
                    .update("read", true)
                n.read = true
            }
        }
        adapter.notifyDataSetChanged()
    }

    private fun openPost(notif: AppNotification) {
        if (notif.postId.isNotEmpty()) {
            val intent = Intent(this, WorkoutDetailActivity::class.java)
            intent.putExtra("postId", notif.postId)
            startActivity(intent)
        } else if (notif.fromUserId.isNotEmpty()) {
            val intent = Intent(this, UserProfileActivity::class.java)
            intent.putExtra("userId", notif.fromUserId)
            intent.putExtra("username", notif.fromUsername)
            startActivity(intent)
        }
        // Marcar com llegida
        if (!notif.read) {
            val uid = auth.currentUser?.uid ?: return
            db.collection("notifications").document(uid)
                .collection("items").document(notif.id).update("read", true)
            notif.read = true
            adapter.notifyDataSetChanged()
        }
    }
}

// ──────────────────────────────────────────────────────────────
class NotifAdapter(
    private val items: List<AppNotification>,
    private val onClick: (AppNotification) -> Unit
) : RecyclerView.Adapter<NotifAdapter.VH>() {

    inner class VH(val view: View) : RecyclerView.ViewHolder(view)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_notification, parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val n   = items[position]
        val v   = holder.view
        val ctx = v.context

        v.findViewById<View>(R.id.viewUnread).visibility =
            if (n.read) View.INVISIBLE else View.VISIBLE

        v.findViewById<TextView>(R.id.tvNotifAvatar).text =
            n.fromUsername.firstOrNull()?.uppercaseChar()?.toString() ?: "?"

        val msgText = when (n.type) {
            "like"     -> "${n.fromUsername} ha donat like al teu entrenament"
            "comment"  -> "${n.fromUsername} ha comentat: \"${n.text}\""
            "new_post" -> "${n.fromUsername} ha publicat un nou entrenament"
            "follow"   -> "${n.fromUsername} et segueix ara"
            else       -> n.text
        }
        v.findViewById<TextView>(R.id.tvNotifText).text = msgText

        val elapsed = System.currentTimeMillis() - n.timestamp
        val timeStr = when {
            elapsed < 3_600_000  -> "fa ${elapsed / 60_000}min"
            elapsed < 86_400_000 -> "fa ${elapsed / 3_600_000}h"
            else                 -> "fa ${elapsed / 86_400_000}d"
        }
        v.findViewById<TextView>(R.id.tvNotifTime).text = timeStr

        v.setOnClickListener { onClick(n) }
    }
}
