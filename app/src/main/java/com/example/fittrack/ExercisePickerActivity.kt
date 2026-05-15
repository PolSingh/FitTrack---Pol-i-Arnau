package com.fittrack.app.ui.home

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.fittrack.app.R
import com.fittrack.app.data.models.Exercise
import com.fittrack.app.data.models.ExerciseDatabase
import com.fittrack.app.databinding.ActivityExercisePickerBinding

class ExercisePickerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityExercisePickerBinding
    private lateinit var adapter: ExercisePickerAdapter
    // Filtres actuals seleccionats per l'usuari
    private var selectedMuscle = "Tots els músculs"
    private var selectedEquipment = "Tot Equipament"
    private var searchQuery = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityExercisePickerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnCancel.setOnClickListener { finish() }

        setupRecyclerView()
        setupSearch()
        setupFilters()
        updateList()
    }

    private fun setupRecyclerView() {
        // Quan l'usuari tria un exercici, el retornem a l'Activity anterior via Intent
        adapter = ExercisePickerAdapter { exercise ->
            val result = Intent()
            result.putExtra("exercise", exercise)
            setResult(Activity.RESULT_OK, result)
            finish()
        }
        binding.rvExercises.layoutManager = LinearLayoutManager(this)
        binding.rvExercises.adapter = adapter
    }

    private fun setupSearch() {
        // Actualitzem la llista cada cop que l'usuari escriu al camp de cerca
        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                searchQuery = s.toString()
                updateList()
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })
    }

    private fun setupFilters() {
        binding.btnFilterMuscle.setOnClickListener {
            showMuscleFilter()
        }
        binding.btnFilterEquipment.setOnClickListener {
            showEquipmentFilter()
        }
    }

    // Mostrem un diàleg amb tots els grups musculars disponibles per filtrar
    private fun showMuscleFilter() {
        val muscles = ExerciseDatabase.muscles
        val builder = android.app.AlertDialog.Builder(this, R.style.FitTrackDialog)
        builder.setTitle("Grup muscular")
        builder.setItems(muscles.toTypedArray()) { _, which ->
            selectedMuscle = muscles[which]
            binding.btnFilterMuscle.text = selectedMuscle
            updateList()
        }
        builder.show()
    }

    // Mostrem un diàleg amb tots els tipus d'equipament disponibles per filtrar
    private fun showEquipmentFilter() {
        val equipments = ExerciseDatabase.equipment
        val builder = android.app.AlertDialog.Builder(this, R.style.FitTrackDialog)
        builder.setTitle("Equipament")
        builder.setItems(equipments.toTypedArray()) { _, which ->
            selectedEquipment = equipments[which]
            binding.btnFilterEquipment.text = selectedEquipment
            updateList()
        }
        builder.show()
    }

    // Aplica els tres filtres alhora: cerca de text, grup muscular i equipament
    private fun updateList() {
        val filtered = ExerciseDatabase.all.filter { ex ->
            val matchSearch = searchQuery.isEmpty() || ex.name.contains(searchQuery, ignoreCase = true)
            val matchMuscle = selectedMuscle == "Tots els músculs" || ex.muscle == selectedMuscle
            val matchEquip = selectedEquipment == "Tot Equipament" || ex.equipment == selectedEquipment
            matchSearch && matchMuscle && matchEquip
        }
        adapter.submitList(filtered)
    }
}

class ExercisePickerAdapter(
    private val onSelect: (Exercise) -> Unit
) : RecyclerView.Adapter<ExercisePickerAdapter.VH>() {

    private var items = listOf<Exercise>()

    // Substituïm la llista sencera i notifiquem al RecyclerView
    fun submitList(list: List<Exercise>) {
        items = list
        notifyDataSetChanged()
    }

    inner class VH(val view: View) : RecyclerView.ViewHolder(view)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_exercise_picker, parent, false)
        return VH(v)
    }

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val ex = items[position]
        holder.view.findViewById<TextView>(R.id.tvExName).text = ex.name
        holder.view.findViewById<TextView>(R.id.tvExMuscle).text = ex.muscle
        // Mostrem la inicial del nom com a avatar
        holder.view.findViewById<TextView>(R.id.tvExAvatar).text = ex.name.first().toString()
        // Quan es fa clic retornem l'exercici seleccionat a l'Activity anterior
        holder.view.setOnClickListener { onSelect(ex) }
    }
}