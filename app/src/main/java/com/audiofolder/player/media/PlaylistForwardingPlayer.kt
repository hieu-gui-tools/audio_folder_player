package com.audiofolder.player.media

import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.ForwardingPlayer

/**
 * Customizes Next/Previous behavior so that even when REPEAT_MODE_ONE is active,
 * explicitly pressing Next advances to the next track in the playlist (while keeping
 * Repeat One enabled), and Previous returns to track start after 3s or jumps back.
 */
@OptIn(UnstableApi::class)
class PlaylistForwardingPlayer(
    private val innerPlayer: Player
) : ForwardingPlayer(innerPlayer) {

    override fun hasNextMediaItem(): Boolean {
        val count = innerPlayer.mediaItemCount
        if (count <= 0) return false
        return when (innerPlayer.repeatMode) {
            Player.REPEAT_MODE_ONE -> innerPlayer.currentMediaItemIndex < count - 1
            else -> super.hasNextMediaItem()
        }
    }

    override fun hasPreviousMediaItem(): Boolean {
        val count = innerPlayer.mediaItemCount
        if (count <= 0) return false
        return when (innerPlayer.repeatMode) {
            Player.REPEAT_MODE_ONE -> innerPlayer.currentMediaItemIndex > 0 || innerPlayer.currentPosition > PREVIOUS_SEEK_THRESHOLD_MS
            else -> super.hasPreviousMediaItem()
        }
    }

    override fun getAvailableCommands(): Player.Commands {
        val base = super.getAvailableCommands()
        if (innerPlayer.mediaItemCount <= 0) return base
        return base.buildUpon()
            .add(Player.COMMAND_SEEK_TO_NEXT)
            .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
            .add(Player.COMMAND_SEEK_TO_PREVIOUS)
            .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
            .build()
    }

    override fun isCommandAvailable(command: Int): Boolean {
        if (innerPlayer.mediaItemCount > 0 && (
                command == Player.COMMAND_SEEK_TO_NEXT ||
                    command == Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM ||
                    command == Player.COMMAND_SEEK_TO_PREVIOUS ||
                    command == Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM
                )
        ) {
            return true
        }
        return super.isCommandAvailable(command)
    }

    override fun seekToNext() {
        handleSeekToNext()
    }

    override fun seekToNextMediaItem() {
        handleSeekToNext()
    }

    override fun seekToPrevious() {
        handleSeekToPrevious()
    }

    override fun seekToPreviousMediaItem() {
        handleSeekToPrevious()
    }

    private fun handleSeekToNext() {
        val count = innerPlayer.mediaItemCount
        if (count <= 0) return
        val currentIdx = innerPlayer.currentMediaItemIndex
        if (innerPlayer.repeatMode == Player.REPEAT_MODE_ONE) {
            if (currentIdx + 1 < count) {
                innerPlayer.seekTo(currentIdx + 1, 0L)
            }
        } else {
            super.seekToNext()
        }
    }

    private fun handleSeekToPrevious() {
        val count = innerPlayer.mediaItemCount
        if (count <= 0) return
        val currentIdx = innerPlayer.currentMediaItemIndex
        if (innerPlayer.repeatMode == Player.REPEAT_MODE_ONE) {
            if (innerPlayer.currentPosition > PREVIOUS_SEEK_THRESHOLD_MS) {
                innerPlayer.seekTo(currentIdx, 0L)
            } else if (currentIdx > 0) {
                innerPlayer.seekTo(currentIdx - 1, 0L)
            } else {
                innerPlayer.seekTo(0, 0L)
            }
        } else {
            super.seekToPrevious()
        }
    }

    companion object {
        private const val PREVIOUS_SEEK_THRESHOLD_MS = 3_000L
    }
}
