package com.audiofolder.player.repository

import com.audiofolder.player.data.model.AudioTrack
import com.audiofolder.player.database.dao.AudioFileDao
import com.audiofolder.player.database.dao.PlaylistDao
import com.audiofolder.player.database.mapper.toDomain
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class AudioRepository(
    private val audioFileDao: AudioFileDao,
    private val playlistDao: PlaylistDao
) {

    fun observeTracksForPlaylist(playlistId: String): Flow<List<AudioTrack>> =
        audioFileDao.observeTracksForPlaylist(playlistId).map { list -> list.map { it.toDomain() } }

    suspend fun getTracksForPlaylist(playlistId: String): List<AudioTrack> =
        audioFileDao.getTracksForPlaylist(playlistId).map { it.toDomain() }

    suspend fun getAllTracksForRoot(rootTreeUri: String): List<AudioTrack> =
        audioFileDao.getAllTracksForRoot(rootTreeUri).map { it.toDomain() }

    suspend fun updateTrackDurationIfMissing(audioId: String, playlistId: String, durationMs: Long) {
        if (durationMs <= 0L) return
        val existing = audioFileDao.getTrackById(audioId) ?: return
        if (existing.durationMs == durationMs) return

        audioFileDao.updateTrackDuration(audioId, durationMs)
        val tracks = audioFileDao.getTracksForPlaylist(playlistId)
        val totalDuration = tracks.sumOf { it.durationMs.coerceAtLeast(0L) }
        playlistDao.updateTotalDuration(playlistId, totalDuration)
    }
}
