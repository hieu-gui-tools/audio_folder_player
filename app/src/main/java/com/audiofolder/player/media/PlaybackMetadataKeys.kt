package com.audiofolder.player.media

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import com.audiofolder.player.data.model.AudioTrack
import com.audiofolder.player.data.model.Playlist
import com.audiofolder.player.data.model.RepeatMode

object PlaybackMetadataKeys {
    const val EXTRA_PLAYLIST_ID = "extra_playlist_id"
    const val EXTRA_PLAYLIST_NAME = "extra_playlist_name"
    const val EXTRA_PLAYLIST_RELATIVE_PATH = "extra_playlist_relative_path"
    const val EXTRA_AUDIO_ID = "extra_audio_id"
    const val EXTRA_AUDIO_URI = "extra_audio_uri"
    const val EXTRA_AUDIO_TITLE = "extra_audio_title"
}

data class MediaItemDescriptor(
    val playlistId: String,
    val playlistName: String,
    val playlistRelativePath: String,
    val audioId: String,
    val audioUri: String,
    val audioTitle: String
)

fun buildMediaItem(playlist: Playlist, track: AudioTrack): MediaItem {
    val extras = Bundle().apply {
        putString(PlaybackMetadataKeys.EXTRA_PLAYLIST_ID, playlist.playlistId)
        putString(PlaybackMetadataKeys.EXTRA_PLAYLIST_NAME, playlist.name)
        putString(PlaybackMetadataKeys.EXTRA_PLAYLIST_RELATIVE_PATH, playlist.relativePath)
        putString(PlaybackMetadataKeys.EXTRA_AUDIO_ID, track.audioId)
        putString(PlaybackMetadataKeys.EXTRA_AUDIO_URI, track.contentUri)
        putString(PlaybackMetadataKeys.EXTRA_AUDIO_TITLE, track.displayTitle)
    }

    val metadata = MediaMetadata.Builder()
        .setTitle(track.displayTitle)
        .setAlbumTitle(playlist.name)
        .setSubtitle(playlist.relativePath)
        .setExtras(extras)
        .build()

    return MediaItem.Builder()
        .setMediaId(track.audioId)
        .setUri(Uri.parse(track.contentUri))
        .setMediaMetadata(metadata)
        .build()
}

fun MediaItem?.extractDescriptor(): MediaItemDescriptor? {
    val item = this ?: return null
    val extras = item.mediaMetadata.extras ?: return null
    val playlistId = extras.getString(PlaybackMetadataKeys.EXTRA_PLAYLIST_ID) ?: return null
    val audioId = extras.getString(PlaybackMetadataKeys.EXTRA_AUDIO_ID) ?: item.mediaId
    val audioUri = extras.getString(PlaybackMetadataKeys.EXTRA_AUDIO_URI)
        ?: item.localConfiguration?.uri?.toString()
        ?: return null
    val audioTitle = extras.getString(PlaybackMetadataKeys.EXTRA_AUDIO_TITLE)
        ?: item.mediaMetadata.title?.toString()
        ?: "Audio"
    val playlistName = extras.getString(PlaybackMetadataKeys.EXTRA_PLAYLIST_NAME)
        ?: item.mediaMetadata.albumTitle?.toString()
        ?: ""
    val playlistPath = extras.getString(PlaybackMetadataKeys.EXTRA_PLAYLIST_RELATIVE_PATH)
        ?: item.mediaMetadata.subtitle?.toString()
        ?: playlistName

    return MediaItemDescriptor(
        playlistId = playlistId,
        playlistName = playlistName,
        playlistRelativePath = playlistPath,
        audioId = audioId,
        audioUri = audioUri,
        audioTitle = audioTitle
    )
}

fun RepeatMode.toPlayerRepeatMode(): Int = when (this) {
    RepeatMode.OFF -> Player.REPEAT_MODE_OFF
    RepeatMode.ONE -> Player.REPEAT_MODE_ONE
    RepeatMode.ALL -> Player.REPEAT_MODE_ALL
}

fun Int.toDomainRepeatMode(): RepeatMode = when (this) {
    Player.REPEAT_MODE_ONE -> RepeatMode.ONE
    Player.REPEAT_MODE_ALL -> RepeatMode.ALL
    else -> RepeatMode.OFF
}
