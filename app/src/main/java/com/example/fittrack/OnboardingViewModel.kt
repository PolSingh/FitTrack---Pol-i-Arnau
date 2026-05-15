package com.fittrack.app.viewmodel

import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.fittrack.app.data.models.UserProfile
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class OnboardingViewModel : ViewModel() {

    val profile = MutableLiveData(UserProfile())
    val saveResult = MutableLiveData<Result<Unit>>()

    private val auth = FirebaseAuth.getInstance()
    private val db   = FirebaseFirestore.getInstance()

    fun updateUsername(v: String)      { profile.value = profile.value!!.copy(username = v) }
    fun updateBirthDate(v: String)     { profile.value = profile.value!!.copy(birthDate = v) }
    fun updateWeight(v: Float)         { profile.value = profile.value!!.copy(weightKg = v) }
    fun updateHeight(v: Float)         { profile.value = profile.value!!.copy(heightCm = v) }
    fun updateGoal(v: String)          { profile.value = profile.value!!.copy(goal = v) }
    fun updateExperience(v: String)    { profile.value = profile.value!!.copy(experience = v) }
    fun updateTrainingMode(v: String)  { profile.value = profile.value!!.copy(trainingMode = v) }
    fun updateDaysPerWeek(v: Int)      { profile.value = profile.value!!.copy(daysPerWeek = v) }
    fun updateDuration(v: String)      { profile.value = profile.value!!.copy(sessionDuration = v) }
    fun updateMuscleGroup(v: String)   { profile.value = profile.value!!.copy(muscleGroupFocus = v) }
    fun updateGymType(v: String)       { profile.value = profile.value!!.copy(gymType = v) }
    fun updateEquipment(v: List<String>) { profile.value = profile.value!!.copy(equipment = v) }

    // ─── Banco de ejercicios por objetivo y grupo muscular ───────────────────

    private fun exercisesFor(goal: String, focus: String, experience: String): Map<String, List<String>> {
        val compound = when (goal) {
            "strength" -> mapOf(
                "Pit / Empenta"   to listOf("Press de banca 4x3-5", "Press inclinat 3x4-6", "Fondos lastrats 3x5"),
                "Esquena / Tirar" to listOf("Dominades lastrades 4x3-5", "Remo barra 4x4-6", "Face pull 3x10"),
                "Cames"           to listOf("Sentadilla 5x3-5", "Pes mort 4x3-5", "Premsa de cames 3x6-8"),
                "Espatlles"       to listOf("Press militar 4x4-6", "Pes mort romanès 3x5", "Encongiments 3x8"),
                "Braços"          to listOf("Curl barra 4x5-7", "Extensió tríceps 4x5-7", "Curl martell 3x8")
            )
            "fat_loss" -> mapOf(
                "Pit / Empenta"   to listOf("Press banca 3x12-15", "Flexions 3x15-20", "Creuaments polees 3x15"),
                "Esquena / Tirar" to listOf("Remo mancuerna 3x12-15", "Lat pulldown 3x12-15", "Remo assegut 3x15"),
                "Cames"           to listOf("Sentadilla búlgara 3x12", "Premsa cames 3x15", "Extensió quads 3x15"),
                "Espatlles"       to listOf("Elevacions laterals 3x15", "Press mancuernes 3x12", "Elevacions frontals 3x12"),
                "Braços + Core"   to listOf("Curl altern 3x12", "Tríceps politja 3x12", "Planxa 3x45s", "Abdominals 3x20")
            )
            else -> mapOf( // muscle (hipertrofia)
                "Pit / Empenta"   to listOf("Press banca 4x8-10", "Press inclinat mancuernes 3x10-12", "Creuaments polees 3x12-15", "Fondos 3x10-12"),
                "Esquena / Tirar" to listOf("Dominades 4x6-10", "Remo barra 4x8-10", "Lat pulldown 3x10-12", "Remo mancuerna 3x10-12"),
                "Cames"           to listOf("Sentadilla 4x8-10", "Premsa cames 3x10-12", "Extensió quads 3x12-15", "Curl femoral 3x10-12", "Elevació genolls 3x15"),
                "Espatlles"       to listOf("Press militar 4x8-10", "Elevacions laterals 4x12-15", "Pájaro mancuernes 3x12", "Encongiments 3x12-15"),
                "Braços"          to listOf("Curl barra 3x10-12", "Curl inclinat 3x10-12", "Pressió tàndem 3x10-12", "Extensió tríceps 3x10-12")
            )
        }
        return compound
    }

    fun buildProgram(): GeneratedProgram {
        val p = profile.value!!

        // ── Estructura de dies segons frequència i objectiu ──────────────────
        val schedule: List<TrainingDay> = buildSchedule(p)

        // ── Nota científica personalitzada ───────────────────────────────────
        val heightM = if (p.heightCm > 0) p.heightCm / 100f else 1.75f
        val weight  = if (p.weightKg > 0) p.weightKg else 70f
        val bmi     = weight / (heightM * heightM)

        val goalLabel = when (p.goal) {
            "muscle"   -> "guanyar múscul"
            "strength" -> "guanyar força"
            else       -> "pèrdua de greix"
        }
        val expLabel = when (p.experience) {
            "beginner"     -> "principiant"
            "intermediate" -> "intermedi"
            else           -> "avançat"
        }
        val durationLabel = when (p.sessionDuration) {
            "40min" -> "40 minuts"
            "80min" -> "1h 20 min"
            else    -> "1 hora"
        }

        val scienceNote = buildString {
            append("Programa de $goalLabel per a nivell $expLabel. ")
            append("${p.daysPerWeek} dies d'entrenament · $durationLabel per sessió. ")
            when (p.goal) {
                "muscle"   -> append("Basat en sobrecàrrega progressiva (6-12 reps). Augmenta el pes quan completis totes les reps amb bona tècnica.")
                "strength" -> append("Adaptació neural amb baix rang de reps (3-6) i alta intensitat. Descans de 3-5 min entre sèries.")
                else       -> append("Circuit metabòlic amb poc descans (60s) per maximitzar la crema calòrica i preservar massa muscular.")
            }
            if (bmi > 0) append(" IMC estimat: ${"%.1f".format(bmi)}.")
        }

        return GeneratedProgram(
            schedule    = schedule,
            restDays    = 7 - p.daysPerWeek,
            duration    = durationLabel,
            scienceNote = scienceNote,
            goal        = p.goal,
            experience  = p.experience
        )
    }

    private fun buildSchedule(p: UserProfile): List<TrainingDay> {
        val exercises = exercisesFor(p.goal, p.muscleGroupFocus, p.experience)
        val keys = exercises.keys.toList()

        return when (p.daysPerWeek) {
            1 -> listOf(
                TrainingDay("Dilluns", "Full Body", exercises.values.flatten().take(8))
            )
            2 -> listOf(
                TrainingDay("Dilluns", "Tren superior", (exercises["Pit / Empenta"] ?: emptyList()) + (exercises["Esquena / Tirar"] ?: emptyList())),
                TrainingDay("Dijous",  "Tren inferior + Core", (exercises["Cames"] ?: emptyList()) + listOf("Planxa 3x45s", "Abdominals 3x20"))
            )
            3 -> listOf(
                TrainingDay("Dilluns",   "Pit + Tríceps", (exercises["Pit / Empenta"] ?: emptyList()) + listOf("Extensió tríceps politja 3x12-15", "Fondos banc 3x12")),
                TrainingDay("Dimecres", "Esquena + Bíceps", (exercises["Esquena / Tirar"] ?: emptyList()) + listOf("Curl barra 3x10-12", "Curl martell 3x10-12")),
                TrainingDay("Divendres","Cames + Espatlles", (exercises["Cames"] ?: emptyList()) + (exercises["Espatlles"] ?: emptyList()).take(2))
            )
            4 -> listOf(
                TrainingDay("Dilluns",   "Pit + Tríceps", (exercises["Pit / Empenta"] ?: emptyList()) + listOf("Extensió tríceps politja 3x12", "Skull crushers 3x10")),
                TrainingDay("Dimarts",  "Esquena + Bíceps", (exercises["Esquena / Tirar"] ?: emptyList()) + listOf("Curl barra 3x10-12", "Curl inclinat 3x10")),
                TrainingDay("Dijous",   "Cames", exercises["Cames"] ?: emptyList()),
                TrainingDay("Divendres","Espatlles + Braços", (exercises["Espatlles"] ?: emptyList()) + (exercises["Braços"] ?: emptyList()).take(3))
            )
            5 -> listOf(
                TrainingDay("Dilluns",   "Pit",     exercises["Pit / Empenta"] ?: emptyList()),
                TrainingDay("Dimarts",  "Esquena", exercises["Esquena / Tirar"] ?: emptyList()),
                TrainingDay("Dimecres", "Cames",   exercises["Cames"] ?: emptyList()),
                TrainingDay("Dijous",   "Espatlles + Tríceps", (exercises["Espatlles"] ?: emptyList()) + listOf("Extensió tríceps politja 3x12", "Fondos 3x12")),
                TrainingDay("Divendres","Bíceps + Core", listOf("Curl barra 4x10", "Curl inclinat 3x10", "Curl martell 3x10", "Planxa 3x60s", "Abdominals rodeta 3x10", "Russian twist 3x20"))
            )
            6 -> listOf(
                TrainingDay("Dilluns",   "Push — Pit + Espatlles + Tríceps",
                    (exercises["Pit / Empenta"] ?: emptyList()) + (exercises["Espatlles"] ?: emptyList()).take(2) + listOf("Extensió tríceps 3x12")),
                TrainingDay("Dimarts",  "Pull — Esquena + Bíceps",
                    (exercises["Esquena / Tirar"] ?: emptyList()) + listOf("Curl barra 3x10", "Curl martell 3x10")),
                TrainingDay("Dimecres", "Legs — Quads + Glutis",
                    listOf("Sentadilla 4x8-10", "Premsa cames 3x10-12", "Extensió quads 3x12-15", "Sentadilla búlgara 3x10")),
                TrainingDay("Dijous",   "Push — Pit inclinat + Tríceps",
                    listOf("Press inclinat mancuernes 4x10", "Creuaments polees 3x12", "Fondos lastrats 3x8", "Skull crushers 3x10", "Extensió politja 3x12")),
                TrainingDay("Divendres","Pull — Dorsal + Bíceps",
                    listOf("Dominades 4x8", "Remo barra 4x8", "Lat pulldown 3x12", "Curl inclinat 3x10", "Curl concentrat 3x12")),
                TrainingDay("Dissabte", "Legs — Isquios + Glutis + Core",
                    listOf("Pes mort romanès 4x8-10", "Curl femoral 3x12", "Hip thrust 4x10-12", "Abductor màquina 3x15", "Planxa 3x60s", "Abdominals 3x20"))
            )
            else -> listOf(TrainingDay("Dilluns", "Full Body", exercises.values.flatten().take(8)))
        }
    }

    fun saveProfileToFirebase(plan: String = "free") {
        val uid = auth.currentUser?.uid ?: return
        val data = profile.value!!.copy(uid = uid, plan = plan)
        db.collection("users").document(uid)
            .set(data)
            .addOnSuccessListener { saveResult.value = Result.success(Unit) }
            .addOnFailureListener { saveResult.value = Result.failure(it) }
    }
}
