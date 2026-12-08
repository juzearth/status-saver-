package com.peter.status_saver

import android.app.Activity
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {
    companion object {
        private const val METHOD_CHANNEL = "com.juzearth.status_saver/methods"
        private const val SELECT_DIRECTORY_REQUEST = 4101
    }

    private var pendingResult: MethodChannel.Result? = null
    private var methodChannel: MethodChannel? = null

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)

        methodChannel = MethodChannel(
            flutterEngine.dartExecutor.binaryMessenger,
            METHOD_CHANNEL,
        )

        methodChannel?.setMethodCallHandler { call, result ->
            when (call.method) {
                "selectStatusDirectory" -> selectStatusDirectory(result)
                "scanStatuses" -> scanStatuses(result)
                else -> result.notImplemented()
            }
        }
    }

    private fun selectStatusDirectory(result: MethodChannel.Result) {
        if (pendingResult != null) {
            result.error("already_selecting", "A folder selection is already active.", null)
            return
        }

        pendingResult = result

        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION,
            )
        }

        startActivityForResult(intent, SELECT_DIRECTORY_REQUEST)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == SELECT_DIRECTORY_REQUEST) {
            val result = pendingResult
            pendingResult = null

            if (resultCode != Activity.RESULT_OK || data?.data == null) {
                result?.success(null)
                return
            }

            val uri = data.data!!

            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )

                getSharedPreferences("status_saver", Context.MODE_PRIVATE)
                    .edit()
                    .putString("status_directory_uri", uri.toString())
                    .apply()

                result?.success(
                    mapOf(
                        "uri" to uri.toString(),
                        "name" to getDisplayName(uri),
                    ),
                )
            } catch (error: SecurityException) {
                result?.error(
                    "permission_denied",
                    "Android did not grant persistent access to the selected folder.",
                    error.message,
                )
            }
            return
        }

        super.onActivityResult(requestCode, resultCode, data)
    }

    private fun scanStatuses(result: MethodChannel.Result) {
        val uriString = getSharedPreferences("status_saver", Context.MODE_PRIVATE)
            .getString("status_directory_uri", null)

        if (uriString.isNullOrBlank()) {
            result.error(
                "source_unavailable",
                "No status media directory has been selected.",
                null,
            )
            return
        }

        val rootUri = Uri.parse(uriString)

        try {
            val items = documentTreeScanner(rootUri)
            result.success(items)
        } catch (error: SecurityException) {
            result.error(
                "permission_denied",
                "Access to the selected media source was revoked.",
                error.message,
            )
        } catch (error: Exception) {
            result.error(
                "scan_failed",
                "The status media folder could not be scanned.",
                error.message,
            )
        }
    }

    private fun documentTreeScanner(rootUri: Uri): List<Map<String, Any?>> {
        val output = mutableListOf<Map<String, Any?>>()

        val queue = ArrayDeque<Uri>()
        queue.add(rootUri)

        val visited = mutableSetOf<String>()

        while (queue.isNotEmpty()) {
            val directory = queue.removeFirst()

            val directoryChildren = DocumentsContract.buildChildDocumentsUriUsingTree(
                directory,
                DocumentsContract.getDocumentId(directory),
            )

            val cursor = contentResolver.query(
                directoryChildren,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_SIZE,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_FLAGS,
                ),
                null,
                null,
                null,
            ) ?: continue

            cursor.use { rows ->
                val idIndex = rows.getColumnIndexOrThrow(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                )
                val nameIndex = rows.getColumnIndexOrThrow(
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                )
                val sizeIndex = rows.getColumnIndex(
                    DocumentsContract.Document.COLUMN_SIZE,
                )
                val modifiedIndex = rows.getColumnIndex(
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                )
                val mimeIndex = rows.getColumnIndex(
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                )
                val flagsIndex = rows.getColumnIndex(
                    DocumentsContract.Document.COLUMN_FLAGS,
                )

                while (rows.moveToNext()) {
                    val documentId = rows.getString(idIndex)
                    val name = rows.getString(nameIndex) ?: continue

                    if (name.startsWith(".")) continue

                    val flags = if (flagsIndex >= 0) rows.getInt(flagsIndex) else 0
                    val isDirectory = (flags and DocumentsContract.Document.FLAG_DIRS_ARE_PRESENTATION) != 0

                    if (isDirectory) {
                        val childUri = DocumentsContract.buildDocumentUriUsingTree(
                            rootUri,
                            documentId,
                        )
                        if (visited.add(childUri.toString())) queue.add(childUri)
                        continue
                    }

                    val extension = name.substringAfterLast('.', "").lowercase()
                    val mediaType = when (extension) {
                        "jpg", "jpeg", "png", "webp" -> "image"
                        "mp4", "3gp", "mkv", "mov", "webm" -> "video"
                        else -> null
                    } ?: continue

                    val mime = if (mimeIndex >= 0) {
                        rows.getString(mimeIndex)
                    } else {
                        MimeTypeMap.getSingleton()
                            .getMimeTypeFromExtension(extension)
                    }

                    val fileUri = DocumentsContract.buildDocumentUriUsingTree(
                        rootUri,
                        documentId,
                    )

                    val fileSize = if (sizeIndex >= 0) {
                        rows.getLong(sizeIndex)
                    } else {
                        0L
                    }

                    val modified = if (modifiedIndex >= 0) {
                        rows.getLong(modifiedIndex)
                    } else {
                        0L
                    }

                    output.add(
                        mapOf(
                            "id" to fileUri.toString(),
                            "fileName" to name,
                            "fileUri" to fileUri.toString(),
                            "mediaType" to mediaType,
                            "fileSize" to fileSize,
                            "dateModified" to modified,
                            "mimeType" to mime,
                            "sourceType" to "saf",
                        ),
                    )
                }
            }
        }

        return output
    }

    private fun getDisplayName(uri: Uri): String {
        val lastSegment = uri.lastPathSegment ?: "Selected folder"
        return lastSegment.substringAfterLast(':').ifBlank { lastSegment }
    }
}
