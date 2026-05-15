package com.fittrack.app.ui.home

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View

/**
 * Vista circular que mostra el progrés del temporizador/cronòmetre.
 * [progress] va de 0f (buit) a 1f (complet).
 */
class CircularTimerView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    // Cercle de fons (la pista grisa per sota)
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style       = Paint.Style.STROKE
        strokeWidth = 14f
        color       = 0xFF2A2A3A.toInt()
    }
    // Arc blau que va avançant per sobre del cercle de fons
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style       = Paint.Style.STROKE
        strokeWidth = 14f
        color       = 0xFF2196F3.toInt()
        strokeCap   = Paint.Cap.ROUND  // Extrem arrodonit per quedar més estètic
    }

    // Progrés de 0f a 1f; coerceIn evita que surti d'aquest rang per accident
    // Cada cop que canvia el valor, cridem invalidate() per redibuixar la vista
    var progress: Float = 1f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }

    private val oval = RectF()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        // Calculem la mida del cercle centrat a la vista, descomptant el gruix del traç
        val pad  = arcPaint.strokeWidth
        val size = minOf(width, height).toFloat() - pad * 2
        val cx   = width / 2f
        val cy   = height / 2f
        oval.set(cx - size / 2, cy - size / 2, cx + size / 2, cy + size / 2)
        // Primer dibuixem la pista de fons i després l'arc de progrés al damunt
        // Comencem a -90f perquè el punt 0 quedi a dalt del tot (com un rellotge)
        canvas.drawOval(oval, trackPaint)
        canvas.drawArc(oval, -90f, 360f * progress, false, arcPaint)
    }
}