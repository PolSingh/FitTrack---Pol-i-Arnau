package com.fittrack.app.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.fittrack.app.R
import com.fittrack.app.databinding.ActivityExploreBinding

data class ExploreProgram(
    val emoji: String,
    val name: String,
    val level: String,
    val routines: Int,
    val goal: String
)

class ExploreActivity : AppCompatActivity() {

    private lateinit var binding: ActivityExploreBinding

    private val programs = listOf(
        ExploreProgram("🏠", "En casa", "Principiant", 3, "full_body"),
        ExploreProgram("✈️", "Viatjar", "Principiant", 3, "full_body"),
        ExploreProgram("💪", "Mancuernes", "Intermedi", 4, "muscle"),
        ExploreProgram("🎽", "Banda", "Principiant", 3, "fat_loss"),
        ExploreProgram("❤️", "Cardio i HIIT", "Tots", 5, "fat_loss"),
        ExploreProgram("🏢", "Gimnàs", "Intermedi", 5, "muscle"),
        ExploreProgram("🧘", "Pes corporal", "Principiant", 4, "full_body"),
        ExploreProgram("🔗", "Banda de suspensió", "Avançat", 3, "strength"),
        ExploreProgram("🏋️", "Push Pull Legs", "Intermedi", 3, "muscle"),
        ExploreProgram("🔥", "Full Body", "Principiant", 3, "full_body"),
        ExploreProgram("⚡", "Força Màxima", "Avançat", 4, "strength"),
        ExploreProgram("🎯", "Definició", "Intermedi", 4, "fat_loss")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityExploreBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBack.setOnClickListener { finish() }

        binding.rvPrograms.layoutManager = androidx.recyclerview.widget.LinearLayoutManager(this)
        binding.rvPrograms.adapter = ExploreProgramAdapter(programs)
    }
}

class ExploreProgramAdapter(private val items: List<ExploreProgram>) :
    RecyclerView.Adapter<ExploreProgramAdapter.VH>() {

    inner class VH(val view: View) : RecyclerView.ViewHolder(view)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_explore_program, parent, false)
        return VH(v)
    }

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val p = items[position]
        
        // Simular la imatge amb text (com PUSH PULL LEGS)
        val imageText = p.name.split(" ").take(3).joinToString("\n").uppercase()
        holder.view.findViewById<TextView>(R.id.tvProgramImageText).text = imageText
        
        holder.view.findViewById<TextView>(R.id.tvProgramName).text = "${p.level} ${p.name}"
        holder.view.findViewById<TextView>(R.id.tvRoutines).text = "${p.routines} rutines"
        
        holder.view.setOnClickListener {
            val intent = android.content.Intent(holder.view.context, ProgramDetailActivity::class.java)
            intent.putExtra("programName", p.name)
            intent.putExtra("programLevel", p.level)
            intent.putExtra("programGoal", p.goal)
            intent.putExtra("programRoutines", p.routines)
            holder.view.context.startActivity(intent)
        }
    }
}
