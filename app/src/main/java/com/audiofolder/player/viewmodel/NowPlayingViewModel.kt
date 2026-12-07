package com.audiofolder.player.viewmodel

import androidx.lifecycle.ViewModel
import com.audiofolder.player.data.model.PlaybackUiState
import com.audiofolder.player.media.PlaybackController
import kotlinx.coroutines.flow.StateFlow

class NowPlayingViewModel(
    private val playbackController: PlaybackController
) : ViewModel() {

    val uiState: StateFlow<PlaybackUiState> = playbackController.uiState
    val artworkBytes: StateFlow<ByteArray?> = playbackController.currentArtworkBytes

    fun togglePlayPause() = playbackController.togglePlayPause()
    fun skipNext() = playbackController.skipNext()
    fun skipPrevious() = playbackController.skipPrevious()
    fun seekTo(positionMs: Long) = playbackController.seekTo(positionMs)
    fun seekForward10s() = playbackController.seekForward10s()
    fun seekBackward10s() = playbackController.seekBackward10s()
    fun cycleRepeatMode() = playbackController.cycleRepeatMode()
    fun setPlaybackSpeed(speed: Float) = playbackController.setPlaybackSpeed(speed)
    fun clearError() = playbackController.clearError()
}
