package com.fittrack.app.ui.home.fragments

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import com.fittrack.app.R
import com.fittrack.app.databinding.FragmentTrainingBinding
import com.fittrack.app.ui.home.ActiveWorkoutActivity
import com.fittrack.app.ui.home.CreateRoutineActivity
import com.fittrack.app.ui.home.ExploreActivity
import com.fittrack.app.ui.home.WorkoutManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class TrainingFragment : Fragment() {

    private var _binding: FragmentTrainingBinding? = null
    private val binding get() = _binding!!
    private val db   = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    // Handler per actualitzar la mini barra cada segon
    private val miniHandler  = Handler(Looper.getMainLooper())
    private val miniTicker   = object : Runnable {
        override fun run() {
            updateMiniBar()
            miniHandler.postDelayed(this, 1000)
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentTrainingBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Comprova si hi ha entrenament actiu i si no en inicia un de buit
        binding.btnStartEmpty.setOnClickListener {
            checkActiveAndStart {
                (requireActivity() as? com.fittrack.app.ui.home.HomeActivity)?.showAdThen {
                    startActivity(Intent(requireContext(), ActiveWorkoutActivity::class.java))
                } ?: startActivity(Intent(requireContext(), ActiveWorkoutActivity::class.java))
            }
        }
        binding.btnNewRoutine.setOnClickListener {
            (requireActivity() as? com.fittrack.app.ui.home.HomeActivity)?.showAdThen {
                startActivity(Intent(requireContext(), CreateRoutineActivity::class.java))
            } ?: startActivity(Intent(requireContext(), CreateRoutineActivity::class.java))
        }
        binding.btnExplore.setOnClickListener {
            startActivity(Intent(requireContext(), ExploreActivity::class.java))
        }

        loadMyRoutines()

        // Mini barra d'entrenament actiu
        binding.btnExpandWorkout.setOnClickListener {
            startActivity(Intent(requireContext(), ActiveWorkoutActivity::class.java))
        }
        binding.miniWorkoutBar.setOnClickListener {
            startActivity(Intent(requireContext(), ActiveWorkoutActivity::class.java))
        }
        binding.btnDiscardMini.setOnClickListener {
            AlertDialog.Builder(requireContext(), R.style.FitTrackDialog)
                .setTitle("Descartar entrenament")
                .setMessage("Segur que vols descartar l'entrenament en curs?")
                .setPositiveButton("Descartar") { _, _ ->
                    WorkoutManager.discard()
                    updateMiniBar()
                }
                .setNegativeButton("Cancel·lar", null)
                .show()
        }
    }

    override fun onResume() {
        super.onResume()
        loadMyRoutines()
        updateMiniBar()
        // Només engeguem el ticker si hi ha un entrenament actiu
        if (WorkoutManager.isActive) miniHandler.post(miniTicker)
    }

    override fun onPause() {
        super.onPause()
        // Aturem el ticker per no consumir recursos en segon pla
        miniHandler.removeCallbacks(miniTicker)
    }

    private fun updateMiniBar() {
        if (!isAdded) return
        val active = WorkoutManager.isActive
        // Mostrem o amaguem la mini barra segons si hi ha entrenament actiu
        binding.miniWorkoutBar.visibility = if (active) View.VISIBLE else View.GONE
        if (active) {
            val elapsed = WorkoutManager.formatElapsed()
            binding.tvMiniWorkoutName.text = "Entrenament $elapsed"
            binding.tvMiniExerciseName.text = WorkoutManager.firstExerciseName()
        }
    }

    private fun loadMyRoutines() {
        val uid = auth.currentUser?.uid ?: return

        db.collection("routines")
            .whereEqualTo("userId", uid)
            .get()                              // Sense orderBy → no requereix índex
            .addOnSuccessListener { docs ->
                if (!isAdded) return@addOnSuccessListener
                if (docs.isEmpty) {
                    binding.tvRoutinesHeader.text = "Les meves rutines (0)"
                    binding.emptyRoutines.visibility = View.VISIBLE
                    binding.containerRoutines.visibility = View.GONE
                    binding.containerRoutines.removeAllViews()
                } else {
                    binding.tvRoutinesHeader.text = "Les meves rutines (${docs.size()})"
                    binding.emptyRoutines.visibility = View.GONE
                    binding.containerRoutines.visibility = View.VISIBLE
                    binding.containerRoutines.removeAllViews()

                    // Ordenem al client: la última creada primer
                    val sorted = docs.documents.sortedByDescending {
                        it.getLong("createdAt") ?: 0L
                    }

                    sorted.forEach { doc ->
                        val id        = doc.id
                        val name      = doc.getString("name") ?: "Rutina"
                        val exercises = (doc.get("exerciseNames") as? List<*>)?.joinToString(", ") ?: ""
                        addRoutineCard(uid, id, name, exercises)
                    }
                }
            }
            .addOnFailureListener { e ->
                if (isAdded) {
                    android.widget.Toast.makeText(
                        requireContext(), "Error carregant rutines: ${e.message}", android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            }
    }

    /** Infla una routine card i l'afegeix al contenidor */
    private fun addRoutineCard(uid: String, routineId: String, name: String, exercises: String) {
        val v = LayoutInflater.from(requireContext()).inflate(R.layout.item_routine_card, binding.containerRoutines, false)
        v.findViewById<TextView>(R.id.tvRoutineName).text      = name
        v.findViewById<TextView>(R.id.tvRoutineExercises).text = exercises

        v.findViewById<View>(R.id.btnStartRoutine).setOnClickListener {
            val intent = Intent(requireContext(), ActiveWorkoutActivity::class.java)
            intent.putExtra("routineId", routineId)
            intent.putExtra("routineName", name)
            // Comprovem si hi ha entrenament actiu abans d'iniciar la rutina
            checkActiveAndStart {
                (requireActivity() as? com.fittrack.app.ui.home.HomeActivity)?.showAdThen {
                    startActivity(intent)
                } ?: startActivity(intent)
            }
        }

        v.findViewById<View?>(R.id.btnShareRoutine)?.setOnClickListener {
            publishRoutineToFeed(uid, routineId, name, exercises)
        }

        binding.containerRoutines.addView(v)
    }

    private fun publishRoutineToFeed(uid: String, routineId: String, routineName: String, exercises: String) {
        db.collection("users").document(uid).get()
            .addOnSuccessListener { userDoc ->
                if (!isAdded) return@addOnSuccessListener
                val username = userDoc.getString("username")
                    ?: auth.currentUser?.email?.substringBefore("@") ?: "usuari"

                // Creem el mapa amb les dades de la publicació al feed
                val post = hashMapOf(
                    "userId"      to uid,
                    "username"    to username,
                    "workoutName" to routineName,
                    "duration"    to "—",
                    "volume"      to "—",
                    "records"     to 0,
                    "likes"       to 0,
                    "comments"    to 0,
                    "routineId"   to routineId,
                    "exercises"   to exercises,
                    "timestamp"   to System.currentTimeMillis()
                )

                db.collection("posts").add(post)
                    .addOnSuccessListener {
                        Toast.makeText(requireContext(), "Rutina publicada al feed!", Toast.LENGTH_SHORT).show()
                    }
                    .addOnFailureListener {
                        Toast.makeText(requireContext(), "Error publicant: ${it.message}", Toast.LENGTH_SHORT).show()
                    }
            }
    }

    /** Mostra un diàleg si ja hi ha un entrenament actiu */
    private fun checkActiveAndStart(action: () -> Unit) {
        if (WorkoutManager.isActive) {
            AlertDialog.Builder(requireContext(), R.style.FitTrackDialog)
                .setTitle("Entrenament en curs")
                .setMessage("Ja tens un entrenament actiu. Vols descartar-lo i iniciar-ne un de nou?")
                .setPositiveButton("Descartar i iniciar") { _, _ ->
                    WorkoutManager.discard()
                    action()
                }
                .setNegativeButton("Continuar l'actual") { _, _ ->
                    startActivity(Intent(requireContext(), ActiveWorkoutActivity::class.java))
                }
                .show()
        } else {
            action()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        // Alliberem el binding per evitar fuites de memòria
        _binding = null
    }
}