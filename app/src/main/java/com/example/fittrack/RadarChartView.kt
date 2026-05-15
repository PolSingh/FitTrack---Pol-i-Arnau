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

    // Llista amb els noms dels 6 grups musculars que es mostren als eixos del radar
    val labels = listOf("Espalda", "Pecho", "Core", "Hombros", "Brazos", "Piernas")

    // Array de valors del període actual, entre 0 i 1. Quan es modifica es redibuja la vista
    var values:     FloatArray = FloatArray(6) { 0f }
        set(v) { field = v; invalidate() }
    // Array de valors del període anterior per comparar, també redibuja la vista en canviar
    var prevValues: FloatArray = FloatArray(6) { 0f }
        set(v) { field = v; invalidate() }

    // Paint per a les línies de la graella de fons del radar, semitransparent blanc
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 1.5f; color = 0x33FFFFFF.toInt()
    }
    // Paint per als eixos del radar, més transparent que la graella
    private val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 1f; color = 0x22FFFFFF.toInt()
    }
    // Paint per omplir l'àrea del període actual en blau semitransparent
    private val fillCurr = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL; color = 0x552196F3.toInt()
    }
    // Paint per al contorn del polígon del període actual en blau sòlid
    private val lineCurr = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 2.5f; color = 0xFF2196F3.toInt()
    }
    // Paint per omplir l'àrea del període anterior en gris semitransparent
    private val fillPrev = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL; color = 0x22888888.toInt()
    }
    // Paint per al contorn del polígon del període anterior en gris
    private val linePrev = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 1.5f; color = 0xFF888888.toInt()
    }
    // Paint per a les etiquetes dels grups musculars, centrades i en gris clar
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFAAAAAA.toInt(); textAlign = Paint.Align.CENTER
    }

    // Funció que es crida cada vegada que cal redibuixar la vista
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        // Calculem el centre de la vista i el radi màxim del radar
        val cx = width / 2f
        val cy = height / 2f
        val r  = minOf(cx, cy) * 0.52f
        val n  = 6
        // Ajustem la mida del text de les etiquetes proporcionalment a l'amplada de la vista
        labelPaint.textSize = width * 0.045f

        // Grid (5 nivells): dibuixem 5 polígons concèntrics per als nivells de la graella
        for (level in 1..5) {
            val p = buildPolygon(cx, cy, r * level / 5f)
            canvas.drawPath(p, gridPaint)
        }
        // Eixos: dibuixem una línia des del centre fins a cada vèrtex del radar
        for (i in 0 until n) {
            // Calculem l'angle de cada eix, comencem a -90 graus per apuntar cap amunt
            val angle = Math.toRadians(-90.0 + 360.0 * i / n)
            canvas.drawLine(cx, cy, cx + r * cos(angle).toFloat(), cy + r * sin(angle).toFloat(), axisPaint)
        }

        // Període anterior (gris): només el dibuixem si té algún valor major que 0
        if (prevValues.any { it > 0f }) {
            val p = buildDataPath(cx, cy, r, prevValues)
            canvas.drawPath(p, fillPrev)
            canvas.drawPath(p, linePrev)
        }
        // Període actual (blau): dibuixem l'àrea i el contorn amb els valors actuals
        val p = buildDataPath(cx, cy, r, values)
        canvas.drawPath(p, fillCurr)
        canvas.drawPath(p, lineCurr)

        // Labels: dibuixem les etiquetes una mica més lluny del radi per no solapar-se
        val lr = r * 1.38f
        for (i in 0 until n) {
            val angle = Math.toRadians(-90.0 + 360.0 * i / n)
            val lx = cx + lr * cos(angle).toFloat()
            // Ajustem lleugerament la posició vertical per centrar millor el text
            val ly = cy + lr * sin(angle).toFloat() + labelPaint.textSize / 3
            canvas.drawText(labels[i], lx, ly, labelPaint)
        }
    }

    // Funció que construeix el Path d'un polígon regular de 6 costats amb el radi donat
    private fun buildPolygon(cx: Float, cy: Float, r: Float): Path {
        val p = Path(); val n = 6
        for (i in 0 until n) {
            // Calculem les coordenades de cada vèrtex del polígon
            val a = Math.toRadians(-90.0 + 360.0 * i / n)
            val x = cx + r * cos(a).toFloat(); val y = cy + r * sin(a).toFloat()
            // El primer punt el movem sense dibuixar, la resta els unim amb línies
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        // Tanquem el polígon unint l'últim punt amb el primer
        p.close(); return p
    }

    // Funció que construeix el Path del polígon de dades escalat pels valors de cada eix
    private fun buildDataPath(cx: Float, cy: Float, r: Float, vals: FloatArray): Path {
        val p = Path(); val n = 6
        for (i in 0 until n) {
            val a = Math.toRadians(-90.0 + 360.0 * i / n)
            // Limitem el valor entre 0 i 1 per no sortir mai de l'àrea del radar
            val v = vals[i].coerceIn(0f, 1f)
            // Escalem el radi pel valor per obtenir la posició del punt de cada eix
            val x = cx + r * v * cos(a).toFloat(); val y = cy + r * v * sin(a).toFloat()
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close(); return p
    }
}