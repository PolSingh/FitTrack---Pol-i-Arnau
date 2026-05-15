package com.fittrack.app.ui.onboarding.steps

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import com.fittrack.app.R
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup

// ─────────────────────────────────────────────
// STEP 2 — Goal
// ─────────────────────────────────────────────
class StepGoalFragment : BaseStepFragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_step_options, container, false)
        view.findViewById<TextView>(R.id.tvTitle).text = "Quin és el teu objectiu principal?"
        view.findViewById<TextView>(R.id.tvSubtitle).text = "Personalitzem el programa exactament per tu"

        // Definim les opcions d'objectiu amb emoji, text visible i valor intern que es guardarà
        val options = listOf(
            Triple("💪", "Guanyar múscul", "muscle"),
            Triple("🏋️", "Guanyar força", "strength"),
            Triple("🔥", "Pèrdua de greix", "fat_loss")
        )
        val chipGroup = view.findViewById<ChipGroup>(R.id.chipGroup)
        // Només es pot seleccionar una opció alhora
        chipGroup.isSingleSelection = true
        var selected = ""
        // Creem un Chip per cada opció i actualitzem la selecció quan es marca
        options.forEach { (emoji, label, value) ->
            val chip = Chip(requireContext()).apply {
                text = "$emoji  $label"
                isCheckable = true
                setOnCheckedChangeListener { _, checked -> if (checked) selected = value }
            }
            chipGroup.addView(chip)
        }
        view.findViewById<Button>(R.id.btnContinue).setOnClickListener {
            // No avancem si l'usuari no ha seleccionat cap opció
            if (selected.isEmpty()) return@setOnClickListener
            viewModel.updateGoal(selected)
            goNext()
        }
        return view
    }
}

// ─────────────────────────────────────────────
// STEP 3 — Experience
// ─────────────────────────────────────────────
class StepExperienceFragment : BaseStepFragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_step_options, container, false)
        view.findViewById<TextView>(R.id.tvTitle).text = "Quant de temps portes entrenant?"
        view.findViewById<TextView>(R.id.tvSubtitle).text = "Adaptem la intensitat al teu nivell"

        // Definim els tres nivells d'experiència disponibles
        val options = listOf(
            Triple("🌱", "Principiant (0-1 anys)", "beginner"),
            Triple("⚡", "Intermedi (1-3 anys)", "intermediate"),
            Triple("🔱", "Avançat (+3 anys)", "advanced")
        )
        val chipGroup = view.findViewById<ChipGroup>(R.id.chipGroup)
        chipGroup.isSingleSelection = true
        var selected = ""
        options.forEach { (emoji, label, value) ->
            val chip = Chip(requireContext()).apply {
                text = "$emoji  $label"
                isCheckable = true
                setOnCheckedChangeListener { _, checked -> if (checked) selected = value }
            }
            chipGroup.addView(chip)
        }
        view.findViewById<Button>(R.id.btnContinue).setOnClickListener {
            if (selected.isEmpty()) return@setOnClickListener
            viewModel.updateExperience(selected)
            goNext()
        }
        return view
    }
}

// ─────────────────────────────────────────────
// STEP 4 — Training Mode
// ─────────────────────────────────────────────
class StepTrainingModeFragment : BaseStepFragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_step_options, container, false)
        view.findViewById<TextView>(R.id.tvTitle).text = "Com prefereixes entrenar?"
        view.findViewById<TextView>(R.id.tvSubtitle).text = "Tria el teu estil d'entrenament"

        // L'usuari pot triar entre crear els seus propis entrenaments o ser guiat per l'app
        val options = listOf(
            Triple("🗓️", "Creo els meus entrenaments", "self_guided"),
            Triple("🤖", "Vull que em guiïn", "guided")
        )
        val chipGroup = view.findViewById<ChipGroup>(R.id.chipGroup)
        chipGroup.isSingleSelection = true
        var selected = ""
        options.forEach { (emoji, label, value) ->
            val chip = Chip(requireContext()).apply {
                text = "$emoji  $label"
                isCheckable = true
                setOnCheckedChangeListener { _, checked -> if (checked) selected = value }
            }
            chipGroup.addView(chip)
        }
        view.findViewById<Button>(R.id.btnContinue).setOnClickListener {
            if (selected.isEmpty()) return@setOnClickListener
            viewModel.updateTrainingMode(selected)
            goNext()
        }
        return view
    }
}

// ─────────────────────────────────────────────
// STEP 5 — Frequency
// ─────────────────────────────────────────────
class StepFrequencyFragment : BaseStepFragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_step_frequency, container, false)
        // Valor inicial de dies per setmana
        var days = 3
        val tvDays = view.findViewById<TextView>(R.id.tvDaysValue)
        val seekBar = view.findViewById<SeekBar>(R.id.seekBarDays)
        tvDays.text = "$days dies/setmana"
        // El SeekBar permet triar entre 1 i 6 dies (max=5 perquè el valor mínim és 1)
        seekBar.max = 5
        seekBar.progress = 2
        seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar, progress: Int, fromUser: Boolean) {
                // Sumem 1 perquè el SeekBar comença a 0 però volem mínim 1 dia
                days = progress + 1
                tvDays.text = "$days dies/setmana"
            }
            override fun onStartTrackingTouch(sb: SeekBar) {}
            override fun onStopTrackingTouch(sb: SeekBar) {}
        })
        view.findViewById<Button>(R.id.btnContinue).setOnClickListener {
            // Guardem els dies per setmana al ViewModel i avancem al següent pas
            viewModel.updateDaysPerWeek(days)
            goNext()
        }
        return view
    }
}

// ─────────────────────────────────────────────
// STEP 6 — Duration
// ─────────────────────────────────────────────
class StepDurationFragment : BaseStepFragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_step_options, container, false)
        view.findViewById<TextView>(R.id.tvTitle).text = "Quant duren els teus entrenaments?"
        view.findViewById<TextView>(R.id.tvSubtitle).text = "Optimitzem el volum al teu temps disponible"

        // Tres opcions de durada per adaptar el volum d'entrenament al temps disponible
        val options = listOf(
            Triple("⚡", "40 minuts — Ràpid i eficaç", "40min"),
            Triple("⏱️", "1 hora — Equilibrat", "60min"),
            Triple("💪", "1h 20 min — Intensiu", "80min")
        )
        val chipGroup = view.findViewById<ChipGroup>(R.id.chipGroup)
        chipGroup.isSingleSelection = true
        var selected = ""
        options.forEach { (emoji, label, value) ->
            val chip = Chip(requireContext()).apply {
                text = "$emoji  $label"
                isCheckable = true
                setOnCheckedChangeListener { _, checked -> if (checked) selected = value }
            }
            chipGroup.addView(chip)
        }
        view.findViewById<Button>(R.id.btnContinue).setOnClickListener {
            if (selected.isEmpty()) return@setOnClickListener
            viewModel.updateDuration(selected)
            goNext()
        }
        return view
    }
}

// ─────────────────────────────────────────────
// STEP 7 — Muscle Group Focus
// ─────────────────────────────────────────────
class StepMuscleGroupFragment : BaseStepFragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_step_options, container, false)
        view.findViewById<TextView>(R.id.tvTitle).text = "En quin grup muscular vols centrar-te?"
        view.findViewById<TextView>(R.id.tvSubtitle).text = "Pots canviar-ho en qualsevol moment"

        // Cinc opcions de focus muscular per personalitzar l'estructura del programa
        val options = listOf(
            Triple("⚖️", "Programa equilibrat", "full_body"),
            Triple("💪", "Tren superior", "upper"),
            Triple("🦵", "Tren inferior", "lower"),
            Triple("🔄", "Push / Pull / Legs", "push_pull_legs"),
            Triple("❤️", "Cardio + Funcional", "cardio")
        )
        val chipGroup = view.findViewById<ChipGroup>(R.id.chipGroup)
        chipGroup.isSingleSelection = true
        var selected = ""
        options.forEach { (emoji, label, value) ->
            val chip = Chip(requireContext()).apply {
                text = "$emoji  $label"
                isCheckable = true
                setOnCheckedChangeListener { _, checked -> if (checked) selected = value }
            }
            chipGroup.addView(chip)
        }
        view.findViewById<Button>(R.id.btnContinue).setOnClickListener {
            if (selected.isEmpty()) return@setOnClickListener
            viewModel.updateMuscleGroup(selected)
            goNext()
        }
        return view
    }
}

// ─────────────────────────────────────────────
// STEP 8 — Gym Type
// ─────────────────────────────────────────────
class StepGymTypeFragment : BaseStepFragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_step_options, container, false)
        view.findViewById<TextView>(R.id.tvTitle).text = "On entrenes?"
        view.findViewById<TextView>(R.id.tvSubtitle).text = "Adaptem els exercicis al teu equipament"

        // Tres tipus de lloc d'entrenament per adaptar els exercicis disponibles
        val options = listOf(
            Triple("🏢", "Gimnàs gran / comercial", "commercial"),
            Triple("🏠", "Garatge / gimnàs privat", "garage"),
            Triple("🛋️", "A casa (sense màquines)", "home")
        )
        val chipGroup = view.findViewById<ChipGroup>(R.id.chipGroup)
        chipGroup.isSingleSelection = true
        var selected = ""
        options.forEach { (emoji, label, value) ->
            val chip = Chip(requireContext()).apply {
                text = "$emoji  $label"
                isCheckable = true
                setOnCheckedChangeListener { _, checked -> if (checked) selected = value }
            }
            chipGroup.addView(chip)
        }
        view.findViewById<Button>(R.id.btnContinue).setOnClickListener {
            if (selected.isEmpty()) return@setOnClickListener
            viewModel.updateGymType(selected)
            goNext()
        }
        return view
    }
}

// ─────────────────────────────────────────────
// STEP 9 — Equip
// ─────────────────────────────────────────────
class StepEquipmentFragment : BaseStepFragment() {

    // Llista completa de tot l'equipament disponible per seleccionar
    private val allEquipment = listOf(
        "Barra olímpica", "Mancuernes", "Màquina de polees", "Press de banca",
        "Màquina de pectoral", "Màquina de remo", "Màquina de dorsals (lat pulldown)",
        "Sentadilla guiada (Smith)", "Premsa de cames", "Màquina de quadríceps",
        "Màquina de femoral", "Hip Thrust", "Extensió de lumbars",
        "Màquina de bíceps (predicador)", "Màquina de tríceps",
        "Màquina de coll (trapezi)", "Màquina d'espatlles (side lateral)",
        "Màquina de gemells", "TRX / Suspensió", "Kettlebells",
        "Goma elàstica", "Barra de dominades", "Rodeta abdominal",
        "Bicicleta estàtica", "Cinta de córrer", "Ellíptica", "Corda de saltar",
        "Banc pla", "Banc inclinat", "Banc declinat"
    )
    // Llista mutable que anirà guardant l'equipament que l'usuari va seleccionant
    private val selected = mutableListOf<String>()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_step_equipment, container, false)

        val chipGroup = view.findViewById<ChipGroup>(R.id.chipGroupEquipment)
        // Creem un Chip per cada element d'equipament i gestionem la selecció múltiple
        allEquipment.forEach { item ->
            val chip = Chip(requireContext()).apply {
                text = item
                isCheckable = true
                setOnCheckedChangeListener { _, checked ->
                    // Afegim o traiem l'element de la llista de seleccionats segons si es marca o desmarca
                    if (checked) selected.add(item) else selected.remove(item)
                }
            }
            chipGroup.addView(chip)
        }

        // Botó per seleccionar tot l'equipament d'una vegada
        view.findViewById<Button>(R.id.btnSelectAll).setOnClickListener {
            selected.clear()
            selected.addAll(allEquipment)
            // Marquem visualment tots els chips com a seleccionats
            for (i in 0 until chipGroup.childCount) {
                (chipGroup.getChildAt(i) as? Chip)?.isChecked = true
            }
        }

        view.findViewById<Button>(R.id.btnContinue).setOnClickListener {
            // Guardem la llista d'equipament seleccionat al ViewModel i finalitzem l'onboarding
            viewModel.updateEquipment(selected.toList())
            goNext()
        }
        return view
    }
}