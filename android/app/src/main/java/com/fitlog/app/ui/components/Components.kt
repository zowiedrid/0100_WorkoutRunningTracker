package com.fitlog.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fitlog.app.ui.theme.Fit
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------- Format helper ----------
fun todayIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

fun formatKg(v: Double): String = if (v % 1.0 == 0.0) v.toInt().toString() else v.toString()

fun formatDuration(totalSeconds: Int): String {
    val h = totalSeconds / 3600; val m = (totalSeconds % 3600) / 60; val s = totalSeconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

fun formatPace(secPerKm: Int): String = "%d:%02d /km".format(secPerKm / 60, secPerKm % 60)

/** Mengubah "jj:mm:ss" atau "mm:ss" menjadi detik; null jika format salah. */
fun parseDuration(text: String): Int? {
    val p = text.trim().split(":")
    if (p.size !in 2..3 || p.any { it.isEmpty() || !it.all(Char::isDigit) }) return null
    val n = p.map { it.toInt() }
    val secs = if (n.size == 3) n[0] * 3600 + n[1] * 60 + n[2] else n[0] * 60 + n[1]
    return if (n.drop(1).any { it > 59 }) null else secs
}

// ---------- Tombol ----------
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, loading: Boolean = false, enabled: Boolean = true) {
    Button(
        onClick = onClick, enabled = enabled && !loading, shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth().height(52.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Fit.Accent, contentColor = Fit.Ink,
            disabledContainerColor = Fit.Accent.copy(alpha = 0.4f), disabledContentColor = Fit.Ink,
        ),
    ) {
        if (loading) CircularProgressIndicator(Modifier.size(20.dp), color = Fit.Ink, strokeWidth = 2.dp)
        else Text(text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, danger: Boolean = false) {
    OutlinedButton(
        onClick = onClick, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, Fit.Border),
        modifier = modifier.height(52.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = if (danger) Fit.Danger else Fit.Text),
    ) { Text(text, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
}

// ---------- Input ----------
@Composable
fun FitField(
    label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier,
    placeholder: String = "", keyboard: KeyboardType = KeyboardType.Text, password: Boolean = false,
    error: String? = null, singleLine: Boolean = true, minLines: Int = 1,
) {
    Column(modifier.fillMaxWidth()) {
        Text(label.uppercase(), color = Fit.Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.8.sp)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = value, onValueChange = onChange, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(placeholder, color = Fit.Muted) },
            singleLine = singleLine, minLines = minLines, isError = error != null,
            shape = RoundedCornerShape(12.dp),
            keyboardOptions = KeyboardOptions(keyboardType = keyboard),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            supportingText = error?.let { { Text(it, color = Fit.Danger) } },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Fit.Surface, unfocusedContainerColor = Fit.Surface, errorContainerColor = Fit.Surface,
                focusedBorderColor = Fit.Accent, unfocusedBorderColor = Fit.Border, errorBorderColor = Fit.Danger,
                focusedTextColor = Fit.Text, unfocusedTextColor = Fit.Text, cursorColor = Fit.Accent,
            ),
        )
    }
}

@Composable
fun SearchField(value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value, onValueChange = onChange, modifier = modifier.fillMaxWidth(), singleLine = true,
        placeholder = { Text(placeholder, color = Fit.Muted) },
        leadingIcon = { Icon(Icons.Filled.Search, null, tint = Fit.Muted) },
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Fit.Surface, unfocusedContainerColor = Fit.Surface,
            focusedBorderColor = Fit.Accent, unfocusedBorderColor = Fit.Border,
            focusedTextColor = Fit.Text, unfocusedTextColor = Fit.Text, cursorColor = Fit.Accent,
        ),
    )
}

// ---------- Struktur layar ----------
@Composable
fun ScreenHeader(title: String, subtitle: String? = null, onBack: (() -> Unit)? = null, trailing: @Composable (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth()) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(40.dp).clip(CircleShape).background(Fit.Surface),
            ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Kembali", tint = Fit.Text) }
            Spacer(Modifier.height(8.dp))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.headlineLarge, color = Fit.Text)
            trailing?.invoke()
        }
        if (subtitle != null) {
            Spacer(Modifier.height(6.dp))
            Text(subtitle, color = Fit.Muted, fontSize = 14.sp)
        }
    }
}

@Composable
fun SectionHeader(title: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, color = Fit.Text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        if (action != null) Text(action, color = Fit.Muted, fontSize = 13.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier.clickable(enabled = onAction != null) { onAction?.invoke() })
    }
}

@Composable
fun FitCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, borderColor: Color = Fit.Border, content: @Composable () -> Unit) {
    val base = modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Fit.Surface)
        .border(1.dp, borderColor, RoundedCornerShape(16.dp))
    Box(if (onClick != null) base.clickable(onClick = onClick) else base) { content() }
}

@Composable
fun FitChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(99.dp)
    Box(
        Modifier.clip(shape).background(if (selected) Fit.Accent else Fit.Surface)
            .border(1.dp, if (selected) Fit.Accent else Fit.Border, shape)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
    ) { Text(label, color = if (selected) Fit.Ink else Fit.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun Dot(color: Color, size: Int = 10) = Box(Modifier.size(size.dp).clip(CircleShape).background(color))

/** Baris gerakan dengan PB di kanan; padanan komponen "ExerciseRow" di Figma. */
@Composable
fun ExerciseRow(name: String, sub: String, pb: String?, dot: Color, onClick: () -> Unit) {
    FitCard(onClick = onClick) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Dot(dot)
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(name, color = Fit.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(sub, color = Fit.Muted, fontSize = 13.sp)
            }
            if (pb != null) Text(pb, color = Fit.Accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Icon(Icons.Filled.ChevronRight, null, tint = Fit.Muted, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun LoadingBox() = Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
    CircularProgressIndicator(color = Fit.Accent)
}

@Composable
fun EmptyState(text: String) = Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
    Text(text, color = Fit.Muted, fontSize = 14.sp)
}

@Composable
fun ErrorBanner(message: String?, onDismiss: (() -> Unit)? = null) {
    if (message == null) return
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Fit.Danger.copy(alpha = 0.12f))
            .border(1.dp, Fit.Danger.copy(alpha = 0.5f), RoundedCornerShape(12.dp)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(message, color = Fit.Danger, fontSize = 13.sp, modifier = Modifier.weight(1f))
        if (onDismiss != null) TextButton(onClick = onDismiss) { Text("Tutup", color = Fit.Danger) }
    }
}

@Composable
fun ConfirmDialog(title: String, text: String, confirmLabel: String = "Hapus", onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = Fit.Surface,
        title = { Text(title, color = Fit.Text) }, text = { Text(text, color = Fit.Muted) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel, color = Fit.Danger, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = Fit.Text) } },
    )
}

// ---------- Bottom bar ----------
data class Tab(val route: String, val label: String, val icon: ImageVector)

val bottomTabs = listOf(
    Tab("home", "Beranda", Icons.Filled.Home),
    Tab("workout", "Latihan", Icons.Filled.FormatListBulleted),
    Tab("records", "Rekor", Icons.Filled.EmojiEvents),
    Tab("runs", "Lari", Icons.Filled.DirectionsRun),
    Tab("profile", "Profil", Icons.Filled.Person),
)

@Composable
fun FitBottomBar(currentRoute: String?, onSelect: (String) -> Unit) {
    NavigationBar(containerColor = Fit.Surface) {
        bottomTabs.forEach { tab ->
            NavigationBarItem(
                selected = currentRoute == tab.route, onClick = { onSelect(tab.route) },
                icon = { Icon(tab.icon, tab.label) },
                label = { Text(tab.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Fit.Accent, selectedTextColor = Fit.Accent,
                    unselectedIconColor = Fit.Muted, unselectedTextColor = Fit.Muted,
                    indicatorColor = Color.Transparent,
                ),
            )
        }
    }
}
