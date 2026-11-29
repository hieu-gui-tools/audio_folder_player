package com.audiofolder.player.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.audiofolder.player.database.entity.PlaylistEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistDao {

    @Query("SELECT * FROM playlists ORDER BY relativePath ASC")
    fun observeAllPlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE rootTreeUri = :rootTreeUri ORDER BY relativePath ASC")
    fun observePlaylistsForRoot(rootTreeUri: String): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE rootTreeUri = :rootTreeUri ORDER BY relativePath ASC")
    suspend fun getPlaylistsForRoot(rootTreeUri: String): List<PlaylistEntity>

    @Query("SELECT * FROM playlists WHERE playlistId = :playlistId LIMIT 1")
    suspend fun getPlaylistById(playlistId: String): PlaylistEntity?

    @Query("SELECT * FROM playlists WHERE playlistId = :playlistId LIMIT 1")
    fun observePlaylistById(playlistId: String): Flow<PlaylistEntity?>

    @Upsert
    suspend fun upsertPlaylists(playlists: List<PlaylistEntity>)

    @Query("DELETE FROM playlists WHERE playlistId IN (:playlistIds)")
    suspend fun deletePlaylistsByIds(playlistIds: List<String>)

    @Query("DELETE FROM playlists WHERE rootTreeUri != :keepRootTreeUri")
    suspend fun deletePlaylistsNotInRoot(keepRootTreeUri: String)

    @Query("UPDATE playlists SET totalDurationMs = :totalDurationMs WHERE playlistId = :playlistId")
    suspend fun updateTotalDuration(playlistId: String, totalDurationMs: Long)
}
