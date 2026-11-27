package com.guard.lockscreen.util

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.guard.lockscreen.R
import com.guard.lockscreen.model.CaptureRecord
import java.io.File
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CaptureStorage {

    private const val FOLDER_NAME = "LockGuard"

    fun getCapturesDirectory(context: Context): File {
        val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir
        val dir = File(baseDir, FOLDER_NAME)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun createNewCaptureFile(context: Context, reasonCode: String, timestampMillis: Long = System.currentTimeMillis()): File {
        val safeReason = reasonCode.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val fileName = "LG_${timestampMillis}_${safeReason}.jpg"
        return File(getCapturesDirectory(context), fileName)
    }

    fun publishToGallery(context: Context, sourceFile: File, displayName: String) {
        if (!sourceFile.exists()) return
        try {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        Environment.DIRECTORY_PICTURES + File.separator + FOLDER_NAME
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }

            val collection: Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }

            val itemUri = resolver.insert(collection, values) ?: return
            resolver.openOutputStream(itemUri)?.use { out ->
                FileInputStream(sourceFile).use { input ->
                    input.copyTo(out)
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)
            }
        } catch (_: Exception) {
            // Keep app-specific file even if gallery insertion is restricted on a device
        }
    }

    fun listCaptures(context: Context): List<CaptureRecord> {
        val dir = getCapturesDirectory(context)
        val files = dir.listFiles { file ->
            file.isFile && (file.name.endsWith(".jpg", ignoreCase = true) || file.name.endsWith(".jpeg", ignoreCase = true))
        } ?: emptyArray()

        val formatter = SimpleDateFormat("yyyy-MM-dd  |  HH:mm:ss", Locale.getDefault())

        return files.sortedByDescending { it.lastModified() }.map { file ->
            val millis = if (file.lastModified() > 0L) file.lastModified() else parseTimestampFromName(file.name)
            val reasonText = parseReasonLabel(context, file.name)
            CaptureRecord(
                file = file,
                timestampMillis = millis,
                formattedDateTime = formatter.format(Date(millis)),
                reasonLabel = reasonText
            )
        }
    }

    private fun parseTimestampFromName(name: String): Long {
        val parts = name.removeSuffix(".jpg").split("_")
        return parts.getOrNull(1)?.toLongOrNull() ?: System.currentTimeMillis()
    }

    private fun parseReasonLabel(context: Context, name: String): String {
        val lower = name.lowercase(Locale.ROOT)
        return when {
            lower.contains("failed_unlock") -> context.getString(R.string.trigger_failed_unlock)
            lower.contains("screen_on") -> context.getString(R.string.trigger_screen_on)
            lower.contains("user_present") -> context.getString(R.string.trigger_user_present)
            else -> context.getString(R.string.trigger_manual_test)
        }
    }
}
