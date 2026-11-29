package com.audiofolder.player.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "audio_files",
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["playlistId"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["playlistId"]),
        Index(value = ["playlistId", "sortOrder"])
    ]
)
data class AudioFileEntity(
    @PrimaryKey
    val audioId: String,
    val playlistId: String,
    val documentId: String,
    val contentUri: String,
    val fileName: String,
    val displayTitle: String,
    val sortOrder: Int,
    val durationMs: Long,
    val sizeBytes: Long,
    val lastModified: Long
)
