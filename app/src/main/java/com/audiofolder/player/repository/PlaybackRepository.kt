package com.audiofolder.player.repository

import com.audiofolder.player.data.model.AudioTrack
import com.audiofolder.player.data.model.PlaybackSpeed
import com.audiofolder.player.data.model.PlaylistPlaybackState
import com.audiofolder.player.data.model.RepeatMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class ResolvedPlaybackTarget(
    val trackIndex: Int,
    val track: AudioTrack?,
    val positionMs: Long,
    val repeatMode: RepeatMode,
    val playbackSpeed: Float = PlaybackSpeed.DEFAULT,
    val wasRestoredFromMissingFileFallback: Boolean = false
)

class PlaybackRepository(
    private val stateStore: PlaybackStateStore,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {

    fun observeAllStatesMap(): Flow<Map<String, PlaylistPlaybackState>> =
        stateStore.observeAllStates().map { states -> states.associateBy { it.playlistId } }

    fun observeState(playlistId: String): Flow<PlaylistPlaybackState?> =
        stateStore.observeState(playlistId)

    suspend fun getState(playlistId: String): PlaylistPlaybackState? =
        stateStore.getState(playlistId)

    suspend fun saveState(
        playlistId: String,
        currentAudioId: String?,
        currentAudioUri: String?,
        currentAudioName: String?,
        positionMs: Long,
        repeatMode: RepeatMode,
        playbackSpeed: Float? = null,
        touchLastPlayedAt: Boolean = true
    ) {
        val now = clock()
        val existing = stateStore.getState(playlistId)
        val clampedPosition = positionMs.coerceAtLeast(0L)
        val lastPlayed = if (touchLastPlayedAt) now else (existing?.lastPlayedAt ?: 0L)
        val resolvedSpeed = PlaybackSpeed.clamp(
            playbackSpeed ?: existing?.playbackSpeed ?: PlaybackSpeed.DEFAULT
        )

        stateStore.upsertState(
            PlaylistPlaybackState(
                playlistId = playlistId,
                currentAudioId = currentAudioId,
                currentAudioUri = currentAudioUri,
                positionMs = clampedPosition,
                repeatMode = repeatMode,
                lastPlayedAt = lastPlayed,
                currentAudioName = currentAudioName,
                updatedAt = now,
                playbackSpeed = resolvedSpeed
            )
        )
    }

    suspend fun updatePlaybackSpeed(
        playlistId: String,
        playbackSpeed: Float,
        fallbackFirstTrack: AudioTrack?
    ) {
        val now = clock()
        val clampedSpeed = PlaybackSpeed.clamp(playbackSpeed)
        val existing = stateStore.getState(playlistId)
        if (existing != null) {
            stateStore.upsertState(
                existing.copy(
                    playbackSpeed = clampedSpeed,
                    updatedAt = now
                )
            )
        } else {
            stateStore.upsertState(
                PlaylistPlaybackState(
                    playlistId = playlistId,
                    currentAudioId = fallbackFirstTrack?.audioId,
                    currentAudioUri = fallbackFirstTrack?.contentUri,
                    positionMs = 0L,
                    repeatMode = RepeatMode.OFF,
                    lastPlayedAt = 0L,
                    currentAudioName = fallbackFirstTrack?.displayTitle,
                    updatedAt = now,
                    playbackSpeed = clampedSpeed
                )
            )
        }
    }

    suspend fun updateRepeatMode(
        playlistId: String,
        repeatMode: RepeatMode,
        fallbackFirstTrack: AudioTrack?
    ) {
        val now = clock()
        val existing = stateStore.getState(playlistId)
        if (existing != null) {
            stateStore.upsertState(
                existing.copy(
                    repeatMode = repeatMode,
                    updatedAt = now
                )
            )
        } else {
            stateStore.upsertState(
                PlaylistPlaybackState(
                    playlistId = playlistId,
                    currentAudioId = fallbackFirstTrack?.audioId,
                    currentAudioUri = fallbackFirstTrack?.contentUri,
                    positionMs = 0L,
                    repeatMode = repeatMode,
                    lastPlayedAt = 0L,
                    currentAudioName = fallbackFirstTrack?.displayTitle,
                    updatedAt = now
                )
            )
        }
    }

    /**
     * Resolves which track and position should be loaded when opening or resuming a playlist.
     * Matches first by stable audioId, then by contentUri, and falls back safely to the
     * first surviving track at 00:00 if the remembered file was deleted.
     */
    suspend fun resolvePlaybackRestore(
        playlistId: String,
        tracks: List<AudioTrack>
    ): ResolvedPlaybackTarget {
        if (tracks.isEmpty()) {
            val savedState = stateStore.getState(playlistId)
            return ResolvedPlaybackTarget(
                trackIndex = -1,
                track = null,
                positionMs = 0L,
                repeatMode = savedState?.repeatMode ?: RepeatMode.OFF,
                playbackSpeed = PlaybackSpeed.clamp(savedState?.playbackSpeed ?: PlaybackSpeed.DEFAULT),
                wasRestoredFromMissingFileFallback = false
            )
        }

        val savedState = stateStore.getState(playlistId)
        if (savedState == null) {
            return ResolvedPlaybackTarget(
                trackIndex = 0,
                track = tracks.first(),
                positionMs = 0L,
                repeatMode = RepeatMode.OFF,
                playbackSpeed = PlaybackSpeed.DEFAULT,
                wasRestoredFromMissingFileFallback = false
            )
        }

        val resolvedSpeed = PlaybackSpeed.clamp(savedState.playbackSpeed)
        val matchedIndex = findTrackIndex(tracks, savedState.currentAudioId, savedState.currentAudioUri)
        if (matchedIndex >= 0) {
            val matchedTrack = tracks[matchedIndex]
            val safePosition = clampPositionToDuration(savedState.positionMs, matchedTrack.durationMs)
            return ResolvedPlaybackTarget(
                trackIndex = matchedIndex,
                track = matchedTrack,
                positionMs = safePosition,
                repeatMode = savedState.repeatMode,
                playbackSpeed = resolvedSpeed,
                wasRestoredFromMissingFileFallback = false
            )
        }

        // Previously played file was removed from storage: safely fall back to first available track
        val fallbackTrack = tracks.first()
        return ResolvedPlaybackTarget(
            trackIndex = 0,
            track = fallbackTrack,
            positionMs = 0L,
            repeatMode = savedState.repeatMode,
            playbackSpeed = resolvedSpeed,
            wasRestoredFromMissingFileFallback = true
        )
    }

    /**
     * Reconciles stored playback state after a library rescan so surviving tracks retain their
     * exact position even if sort indices shifted, while deleted tracks cleanly reset to track 0.
     */
    suspend fun reconcileStateAfterRescan(
        playlistId: String,
        newTracks: List<AudioTrack>
    ) {
        val savedState = stateStore.getState(playlistId) ?: return
        if (newTracks.isEmpty()) return

        val matchedIndex = findTrackIndex(newTracks, savedState.currentAudioId, savedState.currentAudioUri)
        if (matchedIndex >= 0) {
            val track = newTracks[matchedIndex]
            if (savedState.currentAudioId != track.audioId ||
                savedState.currentAudioUri != track.contentUri ||
                savedState.currentAudioName != track.displayTitle
            ) {
                stateStore.upsertState(
                    savedState.copy(
                        currentAudioId = track.audioId,
                        currentAudioUri = track.contentUri,
                        currentAudioName = track.displayTitle,
                        updatedAt = clock()
                    )
                )
            }
        } else {
            val fallback = newTracks.first()
            stateStore.upsertState(
                savedState.copy(
                    currentAudioId = fallback.audioId,
                    currentAudioUri = fallback.contentUri,
                    currentAudioName = fallback.displayTitle,
                    positionMs = 0L,
                    updatedAt = clock()
                )
            )
        }
    }

    /**
     * Resets ONLY the specified playlist back to track 0 at 00:00 in paused state.
     * Does not touch any other playlist's saved progress.
     */
    suspend fun resetPlaylistProgress(
        playlistId: String,
        tracks: List<AudioTrack>
    ) {
        stateStore.deleteState(playlistId)
        val firstTrack = tracks.firstOrNull() ?: return
        stateStore.upsertState(
            PlaylistPlaybackState(
                playlistId = playlistId,
                currentAudioId = firstTrack.audioId,
                currentAudioUri = firstTrack.contentUri,
                positionMs = 0L,
                repeatMode = RepeatMode.OFF,
                lastPlayedAt = 0L,
                currentAudioName = firstTrack.displayTitle,
                updatedAt = clock(),
                playbackSpeed = PlaybackSpeed.DEFAULT
            )
        )
    }

    suspend fun resetAllProgress() {
        stateStore.deleteAllStates()
    }

    private fun findTrackIndex(
        tracks: List<AudioTrack>,
        audioId: String?,
        audioUri: String?
    ): Int {
        if (!audioId.isNullOrBlank()) {
            val byId = tracks.indexOfFirst { it.audioId == audioId }
            if (byId >= 0) return byId
        }
        if (!audioUri.isNullOrBlank()) {
            val byUri = tracks.indexOfFirst { it.contentUri == audioUri }
            if (byUri >= 0) return byUri
        }
        return -1
    }

    private fun clampPositionToDuration(positionMs: Long, durationMs: Long): Long {
        val nonNegative = positionMs.coerceAtLeast(0L)
        return if (durationMs > 0L && nonNegative > durationMs) {
            (durationMs - 1000L).coerceAtLeast(0L)
        } else {
            nonNegative
        }
    }
}
