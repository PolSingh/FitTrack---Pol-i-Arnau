package com.fittrack.app.ui.home

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View

/**
 * Vista simplificada del mapa corporal. Mostra un cos frontal o posterior
 * (definit per android:tag="back") amb músculs actius ressaltats en blau.
 *
 * [activeMuscles] és un conjunt de noms (e.g. "Pit", "Esquena", "Quàdriceps").
 */
class BodyMapView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    // Conjunt de músculs actius: quan canvia, cridem invalidate() per redibuixar la vista
    var activeMuscles: Set<String> = emptySet()
        set(v) { field = v; invalidate() }

    // Colors per als músculs: gris fosc per defecte, blau quan estan actius
    private val bodyColor   = 0xFF3A3A4A.toInt()
    private val activeColor = 0xFF2196F3.toInt()
    private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 2f; color = 0xFF555566.toInt()
    }

    // onDraw és el mètode que Android crida cada cop que cal pintar la vista
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        // Comprovem si hem de dibuixar la part posterior (tag="back") o la frontal
        val isBack = tag == "back"
        val w = width.toFloat(); val h = height.toFloat()
        val unit = w / 5f

        // Funció local que retorna un Paint blau si el múscul està actiu o gris si no ho està
        fun paint(muscle: String): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = if (activeMuscles.any { it.contains(muscle, ignoreCase = true) ||
                muscle.contains(it, ignoreCase = true) }) activeColor else bodyColor
        }

        // Cap i coll (iguals tant al frontal com al posterior)
        canvas.drawOval(RectF(w*0.3f, 0f, w*0.7f, h*0.11f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL; color = bodyColor })

        canvas.drawRect(w*0.42f, h*0.1f, w*0.58f, h*0.16f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL; color = bodyColor })

        if (!isBack) {
            // ── VISTA FRONTAL ──
            // Pit
            canvas.drawRoundRect(RectF(w*0.15f, h*0.16f, w*0.85f, h*0.35f), unit, unit,
                paint("Pit"))
            // Core / Abdomen
            canvas.drawRoundRect(RectF(w*0.2f, h*0.35f, w*0.8f, h*0.52f), unit*0.5f, unit*0.5f,
                paint("Core"))
            // Bíceps (braç esquerre i dret)
            canvas.drawRoundRect(RectF(0f, h*0.2f, w*0.13f, h*0.44f), unit*0.4f, unit*0.4f,
                paint("Bíceps"))
            canvas.drawRoundRect(RectF(w*0.87f, h*0.2f, w, h*0.44f), unit*0.4f, unit*0.4f,
                paint("Bíceps"))
            // Quàdriceps (cama esquerra i dreta)
            canvas.drawRoundRect(RectF(w*0.18f, h*0.52f, w*0.44f, h*0.75f), unit*0.5f, unit*0.5f,
                paint("Quàdriceps"))
            canvas.drawRoundRect(RectF(w*0.56f, h*0.52f, w*0.82f, h*0.75f), unit*0.5f, unit*0.5f,
                paint("Quàdriceps"))
            // Panxells (cama esquerra i dreta)
            canvas.drawRoundRect(RectF(w*0.2f, h*0.75f, w*0.42f, h), unit*0.4f, unit*0.4f, paint("Panxells"))
            canvas.drawRoundRect(RectF(w*0.58f, h*0.75f, w*0.8f, h), unit*0.4f, unit*0.4f, paint("Panxells"))
            // Espatlles (esquerra i dreta)
            canvas.drawOval(RectF(w*0.03f, h*0.15f, w*0.22f, h*0.26f), paint("Espatlles"))
            canvas.drawOval(RectF(w*0.78f, h*0.15f, w*0.97f, h*0.26f), paint("Espatlles"))
        } else {
            // ── VISTA POSTERIOR ──
            // Esquena
            canvas.drawRoundRect(RectF(w*0.15f, h*0.16f, w*0.85f, h*0.4f), unit, unit, paint("Esquena"))
            // Glutis
            canvas.drawRoundRect(RectF(w*0.15f, h*0.4f, w*0.85f, h*0.54f), unit*0.5f, unit*0.5f, paint("Glutis"))
            // Tríceps (braç esquerre i dret)
            canvas.drawRoundRect(RectF(0f, h*0.2f, w*0.13f, h*0.44f), unit*0.4f, unit*0.4f, paint("Tríceps"))
            canvas.drawRoundRect(RectF(w*0.87f, h*0.2f, w, h*0.44f), unit*0.4f, unit*0.4f, paint("Tríceps"))
            // Isquiotibials (cama esquerra i dreta)
            canvas.drawRoundRect(RectF(w*0.18f, h*0.54f, w*0.44f, h*0.78f), unit*0.5f, unit*0.5f, paint("Isquiotibials"))
            canvas.drawRoundRect(RectF(w*0.56f, h*0.54f, w*0.82f, h*0.78f), unit*0.5f, unit*0.5f, paint("Isquiotibials"))
            // Panxells (cama esquerra i dreta)
            canvas.drawRoundRect(RectF(w*0.2f, h*0.78f, w*0.42f, h), unit*0.4f, unit*0.4f, paint("Panxells"))
            canvas.drawRoundRect(RectF(w*0.58f, h*0.78f, w*0.8f, h), unit*0.4f, unit*0.4f, paint("Panxells"))
            // Espatlles posteriors (esquerra i dreta)
            canvas.drawOval(RectF(w*0.03f, h*0.15f, w*0.22f, h*0.26f), paint("Espatlles"))
            canvas.drawOval(RectF(w*0.78f, h*0.15f, w*0.97f, h*0.26f), paint("Espatlles"))
        }
    }
}