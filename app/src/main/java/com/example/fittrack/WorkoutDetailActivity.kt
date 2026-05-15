package com.fittrack.app.ui.home

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.fittrack.app.R
import com.fittrack.app.data.models.Exercise
import com.fittrack.app.data.models.WorkoutExercise
import com.fittrack.app.data.models.WorkoutSet
import com.fittrack.app.databinding.ActivityWorkoutDetailBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.*

class WorkoutDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityWorkoutDetailBinding
    // Guardem els exercicis en format raw per poder-los reutilitzar a CreateRoutine
    private var rawExercises: List<Map<String, Any>> = emptyList()
    private var workoutName = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityWorkoutDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.btnBack.setOnClickListener { finish() }
        binding.btnMore.setOnClickListener { showOptionsMenu() }

        val postId = intent.getStringExtra("postId") ?: run { finish(); return }
        loadPostDetail(postId)
    }

    private fun showOptionsMenu() {
        AlertDialog.Builder(this, R.style.FitTrackDialog)
            .setTitle(workoutName.ifEmpty { "Entrenament" })
            .setItems(arrayOf(
                "📋 Guardar com a rutina",
                "🗐 Copiar entrenament"
            )) { _, which ->
                when (which) {
                    0 -> openCreateRoutineWithExercises()
                    1 -> openCreateRoutineWithExercises()
                }
            }.show()
    }

    /** Obre CreateRoutineActivity pre-omplerta amb els exercicis d'aquest workout */
    private fun openCreateRoutineWithExercises() {
        if (rawExercises.isEmpty()) return
        // Convertim el format del post a la llista de WorkoutExercise que espera CreateRoutine
        val woExercises: MutableList<WorkoutExercise> = rawExercises.mapNotNull { ex ->
            val name   = ex["name"]   as? String ?: return@mapNotNull null
            val muscle = ex["muscle"] as? String ?: ""
            val sets   = (ex["sets"] as? List<*>)?.mapIndexed { i, s ->
                val sm = s as? Map<*, *>
                WorkoutSet(
                    setNumber = i + 1,
                    weightKg  = (sm?.get("weight") as? Number)?.toFloat() ?: 0f,
                    reps      = (sm?.get("reps")   as? Number)?.toInt()   ?: 0
                )
            }?.toMutableList() ?: mutableListOf(WorkoutSet(setNumber = 1))
            WorkoutExercise(
                exercise = Exercise(name = name, muscle = muscle),
                sets     = sets
            )
        }.toMutableList()

        // Passem els exercicis i el nom via variables estàtiques per evitar serialització
        CreateRoutineActivity.pendingExercises = woExercises
        CreateRoutineActivity.pendingName      = workoutName
        startActivity(Intent(this, CreateRoutineActivity::class.java))
    }

    @Suppress("UNCHECKED_CAST")
    private fun loadPostDetail(postId: String) {
        FirebaseFirestore.getInstance().collection("posts").document(postId).get()
            .addOnSuccessListener { doc ->
                val username    = doc.getString("username") ?: "usuari"
                val workoutName = doc.getString("workoutName") ?: "Entrenament"
                val duration    = doc.getString("duration") ?: "\u2014"
                val volume      = doc.getString("volume") ?: "\u2014"
                val ts          = doc.getLong("timestamp") ?: 0L
                val description = doc.getString("description") ?: ""

                val rawExercises = doc.get("exercisesData") as? List<Map<String, Any>> ?: emptyList()
                this.rawExercises = rawExercises
                this.workoutName  = workoutName
                val totalSets = rawExercises.sumOf { ex -> (ex["sets"] as? List<*>)?.size ?: 0 }

                // Omplim la capçalera amb les dades del post
                binding.tvDetailAvatar.text      = username.firstOrNull()?.uppercaseChar()?.toString() ?: "U"
                binding.tvDetailUsername.text    = username
                binding.tvDetailDate.text        = SimpleDateFormat(
                    "EEEE, MMM d, yyyy \u00b7 HH:mm", Locale.getDefault()
                ).format(Date(ts))
                binding.tvDetailWorkoutName.text = workoutName
                binding.tvDetailDuration.text    = duration
                binding.tvDetailVolume.text      = volume
                binding.tvDetailSets.text        = if (totalSets > 0) totalSets.toString() else "\u2014"

                if (description.isNotEmpty()) {
                    binding.tvDetailDescription.text = description
                    binding.tvDetailDescription.visibility = View.VISIBLE
                }

                binding.containerExercises.removeAllViews()

                // Divisio Muscular
                if (rawExercises.isNotEmpty()) {
                    addMuscleDivision(rawExercises)
                }

                addSectionLabel(getString(R.string.section_training))

                rawExercises.forEach { ex -> addExerciseBlock(ex) }
            }
    }

    @Suppress("UNCHECKED_CAST")
    private fun addMuscleDivision(exercises: List<Map<String, Any>>) {
        val dp = resources.displayMetrics.density

        // Comptem quantes sèries corresponen a cada grup muscular
        val muscleCount = mutableMapOf<String, Int>()
        exercises.forEach { ex ->
            val muscle = (ex["muscle"] as? String)?.ifBlank { null }
                ?: (ex["name"] as? String)?.let { guessMuscleCat(it) }
                ?: "Altres"
            val setCount = (ex["sets"] as? List<*>)?.size ?: 1
            muscleCount[muscle] = (muscleCount[muscle] ?: 0) + setCount
        }
        val total = muscleCount.values.sum().coerceAtLeast(1)
        val sorted = muscleCount.entries.sortedByDescending { it.value }

        addSectionLabel("Divisi\u00f3 Muscular")

        // Dibuixem una barra de progrés per a cada grup muscular
        sorted.forEach { entry ->
            val pct = (entry.value * 100 / total)

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding((16 * dp).toInt(), (4 * dp).toInt(), (16 * dp).toInt(), (8 * dp).toInt())
            }

            row.addView(TextView(this).apply {
                text = entry.key
                textSize = 13f
                setTextColor(resources.getColor(R.color.ft_text, null))
            })

            val barRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                max      = 100
                progress = pct
                layoutParams = LinearLayout.LayoutParams(0, (8 * dp).toInt(), 1f).apply {
                    marginEnd = (8 * dp).toInt()
                }
                progressTintList = android.content.res.ColorStateList.valueOf(
                    resources.getColor(R.color.ft_accent, null)
                )
            }

            barRow.addView(bar)
            barRow.addView(TextView(this).apply {
                text = "$pct%"
                textSize = 12f
                setTextColor(resources.getColor(R.color.ft_muted, null))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
                )
            })
            row.addView(barRow)
            binding.containerExercises.addView(row)
        }

        addDivider()
    }

    /** Endevina categoria muscular des del nom si el muscle field és buit */
    private fun guessMuscleCat(name: String): String {
        val low = name.lowercase()
        return when {
            low.contains("espalda") || low.contains("remo") || low.contains("jalón") ||
            low.contains("lat") || low.contains("dors")                          -> "Espalda"
            low.contains("pit") || low.contains("pecho") || low.contains("press") -> "Pit"
            low.contains("bícep") || low.contains("trícep") || low.contains("curl") ||
            low.contains("arm")                                                  -> "Braços"
            low.contains("espatll") || low.contains("hombro") || low.contains("deltoid") ||
            low.contains("shoulder")                                             -> "Espatlles"
            low.contains("cama") || low.contains("pierna") || low.contains("sentadill") ||
            low.contains("squat") || low.contains("glut")                       -> "Cames"
            low.contains("abdom") || low.contains("core")                       -> "Abdomen"
            else                                                                 -> "Altres"
        }
    }

    private fun addSectionLabel(label: String) {
        val dp = resources.displayMetrics.density
        binding.containerExercises.addView(TextView(this).apply {
            text = label
            textSize = 12f
            setTextColor(resources.getColor(R.color.ft_muted, null))
            setPadding((16 * dp).toInt(), (12 * dp).toInt(), (16 * dp).toInt(), (4 * dp).toInt())
        })
    }

    @Suppress("UNCHECKED_CAST")
    private fun addExerciseBlock(ex: Map<String, Any>) {
        val name    = ex["name"] as? String ?: return
        val sets    = ex["sets"] as? List<Map<String, Any>> ?: emptyList()
        // Comprovem si alguna sèrie té pes per mostrar la columna de pes o no
        val hasPeso = sets.any { ((it["weight"] as? Number)?.toFloat() ?: 0f) > 0f }
        val dp      = resources.displayMetrics.density

        // Capçalera de l'exercici amb avatar i nom
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity     = Gravity.CENTER_VERTICAL
            setPadding((16 * dp).toInt(), (14 * dp).toInt(), (16 * dp).toInt(), (6 * dp).toInt())
        }
        val avatarTv = TextView(this).apply {
            text     = name.firstOrNull()?.uppercaseChar()?.toString() ?: "E"
            textSize = 14f
            setTextColor(Color.WHITE)
            gravity  = Gravity.CENTER
            val size = (38 * dp).toInt()
            layoutParams = LinearLayout.LayoutParams(size, size).apply { marginEnd = (12 * dp).toInt() }
            setBackgroundResource(R.drawable.bg_avatar)
        }
        val nameTv = TextView(this).apply {
            text     = name
            textSize = 16f
            setTextColor(resources.getColor(R.color.ft_accent, null))
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        header.addView(avatarTv)
        header.addView(nameTv)
        binding.containerExercises.addView(header)

        // Capçalera de les columnes de la taula de sèries
        val colHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding((16 * dp).toInt(), (4 * dp).toInt(), (16 * dp).toInt(), (4 * dp).toInt())
        }
        colHeader.addView(buildColHeader("S\u00c8RIE", 0.3f))
        colHeader.addView(buildColHeader(if (hasPeso) "PES I REPS" else "REPS", 0.7f))
        binding.containerExercises.addView(colHeader)

        // Afegim una fila per a cada sèrie alternant el color de fons
        sets.forEachIndexed { i, set ->
            val w    = (set["weight"] as? Number)?.toFloat() ?: 0f
            val reps = (set["reps"]   as? Number)?.toInt()   ?: 0

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity     = Gravity.CENTER_VERTICAL
                val h = (48 * dp).toInt()
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, h)
                setBackgroundColor(
                    if (i % 2 == 0) resources.getColor(R.color.ft_bg, null)
                    else            resources.getColor(R.color.ft_card, null)
                )
                setPadding((16 * dp).toInt(), 0, (16 * dp).toInt(), 0)
            }
            row.addView(TextView(this).apply {
                text = (i + 1).toString()
                textSize = 15f
                setTextColor(Color.WHITE)
                setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.3f)
            })
            row.addView(TextView(this).apply {
                text = when {
                    hasPeso && w > 0 -> "${"%.2f".format(w)} kg x $reps"
                    reps > 0         -> "$reps"
                    else             -> "\u2014"
                }
                textSize = 15f
                setTextColor(resources.getColor(R.color.ft_text, null))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.7f)
            })
            binding.containerExercises.addView(row)
        }

        addDivider()
    }

    private fun buildColHeader(label: String, weight: Float): TextView {
        return TextView(this).apply {
            text = label
            textSize = 11f
            setTextColor(resources.getColor(R.color.ft_muted, null))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight)
        }
    }

    // Afegeix una línia separadora entre blocs d'exercicis
    private fun addDivider() {
        val dp = resources.displayMetrics.density
        binding.containerExercises.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (1 * dp).toInt())
            setBackgroundColor(resources.getColor(R.color.ft_card2, null))
        })
    }
}