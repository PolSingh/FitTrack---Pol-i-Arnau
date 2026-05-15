package com.fittrack.app.ui.home

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View

/**
 * Gràfic de línia puntejada blava per al resum d'un exercici.
 * [dataPoints] = llista de valors Float (pes màxim per sessió).
 */
class LineChartView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    // Llista de valors que es dibuixaran al gràfic, quan canvia es torna a dibuixar la vista
    var dataPoints: List<Float> = emptyList()
        set(v) { field = v; invalidate() }
    // Unitat que es mostrarà a les etiquetes de l'eix Y, per exemple "kg"
    var unit: String = "kg"

    // Pinzell per dibuixar les línies de la graella de fons, semi-transparent i fi
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x22FFFFFF.toInt(); strokeWidth = 1f; style = Paint.Style.STROKE
    }
    // Pinzell per dibuixar la línia puntejada del gràfic en color blau
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF2196F3.toInt(); strokeWidth = 3f; style = Paint.Style.STROKE
        // DashPathEffect crea l'efecte de línia discontínua alternant segments de 6f i espais de 6f
        pathEffect = DashPathEffect(floatArrayOf(6f, 6f), 0f)
    }
    // Pinzell per dibuixar els punts rodons als extrems de la línia
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF2196F3.toInt(); style = Paint.Style.FILL
    }
    // Pinzell per dibuixar les etiquetes de text a l'eix Y
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF888888.toInt(); textSize = 30f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        // Si no hi ha dades no dibuixem res
        if (dataPoints.isEmpty()) return
        val w = width.toFloat(); val h = height.toFloat()
        // Marges interiors per deixar espai per les etiquetes i els punts extrems
        val padL = 80f; val padR = 20f; val padT = 20f; val padB = 40f

        // Valor màxim i mínim per calcular la proporció de cada punt
        val maxV = dataPoints.maxOrNull() ?: 1f
        val minV = 0f

        // Grid horitzontal (2 línies): eix Y vertical, eix X horitzontal i línia del mig
        canvas.drawLine(padL, padT, padL, h - padB, gridPaint)
        canvas.drawLine(padL, h - padB, w - padR, h - padB, gridPaint)
        canvas.drawLine(padL, padT + (h - padT - padB) / 2, w - padR, padT + (h - padT - padB) / 2, gridPaint)

        // Etiquetes de l'eix Y: valor màxim a dalt i zero a baix
        canvas.drawText("${maxV.toInt()} $unit", 0f, padT + labelPaint.textSize, labelPaint)
        canvas.drawText("0 $unit", 0f, h - padB, labelPaint)

        // Cas especial: si només hi ha un punt el dibuixem al centre i acabem
        if (dataPoints.size == 1) {
            val px = padL + (w - padL - padR) / 2
            val py = padT
            canvas.drawCircle(px, py, 8f, dotPaint)
            return
        }

        // Construïm el camí de la línia puntejada recorrent tots els punts de dades
        val path = Path()
        dataPoints.forEachIndexed { i, v ->
            // Calculem la proporció del valor respecte al màxim per saber a quina alçada va
            val fraction = if (maxV == minV) 0f else (v - minV) / (maxV - minV)
            // Calculem la posició X repartint els punts uniformement a l'amplada disponible
            val px = padL + (w - padL - padR) * i / (dataPoints.size - 1)
            // Calculem la posició Y: com el canvas té l'eix Y cap avall, restem per anar cap amunt
            val py = h - padB - fraction * (h - padT - padB)
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        canvas.drawPath(path, linePaint)

        // Dibuixem un punt rodó al primer i a l'últim valor de la sèrie
        listOf(0, dataPoints.size - 1).forEach { i ->
            val fraction = if (maxV == minV) 0f else (dataPoints[i] - minV) / (maxV - minV)
            val px = padL + (w - padL - padR) * i / (dataPoints.size - 1)
            val py = h - padB - fraction * (h - padT - padB)
            canvas.drawCircle(px, py, 8f, dotPaint)
        }
    }
}