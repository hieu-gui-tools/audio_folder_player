package com.audiofolder.player.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.audiofolder.player.database.entity.AudioFileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AudioFileDao {

    @Query("SELECT * FROM audio_files WHERE playlistId = :playlistId ORDER BY sortOrder ASC")
    fun observeTracksForPlaylist(playlistId: String): Flow<List<AudioFileEntity>>

    @Query("SELECT * FROM audio_files WHERE playlistId = :playlistId ORDER BY sortOrder ASC")
    suspend fun getTracksForPlaylist(playlistId: String): List<AudioFileEntity>

    @Query(
        """
        SELECT af.* FROM audio_files af
        INNER JOIN playlists p ON af.playlistId = p.playlistId
        WHERE p.rootTreeUri = :rootTreeUri
        """
    )
    suspend fun getAllTracksForRoot(rootTreeUri: String): List<AudioFileEntity>

    @Query("SELECT * FROM audio_files WHERE audioId = :audioId LIMIT 1")
    suspend fun getTrackById(audioId: String): AudioFileEntity?

    @Upsert
    suspend fun upsertTracks(tracks: List<AudioFileEntity>)

    @Query("DELETE FROM audio_files WHERE playlistId = :playlistId AND audioId NOT IN (:keepAudioIds)")
    suspend fun deleteTracksNotIn(playlistId: String, keepAudioIds: List<String>)

    @Query("DELETE FROM audio_files WHERE playlistId = :playlistId")
    suspend fun deleteAllTracksForPlaylist(playlistId: String)

    @Query("UPDATE audio_files SET durationMs = :durationMs WHERE audioId = :audioId")
    suspend fun updateTrackDuration(audioId: String, durationMs: Long)
}
