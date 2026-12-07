package com.audiofolder.player.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.audiofolder.player.data.model.AudioTrack
import com.audiofolder.player.data.model.PlaybackSpeed
import com.audiofolder.player.data.model.Playlist
import com.audiofolder.player.data.model.PlaylistPlaybackState
import com.audiofolder.player.data.model.RepeatMode
import com.audiofolder.player.media.PlaybackController
import com.audiofolder.player.repository.AudioRepository
import com.audiofolder.player.repository.PlaybackRepository
import com.audiofolder.player.repository.PlaylistRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class PlaylistDetailUiState(
    val playlist: Playlist? = null,
    val tracks: List<AudioTrack> = emptyList(),
    val savedState: PlaylistPlaybackState? = null,
    val isActivePlaylist: Boolean = false,
    val isPlaying: Boolean = false,
    val activeAudioId: String? = null,
    val activePositionMs: Long = 0L,
    val activeRepeatMode: RepeatMode = RepeatMode.OFF,
    val activePlaybackSpeed: Float = PlaybackSpeed.DEFAULT
)

class PlaylistDetailViewModel(
    private val playlistId: String,
    playlistRepository: PlaylistRepository,
    audioRepository: AudioRepository,
    playbackRepository: PlaybackRepository,
    private val playbackController: PlaybackController
) : ViewModel() {

    init {
        // Switching to this playlist restores its remembered track & position in Paused state
        playbackController.loadPlaylist(playlistId = playlistId, autoPlay = false)
    }

    val uiState: StateFlow<PlaylistDetailUiState> = combine(
        playlistRepository.observePlaylistById(playlistId),
        audioRepository.observeTracksForPlaylist(playlistId),
        playbackRepository.observeState(playlistId),
        playbackController.uiState
    ) { playlist, tracks, savedState, playback ->
        val isActive = playback.activePlaylistId == playlistId
        val activeAudioId = if (isActive) {
            playback.currentAudioId
        } else {
            savedState?.currentAudioId ?: tracks.firstOrNull()?.audioId
        }
        val activePositionMs = if (isActive) {
            playback.positionMs
        } else {
            savedState?.positionMs ?: 0L
        }
        val activeRepeatMode = if (isActive) {
            playback.repeatMode
        } else {
            savedState?.repeatMode ?: RepeatMode.OFF
        }
        val activePlaybackSpeed = if (isActive) {
            playback.playbackSpeed
        } else {
            PlaybackSpeed.clamp(savedState?.playbackSpeed ?: PlaybackSpeed.DEFAULT)
        }

        PlaylistDetailUiState(
            playlist = playlist,
            tracks = tracks,
            savedState = savedState,
            isActivePlaylist = isActive,
            isPlaying = isActive && playback.isPlaying,
            activeAudioId = activeAudioId,
            activePositionMs = activePositionMs,
            activeRepeatMode = activeRepeatMode,
            activePlaybackSpeed = activePlaybackSpeed
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = PlaylistDetailUiState()
    )

    fun resumeOrPlayPlaylist() {
        val current = playbackController.uiState.value
        if (current.activePlaylistId == playlistId) {
            playbackController.togglePlayPause()
        } else {
            playbackController.loadPlaylist(playlistId = playlistId, autoPlay = true)
        }
    }

    fun playTrackFromStart(audioId: String) {
        playbackController.playTrackFromStart(playlistId = playlistId, audioId = audioId)
    }

    fun cycleRepeatMode() {
        playbackController.cycleRepeatModeForPlaylist(playlistId)
    }

    fun setPlaybackSpeed(speed: Float) {
        playbackController.setPlaybackSpeedForPlaylist(playlistId, speed)
    }

    fun resetPlaylistProgress() {
        playbackController.resetPlaylist(playlistId)
    }
}
