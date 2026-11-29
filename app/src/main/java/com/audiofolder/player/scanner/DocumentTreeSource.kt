package com.audiofolder.player.scanner

data class TreeEntry(
    val documentId: String,
    val uriString: String,
    val displayName: String,
    val isDirectory: Boolean,
    val mimeType: String,
    val sizeBytes: Long,
    val lastModified: Long
)

interface DocumentTreeSource {
    fun getRootEntry(treeUriString: String): TreeEntry?
    fun listChildren(treeUriString: String, parentDocumentId: String): List<TreeEntry>
}
