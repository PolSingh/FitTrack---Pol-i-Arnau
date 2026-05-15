package com.fittrack.app.ui.home

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.fittrack.app.R
import com.fittrack.app.databinding.ActivityStatsBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.*

class StatsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityStatsBinding
    private val db   = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private val calendar = Calendar.getInstance()
    private var selectedDayIndex = 6   // avui per defecte (últim del rang)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityStatsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.btnBack.setOnClickListener { finish() }

        buildWeekSelector()
        loadMusclesForDay(selectedDayIndex)

        // ─── Navigació sub-pantalles ────────────────────────
        binding.rowMuscleSets.setOnClickListener {
            android.widget.Toast.makeText(this, "PRO — Aviat disponible!", android.widget.Toast.LENGTH_SHORT).show()
        }
        binding.rowMuscleChart.setOnClickListener {
            startActivity(Intent(this, MuscleDistributionActivity::class.java))
        }
        binding.rowBodyMap.setOnClickListener {
            // L'usuari ja veu el body map aquí dalt; redirigim a la versió completa
            startActivity(Intent(this, MuscleDistributionActivity::class.java))
        }
        binding.rowTopExercises.setOnClickListener {
            startActivity(Intent(this, TopExercisesActivity::class.java))
        }
        binding.rowClassification.setOnClickListener {
            startActivity(Intent(this, ClassificationExercisesActivity::class.java))
        }
        binding.rowMonthlyReport.setOnClickListener {
            android.widget.Toast.makeText(this, "Informe mensual — Aviat!", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    /** Construeix els 7 botons de dia de la setmana */
    private fun buildWeekSelector() {
        val dp = resources.displayMetrics.density
        val dayNames = listOf("Dl","Dm","Dc","Dj","Dv","Ds","Dg")
        val cal = Calendar.getInstance()

        // Generem els 7 últims dies (del més antic al més recent)
        val days = (6 downTo 0).map { offset ->
            val c = Calendar.getInstance()
            c.add(Calendar.DAY_OF_YEAR, -offset)
            c
        }

        binding.containerDays.removeAllViews()
        days.forEachIndexed { index, day ->
            val isToday = (index == 6)
            val isSelected = (index == selectedDayIndex)

            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity     = Gravity.CENTER
                val size    = (44 * dp).toInt()
                layoutParams = LinearLayout.LayoutParams(0, size, 1f).apply {
                    marginStart = (2 * dp).toInt(); marginEnd = (2 * dp).toInt()
                }
            }

            val tvDay = TextView(this).apply {
                text      = dayNames[day.get(Calendar.DAY_OF_WEEK) - 1].let {
                    listOf("Dg","Dl","Dm","Dc","Dj","Dv","Ds")[day.get(Calendar.DAY_OF_WEEK) - 1]
                }
                textSize  = 11f
                gravity   = Gravity.CENTER
                setTextColor(if (isSelected) Color.WHITE else resources.getColor(R.color.ft_muted, null))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT)
            }

            val tvNum = TextView(this).apply {
                text     = day.get(Calendar.DAY_OF_MONTH).toString()
                textSize = 14f
                gravity  = Gravity.CENTER
                setTypeface(null, Typeface.BOLD)
                val size2 = (32 * dp).toInt()
                layoutParams = LinearLayout.LayoutParams(size2, size2)
                setTextColor(if (isSelected) Color.WHITE else resources.getColor(R.color.ft_text, null))
                if (isSelected) {
                    setBackgroundResource(R.drawable.bg_tab_active)
                    background?.setTint(resources.getColor(R.color.ft_accent, null))
                } else {
                    setBackgroundColor(Color.TRANSPARENT)
                }
            }

            cell.addView(tvDay)
            cell.addView(tvNum)
            cell.setOnClickListener {
                selectedDayIndex = index
                buildWeekSelector()
                loadMusclesForDay(index)
            }
            binding.containerDays.addView(cell)
        }
    }

    /** Carrega els músculs treballats el dia seleccionat i els mostra al body map */
    private fun loadMusclesForDay(dayIndex: Int) {
        val uid = auth.currentUser?.uid ?: return
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -(6 - dayIndex))
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0)
        val startMs = cal.timeInMillis
        val endMs   = startMs + 24 * 60 * 60 * 1000L

        db.collection("workouts")
            .whereEqualTo("userId", uid)
            .get()
            .addOnSuccessListener { docs ->
                val muscles = mutableSetOf<String>()
                docs.documents.forEach { doc ->
                    val ts = doc.getLong("timestamp") ?: 0L
                    if (ts in startMs until endMs) {
                        val exList = doc.get("exercises") as? List<*> ?: return@forEach
                        exList.filterIsInstance<Map<*, *>>().forEach { ex ->
                            (ex["muscle"] as? String)?.let { muscles.add(it) }
                        }
                    }
                }
                binding.bodyFront.activeMuscles = muscles
                binding.bodyBack.activeMuscles  = muscles
            }
    }
}
