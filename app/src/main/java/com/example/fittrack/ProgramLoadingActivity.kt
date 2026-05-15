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

    // Variable per al view binding que ens permet accedir als elements del layout
    private lateinit var binding: ActivityProgramLoadingBinding
    // Obtenim el ViewModel compartit per poder accedir al perfil i construir el programa
    private val viewModel: OnboardingViewModel by viewModels()

    // Llista de missatges que es van mostrant mentre es "genera" el programa d'entrenament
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
        // Inflem el layout amb el view binding i el posem com a vista principal
        binding = ActivityProgramLoadingBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Recuperar el profile que ve passat per Intent des de OnboardingActivity
        // Suprimim el warning de mètode deprecated perquè el necessitem per compatibilitat
        @Suppress("DEPRECATION")
        val profile = intent.getSerializableExtra("profile")
                as? com.fittrack.app.data.models.UserProfile

        // Si hem rebut un perfil correctament actualitzem el ViewModel amb totes les dades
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

        // Iniciem l'animació de missatges i la navegació a la pantalla de resultats
        animateAndNavigate()
    }

    // Funció que mostra els missatges de càrrega un per un i navega al resultat quan acaba
    private fun animateAndNavigate() {
        // Creem un Handler vinculat al fil principal per poder actualitzar la UI
        val handler = Handler(Looper.getMainLooper())
        // Índex que indica quin missatge de la llista s'ha de mostrar a continuació
        var index = 0

        // Creem un Runnable que s'executa repetidament fins que s'han mostrat tots els missatges
        val runnable = object : Runnable {
            override fun run() {
                if (index < messages.size) {
                    // Mostrem el missatge actual i incrementem l'índex per al proper
                    binding.tvLoadingMessage.text = messages[index]
                    index++
                    // Tornem a executar el Runnable després de 600 mil·lisegons
                    handler.postDelayed(this, 600)
                } else {
                    // Quan s'han mostrat tots els missatges generem el programa d'entrenament
                    val program = viewModel.buildProgram()
                    // Naveguem a ProgramResultActivity passant el programa generat per Intent
                    val intent = Intent(this@ProgramLoadingActivity, ProgramResultActivity::class.java)
                    intent.putExtra("program", program)
                    startActivity(intent)
                    // Tanquem aquesta activitat per no poder tornar-hi amb el botó de retrocés
                    finish()
                }
            }
        }
        // Executem el Runnable per primera vegada immediatament
        handler.post(runnable)
    }
}