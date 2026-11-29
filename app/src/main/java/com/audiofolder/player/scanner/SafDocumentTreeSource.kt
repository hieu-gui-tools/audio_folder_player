package com.audiofolder.player.scanner

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract

class SafDocumentTreeSource(
    private val context: Context
) : DocumentTreeSource {

    private val projection = arrayOf(
        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_MIME_TYPE,
        DocumentsContract.Document.COLUMN_SIZE,
        DocumentsContract.Document.COLUMN_LAST_MODIFIED
    )

    override fun getRootEntry(treeUriString: String): TreeEntry? {
        val treeUri = Uri.parse(treeUriString)
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return null
        val rootDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)

        return runCatching {
            context.contentResolver.query(rootDocUri, projection, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                readEntryFromCursor(treeUri, cursor)
            }
        }.getOrNull()
    }

    override fun listChildren(treeUriString: String, parentDocumentId: String): List<TreeEntry> {
        val treeUri = Uri.parse(treeUriString)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocumentId)
        val entries = mutableListOf<TreeEntry>()

        runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                while (cursor.moveToNext()) {
                    val docId = if (idIdx >= 0) cursor.getString(idIdx) else null
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                    if (docId.isNullOrBlank() || name.isNullOrBlank()) continue

                    val mime = if (mimeIdx >= 0 && !cursor.isNull(mimeIdx)) {
                        cursor.getString(mimeIdx).orEmpty()
                    } else {
                        ""
                    }
                    val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        cursor.getLong(sizeIdx)
                    } else {
                        0L
                    }
                    val modified = if (modIdx >= 0 && !cursor.isNull(modIdx)) {
                        cursor.getLong(modIdx)
                    } else {
                        0L
                    }
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId).toString()

                    entries.add(
                        TreeEntry(
                            documentId = docId,
                            uriString = docUri,
                            displayName = name,
                            isDirectory = mime == DocumentsContract.Document.MIME_TYPE_DIR,
                            mimeType = mime,
                            sizeBytes = size,
                            lastModified = modified
                        )
                    )
                }
            }
        }
        return entries
    }

    fun hasValidReadPermission(treeUriString: String?): Boolean {
        if (treeUriString.isNullOrBlank()) return false
        val targetUri = Uri.parse(treeUriString)
        val hasPersisted = context.contentResolver.persistedUriPermissions.any { permission ->
            permission.uri == targetUri && permission.isReadPermission
        }
        if (!hasPersisted) return false
        return getRootEntry(treeUriString) != null
    }

    private fun readEntryFromCursor(
        treeUri: Uri,
        cursor: android.database.Cursor
    ): TreeEntry? {
        val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
        val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
        val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
        val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

        val docId = if (idIdx >= 0) cursor.getString(idIdx) else null
        val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
        if (docId.isNullOrBlank() || name.isNullOrBlank()) return null

        val mime = if (mimeIdx >= 0 && !cursor.isNull(mimeIdx)) {
            cursor.getString(mimeIdx).orEmpty()
        } else {
            DocumentsContract.Document.MIME_TYPE_DIR
        }
        val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
        val modified = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L

        return TreeEntry(
            documentId = docId,
            uriString = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId).toString(),
            displayName = name,
            isDirectory = mime == DocumentsContract.Document.MIME_TYPE_DIR,
            mimeType = mime,
            sizeBytes = size,
            lastModified = modified
        )
    }
}
