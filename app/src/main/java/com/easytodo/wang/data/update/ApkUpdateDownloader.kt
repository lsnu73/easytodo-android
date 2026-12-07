package com.easytodo.wang.data.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface UpdateDownloadState {
    data class Running(val percent: Int?) : UpdateDownloadState
    data object Ready : UpdateDownloadState
    data object Missing : UpdateDownloadState
    data class Failed(val reasonCode: Int) : UpdateDownloadState
}

enum class UpdateInstallResult {
    STARTED,
    NEEDS_PERMISSION,
    MISSING_FILE,
    ERROR,
}

object ApkUpdateDownloader {
    fun saved(context: Context): DownloadedUpdate? = UpdateDownloadStore.load(context)

    fun enqueue(context: Context, release: UpdateRelease): Result<DownloadedUpdate> = runCatching {
        val url = requireNotNull(release.downloadUrl) { "该版本没有安装包" }
        require(url.startsWith("https://")) { "安装包地址不安全" }
        UpdateDownloadStore.load(context)?.let { discard(context, it) }
        val fileName = UpdateDownloadStore.fileName(release.versionName)
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle("EasyTodo v${release.versionName}")
            .setDescription("正在下载更新")
            .setMimeType("application/vnd.android.package-archive")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(false)
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, fileName)
        val id = manager(context).enqueue(request)
        DownloadedUpdate(
            downloadId = id,
            versionName = release.versionName,
            fileName = fileName,
            sha256 = release.sha256,
            verified = false,
        ).also { UpdateDownloadStore.save(context, it) }
    }

    fun state(context: Context, update: DownloadedUpdate): UpdateDownloadState {
        val cursor = runCatching {
            manager(context).query(DownloadManager.Query().setFilterById(update.downloadId))
        }.getOrNull() ?: return UpdateDownloadState.Missing
        cursor.use {
            if (!it.moveToFirst()) return UpdateDownloadState.Missing
            return when (val status = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) {
                DownloadManager.STATUS_SUCCESSFUL -> UpdateDownloadState.Ready
                DownloadManager.STATUS_RUNNING,
                DownloadManager.STATUS_PENDING,
                DownloadManager.STATUS_PAUSED -> {
                    val total = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                    val downloaded = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                    val percent = if (total > 0L) (downloaded * 100 / total).toInt().coerceIn(0, 100) else null
                    UpdateDownloadState.Running(percent)
                }
                DownloadManager.STATUS_FAILED -> UpdateDownloadState.Failed(
                    it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON)),
                )
                else -> UpdateDownloadState.Missing
            }
        }
    }

    suspend fun verify(context: Context, update: DownloadedUpdate): Boolean = withContext(Dispatchers.IO) {
        val expected = update.sha256 ?: return@withContext true
        val file = UpdateDownloadStore.requireFile(context, update) ?: return@withContext false
        runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) } == expected.lowercase()
        }.getOrDefault(false)
    }

    fun markVerified(context: Context, update: DownloadedUpdate): DownloadedUpdate =
        update.copy(verified = true).also { UpdateDownloadStore.save(context, it) }

    fun install(context: Context, update: DownloadedUpdate): UpdateInstallResult {
        val file = UpdateDownloadStore.requireFile(context, update) ?: return UpdateInstallResult.MISSING_FILE
        if (!context.packageManager.canRequestPackageInstalls()) {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            return UpdateInstallResult.NEEDS_PERMISSION
        }
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            context.startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            UpdateInstallResult.STARTED
        }.getOrDefault(UpdateInstallResult.ERROR)
    }

    fun discard(context: Context, update: DownloadedUpdate) {
        runCatching { manager(context).remove(update.downloadId) }
        runCatching { UpdateDownloadStore.file(context, update).delete() }
        UpdateDownloadStore.clear(context)
    }

    private fun manager(context: Context): DownloadManager =
        requireNotNull(context.getSystemService(DownloadManager::class.java))
}