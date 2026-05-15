package com.fittrack.app.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.fittrack.app.R
import com.fittrack.app.databinding.ActivityMedidasBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.text.SimpleDateFormat
import java.util.*

class MedidasActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMedidasBinding
    // Instàncies de Firestore i FirebaseAuth per accedir a la base de dades i saber qui és l'usuari
    private val db   = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    // Llista de mesures guardades com a parells de (data formatada, pes en kg)
    private val entries = mutableListOf<Pair<String, Double>>() // (date, kg)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMedidasBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Quan es prem el botó de tornar enrere tanquem l'activitat
        binding.btnBack.setOnClickListener { finish() }
        // Quan es prem el botó d'afegir, mostrem el diàleg per introduir el pes
        binding.btnAddMeasure.setOnClickListener { showAddDialog() }

        // Carreguem les mesures de l'usuari en iniciar l'activitat
        loadMeasurements()
    }

    private fun loadMeasurements() {
        val uid = auth.currentUser?.uid ?: return
        // Obtenim les últimes 30 mesures de l'usuari ordenades de la més recent a la més antiga
        db.collection("measurements")
            .whereEqualTo("userId", uid)
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(30)
            .get()
            .addOnSuccessListener { docs ->
                entries.clear()
                // Format de data llegible per a l'usuari
                val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                docs.forEach { doc ->
                    val ts  = doc.getLong("timestamp") ?: 0L
                    val kg  = doc.getDouble("weightKg") ?: 0.0
                    // Convertim el timestamp en text de data formatada
                    val date = sdf.format(Date(ts))
                    entries.add(date to kg)
                }
                if (entries.isNotEmpty()) {
                    // Mostrem la mesura més recent a la capçalera de la pantalla
                    val latest = entries.first()
                    binding.tvCurrentWeight.text = "${latest.second} kg"
                    binding.tvCurrentDate.text   = latest.first
                }
                setupAdapter()
            }
    }

    private fun setupAdapter() {
        binding.rvMeasurements.layoutManager = LinearLayoutManager(this)
        // Creem un adapter anònim senzill per mostrar cada mesura a la llista
        binding.rvMeasurements.adapter = object : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
            inner class VH(v: View) : RecyclerView.ViewHolder(v)
            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
                // Inflem el layout de cada fila de mesura
                val v = LayoutInflater.from(parent.context).inflate(R.layout.item_measurement, parent, false)
                return VH(v)
            }
            override fun getItemCount() = entries.size
            override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
                // Omplim la data i el pes de cada fila de la llista
                holder.itemView.findViewById<TextView>(R.id.tvMeasureDate).text   = entries[position].first
                holder.itemView.findViewById<TextView>(R.id.tvMeasureWeight).text = "${entries[position].second} kg"
            }
        }
    }

    private fun showAddDialog() {
        // Inflem el layout del diàleg per afegir una nova mesura de pes
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_measure, null)
        val etWeight   = dialogView.findViewById<EditText>(R.id.etWeight)

        AlertDialog.Builder(this, R.style.FitTrackDialog)
            .setTitle("Afegir pes corporal")
            .setView(dialogView)
            .setPositiveButton("Guardar") { _, _ ->
                // Convertim el text introduït a Double i comprovem que sigui un valor vàlid
                val kg = etWeight.text.toString().toDoubleOrNull()
                if (kg == null || kg <= 0) {
                    Toast.makeText(this, "Introdueix un pes vàlid", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val uid = auth.currentUser?.uid ?: return@setPositiveButton
                // Creem el document amb l'ID de l'usuari, el pes i el moment actual
                val data = mapOf("userId" to uid, "weightKg" to kg, "timestamp" to System.currentTimeMillis())
                db.collection("measurements").add(data)
                    .addOnSuccessListener {
                        Toast.makeText(this, "Pes guardat ✓", Toast.LENGTH_SHORT).show()
                        // Recarreguem la llista per mostrar la nova mesura afegida
                        loadMeasurements()
                    }
            }
            .setNegativeButton("Cancel·lar", null)
            .show()
    }
}