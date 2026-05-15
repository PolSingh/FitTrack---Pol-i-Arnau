package com.fittrack.app.ui.onboarding

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.adapter.FragmentStateAdapter

// Adapter que connecta la llista de fragments de l'onboarding amb el ViewPager2
class OnboardingPagerAdapter(
    activity: FragmentActivity,
    // Llista de fragments que representen cada pas de l'onboarding
    private val fragments: List<Fragment>
) : FragmentStateAdapter(activity) {
    // Retornem el nombre total de passos que té l'onboarding
    override fun getItemCount() = fragments.size
    // Retornem el fragment corresponent a la posició indicada pel ViewPager2
    override fun createFragment(position: Int) = fragments[position]
}