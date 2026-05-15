package com.fittrack.app.ui.home

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.fittrack.app.R
import com.fittrack.app.databinding.ActivityTopExercisesBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class TopExercisesActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTopExercisesBinding
    private val db   = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    // Període de dies per filtrar les dades, per defecte 30 dies
    private var periodDays = 30

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTopExercisesBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.btnBack.setOnClickListener { finish() }
        // Quan es prem el botó de període mostrem el diàleg per seleccionar-ne un
        binding.btnPeriod.setOnClickListener { showPeriodPicker() }
        binding.rvExercises.layoutManager = LinearLayoutManager(this)
        loadData()
    }

    // Mostra un diàleg amb les opcions de període disponibles
    private fun showPeriodPicker() {
        val options = arrayOf("Últims 7 dies", "Últims 30 dies", "Últims 90 dies", "Tot l'any")
        val days    = intArrayOf(7, 30, 90, 365)
        AlertDialog.Builder(this, R.style.FitTrackDialog)
            .setTitle("Selecciona el període")
            .setItems(options) { _, which ->
                // Guardem el període seleccionat, actualitzem l'etiqueta i recarreguem les dades
                periodDays = days[which]; binding.tvPeriodLabel.text = options[which]; loadData()
            }.show()
    }

    private fun loadData() {
        val uid = auth.currentUser?.uid ?: return
        // Calculem el timestamp a partir del qual filtrem els entrenaments
        val since = System.currentTimeMillis() - periodDays * 86_400_000L

        db.collection("workouts").whereEqualTo("userId", uid).get()
            .addOnSuccessListener { docs ->
                // Mapa per comptar quantes vegades s'ha fet cada exercici
                val freq = mutableMapOf<String, Int>()
                docs.documents.forEach { doc ->
                    val ts = doc.getLong("timestamp") ?: 0L
                    // Saltem els entrenaments que estan fora del període seleccionat
                    if (ts < since) return@forEach
                    val exs = doc.get("exercises") as? List<*> ?: emptyList<Any>()
                    exs.filterIsInstance<Map<*, *>>().forEach { ex ->
                        val name = ex["name"] as? String ?: return@forEach
                        // Incrementem el comptador de l'exercici o el posem a 1 si és nou
                        freq[name] = (freq[name] ?: 0) + 1
                    }
                }
                // Ordenem els exercicis de més a menys freqüent i assignem l'adapter
                val sorted = freq.entries.sortedByDescending { it.value }
                binding.rvExercises.adapter = TopExercisesAdapter(sorted)
            }
    }
}

class TopExercisesAdapter(
    private val items: List<Map.Entry<String, Int>>
) : RecyclerView.Adapter<TopExercisesAdapter.VH>() {

    inner class VH(val view: View) : RecyclerView.ViewHolder(view)

    // Creem la fila de cada exercici programàticament sense layout XML
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val dp = parent.context.resources.displayMetrics.density
        val row = android.widget.LinearLayout(parent.context).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL
            gravity     = Gravity.CENTER_VERTICAL
            setPadding((16 * dp).toInt(), (12 * dp).toInt(), (16 * dp).toInt(), (12 * dp).toInt())
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setBackgroundResource(android.R.color.transparent)
            foreground = android.content.res.Resources.getSystem().let { null }
        }
        // Avatar amb la primera lletra del nom de l'exercici
        val tvAvatar = TextView(parent.context).apply {
            id = R.id.tvAvatar
            val size = (44 * dp).toInt()
            layoutParams = android.widget.LinearLayout.LayoutParams(size, size).apply { marginEnd = (14 * dp).toInt() }
            gravity = Gravity.CENTER; textSize = 18f
            setTextColor(Color.WHITE); setTypeface(null, Typeface.BOLD)
            setBackgroundResource(R.drawable.bg_avatar)
        }
        // Contenidor vertical per al nom i la freqüència de l'exercici
        val info = android.widget.LinearLayout(parent.context).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            layoutParams = android.widget.LinearLayout.LayoutParams(0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val tvName = TextView(parent.context).apply {
            id = R.id.tvExName; textSize = 15f
            setTextColor(parent.context.getColor(R.color.ft_text))
            setTypeface(null, Typeface.BOLD)
        }
        val tvFreq = TextView(parent.context).apply {
            id = R.id.tvExMuscle; textSize = 13f
            setTextColor(parent.context.getColor(R.color.ft_muted))
        }
        val tvChevron = TextView(parent.context).apply {
            text = "›"; textSize = 20f
            setTextColor(parent.context.getColor(R.color.ft_muted))
        }
        info.addView(tvName); info.addView(tvFreq)
        row.addView(tvAvatar); row.addView(info); row.addView(tvChevron)
        return VH(row)
    }

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val (name, count) = items[position]
        (holder.view as android.widget.LinearLayout).apply {
            // Posem la primera lletra del nom com a avatar
            (getChildAt(0) as TextView).text = name.firstOrNull()?.uppercaseChar()?.toString() ?: "E"
            val info = getChildAt(1) as android.widget.LinearLayout
            (info.getChildAt(0) as TextView).text = name
            // Mostrem "vegada" en singular o "vegades" en plural segons el comptador
            (info.getChildAt(1) as TextView).text = "$count ${if (count == 1) "vegada" else "vegades"}"
        }
        // Alternem el color de fons de les files per facilitar la lectura
        val dp = holder.view.context.resources.displayMetrics.density
        holder.view.setBackgroundColor(
            if (position % 2 == 0) holder.view.context.getColor(R.color.ft_bg)
            else holder.view.context.getColor(R.color.ft_card)
        )
    }
}