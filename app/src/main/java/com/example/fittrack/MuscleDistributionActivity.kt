package com.fittrack.app.ui.home

import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.fittrack.app.databinding.ActivityMuscleDistributionBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.*

class MuscleDistributionActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMuscleDistributionBinding
    private val db   = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private var periodDays = 30

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMuscleDistributionBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.btnBack.setOnClickListener { finish() }
        binding.btnPeriod.setOnClickListener { showPeriodPicker() }
        loadData()
    }

    private fun showPeriodPicker() {
        val options = arrayOf("Últims 7 dies", "Últims 30 dies", "Últims 90 dies", "Tot l'any")
        val days    = intArrayOf(7, 30, 90, 365)
        AlertDialog.Builder(this, com.fittrack.app.R.style.FitTrackDialog)
            .setTitle("Selecciona el període")
            .setItems(options) { _, which ->
                periodDays = days[which]
                binding.tvPeriodLabel.text = options[which]
                loadData()
            }.show()
    }

    private fun loadData() {
        val uid = auth.currentUser?.uid ?: return
        val now = System.currentTimeMillis()
        val startCurr = now - periodDays * 86_400_000L
        val startPrev = startCurr - periodDays * 86_400_000L

        db.collection("workouts").whereEqualTo("userId", uid).get()
            .addOnSuccessListener { docs ->
                val currDocs = docs.documents.filter { (it.getLong("timestamp") ?: 0L) >= startCurr }
                val prevDocs = docs.documents.filter { ts ->
                    val t = ts.getLong("timestamp") ?: 0L; t in startPrev until startCurr
                }

                // ─ Stats actuals ─
                val currWorkouts = currDocs.size
                val currDurSecs  = currDocs.sumOf { it.getLong("durationSeconds") ?: 0L }
                val currVol      = currDocs.sumOf { it.getDouble("volumeKg") ?: 0.0 }
                val currSets     = currDocs.sumOf { (it.getLong("totalSets") ?: 0L).toInt() }

                // ─ Stats anteriors (per calcular diff) ─
                val prevWorkouts = prevDocs.size
                val prevDurSecs  = prevDocs.sumOf { it.getLong("durationSeconds") ?: 0L }
                val prevVol      = prevDocs.sumOf { it.getDouble("volumeKg") ?: 0.0 }
                val prevSets     = prevDocs.sumOf { (it.getLong("totalSets") ?: 0L).toInt() }

                // ─ Actualitzar cards ─
                binding.tvStatWorkouts.text     = currWorkouts.toString()
                binding.tvStatWorkoutsDiff.text = "↑ ${currWorkouts - prevWorkouts}"
                binding.tvStatDuration.text     = "${currDurSecs / 60}min"
                binding.tvStatDurationDiff.text = "↑ ${(currDurSecs - prevDurSecs) / 60}min"
                binding.tvStatVolume.text       = "${"%.0f".format(currVol)} kg"
                binding.tvStatVolumeDiff.text   = "↑ ${"%.0f".format(currVol - prevVol)} kg"
                binding.tvStatSets.text         = currSets.toString()
                binding.tvStatSetsDiff.text     = "↑ ${currSets - prevSets}"

                // ─ Radar chart: comptar sèries per múscul ─
                val muscleOrder = listOf("Esquena", "Pit", "Core", "Espatlles", "Bíceps", "Piernes")
                fun muscleVals(docList: List<com.google.firebase.firestore.DocumentSnapshot>): FloatArray {
                    val counts = mutableMapOf<String, Int>()
                    docList.forEach { doc ->
                        val exs = doc.get("exercises") as? List<*> ?: emptyList<Any>()
                        exs.filterIsInstance<Map<*, *>>().forEach { ex ->
                            val m = (ex["muscle"] as? String) ?: return@forEach
                            val cat = muscleCategory(m)
                            counts[cat] = (counts[cat] ?: 0) + ((ex["sets"] as? List<*>)?.size ?: 1)
                        }
                    }
                    val maxVal = counts.values.maxOrNull()?.toFloat() ?: 1f
                    return FloatArray(6) { i -> (counts[muscleOrder[i]] ?: 0) / maxVal.coerceAtLeast(1f) }
                }

                binding.radarChart.values     = muscleVals(currDocs)
                binding.radarChart.prevValues = muscleVals(prevDocs)
            }
    }

    private fun muscleCategory(muscle: String): String {
        val m = muscle.lowercase()
        return when {
            m.contains("esquena") || m.contains("espalda") || m.contains("dors") || m.contains("lat")  -> "Esquena"
            m.contains("pit") || m.contains("pecho") || m.contains("press")                             -> "Pit"
            m.contains("core") || m.contains("abdom")                                                   -> "Core"
            m.contains("espatll") || m.contains("hombro") || m.contains("shoulder")                    -> "Espatlles"
            m.contains("bícep") || m.contains("bicep") || m.contains("trícep") || m.contains("tricep")
                    || m.contains("curl") || m.contains("braç")                                         -> "Bíceps"
            m.contains("quad") || m.contains("pierna") || m.contains("cama") || m.contains("glut")
                    || m.contains("isquio") || m.contains("panxell")                                    -> "Piernes"
            else                                                                                         -> "Core"
        }
    }
}
