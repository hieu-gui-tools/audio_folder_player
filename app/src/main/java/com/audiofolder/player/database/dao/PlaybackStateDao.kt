package com.audiofolder.player.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.audiofolder.player.database.entity.PlaylistPlaybackStateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaybackStateDao {

    @Query("SELECT * FROM playlist_playback_states")
    fun observeAllStates(): Flow<List<PlaylistPlaybackStateEntity>>

    @Query("SELECT * FROM playlist_playback_states WHERE playlistId = :playlistId LIMIT 1")
    fun observeState(playlistId: String): Flow<PlaylistPlaybackStateEntity?>

    @Query("SELECT * FROM playlist_playback_states WHERE playlistId = :playlistId LIMIT 1")
    suspend fun getState(playlistId: String): PlaylistPlaybackStateEntity?

    @Query("SELECT * FROM playlist_playback_states ORDER BY lastPlayedAt DESC LIMIT 1")
    suspend fun getMostRecentlyPlayed(): PlaylistPlaybackStateEntity?

    @Upsert
    suspend fun upsertState(state: PlaylistPlaybackStateEntity)

    @Query("DELETE FROM playlist_playback_states WHERE playlistId = :playlistId")
    suspend fun deleteState(playlistId: String)

    @Query("DELETE FROM playlist_playback_states")
    suspend fun deleteAllStates()
}
