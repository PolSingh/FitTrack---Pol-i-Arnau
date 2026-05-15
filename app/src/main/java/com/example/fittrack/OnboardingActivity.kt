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
    val viewModel: OnboardingViewModel by viewModels()
    private lateinit var adapter: OnboardingPagerAdapter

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

        adapter = OnboardingPagerAdapter(this, steps)
        binding.viewPager.adapter = adapter
        binding.viewPager.isUserInputEnabled = false

        updateProgress(0)

        binding.btnBack.setOnClickListener {
            if (binding.viewPager.currentItem > 0)
                binding.viewPager.currentItem -= 1
        }
    }

    fun goNext() {
        val current = binding.viewPager.currentItem
        if (current < steps.size - 1) {
            binding.viewPager.currentItem = current + 1
            updateProgress(current + 1)
        } else {
            finishOnboarding()
        }
    }

    private fun updateProgress(step: Int) {
        val progress = ((step + 1).toFloat() / steps.size * 100).toInt()
        binding.progressBar.progress = progress
        binding.tvStep.text = "${step + 1} / ${steps.size}"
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
