package com.fittrack.app.ui.onboarding.steps

import android.app.DatePickerDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import com.fittrack.app.R
import com.google.android.material.textfield.TextInputEditText
import java.util.Calendar

class StepPersonalDataFragment : BaseStepFragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        // Inflem el layout d'aquest fragment i el retornem
        return inflater.inflate(R.layout.fragment_step_personal_data, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Obtenim les referències als elements del layout
        val etUsername  = view.findViewById<TextInputEditText>(R.id.etUsername)
        val tvBirthDate = view.findViewById<TextView>(R.id.tvBirthDate)
        val etWeight    = view.findViewById<TextInputEditText>(R.id.etWeight)
        val etHeight    = view.findViewById<TextInputEditText>(R.id.etHeight)
        val btnContinue = view.findViewById<Button>(R.id.btnContinue)

        // Selector de fecha de nacimiento
        tvBirthDate.setOnClickListener {
            val cal = Calendar.getInstance()
            DatePickerDialog(
                requireContext(),
                { _, year, month, day ->
                    // Formatem la data seleccionada i l'assignem al TextView i al ViewModel
                    val dateStr = "$day/${month + 1}/$year"
                    tvBirthDate.text = dateStr
                    viewModel.updateBirthDate(dateStr)
                },
                cal.get(Calendar.YEAR) - 20, // Default: 20 años atrás
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
            ).show()
        }

        btnContinue.setOnClickListener {
            // Agafem els valors dels camps i els netegem d'espais
            val username = etUsername.text.toString().trim()
            val weightStr = etWeight.text.toString().trim()
            val heightStr = etHeight.text.toString().trim()
            val birthDate = tvBirthDate.text.toString()

            // Validaciones
            if (username.isEmpty()) {
                Toast.makeText(requireContext(), "Introdueix el teu nom d'usuari", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (birthDate == "Data de naixement") {
                Toast.makeText(requireContext(), "Selecciona la teva data de naixement", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            // Convertim el pes a Float i comprovem que estigui dins del rang vàlid
            val weight = weightStr.toFloatOrNull()
            if (weight == null || weight < 20f || weight > 300f) {
                Toast.makeText(requireContext(), "Introdueix un pes vàlid (20-300 kg)", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            // Convertim l'alçada a Float i comprovem que estigui dins del rang vàlid
            val height = heightStr.toFloatOrNull()
            if (height == null || height < 100f || height > 250f) {
                Toast.makeText(requireContext(), "Introdueix una alçada vàlida (100-250 cm)", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Guardar en ViewModel
            viewModel.updateUsername(username)
            viewModel.updateWeight(weight)
            viewModel.updateHeight(height)

            // Passem al següent pas de l'onboarding
            goNext()
        }
    }
}