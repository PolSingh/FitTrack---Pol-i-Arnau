package com.fittrack.app.ui.home

import android.os.Bundle
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.fittrack.app.R
import com.fittrack.app.databinding.BottomSheetRestTimerBinding
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class RestTimerSheet : BottomSheetDialogFragment() {

    // Variable nullable per al binding, usem el patró _b per evitar memory leaks
    private var _b: BottomSheetRestTimerBinding? = null
    // Propietat que accedeix al binding sempre que no sigui null, si ho és peta
    private val b get() = _b!!

    // Variable que indica si estem en mode temporitzador (true) o cronòmetre (false)
    private var isTimerMode    = true
    // Segons inicials del temporitzador, per defecte 60 segons
    private var timerSecs      = 60
    // Referència al CountDownTimer per poder-lo cancel·lar quan calgui
    private var countdown: CountDownTimer? = null
    // Variable que indica si el temporitzador està en marxa
    private var isRunning      = false

    // Cronòmetre: Handler per executar el ticker al fil principal cada segon
    private val swHandler      = Handler(Looper.getMainLooper())
    // Contador de segons del cronòmetre
    private var swSeconds      = 0
    // Variable que indica si el cronòmetre està en marxa
    private var swRunning      = false
    // Runnable que s'executa cada segon per actualitzar el cronòmetre
    private val swTicker       = object : Runnable {
        override fun run() {
            // Si el cronòmetre s'ha aturat no fem res
            if (!swRunning) return
            // Incrementem els segons i actualitzem la vista
            swSeconds++
            updateStopwatch()
            // Tornem a executar el Runnable després d'1 segon
            swHandler.postDelayed(this, 1000)
        }
    }

    // Inflem el layout del BottomSheet i retornem la vista arrel
    override fun onCreateView(inf: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        _b = BottomSheetRestTimerBinding.inflate(inf, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        // Mostrem el temps inicial del temporitzador i posem l'estil de la pestanya activa
        updateTimerDisplay()
        setTabUI(isTimerMode)

        // Quan es prem la pestanya de temporitzador canviem al mode temporitzador
        b.tabTimerMode.setOnClickListener {
            isTimerMode = true; setTabUI(true); updateTimerDisplay()
            // Mostrem els botons de +15/-15 segons que només té el temporitzador
            b.rowAdjust.visibility = View.VISIBLE
        }
        // Quan es prem la pestanya de cronòmetre canviem al mode cronòmetre
        b.tabStopwatchMode.setOnClickListener {
            isTimerMode = false; setTabUI(false); updateStopwatch()
            // Amaguem els botons de +15/-15 perquè el cronòmetre no els necessita
            b.rowAdjust.visibility = View.GONE
        }

        // Quan es prem el botó de -15 restem 15 segons, com a mínim 5 segons
        b.btnMinus15.setOnClickListener {
            timerSecs = (timerSecs - 15).coerceAtLeast(5); updateTimerDisplay()
        }
        // Quan es prem el botó de +15 sumem 15 segons al temporitzador
        b.btnPlus15.setOnClickListener  { timerSecs += 15; updateTimerDisplay() }

        // Botó principal que inicia o atura el temporitzador o el cronòmetre
        b.btnStartTimer.setOnClickListener {
            if (isTimerMode) {
                // En mode temporitzador alternem entre iniciar i aturar el compte enrere
                if (isRunning) stopCountdown() else startCountdown()
            } else {
                // En mode cronòmetre alternem entre iniciar i aturar el cronòmetre
                if (swRunning) stopStopwatch() else startStopwatch()
            }
        }
    }

    // Funció que actualitza l'estil visual de les pestanyes segons quina està activa
    private fun setTabUI(timerActive: Boolean) {
        val acc  = requireContext().getColor(R.color.ft_accent)
        val card = requireContext().getColor(R.color.ft_card2)
        val wht  = requireContext().getColor(android.R.color.white)
        val mut  = requireContext().getColor(R.color.ft_muted)
        // Posem el color d'accent a la pestanya activa i el color de card a la inactiva
        b.tabTimerMode.backgroundTintList    = android.content.res.ColorStateList.valueOf(if (timerActive)  acc  else card)
        b.tabStopwatchMode.backgroundTintList= android.content.res.ColorStateList.valueOf(if (!timerActive) acc  else card)
        // Posem el text en blanc a la pestanya activa i en gris a la inactiva
        b.tabTimerMode.setTextColor(   if (timerActive)  wht else mut)
        b.tabStopwatchMode.setTextColor(if (!timerActive) wht else mut)
    }

    // ─── Temporizador ───────────────────────────────────────

    // Funció que inicia el compte enrere des dels segons configurats
    private fun startCountdown() {
        isRunning = true
        b.btnStartTimer.text = "Aturar"
        val totalMs = timerSecs * 1000L
        // Creem el CountDownTimer que s'actualitza cada 100ms per tenir més precisió
        countdown = object : CountDownTimer(totalMs, 100) {
            override fun onTick(ms: Long) {
                // Calculem els segons restants i actualitzem el text i la barra circular
                val s = (ms / 1000).toInt()
                b.tvTimerDisplay.text = "%02d:%02d".format(s / 60, s % 60)
                // El progrés de la barra és la fracció de temps restant sobre el total
                b.circularTimer.progress = ms.toFloat() / totalMs
            }
            override fun onFinish() {
                // Quan acaba el compte enrere reiniciem l'estat i mostrem 00:00
                isRunning = false
                b.btnStartTimer.text = "Empezar"
                b.tvTimerDisplay.text = "00:00"
                b.circularTimer.progress = 0f
            }
        }.start()
    }

    // Funció que atura el compte enrere i restaura el display al temps inicial
    private fun stopCountdown() {
        countdown?.cancel(); isRunning = false
        b.btnStartTimer.text = "Empezar"
        updateTimerDisplay()
    }

    // Funció que actualitza el display del temporitzador amb el temps configurat
    private fun updateTimerDisplay() {
        b.tvTimerDisplay.text = "%02d:%02d".format(timerSecs / 60, timerSecs % 60)
        // Posem la barra al màxim quan el temporitzador no ha començat
        b.circularTimer.progress = 1f
    }

    // ─── Cronòmetre ─────────────────────────────────────────

    // Funció que inicia el cronòmetre i llança el ticker per actualitzar cada segon
    private fun startStopwatch() {
        swRunning = true
        b.btnStartTimer.text = "Aturar"
        swHandler.post(swTicker)
    }

    // Funció que atura el cronòmetre sense reiniciar els segons
    private fun stopStopwatch() {
        swRunning = false
        b.btnStartTimer.text = "Reiniciar"
    }

    // Funció que actualitza el display del cronòmetre amb els segons acumulats
    private fun updateStopwatch() {
        val m = swSeconds / 60; val s = swSeconds % 60
        b.tvTimerDisplay.text = "%02d:%02d".format(m, s)
        // La barra circular fa una volta completa cada 60 segons
        b.circularTimer.progress = (swSeconds % 60).toFloat() / 60f
    }

    // Quan es destrueix la vista cancel·lem els timers i posem el binding a null
    override fun onDestroyView() {
        super.onDestroyView()
        // Cancel·lem el compte enrere si estava en marxa
        countdown?.cancel()
        // Eliminem els callbacks del Handler per evitar que segueixi executant-se
        swHandler.removeCallbacks(swTicker)
        _b = null
    }
}