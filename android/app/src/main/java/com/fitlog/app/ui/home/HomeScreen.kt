package com.fitlog.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.fitlog.app.data.AuthRepository
import com.fitlog.app.data.RecordDto
import com.fitlog.app.data.RecordRepository
import com.fitlog.app.data.SessionDto
import com.fitlog.app.data.SessionRepository
import com.fitlog.app.data.Splits
import com.fitlog.app.ui.components.EmptyState
import com.fitlog.app.ui.components.ErrorBanner
import com.fitlog.app.ui.components.ExerciseRow
import com.fitlog.app.ui.components.FitCard
import com.fitlog.app.ui.components.LoadingBox
import com.fitlog.app.ui.components.SectionHeader
import com.fitlog.app.ui.components.formatKg
import com.fitlog.app.ui.nav.appViewModel
import com.fitlog.app.ui.theme.Fit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class HomeState(
    val sessions: List<SessionDto> = emptyList(),
    val records: List<RecordDto> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
) {
    /** Rotasi sederhana push → pull → legs → core berdasarkan sesi terakhir. */
    val suggestedSplit: String
        get() {
            val last = sessions.firstOrNull()?.split ?: return "push"
            val i = Splits.all.indexOf(last)
            return Splits.all[(i + 1) % Splits.all.size]
        }

    val sessionsThisWeek: Int
        get() {
            val from = LocalDate.now().minusDays(6)
            return sessions.count { runCatching { !LocalDate.parse(it.sessionDate).isBefore(from) }.getOrDefault(false) }
        }
}

class HomeViewModel(private val sessionRepo: SessionRepository, private val recordRepo: RecordRepository, auth: AuthRepository) : ViewModel() {
    val user = auth.user
    private val _state = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = _state

    fun refresh() = viewModelScope.launch {
        val s = sessionRepo.list(); val r = recordRepo.list()
        _state.update {
            it.copy(
                sessions = s.getOrDefault(emptyList()),
                records = r.getOrDefault(emptyList()).sortedByDescending { rec -> rec.achievedAt }.take(2),
                loading = false, error = s.exceptionOrNull()?.message ?: r.exceptionOrNull()?.message,
            )
        }
    }
}

@Composable
fun HomeScreen(onStart: (String) -> Unit, onOpenRecord: (Int) -> Unit, onSeeRecords: () -> Unit) {
    val vm = appViewModel { HomeViewModel(it.sessions, it.records, it.auth) }
    val ui by vm.state.collectAsStateWithLifecycle()
    val user by vm.user.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refresh() }
    val today = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMM", Locale("id", "ID")))
    val split = ui.suggestedSplit

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(today, color = Fit.Muted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text("Halo, ${user?.name?.substringBefore(' ') ?: ""}", color = Fit.Text, fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp)
                }
                Box(Modifier.size(44.dp).clip(CircleShape).background(Fit.Surface2), contentAlignment = Alignment.Center) {
                    Text(user?.name?.firstOrNull()?.uppercase() ?: "", color = Fit.Text, fontWeight = FontWeight.Bold)
                }
            }
        }
        item { ErrorBanner(ui.error) }
        item {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Fit.Accent).padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("HARI INI", color = Fit.Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
                    modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(Fit.Ink).padding(horizontal = 10.dp, vertical = 5.dp))
                Text(Splits.title(split), color = Fit.Ink, fontSize = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.5).sp)
                Text(Splits.muscles(split), color = Fit.Ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Box(
                    Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(14.dp)).background(Fit.Ink).clickable { onStart(split) },
                    contentAlignment = Alignment.Center,
                ) { Text("Mulai catat", color = Fit.Accent, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("Sesi 7 hari terakhir", ui.sessionsThisWeek.toString(), "sesi", Modifier.weight(1f))
                StatCard("Total sesi", ui.sessions.size.toString(), "sesi", Modifier.weight(1f))
            }
        }
        item { SectionHeader("Rekor terbaru", "Lihat semua", onSeeRecords) }
        if (ui.loading) item { LoadingBox() }
        else if (ui.records.isEmpty()) item { EmptyState("Belum ada rekor. Catat sesi pertamamu!") }
        items(ui.records, key = { it.id }) { r ->
            ExerciseRow(r.exerciseName ?: "Gerakan", "${r.muscleGroup} · ${Splits.title(r.split ?: "")}", "${formatKg(r.weightKg)} kg × ${r.reps}", Fit.split(r.split)) { onOpenRecord(r.id) }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, unit: String, modifier: Modifier) {
    Box(modifier) {
        FitCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(label, color = Fit.Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(value, color = Fit.Text, fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp)
                    Text(" $unit", color = Fit.Muted, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 5.dp))
                }
            }
        }
    }
}
