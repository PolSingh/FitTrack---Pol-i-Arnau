package com.fittrack.app.ui.home

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.fittrack.app.R
import com.fittrack.app.data.models.Exercise
import com.fittrack.app.databinding.ActivityExerciseDetailBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.*

class ExerciseDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityExerciseDetailBinding
    private val db   = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private lateinit var exercise: Exercise

    // Mode del gràfic: pes màxim, 1RM estimat o volum total per sessió
    private var chartMode = "maxWeight"  // maxWeight | oneRM | volume

    // Classe de dades local per guardar la info de cada sessió on s'ha fet aquest exercici
    private data class SessionData(
        val workoutName: String,
        val timestamp: Long,
        val workoutId: String,
        val sets: List<Pair<Float, Int>>   // (kg, reps)
    )
    private val sessions = mutableListOf<SessionData>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityExerciseDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        @Suppress("DEPRECATION")
        exercise = intent.getSerializableExtra("exercise") as? Exercise ?: run { finish(); return }

        binding.btnBack.setOnClickListener { finish() }
        binding.btnShare.setOnClickListener {
            val i = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "text/plain"; putExtra(android.content.Intent.EXTRA_TEXT, "FitTrack: ${exercise.name}")
            }
            startActivity(android.content.Intent.createChooser(i, "Compartir"))
        }

        // Omplim les dades bàsiques de l'exercici a la pantalla
        binding.tvExerciseName.text       = exercise.name
        binding.tvExerciseNameDetail.text = exercise.name
        binding.tvExerciseMuscle.text     = "Primari: ${exercise.muscle}"

        // Carreguem la imatge de l'exercici amb Glide si en té
        if (exercise.imageUrl.isNotEmpty()) {
            com.bumptech.glide.Glide.with(this)
                .load(exercise.imageUrl)
                .into(binding.ivExerciseVideo)
        }

        // Botó de vídeo: si l'exercici té URL de vídeo l'obrim en un reproductor extern
        binding.ivPlayVideo.setOnClickListener {
            if (exercise.videoUrl.isNotEmpty()) {
                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(exercise.videoUrl))
                intent.setDataAndType(android.net.Uri.parse(exercise.videoUrl), "video/mp4")
                try {
                    startActivity(intent)
                } catch (e: Exception) {
                    android.widget.Toast.makeText(this, "No es pot reproduir el vídeo", android.widget.Toast.LENGTH_SHORT).show()
                }
            } else {
                android.widget.Toast.makeText(this, "Aquest exercici no té vídeo associat", android.widget.Toast.LENGTH_SHORT).show()
            }
        }

        // Afegim cada pas de les instruccions com un TextView al contenidor
        exercise.instructions.forEachIndexed { i, step ->
            val dp = resources.displayMetrics.density
            val tv = TextView(this).apply {
                text = "${i + 1}. $step"
                textSize = 14f
                setTextColor(getColor(R.color.ft_text))
                setPadding(0, 0, 0, (10 * dp).toInt())
            }
            binding.containerInstructions.addView(tv)
        }

        // Funció local per canviar entre les pestanyes Resum / Historial / Indicacions
        fun selectTab(tab: String) {
            val activeColor   = getColor(R.color.ft_accent)
            val inactiveColor = getColor(R.color.ft_muted)

            binding.tabResum.setTextColor(       if (tab == "resum")       activeColor else inactiveColor)
            binding.tabHistorial.setTextColor(   if (tab == "historial")   activeColor else inactiveColor)
            binding.tabIndicacions.setTextColor( if (tab == "indicacions") activeColor else inactiveColor)
            binding.tabResum.setTypeface(null, if (tab == "resum") Typeface.BOLD else Typeface.NORMAL)
            binding.tabHistorial.setTypeface(null, if (tab == "historial") Typeface.BOLD else Typeface.NORMAL)
            binding.tabIndicacions.setTypeface(null, if (tab == "indicacions") Typeface.BOLD else Typeface.NORMAL)

            binding.tabContentResum.visibility       = if (tab == "resum")       View.VISIBLE else View.GONE
            binding.rvHistorial.visibility           = if (tab == "historial")   View.VISIBLE else View.GONE
            binding.tabContentIndicacions.visibility = if (tab == "indicacions") View.VISIBLE else View.GONE
        }

        binding.tabResum.setOnClickListener       { selectTab("resum") }
        binding.tabHistorial.setOnClickListener   { selectTab("historial") }
        binding.tabIndicacions.setOnClickListener { selectTab("indicacions") }

        // Funció local per canviar el mode del gràfic i actualitzar els colors dels botons
        fun selectChartTab(mode: String) {
            chartMode = mode
            val acc  = getColor(R.color.ft_accent)
            val card = getColor(R.color.ft_card)
            val wht  = Color.WHITE
            val mut  = getColor(R.color.ft_muted)
            binding.chartTabMaxWeight.backgroundTintList = ColorStateList.valueOf(if (mode == "maxWeight") acc  else card)
            binding.chartTabOneRM.backgroundTintList     = ColorStateList.valueOf(if (mode == "oneRM")     acc  else card)
            binding.chartTabVolume.backgroundTintList    = ColorStateList.valueOf(if (mode == "volume")    acc  else card)
            binding.chartTabMaxWeight.setTextColor(if (mode == "maxWeight") wht else mut)
            binding.chartTabOneRM.setTextColor(    if (mode == "oneRM")     wht else mut)
            binding.chartTabVolume.setTextColor(   if (mode == "volume")    wht else mut)
            refreshChart()
        }
        binding.chartTabMaxWeight.setOnClickListener { selectChartTab("maxWeight") }
        binding.chartTabOneRM.setOnClickListener     { selectChartTab("oneRM") }
        binding.chartTabVolume.setOnClickListener    { selectChartTab("volume") }

        binding.rvHistorial.layoutManager = LinearLayoutManager(this)

        loadData()
    }

    private fun loadData() {
        val uid = auth.currentUser?.uid ?: return
        // Carreguem tots els entrenaments de l'usuari ordenats per data
        // i filtrem les sessions on s'ha fet aquest exercici concret
        db.collection("workouts").whereEqualTo("userId", uid)
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.ASCENDING)
            .get()
            .addOnSuccessListener { docs ->
                sessions.clear()
                docs.documents.forEach { doc ->
                    val exs = doc.get("exercises") as? List<*> ?: return@forEach
                    exs.filterIsInstance<Map<*, *>>().forEach { ex ->
                        val name = ex["name"] as? String ?: return@forEach
                        if (!name.equals(exercise.name, ignoreCase = true)) return@forEach
                        val rawSets = ex["sets"] as? List<*> ?: emptyList<Any>()
                        val sets = rawSets.filterIsInstance<Map<*, *>>().map { s ->
                            val kg   = (s["weightKg"] as? Number)?.toFloat() ?: 0f
                            val reps = (s["reps"] as? Number)?.toInt() ?: 0
                            Pair(kg, reps)
                        }
                        if (sets.isEmpty()) return@forEach
                        sessions.add(SessionData(
                            workoutName = doc.getString("name") ?: "Entrenament",
                            timestamp   = doc.getLong("timestamp") ?: 0L,
                            workoutId   = doc.id,
                            sets        = sets
                        ))
                    }
                }

                computeRecords()
                refreshChart()
                refreshHistorial()
            }
    }

    // Calcula els millors registres de l'usuari per a aquest exercici
    // 1RM estimat: fórmula de Epley → kg × (1 + reps/30)
    private fun computeRecords() {
        var maxWeight   = 0f
        var best1RM     = 0f
        var bestSetVol  = 0f; var bestSetKg = 0f; var bestSetReps = 0
        var totalVolBest = 0f

        sessions.forEach { s ->
            val sessionVol = s.sets.sumOf { (it.first * it.second).toDouble() }.toFloat()
            totalVolBest = maxOf(totalVolBest, sessionVol)
            s.sets.forEach { (kg, reps) ->
                maxWeight = maxOf(maxWeight, kg)
                val orm   = if (reps > 0) kg * (1 + reps / 30f) else kg
                best1RM   = maxOf(best1RM, orm)
                val setVol = kg * reps
                if (setVol > bestSetVol) { bestSetVol = setVol; bestSetKg = kg; bestSetReps = reps }
            }
        }

        if (maxWeight > 0)    binding.tvRecordMaxWeight.text    = "${"%.1f".format(maxWeight)} kg"
        if (best1RM > 0)      binding.tvRecord1RM.text          = "${"%.1f".format(best1RM)} kg"
        if (bestSetVol > 0)   binding.tvRecordBestSet.text      = "${"%.1f".format(bestSetKg)} kg × $bestSetReps"
        if (totalVolBest > 0) binding.tvRecordTotalVolume.text  = "${"%.0f".format(totalVolBest)} kg"

        val lastVol = sessions.lastOrNull()?.sets?.sumOf { (it.first * it.second).toDouble() }?.toFloat() ?: 0f
        if (lastVol > 0) binding.tvCurrentVolume.text = "${"%.0f".format(lastVol)} kg (Última sessió)"
    }

    // Envia al gràfic el valor corresponent al mode seleccionat per a cada sessió
    private fun refreshChart() {
        val data = sessions.map { s ->
            when (chartMode) {
                "maxWeight" -> s.sets.maxOfOrNull { it.first } ?: 0f
                "oneRM"     -> s.sets.maxOfOrNull { kg_r -> kg_r.first * (1 + kg_r.second / 30f) } ?: 0f
                "volume"    -> s.sets.sumOf { (it.first * it.second).toDouble() }.toFloat()
                else        -> 0f
            }
        }
        binding.lineChart.dataPoints = data
    }

    private fun refreshHistorial() {
        // Mostrem les sessions de més recent a més antiga (reversed)
        binding.rvHistorial.adapter = HistorialAdapter(sessions.reversed())
    }

    // Adapter per mostrar l'historial de sessions de l'exercici
    // Construïm cada fila completament per codi, sense XML
    private inner class HistorialAdapter(
        private val data: List<SessionData>
    ) : RecyclerView.Adapter<HistorialAdapter.VH>() {

        private val sdf = SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault())

        inner class VH(val root: LinearLayout) : RecyclerView.ViewHolder(root)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val dp = parent.context.resources.displayMetrics.density
            val root = LinearLayout(parent.context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                setPadding((16 * dp).toInt(), (16 * dp).toInt(), (16 * dp).toInt(), (16 * dp).toInt())
            }
            return VH(root)
        }

        override fun getItemCount() = data.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val dp = holder.root.context.resources.displayMetrics.density
            val s  = data[position]
            holder.root.removeAllViews()

            // Fila superior: nom de l'entrenament i fletxa
            val headerRow = LinearLayout(holder.root.context).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            }
            val tvName = TextView(holder.root.context).apply {
                text = s.workoutName; textSize = 15f; setTypeface(null, Typeface.BOLD)
                setTextColor(holder.root.context.getColor(R.color.ft_text))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val tvChev = TextView(holder.root.context).apply {
                text = "›"; textSize = 22f; setTextColor(holder.root.context.getColor(R.color.ft_muted))
            }
            val tvDate = TextView(holder.root.context).apply {
                text = sdf.format(Date(s.timestamp)); textSize = 12f
                setTextColor(holder.root.context.getColor(R.color.ft_muted))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            }

            // Avatar de l'exercici amb la inicial del nom
            val exRow = LinearLayout(holder.root.context).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = (8 * dp).toInt(); bottomMargin = (8 * dp).toInt()
                }
            }
            val tvAvatar = TextView(holder.root.context).apply {
                text = exercise.name.firstOrNull()?.uppercaseChar()?.toString() ?: "E"
                val size = (40 * dp).toInt()
                layoutParams = LinearLayout.LayoutParams(size, size).apply { marginEnd = (10 * dp).toInt() }
                gravity = Gravity.CENTER; textSize = 16f
                setTextColor(Color.WHITE); setTypeface(null, Typeface.BOLD)
                setBackgroundResource(R.drawable.bg_avatar)
            }
            val tvExName = TextView(holder.root.context).apply {
                text = exercise.name; textSize = 15f; setTypeface(null, Typeface.BOLD)
                setTextColor(holder.root.context.getColor(R.color.ft_text))
            }
            exRow.addView(tvAvatar); exRow.addView(tvExName)

            // Capçalera de la taula de sèries
            val headerSets = LinearLayout(holder.root.context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = (4 * dp).toInt()
                }
            }
            val tvHSerie  = TextView(holder.root.context).apply {
                text = "SÈRIE"; textSize = 11f; setTextColor(holder.root.context.getColor(R.color.ft_muted))
                layoutParams = LinearLayout.LayoutParams((56 * dp).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT)
            }
            val tvHPeso   = TextView(holder.root.context).apply {
                text = "PES I REPS"; textSize = 11f; setTextColor(holder.root.context.getColor(R.color.ft_muted))
            }
            headerSets.addView(tvHSerie); headerSets.addView(tvHPeso)

            headerRow.addView(tvName); headerRow.addView(tvChev)
            holder.root.addView(headerRow)
            holder.root.addView(tvDate)
            holder.root.addView(exRow)
            holder.root.addView(headerSets)

            // Una fila per cada sèrie de la sessió
            s.sets.forEachIndexed { i, (kg, reps) ->
                val setRow = LinearLayout(holder.root.context).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (36 * dp).toInt())
                }
                val tvNum = TextView(holder.root.context).apply {
                    text = "${i + 1}"; textSize = 15f; setTypeface(null, Typeface.BOLD)
                    setTextColor(holder.root.context.getColor(R.color.ft_text))
                    layoutParams = LinearLayout.LayoutParams((56 * dp).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT)
                }
                val tvVal = TextView(holder.root.context).apply {
                    text = "${kg.toInt()} kg × $reps"
                    textSize = 15f; setTextColor(holder.root.context.getColor(R.color.ft_text))
                }
                setRow.addView(tvNum); setRow.addView(tvVal)
                holder.root.addView(setRow)
            }

            // Línia separadora entre sessions
            val divider = View(holder.root.context).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1).apply {
                    topMargin = (8 * dp).toInt()
                }
                setBackgroundColor(holder.root.context.getColor(R.color.ft_card))
            }
            holder.root.addView(divider)
        }
    }
}