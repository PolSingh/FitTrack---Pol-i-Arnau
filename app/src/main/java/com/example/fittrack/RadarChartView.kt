package com.fittrack.app.ui.home

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import kotlin.math.cos
import kotlin.math.sin

/**
 * Vista de radar/aranya de 6 eixos per mostrar la distribució muscular.
 */
class RadarChartView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    val labels = listOf("Espalda", "Pecho", "Core", "Hombros", "Brazos", "Piernas")

    var values:     FloatArray = FloatArray(6) { 0f }
        set(v) { field = v; invalidate() }
    var prevValues: FloatArray = FloatArray(6) { 0f }
        set(v) { field = v; invalidate() }

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 1.5f; color = 0x33FFFFFF.toInt()
    }
    private val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 1f; color = 0x22FFFFFF.toInt()
    }
    private val fillCurr = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL; color = 0x552196F3.toInt()
    }
    private val lineCurr = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 2.5f; color = 0xFF2196F3.toInt()
    }
    private val fillPrev = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL; color = 0x22888888.toInt()
    }
    private val linePrev = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 1.5f; color = 0xFF888888.toInt()
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFAAAAAA.toInt(); textAlign = Paint.Align.CENTER
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val r  = minOf(cx, cy) * 0.52f
        val n  = 6
        labelPaint.textSize = width * 0.045f

        // Grid (5 nivells)
        for (level in 1..5) {
            val p = buildPolygon(cx, cy, r * level / 5f)
            canvas.drawPath(p, gridPaint)
        }
        // Eixos
        for (i in 0 until n) {
            val angle = Math.toRadians(-90.0 + 360.0 * i / n)
            canvas.drawLine(cx, cy, cx + r * cos(angle).toFloat(), cy + r * sin(angle).toFloat(), axisPaint)
        }

        // Període anterior (gris)
        if (prevValues.any { it > 0f }) {
            val p = buildDataPath(cx, cy, r, prevValues)
            canvas.drawPath(p, fillPrev)
            canvas.drawPath(p, linePrev)
        }
        // Període actual (blau)
        val p = buildDataPath(cx, cy, r, values)
        canvas.drawPath(p, fillCurr)
        canvas.drawPath(p, lineCurr)

        // Labels
        val lr = r * 1.38f
        for (i in 0 until n) {
            val angle = Math.toRadians(-90.0 + 360.0 * i / n)
            val lx = cx + lr * cos(angle).toFloat()
            val ly = cy + lr * sin(angle).toFloat() + labelPaint.textSize / 3
            canvas.drawText(labels[i], lx, ly, labelPaint)
        }
    }

    private fun buildPolygon(cx: Float, cy: Float, r: Float): Path {
        val p = Path(); val n = 6
        for (i in 0 until n) {
            val a = Math.toRadians(-90.0 + 360.0 * i / n)
            val x = cx + r * cos(a).toFloat(); val y = cy + r * sin(a).toFloat()
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close(); return p
    }

    private fun buildDataPath(cx: Float, cy: Float, r: Float, vals: FloatArray): Path {
        val p = Path(); val n = 6
        for (i in 0 until n) {
            val a = Math.toRadians(-90.0 + 360.0 * i / n)
            val v = vals[i].coerceIn(0f, 1f)
            val x = cx + r * v * cos(a).toFloat(); val y = cy + r * v * sin(a).toFloat()
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close(); return p
    }
}
