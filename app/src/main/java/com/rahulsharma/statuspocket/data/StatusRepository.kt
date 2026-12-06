package com.rahulsharma.statuspocket.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import com.rahulsharma.statuspocket.models.Status
import com.rahulsharma.statuspocket.models.StatusSource
import com.rahulsharma.statuspocket.models.StatusType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.OutputStream

/**
 * Reads statuses from the folder the user picked, and saves / lists / deletes
 * the copies Status Pocket keeps in Pictures/StatusPocket and Movies/StatusPocket.
 */
class StatusRepository(context: Context) {

    private val appContext = context.applicationContext
    private val resolver get() = appContext.contentResolver

    // ---------------------------------------------------------------------
    // Status folder access
    // ---------------------------------------------------------------------

    /** True while Android still lets us read [treeUri] (permissions do not survive reinstall or a new phone). */
    fun hasAccess(treeUri: Uri): Boolean =
        resolver.persistedUriPermissions.any { it.uri == treeUri && it.isReadPermission }

    fun takeAccess(treeUri: Uri) {
        resolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    fun releaseAccess(treeUri: Uri) {
        try {
            resolver.releasePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
            // Already gone.
        }
    }

    /** Reads every image and video directly inside the picked folder, newest first, with one query. */
    suspend fun listStatuses(treeUri: Uri): List<Status> = withContext(Dispatchers.IO) {
        val parentId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )
        val result = mutableListOf<Status>()
        resolver.query(childrenUri, projection, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val docId = c.getString(0) ?: continue
                val name = c.getString(1) ?: continue
                val mime = c.getString(2).orEmpty()
                val type = statusTypeOf(mime, name) ?: continue
                result += Status(
                    uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId),
                    name = name,
                    type = type,
                    mimeType = resolveMimeType(mime, name, type),
                    size = if (c.isNull(3)) 0L else c.getLong(3),
                    lastModified = if (c.isNull(4)) 0L else c.getLong(4)
                )
            }
        }
        result.sortedByDescending { it.lastModified }
    }

    // ---------------------------------------------------------------------
    // Saving
    // ---------------------------------------------------------------------

    /** Copies a status into the gallery. Returns false if anything went wrong (nothing half-written is left behind). */
    suspend fun saveStatus(status: Status): Boolean = withContext(Dispatchers.IO) {
        insertAndWrite(
            displayName = savedNameFor(status.name),
            mimeType = status.mimeType,
            isVideo = status.type == StatusType.VIDEO
        ) { out ->
            val input = resolver.openInputStream(status.uri) ?: throw IOException("Cannot open status")
            input.use { it.copyTo(out) }
        } != null
    }

    /** Saves an edited photo to Pictures/StatusPocket. */
    suspend fun saveImage(bytes: ByteArray, mimeType: String): Boolean = withContext(Dispatchers.IO) {
        val ext = if (mimeType == "image/png") "png" else "jpg"
        insertAndWrite(
            displayName = "${SAVED_PREFIX}edit_${System.currentTimeMillis()}.$ext",
            mimeType = mimeType,
            isVideo = false
        ) { out -> out.write(bytes) } != null
    }

    private fun insertAndWrite(
        displayName: String,
        mimeType: String,
        isVideo: Boolean,
        write: (OutputStream) -> Unit
    ): Uri? {
        val collection = if (isVideo) videoCollection() else imageCollection()
        val publicDir = if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, "$publicDir/$FOLDER_NAME")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(publicDir), FOLDER_NAME)
                dir.mkdirs()
                @Suppress("DEPRECATION")
                put(MediaStore.MediaColumns.DATA, File(dir, displayName).absolutePath)
            }
        }
        val inserted: Uri? = try {
            resolver.insert(collection, values)
        } catch (e: Exception) {
            null
        }
        val uri = inserted ?: return null

        return try {
            val out = resolver.openOutputStream(uri) ?: throw IOException("Cannot open output")
            out.use(write)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        } catch (e: Exception) {
            try {
                resolver.delete(uri, null, null)
            } catch (_: Exception) {
            }
            null
        }
    }

    // ---------------------------------------------------------------------
    // Saved items
    // ---------------------------------------------------------------------

    /** Everything in Pictures/StatusPocket and Movies/StatusPocket that this app can see, newest first. */
    suspend fun listSaved(): List<Status> = withContext(Dispatchers.IO) {
        val out = mutableListOf<Status>()
        querySaved(imageCollection(), StatusType.IMAGE, Environment.DIRECTORY_PICTURES, out)
        querySaved(videoCollection(), StatusType.VIDEO, Environment.DIRECTORY_MOVIES, out)
        out.sortedByDescending { it.lastModified }
    }

    private fun querySaved(collection: Uri, type: StatusType, publicDir: String, out: MutableList<Status>) {
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED
        )
        val selection: String
        val args: Array<String>
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            selection = "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
            args = arrayOf("$publicDir/$FOLDER_NAME/%")
        } else {
            @Suppress("DEPRECATION")
            selection = "${MediaStore.MediaColumns.DATA} LIKE ?"
            args = arrayOf("%/$publicDir/$FOLDER_NAME/%")
        }
        try {
            resolver.query(collection, projection, selection, args, null)?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val name = c.getString(1) ?: continue
                    out += Status(
                        uri = ContentUris.withAppendedId(collection, id),
                        name = name,
                        type = type,
                        mimeType = c.getString(2) ?: if (type == StatusType.VIDEO) "video/mp4" else "image/jpeg",
                        size = if (c.isNull(3)) 0L else c.getLong(3),
                        lastModified = if (c.isNull(4)) 0L else c.getLong(4) * 1000L
                    )
                }
            }
        } catch (_: SecurityException) {
            // Android 8-9 before the storage permission is granted: nothing to show yet.
        }
    }

    /**
     * On Android 11+ deleting gallery files needs the user's confirmation, so this returns
     * the system dialog to launch. On older versions it returns null and [deleteDirect] is used.
     */
    fun deleteRequest(uris: List<Uri>): IntentSender? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && uris.isNotEmpty()) {
            MediaStore.createDeleteRequest(resolver, uris).intentSender
        } else {
            null
        }

    suspend fun deleteDirect(uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        uris.sumOf { uri ->
            try {
                resolver.delete(uri, null, null)
            } catch (_: Exception) {
                0
            }
        }
    }

    private fun imageCollection(): Uri =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

    private fun videoCollection(): Uri =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

    companion object {
        const val FOLDER_NAME = "StatusPocket"
        const val SAVED_PREFIX = "StatusPocket_"

        private const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"

        /** Name a saved copy gets. Status file names are unique, so this also tells us whether one is already saved. */
        fun savedNameFor(originalName: String): String = SAVED_PREFIX + originalName

        /** Where the folder picker should open, so the user only has to tap "Use this folder". */
        fun initialFolderUri(source: StatusSource): Uri {
            val path = when (source) {
                StatusSource.WHATSAPP ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) "Android/media/com.whatsapp/WhatsApp/Media/.Statuses"
                    else "WhatsApp/Media/.Statuses"
                StatusSource.BUSINESS ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) "Android/media/com.whatsapp.w4b/WhatsApp Business/Media/.Statuses"
                    else "WhatsApp Business/Media/.Statuses"
            }
            return DocumentsContract.buildDocumentUri(EXTERNAL_STORAGE_AUTHORITY, "primary:$path")
        }

        /** The picked folder must be a ".Statuses" folder, or the grid would show unrelated files. */
        fun isStatusesFolder(treeUri: Uri): Boolean =
            try {
                DocumentsContract.getTreeDocumentId(treeUri).trimEnd('/').endsWith(".Statuses")
            } catch (_: IllegalArgumentException) {
                false
            }

        /** Image or video by MIME type, falling back to the extension; null for anything else (e.g. ".nomedia"). */
        fun statusTypeOf(mimeType: String, name: String): StatusType? {
            if (name.startsWith(".")) return null
            val mime = mimeType.lowercase()
            if (mime.startsWith("image/")) return StatusType.IMAGE
            if (mime.startsWith("video/")) return StatusType.VIDEO
            return when (name.substringAfterLast('.', "").lowercase()) {
                "jpg", "jpeg", "png", "webp", "gif" -> StatusType.IMAGE
                "mp4", "3gp", "mkv", "webm" -> StatusType.VIDEO
                else -> null
            }
        }

        private fun resolveMimeType(mimeType: String, name: String, type: StatusType): String {
            if (mimeType.startsWith("image/") || mimeType.startsWith("video/")) return mimeType
            val ext = name.substringAfterLast('.', "").lowercase()
            return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
                ?: if (type == StatusType.VIDEO) "video/mp4" else "image/jpeg"
        }
    }
}
