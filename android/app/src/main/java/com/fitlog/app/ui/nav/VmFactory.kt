package com.fitlog.app.ui.nav

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.fitlog.app.AppContainer
import com.fitlog.app.FitLogApp

@Composable
fun appContainer(): AppContainer = (LocalContext.current.applicationContext as FitLogApp).container

/** Membuat ViewModel dengan dependensi dari AppContainer. Key opsional agar tiap argumen navigasi punya instance sendiri. */
@Composable
inline fun <reified VM : ViewModel> appViewModel(key: String? = null, crossinline create: (AppContainer) -> VM): VM {
    val container = appContainer()
    return viewModel(key = key, factory = viewModelFactory { initializer { create(container) } })
}
