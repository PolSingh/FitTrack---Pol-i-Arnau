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

    // Variable per al view binding que ens permet accedir als elements del layout
    private lateinit var binding: ActivityProgramResultBinding

    // Suprimim el warning de mètode deprecated perquè el necessitem per compatibilitat
    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Inflem el layout amb el view binding i el posem com a vista principal
        binding = ActivityProgramResultBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Obtenim el programa generat que ve de l'activitat anterior per Intent
        // Si no n'hi ha, tanquem l'activitat directament per evitar errors
        val program = intent.getSerializableExtra("program") as? GeneratedProgram
            ?: return finish()

        // Títol del programa: convertim el codi de l'objectiu a un text amb emoji
        val goalLabel = when (program.goal) {
            "muscle"   -> "💪 Guany Muscular"
            "strength" -> "🏋️ Força Màxima"
            else       -> "🔥 Pèrdua de Greix"
        }
        // Mostrem el títol i el subtítol amb les dades del programa
        binding.tvProgramTitle.text = goalLabel
        binding.tvProgramSubtitle.text = "${program.schedule.size} dies/setmana · ${program.duration} · ${program.restDays} dies descans"
        // Mostrem la nota científica personalitzada del programa
        binding.tvScience.text = program.scienceNote

        // Generar cards per cada dia: iterem la llista de dies i creem una card per cadascun
        program.schedule.forEach { day ->
            addDayCard(day)
        }

        binding.btnSave.setOnClickListener {
            // Guardar cada dia del programa com una rutina a Firestore
            val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
            // Només guardem si l'usuari està autenticat
            if (uid != null) {
                val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                // Per cada dia del programa creem un document a la col·lecció "routines"
                program.schedule.forEach { day ->
                    val routine = hashMapOf(
                        "userId"       to uid,
                        "name"         to day.focusLabel,
                        "dayName"      to day.dayName,
                        // Guardem la llista d'exercicis del dia
                        "exerciseNames" to day.exercises,
                        // Guardem la data de creació com a timestamp en mil·lisegons
                        "createdAt"    to System.currentTimeMillis()
                    )
                    db.collection("routines").add(routine)
                }
            }
            // Naveguem a PaywallActivity passant el programa per Intent
            val intent = Intent(this, PaywallActivity::class.java)
            intent.putExtra("program", program)
            startActivity(intent)
            // Tanquem aquesta activitat per no poder tornar-hi amb el botó de retrocés
            finish()
        }
    }

    // Funció que crea i afegeix una CardView per a cada dia d'entrenament al contenidor
    private fun addDayCard(day: TrainingDay) {
        // Creem la card amb el radi, elevació i color de fons corresponents
        val card = CardView(this).apply {
            radius = 16f
            cardElevation = 4f
            setCardBackgroundColor(getColor(R.color.ft_card))
            // Definim els paràmetres de layout amb marge inferior entre cards
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 0, 0, 16.dpToPx())
            layoutParams = params
        }

        // Creem el LinearLayout interior que contindrà tots els elements de la card
        val inner = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20.dpToPx(), 16.dpToPx(), 20.dpToPx(), 16.dpToPx())
        }

        // Dia i focus: creem els TextView amb el dia de la setmana i el grup muscular
        val tvDay = TextView(this).apply {
            text = "📅 ${day.dayName}"
            textSize = 13f
            // Color apagat per diferenciar el dia del focus principal
            setTextColor(getColor(R.color.ft_muted))
        }
        val tvFocus = TextView(this).apply {
            text = day.focusLabel
            textSize = 18f
            setTextColor(getColor(R.color.ft_text))
            // Posem el focus en negreta per destacar-lo visualment
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 4.dpToPx(), 0, 12.dpToPx())
        }

        // Afegim el dia i el focus al layout interior
        inner.addView(tvDay)
        inner.addView(tvFocus)

        // Divisor: línia horitzontal per separar el títol de la llista d'exercicis
        val divider = android.view.View(this).apply {
            val p = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1)
            p.setMargins(0, 0, 0, 12.dpToPx())
            layoutParams = p
            setBackgroundColor(getColor(R.color.ft_card2))
        }
        inner.addView(divider)

        // Exercicis: iterem la llista d'exercicis del dia i creem un TextView per cadascun
        day.exercises.forEach { exercise ->
            val tvEx = TextView(this).apply {
                // Afegim un punt davant de cada exercici per fer-ho semblar una llista
                text = "• $exercise"
                textSize = 14f
                setTextColor(getColor(R.color.ft_text))
                setPadding(0, 4.dpToPx(), 0, 4.dpToPx())
            }
            inner.addView(tvEx)
        }

        // Afegim el layout interior a la card i la card al contenidor principal
        card.addView(inner)
        binding.containerDays.addView(card)
    }

    // Funció d'extensió que converteix dp a pixels segons la densitat de la pantalla
    private fun Int.dpToPx(): Int = (this * resources.displayMetrics.density).toInt()
}