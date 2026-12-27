package com.zensudoku.app.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BackupStorageManager(private val context: Context) {

    fun suggestedBackupFileName(nowEpochMs: Long = System.currentTimeMillis()): String {
        val fmt = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
        return "zensudoku_backup_${fmt.format(Date(nowEpochMs))}.json"
    }

    fun writeBackupToUri(uri: Uri, bundle: BackupBundle): Result<Unit> = runCatching {
        val json = BackupCodec.encodeJson(bundle)
        val out = context.contentResolver.openOutputStream(uri, "wt")
            ?: throw IllegalStateException("无法打开目标备份文件")
        out.use { stream ->
            stream.write(json.toByteArray(Charsets.UTF_8))
            stream.flush()
        }
    }

    fun readBackupFromUri(uri: Uri): BackupParseResult {
        val content = runCatching {
            val input = context.contentResolver.openInputStream(uri)
                ?: return BackupParseResult.Error("无法读取所选文件，请重新选择。")
            input.use { stream ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                var total = 0
                while (true) {
                    val read = stream.read(buf)
                    if (read == -1) break
                    total += read
                    if (total > BackupCodec.MAX_BACKUP_BYTES) {
                        return BackupParseResult.Error("文件大小超过限制（2MB），请确认选择的是静心数独备份。")
                    }
                    out.write(buf, 0, read)
                }
                out.toString(Charsets.UTF_8.name())
            }
        }.getOrElse {
            return BackupParseResult.Error("读取备份文件失败，请确认文件存在且有访问权限。")
        }
        return BackupCodec.decodeTransferCode(content)
    }

    fun createShareableBackupUri(bundle: BackupBundle): Result<Uri> = runCatching {
        val dir = File(context.cacheDir, "backups").apply { mkdirs() }
        // Keep cache tidy by removing older temporary share files
        dir.listFiles()?.forEach { old ->
            if (old.isFile && old.name.startsWith("zensudoku_backup_")) {
                old.delete()
            }
        }
        val file = File(dir, suggestedBackupFileName(bundle.exportedAtEpochMs))
        file.writeText(BackupCodec.encodeJson(bundle), Charsets.UTF_8)
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun syncAutoBackupToDownloads(bundle: BackupBundle, existingUriString: String?): Result<String?> =
        runCatching {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                return@runCatching null
            }
            val resolver = context.contentResolver
            val jsonBytes = BackupCodec.encodeJson(bundle).toByteArray(Charsets.UTF_8)

            // 1. Try overwriting existing MediaStore entry to prevent duplicate files
            if (!existingUriString.isNullOrBlank()) {
                val existingUri = runCatching { Uri.parse(existingUriString) }.getOrNull()
                if (existingUri != null) {
                    val overwritten = runCatching {
                        val out = resolver.openOutputStream(existingUri, "wt")
                            ?: return@runCatching false
                        out.use { stream ->
                            stream.write(jsonBytes)
                            stream.flush()
                        }
                        true
                    }.getOrDefault(false)
                    if (overwritten) {
                        return@runCatching existingUri.toString()
                    }
                }
            }

            // 2. Insert a fresh MediaStore.Downloads file under Download/ZenSudoku/
            val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/ZenSudoku"
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, AUTO_BACKUP_FILE_NAME)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val newUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("无法创建下载目录自动备份文件")

            try {
                val out = resolver.openOutputStream(newUri, "wt")
                    ?: throw IllegalStateException("无法写入自动备份文件")
                out.use { stream ->
                    stream.write(jsonBytes)
                    stream.flush()
                }
                val doneValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(newUri, doneValues, null, null)
                newUri.toString()
            } catch (e: Exception) {
                runCatching { resolver.delete(newUri, null, null) }
                throw e
            }
        }

    companion object {
        const val AUTO_BACKUP_FILE_NAME = "zensudoku_auto_backup.json"
        const val AUTO_BACKUP_DISPLAY_PATH = "Download/ZenSudoku/$AUTO_BACKUP_FILE_NAME"
    }
}
