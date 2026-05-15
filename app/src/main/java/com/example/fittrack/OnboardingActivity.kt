package com.fittrack.app.ui.onboarding

import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.fittrack.app.databinding.ActivityOnboardingBinding
import com.fittrack.app.ui.onboarding.steps.*
import com.fittrack.app.viewmodel.OnboardingViewModel

class OnboardingActivity : AppCompatActivity() {

    private lateinit var binding: ActivityOnboardingBinding
    // ViewModel compartit entre l'activitat i tots els fragments de l'onboarding
    val viewModel: OnboardingViewModel by viewModels()
    private lateinit var adapter: OnboardingPagerAdapter

    // Llista ordenada de tots els passos que componen l'onboarding de l'usuari
    val steps = listOf(
        StepPersonalDataFragment(),
        StepGoalFragment(),
        StepExperienceFragment(),
        StepTrainingModeFragment(),
        StepFrequencyFragment(),
        StepDurationFragment(),
        StepMuscleGroupFragment(),
        StepGymTypeFragment(),
        StepEquipmentFragment()
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityOnboardingBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Connectem l'adapter al ViewPager amb tots els passos de l'onboarding
        adapter = OnboardingPagerAdapter(this, steps)
        binding.viewPager.adapter = adapter
        // Desactivem el lliscament manual perquè la navegació la controla el botó de continuar
        binding.viewPager.isUserInputEnabled = false

        // Inicialitzem la barra de progrés al primer pas
        updateProgress(0)

        // Quan es prem el botó de tornar enrere, anem al pas anterior si n'hi ha
        binding.btnBack.setOnClickListener {
            if (binding.viewPager.currentItem > 0)
                binding.viewPager.currentItem -= 1
        }
    }

    fun goNext() {
        val current = binding.viewPager.currentItem
        if (current < steps.size - 1) {
            // Si no és l'últim pas, avancem al següent i actualitzem el progrés
            binding.viewPager.currentItem = current + 1
            updateProgress(current + 1)
        } else {
            // Si és l'últim pas, finalitzem l'onboarding
            finishOnboarding()
        }
    }

    private fun updateProgress(step: Int) {
        // Calculem el percentatge de progrés en base al pas actual i el total de passos
        val progress = ((step + 1).toFloat() / steps.size * 100).toInt()
        binding.progressBar.progress = progress
        // Mostrem el pas actual sobre el total, per exemple "3 / 9"
        binding.tvStep.text = "${step + 1} / ${steps.size}"
        // Desactivem el botó de tornar enrere si estem al primer pas
        binding.btnBack.isEnabled = step > 0
    }

    private fun finishOnboarding() {
        // Passar el profile sencer via Intent perquè ProgramLoadingActivity
        // pugui reconstruir el ViewModel correctament
        val intent = Intent(this, ProgramLoadingActivity::class.java)
        intent.putExtra("profile", viewModel.profile.value)
        startActivity(intent)
        finish()
    }
}