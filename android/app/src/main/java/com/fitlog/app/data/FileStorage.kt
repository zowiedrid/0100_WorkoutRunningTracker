package com.fitlog.app.data

import android.content.Context
import android.net.Uri
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Persyaratan "File Storage": simpan & baca file lokal.
 * - Backup catatan sebagai JSON di penyimpanan privat aplikasi (filesDir/backups).
 * - Foto profil disalin dari galeri ke filesDir/avatar.jpg.
 */
class FileStorage(private val context: Context) {
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()
    private val backupDir get() = File(context.filesDir, "backups").apply { mkdirs() }
    private val avatar get() = File(context.filesDir, "avatar.jpg")

    fun writeBackup(file: BackupFile): File {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        return File(backupDir, "workout-running-backup-$stamp.json").also { it.writeText(gson.toJson(file), Charsets.UTF_8) }
    }

    fun latestBackup(): File? = backupDir.listFiles { f -> f.extension == "json" }?.maxByOrNull { it.lastModified() }

    fun readBackup(file: File): BackupFile? = try {
        gson.fromJson(file.readText(Charsets.UTF_8), BackupFile::class.java)
    } catch (_: Exception) { null }

    fun nowIso(): String = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(Date())

    fun saveAvatar(uri: Uri): Boolean = try {
        context.contentResolver.openInputStream(uri)?.use { input -> avatar.outputStream().use { input.copyTo(it) } } != null
    } catch (_: Exception) { false }

    fun avatarFile(): File? = avatar.takeIf { it.exists() && it.length() > 0 }
}
