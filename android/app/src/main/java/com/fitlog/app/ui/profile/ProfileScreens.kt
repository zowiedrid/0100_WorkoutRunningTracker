package com.fitlog.app.ui.profile

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.fitlog.app.AppContainer
import com.fitlog.app.data.BackupFile
import com.fitlog.app.data.ExerciseBody
import com.fitlog.app.data.ExerciseDto
import com.fitlog.app.data.ExerciseRepository
import com.fitlog.app.data.RecordBody
import com.fitlog.app.data.RunBody
import com.fitlog.app.data.SessionDetailDto
import com.fitlog.app.data.Splits
import com.fitlog.app.data.UserDto
import com.fitlog.app.ui.components.ConfirmDialog
import com.fitlog.app.ui.components.Dot
import com.fitlog.app.ui.components.EmptyState
import com.fitlog.app.ui.components.ErrorBanner
import com.fitlog.app.ui.components.FitCard
import com.fitlog.app.ui.components.FitChip
import com.fitlog.app.ui.components.FitField
import com.fitlog.app.ui.components.LoadingBox
import com.fitlog.app.ui.components.PrimaryButton
import com.fitlog.app.ui.components.ScreenHeader
import com.fitlog.app.ui.components.SearchField
import com.fitlog.app.ui.components.SecondaryButton
import com.fitlog.app.ui.nav.appViewModel
import com.fitlog.app.ui.theme.Fit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import java.io.File

// ======================= Profil + file lokal =======================
data class ProfileState(
    val busy: Boolean = false,
    val message: String? = null,
    val error: String? = null,
    val avatarVersion: Int = 0,
    val lastBackup: String? = null,
)

class ProfileViewModel(private val c: AppContainer) : ViewModel() {
    val user: StateFlow<UserDto?> = c.auth.user
    private val _state = MutableStateFlow(ProfileState(lastBackup = c.files.latestBackup()?.name))
    val state: StateFlow<ProfileState> = _state

    fun avatarFile(): File? = c.files.avatarFile()
    fun dismiss() = _state.update { it.copy(message = null, error = null) }

    fun saveAvatar(uri: android.net.Uri) {
        val ok = c.files.saveAvatar(uri)
        _state.update { if (ok) it.copy(avatarVersion = it.avatarVersion + 1, message = "Foto profil disimpan di penyimpanan lokal") else it.copy(error = "Gagal menyimpan foto") }
    }

    /** Ekspor: ambil semua catatan dari server lalu tulis ke file JSON lokal. */
    fun export() = viewModelScope.launch {
        _state.update { it.copy(busy = true, message = null, error = null) }
        val recs = c.records.list(); val runs = c.runs.list(); val sess = c.sessions.list()
        val fail = recs.exceptionOrNull() ?: runs.exceptionOrNull() ?: sess.exceptionOrNull()
        if (fail != null) { _state.update { it.copy(busy = false, error = fail.message) }; return@launch }
        val details = mutableListOf<SessionDetailDto>()
        for (s in sess.getOrThrow()) c.sessions.detail(s.id).onSuccess { details += it }
        val file = c.files.writeBackup(BackupFile(c.files.nowIso(), recs.getOrThrow(), runs.getOrThrow(), details))
        _state.update { it.copy(busy = false, lastBackup = file.name, message = "Tersimpan: ${file.name} (${recs.getOrThrow().size} rekor, ${runs.getOrThrow().size} lari, ${details.size} sesi)") }
    }

    /** Impor: baca file backup terbaru lalu pulihkan rekor & lari yang belum ada di server. */
    fun import() = viewModelScope.launch {
        val file = c.files.latestBackup()
        if (file == null) { _state.update { it.copy(error = "Belum ada file backup. Ekspor dulu.") }; return@launch }
        val data = c.files.readBackup(file)
        if (data == null) { _state.update { it.copy(error = "File backup rusak atau tidak bisa dibaca") }; return@launch }
        _state.update { it.copy(busy = true, message = null, error = null) }
        var addedRecords = 0; var addedRuns = 0
        val existingRuns = c.runs.list().getOrDefault(emptyList()).map { Triple(it.distance, it.runDate, it.durationSeconds) }.toSet()
        for (r in data.records) c.records.create(RecordBody(r.exerciseId, r.weightKg, r.reps, r.sets, r.achievedAt)).onSuccess { addedRecords++ }
        for (r in data.runs) {
            val secs = r.durationSeconds ?: continue; val date = r.runDate ?: continue
            if (Triple(r.distance, date, secs) in existingRuns) continue
            c.runs.create(RunBody(r.distance, secs, date, r.notes)).onSuccess { addedRuns++ }
        }
        _state.update { it.copy(busy = false, message = "Dibaca dari ${file.name}: +$addedRecords rekor, +$addedRuns lari dipulihkan") }
    }

    fun logout(onDone: () -> Unit) = viewModelScope.launch { c.auth.logout(); onDone() }
}

@Composable
fun ProfileScreen(onAdmin: () -> Unit, onLoggedOut: () -> Unit) {
    val vm = appViewModel { ProfileViewModel(it) }
    val ui by vm.state.collectAsStateWithLifecycle()
    val user by vm.user.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(vm::saveAvatar) }
    val avatar: ImageBitmap? = remember(ui.avatarVersion) { vm.avatarFile()?.let { BitmapFactory.decodeFile(it.absolutePath)?.asImageBitmap() } }
    var confirmLogout by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        ScreenHeader("Profil")
        ErrorBanner(ui.error, vm::dismiss)
        ui.message?.let { m ->
            Text(m, color = Fit.Accent, fontSize = 13.sp, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Fit.Accent.copy(alpha = 0.1f)).padding(12.dp))
        }
        FitCard {
            Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(64.dp).clip(CircleShape).background(Fit.Accent), contentAlignment = Alignment.Center) {
                    if (avatar != null) Image(avatar, "Foto profil", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    else Text(user?.name?.firstOrNull()?.uppercase() ?: "?", color = Fit.Ink, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.size(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(user?.name ?: "", color = Fit.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(user?.email ?: "", color = Fit.Muted, fontSize = 13.sp)
                    Text((user?.role ?: "").uppercase(), color = Fit.Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
                        modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(Fit.Surface2).padding(horizontal = 9.dp, vertical = 3.dp))
                }
            }
        }
        Section("DATA & FILE LOKAL") {
            SettingRow(Icons.Filled.Download, "Ekspor catatan", "Simpan JSON ke penyimpanan perangkat", enabled = !ui.busy) { vm.export() }
            SettingRow(Icons.Filled.Upload, "Impor catatan", ui.lastBackup?.let { "Baca kembali: $it" } ?: "Belum ada file backup", enabled = !ui.busy) { vm.import() }
            SettingRow(Icons.Filled.Image, "Foto profil", "Disimpan di penyimpanan lokal") {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        }
        // Role-based UI: bagian ini hanya muncul untuk admin
        if (user?.isAdmin == true) {
            Section("ADMIN") { SettingRow(Icons.Filled.AdminPanelSettings, "Kelola pustaka gerakan", "Hanya terlihat oleh peran admin", onClick = onAdmin) }
        }
        SecondaryButton("Keluar", { confirmLogout = true }, Modifier.fillMaxWidth(), danger = true)
    }
    if (confirmLogout) ConfirmDialog("Keluar dari akun?", "Kamu perlu masuk lagi untuk melihat catatan.", "Keluar",
        onConfirm = { confirmLogout = false; vm.logout(onLoggedOut) }, onDismiss = { confirmLogout = false })
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, color = Fit.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        FitCard { Column { content() } }
    }
}

@Composable
private fun SettingRow(icon: ImageVector, title: String, sub: String, enabled: Boolean = true, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Fit.Surface2), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Fit.Accent, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.size(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Fit.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(sub, color = Fit.Muted, fontSize = 12.sp)
        }
        Icon(Icons.Filled.ChevronRight, null, tint = Fit.Muted, modifier = Modifier.size(18.dp))
    }
}

// ======================= Admin: pustaka gerakan (CRUDS) =======================
data class AdminState(
    val items: List<ExerciseDto> = emptyList(), val query: String = "", val split: String? = null,
    val loading: Boolean = true, val error: String? = null,
)

class AdminExercisesViewModel(private val repo: ExerciseRepository) : ViewModel() {
    private val _state = MutableStateFlow(AdminState())
    val state: StateFlow<AdminState> = _state
    private var job: Job? = null

    fun refresh(debounce: Boolean = false) {
        job?.cancel()
        job = viewModelScope.launch {
            if (debounce) delay(300)
            _state.update { it.copy(loading = true) }
            val s = _state.value
            repo.list(s.query, s.split)
                .onSuccess { l -> _state.update { it.copy(items = l, loading = false, error = null) } }
                .onFailure { e -> _state.update { it.copy(loading = false, error = e.message) } }
        }
    }

    fun setQuery(q: String) { _state.update { it.copy(query = q) }; refresh(true) }
    fun setSplit(s: String?) { _state.update { it.copy(split = s) }; refresh() }
    fun dismiss() = _state.update { it.copy(error = null) }

    fun save(id: Int?, body: ExerciseBody) = viewModelScope.launch {
        val r = if (id == null) repo.create(body) else repo.update(id, body)
        r.onSuccess { refresh() }.onFailure { e -> _state.update { it.copy(error = e.message) } }
    }

    fun delete(id: Int) = viewModelScope.launch {
        repo.delete(id).onSuccess { refresh() }.onFailure { e -> _state.update { it.copy(error = e.message) } }
    }
}

@Composable
fun AdminExercisesScreen(onBack: () -> Unit) {
    val vm = appViewModel { AdminExercisesViewModel(it.exercises) }
    val ui by vm.state.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<ExerciseDto?>(null) }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<ExerciseDto?>(null) }
    LaunchedEffect(Unit) { vm.refresh() }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenHeader("Pustaka Gerakan", "Mode admin · ${ui.items.size} gerakan", onBack = onBack) }
        item { SearchField(ui.query, vm::setQuery, "Cari gerakan…") }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FitChip("Semua", ui.split == null) { vm.setSplit(null) } }
                items(Splits.all) { s -> FitChip(Splits.title(s), ui.split == s) { vm.setSplit(s) } }
            }
        }
        item { ErrorBanner(ui.error, vm::dismiss) }
        if (ui.loading && ui.items.isEmpty()) item { LoadingBox() } else if (ui.items.isEmpty()) item { EmptyState("Tidak ada gerakan.") }
        items(ui.items, key = { it.id }) { ex ->
            FitCard {
                Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Dot(Fit.split(ex.split)); Spacer(Modifier.size(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(ex.name, color = Fit.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("${ex.muscleGroup} · ${Splits.title(ex.split)}" + if (ex.ownerId != null) " · milik user" else "", color = Fit.Muted, fontSize = 13.sp)
                    }
                    IconButton(onClick = { editing = ex }) { Icon(Icons.Filled.Edit, "Ubah", tint = Fit.Muted, modifier = Modifier.size(18.dp)) }
                    IconButton(onClick = { deleting = ex }) { Icon(Icons.Filled.Delete, "Hapus", tint = Fit.Danger, modifier = Modifier.size(18.dp)) }
                }
            }
        }
        item { Spacer(Modifier.height(4.dp)); PrimaryButton("Tambah gerakan", onClick = { adding = true }) }
    }

    if (adding) ExerciseDialog("Tambah gerakan", null, { adding = false }) { vm.save(null, it.copy(global = true)); adding = false }
    editing?.let { ex -> ExerciseDialog("Ubah gerakan", ex, { editing = null }) { vm.save(ex.id, it); editing = null } }
    deleting?.let { ex -> ConfirmDialog("Hapus ${ex.name}?", "Rekor dan set yang memakai gerakan ini ikut terhapus.",
        onConfirm = { vm.delete(ex.id); deleting = null }, onDismiss = { deleting = null }) }
}

@Composable
private fun ExerciseDialog(title: String, initial: ExerciseDto?, onDismiss: () -> Unit, onSave: (ExerciseBody) -> Unit) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var muscle by remember { mutableStateOf(initial?.muscleGroup.orEmpty()) }
    var split by remember { mutableStateOf(initial?.split ?: "push") }
    var submitted by remember { mutableStateOf(false) }
    val nameErr = if (name.trim().length < 2) "Minimal 2 karakter" else null
    val muscleErr = if (muscle.isBlank()) "Wajib diisi" else null
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Fit.Surface, title = { Text(title, color = Fit.Text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FitField("Nama gerakan", name, { name = it }, error = if (submitted) nameErr else null)
                FitField("Kelompok otot", muscle, { muscle = it }, error = if (submitted) muscleErr else null)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(Splits.all) { s -> FitChip(Splits.title(s), split == s) { split = s } } }
            }
        },
        confirmButton = {
            TextButton(onClick = { submitted = true; if (nameErr == null && muscleErr == null) onSave(ExerciseBody(name.trim(), muscle.trim(), split)) }) {
                Text("Simpan", color = Fit.Accent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = Fit.Text) } },
    )
}
