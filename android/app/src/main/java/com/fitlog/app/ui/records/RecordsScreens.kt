package com.fitlog.app.ui.records

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.fitlog.app.data.ExerciseDto
import com.fitlog.app.data.ExerciseRepository
import com.fitlog.app.data.RecordBody
import com.fitlog.app.data.RecordDto
import com.fitlog.app.data.RecordRepository
import com.fitlog.app.data.Splits
import com.fitlog.app.ui.components.ConfirmDialog
import com.fitlog.app.ui.components.EmptyState
import com.fitlog.app.ui.components.ErrorBanner
import com.fitlog.app.ui.components.ExerciseRow
import com.fitlog.app.ui.components.FitCard
import com.fitlog.app.ui.components.FitChip
import com.fitlog.app.ui.components.FitField
import com.fitlog.app.ui.components.LoadingBox
import com.fitlog.app.ui.components.PrimaryButton
import com.fitlog.app.ui.components.ScreenHeader
import com.fitlog.app.ui.components.SearchField
import com.fitlog.app.ui.components.SecondaryButton
import com.fitlog.app.ui.components.formatKg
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

// ============ ViewModel: daftar rekor (Create, Read, Update, Delete, Search) ============
data class RecordsState(
    val records: List<RecordDto> = emptyList(),
    val exercises: List<ExerciseDto> = emptyList(),
    val query: String = "",
    val split: String? = null,
    val loading: Boolean = true,
    val error: String? = null,
)

class RecordsViewModel(private val repo: RecordRepository, private val exerciseRepo: ExerciseRepository) : ViewModel() {
    private val _state = MutableStateFlow(RecordsState())
    val state: StateFlow<RecordsState> = _state
    private var job: Job? = null

    fun refresh(debounce: Boolean = false) {
        job?.cancel()
        job = viewModelScope.launch {
            if (debounce) delay(300)
            _state.update { it.copy(loading = true) }
            val s = _state.value
            val r = repo.list(s.query, s.split)
            val e = exerciseRepo.list()
            _state.update {
                it.copy(records = r.getOrDefault(emptyList()), exercises = e.getOrDefault(it.exercises), loading = false, error = r.exceptionOrNull()?.message)
            }
        }
    }

    fun setQuery(q: String) { _state.update { it.copy(query = q) }; refresh(true) }
    fun setSplit(s: String?) { _state.update { it.copy(split = s) }; refresh() }
    fun dismissError() = _state.update { it.copy(error = null) }

    fun create(b: RecordBody) = viewModelScope.launch {
        repo.create(b).onSuccess { refresh() }.onFailure { e -> _state.update { it.copy(error = e.message) } }
    }
}

data class RecordDetailState(val record: RecordDto? = null, val loading: Boolean = true, val error: String? = null)

class RecordDetailViewModel(private val id: Int, private val repo: RecordRepository) : ViewModel() {
    private val _state = MutableStateFlow(RecordDetailState())
    val state: StateFlow<RecordDetailState> = _state

    fun refresh() = viewModelScope.launch {
        repo.detail(id).onSuccess { r -> _state.update { it.copy(record = r, loading = false, error = null) } }
            .onFailure { e -> _state.update { it.copy(loading = false, error = e.message) } }
    }

    fun update(b: RecordBody) = viewModelScope.launch {
        repo.update(id, b).onSuccess { refresh() }.onFailure { e -> _state.update { it.copy(error = e.message) } }
    }

    fun delete(onDone: () -> Unit) = viewModelScope.launch {
        repo.delete(id).onSuccess { onDone() }.onFailure { e -> _state.update { it.copy(error = e.message) } }
    }

    fun dismissError() = _state.update { it.copy(error = null) }
}

// ============ Layar daftar rekor ============
@Composable
fun RecordsScreen(onOpen: (Int) -> Unit) {
    val vm = appViewModel { RecordsViewModel(it.records, it.exercises) }
    val ui by vm.state.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.refresh() }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { ScreenHeader("Rekor Gerakan", "PB tiap gerakan, dikelompokkan per latihan.") }
        item { SearchField(ui.query, vm::setQuery, "Cari gerakan…") }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FitChip("Semua", ui.split == null) { vm.setSplit(null) } }
                items(Splits.all) { s -> FitChip(Splits.title(s), ui.split == s) { vm.setSplit(s) } }
            }
        }
        item { ErrorBanner(ui.error, vm::dismissError) }
        if (ui.loading && ui.records.isEmpty()) item { LoadingBox() }
        else if (ui.records.isEmpty()) item { EmptyState("Belum ada rekor. Catat sesi atau tambah rekor manual.") }
        items(ui.records, key = { it.id }) { r ->
            ExerciseRow(r.exerciseName ?: "Gerakan", "${r.muscleGroup ?: ""} · ${r.achievedAt}", "${formatKg(r.weightKg)} kg × ${r.reps}", Fit.split(r.split)) { onOpen(r.id) }
        }
        item { PrimaryButton("Tambah rekor", onClick = { showAdd = true }) }
    }

    if (showAdd) {
        val taken = ui.records.map { it.exerciseId }.toSet()
        RecordDialog(
            title = "Tambah rekor", exercises = ui.exercises.filter { it.id !in taken }, initial = null,
            onDismiss = { showAdd = false }, onSave = { vm.create(it); showAdd = false },
        )
    }
}

// ============ Dialog tambah/ubah rekor dengan validasi ============
@Composable
fun RecordDialog(title: String, exercises: List<ExerciseDto>, initial: RecordDto?, onDismiss: () -> Unit, onSave: (RecordBody) -> Unit) {
    var exerciseId by remember { mutableStateOf(initial?.exerciseId ?: exercises.firstOrNull()?.id) }
    var kg by remember { mutableStateOf(initial?.let { formatKg(it.weightKg) } ?: "") }
    var reps by remember { mutableStateOf(initial?.reps?.toString() ?: "") }
    var sets by remember { mutableStateOf(initial?.sets?.toString() ?: "3") }
    var date by remember { mutableStateOf(initial?.achievedAt ?: todayIso()) }
    var query by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }

    val kgV = kg.replace(',', '.').toDoubleOrNull()
    val repV = reps.toIntOrNull(); val setV = sets.toIntOrNull()
    val kgErr = if (kgV == null || kgV <= 0 || kgV > 1000) "Isi 0-1000 kg" else null
    val repErr = if (repV == null || repV !in 1..200) "Isi 1-200" else null
    val setErr = if (setV == null || setV !in 1..50) "Isi 1-50" else null
    val dateErr = if (runCatching { LocalDate.parse(date) }.isFailure) "Format yyyy-MM-dd" else null
    val exErr = if (exerciseId == null) "Pilih gerakan" else null

    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Fit.Surface,
        title = { Text(title, color = Fit.Text) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (initial == null) {
                    SearchField(query, { query = it }, "Cari gerakan…")
                    val shown = exercises.filter { it.name.contains(query, true) }.take(6)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        shown.forEach { ex ->
                            FitChip("${ex.name} · ${ex.muscleGroup}", exerciseId == ex.id) { exerciseId = ex.id }
                        }
                        if (shown.isEmpty()) Text("Tidak ada gerakan tersisa.", color = Fit.Muted, fontSize = 13.sp)
                        if (submitted && exErr != null) Text(exErr, color = Fit.Danger, fontSize = 12.sp)
                    }
                } else Text(initial.exerciseName ?: "", color = Fit.Text, fontWeight = FontWeight.Bold)
                FitField("Beban (kg)", kg, { kg = it }, keyboard = KeyboardType.Decimal, error = if (submitted) kgErr else null)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FitField("Rep", reps, { reps = it }, Modifier.weight(1f), keyboard = KeyboardType.Number, error = if (submitted) repErr else null)
                    FitField("Set", sets, { sets = it }, Modifier.weight(1f), keyboard = KeyboardType.Number, error = if (submitted) setErr else null)
                }
                FitField("Tanggal", date, { date = it }, error = if (submitted) dateErr else null)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                submitted = true
                if (listOf(kgErr, repErr, setErr, dateErr, exErr).all { it == null })
                    onSave(RecordBody(exerciseId!!, kgV!!, repV!!, setV!!, date))
            }) { Text("Simpan", color = Fit.Accent, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = Fit.Text) } },
    )
}

// ============ Detail rekor ============
@Composable
fun RecordDetailScreen(id: Int, onBack: () -> Unit) {
    val vm = appViewModel(key = "record-$id") { RecordDetailViewModel(id, it.records) }
    val ui by vm.state.collectAsStateWithLifecycle()
    var edit by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.refresh() }
    val r = ui.record

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ScreenHeader(r?.exerciseName ?: "Rekor", r?.let { "${it.muscleGroup} · ${Splits.title(it.split ?: "")}" }, onBack = onBack)
        ErrorBanner(ui.error, vm::dismissError)
        if (ui.loading) LoadingBox()
        if (r != null) {
            FitCard(borderColor = Fit.Accent) {
                Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("REKOR PRIBADI", color = Fit.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(formatKg(r.weightKg), color = Fit.Accent, fontSize = 72.sp, fontWeight = FontWeight.Bold, letterSpacing = (-4).sp, lineHeight = 76.sp)
                        Text("kg", color = Fit.Muted, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp, bottom = 12.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("${r.reps} rep", "${r.sets} set", r.achievedAt).forEach { m ->
                            Text(m, color = Fit.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(Fit.Surface2).padding(horizontal = 10.dp, vertical = 5.dp))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SecondaryButton("Edit PB", { edit = true }, Modifier.weight(1f))
                        SecondaryButton("Hapus", { confirm = true }, Modifier.weight(1f), danger = true)
                    }
                }
            }
            val hist = r.history.orEmpty()
            FitCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Beban tertinggi per sesi (kg)", color = Fit.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    if (hist.isEmpty()) Text("Belum ada riwayat sesi untuk gerakan ini.", color = Fit.Muted, fontSize = 13.sp)
                    else BarChart(hist.map { it.date.takeLast(5).replace('-', '/') to it.topWeightKg })
                }
            }
            hist.lastOrNull()?.let { h ->
                FitCard {
                    Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text(h.date, color = Fit.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text("${h.sets} set · top ${formatKg(h.topWeightKg)} kg", color = Fit.Muted, fontSize = 13.sp)
                        }
                        Text("Vol. ${formatKg(h.volumeKg)} kg", color = Fit.Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (edit && r != null) RecordDialog("Edit rekor", emptyList(), r, { edit = false }) { vm.update(it.copy(exerciseId = r.exerciseId)); edit = false }
    if (confirm) ConfirmDialog("Hapus rekor?", "PB ${r?.exerciseName} akan dihapus. Riwayat sesi tidak ikut terhapus.",
        onConfirm = { confirm = false; vm.delete(onBack) }, onDismiss = { confirm = false })
}

@Composable
fun BarChart(points: List<Pair<String, Double>>) {
    val max = points.maxOf { it.second }.coerceAtLeast(1.0)
    val min = (points.minOf { it.second } * 0.6)
    Row(Modifier.fillMaxWidth().height(160.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
        points.forEachIndexed { i, (label, v) ->
            val last = i == points.lastIndex
            val frac = (((v - min) / (max - min).coerceAtLeast(1.0)).toFloat() * 0.8f + 0.2f)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                Text(formatKg(v), color = if (last) Fit.Accent else Fit.Muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Box(Modifier.fillMaxWidth(0.7f).height((100 * frac).dp).clip(RoundedCornerShape(6.dp)).background(if (last) Fit.Accent else Fit.Surface2))
                Spacer(Modifier.height(4.dp))
                Text(label, color = Fit.Muted, fontSize = 10.sp, textAlign = TextAlign.Center)
            }
        }
    }
}
