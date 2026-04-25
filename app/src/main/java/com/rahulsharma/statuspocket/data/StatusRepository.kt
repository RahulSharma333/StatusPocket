package com.rahulsharma.statuspocket.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.rahulsharma.statuspocket.models.Status
import com.rahulsharma.statuspocket.models.StatusType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream

class StatusRepository(private val context: Context) {

    suspend fun getStatusesFromTree(treeUri: Uri): List<Status> = withContext(Dispatchers.IO) {
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext emptyList()
        val statuses = mutableListOf<Status>()

        root.listFiles().forEach { file ->
            if (file.isFile && (file.name?.endsWith(".jpg") == true || file.name?.endsWith(".mp4") == true)) {
                val type = if (file.name?.endsWith(".mp4") == true) StatusType.VIDEO else StatusType.IMAGE
                statuses.add(
                    Status(
                        uri = file.uri,
                        name = file.name ?: "Unknown",
                        type = type,
                        size = file.length(),
                        lastModified = file.lastModified()
                    )
                )
            }
        }
        // Sort by last modified (newest first)
        statuses.sortByDescending { it.lastModified }
        statuses
    }

    suspend fun saveStatus(status: Status): Boolean = withContext(Dispatchers.IO) {
        try {
            val contentResolver = context.contentResolver
            val fileName = "StatusPocket_${System.currentTimeMillis()}_${status.name}"
            val mimeType = if (status.type == StatusType.VIDEO) "video/mp4" else "image/jpeg"
            val relativePath = if (status.type == StatusType.VIDEO) {
                Environment.DIRECTORY_MOVIES + File.separator + "StatusPocket"
            } else {
                Environment.DIRECTORY_PICTURES + File.separator + "StatusPocket"
            }

            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }

            val collection = if (status.type == StatusType.VIDEO) {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }

            val uri = contentResolver.insert(collection, contentValues) ?: return@withContext false

            contentResolver.openInputStream(status.uri)?.use { input ->
                contentResolver.openOutputStream(uri)?.use { output ->
                    input.copyTo(output)
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                contentValues.clear()
                contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                contentResolver.update(uri, contentValues, null, null)
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
    
    fun shareStatus(status: Status) {
        // Implementation for sharing
    }

    fun downloadFromUrl(url: String, fileName: String, type: StatusType) {
        val request = android.app.DownloadManager.Request(Uri.parse(url))
            .setTitle("Downloading Instagram $type")
            .setDescription("Status Pocket is downloading your media...")
            .setDestinationInExternalPublicDir(
                if (type == StatusType.VIDEO) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES,
                "StatusPocket/$fileName"
            )
            .setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(true)

        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as android.app.DownloadManager
        manager.enqueue(request)
    }

    fun getSavedStatusesSize(): Long {
        var totalSize = 0L
        val folders = listOf(
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "StatusPocket"),
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "StatusPocket")
        )

        folders.forEach { folder ->
            if (folder.exists() && folder.isDirectory) {
                folder.listFiles()?.forEach { file ->
                    if (file.isFile) totalSize += file.length()
                }
            }
        }
        return totalSize
    }

    fun clearSavedStatuses(): Boolean {
        var success = true
        val folders = listOf(
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "StatusPocket"),
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "StatusPocket")
        )

        folders.forEach { folder ->
            if (folder.exists() && folder.isDirectory) {
                folder.listFiles()?.forEach { file ->
                    if (file.isFile) {
                        if (!file.delete()) success = false
                    }
                }
            }
        }
        return success
    }
}
