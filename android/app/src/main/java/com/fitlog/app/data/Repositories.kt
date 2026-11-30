package com.fitlog.app.data

import com.google.gson.Gson
import com.google.gson.JsonParser
import retrofit2.HttpException
import java.io.IOException

/** Membungkus panggilan jaringan menjadi Result dengan pesan error yang ramah pengguna. */
suspend fun <T> safe(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (e: HttpException) {
    val msg = try {
        JsonParser.parseString(e.response()?.errorBody()?.string()).asJsonObject.get("error").asString
    } catch (_: Exception) { "Terjadi kesalahan (${e.code()})" }
    Result.failure(Exception(msg))
} catch (e: IOException) {
    Result.failure(Exception("Tidak bisa terhubung ke server. Pastikan backend menyala."))
} catch (e: Exception) {
    Result.failure(Exception(e.message ?: "Terjadi kesalahan"))
}

class AuthRepository(private val net: Network, private val tokens: TokenStore) {
    val user = tokens.user
    val hasSession get() = tokens.refreshToken != null

    suspend fun login(email: String, password: String) = safe {
        net.authApi.login(LoginBody(email.trim(), password)).also { tokens.save(it) }.user
    }

    suspend fun register(name: String, email: String, password: String) = safe {
        net.authApi.register(RegisterBody(name.trim(), email.trim(), password)).also { tokens.save(it) }.user
    }

    suspend fun logout() {
        tokens.refreshToken?.let { runCatching { net.authApi.logout(RefreshBody(it)) } }
        tokens.clear()
    }
}

class ExerciseRepository(private val api: FitLogApi) {
    suspend fun list(q: String? = null, split: String? = null) = safe { api.exercises(q?.ifBlank { null }, split) }
    suspend fun create(b: ExerciseBody) = safe { api.createExercise(b) }
    suspend fun update(id: Int, b: ExerciseBody) = safe { api.updateExercise(id, b) }
    suspend fun delete(id: Int) = safe { api.deleteExercise(id) }
}

class SessionRepository(private val api: FitLogApi) {
    suspend fun list(q: String? = null, split: String? = null) = safe { api.sessions(q?.ifBlank { null }, split) }
    suspend fun detail(id: Int) = safe { api.session(id) }
    suspend fun create(b: SessionBody) = safe { api.createSession(b) }
    suspend fun update(id: Int, b: SessionBody) = safe { api.updateSession(id, b) }
    suspend fun delete(id: Int) = safe { api.deleteSession(id) }
    suspend fun addSet(sessionId: Int, b: SetBody) = safe { api.addSet(sessionId, b) }
    suspend fun updateSet(sessionId: Int, setId: Int, b: SetBody) = safe { api.updateSet(sessionId, setId, b) }
    suspend fun deleteSet(sessionId: Int, setId: Int) = safe { api.deleteSet(sessionId, setId) }
}

class RecordRepository(private val api: FitLogApi) {
    suspend fun list(q: String? = null, split: String? = null) = safe { api.records(q?.ifBlank { null }, split) }
    suspend fun detail(id: Int) = safe { api.record(id) }
    suspend fun create(b: RecordBody) = safe { api.createRecord(b) }
    suspend fun update(id: Int, b: RecordBody) = safe { api.updateRecord(id, b) }
    suspend fun delete(id: Int) = safe { api.deleteRecord(id) }
}

class RunRepository(private val api: FitLogApi) {
    suspend fun list(distance: String? = null, q: String? = null) = safe { api.runs(distance, q?.ifBlank { null }) }
    suspend fun best() = safe { api.bestRuns() }
    suspend fun create(b: RunBody) = safe { api.createRun(b) }
    suspend fun update(id: Int, b: RunBody) = safe { api.updateRun(id, b) }
    suspend fun delete(id: Int) = safe { api.deleteRun(id) }
}
