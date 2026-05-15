package com.fittrack.app.data.models

import java.io.Serializable

// Data class que representa el perfil complet d'un usuari de l'aplicació
data class UserProfile(
    val uid: String = "",
    val username: String = "",
    val email: String = "",
    val birthDate: String = "",
    val weightKg: Float = 0f,
    val heightCm: Float = 0f,
    val goal: String = "",           // "muscle", "strength", "fat_loss"
    val experience: String = "",     // "beginner", "intermediate", "advanced"
    val trainingMode: String = "",   // "self_guided", "guided"
    val daysPerWeek: Int = 3,
    val sessionDuration: String = "", // "40min", "60min", "80min"
    val muscleGroupFocus: String = "", // "full_body", "upper", "lower", "push_pull_legs", etc.
    val gymType: String = "",         // "commercial", "garage", "home"
    val equipment: List<String> = emptyList(),
    val plan: String = "free",        // "free", "pro", "elite"
    // Guardem la data de creació del perfil en mil·lisegons
    val createdAt: Long = System.currentTimeMillis()
) : Serializable