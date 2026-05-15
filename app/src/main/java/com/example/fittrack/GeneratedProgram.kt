package com.fittrack.app.viewmodel

import java.io.Serializable

// Data class que representa un dia d'entrenament dins d'un programa generat
// Implementa Serializable per poder passar-la entre activitats amb Intent
data class TrainingDay(
    val dayName: String,       // "Dilluns"
    val focusLabel: String,    // "Pit + Tríceps"
    // Llista amb els noms dels exercicis que es faran aquest dia
    val exercises: List<String>
) : Serializable

// Data class que representa un programa d'entrenament complet generat per l'aplicació
// Implementa Serializable per poder passar-la entre activitats amb Intent
data class GeneratedProgram(
    // Llista de dies d'entrenament que formen el programa
    val schedule: List<TrainingDay>,
    // Nombre de dies de descans a la setmana
    val restDays: Int,
    // Durada total del programa, per exemple "8 setmanes"
    val duration: String,
    // Nota científica o explicació sobre per què aquest programa és efectiu
    val scienceNote: String,
    // Objectiu de l'entrenament, per exemple "muscle" o "fat_loss"
    val goal: String,
    // Nivell d'experiència de l'usuari, per exemple "Principiant" o "Avançat"
    val experience: String
) : Serializable