package com.fitlog.app

import android.app.Application
import com.fitlog.app.data.AuthRepository
import com.fitlog.app.data.ExerciseRepository
import com.fitlog.app.data.FileStorage
import com.fitlog.app.data.Network
import com.fitlog.app.data.RecordRepository
import com.fitlog.app.data.RunRepository
import com.fitlog.app.data.SessionRepository
import com.fitlog.app.data.TokenStore

/** Wadah dependensi sederhana (manual DI) yang dibuat sekali saat aplikasi mulai. */
class AppContainer(app: Application) {
    val tokens = TokenStore(app)
    private val network = Network(app, tokens)
    val auth = AuthRepository(network, tokens)
    val exercises = ExerciseRepository(network.api)
    val sessions = SessionRepository(network.api)
    val records = RecordRepository(network.api)
    val runs = RunRepository(network.api)
    val files = FileStorage(app)
}

class FitLogApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
