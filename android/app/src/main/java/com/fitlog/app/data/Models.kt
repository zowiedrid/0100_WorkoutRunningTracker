package com.fitlog.app.data

// DTO untuk REST API Workout & Running Tracker. Nama field mengikuti JSON dari backend (camelCase).

data class UserDto(val id: Int, val name: String, val email: String, val role: String) {
    val isAdmin get() = role == "admin"
}

data class AuthResponse(val accessToken: String, val refreshToken: String, val user: UserDto)
data class LoginBody(val email: String, val password: String)
data class RegisterBody(val name: String, val email: String, val password: String)
data class RefreshBody(val refreshToken: String)
data class OkResponse(val ok: Boolean = true)

data class ExerciseDto(
    val id: Int,
    val name: String,
    val muscleGroup: String,
    val split: String,
    val ownerId: Int? = null,
)

data class ExerciseBody(val name: String, val muscleGroup: String, val split: String, val global: Boolean? = null)

data class SessionDto(
    val id: Int,
    val split: String,
    val sessionDate: String,
    val notes: String? = null,
    val setCount: Int? = null,
    val exerciseCount: Int? = null,
)

data class SetDto(
    val id: Int,
    val exerciseId: Int,
    val exerciseName: String? = null,
    val setNo: Int? = null,
    val reps: Int,
    val weightKg: Double,
    val newPersonalRecord: Boolean? = null,
)

data class SessionDetailDto(
    val id: Int,
    val split: String,
    val sessionDate: String,
    val notes: String? = null,
    val sets: List<SetDto> = emptyList(),
)

data class SessionBody(val split: String, val sessionDate: String, val notes: String?)
data class SetBody(val exerciseId: Int, val reps: Int, val weightKg: Double)

data class HistoryPoint(val date: String, val topWeightKg: Double, val volumeKg: Double, val sets: Int)

data class RecordDto(
    val id: Int,
    val exerciseId: Int,
    val exerciseName: String? = null,
    val muscleGroup: String? = null,
    val split: String? = null,
    val weightKg: Double,
    val reps: Int,
    val sets: Int,
    val achievedAt: String,
    val history: List<HistoryPoint>? = null,
)

data class RecordBody(val exerciseId: Int, val weightKg: Double, val reps: Int, val sets: Int, val achievedAt: String)

data class RunDto(
    val id: Int? = null,
    val distance: String,
    val durationSeconds: Int? = null,
    val runDate: String? = null,
    val notes: String? = null,
    val paceSecondsPerKm: Int? = null,
    val newPersonalBest: Boolean? = null,
)

data class RunBody(val distance: String, val durationSeconds: Int, val runDate: String, val notes: String?)

/** Isi file backup JSON yang disimpan ke penyimpanan lokal. */
data class BackupFile(
    val exportedAt: String,
    val records: List<RecordDto>,
    val runs: List<RunDto>,
    val sessions: List<SessionDetailDto>,
)

object Splits {
    val all = listOf("push", "pull", "legs", "core")
    fun title(s: String) = when (s) {
        "push" -> "Push Day"; "pull" -> "Pull Day"; "legs" -> "Leg Day"; else -> "Core"
    }
    fun muscles(s: String) = when (s) {
        "push" -> "Dada · Bahu · Triceps"; "pull" -> "Punggung · Biceps"
        "legs" -> "Paha · Betis · Glutes"; else -> "Perut · Oblique"
    }
}
