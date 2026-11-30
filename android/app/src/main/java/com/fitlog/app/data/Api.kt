package com.fitlog.app.data

import android.content.Context
import com.google.gson.Gson
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

object ApiConfig {
    /** 10.0.2.2 = localhost komputer dari dalam emulator Android. Untuk HP asli, ganti ke IP Mac di jaringan Wi-Fi yang sama. */
    const val BASE_URL = "http://10.0.2.2:3100/"
}

interface AuthApi {
    @POST("auth/login") suspend fun login(@Body body: LoginBody): AuthResponse
    @POST("auth/register") suspend fun register(@Body body: RegisterBody): AuthResponse
    @POST("auth/refresh") suspend fun refresh(@Body body: RefreshBody): AuthResponse
    @POST("auth/logout") suspend fun logout(@Body body: RefreshBody): OkResponse
}

interface FitLogApi {
    @GET("exercises") suspend fun exercises(@Query("q") q: String? = null, @Query("split") split: String? = null): List<ExerciseDto>
    @POST("exercises") suspend fun createExercise(@Body b: ExerciseBody): ExerciseDto
    @PUT("exercises/{id}") suspend fun updateExercise(@Path("id") id: Int, @Body b: ExerciseBody): ExerciseDto
    @DELETE("exercises/{id}") suspend fun deleteExercise(@Path("id") id: Int): OkResponse

    @GET("sessions") suspend fun sessions(@Query("q") q: String? = null, @Query("split") split: String? = null): List<SessionDto>
    @POST("sessions") suspend fun createSession(@Body b: SessionBody): SessionDto
    @GET("sessions/{id}") suspend fun session(@Path("id") id: Int): SessionDetailDto
    @PUT("sessions/{id}") suspend fun updateSession(@Path("id") id: Int, @Body b: SessionBody): SessionDto
    @DELETE("sessions/{id}") suspend fun deleteSession(@Path("id") id: Int): OkResponse
    @POST("sessions/{id}/sets") suspend fun addSet(@Path("id") id: Int, @Body b: SetBody): SetDto
    @PUT("sessions/{id}/sets/{setId}") suspend fun updateSet(@Path("id") id: Int, @Path("setId") setId: Int, @Body b: SetBody): SetDto
    @DELETE("sessions/{id}/sets/{setId}") suspend fun deleteSet(@Path("id") id: Int, @Path("setId") setId: Int): OkResponse

    @GET("records") suspend fun records(@Query("q") q: String? = null, @Query("split") split: String? = null): List<RecordDto>
    @GET("records/{id}") suspend fun record(@Path("id") id: Int): RecordDto
    @POST("records") suspend fun createRecord(@Body b: RecordBody): RecordDto
    @PUT("records/{id}") suspend fun updateRecord(@Path("id") id: Int, @Body b: RecordBody): RecordDto
    @DELETE("records/{id}") suspend fun deleteRecord(@Path("id") id: Int): OkResponse

    @GET("runs") suspend fun runs(@Query("distance") distance: String? = null, @Query("q") q: String? = null): List<RunDto>
    @GET("runs/best") suspend fun bestRuns(): List<RunDto>
    @POST("runs") suspend fun createRun(@Body b: RunBody): RunDto
    @PUT("runs/{id}") suspend fun updateRun(@Path("id") id: Int, @Body b: RunBody): RunDto
    @DELETE("runs/{id}") suspend fun deleteRun(@Path("id") id: Int): OkResponse
}

/** Menempelkan Access Token (JWT) ke setiap request. */
class AuthInterceptor(private val tokens: TokenStore) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val req = chain.request().newBuilder().apply {
            tokens.accessToken?.let { header("Authorization", "Bearer $it") }
        }.build()
        return chain.proceed(req)
    }
}

/**
 * Dipanggil OkHttp saat server membalas 401. Menukar Refresh Token dengan token baru lalu mengulang request.
 * Jika refresh gagal, sesi dibersihkan dan pengguna kembali ke halaman login.
 */
class TokenAuthenticator(private val tokens: TokenStore, private val authApi: AuthApi) : Authenticator {
    override fun authenticate(route: Route?, response: Response): Request? {
        if (response.request.header("X-Retried") != null) return null
        synchronized(this) {
            val refresh = tokens.refreshToken ?: return null
            // Jika thread lain sudah memperbarui token, pakai token terbaru
            val current = tokens.accessToken
            val sent = response.request.header("Authorization")?.removePrefix("Bearer ")
            if (current != null && sent != null && current != sent) {
                return response.request.newBuilder().header("Authorization", "Bearer $current").header("X-Retried", "1").build()
            }
            val fresh = try {
                runBlocking { authApi.refresh(RefreshBody(refresh)) }
            } catch (e: Exception) {
                tokens.clear(); return null
            }
            tokens.save(fresh)
            return response.request.newBuilder().header("Authorization", "Bearer ${fresh.accessToken}").header("X-Retried", "1").build()
        }
    }
}

class Network(context: Context, val tokens: TokenStore) {
    val gson = Gson()
    private fun retrofit(client: OkHttpClient) = Retrofit.Builder()
        .baseUrl(ApiConfig.BASE_URL).client(client)
        .addConverterFactory(GsonConverterFactory.create(gson)).build()

    private val plain = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS).build()
    val authApi: AuthApi = retrofit(plain).create(AuthApi::class.java)

    private val secured = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS)
        .addInterceptor(AuthInterceptor(tokens))
        .authenticator(TokenAuthenticator(tokens, authApi))
        .build()
    val api: FitLogApi = retrofit(secured).create(FitLogApi::class.java)
}
