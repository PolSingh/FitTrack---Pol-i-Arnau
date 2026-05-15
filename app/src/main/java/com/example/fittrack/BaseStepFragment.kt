package com.fittrack.app.ui.onboarding.steps

import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.fittrack.app.ui.onboarding.OnboardingActivity
import com.fittrack.app.viewmodel.OnboardingViewModel

// Classe base que hereten tots els fragments de l'onboarding
// Posem aquí el que és comú a tots els passos per no repetir codi
abstract class BaseStepFragment : Fragment() {
    // El viewModel es comparteix entre tots els fragments de l'onboarding
    // activityViewModels() fa que sigui el mateix per tots (no en crea un de nou per cada fragment)
    protected val viewModel: OnboardingViewModel by activityViewModels()

    // Funció per avançar al següent pas de l'onboarding
    // Crida al mètode goNext() de l'Activity que conté els fragments
    protected fun goNext() = (activity as? OnboardingActivity)?.goNext()
}