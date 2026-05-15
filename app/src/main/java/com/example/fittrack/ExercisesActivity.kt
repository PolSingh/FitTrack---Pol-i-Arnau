package com.fittrack.app.ui.home

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.fittrack.app.R
import com.fittrack.app.data.models.Exercise
import com.fittrack.app.data.models.ExerciseDatabase
import com.fittrack.app.databinding.ActivityExercisesBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class ExercisesActivity : AppCompatActivity() {

    private lateinit var binding: ActivityExercisesBinding
    // Instància de la base de dades Firestore per guardar i llegir dades
    private val db   = FirebaseFirestore.getInstance()
    // Instància d'autenticació de Firebase per saber qui és l'usuari actual
    private val auth = FirebaseAuth.getInstance()

    // Filtre d'equipament seleccionat, cadena buida vol dir que no hi ha filtre
    private var selectedEquipment = ""  // "" = tots
    // Filtre de grup muscular seleccionat, cadena buida vol dir que no hi ha filtre
    private var selectedMuscle    = ""  // "" = tots
    // Llista que guarda els exercicis fets recentment per l'usuari
    private var recentExercises   = mutableListOf<Exercise>()
    // Text que l'usuari ha escrit al camp de cerca
    private var query             = ""

    private lateinit var adapter: ExercisesAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityExercisesBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Quan es prem el botó de tornar enrere tanquem l'activitat
        binding.btnBack.setOnClickListener { finish() }
        // Botó per crear un exercici nou, de moment només mostra un missatge temporal
        binding.btnCreate.setOnClickListener {
            android.widget.Toast.makeText(this, "Crear exercici — aviat!", android.widget.Toast.LENGTH_SHORT).show()
        }

        binding.rvExercises.layoutManager = LinearLayoutManager(this)
        // Creem l'adapter i definim que quan es clica un exercici s'obre el seu detall
        adapter = ExercisesAdapter { ex ->
            val i = Intent(this, ExerciseDetailActivity::class.java)
            i.putExtra("exercise", ex)
            startActivity(i)
        }
        binding.rvExercises.adapter = adapter

        // Cerca: cada cop que l'usuari escriu, actualitzem la variable query i refresquem la llista
        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { query = s.toString().trim(); refreshList() }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })

        // Filtre d'equipament: mostrem un diàleg amb les opcions disponibles
        binding.btnFilterEquipment.setOnClickListener {
            val opts = ExerciseDatabase.equipment.toTypedArray()
            AlertDialog.Builder(this, R.style.FitTrackDialog)
                .setTitle("Filtra per equipament")
                .setItems(opts) { _, i ->
                    // Si es tria la primera opció (índex 0) traiem el filtre, si no el posem
                    selectedEquipment = if (i == 0) "" else opts[i]
                    binding.btnFilterEquipment.text = if (selectedEquipment.isEmpty()) "Tot l'Equipament" else selectedEquipment
                    refreshList()
                }.show()
        }
        // Filtre de múscul: igual que l'equipament però per grup muscular
        binding.btnFilterMuscle.setOnClickListener {
            val opts = ExerciseDatabase.muscles.toTypedArray()
            AlertDialog.Builder(this, R.style.FitTrackDialog)
                .setTitle("Filtra per múscul")
                .setItems(opts) { _, i ->
                    // Si es tria la primera opció traiem el filtre
                    selectedMuscle = if (i == 0) "" else opts[i]
                    binding.btnFilterMuscle.text = if (selectedMuscle.isEmpty()) "Tots els Músculs" else selectedMuscle
                    refreshList()
                }.show()
        }

        // Carreguem els exercicis recents de Firestore quan s'inicia l'activitat
        loadRecentExercises()
    }

    private fun loadRecentExercises() {
        // Comprovem que l'usuari estigui autenticat, si no refresquem la llista buida i sortim
        val uid = auth.currentUser?.uid ?: run { refreshList(); return }
        // Agafem els últims 10 entrenaments de l'usuari ordenats del més recent al més antic
        db.collection("workouts").whereEqualTo("userId", uid)
            .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(10)
            .get()
            .addOnSuccessListener { docs ->
                val seen = mutableSetOf<String>()
                recentExercises.clear()
                // Recorrem cada document (entrenament) i els seus exercicis
                docs.documents.forEach { doc ->
                    val exs = doc.get("exercises") as? List<*> ?: return@forEach
                    exs.filterIsInstance<Map<*, *>>().forEach { ex ->
                        val name = ex["name"] as? String ?: return@forEach
                        val muscle = ex["muscle"] as? String ?: ""
                        // Afegim l'exercici si no l'hem vist ja i no tenim 5 recents encara
                        if (seen.add(name) && recentExercises.size < 5) {
                            // Busquem l'exercici a la base de dades local, si no existeix el creem manualment
                            val found = ExerciseDatabase.all.firstOrNull { it.name == name }
                                ?: Exercise("0", name, muscle, "")
                            recentExercises.add(found)
                        }
                    }
                }
                refreshList()
            }
            // Si hi ha un error carregant les dades, refresquem igualment amb el que tenim
            .addOnFailureListener { refreshList() }
    }

    private fun refreshList() {
        // Filtrem tots els exercicis aplicant els tres filtres alhora: equipament, múscul i cerca de text
        val all = ExerciseDatabase.all.filter { ex ->
            (selectedEquipment.isEmpty() || ex.equipment == selectedEquipment) &&
            (selectedMuscle.isEmpty() || ex.muscle == selectedMuscle) &&
            (query.isEmpty() || ex.name.contains(query, ignoreCase = true) || ex.muscle.contains(query, ignoreCase = true))
        }.sortedBy { it.name }

        // Filtrem també els exercicis recents amb els mateixos criteris
        val recent = recentExercises.filter { ex ->
            (selectedEquipment.isEmpty() || ex.equipment == selectedEquipment) &&
            (selectedMuscle.isEmpty() || ex.muscle == selectedMuscle) &&
            (query.isEmpty() || ex.name.contains(query, ignoreCase = true) || ex.muscle.contains(query, ignoreCase = true))
        }

        // Passem les dues llistes a l'adapter perquè actualitzi la vista
        adapter.setData(recent, all)
    }
}

// ─── Adapter ────────────────────────────────────────────────────────────────

// Constants per identificar els dos tipus de files que pot tenir la llista
private const val TYPE_HEADER   = 0
private const val TYPE_EXERCISE = 1

class ExercisesAdapter(
    private val onClick: (Exercise) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    // La llista pot contenir Strings (capçaleres) o Exercicis barrejats
    private val items = mutableListOf<Any>()   // String (header) | Exercise

    fun setData(recent: List<Exercise>, all: List<Exercise>) {
        items.clear()
        // Si hi ha exercicis recents, afegim primer la capçalera i després els exercicis
        if (recent.isNotEmpty()) {
            items.add("Exercicis Recents")
            items.addAll(recent)
        }
        // Afegim la capçalera de tots els exercicis i la llista completa
        items.add("Tots els Exercicis")
        items.addAll(all)
        notifyDataSetChanged()
    }

    // Diem al RecyclerView quin tipus de vista ha de crear segons si l'element és String o Exercise
    override fun getItemViewType(position: Int) =
        if (items[position] is String) TYPE_HEADER else TYPE_EXERCISE

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        // Convertim dp a píxels per poder posar mides correctes en qualsevol pantalla
        val dp = parent.context.resources.displayMetrics.density
        return if (viewType == TYPE_HEADER) {
            // Per a les capçaleres creem un TextView simple amb estil de text petit i apagat
            val tv = TextView(parent.context).apply {
                setPadding((16 * dp).toInt(), (16 * dp).toInt(), (16 * dp).toInt(), (8 * dp).toInt())
                textSize = 13f; setTextColor(parent.context.getColor(R.color.ft_muted))
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            }
            object : RecyclerView.ViewHolder(tv) {}
        } else {
            // Per a cada exercici creem una fila horitzontal amb avatar, info i fletxa
            val row = LinearLayout(parent.context).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding((16 * dp).toInt(), (12 * dp).toInt(), (16 * dp).toInt(), (12 * dp).toInt())
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                isClickable = true; isFocusable = true
                // Posem el fons amb efecte de clic (ripple) del tema de l'aplicació
                val outValue = android.util.TypedValue()
                parent.context.theme.resolveAttribute(android.R.attr.selectableItemBackground, outValue, true)
                setBackgroundResource(outValue.resourceId)
            }
            // Cercle de color amb la inicial del nom de l'exercici
            val tvAvatar = TextView(parent.context).apply {
                val size = (44 * dp).toInt()
                layoutParams = LinearLayout.LayoutParams(size, size).apply { marginEnd = (14 * dp).toInt() }
                gravity = Gravity.CENTER; textSize = 18f
                setTextColor(Color.WHITE); setTypeface(null, Typeface.BOLD)
                setBackgroundResource(R.drawable.bg_avatar)
            }
            // Columna vertical que conté el nom i el múscul de l'exercici
            val info = LinearLayout(parent.context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            // TextView per al nom de l'exercici en negreta
            val tvName   = TextView(parent.context).apply { textSize = 15f; setTextColor(parent.context.getColor(R.color.ft_text)); setTypeface(null, Typeface.BOLD) }
            // TextView per al grup muscular en color apagat
            val tvMuscle = TextView(parent.context).apply { textSize = 13f; setTextColor(parent.context.getColor(R.color.ft_muted)) }
            // Fletxa de navegació a la dreta de la fila
            val tvChev   = TextView(parent.context).apply { text = "›"; textSize = 22f; setTextColor(parent.context.getColor(R.color.ft_muted)) }
            info.addView(tvName); info.addView(tvMuscle)
            row.addView(tvAvatar); row.addView(info); row.addView(tvChev)
            object : RecyclerView.ViewHolder(row) {}
        }
    }

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val dp = holder.itemView.context.resources.displayMetrics.density
        when (val item = items[position]) {
            // Si és una capçalera simplement posem el text al TextView
            is String   -> (holder.itemView as TextView).text = item
            is Exercise -> {
                val row = holder.itemView as LinearLayout
                // Posem la inicial del nom de l'exercici en majúscula a l'avatar
                (row.getChildAt(0) as TextView).text = item.name.firstOrNull()?.uppercaseChar()?.toString() ?: "E"
                val info = row.getChildAt(1) as LinearLayout
                // Omplim el nom i el múscul de l'exercici
                (info.getChildAt(0) as TextView).text = item.name
                (info.getChildAt(1) as TextView).text = item.muscle
                // Quan es fa clic cridem la funció que obre el detall de l'exercici
                row.setOnClickListener { onClick(item) }
                // Divider subtil
                val prev = if (position > 0) items[position - 1] else null
                row.setPadding((16 * dp).toInt(), (12 * dp).toInt(), (16 * dp).toInt(), (12 * dp).toInt())
            }
        }
    }
}