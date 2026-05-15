package com.fittrack.app.ui.onboarding

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import com.fittrack.app.R
import com.fittrack.app.databinding.ActivityProgramResultBinding
import com.fittrack.app.viewmodel.GeneratedProgram
import com.fittrack.app.viewmodel.TrainingDay

class ProgramResultActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProgramResultBinding

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProgramResultBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val program = intent.getSerializableExtra("program") as? GeneratedProgram
            ?: return finish()

        // Títol del programa
        val goalLabel = when (program.goal) {
            "muscle"   -> "💪 Guany Muscular"
            "strength" -> "🏋️ Força Màxima"
            else       -> "🔥 Pèrdua de Greix"
        }
        binding.tvProgramTitle.text = goalLabel
        binding.tvProgramSubtitle.text = "${program.schedule.size} dies/setmana · ${program.duration} · ${program.restDays} dies descans"
        binding.tvScience.text = program.scienceNote

        // Generar cards per cada dia
        program.schedule.forEach { day ->
            addDayCard(day)
        }

        binding.btnSave.setOnClickListener {
            // Guardar cada dia del programa com una rutina a Firestore
            val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
            if (uid != null) {
                val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                program.schedule.forEach { day ->
                    val routine = hashMapOf(
                        "userId"       to uid,
                        "name"         to day.focusLabel,
                        "dayName"      to day.dayName,
                        "exerciseNames" to day.exercises,
                        "createdAt"    to System.currentTimeMillis()
                    )
                    db.collection("routines").add(routine)
                }
            }
            val intent = Intent(this, PaywallActivity::class.java)
            intent.putExtra("program", program)
            startActivity(intent)
            finish()
        }
    }

    private fun addDayCard(day: TrainingDay) {
        val card = CardView(this).apply {
            radius = 16f
            cardElevation = 4f
            setCardBackgroundColor(getColor(R.color.ft_card))
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 0, 0, 16.dpToPx())
            layoutParams = params
        }

        val inner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20.dpToPx(), 16.dpToPx(), 20.dpToPx(), 16.dpToPx())
        }

        // Dia i focus
        val tvDay = TextView(this).apply {
            text = "📅 ${day.dayName}"
            textSize = 13f
            setTextColor(getColor(R.color.ft_muted))
        }
        val tvFocus = TextView(this).apply {
            text = day.focusLabel
            textSize = 18f
            setTextColor(getColor(R.color.ft_text))
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 4.dpToPx(), 0, 12.dpToPx())
        }

        inner.addView(tvDay)
        inner.addView(tvFocus)

        // Divisor
        val divider = android.view.View(this).apply {
            val p = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1)
            p.setMargins(0, 0, 0, 12.dpToPx())
            layoutParams = p
            setBackgroundColor(getColor(R.color.ft_card2))
        }
        inner.addView(divider)

        // Exercicis
        day.exercises.forEach { exercise ->
            val tvEx = TextView(this).apply {
                text = "• $exercise"
                textSize = 14f
                setTextColor(getColor(R.color.ft_text))
                setPadding(0, 4.dpToPx(), 0, 4.dpToPx())
            }
            inner.addView(tvEx)
        }

        card.addView(inner)
        binding.containerDays.addView(card)
    }

    private fun Int.dpToPx(): Int = (this * resources.displayMetrics.density).toInt()
}
