package com.fitlog.app.data

import android.content.Context
import com.google.gson.Gson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Menyimpan token & profil pengguna di SharedPreferences (file lokal privat aplikasi). */
class TokenStore(context: Context) {
    private val prefs = context.getSharedPreferences("fitlog_session", Context.MODE_PRIVATE)
    private val gson = Gson()

    @Volatile var accessToken: String? = prefs.getString("access", null)
        private set
    @Volatile var refreshToken: String? = prefs.getString("refresh", null)
        private set

    private val _user = MutableStateFlow(prefs.getString("user", null)?.let { gson.fromJson(it, UserDto::class.java) })
    val user: StateFlow<UserDto?> = _user

    fun save(r: AuthResponse) {
        accessToken = r.accessToken; refreshToken = r.refreshToken
        prefs.edit().putString("access", r.accessToken).putString("refresh", r.refreshToken)
            .putString("user", gson.toJson(r.user)).apply()
        _user.value = r.user
    }

    fun clear() {
        accessToken = null; refreshToken = null
        prefs.edit().clear().apply()
        _user.value = null
    }
}
