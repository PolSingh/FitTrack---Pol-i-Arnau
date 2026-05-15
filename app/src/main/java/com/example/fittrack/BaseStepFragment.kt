package com.fittrack.app.ui.onboarding.steps

import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.fittrack.app.ui.onboarding.OnboardingActivity
import com.fittrack.app.viewmodel.OnboardingViewModel

abstract class BaseStepFragment : Fragment() {
    protected val viewModel: OnboardingViewModel by activityViewModels()
    protected fun goNext() = (activity as? OnboardingActivity)?.goNext()
}