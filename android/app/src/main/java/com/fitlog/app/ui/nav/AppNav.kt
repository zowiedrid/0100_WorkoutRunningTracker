package com.fitlog.app.ui.nav

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.fitlog.app.ui.auth.LoginScreen
import com.fitlog.app.ui.auth.RegisterScreen
import com.fitlog.app.ui.components.FitBottomBar
import com.fitlog.app.ui.components.bottomTabs
import com.fitlog.app.ui.home.HomeScreen
import com.fitlog.app.ui.profile.AdminExercisesScreen
import com.fitlog.app.ui.profile.ProfileScreen
import com.fitlog.app.ui.records.RecordDetailScreen
import com.fitlog.app.ui.records.RecordsScreen
import com.fitlog.app.ui.runs.AddRunScreen
import com.fitlog.app.ui.runs.RunsScreen
import com.fitlog.app.ui.theme.Fit
import com.fitlog.app.ui.workout.LogSessionScreen
import com.fitlog.app.ui.workout.SessionDetailScreen
import com.fitlog.app.ui.workout.SplitDetailScreen
import com.fitlog.app.ui.workout.WorkoutScreen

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
    val context = LocalContext.current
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
            composable(Routes.HOME) {
                HomeScreen(onStart = { nav.navigate(Routes.log(it)) }, onOpenRecord = { nav.navigate(Routes.record(it)) }, onSeeRecords = { nav.goTab(Routes.RECORDS) })
            }
            composable(Routes.WORKOUT) {
                WorkoutScreen(onOpenSplit = { nav.navigate(Routes.split(it)) }, onOpenSession = { nav.navigate(Routes.session(it)) })
            }
            composable(Routes.RECORDS) { RecordsScreen(onOpen = { nav.navigate(Routes.record(it)) }) }
            composable(Routes.RUNS) { RunsScreen(onAdd = { nav.navigate(Routes.runForm(null)) }, onEdit = { nav.navigate(Routes.runForm(it)) }) }
            composable(Routes.PROFILE) { ProfileScreen(onAdmin = { nav.navigate(Routes.ADMIN) }, onLoggedOut = { nav.goLogin() }) }

            composable("split/{split}", listOf(navArgument("split") { type = NavType.StringType })) { e ->
                val s = e.arguments?.getString("split").orEmpty()
                SplitDetailScreen(s, onBack = { nav.popBackStack() }, onLog = { nav.navigate(Routes.log(s)) }, onOpenRecord = { nav.navigate(Routes.record(it)) })
            }
            composable("log/{split}", listOf(navArgument("split") { type = NavType.StringType })) { e ->
                val s = e.arguments?.getString("split").orEmpty()
                LogSessionScreen(s, onBack = { nav.popBackStack() }, onSaved = { newPb ->
                    Toast.makeText(context, if (newPb > 0) "Sesi tersimpan · $newPb PB baru!" else "Sesi tersimpan", Toast.LENGTH_SHORT).show()
                    // Bersihkan layar catat/split dulu, baru pindah tab. Tanpa ini, status tab yang
                    // tersimpan ikut memulihkan tumpukan lama sehingga tombol Beranda kembali ke Latihan.
                    nav.popBackStack(Routes.HOME, inclusive = false)
                    nav.goTab(Routes.WORKOUT)
                })
            }
            composable("session/{id}", listOf(navArgument("id") { type = NavType.IntType })) { e ->
                SessionDetailScreen(e.arguments?.getInt("id") ?: 0, onBack = { nav.popBackStack() })
            }
            composable("record/{id}", listOf(navArgument("id") { type = NavType.IntType })) { e ->
                RecordDetailScreen(e.arguments?.getInt("id") ?: 0, onBack = { nav.popBackStack() })
            }
            composable("runform?runId={runId}", listOf(navArgument("runId") { type = NavType.IntType; defaultValue = -1 })) { e ->
                val id = e.arguments?.getInt("runId") ?: -1
                AddRunScreen(runId = id.takeIf { it > 0 }, onBack = { nav.popBackStack() })
            }
            // Role-based: hanya admin yang melihat tombol menuju layar ini, dan server tetap memvalidasi peran
            composable(Routes.ADMIN) {
                if (user?.isAdmin == true) AdminExercisesScreen(onBack = { nav.popBackStack() })
                else LaunchedEffect(Unit) { nav.popBackStack() }
            }
        }
    }
}
