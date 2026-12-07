package com.audiofolder.player.database.mapper

import com.audiofolder.player.data.model.AudioTrack
import com.audiofolder.player.data.model.Playlist
import com.audiofolder.player.data.model.PlaylistPlaybackState
import com.audiofolder.player.database.entity.AudioFileEntity
import com.audiofolder.player.database.entity.PlaylistEntity
import com.audiofolder.player.database.entity.PlaylistPlaybackStateEntity

fun PlaylistEntity.toDomain(): Playlist = Playlist(
    playlistId = playlistId,
    rootTreeUri = rootTreeUri,
    folderDocumentId = folderDocumentId,
    folderUri = folderUri,
    name = name,
    relativePath = relativePath,
    audioCount = audioCount,
    totalDurationMs = totalDurationMs,
    lastScannedAt = lastScannedAt
)

fun Playlist.toEntity(): PlaylistEntity = PlaylistEntity(
    playlistId = playlistId,
    rootTreeUri = rootTreeUri,
    folderDocumentId = folderDocumentId,
    folderUri = folderUri,
    name = name,
    relativePath = relativePath,
    audioCount = audioCount,
    totalDurationMs = totalDurationMs,
    lastScannedAt = lastScannedAt
)

fun AudioFileEntity.toDomain(): AudioTrack = AudioTrack(
    audioId = audioId,
    playlistId = playlistId,
    documentId = documentId,
    contentUri = contentUri,
    fileName = fileName,
    displayTitle = displayTitle,
    sortOrder = sortOrder,
    durationMs = durationMs,
    sizeBytes = sizeBytes,
    lastModified = lastModified
)

fun AudioTrack.toEntity(): AudioFileEntity = AudioFileEntity(
    audioId = audioId,
    playlistId = playlistId,
    documentId = documentId,
    contentUri = contentUri,
    fileName = fileName,
    displayTitle = displayTitle,
    sortOrder = sortOrder,
    durationMs = durationMs,
    sizeBytes = sizeBytes,
    lastModified = lastModified
)

fun PlaylistPlaybackStateEntity.toDomain(): PlaylistPlaybackState = PlaylistPlaybackState(
    playlistId = playlistId,
    currentAudioId = currentAudioId,
    currentAudioUri = currentAudioUri,
    positionMs = positionMs,
    repeatMode = repeatMode,
    lastPlayedAt = lastPlayedAt,
    currentAudioName = currentAudioName,
    updatedAt = updatedAt,
    playbackSpeed = playbackSpeed
)

fun PlaylistPlaybackState.toEntity(): PlaylistPlaybackStateEntity = PlaylistPlaybackStateEntity(
    playlistId = playlistId,
    currentAudioId = currentAudioId,
    currentAudioUri = currentAudioUri,
    positionMs = positionMs,
    repeatMode = repeatMode,
    lastPlayedAt = lastPlayedAt,
    currentAudioName = currentAudioName,
    updatedAt = updatedAt,
    playbackSpeed = playbackSpeed
)
