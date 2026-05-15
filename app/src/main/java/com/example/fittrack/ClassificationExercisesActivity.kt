package com.fittrack.app.ui.home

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
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.fittrack.app.R
import com.fittrack.app.data.models.Exercise
import com.fittrack.app.data.models.ExerciseDatabase
import com.fittrack.app.databinding.ActivityClassificationExercisesBinding

class ClassificationExercisesActivity : AppCompatActivity() {

    private lateinit var binding: ActivityClassificationExercisesBinding
    private lateinit var adapter: ClassificationAdapter
    // Agafem tots els exercicis de la base de dades i els ordenem alfabèticament
    private val allExercises = ExerciseDatabase.all.sortedBy { it.name }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityClassificationExercisesBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.btnBack.setOnClickListener { finish() }

        adapter = ClassificationAdapter(allExercises.toMutableList())
        binding.rvExercises.layoutManager = LinearLayoutManager(this)
        binding.rvExercises.adapter = adapter

        // TextWatcher escolta cada cop que l'usuari escriu al camp de cerca
        // i filtra la llista per nom o grup muscular en temps real
        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                val q = s.toString().trim().lowercase()
                val filtered = if (q.isEmpty()) allExercises
                else allExercises.filter { it.name.lowercase().contains(q) || it.muscle.lowercase().contains(q) }
                adapter.updateList(filtered)
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })
    }
}

class ClassificationAdapter(
    private val items: MutableList<Exercise>
) : RecyclerView.Adapter<ClassificationAdapter.VH>() {

    // Substituïm la llista sencera i notifiquem al RecyclerView perquè es repinti
    fun updateList(list: List<Exercise>) { items.clear(); items.addAll(list); notifyDataSetChanged() }

    inner class VH(val view: View) : RecyclerView.ViewHolder(view)

    // Creem cada fila de la llista per codi (sense XML), construint els views manualment
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val dp = parent.context.resources.displayMetrics.density
        // Contenidor horitzontal per a cada fila: avatar | nom+múscul | fletxa
        val row = LinearLayout(parent.context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity     = Gravity.CENTER_VERTICAL
            setPadding((16 * dp).toInt(), (12 * dp).toInt(), (16 * dp).toInt(), (12 * dp).toInt())
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        // Cercle amb la inicial de l'exercici
        val tvAvatar = TextView(parent.context).apply {
            val size = (44 * dp).toInt()
            layoutParams = LinearLayout.LayoutParams(size, size).apply { marginEnd = (14 * dp).toInt() }
            gravity = Gravity.CENTER; textSize = 18f
            setTextColor(Color.WHITE); setTypeface(null, Typeface.BOLD)
            setBackgroundResource(R.drawable.bg_avatar)
        }
        // Columna vertical amb el nom i el múscul de l'exercici
        val info = LinearLayout(parent.context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val tvName = TextView(parent.context).apply {
            textSize = 15f; setTextColor(parent.context.getColor(R.color.ft_text)); setTypeface(null, Typeface.BOLD)
        }
        val tvMuscle = TextView(parent.context).apply {
            textSize = 13f; setTextColor(parent.context.getColor(R.color.ft_muted))
        }
        // Fletxa decorativa a la dreta de cada fila
        val tvChevron = TextView(parent.context).apply {
            text = "›"; textSize = 22f; setTextColor(parent.context.getColor(R.color.ft_muted))
        }
        info.addView(tvName); info.addView(tvMuscle)
        row.addView(tvAvatar); row.addView(info); row.addView(tvChevron)
        return VH(row)
    }

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val ex = items[position]
        val row = holder.view as LinearLayout
        // Posem la inicial del nom a l'avatar
        (row.getChildAt(0) as TextView).text = ex.name.firstOrNull()?.uppercaseChar()?.toString() ?: "E"
        val info = row.getChildAt(1) as LinearLayout
        (info.getChildAt(0) as TextView).text = ex.name
        (info.getChildAt(1) as TextView).text = ex.muscle
        // Files alternes amb colors diferents per facilitar la lectura
        row.setBackgroundColor(
            if (position % 2 == 0) holder.view.context.getColor(R.color.ft_bg)
            else holder.view.context.getColor(R.color.ft_card)
        )
    }
}