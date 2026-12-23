package com.fitlog.app.ui.runs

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.fitlog.app.data.RunBody
import com.fitlog.app.data.RunDto
import com.fitlog.app.data.RunRepository
import com.fitlog.app.ui.components.ConfirmDialog
import com.fitlog.app.ui.components.EmptyState
import com.fitlog.app.ui.components.ErrorBanner
import com.fitlog.app.ui.components.FitCard
import com.fitlog.app.ui.components.FitChip
import com.fitlog.app.ui.components.FitField
import com.fitlog.app.ui.components.LoadingBox
import com.fitlog.app.ui.components.PrimaryButton
import com.fitlog.app.ui.components.ScreenHeader
import com.fitlog.app.ui.components.SearchField
import com.fitlog.app.ui.components.SectionHeader
import com.fitlog.app.ui.components.formatDuration
import com.fitlog.app.ui.components.formatPace
import com.fitlog.app.ui.components.parseDuration
import com.fitlog.app.ui.components.todayIso
import com.fitlog.app.ui.nav.appViewModel
import com.fitlog.app.ui.theme.Fit
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

val DISTANCES = listOf("5K", "10K", "21K", "42K")
private val KM = mapOf("5K" to 5.0, "10K" to 10.0, "21K" to 21.0975, "42K" to 42.195)

fun paceFor(distance: String, seconds: Int): Int = Math.round(seconds / (KM[distance] ?: 1.0)).toInt()

// ================= ViewModel daftar =================
data class RunsState(
    val best: List<RunDto> = emptyList(),
    val runs: List<RunDto> = emptyList(),
    val query: String = "",
    val loading: Boolean = true,
    val error: String? = null,
)

class RunsViewModel(private val repo: RunRepository) : ViewModel() {
    private val _state = MutableStateFlow(RunsState())
    val state: StateFlow<RunsState> = _state
    private var job: Job? = null

    fun refresh(debounce: Boolean = false) {
        job?.cancel()
        job = viewModelScope.launch {
            if (debounce) delay(300)
            _state.update { it.copy(loading = true) }
            val b = repo.best(); val l = repo.list(q = _state.value.query)
            _state.update {
                it.copy(best = b.getOrDefault(emptyList()), runs = l.getOrDefault(emptyList()), loading = false,
                    error = b.exceptionOrNull()?.message ?: l.exceptionOrNull()?.message)
            }
        }
    }

    fun setQuery(q: String) { _state.update { it.copy(query = q) }; refresh(true) }
    fun delete(id: Int) = viewModelScope.launch {
        repo.delete(id).onSuccess { refresh() }.onFailure { e -> _state.update { it.copy(error = e.message) } }
    }
    fun dismissError() = _state.update { it.copy(error = null) }
}

// ================= ViewModel form tambah/ubah =================
data class RunFormState(
    val distance: String = "5K", val date: String = todayIso(), val time: String = "", val notes: String = "",
    val loading: Boolean = false, val saving: Boolean = false, val error: String? = null,
    val timeError: String? = null, val dateError: String? = null,
) {
    val seconds get() = parseDuration(time)
    val pace get() = seconds?.let { paceFor(distance, it) }
}

class RunFormViewModel(private val runId: Int?, private val repo: RunRepository) : ViewModel() {
    private val _state = MutableStateFlow(RunFormState(loading = runId != null))
    val state: StateFlow<RunFormState> = _state

    init {
        if (runId != null) viewModelScope.launch {
            repo.list().onSuccess { list ->
                list.firstOrNull { it.id == runId }?.let { r ->
                    _state.update { it.copy(distance = r.distance, date = r.runDate ?: todayIso(), time = formatDuration(r.durationSeconds ?: 0).let { t -> if (t.count { c -> c == ':' } == 1) "00:$t" else t }, notes = r.notes.orEmpty(), loading = false) }
                } ?: _state.update { it.copy(loading = false, error = "Catatan tidak ditemukan") }
            }.onFailure { e -> _state.update { it.copy(loading = false, error = e.message) } }
        }
    }

    fun setDistance(d: String) = _state.update { it.copy(distance = d) }
    fun setDate(v: String) = _state.update { it.copy(date = v, dateError = null) }
    fun setTime(v: String) = _state.update { it.copy(time = v, timeError = null) }
    fun setNotes(v: String) = _state.update { it.copy(notes = v) }
    fun dismissError() = _state.update { it.copy(error = null) }

    fun save(onDone: () -> Unit) {
        val s = _state.value
        val secs = s.seconds
        val te = when {
            secs == null -> "Format waktu jj:mm:ss, contoh 00:24:10"
            secs < 300 || secs > 86400 -> "Waktu tidak masuk akal (5 menit - 24 jam)"
            else -> null
        }
        val de = if (runCatching { LocalDate.parse(s.date) }.isFailure) "Format tanggal yyyy-MM-dd" else null
        if (te != null || de != null) { _state.update { it.copy(timeError = te, dateError = de) }; return }
        _state.update { it.copy(saving = true) }
        val body = RunBody(s.distance, secs!!, s.date, s.notes.ifBlank { null })
        viewModelScope.launch {
            val r = if (runId == null) repo.create(body) else repo.update(runId, body)
            r.onSuccess { _state.update { it.copy(saving = false) }; onDone() }
                .onFailure { e -> _state.update { it.copy(saving = false, error = e.message) } }
        }
    }
}

// ================= Layar daftar =================
@Composable
fun RunsScreen(onAdd: () -> Unit, onEdit: (Int) -> Unit) {
    val vm = appViewModel { RunsViewModel(it.runs) }
    val ui by vm.state.collectAsStateWithLifecycle()
    var toDelete by remember { mutableStateOf<RunDto?>(null) }
    LaunchedEffect(Unit) { vm.refresh() }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { ScreenHeader("Rekor Lari", "Waktu terbaik untuk tiap jarak.") }
        item { ErrorBanner(ui.error, vm::dismissError) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DISTANCES.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        pair.forEach { d -> BestCard(d, ui.best.firstOrNull { it.distance == d }, Modifier.weight(1f)) }
                    }
                }
            }
        }
        item { SectionHeader("Riwayat lari") }
        item { SearchField(ui.query, vm::setQuery, "Cari catatan…") }
        if (ui.loading && ui.runs.isEmpty()) item { LoadingBox() }
        else if (ui.runs.isEmpty()) item { EmptyState("Belum ada catatan lari.") }
        items(ui.runs, key = { it.id ?: 0 }) { r ->
            FitCard {
                Row(Modifier.padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${r.distance} · ${formatDuration(r.durationSeconds ?: 0)}", color = Fit.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("${r.runDate} · pace ${formatPace(r.paceSecondsPerKm ?: 0)}", color = Fit.Muted, fontSize = 13.sp)
                    }
                    IconButton(onClick = { r.id?.let(onEdit) }) { Icon(Icons.Filled.Edit, "Ubah", tint = Fit.Muted, modifier = Modifier.size(18.dp)) }
                    IconButton(onClick = { toDelete = r }) { Icon(Icons.Filled.Delete, "Hapus", tint = Fit.Danger, modifier = Modifier.size(18.dp)) }
                }
            }
        }
        item { PrimaryButton("Tambah catatan lari", onClick = onAdd) }
    }
    toDelete?.let { r ->
        ConfirmDialog("Hapus catatan lari?", "${r.distance} · ${formatDuration(r.durationSeconds ?: 0)} pada ${r.runDate} akan dihapus.",
            onConfirm = { r.id?.let(vm::delete); toDelete = null }, onDismiss = { toDelete = null })
    }
}

@Composable
private fun BestCard(distance: String, best: RunDto?, modifier: Modifier) {
    val empty = best?.durationSeconds == null
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(Fit.Surface).border(1.dp, Fit.Border, RoundedCornerShape(20.dp)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(distance, color = if (empty) Fit.Muted else Fit.Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
            modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(Fit.Surface2).padding(horizontal = 10.dp, vertical = 4.dp))
        Text(if (empty) "—" else formatDuration(best!!.durationSeconds!!), color = if (empty) Fit.Muted else Fit.Text, fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp)
        Text(if (empty) "Belum ada rekor" else "Pace ${formatPace(best!!.paceSecondsPerKm ?: 0)}", color = Fit.Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Text(if (empty) " " else best!!.runDate.orEmpty(), color = Fit.Muted, fontSize = 12.sp)
    }
}

// ================= Layar form =================
@Composable
fun AddRunScreen(runId: Int?, onBack: () -> Unit) {
    val vm = appViewModel(key = "run-form-$runId") { RunFormViewModel(runId, it.runs) }
    val ui by vm.state.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ScreenHeader(if (runId == null) "Catat lari" else "Ubah catatan", "Pilih jarak, lalu isi waktu tempuh.", onBack = onBack)
        ErrorBanner(ui.error, vm::dismissError)
        if (ui.loading) LoadingBox() else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(DISTANCES) { d -> FitChip(d, ui.distance == d) { vm.setDistance(d) } }
            }
            FitField("Tanggal", ui.date, vm::setDate, error = ui.dateError)
            FitField("Waktu (jj:mm:ss)", ui.time, vm::setTime, placeholder = "00:24:10", keyboard = KeyboardType.Number, error = ui.timeError)
            FitCard(borderColor = Fit.Accent) {
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Pace otomatis", color = Fit.Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Text(ui.pace?.let { formatPace(it) } ?: "—", color = Fit.Accent, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            FitField("Catatan", ui.notes, vm::setNotes, placeholder = "Cuaca, rute, kondisi badan…", singleLine = false, minLines = 2)
            PrimaryButton("Simpan catatan", onClick = { vm.save(onBack) }, loading = ui.saving)
        }
        Spacer(Modifier.size(8.dp))
    }
}
