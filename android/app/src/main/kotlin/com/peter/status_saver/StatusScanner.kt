package com.peter.status_saver

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import java.util.ArrayDeque

/** Performs SAF metadata discovery without loading file bytes into memory. */
object StatusScanner {
    private val imageExtensions = setOf("jpg", "jpeg", "png", "webp")
    private val videoExtensions = setOf("mp4", "3gp", "mkv", "mov", "webm")

    fun scan(context: Context, rootUri: Uri): List<Map<String, Any?>> {
        val resolver = context.contentResolver
        val result = mutableListOf<Map<String, Any?>>()
        val directories = ArrayDeque<Uri>()
        val visited = hashSetOf<String>()
        directories.add(rootUri)

        while (directories.isNotEmpty()) {
            val directoryUri = directories.removeFirst()
            if (!visited.add(directoryUri.toString())) continue
            val parentId = runCatching { DocumentsContract.getDocumentId(directoryUri) }.getOrNull() ?: continue
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(rootUri, parentId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
            )

            resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val sizeColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modifiedColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                val mimeColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                if (idColumn < 0 || nameColumn < 0) return@use

                while (cursor.moveToNext()) {
                    val documentId = cursor.getString(idColumn) ?: continue
                    val name = cursor.getString(nameColumn)?.trim() ?: continue
                    if (name.isEmpty() || name.startsWith('.')) continue
                    val mime = if (mimeColumn >= 0) cursor.getString(mimeColumn) else null
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        directories.add(DocumentsContract.buildDocumentUriUsingTree(rootUri, documentId))
                        continue
                    }

                    val extension = name.substringAfterLast('.', "").lowercase()
                    val mediaType = when (extension) {
                        in imageExtensions -> "image"
                        in videoExtensions -> "video"
                        else -> continue
                    }
                    val fileUri = DocumentsContract.buildDocumentUriUsingTree(rootUri, documentId)
                    result.add(
                        mapOf(
                            "id" to fileUri.toString(),
                            "fileName" to name,
                            "fileUri" to fileUri.toString(),
                            "mediaType" to mediaType,
                            "fileSize" to if (sizeColumn >= 0 && !cursor.isNull(sizeColumn)) cursor.getLong(sizeColumn) else 0L,
                            "dateModified" to if (modifiedColumn >= 0 && !cursor.isNull(modifiedColumn)) cursor.getLong(modifiedColumn) else 0L,
                            "mimeType" to (mime ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)),
                            "sourceType" to "saf",
                        ),
                    )
                }
            }
        }
        return result
    }

    fun sourceUri(context: Context): Uri? {
        val value = context.getSharedPreferences(MonitoringPreferences.FILE, Context.MODE_PRIVATE)
            .getString(MonitoringPreferences.KEY_SOURCE_URI, null)
        return value?.takeIf(String::isNotBlank)?.let(Uri::parse)
    }
}
