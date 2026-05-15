package com.fittrack.app.ui.onboarding

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.fittrack.app.databinding.ActivityProgramLoadingBinding
import com.fittrack.app.viewmodel.OnboardingViewModel

class ProgramLoadingActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProgramLoadingBinding
    private val viewModel: OnboardingViewModel by viewModels()

    private val messages = listOf(
        "Analitzant les teves dades...",
        "Calculant sobrecàrrega progressiva...",
        "Adaptant exercicis al teu nivell...",
        "Organitzant dies d'entrenament...",
        "Afegint ciència al teu pla...",
        "Programa llest! 🚀"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProgramLoadingBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Recuperar el profile que ve passat per Intent des de OnboardingActivity
        @Suppress("DEPRECATION")
        val profile = intent.getSerializableExtra("profile")
                as? com.fittrack.app.data.models.UserProfile

        if (profile != null) {
            viewModel.updateUsername(profile.username)
            viewModel.updateBirthDate(profile.birthDate)
            viewModel.updateWeight(profile.weightKg)
            viewModel.updateHeight(profile.heightCm)
            viewModel.updateGoal(profile.goal)
            viewModel.updateExperience(profile.experience)
            viewModel.updateTrainingMode(profile.trainingMode)
            viewModel.updateDaysPerWeek(profile.daysPerWeek)
            viewModel.updateDuration(profile.sessionDuration)
            viewModel.updateMuscleGroup(profile.muscleGroupFocus)
            viewModel.updateGymType(profile.gymType)
            viewModel.updateEquipment(profile.equipment)

            // Guardar el perfil complet a Firebase (pla "free" per defecte;
            // PaywallActivity/DiscoveryActivity l'actualitzarà amb el pla real)
            viewModel.saveProfileToFirebase(plan = "free")
        }

        animateAndNavigate()
    }

    private fun animateAndNavigate() {
        val handler = Handler(Looper.getMainLooper())
        var index = 0

        val runnable = object : Runnable {
            override fun run() {
                if (index < messages.size) {
                    binding.tvLoadingMessage.text = messages[index]
                    index++
                    handler.postDelayed(this, 600)
                } else {
                    val program = viewModel.buildProgram()
                    val intent = Intent(this@ProgramLoadingActivity, ProgramResultActivity::class.java)
                    intent.putExtra("program", program)
                    startActivity(intent)
                    finish()
                }
            }
        }
        handler.post(runnable)
    }
}
