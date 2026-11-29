package com.audiofolder.player.repository

import androidx.room.withTransaction
import com.audiofolder.player.data.model.AudioTrack
import com.audiofolder.player.data.model.Playlist
import com.audiofolder.player.data.model.PlaylistSummary
import com.audiofolder.player.database.AppDatabase
import com.audiofolder.player.database.dao.AudioFileDao
import com.audiofolder.player.database.dao.PlaylistDao
import com.audiofolder.player.database.mapper.toDomain
import com.audiofolder.player.database.mapper.toEntity
import com.audiofolder.player.scanner.ScanResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class PlaylistRepository(
    private val database: AppDatabase,
    private val playlistDao: PlaylistDao,
    private val audioFileDao: AudioFileDao,
    private val playbackRepository: PlaybackRepository
) {

    fun observePlaylistsForRoot(rootTreeUri: String): Flow<List<PlaylistSummary>> {
        return combine(
            playlistDao.observePlaylistsForRoot(rootTreeUri),
            playbackRepository.observeAllStatesMap()
        ) { playlistEntities, statesMap ->
            playlistEntities.map { entity ->
                val domain = entity.toDomain()
                PlaylistSummary(
                    playlist = domain,
                    playbackState = statesMap[domain.playlistId]
                )
            }
        }
    }

    fun observePlaylistById(playlistId: String): Flow<Playlist?> =
        playlistDao.observePlaylistById(playlistId).map { it?.toDomain() }

    suspend fun getPlaylistById(playlistId: String): Playlist? =
        playlistDao.getPlaylistById(playlistId)?.toDomain()

    /**
     * Synchronizes a freshly scanned SAF tree into Room while preserving cached durations
     * for unchanged files and keeping per-playlist playback progress intact.
     */
    suspend fun syncScannedLibrary(rootTreeUri: String, scanResult: ScanResult): List<AudioTrack> {
        val tracksMissingDuration = mutableListOf<AudioTrack>()

        database.withTransaction {
            val existingPlaylists = playlistDao.getPlaylistsForRoot(rootTreeUri)
            val existingTracksById = audioFileDao.getAllTracksForRoot(rootTreeUri)
                .associateBy { it.audioId }

            val mergedPlaylists = scanResult.playlists.map { scanned ->
                val mergedTracks = scanned.tracks.map { track ->
                    val old = existingTracksById[track.audioId]
                    val preservedDuration = if (
                        old != null &&
                        old.durationMs > 0L &&
                        old.sizeBytes == track.sizeBytes &&
                        old.lastModified == track.lastModified
                    ) {
                        old.durationMs
                    } else {
                        0L
                    }
                    val updated = track.copy(durationMs = preservedDuration)
                    if (updated.durationMs <= 0L) {
                        tracksMissingDuration.add(updated)
                    }
                    updated
                }

                val totalDuration = mergedTracks.sumOf { it.durationMs.coerceAtLeast(0L) }
                val updatedPlaylist = scanned.playlist.copy(totalDurationMs = totalDuration)
                updatedPlaylist to mergedTracks
            }

            // Remove playlists from previously selected roots and playlists no longer on disk
            playlistDao.deletePlaylistsNotInRoot(rootTreeUri)
            val scannedIds = mergedPlaylists.map { it.first.playlistId }.toSet()
            val removedIds = existingPlaylists
                .map { it.playlistId }
                .filter { it !in scannedIds }
            if (removedIds.isNotEmpty()) {
                playlistDao.deletePlaylistsByIds(removedIds)
            }

            if (mergedPlaylists.isNotEmpty()) {
                playlistDao.upsertPlaylists(mergedPlaylists.map { it.first.toEntity() })
            }

            for ((playlist, tracks) in mergedPlaylists) {
                val trackEntities = tracks.map { it.toEntity() }
                if (trackEntities.isNotEmpty()) {
                    audioFileDao.upsertTracks(trackEntities)
                    audioFileDao.deleteTracksNotIn(
                        playlistId = playlist.playlistId,
                        keepAudioIds = tracks.map { it.audioId }
                    )
                } else {
                    audioFileDao.deleteAllTracksForPlaylist(playlist.playlistId)
                }
            }
        }

        // Reconcile saved playback states outside or after transaction so valid tracks keep progress
        for (scanned in scanResult.playlists) {
            playbackRepository.reconcileStateAfterRescan(
                playlistId = scanned.playlist.playlistId,
                newTracks = scanned.tracks
            )
        }

        return tracksMissingDuration
    }
}
