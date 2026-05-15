package com.fittrack.app.ui.home

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.fittrack.app.R
import com.fittrack.app.data.models.Exercise
import com.fittrack.app.data.models.WorkoutExercise
import com.fittrack.app.data.models.WorkoutSet
import com.fittrack.app.databinding.ActivityCreateRoutineBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class CreateRoutineActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCreateRoutineBinding
    private val workoutExercises = mutableListOf<WorkoutExercise>()
    private lateinit var adapter: RoutineExerciseAdapter

    companion object {
        const val REQUEST_EXERCISE = 2001
        // Variables estàtiques per rebre exercicis pre-omplerts quan es copia un entrenament
        var pendingExercises: MutableList<WorkoutExercise>? = null
        var pendingName: String = ""
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCreateRoutineBinding.inflate(layoutInflater)
        setContentView(binding.root)

        adapter = RoutineExerciseAdapter(workoutExercises) { updateEmpty() }
        binding.rvExercises.layoutManager = LinearLayoutManager(this)
        binding.rvExercises.adapter = adapter

        binding.btnCancel.setOnClickListener { finish() }
        binding.btnSave.setOnClickListener  { saveRoutine() }
        binding.btnAddExercise.setOnClickListener {
            startActivityForResult(Intent(this, ExercisePickerActivity::class.java), REQUEST_EXERCISE)
        }

        // Si venim de "Copiar entrenament", pre-omplim la llista i el nom amb les dades rebudes
        // Un cop llegits, netegem les variables estàtiques per evitar que es reutilitzin
        pendingExercises?.let { pending ->
            workoutExercises.addAll(pending)
            if (pendingName.isNotEmpty()) binding.etRoutineName.setText(pendingName)
            pendingExercises = null
            pendingName = ""
            adapter.notifyDataSetChanged()
        }
        updateEmpty()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_EXERCISE && resultCode == Activity.RESULT_OK) {
            val ex = data?.getSerializableExtra("exercise") as? Exercise ?: return
            // Evitem duplicats: només afegim l'exercici si no existeix ja a la llista
            if (!workoutExercises.any { it.exercise.id == ex.id }) {
                workoutExercises.add(WorkoutExercise(
                    exercise = ex,
                    sets = mutableListOf(WorkoutSet(setNumber = 1))
                ))
                adapter.notifyItemInserted(workoutExercises.size - 1)
                updateEmpty()
            }
        }
    }

    // Mostra o amaga l'estat buit segons si hi ha exercicis o no
    private fun updateEmpty() {
        val empty = workoutExercises.isEmpty()
        binding.emptyState?.visibility  = if (empty) View.VISIBLE else View.GONE
        binding.rvExercises.visibility  = if (empty) View.GONE    else View.VISIBLE
    }

    private fun saveRoutine() {
        val name = binding.etRoutineName.text.toString().trim()
        if (name.isEmpty()) {
            Toast.makeText(this, "Afegeix un títol a la rutina", Toast.LENGTH_SHORT).show(); return
        }
        if (workoutExercises.isEmpty()) {
            Toast.makeText(this, "Afegeix almenys un exercici", Toast.LENGTH_SHORT).show(); return
        }

        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return

        // Convertim els exercicis al format que espera Firestore (format nou amb sets detallats)
        val exercisesData = workoutExercises.map { we ->
            mapOf(
                "id"       to we.exercise.id,
                "name"     to we.exercise.name,
                "muscle"   to we.exercise.muscle,
                "imageUrl" to we.exercise.imageUrl,
                "sets"     to we.sets.map { s ->
                    mapOf("number" to s.setNumber, "weightKg" to s.weightKg, "reps" to s.reps)
                }
            )
        }

        // Guardem també exerciseNames i exerciseIds per compatibilitat amb el format antic
        val data = hashMapOf(
            "userId"        to uid,
            "name"          to name,
            "exerciseNames" to workoutExercises.map { it.exercise.name },
            "exerciseIds"   to workoutExercises.map { it.exercise.id },
            "exercises"     to exercisesData,
            "createdAt"     to System.currentTimeMillis()
        )

        // Desactivem el botó mentre es guarda per evitar dobles clics
        binding.btnSave.isEnabled = false
        FirebaseFirestore.getInstance().collection("routines").add(data)
            .addOnSuccessListener {
                Toast.makeText(this, "Rutina guardada!", Toast.LENGTH_SHORT).show()
                finish()
            }
            .addOnFailureListener {
                Toast.makeText(this, "Error guardant la rutina", Toast.LENGTH_SHORT).show()
                binding.btnSave.isEnabled = true
            }
    }
}

// ─────────────────────────────────────────────────────
class RoutineExerciseAdapter(
    private val exercises: MutableList<WorkoutExercise>,
    private val onChange: () -> Unit
) : RecyclerView.Adapter<RoutineExerciseAdapter.VH>() {

    inner class VH(val view: View) : RecyclerView.ViewHolder(view)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_routine_exercise_row, parent, false))

    override fun getItemCount() = exercises.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val we  = exercises[position]
        val v   = holder.view
        val dp  = v.resources.displayMetrics.density

        v.findViewById<TextView>(R.id.tvAvatar).text  = we.exercise.name.firstOrNull()?.uppercaseChar()?.toString() ?: "E"
        v.findViewById<TextView>(R.id.tvExName).text  = we.exercise.name

        // Menú de tres punts per eliminar l'exercici de la rutina
        v.findViewById<ImageButton>(R.id.btnMore).setOnClickListener {
            AlertDialog.Builder(v.context, R.style.FitTrackDialog)
                .setTitle(we.exercise.name)
                .setItems(arrayOf("🗑 Eliminar exercici")) { _, _ ->
                    exercises.removeAt(holder.adapterPosition)
                    notifyDataSetChanged()
                    onChange()
                }.show()
        }

        val containerSets = v.findViewById<LinearLayout>(R.id.containerRoutineSets)

        // Funció local que repinta totes les files de sèries de l'exercici
        fun refreshSets() {
            containerSets.removeAllViews()
            we.sets.forEachIndexed { i, set ->
                // Cada fila de sèrie: número | espai | kg | reps | botó eliminar
                val row = LinearLayout(v.context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity     = Gravity.CENTER_VERTICAL
                    setPadding((8 * dp).toInt(), (4 * dp).toInt(), (8 * dp).toInt(), (4 * dp).toInt())
                }

                // Número de la sèrie
                val tvNum = TextView(v.context).apply {
                    text      = (i + 1).toString()
                    textSize  = 14f
                    setTextColor(v.context.getColor(R.color.ft_text))
                    gravity   = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams((36 * dp).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
                }

                val spacer = View(v.context).apply {
                    layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                }

                // Camp per introduir el pes en kg
                val etKg = EditText(v.context).apply {
                    hint      = "-"
                    textSize  = 14f
                    gravity   = Gravity.CENTER
                    inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
                    setTextColor(v.context.getColor(R.color.ft_text))
                    setHintTextColor(v.context.getColor(R.color.ft_muted))
                    background = null
                    if (set.weightKg > 0) setText(set.weightKg.toString())
                    layoutParams = LinearLayout.LayoutParams((72 * dp).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
                    // Guardem el valor quan l'usuari surt del camp
                    setOnFocusChangeListener { _, _ -> set.weightKg = text.toString().toFloatOrNull() ?: 0f }
                }

                // Camp per introduir les repeticions
                val etReps = EditText(v.context).apply {
                    hint      = "-"
                    textSize  = 14f
                    gravity   = Gravity.CENTER
                    inputType = android.text.InputType.TYPE_CLASS_NUMBER
                    setTextColor(v.context.getColor(R.color.ft_text))
                    setHintTextColor(v.context.getColor(R.color.ft_muted))
                    background = null
                    if (set.reps > 0) setText(set.reps.toString())
                    layoutParams = LinearLayout.LayoutParams((72 * dp).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
                    setOnFocusChangeListener { _, _ -> set.reps = text.toString().toIntOrNull() ?: 0 }
                }

                // Botó per eliminar la sèrie, però sempre en deixem com a mínim una
                val btnDel = ImageButton(v.context).apply {
                    setImageResource(R.drawable.ic_delete)
                    background = null
                    layoutParams = LinearLayout.LayoutParams((36 * dp).toInt(), (36 * dp).toInt())
                    setOnClickListener {
                        if (we.sets.size > 1) {
                            we.sets.removeAt(i)
                            refreshSets()
                        }
                    }
                }

                row.addView(tvNum); row.addView(spacer)
                row.addView(etKg);  row.addView(etReps); row.addView(btnDel)
                containerSets.addView(row)
            }
        }

        refreshSets()

        // Botó per afegir una sèrie nova al final de la llista
        v.findViewById<Button>(R.id.btnAddRoutineSet).setOnClickListener {
            we.sets.add(WorkoutSet(setNumber = we.sets.size + 1))
            refreshSets()
        }
    }
}