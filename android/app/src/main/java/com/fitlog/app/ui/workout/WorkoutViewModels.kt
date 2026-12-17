package com.fitlog.app.ui.workout

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fitlog.app.data.ExerciseDto
import com.fitlog.app.data.ExerciseRepository
import com.fitlog.app.data.RecordDto
import com.fitlog.app.data.RecordRepository
import com.fitlog.app.data.SessionBody
import com.fitlog.app.data.SessionDetailDto
import com.fitlog.app.data.SessionDto
import com.fitlog.app.data.SessionRepository
import com.fitlog.app.data.SetBody
import com.fitlog.app.ui.components.todayIso
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// ---------------- Daftar sesi + search ----------------
data class WorkoutState(
    val sessions: List<SessionDto> = emptyList(),
    val query: String = "",
    val loading: Boolean = true,
    val error: String? = null,
)

class WorkoutViewModel(private val repo: SessionRepository) : ViewModel() {
    private val _state = MutableStateFlow(WorkoutState())
    val state: StateFlow<WorkoutState> = _state
    private var job: Job? = null

    fun refresh(debounce: Boolean = false) {
        job?.cancel()
        job = viewModelScope.launch {
            if (debounce) delay(300)
            _state.update { it.copy(loading = true) }
            repo.list(q = _state.value.query)
                .onSuccess { l -> _state.update { it.copy(sessions = l, loading = false, error = null) } }
                .onFailure { e -> _state.update { it.copy(loading = false, error = e.message) } }
        }
    }

    fun setQuery(q: String) { _state.update { it.copy(query = q) }; refresh(debounce = true) }

    fun delete(id: Int) = viewModelScope.launch {
        repo.delete(id).onSuccess { refresh() }.onFailure { e -> _state.update { it.copy(error = e.message) } }
    }

    fun dismissError() = _state.update { it.copy(error = null) }
}

// ---------------- Detail split: gerakan + PB ----------------
data class SplitState(
    val exercises: List<ExerciseDto> = emptyList(),
    val records: Map<Int, RecordDto> = emptyMap(),
    val muscle: String? = null,
    val loading: Boolean = true,
    val error: String? = null,
) {
    val muscles get() = exercises.map { it.muscleGroup }.distinct()
    val visible get() = if (muscle == null) exercises else exercises.filter { it.muscleGroup == muscle }
}

class SplitViewModel(
    private val split: String,
    private val exercises: ExerciseRepository,
    private val records: RecordRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(SplitState())
    val state: StateFlow<SplitState> = _state

    fun refresh() = viewModelScope.launch {
        _state.update { it.copy(loading = true) }
        val ex = exercises.list(split = split)
        val rec = records.list(split = split)
        _state.update {
            it.copy(
                exercises = ex.getOrDefault(emptyList()),
                records = rec.getOrDefault(emptyList()).associateBy { r -> r.exerciseId },
                loading = false, error = ex.exceptionOrNull()?.message ?: rec.exceptionOrNull()?.message,
            )
        }
    }

    fun selectMuscle(m: String?) = _state.update { it.copy(muscle = m) }
}

// ---------------- Catat sesi ----------------
class SetDraft(kg: String = "", reps: String = "") {
    var kg = androidx.compose.runtime.mutableStateOf(kg)
    var reps = androidx.compose.runtime.mutableStateOf(reps)
}

data class LogState(
    val exercises: List<ExerciseDto> = emptyList(),
    val records: Map<Int, RecordDto> = emptyMap(),
    val expanded: Int? = null,
    val notes: String = "",
    val loading: Boolean = true,
    val saving: Boolean = false,
    val error: String? = null,
)

class LogSessionViewModel(
    private val split: String,
    private val exerciseRepo: ExerciseRepository,
    private val recordRepo: RecordRepository,
    private val sessionRepo: SessionRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(LogState())
    val state: StateFlow<LogState> = _state
    val drafts = mutableStateMapOf<Int, androidx.compose.runtime.snapshots.SnapshotStateList<SetDraft>>()

    init {
        viewModelScope.launch {
            val ex = exerciseRepo.list(split = split)
            val rec = recordRepo.list(split = split)
            _state.update {
                it.copy(
                    exercises = ex.getOrDefault(emptyList()),
                    records = rec.getOrDefault(emptyList()).associateBy { r -> r.exerciseId },
                    loading = false, error = ex.exceptionOrNull()?.message,
                )
            }
        }
    }

    fun toggle(id: Int) {
        _state.update { it.copy(expanded = if (it.expanded == id) null else id) }
        if (drafts[id].isNullOrEmpty()) drafts[id] = mutableStateListOf(SetDraft())
    }

    fun addSet(id: Int) {
        val list = drafts.getOrPut(id) { mutableStateListOf() }
        val last = list.lastOrNull()
        list.add(SetDraft(last?.kg?.value ?: "", last?.reps?.value ?: ""))
    }

    fun removeSet(id: Int, index: Int) { drafts[id]?.removeAt(index) }
    fun setNotes(v: String) = _state.update { it.copy(notes = v) }
    fun dismissError() = _state.update { it.copy(error = null) }

    /** True jika ada set dengan beban di atas PB yang tersimpan untuk gerakan itu. */
    fun beatsPb(exerciseId: Int): Boolean {
        val pb = _state.value.records[exerciseId]?.weightKg ?: return false
        return drafts[exerciseId].orEmpty().any { (it.kg.value.replace(',', '.').toDoubleOrNull() ?: 0.0) > pb }
    }

    fun filledCount() = drafts.values.sumOf { l -> l.count { it.kg.value.isNotBlank() && it.reps.value.isNotBlank() } }

    fun save(onDone: (newPbCount: Int) -> Unit) {
        val payload = mutableListOf<SetBody>()
        for ((exId, list) in drafts) for ((i, d) in list.withIndex()) {
            if (d.kg.value.isBlank() && d.reps.value.isBlank()) continue
            val kg = d.kg.value.replace(',', '.').toDoubleOrNull()
            val reps = d.reps.value.toIntOrNull()
            val name = _state.value.exercises.firstOrNull { it.id == exId }?.name ?: "gerakan"
            if (kg == null || kg < 0 || kg > 1000) { _state.update { it.copy(error = "Beban set ${i + 1} di $name tidak valid (0-1000 kg)") }; return }
            if (reps == null || reps !in 1..200) { _state.update { it.copy(error = "Rep set ${i + 1} di $name harus 1-200") }; return }
            payload += SetBody(exId, reps, kg)
        }
        if (payload.isEmpty()) { _state.update { it.copy(error = "Isi minimal satu set") }; return }
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            val s = sessionRepo.create(SessionBody(split, todayIso(), _state.value.notes.ifBlank { null }))
            val session = s.getOrElse { e -> _state.update { it.copy(saving = false, error = e.message) }; return@launch }
            var newPb = 0
            for (p in payload) {
                val r = sessionRepo.addSet(session.id, p)
                r.onSuccess { if (it.newPersonalRecord == true) newPb++ }
                    .onFailure { e -> _state.update { it.copy(saving = false, error = e.message) }; return@launch }
            }
            _state.update { it.copy(saving = false) }
            onDone(newPb)
        }
    }
}

// ---------------- Detail sesi: baca, ubah, hapus ----------------
data class SessionDetailState(
    val detail: SessionDetailDto? = null,
    val loading: Boolean = true,
    val error: String? = null,
)

class SessionDetailViewModel(private val id: Int, private val repo: SessionRepository) : ViewModel() {
    private val _state = MutableStateFlow(SessionDetailState())
    val state: StateFlow<SessionDetailState> = _state

    fun refresh() = viewModelScope.launch {
        repo.detail(id)
            .onSuccess { d -> _state.update { it.copy(detail = d, loading = false, error = null) } }
            .onFailure { e -> _state.update { it.copy(loading = false, error = e.message) } }
    }

    fun updateSet(setId: Int, exerciseId: Int, reps: Int, kg: Double) = viewModelScope.launch {
        repo.updateSet(id, setId, SetBody(exerciseId, reps, kg)).onSuccess { refresh() }
            .onFailure { e -> _state.update { it.copy(error = e.message) } }
    }

    fun deleteSet(setId: Int) = viewModelScope.launch {
        repo.deleteSet(id, setId).onSuccess { refresh() }.onFailure { e -> _state.update { it.copy(error = e.message) } }
    }

    fun updateSession(date: String, notes: String) = viewModelScope.launch {
        val d = _state.value.detail ?: return@launch
        repo.update(id, SessionBody(d.split, date, notes.ifBlank { null })).onSuccess { refresh() }
            .onFailure { e -> _state.update { it.copy(error = e.message) } }
    }

    fun deleteSession(onDone: () -> Unit) = viewModelScope.launch {
        repo.delete(id).onSuccess { onDone() }.onFailure { e -> _state.update { it.copy(error = e.message) } }
    }

    fun dismissError() = _state.update { it.copy(error = null) }
}
