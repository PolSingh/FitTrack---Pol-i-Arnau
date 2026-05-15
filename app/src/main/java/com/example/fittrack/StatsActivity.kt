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

    // Variable per al view binding que ens permet accedir als elements del layout
    private lateinit var binding: ActivityStatsBinding
    // Instàncies de Firestore i FirebaseAuth per accedir a la base de dades i l'autenticació
    private val db   = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    // Creem un calendari per saber la data d'avui i poder treballar amb els dies de la setmana
    private val calendar = Calendar.getInstance()
    // Per defecte seleccionem l'últim dia del rang, que és el dia d'avui (índex 6)
    private var selectedDayIndex = 6   // avui per defecte (últim del rang)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Inflem el layout amb el view binding i el posem com a vista principal
        binding = ActivityStatsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        // Quan es prem el botó de tornar enrere tanquem l'activitat
        binding.btnBack.setOnClickListener { finish() }

        // Construïm el selector de dies de la setmana a la part superior
        buildWeekSelector()
        // Carreguem els músculs treballats pel dia seleccionat per defecte (avui)
        loadMusclesForDay(selectedDayIndex)

        // ─── Navigació sub-pantalles ────────────────────────
        // Quan es prem la fila de sèries per múscul mostrem un missatge de "pròximament"
        binding.rowMuscleSets.setOnClickListener {
            android.widget.Toast.makeText(this, "PRO — Aviat disponible!", android.widget.Toast.LENGTH_SHORT).show()
        }
        // Quan es prem la fila de gràfic de músculs anem a l'activitat de distribució muscular
        binding.rowMuscleChart.setOnClickListener {
            startActivity(Intent(this, MuscleDistributionActivity::class.java))
        }
        // Quan es prem la fila del mapa corporal també anem a la distribució muscular completa
        binding.rowBodyMap.setOnClickListener {
            // L'usuari ja veu el body map aquí dalt; redirigim a la versió completa
            startActivity(Intent(this, MuscleDistributionActivity::class.java))
        }
        // Quan es prem la fila dels millors exercicis anem a l'activitat corresponent
        binding.rowTopExercises.setOnClickListener {
            startActivity(Intent(this, TopExercisesActivity::class.java))
        }
        // Quan es prem la fila de classificació d'exercicis anem a aquella activitat
        binding.rowClassification.setOnClickListener {
            startActivity(Intent(this, ClassificationExercisesActivity::class.java))
        }
        // Quan es prem la fila de l'informe mensual mostrem un missatge de "pròximament"
        binding.rowMonthlyReport.setOnClickListener {
            android.widget.Toast.makeText(this, "Informe mensual — Aviat!", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    /** Construeix els 7 botons de dia de la setmana */
    private fun buildWeekSelector() {
        // Obtenim la densitat de pantalla per poder calcular mides en dp de forma correcta
        val dp = resources.displayMetrics.density
        // Llista amb les abreviatures dels dies de la setmana en català
        val dayNames = listOf("Dl","Dm","Dc","Dj","Dv","Ds","Dg")
        val cal = Calendar.getInstance()

        // Generem els 7 últims dies (del més antic al més recent)
        val days = (6 downTo 0).map { offset ->
            val c = Calendar.getInstance()
            // Restem "offset" dies per obtenir cada dia de la setmana fins avui
            c.add(Calendar.DAY_OF_YEAR, -offset)
            c
        }

        // Buidem el contenidor per reconstruir els botons de zero cada vegada
        binding.containerDays.removeAllViews()
        days.forEachIndexed { index, day ->
            // Comprovem si el dia actual és avui (l'últim de la llista, índex 6)
            val isToday = (index == 6)
            // Comprovem si és el dia que l'usuari ha seleccionat per destacar-lo visualment
            val isSelected = (index == selectedDayIndex)

            // Creem un LinearLayout vertical que farà de cel·la per a cada dia
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity     = Gravity.CENTER
                val size    = (44 * dp).toInt()
                // Repartim l'espai horitzontalment de manera igualitària entre tots els dies
                layoutParams = LinearLayout.LayoutParams(0, size, 1f).apply {
                    marginStart = (2 * dp).toInt(); marginEnd = (2 * dp).toInt()
                }
            }

            // TextView que mostra l'abreviatura del dia (Dl, Dm, Dc...)
            val tvDay = TextView(this).apply {
                text      = dayNames[day.get(Calendar.DAY_OF_WEEK) - 1].let {
                    // Mapegem el dia de la setmana de Java (diumenge=1) al nostre ordre català
                    listOf("Dg","Dl","Dm","Dc","Dj","Dv","Ds")[day.get(Calendar.DAY_OF_WEEK) - 1]
                }
                textSize  = 11f
                gravity   = Gravity.CENTER
                // Si el dia està seleccionat el text és blanc, si no és el color apagat del tema
                setTextColor(if (isSelected) Color.WHITE else resources.getColor(R.color.ft_muted, null))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT)
            }

            // TextView que mostra el número del dia del mes (1, 2, 3...)
            val tvNum = TextView(this).apply {
                text     = day.get(Calendar.DAY_OF_MONTH).toString()
                textSize = 14f
                gravity  = Gravity.CENTER
                // Posem el número en negreta perquè es vegi millor
                setTypeface(null, Typeface.BOLD)
                val size2 = (32 * dp).toInt()
                layoutParams = LinearLayout.LayoutParams(size2, size2)
                // Si el dia està seleccionat el text és blanc, si no és el color de text del tema
                setTextColor(if (isSelected) Color.WHITE else resources.getColor(R.color.ft_text, null))
                if (isSelected) {
                    // Si el dia és el seleccionat li posem el fons del tema destacat amb el color accent
                    setBackgroundResource(R.drawable.bg_tab_active)
                    background?.setTint(resources.getColor(R.color.ft_accent, null))
                } else {
                    // Si no és el seleccionat el fons és transparent per no tapar res
                    setBackgroundColor(Color.TRANSPARENT)
                }
            }

            // Afegim les dues vistes de text (dia i número) dins de la cel·la
            cell.addView(tvDay)
            cell.addView(tvNum)
            // Quan es prem una cel·la actualitzem el dia seleccionat i recarreguem les dades
            cell.setOnClickListener {
                selectedDayIndex = index
                // Reconstruïm el selector per actualitzar els colors del dia seleccionat
                buildWeekSelector()
                // Carreguem els músculs treballats per al dia que s'acaba de seleccionar
                loadMusclesForDay(index)
            }
            // Afegim la cel·la del dia al contenidor horitzontal del selector
            binding.containerDays.addView(cell)
        }
    }

    /** Carrega els músculs treballats el dia seleccionat i els mostra al body map */
    private fun loadMusclesForDay(dayIndex: Int) {
        // Obtenim l'uid de l'usuari autenticat, si no hi ha sessió sortim de la funció
        val uid = auth.currentUser?.uid ?: return
        val cal = Calendar.getInstance()
        // Calculem quants dies hem de restar per arribar al dia seleccionat (0 = avui, 6 = fa 6 dies)
        cal.add(Calendar.DAY_OF_YEAR, -(6 - dayIndex))
        // Posem l'hora a les 00:00 per obtenir l'inici del dia seleccionat
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0)
        val startMs = cal.timeInMillis
        // L'inici del dia + 24 hores en mil·lisegons ens dona el final del dia
        val endMs   = startMs + 24 * 60 * 60 * 1000L

        // Cerquem tots els entrenaments de l'usuari a Firestore
        db.collection("workouts")
            .whereEqualTo("userId", uid)
            .get()
            .addOnSuccessListener { docs ->
                // Conjunt per guardar els músculs treballats sense repeticions
                val muscles = mutableSetOf<String>()
                docs.documents.forEach { doc ->
                    val ts = doc.getLong("timestamp") ?: 0L
                    // Només processem els entrenaments que cauen dins del dia seleccionat
                    if (ts in startMs until endMs) {
                        val exList = doc.get("exercises") as? List<*> ?: return@forEach
                        exList.filterIsInstance<Map<*, *>>().forEach { ex ->
                            // Afegim el múscul de cada exercici al conjunt si existeix
                            (ex["muscle"] as? String)?.let { muscles.add(it) }
                        }
                    }
                }
                // Actualitzem les vistes del body map (davant i darrere) amb els músculs trobats
                binding.bodyFront.activeMuscles = muscles
                binding.bodyBack.activeMuscles  = muscles
            }
    }
}