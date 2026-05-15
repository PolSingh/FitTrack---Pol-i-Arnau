package com.fittrack.app.ui.home

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.fittrack.app.R
import com.fittrack.app.data.models.*
import com.fittrack.app.databinding.ActivityActiveWorkoutBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class ActiveWorkoutActivity : AppCompatActivity() {

    private lateinit var binding: ActivityActiveWorkoutBinding
    private val exercises = mutableListOf<WorkoutExercise>()
    private lateinit var adapter: ActiveWorkoutAdapter
    private var startTime = System.currentTimeMillis()
    private val handler = Handler(Looper.getMainLooper())
    private var totalVolumeKg = 0f
    private var totalSets = 0

    companion object {
        const val REQUEST_EXERCISE = 1001
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityActiveWorkoutBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupAdapter()

        // Comprovem si ja hi havia un entrenament en marxa (per exemple si l'usuari havia minimitzat l'app)
        // Si és així, recuperem els exercicis i el nom que teníem guardats al WorkoutManager
        // Si no, comencem un entrenament nou des de zero
        if (WorkoutManager.isActive) {
            exercises.addAll(WorkoutManager.exercises)
            adapter.notifyDataSetChanged()
            if (exercises.isNotEmpty()) {
                binding.emptyState.visibility  = View.GONE
                binding.rvExercises.visibility = View.VISIBLE
            }
            binding.tvWorkoutTitle.text = WorkoutManager.workoutName
        } else {
            val routineId   = intent.getStringExtra("routineId")
            val routineName = intent.getStringExtra("routineName") ?: "Entreno"
            binding.tvWorkoutTitle.text = routineName
            WorkoutManager.start(routineName, exercises, routineId)
            if (routineId != null) loadRoutineExercises(routineId)
        }

        startTimer()

        // Botó per afegir un exercici nou: obre ExercisePickerActivity i esperem el resultat
        binding.btnAddExercise.setOnClickListener {
            startActivityForResult(Intent(this, ExercisePickerActivity::class.java), REQUEST_EXERCISE)
        }

        binding.btnFinish.setOnClickListener { showFinishDialog() }

        // Botó minimitzar: guardem l'estat actual al WorkoutManager i tanquem l'Activity
        // L'entrenament continua corrent per dins (el timer no s'atura)
        binding.btnDown.setOnClickListener {
            WorkoutManager.exercises = exercises
            finish()
        }

        // Botó per obrir el temporitzador de descans entre sèries
        binding.btnTimer.setOnClickListener {
            RestTimerSheet().show(supportFragmentManager, "restTimer")
        }

        // Botó descartar: demanem confirmació abans per evitar perdre dades per accident
        binding.btnDiscard.setOnClickListener {
            AlertDialog.Builder(this, R.style.FitTrackDialog)
                .setTitle("Descartar entrenament")
                .setMessage("Segur que vols descartar aquest entrenament?")
                .setPositiveButton("Descartar") { _, _ ->
                    WorkoutManager.discard()
                    setResult(RESULT_OK)
                    finish()
                }
                .setNegativeButton("Cancel·lar", null)
                .show()
        }
    }

    /** Carrega els exercicis d'una rutina des de Firestore.
     *  Gestiona dos formats: el nou (amb sets detallats) i l'antic (només noms),
     *  per mantenir compatibilitat amb dades antigues de la base de dades */
    private fun loadRoutineExercises(routineId: String) {
        val db = FirebaseFirestore.getInstance()
        db.collection("routines").document(routineId).get()
            .addOnSuccessListener { doc ->
                exercises.clear()

                val exList = (doc.get("exercises") as? List<*>)?.mapNotNull { it as? Map<*, *> }

                if (!exList.isNullOrEmpty()) {
                    // Format nou: cada exercici té els seus sets amb pes i repeticions guardats
                    exList.forEach { exMap ->
                        val ex = com.fittrack.app.data.models.Exercise(
                            id       = exMap["id"]       as? String ?: "",
                            name     = exMap["name"]     as? String ?: "Exercici",
                            muscle   = exMap["muscle"]   as? String ?: "",
                            imageUrl = exMap["imageUrl"] as? String ?: ""
                        )
                        val rawSets = (exMap["sets"] as? List<*>)?.mapNotNull { it as? Map<*, *> } ?: emptyList()

                        // Si l'exercici no té sets guardats, en creem un de buit per defecte
                        val sets: MutableList<com.fittrack.app.data.models.WorkoutSet> =
                            if (rawSets.isEmpty()) {
                                mutableListOf(com.fittrack.app.data.models.WorkoutSet(setNumber = 1))
                            } else {
                                rawSets.mapIndexed { i, s ->
                                    com.fittrack.app.data.models.WorkoutSet(
                                        setNumber = (s["number"] as? Long)?.toInt() ?: (i + 1),
                                        weightKg  = (s["weightKg"] as? Double)?.toFloat() ?: 0f,
                                        reps      = (s["reps"] as? Long)?.toInt() ?: 0
                                    )
                                }.toMutableList()
                            }
                        exercises.add(com.fittrack.app.data.models.WorkoutExercise(exercise = ex, sets = sets))
                    }
                } else {
                    // Format antic: només tenim llistes de noms i ids sense informació de sets
                    val names = (doc.get("exerciseNames") as? List<*>)?.mapNotNull { it as? String } ?: return@addOnSuccessListener
                    val ids   = (doc.get("exerciseIds")   as? List<*>)?.mapNotNull { it as? String } ?: List(names.size) { "" }
                    names.forEachIndexed { i, name ->
                        val ex = com.fittrack.app.data.models.Exercise(id = ids.getOrElse(i) { "" }, name = name, muscle = "")
                        exercises.add(com.fittrack.app.data.models.WorkoutExercise(
                            exercise = ex,
                            sets = mutableListOf(com.fittrack.app.data.models.WorkoutSet(setNumber = 1))
                        ))
                    }
                }

                adapter.notifyDataSetChanged()
                binding.emptyState.visibility = View.GONE
                binding.rvExercises.visibility = View.VISIBLE
            }
    }

    private fun setupAdapter() {
        adapter = ActiveWorkoutAdapter(
            exercises,
            onSetChanged = { updateStats() },
            onDeleteExercise = { pos ->
                exercises.removeAt(pos)
                adapter.notifyDataSetChanged()
                if (exercises.isEmpty()) {
                    binding.emptyState.visibility  = View.VISIBLE
                    binding.rvExercises.visibility = View.GONE
                }
            },
            onAddExercise = {
                startActivityForResult(Intent(this, ExercisePickerActivity::class.java), REQUEST_EXERCISE)
            }
        )
        binding.rvExercises.layoutManager = LinearLayoutManager(this)
        binding.rvExercises.adapter = adapter
    }

    private fun startTimer() {
        // Creem un Runnable que s'executa cada segon per actualitzar el cronòmetre a la pantalla
        // Fem servir el Handler per llançar-lo al fil principal (UI thread), si no l'app petaria
        val timerRunnable = object : Runnable {
            override fun run() {
                val elapsed = WorkoutManager.elapsedSeconds()
                val h = elapsed / 3600
                val m = (elapsed % 3600) / 60
                val s = elapsed % 60
                val timeStr = if (h > 0) "${h}h ${m}min ${s}s" else "${m}min ${s}s"
                binding.tvTimerSmall.text = timeStr
                handler.postDelayed(this, 1000)
            }
        }
        handler.post(timerRunnable)
    }

    // Recalcula el volum total i les sèries completades cada cop que l'usuari marca o canvia un set
    private fun updateStats() {
        totalVolumeKg = 0f
        totalSets = 0
        exercises.forEach { we ->
            we.sets.forEach { set ->
                if (set.completed) {
                    totalVolumeKg += set.weightKg * set.reps
                    totalSets++
                }
            }
        }
        binding.tvVolume.text = "%.1f kg".format(totalVolumeKg)
        binding.tvSets.text = totalSets.toString()
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        // Quan tornem de l'ExercisePickerActivity afegim l'exercici escollit a la llista
        if (requestCode == REQUEST_EXERCISE && resultCode == Activity.RESULT_OK) {
            val exercise = data?.getSerializableExtra("exercise") as? Exercise ?: return
            exercises.add(WorkoutExercise(exercise = exercise, sets = mutableListOf(WorkoutSet(setNumber = 1))))
            adapter.notifyItemInserted(exercises.size - 1)
            binding.emptyState.visibility = if (exercises.isEmpty()) View.VISIBLE else View.GONE
            binding.rvExercises.visibility = if (exercises.isEmpty()) View.GONE else View.VISIBLE
        }
    }

    private fun showFinishDialog() {
        val elapsed = (System.currentTimeMillis() - startTime) / 1000
        val m = elapsed / 60
        val s = elapsed % 60

        val totalVol = exercises.sumOf { we ->
            we.sets.filter { it.completed }.sumOf { (it.weightKg * it.reps).toDouble() }
        }.toFloat()

        val completedSets = exercises.sumOf { it.sets.count { s -> s.completed } }

        // Generem una recomanació personalitzada segons el volum total fet
        val recommendation = when {
            completedSets == 0 -> "No has completat cap sèrie. Intenta-ho de nou!"
            totalVol > 5000 -> "Excel·lent sessió! Descansa bé i considera augmentar el pes la propera vegada."
            totalVol > 2000 -> "Bon entrenament! Progressa incrementant 2.5kg per exercici la setmana vinent."
            else -> "Bon inici! Afegeix més sèries o pes per maximitzar els resultats."
        }

        AlertDialog.Builder(this, R.style.FitTrackDialog)
            .setTitle("Resum de l'entrenament")
            .setMessage(
                "Durada: ${m}min ${s}s\n" +
                "Volum total: ${"%.1f".format(totalVol)} kg\n" +
                "Sèries completades: $completedSets\n\n" +
                "💡 $recommendation"
            )
            .setPositiveButton("Guardar") { _, _ ->
                saveWorkout(elapsed, totalVol, completedSets)
            }
            .setNegativeButton("Continuar entrenant", null)
            .show()
    }

    private fun saveWorkout(durationSecs: Long, volume: Float, sets: Int) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: run { finish(); return }
        val db  = FirebaseFirestore.getInstance()

        // Convertim la llista d'exercicis a un format que Firestore pugui guardar (Map)
        val exercisesData = exercises.map { we ->
            mapOf(
                "name"   to we.exercise.name,
                "muscle" to we.exercise.muscle,
                "sets"   to we.sets.map { s ->
                    mapOf("weight" to s.weightKg, "reps" to s.reps, "completed" to s.completed)
                }
            )
        }

        val workoutData = hashMapOf(
            "userId"          to uid,
            "durationSeconds" to durationSecs,
            "volumeKg"        to volume,
            "totalSets"       to sets,
            "timestamp"       to System.currentTimeMillis(),
            "exercises"       to exercisesData
        )

        // Guardem l'entrenament a Firestore i actualitzem el comptador d'entrenaments de l'usuari
        db.collection("workouts").add(workoutData)
            .addOnSuccessListener { workoutRef ->
                db.collection("users").document(uid)
                    .update("workoutCount", com.google.firebase.firestore.FieldValue.increment(1))

                // Un cop guardat, anem a SaveWorkoutActivity perquè l'usuari pugui afegir foto i descripció
                val wName = intent.getStringExtra("routineName") ?: "Entrenament"
                val saveIntent = Intent(this, SaveWorkoutActivity::class.java).apply {
                    putExtra("workoutId",    workoutRef.id)
                    putExtra("workoutName",  wName)
                    putExtra("durationSecs", durationSecs)
                    putExtra("volumeKg",     volume)
                    putExtra("totalSets",    sets)
                }
                startActivity(saveIntent)
                finish()
            }
            .addOnFailureListener {
                Toast.makeText(this, "Error guardant", Toast.LENGTH_SHORT).show()
                WorkoutManager.discard()
                finish()
            }
    }

    override fun onDestroy() {
        super.onDestroy()
        // Molt important: cancel·lem el Handler quan tanquem l'Activity
        // si no ho fem, el timer seguiria intentant actualitzar una pantalla que ja no existeix
        handler.removeCallbacksAndMessages(null)
    }
}

class ActiveWorkoutAdapter(
    private val exercises: MutableList<WorkoutExercise>,
    private val onSetChanged:     () -> Unit,
    private val onDeleteExercise: (Int) -> Unit,
    private val onAddExercise:    () -> Unit
) : RecyclerView.Adapter<ActiveWorkoutAdapter.VH>() {

    inner class VH(val view: View) : RecyclerView.ViewHolder(view)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_active_exercise, parent, false)
        return VH(v)
    }

    override fun getItemCount() = exercises.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val we = exercises[position]
        val v = holder.view

        v.findViewById<TextView>(R.id.tvExName).text   = we.exercise.name
        v.findViewById<TextView>(R.id.tvExMuscle).text = we.exercise.muscle

        // Menú de tres punts: de moment només permet eliminar l'exercici
        v.findViewById<ImageButton>(R.id.btnExerciseMore).setOnClickListener {
            android.app.AlertDialog.Builder(v.context, R.style.FitTrackDialog)
                .setTitle(we.exercise.name)
                .setItems(arrayOf("🗑 Eliminar exercici")) { _, _ ->
                    onDeleteExercise(holder.adapterPosition)
                }.show()
        }

        val tvAvatar   = v.findViewById<android.widget.TextView>(R.id.tvAvatar)
        val ivExercise = v.findViewById<android.widget.ImageView>(R.id.ivExerciseImage)

        // Si l'exercici té imatge la carreguem amb Glide, si no mostrem la inicial del nom
        if (we.exercise.imageUrl.isNotEmpty()) {
            tvAvatar.visibility   = android.view.View.GONE
            ivExercise.visibility = android.view.View.VISIBLE
            com.bumptech.glide.Glide.with(v.context)
                .load(we.exercise.imageUrl)
                .centerCrop()
                .into(ivExercise)
        } else {
            tvAvatar.visibility   = android.view.View.VISIBLE
            ivExercise.visibility = android.view.View.GONE
            tvAvatar.text = we.exercise.name.firstOrNull()?.uppercaseChar()?.toString() ?: "E"
        }

        val containerSets = v.findViewById<LinearLayout>(R.id.containerSets)

        // Funció local que repinta totes les files de sèries de l'exercici
        // La cridem cada cop que s'afegeix, elimina o modifica una sèrie
        fun refreshSets() {
            containerSets.removeAllViews()
            we.sets.forEachIndexed { i, set ->
                val setView = LayoutInflater.from(v.context).inflate(R.layout.item_set_row, containerSets, false)
                setView.findViewById<TextView>(R.id.tvSetNum).text = (i + 1).toString()

                val etWeight = setView.findViewById<EditText>(R.id.etWeight)
                val etReps   = setView.findViewById<EditText>(R.id.etReps)
                val cbDone   = setView.findViewById<CheckBox>(R.id.cbDone)
                val btnDel   = setView.findViewById<android.widget.ImageButton>(R.id.btnDeleteSet)

                etWeight.setText(if (set.weightKg > 0) set.weightKg.toString() else "")
                etReps.setText(if (set.reps > 0) set.reps.toString() else "")
                cbDone.isChecked = set.completed

                // Guardem el pes quan l'usuari surt del camp de text
                etWeight.setOnFocusChangeListener { _, _ ->
                    set.weightKg = etWeight.text.toString().toFloatOrNull() ?: 0f
                    onSetChanged()
                }
                // Guardem les reps quan l'usuari surt del camp de text
                etReps.setOnFocusChangeListener { _, _ ->
                    set.reps = etReps.text.toString().toIntOrNull() ?: 0
                    onSetChanged()
                }
                // Quan marquem la sèrie com a completada, també llegim el pes i les reps del moment
                // i posem la fila mig transparent per indicar visualment que ja està feta
                cbDone.setOnCheckedChangeListener { _, checked ->
                    set.completed = checked
                    set.weightKg  = etWeight.text.toString().toFloatOrNull() ?: 0f
                    set.reps      = etReps.text.toString().toIntOrNull() ?: 0
                    setView.alpha = if (checked) 0.6f else 1f
                    onSetChanged()
                }
                // Eliminem la sèrie però mai deixem l'exercici sense cap sèrie (mínim 1)
                btnDel.setOnClickListener {
                    if (we.sets.size > 1) {
                        we.sets.removeAt(i)
                        refreshSets()
                        onSetChanged()
                    }
                }
                setView.alpha = if (set.completed) 0.6f else 1f
                containerSets.addView(setView)
            }
        }

        refreshSets()

        // Botó per afegir una sèrie nova al final de la llista
        v.findViewById<Button>(R.id.btnAddSet).setOnClickListener {
            we.sets.add(WorkoutSet(setNumber = we.sets.size + 1))
            refreshSets()
        }
    }
}