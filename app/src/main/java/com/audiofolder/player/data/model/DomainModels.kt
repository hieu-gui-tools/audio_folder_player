package com.audiofolder.player.data.model

data class Playlist(
    val playlistId: String,
    val rootTreeUri: String,
    val folderDocumentId: String,
    val folderUri: String,
    val name: String,
    val relativePath: String,
    val audioCount: Int,
    val totalDurationMs: Long = 0L,
    val lastScannedAt: Long = 0L
)

data class AudioTrack(
    val audioId: String,
    val playlistId: String,
    val documentId: String,
    val contentUri: String,
    val fileName: String,
    val displayTitle: String,
    val sortOrder: Int,
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val lastModified: Long = 0L
)

data class PlaylistPlaybackState(
    val playlistId: String,
    val currentAudioId: String?,
    val currentAudioUri: String?,
    val positionMs: Long,
    val repeatMode: RepeatMode,
    val lastPlayedAt: Long,
    val currentAudioName: String? = null,
    val updatedAt: Long = 0L,
    val playbackSpeed: Float = PlaybackSpeed.DEFAULT
)

data class PlaylistSummary(
    val playlist: Playlist,
    val playbackState: PlaylistPlaybackState?
)

data class ScanProgress(
    val isScanning: Boolean = false,
    val scannedFolders: Int = 0,
    val discoveredPlaylists: Int = 0,
    val discoveredAudioFiles: Int = 0,
    val currentPath: String = ""
)

data class PlaybackUiState(
    val activePlaylistId: String? = null,
    val activePlaylistName: String = "",
    val activePlaylistRelativePath: String = "",
    val currentAudioId: String? = null,
    val currentAudioTitle: String = "",
    val currentAudioUri: String? = null,
    val currentTrackIndex: Int = -1,
    val totalTracks: Int = 0,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val playbackSpeed: Float = PlaybackSpeed.DEFAULT,
    val errorMessage: String? = null
) {
    val hasActiveTrack: Boolean
        get() = !activePlaylistId.isNullOrBlank() && !currentAudioUri.isNullOrBlank()
}
