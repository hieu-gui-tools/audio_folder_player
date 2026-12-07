package com.audiofolder.player.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.audiofolder.player.data.model.PlaybackSpeed
import com.audiofolder.player.data.model.RepeatMode

/**
 * Stored independently without a CASCADE foreign key to playlists so that
 * rescans, temporary permission losses, or folder changes never accidentally
 * erase a user's saved listening progress.
 */
@Entity(tableName = "playlist_playback_states")
data class PlaylistPlaybackStateEntity(
    @PrimaryKey
    val playlistId: String,
    val currentAudioId: String?,
    val currentAudioUri: String?,
    val positionMs: Long,
    val repeatMode: RepeatMode,
    val lastPlayedAt: Long,
    val currentAudioName: String?,
    val updatedAt: Long,
    @ColumnInfo(defaultValue = "1.0")
    val playbackSpeed: Float = PlaybackSpeed.DEFAULT
)
