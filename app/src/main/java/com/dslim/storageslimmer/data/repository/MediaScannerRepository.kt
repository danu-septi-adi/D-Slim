package com.dslim.storageslimmer.data.repository

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.dslim.storageslimmer.domain.model.MediaItem
import com.dslim.storageslimmer.domain.model.MediaType
import com.dslim.storageslimmer.domain.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.ArrayDeque

/**
 * Scanner file cepat berbasis Scoped Storage:
 * - Folder tree dari SAF (`OpenDocumentTree`): memakai `DocumentsContract` cursor query
 *   langsung (1 IPC query per folder, jauh lebih cepat 10–50x dibanding `DocumentFile` yang
 *   melakukan 5–6 IPC query per file).
 * - Melewati folder tersembunyi/sistem seperti `.thumbnails`, `.trash`, dan cache.
 * - Mendukung callback progres real-time jumlah file yang ditemukan.
 */
class MediaScannerRepository(private val context: Context) {

    suspend fun scanFolderTree(
        treeUri: Uri,
        onProgress: (foundCount: Int) -> Unit = {}
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return@withContext emptyList()

        val resolver = context.contentResolver
        val results = mutableListOf<MediaItem>()
        val queue = ArrayDeque<String>()
        queue.add(rootDocId)

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )

        var lastReportCount = 0

        while (queue.isNotEmpty()) {
            val currentDocId = queue.removeFirst()
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, currentDocId)

            runCatching {
                resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                    while (cursor.moveToNext()) {
                        val docId = if (idIdx >= 0) cursor.getString(idIdx) else continue
                        val name = if (nameIdx >= 0) cursor.getString(nameIdx) ?: continue else continue
                        val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""

                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            // Lewati folder tersembunyi / sampah / cache agar scan tetap cepat & aman
                            if (!shouldSkipDirectory(name)) {
                                queue.add(docId)
                            }
                            continue
                        }

                        val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                        if (size <= 0L) continue

                        val mediaType = FormatUtils.detectMediaType(mime, name)
                        if (mediaType == MediaType.UNSUPPORTED) continue

                        val lastMod = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else null
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)

                        results += MediaItem(
                            id = docUri.toString(),
                            uri = docUri,
                            displayName = name,
                            mimeType = mime,
                            mediaType = mediaType,
                            sizeBytes = size,
                            dateModifiedMillis = lastMod?.takeIf { it > 0L },
                            isMediaStoreItem = false
                        )

                        if (results.size - lastReportCount >= 25) {
                            lastReportCount = results.size
                            onProgress(results.size)
                        }
                    }
                }
            }
        }

        onProgress(results.size)
        results
    }

    private fun shouldSkipDirectory(name: String): Boolean {
        if (name.startsWith(".")) return true // .thumbnails, .trash, .cache, dll.
        return name.equals("Android", ignoreCase = true) ||
            name.equals("cache", ignoreCase = true)
    }

    suspend fun resolvePickedUris(uris: List<Uri>): List<MediaItem> = withContext(Dispatchers.IO) {
        uris.mapNotNull { uri -> querySingleUri(uri) }
    }

    private fun querySingleUri(uri: Uri): MediaItem? {
        val projection = buildList {
            add(OpenableColumns.DISPLAY_NAME)
            add(OpenableColumns.SIZE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.MediaColumns.DATE_TAKEN)
                add(MediaStore.MediaColumns.DATE_MODIFIED)
                add(MediaStore.MediaColumns.RELATIVE_PATH)
            }
        }.toTypedArray()

        val mime = context.contentResolver.getType(uri).orEmpty()
        context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return null

            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
            val dateTakenIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_TAKEN)
            val dateModIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
            val relPathIdx = cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)

            val name = if (nameIdx >= 0) cursor.getString(nameIdx) ?: "media_file" else "media_file"
            val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
            val dateTaken = if (dateTakenIdx >= 0 && !cursor.isNull(dateTakenIdx)) cursor.getLong(dateTakenIdx) else null
            val dateMod = if (dateModIdx >= 0 && !cursor.isNull(dateModIdx)) cursor.getLong(dateModIdx) * 1000L else null
            val relPath = if (relPathIdx >= 0 && !cursor.isNull(relPathIdx)) cursor.getString(relPathIdx) else null

            val mediaType = FormatUtils.detectMediaType(mime, name)
            if (mediaType == MediaType.UNSUPPORTED || size <= 0L) return null

            return MediaItem(
                id = uri.toString(),
                uri = uri,
                displayName = name,
                mimeType = mime,
                mediaType = mediaType,
                sizeBytes = size,
                dateTakenMillis = dateTaken,
                dateModifiedMillis = dateMod,
                relativePath = relPath,
                isMediaStoreItem = uri.authority == MediaStore.AUTHORITY
            )
        }
        return null
    }
}
