package com.audiofolder.player.repository

import com.audiofolder.player.data.model.PlaylistPlaybackState
import com.audiofolder.player.database.dao.PlaybackStateDao
import com.audiofolder.player.database.mapper.toDomain
import com.audiofolder.player.database.mapper.toEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface PlaybackStateStore {
    fun observeAllStates(): Flow<List<PlaylistPlaybackState>>
    fun observeState(playlistId: String): Flow<PlaylistPlaybackState?>
    suspend fun getState(playlistId: String): PlaylistPlaybackState?
    suspend fun upsertState(state: PlaylistPlaybackState)
    suspend fun deleteState(playlistId: String)
    suspend fun deleteAllStates()
}

class RoomPlaybackStateStore(
    private val playbackStateDao: PlaybackStateDao
) : PlaybackStateStore {

    override fun observeAllStates(): Flow<List<PlaylistPlaybackState>> =
        playbackStateDao.observeAllStates().map { list -> list.map { it.toDomain() } }

    override fun observeState(playlistId: String): Flow<PlaylistPlaybackState?> =
        playbackStateDao.observeState(playlistId).map { it?.toDomain() }

    override suspend fun getState(playlistId: String): PlaylistPlaybackState? =
        playbackStateDao.getState(playlistId)?.toDomain()

    override suspend fun upsertState(state: PlaylistPlaybackState) {
        playbackStateDao.upsertState(state.toEntity())
    }

    override suspend fun deleteState(playlistId: String) {
        playbackStateDao.deleteState(playlistId)
    }

    override suspend fun deleteAllStates() {
        playbackStateDao.deleteAllStates()
    }
}
