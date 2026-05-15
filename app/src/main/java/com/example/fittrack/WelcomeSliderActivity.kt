package com.fittrack.app.ui.onboarding

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.fittrack.app.R
import com.fittrack.app.databinding.ActivityWelcomeSliderBinding
import com.fittrack.app.ui.home.HomeActivity

// Data class que representa cada diapositiva del slider de benvinguda
data class SlideData(
    val emoji: String,
    val title: String,
    val description: String
) : java.io.Serializable

class WelcomeSliderActivity : AppCompatActivity() {

    private lateinit var binding: ActivityWelcomeSliderBinding

    // Llista de diapositives que es mostraran al slider d'introducció
    private val slides = listOf(
        SlideData("🏋️", "Entrena amb propòsit", "El teu programa personalitzat s'adapta al teu nivell, objectiu i equipament disponible."),
        SlideData("📈", "Sobrecàrrega progressiva", "El teu pes i reps augmenten automàticament a mesura que millorest. Ciència aplicada."),
        SlideData("🔥", "Seguiment en temps real", "Registra cada sèrie, descans i progrés. Mira com evoluciones setmana a setmana."),
        SlideData("🎯", "Tu ets el programa", "FitTrack s'adapta a tu, no al revés. Canvia objectius quan vulguis.")
    )

    // Llista de vistes que representen els punts indicadors de pàgina
    private lateinit var dotViews: List<View>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityWelcomeSliderBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val adapter = SlideAdapter(this, slides)
        binding.viewPager.adapter = adapter

        // Creem un punt per cada diapositiva i el primer comença actiu
        dotViews = slides.mapIndexed { i, _ ->
            View(this).apply {
                val size = if (i == 0) 24 else 16
                val params = LinearLayout.LayoutParams(size.dpToPx(), 8.dpToPx())
                params.setMargins(4.dpToPx(), 0, 4.dpToPx(), 0)
                layoutParams = params
                setBackgroundResource(if (i == 0) R.drawable.dot_active else R.drawable.dot_inactive)
                binding.dotsContainer.addView(this)
            }
        }

        binding.viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                updateDots(position)
                // A l'última diapositiva canviem el text del botó i amaguem el salt
                val isLast = position == slides.size - 1
                binding.btnContinue.text = if (isLast) "Comencem! 🚀" else "Continuar"
                binding.btnSkip.visibility = if (isLast) View.GONE else View.VISIBLE
            }
        })

        binding.btnContinue.setOnClickListener {
            val current = binding.viewPager.currentItem
            if (current < slides.size - 1) {
                binding.viewPager.currentItem = current + 1
            } else {
                goToHome()
            }
        }

        binding.btnSkip.setOnClickListener {
            goToHome()
        }
    }

    private fun updateDots(selected: Int) {
        dotViews.forEachIndexed { i, dot ->
            // El punt seleccionat és més ample que els altres per indicar la pàgina activa
            val size = if (i == selected) 24 else 16
            val params = LinearLayout.LayoutParams(size.dpToPx(), 8.dpToPx())
            params.setMargins(4.dpToPx(), 0, 4.dpToPx(), 0)
            dot.layoutParams = params
            dot.setBackgroundResource(if (i == selected) R.drawable.dot_active else R.drawable.dot_inactive)
        }
    }

    private fun goToHome() {
        startActivity(Intent(this, HomeActivity::class.java))
        finish()
    }

    // Extensió per convertir dp a píxels usant la densitat de la pantalla
    private fun Int.dpToPx(): Int = (this * resources.displayMetrics.density).toInt()
}

class SlideAdapter(
    activity: FragmentActivity,
    private val slides: List<SlideData>
) : FragmentStateAdapter(activity) {
    override fun getItemCount() = slides.size
    override fun createFragment(position: Int) = SlideFragment.newInstance(slides[position])
}

class SlideFragment : Fragment() {

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return inflater.inflate(R.layout.fragment_welcome_slide, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        // Obtenim les dades de la diapositiva passades com a argument i les mostrem
        val data = arguments?.getSerializable("data") as? SlideData ?: return
        view.findViewById<TextView>(R.id.tvEmoji).text = data.emoji
        view.findViewById<TextView>(R.id.tvSlideTitle).text = data.title
        view.findViewById<TextView>(R.id.tvSlideDesc).text = data.description
    }

    companion object {
        // Crea una nova instància del fragment passant les dades de la diapositiva com a argument
        fun newInstance(data: SlideData) = SlideFragment().apply {
            arguments = Bundle().apply { putSerializable("data", data) }
        }
    }
}