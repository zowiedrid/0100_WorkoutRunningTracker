package com.fitlog.app.ui.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.fitlog.app.ui.auth.LoginScreen
import com.fitlog.app.ui.auth.RegisterScreen
import com.fitlog.app.ui.components.FitBottomBar
import com.fitlog.app.ui.components.bottomTabs
import com.fitlog.app.ui.theme.Fit

/** Seluruh navigasi memakai Navigation Compose (NavHost) dalam satu Activity. */
object Routes {
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val HOME = "home"
    const val WORKOUT = "workout"
    const val RECORDS = "records"
    const val RUNS = "runs"
    const val PROFILE = "profile"
    const val ADMIN = "admin"
    fun split(s: String) = "split/$s"
    fun log(s: String) = "log/$s"
    fun session(id: Int) = "session/$id"
    fun record(id: Int) = "record/$id"
    fun runForm(id: Int?) = "runform?runId=${id ?: -1}"
}

private fun NavHostController.goTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

private fun NavHostController.goLogin() = navigate(Routes.LOGIN) { popUpTo(0) { inclusive = true } }

@Composable
fun AppNav() {
    val nav = rememberNavController()
    val container = appContainer()
    val user by container.tokens.user.collectAsStateWithLifecycle()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val tabRoutes = bottomTabs.map { it.route }
    val start = if (container.auth.hasSession) Routes.HOME else Routes.LOGIN

    // Jika refresh token gagal (sesi berakhir), kembali ke login otomatis
    LaunchedEffect(user, route) {
        if (user == null && route != null && route != Routes.LOGIN && route != Routes.REGISTER) nav.goLogin()
    }

    Scaffold(
        containerColor = Fit.Bg,
        bottomBar = { if (route in tabRoutes) FitBottomBar(route) { nav.goTab(it) } },
    ) { inner ->
        NavHost(nav, startDestination = start, modifier = Modifier.fillMaxSize().background(Fit.Bg).padding(inner)) {
            composable(Routes.LOGIN) {
                LoginScreen(
                    onLoggedIn = { nav.navigate(Routes.HOME) { popUpTo(Routes.LOGIN) { inclusive = true } } },
                    onRegister = { nav.navigate(Routes.REGISTER) },
                )
            }
            composable(Routes.REGISTER) {
                RegisterScreen(
                    onRegistered = { nav.navigate(Routes.HOME) { popUpTo(Routes.LOGIN) { inclusive = true } } },
                    onBack = { nav.popBackStack() },
                )
            }
            // Placeholder sementara hingga layar Beranda selesai di Minggu 6
            composable(Routes.HOME) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Beranda (${user?.name.orEmpty()})", color = Fit.Text)
                }
            }
        }
    }
}
