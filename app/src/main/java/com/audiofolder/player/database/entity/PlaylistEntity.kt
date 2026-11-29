package com.audiofolder.player.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "playlists",
    indices = [
        Index(value = ["rootTreeUri"]),
        Index(value = ["relativePath"])
    ]
)
data class PlaylistEntity(
    @PrimaryKey
    val playlistId: String,
    val rootTreeUri: String,
    val folderDocumentId: String,
    val folderUri: String,
    val name: String,
    val relativePath: String,
    val audioCount: Int,
    val totalDurationMs: Long,
    val lastScannedAt: Long
)
