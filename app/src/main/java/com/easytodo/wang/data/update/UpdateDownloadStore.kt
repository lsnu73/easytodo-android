package com.easytodo.wang.data.update

import android.content.Context
import android.os.Environment
import java.io.File

data class DownloadedUpdate(
    val downloadId: Long,
    val versionName: String,
    val fileName: String,
    val sha256: String?,
    val verified: Boolean,
)

internal object UpdateDownloadStore {
    private const val PREFS_NAME = "update_download"
    private const val KEY_ID = "download_id"
    private const val KEY_VERSION = "version_name"
    private const val KEY_FILE = "file_name"
    private const val KEY_SHA256 = "sha256"
    private const val KEY_VERIFIED = "verified"

    fun load(context: Context): DownloadedUpdate? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val id = prefs.getLong(KEY_ID, -1L)
        val version = prefs.getString(KEY_VERSION, null).orEmpty()
        val fileName = prefs.getString(KEY_FILE, null).orEmpty()
        if (id <= 0L || version.isBlank() || fileName.isBlank()) return null
        return DownloadedUpdate(
            downloadId = id,
            versionName = version,
            fileName = fileName,
            sha256 = prefs.getString(KEY_SHA256, null),
            verified = prefs.getBoolean(KEY_VERIFIED, false),
        )
    }

    fun save(context: Context, update: DownloadedUpdate) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putLong(KEY_ID, update.downloadId)
            .putString(KEY_VERSION, update.versionName)
            .putString(KEY_FILE, update.fileName)
            .putString(KEY_SHA256, update.sha256)
            .putBoolean(KEY_VERIFIED, update.verified)
            .apply()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
    }

    fun file(context: Context, update: DownloadedUpdate): File {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: File(context.filesDir, "Download")
        return File(dir, update.fileName)
    }

    fun requireFile(context: Context, update: DownloadedUpdate): File? =
        file(context, update).takeIf { it.isFile }

    fun fileName(versionName: String): String {
        val safe = versionName.filter { it.isLetterOrDigit() || it in ".-_" }
        return "EasyTodo-v${safe.ifBlank { "latest" }}.apk"
    }
}