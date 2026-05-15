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

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style       = Paint.Style.STROKE
        strokeWidth = 14f
        color       = 0xFF2A2A3A.toInt()
    }
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style       = Paint.Style.STROKE
        strokeWidth = 14f
        color       = 0xFF2196F3.toInt()
        strokeCap   = Paint.Cap.ROUND
    }

    var progress: Float = 1f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }

    private val oval = RectF()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val pad  = arcPaint.strokeWidth
        val size = minOf(width, height).toFloat() - pad * 2
        val cx   = width / 2f
        val cy   = height / 2f
        oval.set(cx - size / 2, cy - size / 2, cx + size / 2, cy + size / 2)
        canvas.drawOval(oval, trackPaint)
        canvas.drawArc(oval, -90f, 360f * progress, false, arcPaint)
    }
}
