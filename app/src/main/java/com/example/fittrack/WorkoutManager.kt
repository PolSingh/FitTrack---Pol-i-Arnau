package com.fittrack.app.ui.home

import com.fittrack.app.data.models.WorkoutExercise

/**
 * Singleton que manté l'estat d'un entrenament actiu fins i tot
 * quan l'Activity és minimitzada.
 */
object WorkoutManager {

    var isActive    = false
        private set
    var startTimeMs = 0L
        private set
    var workoutName = "Entreno"
    var exercises   = mutableListOf<WorkoutExercise>()
    var routineId: String? = null

    // Inicia l'entrenament si no n'hi ha cap d'actiu i guarda el temps d'inici
    fun start(name: String, exs: MutableList<WorkoutExercise>, rId: String? = null) {
        if (!isActive) {
            isActive    = true
            startTimeMs = System.currentTimeMillis()
        }
        workoutName = name
        exercises   = exs
        routineId   = rId
    }

    // Descarta l'entrenament i reinicia totes les variables a l'estat inicial
    fun discard() {
        isActive    = false
        exercises   = mutableListOf()
        routineId   = null
        workoutName = "Entreno"
    }

    fun elapsedSeconds(): Long =
        if (isActive) (System.currentTimeMillis() - startTimeMs) / 1000L else 0L

    // Formata el temps transcorregut en format llegible (hores, minuts i segons)
    fun formatElapsed(): String {
        val e = elapsedSeconds()
        val h = e / 3600; val m = (e % 3600) / 60; val s = e % 60
        return if (h > 0) "${h}h ${m}min ${s}s" else "${m}min ${s}s"
    }

    fun firstExerciseName() = exercises.firstOrNull()?.exercise?.name ?: ""
}