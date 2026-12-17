package com.fitlog.app.ui.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.TextStyle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fitlog.app.data.Splits
import com.fitlog.app.ui.components.ConfirmDialog
import com.fitlog.app.ui.components.Dot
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
import com.fitlog.app.ui.components.SectionHeader
import com.fitlog.app.ui.components.formatKg
import com.fitlog.app.ui.nav.appViewModel
import com.fitlog.app.ui.theme.Fit
import java.time.LocalDate

private val ScreenPad = Modifier.padding(horizontal = 24.dp)

// ======================= Daftar latihan (split + sesi) =======================
@Composable
fun WorkoutScreen(onOpenSplit: (String) -> Unit, onOpenSession: (Int) -> Unit) {
    val vm = appViewModel { WorkoutViewModel(it.sessions) }
    val ui by vm.state.collectAsStateWithLifecycle()
    var toDelete by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit) { vm.refresh() }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { ScreenHeader("Latihan", "Pilih split, lalu catat setiap gerakan.") }
        item { SearchField(ui.query, vm::setQuery, "Cari sesi atau gerakan…") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Splits.all.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        pair.forEach { s -> SplitCard(s, Modifier.weight(1f)) { onOpenSplit(s) } }
                    }
                }
            }
        }
        item { SectionHeader(if (ui.query.isBlank()) "Sesi terakhir" else "Hasil pencarian") }
        item { ErrorBanner(ui.error, vm::dismissError) }
        if (ui.loading && ui.sessions.isEmpty()) item { LoadingBox() }
        else if (ui.sessions.isEmpty()) item { EmptyState(if (ui.query.isBlank()) "Belum ada sesi. Pilih split untuk mulai mencatat." else "Tidak ada sesi yang cocok.") }
        items(ui.sessions, key = { it.id }) { s ->
            FitCard(onClick = { onOpenSession(s.id) }) {
                Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Dot(Fit.split(s.split))
                    Spacer(Modifier.size(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(Splits.title(s.split), color = Fit.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("${s.sessionDate} · ${s.exerciseCount ?: 0} gerakan · ${s.setCount ?: 0} set", color = Fit.Muted, fontSize = 13.sp)
                    }
                    IconButton(onClick = { toDelete = s.id }) { Icon(Icons.Filled.Delete, "Hapus sesi", tint = Fit.Danger, modifier = Modifier.size(20.dp)) }
                }
            }
        }
    }
    toDelete?.let { id ->
        ConfirmDialog("Hapus sesi?", "Semua set di sesi ini ikut terhapus. PB yang sudah tercatat tidak berubah.",
            onConfirm = { vm.delete(id); toDelete = null }, onDismiss = { toDelete = null })
    }
}

@Composable
private fun SplitCard(split: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(Fit.Surface).border(1.dp, Fit.Border, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Dot(Fit.split(split))
        Text(Splits.title(split), color = Fit.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(Splits.muscles(split), color = Fit.Muted, fontSize = 13.sp, minLines = 2)
    }
}

// ======================= Detail split =======================
@Composable
fun SplitDetailScreen(split: String, onBack: () -> Unit, onLog: () -> Unit, onOpenRecord: (Int) -> Unit) {
    val vm = appViewModel(key = "split-$split") { SplitViewModel(split, it.exercises, it.records) }
    val ui by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refresh() }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { ScreenHeader(Splits.title(split), Splits.muscles(split), onBack = onBack) }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FitChip("Semua", ui.muscle == null) { vm.selectMuscle(null) } }
                items(ui.muscles) { m -> FitChip(m, ui.muscle == m) { vm.selectMuscle(m) } }
            }
        }
        item { ErrorBanner(ui.error) }
        if (ui.loading) item { LoadingBox() }
        items(ui.visible, key = { it.id }) { ex ->
            val pr = ui.records[ex.id]
            ExerciseRow(
                name = ex.name, sub = ex.muscleGroup + if (ex.ownerId != null) " · pribadi" else "",
                pb = pr?.let { "${formatKg(it.weightKg)} kg × ${it.reps}" }, dot = Fit.split(split),
                onClick = { if (pr != null) onOpenRecord(pr.id) },
            )
        }
        item { PrimaryButton("Catat sesi ${Splits.title(split)}", onClick = onLog) }
    }
}

// ======================= Catat sesi =======================
@Composable
private fun NumberBox(value: String, onChange: (String) -> Unit, modifier: Modifier, decimal: Boolean) {
    OutlinedTextField(
        value = value, onValueChange = { v -> onChange(v.filter { c -> c.isDigit() || (decimal && (c == '.' || c == ',')) }.take(6)) },
        modifier = modifier, singleLine = true, shape = RoundedCornerShape(12.dp),
        textStyle = TextStyle(color = Fit.Text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center),
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Fit.Surface2, unfocusedContainerColor = Fit.Surface2,
            focusedBorderColor = Fit.Accent, unfocusedBorderColor = Fit.Border, cursorColor = Fit.Accent,
        ),
    )
}

@Composable
fun LogSessionScreen(split: String, onBack: () -> Unit, onSaved: (Int) -> Unit) {
    val vm = appViewModel(key = "log-$split") { LogSessionViewModel(split, it.exercises, it.records, it.sessions) }
    val ui by vm.state.collectAsStateWithLifecycle()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { ScreenHeader("Catat sesi", "${Splits.title(split)} · ${com.fitlog.app.ui.components.todayIso()}", onBack = onBack) }
        item { ErrorBanner(ui.error, vm::dismissError) }
        if (ui.loading) item { LoadingBox() }
        items(ui.exercises, key = { it.id }) { ex ->
            val open = ui.expanded == ex.id
            val sets = vm.drafts[ex.id].orEmpty()
            val pr = ui.records[ex.id]
            FitCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth().clickable { vm.toggle(ex.id) }, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(ex.name, color = Fit.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            val filled = sets.count { it.kg.value.isNotBlank() && it.reps.value.isNotBlank() }
                            Text("$filled set" + (pr?.let { " · PB ${formatKg(it.weightKg)} kg × ${it.reps}" } ?: " · belum ada PB"), color = Fit.Muted, fontSize = 13.sp)
                        }
                        Icon(if (open) Icons.Filled.Close else Icons.Filled.Add, null, tint = Fit.Accent)
                    }
                    if (open) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("SET", color = Fit.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.size(width = 32.dp, height = 14.dp))
                            Text("KG", color = Fit.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                            Text("REP", color = Fit.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                            Spacer(Modifier.size(32.dp))
                        }
                        sets.forEachIndexed { i, d ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(32.dp).clip(CircleShape).background(Fit.Surface2), contentAlignment = Alignment.Center) {
                                    Text("${i + 1}", color = Fit.Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                                NumberBox(d.kg.value, { d.kg.value = it }, Modifier.weight(1f), decimal = true)
                                NumberBox(d.reps.value, { d.reps.value = it }, Modifier.weight(1f), decimal = false)
                                IconButton(onClick = { vm.removeSet(ex.id, i) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Filled.Delete, "Hapus set", tint = Fit.Muted, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        if (vm.beatsPb(ex.id)) Text("↑ Beban baru terdeteksi. PB ${ex.name} akan diperbarui.", color = Fit.Accent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Row(
                            Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, Fit.Border, RoundedCornerShape(12.dp)).clickable { vm.addSet(ex.id) },
                            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Add, null, tint = Fit.Muted, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Tambah set", color = Fit.Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
        item { FitField("Catatan sesi", ui.notes, vm::setNotes, placeholder = "Mis. bahu kanan agak tegang…", singleLine = false, minLines = 2) }
        item { PrimaryButton("Simpan sesi", onClick = { vm.save(onSaved) }, loading = ui.saving) }
    }
}

// ======================= Detail sesi =======================
@Composable
fun SessionDetailScreen(id: Int, onBack: () -> Unit) {
    val vm = appViewModel(key = "session-$id") { com.fitlog.app.ui.workout.SessionDetailViewModel(id, it.sessions) }
    val ui by vm.state.collectAsStateWithLifecycle()
    var editSession by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var editSet by remember { mutableStateOf<com.fitlog.app.data.SetDto?>(null) }
    var deleteSet by remember { mutableStateOf<com.fitlog.app.data.SetDto?>(null) }
    LaunchedEffect(Unit) { vm.refresh() }
    val d = ui.detail

    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            ScreenHeader(d?.let { Splits.title(it.split) } ?: "Sesi", d?.sessionDate, onBack = onBack, trailing = {
                Row {
                    IconButton(onClick = { editSession = true }, enabled = d != null) { Icon(Icons.Filled.Edit, "Ubah sesi", tint = Fit.Text) }
                    IconButton(onClick = { confirmDelete = true }, enabled = d != null) { Icon(Icons.Filled.Delete, "Hapus sesi", tint = Fit.Danger) }
                }
            })
        }
        item { ErrorBanner(ui.error, vm::dismissError) }
        if (ui.loading) item { LoadingBox() }
        if (d != null) {
            if (!d.notes.isNullOrBlank()) item { FitCard { Text(d.notes, color = Fit.Text, fontSize = 14.sp, modifier = Modifier.padding(16.dp)) } }
            val grouped = d.sets.groupBy { it.exerciseName ?: "Gerakan" }
            if (grouped.isEmpty()) item { EmptyState("Sesi ini belum punya set.") }
            grouped.forEach { (name, sets) ->
                item(key = "h-$name") { Text(name, color = Fit.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
                items(sets, key = { it.id }) { s ->
                    FitCard {
                        Row(Modifier.padding(start = 16.dp, top = 6.dp, bottom = 6.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Set ${s.setNo}", color = Fit.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Text("${formatKg(s.weightKg)} kg × ${s.reps}", color = Fit.Accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { editSet = s }) { Icon(Icons.Filled.Edit, "Ubah set", tint = Fit.Muted, modifier = Modifier.size(18.dp)) }
                            IconButton(onClick = { deleteSet = s }) { Icon(Icons.Filled.Delete, "Hapus set", tint = Fit.Danger, modifier = Modifier.size(18.dp)) }
                        }
                    }
                }
            }
        }
    }

    if (editSession && d != null) {
        var date by remember { mutableStateOf(d.sessionDate) }
        var notes by remember { mutableStateOf(d.notes.orEmpty()) }
        val dateOk = runCatching { LocalDate.parse(date) }.isSuccess
        AlertDialog(
            onDismissRequest = { editSession = false }, containerColor = Fit.Surface,
            title = { Text("Ubah sesi", color = Fit.Text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    FitField("Tanggal (yyyy-MM-dd)", date, { date = it }, error = if (dateOk) null else "Format tanggal salah")
                    FitField("Catatan", notes, { notes = it }, singleLine = false, minLines = 2)
                }
            },
            confirmButton = { TextButton(enabled = dateOk, onClick = { vm.updateSession(date, notes); editSession = false }) { Text("Simpan", color = Fit.Accent, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { editSession = false }) { Text("Batal", color = Fit.Text) } },
        )
    }
    if (confirmDelete) ConfirmDialog("Hapus sesi?", "Sesi dan semua setnya akan dihapus permanen.",
        onConfirm = { confirmDelete = false; vm.deleteSession(onBack) }, onDismiss = { confirmDelete = false })
    deleteSet?.let { s -> ConfirmDialog("Hapus set ${s.setNo}?", "${formatKg(s.weightKg)} kg × ${s.reps} akan dihapus.",
        onConfirm = { vm.deleteSet(s.id); deleteSet = null }, onDismiss = { deleteSet = null }) }
    editSet?.let { s ->
        var kg by remember(s.id) { mutableStateOf(formatKg(s.weightKg)) }
        var reps by remember(s.id) { mutableStateOf(s.reps.toString()) }
        val kgV = kg.replace(',', '.').toDoubleOrNull(); val repV = reps.toIntOrNull()
        val ok = kgV != null && kgV in 0.0..1000.0 && repV != null && repV in 1..200
        AlertDialog(
            onDismissRequest = { editSet = null }, containerColor = Fit.Surface,
            title = { Text("Ubah set ${s.setNo}", color = Fit.Text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    FitField("Beban (kg)", kg, { kg = it }, keyboard = KeyboardType.Decimal, error = if (kgV == null || kgV !in 0.0..1000.0) "0-1000 kg" else null)
                    FitField("Rep", reps, { reps = it }, keyboard = KeyboardType.Number, error = if (repV == null || repV !in 1..200) "1-200 rep" else null)
                }
            },
            confirmButton = { TextButton(enabled = ok, onClick = { vm.updateSet(s.id, s.exerciseId, repV!!, kgV!!); editSet = null }) { Text("Simpan", color = Fit.Accent, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { editSet = null }) { Text("Batal", color = Fit.Text) } },
        )
    }
}
