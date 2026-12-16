package com.fitlog.app.ui.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitlog.app.data.AuthRepository
import com.fitlog.app.ui.components.ErrorBanner
import com.fitlog.app.ui.components.FitField
import com.fitlog.app.ui.components.PrimaryButton
import com.fitlog.app.ui.components.ScreenHeader
import com.fitlog.app.ui.nav.appViewModel
import com.fitlog.app.ui.theme.Fit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class AuthUiState(
    val loading: Boolean = false,
    val error: String? = null,
    val nameError: String? = null,
    val emailError: String? = null,
    val passwordError: String? = null,
    val confirmError: String? = null,
)

class AuthViewModel(private val repo: AuthRepository) : ViewModel() {
    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state

    private val emailRe = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

    fun login(email: String, password: String, onSuccess: () -> Unit) {
        val e = if (!emailRe.matches(email.trim())) "Format email tidak valid" else null
        val p = if (password.isEmpty()) "Kata sandi wajib diisi" else null
        if (e != null || p != null) { _state.value = AuthUiState(emailError = e, passwordError = p); return }
        _state.value = AuthUiState(loading = true)
        viewModelScope.launch {
            repo.login(email, password)
                .onSuccess { _state.value = AuthUiState(); onSuccess() }
                .onFailure { _state.value = AuthUiState(error = it.message) }
        }
    }

    fun register(name: String, email: String, password: String, confirm: String, onSuccess: () -> Unit) {
        val n = if (name.trim().length < 2) "Nama minimal 2 karakter" else null
        val e = if (!emailRe.matches(email.trim())) "Format email tidak valid" else null
        val p = if (password.length < 8) "Kata sandi minimal 8 karakter" else null
        val c = if (confirm != password) "Kata sandi tidak sama" else null
        if (listOf(n, e, p, c).any { it != null }) {
            _state.value = AuthUiState(nameError = n, emailError = e, passwordError = p, confirmError = c); return
        }
        _state.value = AuthUiState(loading = true)
        viewModelScope.launch {
            repo.register(name, email, password)
                .onSuccess { _state.value = AuthUiState(); onSuccess() }
                .onFailure { _state.value = AuthUiState(error = it.message) }
        }
    }

    fun clearError() { _state.value = _state.value.copy(error = null) }
}

@Composable
fun LoginScreen(onLoggedIn: () -> Unit, onRegister: () -> Unit) {
    val vm = appViewModel { AuthViewModel(it.auth) }
    val ui by vm.state.collectAsStateWithLifecycle()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(48.dp))
        Text("WORKOUT & RUNNING TRACKER", color = Fit.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Row(verticalAlignment = Alignment.Bottom) {
            Text("70", color = Fit.Accent, fontSize = 120.sp, fontWeight = FontWeight.Bold, letterSpacing = (-6).sp, lineHeight = 120.sp)
            Text("kg", color = Fit.Muted, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp, bottom = 20.dp))
        }
        Text("12 rep × 3 set. Rekor dadamu, tercatat rapi.", color = Fit.Muted, fontSize = 15.sp)
        Spacer(Modifier.height(12.dp))
        ErrorBanner(ui.error, vm::clearError)
        FitField("Email", email, { email = it }, placeholder = "nama@email.com", keyboard = KeyboardType.Email, error = ui.emailError)
        FitField("Kata sandi", password, { password = it }, placeholder = "••••••••", password = true, error = ui.passwordError)
        PrimaryButton("Masuk", onClick = { vm.login(email, password, onLoggedIn) }, loading = ui.loading)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Text("Belum punya akun? ", color = Fit.Muted, fontSize = 14.sp)
            Text("Daftar", color = Fit.Accent, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onRegister))
        }
    }
}

@Composable
fun RegisterScreen(onRegistered: () -> Unit, onBack: () -> Unit) {
    val vm = appViewModel { AuthViewModel(it.auth) }
    val ui by vm.state.collectAsStateWithLifecycle()
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ScreenHeader("Buat akun", "Mulai catat latihanmu hari ini.", onBack = onBack)
        ErrorBanner(ui.error, vm::clearError)
        FitField("Nama lengkap", name, { name = it }, error = ui.nameError)
        FitField("Email", email, { email = it }, keyboard = KeyboardType.Email, error = ui.emailError)
        FitField("Kata sandi", password, { password = it }, placeholder = "Minimal 8 karakter", password = true, error = ui.passwordError)
        FitField("Ulangi kata sandi", confirm, { confirm = it }, password = true, error = ui.confirmError)
        PrimaryButton("Daftar", onClick = { vm.register(name, email, password, confirm, onRegistered) }, loading = ui.loading)
        Text("Akun baru dibuat dengan peran User.", color = Fit.Muted, fontSize = 12.sp)
    }
}
