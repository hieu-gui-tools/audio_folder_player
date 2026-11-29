package com.audiofolder.player.scanner

import com.audiofolder.player.data.model.AudioTrack
import com.audiofolder.player.data.model.Playlist
import com.audiofolder.player.data.model.ScanProgress
import com.audiofolder.player.util.NaturalSortComparator
import com.audiofolder.player.util.StableIdGenerator
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.util.Locale

data class ScannedPlaylist(
    val playlist: Playlist,
    val tracks: List<AudioTrack>
)

data class ScanResult(
    val rootName: String,
    val playlists: List<ScannedPlaylist>,
    val scannedFolders: Int,
    val totalAudioFiles: Int
)

class AudioScanner(
    private val treeSource: DocumentTreeSource,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val monotonicClockMs: () -> Long = { System.nanoTime() / 1_000_000L }
) {

    private data class FolderVisit(
        val entry: TreeEntry,
        val relativePath: String
    )

    suspend fun scan(
        rootTreeUri: String,
        onProgress: (ScanProgress) -> Unit = {}
    ): ScanResult {
        val rootEntry = treeSource.getRootEntry(rootTreeUri)
            ?: throw IllegalStateException("Cannot access selected root folder or permission was revoked.")

        val scannedAt = clock()
        val rootName = rootEntry.displayName.ifBlank { "AudioLibrary" }
        val discoveredPlaylists = mutableListOf<ScannedPlaylist>()

        val queue = ArrayDeque<FolderVisit>()
        val visitedDocumentIds = HashSet<String>()
        queue.addLast(FolderVisit(entry = rootEntry, relativePath = rootName))

        var scannedFolders = 0
        var totalAudioFiles = 0
        var lastEmitAtMs = 0L

        while (queue.isNotEmpty()) {
            currentCoroutineContext().ensureActive()

            val current = queue.removeFirst()
            if (!visitedDocumentIds.add(current.entry.documentId)) {
                continue
            }

            scannedFolders++
            val children = treeSource.listChildren(rootTreeUri, current.entry.documentId)

            val subFolders = mutableListOf<TreeEntry>()
            val directAudioEntries = mutableListOf<TreeEntry>()

            for (child in children) {
                currentCoroutineContext().ensureActive()
                if (child.isDirectory) {
                    subFolders.add(child)
                } else if (isSupportedAudioFile(child.displayName)) {
                    directAudioEntries.add(child)
                }
            }

            // Sort child directories naturally so traversal & display paths stay deterministic
            subFolders.sortWith { a, b ->
                NaturalSortComparator.compare(a.displayName, b.displayName)
            }

            val isRoot = current.entry.documentId == rootEntry.documentId
            for (subFolder in subFolders) {
                val childRelativePath = if (isRoot) {
                    subFolder.displayName
                } else {
                    "${current.relativePath}/${subFolder.displayName}"
                }
                queue.addLast(FolderVisit(entry = subFolder, relativePath = childRelativePath))
            }

            // Only create a playlist if this folder directly contains at least one supported audio file.
            // Subfolder audio files stay isolated in their respective subfolder playlists.
            if (directAudioEntries.isNotEmpty()) {
                directAudioEntries.sortWith { a, b ->
                    NaturalSortComparator.compare(a.displayName, b.displayName)
                }

                val playlistId = StableIdGenerator.playlistId(
                    rootTreeUri = rootTreeUri,
                    folderDocumentId = current.entry.documentId
                )

                val tracks = directAudioEntries.mapIndexed { index, audioEntry ->
                    AudioTrack(
                        audioId = StableIdGenerator.audioId(playlistId, audioEntry.documentId),
                        playlistId = playlistId,
                        documentId = audioEntry.documentId,
                        contentUri = audioEntry.uriString,
                        fileName = audioEntry.displayName,
                        displayTitle = stripAudioExtension(audioEntry.displayName),
                        sortOrder = index,
                        durationMs = 0L,
                        sizeBytes = audioEntry.sizeBytes,
                        lastModified = audioEntry.lastModified
                    )
                }

                val playlist = Playlist(
                    playlistId = playlistId,
                    rootTreeUri = rootTreeUri,
                    folderDocumentId = current.entry.documentId,
                    folderUri = current.entry.uriString,
                    name = current.entry.displayName,
                    relativePath = current.relativePath,
                    audioCount = tracks.size,
                    totalDurationMs = 0L,
                    lastScannedAt = scannedAt
                )

                discoveredPlaylists.add(ScannedPlaylist(playlist = playlist, tracks = tracks))
                totalAudioFiles += tracks.size
            }

            val nowMs = monotonicClockMs()
            if (nowMs - lastEmitAtMs >= PROGRESS_THROTTLE_MS || queue.isEmpty()) {
                lastEmitAtMs = nowMs
                onProgress(
                    ScanProgress(
                        isScanning = true,
                        scannedFolders = scannedFolders,
                        discoveredPlaylists = discoveredPlaylists.size,
                        discoveredAudioFiles = totalAudioFiles,
                        currentPath = current.relativePath
                    )
                )
            }
        }

        discoveredPlaylists.sortWith { a, b ->
            NaturalSortComparator.compare(a.playlist.relativePath, b.playlist.relativePath)
        }

        onProgress(
            ScanProgress(
                isScanning = false,
                scannedFolders = scannedFolders,
                discoveredPlaylists = discoveredPlaylists.size,
                discoveredAudioFiles = totalAudioFiles,
                currentPath = ""
            )
        )

        return ScanResult(
            rootName = rootName,
            playlists = discoveredPlaylists,
            scannedFolders = scannedFolders,
            totalAudioFiles = totalAudioFiles
        )
    }

    companion object {
        private const val PROGRESS_THROTTLE_MS = 150L
        private val SUPPORTED_EXTENSIONS = setOf("mp3", "m4a")

        fun isSupportedAudioFile(fileName: String): Boolean {
            if (fileName.startsWith("._")) return false
            val dotIndex = fileName.lastIndexOf('.')
            if (dotIndex <= 0 || dotIndex >= fileName.length - 1) return false
            val ext = fileName.substring(dotIndex + 1).lowercase(Locale.US)
            return ext in SUPPORTED_EXTENSIONS
        }

        fun stripAudioExtension(fileName: String): String {
            val dotIndex = fileName.lastIndexOf('.')
            return if (dotIndex > 0) fileName.substring(0, dotIndex) else fileName
        }
    }
}
