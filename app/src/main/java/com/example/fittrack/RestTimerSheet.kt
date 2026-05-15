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

    private var _b: BottomSheetRestTimerBinding? = null
    private val b get() = _b!!

    private var isTimerMode    = true
    private var timerSecs      = 60
    private var countdown: CountDownTimer? = null
    private var isRunning      = false

    // Cronòmetre
    private val swHandler      = Handler(Looper.getMainLooper())
    private var swSeconds      = 0
    private var swRunning      = false
    private val swTicker       = object : Runnable {
        override fun run() {
            if (!swRunning) return
            swSeconds++
            updateStopwatch()
            swHandler.postDelayed(this, 1000)
        }
    }

    override fun onCreateView(inf: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        _b = BottomSheetRestTimerBinding.inflate(inf, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        updateTimerDisplay()
        setTabUI(isTimerMode)

        b.tabTimerMode.setOnClickListener {
            isTimerMode = true; setTabUI(true); updateTimerDisplay()
            b.rowAdjust.visibility = View.VISIBLE
        }
        b.tabStopwatchMode.setOnClickListener {
            isTimerMode = false; setTabUI(false); updateStopwatch()
            b.rowAdjust.visibility = View.GONE
        }

        b.btnMinus15.setOnClickListener {
            timerSecs = (timerSecs - 15).coerceAtLeast(5); updateTimerDisplay()
        }
        b.btnPlus15.setOnClickListener  { timerSecs += 15; updateTimerDisplay() }

        b.btnStartTimer.setOnClickListener {
            if (isTimerMode) {
                if (isRunning) stopCountdown() else startCountdown()
            } else {
                if (swRunning) stopStopwatch() else startStopwatch()
            }
        }
    }

    private fun setTabUI(timerActive: Boolean) {
        val acc  = requireContext().getColor(R.color.ft_accent)
        val card = requireContext().getColor(R.color.ft_card2)
        val wht  = requireContext().getColor(android.R.color.white)
        val mut  = requireContext().getColor(R.color.ft_muted)
        b.tabTimerMode.backgroundTintList    = android.content.res.ColorStateList.valueOf(if (timerActive)  acc  else card)
        b.tabStopwatchMode.backgroundTintList= android.content.res.ColorStateList.valueOf(if (!timerActive) acc  else card)
        b.tabTimerMode.setTextColor(   if (timerActive)  wht else mut)
        b.tabStopwatchMode.setTextColor(if (!timerActive) wht else mut)
    }

    // ─── Temporizador ───────────────────────────────────────
    private fun startCountdown() {
        isRunning = true
        b.btnStartTimer.text = "Aturar"
        val totalMs = timerSecs * 1000L
        countdown = object : CountDownTimer(totalMs, 100) {
            override fun onTick(ms: Long) {
                val s = (ms / 1000).toInt()
                b.tvTimerDisplay.text = "%02d:%02d".format(s / 60, s % 60)
                b.circularTimer.progress = ms.toFloat() / totalMs
            }
            override fun onFinish() {
                isRunning = false
                b.btnStartTimer.text = "Empezar"
                b.tvTimerDisplay.text = "00:00"
                b.circularTimer.progress = 0f
            }
        }.start()
    }
    private fun stopCountdown() {
        countdown?.cancel(); isRunning = false
        b.btnStartTimer.text = "Empezar"
        updateTimerDisplay()
    }
    private fun updateTimerDisplay() {
        b.tvTimerDisplay.text = "%02d:%02d".format(timerSecs / 60, timerSecs % 60)
        b.circularTimer.progress = 1f
    }

    // ─── Cronòmetre ─────────────────────────────────────────
    private fun startStopwatch() {
        swRunning = true
        b.btnStartTimer.text = "Aturar"
        swHandler.post(swTicker)
    }
    private fun stopStopwatch() {
        swRunning = false
        b.btnStartTimer.text = "Reiniciar"
    }
    private fun updateStopwatch() {
        val m = swSeconds / 60; val s = swSeconds % 60
        b.tvTimerDisplay.text = "%02d:%02d".format(m, s)
        b.circularTimer.progress = (swSeconds % 60).toFloat() / 60f
    }

    override fun onDestroyView() {
        super.onDestroyView()
        countdown?.cancel()
        swHandler.removeCallbacks(swTicker)
        _b = null
    }
}
