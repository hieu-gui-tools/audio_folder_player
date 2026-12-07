package com.audiofolder.player.media

import android.content.ComponentName
import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.audiofolder.player.data.model.PlaybackSpeed
import com.audiofolder.player.data.model.PlaybackUiState
import com.audiofolder.player.data.model.RepeatMode
import com.audiofolder.player.data.preferences.AppPreferencesRepository
import com.audiofolder.player.repository.AudioRepository
import com.audiofolder.player.repository.PlaybackRepository
import com.audiofolder.player.repository.PlaylistRepository
import com.audiofolder.player.scanner.AudioMetadataExtractor
import com.audiofolder.player.service.PlaybackService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class PlaybackController(
    private val context: Context,
    private val playlistRepository: PlaylistRepository,
    private val audioRepository: AudioRepository,
    private val playbackRepository: PlaybackRepository,
    private val preferencesRepository: AppPreferencesRepository,
    private val metadataExtractor: AudioMetadataExtractor
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val connectMutex = Mutex()
    private val commandMutex = Mutex()

    private var mediaController: MediaController? = null
    private var positionTickerJob: Job? = null
    private var artworkLoadJob: Job? = null
    private var lastLoadedArtworkUri: String? = null

    private val _uiState = MutableStateFlow(PlaybackUiState())
    val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

    private val _currentArtworkBytes = MutableStateFlow<ByteArray?>(null)
    val currentArtworkBytes: StateFlow<ByteArray?> = _currentArtworkBytes.asStateFlow()

    fun connect() {
        scope.launch {
            ensureController()
            restoreLastActivePlaylistIfIdle()
        }
    }

    private suspend fun ensureController(): MediaController? {
        mediaController?.let { existing ->
            if (existing.isConnected) return existing
        }

        return connectMutex.withLock {
            mediaController?.let { existing ->
                if (existing.isConnected) return@withLock existing
            }
            val token = SessionToken(
                context,
                ComponentName(context, PlaybackService::class.java)
            )
            val controller = runCatching {
                MediaController.Builder(context, token).buildAsync().await()
            }.getOrNull() ?: return@withLock null

            controller.addListener(controllerListener)
            mediaController = controller
            syncUiFromController(controller)
            controller
        }
    }

    suspend fun restoreLastActivePlaylistIfIdle() {
        val controller = ensureController() ?: return
        if (controller.mediaItemCount > 0) {
            syncUiFromController(controller)
            return
        }
        val lastPlaylistId = preferencesRepository.getSnapshot().lastActivePlaylistId ?: return
        loadPlaylist(playlistId = lastPlaylistId, autoPlay = false)
    }

    /**
     * Switches playback context to [playlistId], saving the previous playlist's live state first.
     * By default [autoPlay] is false so switching playlists restores the remembered track &
     * position in a paused state until the user explicitly presses Play.
     */
    fun loadPlaylist(playlistId: String, autoPlay: Boolean = false) {
        scope.launch {
            commandMutex.withLock {
                val controller = ensureController() ?: return@withLock

                // Always persist the currently active playlist before switching
                persistControllerStateInternal(controller, touchLastPlayedAt = true)

                val currentDescriptor = controller.currentMediaItem.extractDescriptor()
                if (currentDescriptor?.playlistId == playlistId && controller.mediaItemCount > 0) {
                    if (autoPlay && !controller.isPlaying) {
                        controller.play()
                    }
                    syncUiFromController(controller)
                    return@withLock
                }

                val playlist = playlistRepository.getPlaylistById(playlistId) ?: return@withLock
                val tracks = audioRepository.getTracksForPlaylist(playlistId)
                if (tracks.isEmpty()) return@withLock

                val resolved = playbackRepository.resolvePlaybackRestore(playlistId, tracks)
                val targetIndex = resolved.trackIndex.coerceIn(0, tracks.lastIndex)
                val mediaItems = tracks.map { buildMediaItem(playlist, it) }

                controller.repeatMode = resolved.repeatMode.toPlayerRepeatMode()
                controller.setPlaybackSpeed(resolved.playbackSpeed)
                controller.setMediaItems(mediaItems, targetIndex, resolved.positionMs)
                controller.prepare()
                controller.playWhenReady = autoPlay

                preferencesRepository.setLastActivePlaylistId(playlistId)

                if (autoPlay) {
                    val targetTrack = tracks[targetIndex]
                    withContext(Dispatchers.IO) {
                        playbackRepository.saveState(
                            playlistId = playlistId,
                            currentAudioId = targetTrack.audioId,
                            currentAudioUri = targetTrack.contentUri,
                            currentAudioName = targetTrack.displayTitle,
                            positionMs = resolved.positionMs,
                            repeatMode = resolved.repeatMode,
                            playbackSpeed = resolved.playbackSpeed,
                            touchLastPlayedAt = true
                        )
                    }
                }

                syncUiFromController(controller)
            }
        }
    }

    fun playTrackFromStart(playlistId: String, audioId: String) {
        scope.launch {
            commandMutex.withLock {
                val controller = ensureController() ?: return@withLock
                val currentDescriptor = controller.currentMediaItem.extractDescriptor()

                if (currentDescriptor?.playlistId != playlistId) {
                    persistControllerStateInternal(controller, touchLastPlayedAt = true)
                }

                val playlist = playlistRepository.getPlaylistById(playlistId) ?: return@withLock
                val tracks = audioRepository.getTracksForPlaylist(playlistId)
                if (tracks.isEmpty()) return@withLock

                val targetIndex = tracks.indexOfFirst { it.audioId == audioId }.let {
                    if (it >= 0) it else 0
                }
                val targetTrack = tracks[targetIndex]
                val savedState = playbackRepository.getState(playlistId)
                val savedRepeat = savedState?.repeatMode ?: RepeatMode.OFF
                val savedSpeed = PlaybackSpeed.clamp(savedState?.playbackSpeed ?: PlaybackSpeed.DEFAULT)

                if (currentDescriptor?.playlistId == playlistId && controller.mediaItemCount == tracks.size) {
                    controller.setPlaybackSpeed(savedSpeed)
                    controller.seekTo(targetIndex, 0L)
                    controller.playWhenReady = true
                    controller.play()
                } else {
                    val mediaItems = tracks.map { buildMediaItem(playlist, it) }
                    controller.repeatMode = savedRepeat.toPlayerRepeatMode()
                    controller.setPlaybackSpeed(savedSpeed)
                    controller.setMediaItems(mediaItems, targetIndex, 0L)
                    controller.prepare()
                    controller.playWhenReady = true
                }

                preferencesRepository.setLastActivePlaylistId(playlistId)
                withContext(Dispatchers.IO) {
                    playbackRepository.saveState(
                        playlistId = playlistId,
                        currentAudioId = targetTrack.audioId,
                        currentAudioUri = targetTrack.contentUri,
                        currentAudioName = targetTrack.displayTitle,
                        positionMs = 0L,
                        repeatMode = savedRepeat,
                        playbackSpeed = savedSpeed,
                        touchLastPlayedAt = true
                    )
                }
                syncUiFromController(controller)
            }
        }
    }

    fun togglePlayPause() {
        scope.launch {
            val controller = ensureController() ?: return@launch
            if (controller.mediaItemCount == 0) {
                restoreLastActivePlaylistIfIdle()
                return@launch
            }
            if (controller.isPlaying) {
                controller.pause()
                persistControllerStateInternal(controller, touchLastPlayedAt = true)
            } else {
                if (controller.playbackState == Player.STATE_ENDED) {
                    controller.seekTo(0, 0L)
                }
                if (controller.playbackState == Player.STATE_IDLE) {
                    controller.prepare()
                }
                controller.play()
            }
            syncUiFromController(controller)
        }
    }

    fun skipNext() {
        scope.launch {
            val controller = ensureController() ?: return@launch
            if (controller.mediaItemCount == 0) return@launch
            controller.seekToNextMediaItem()
            persistControllerStateInternal(controller, touchLastPlayedAt = true)
            syncUiFromController(controller)
        }
    }

    fun skipPrevious() {
        scope.launch {
            val controller = ensureController() ?: return@launch
            if (controller.mediaItemCount == 0) return@launch
            controller.seekToPreviousMediaItem()
            persistControllerStateInternal(controller, touchLastPlayedAt = true)
            syncUiFromController(controller)
        }
    }

    fun seekTo(positionMs: Long) {
        scope.launch {
            val controller = ensureController() ?: return@launch
            if (controller.mediaItemCount == 0) return@launch
            val duration = controller.duration.takeIf { it > 0L && it != C.TIME_UNSET }
            val target = if (duration != null) {
                positionMs.coerceIn(0L, duration)
            } else {
                positionMs.coerceAtLeast(0L)
            }
            controller.seekTo(target)
            persistControllerStateInternal(controller, touchLastPlayedAt = true)
            syncUiFromController(controller)
        }
    }

    fun seekForward10s() {
        scope.launch {
            val controller = ensureController() ?: return@launch
            if (controller.mediaItemCount == 0) return@launch
            val duration = controller.duration.takeIf { it > 0L && it != C.TIME_UNSET }
            val nextPos = controller.currentPosition + SEEK_STEP_MS
            val clamped = if (duration != null) nextPos.coerceAtMost(duration) else nextPos
            controller.seekTo(clamped)
            persistControllerStateInternal(controller, touchLastPlayedAt = true)
            syncUiFromController(controller)
        }
    }

    fun seekBackward10s() {
        scope.launch {
            val controller = ensureController() ?: return@launch
            if (controller.mediaItemCount == 0) return@launch
            val prevPos = (controller.currentPosition - SEEK_STEP_MS).coerceAtLeast(0L)
            controller.seekTo(prevPos)
            persistControllerStateInternal(controller, touchLastPlayedAt = true)
            syncUiFromController(controller)
        }
    }

    fun cycleRepeatMode() {
        scope.launch {
            commandMutex.withLock {
                val controller = ensureController() ?: return@withLock
                cycleRepeatModeOnController(controller)
            }
        }
    }

    fun cycleRepeatModeForPlaylist(playlistId: String) {
        scope.launch {
            commandMutex.withLock {
                val controller = ensureController() ?: return@withLock
                val currentDescriptor = controller.currentMediaItem.extractDescriptor()
                if (currentDescriptor?.playlistId == playlistId && controller.mediaItemCount > 0) {
                    cycleRepeatModeOnController(controller)
                } else {
                    val tracks = withContext(Dispatchers.IO) {
                        audioRepository.getTracksForPlaylist(playlistId)
                    }
                    val currentRepeat = withContext(Dispatchers.IO) {
                        playbackRepository.getState(playlistId)?.repeatMode ?: RepeatMode.OFF
                    }
                    val nextMode = currentRepeat.next()
                    withContext(Dispatchers.IO + NonCancellable) {
                        playbackRepository.updateRepeatMode(
                            playlistId = playlistId,
                            repeatMode = nextMode,
                            fallbackFirstTrack = tracks.firstOrNull()
                        )
                    }
                }
            }
        }
    }

    private suspend fun cycleRepeatModeOnController(controller: MediaController) {
        val nextMode = controller.repeatMode.toDomainRepeatMode().next()
        val descriptor = controller.currentMediaItem.extractDescriptor()
        val positionMs = controller.currentPosition.coerceAtLeast(0L)
        val playbackSpeed = PlaybackSpeed.clamp(controller.playbackParameters.speed)

        controller.repeatMode = nextMode.toPlayerRepeatMode()
        syncUiFromController(controller)

        if (descriptor != null) {
            withContext(Dispatchers.IO + NonCancellable) {
                playbackRepository.saveState(
                    playlistId = descriptor.playlistId,
                    currentAudioId = descriptor.audioId,
                    currentAudioUri = descriptor.audioUri,
                    currentAudioName = descriptor.audioTitle,
                    positionMs = positionMs,
                    repeatMode = nextMode,
                    playbackSpeed = playbackSpeed,
                    touchLastPlayedAt = false
                )
            }
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        scope.launch {
            commandMutex.withLock {
                val controller = ensureController() ?: return@withLock
                setPlaybackSpeedOnController(controller, speed)
            }
        }
    }

    fun setPlaybackSpeedForPlaylist(playlistId: String, speed: Float) {
        scope.launch {
            commandMutex.withLock {
                val controller = ensureController() ?: return@withLock
                val currentDescriptor = controller.currentMediaItem.extractDescriptor()
                if (currentDescriptor?.playlistId == playlistId && controller.mediaItemCount > 0) {
                    setPlaybackSpeedOnController(controller, speed)
                } else {
                    val tracks = withContext(Dispatchers.IO) {
                        audioRepository.getTracksForPlaylist(playlistId)
                    }
                    withContext(Dispatchers.IO + NonCancellable) {
                        playbackRepository.updatePlaybackSpeed(
                            playlistId = playlistId,
                            playbackSpeed = speed,
                            fallbackFirstTrack = tracks.firstOrNull()
                        )
                    }
                }
            }
        }
    }

    private suspend fun setPlaybackSpeedOnController(controller: MediaController, speed: Float) {
        val clampedSpeed = PlaybackSpeed.clamp(speed)
        val descriptor = controller.currentMediaItem.extractDescriptor()
        val positionMs = controller.currentPosition.coerceAtLeast(0L)
        val repeatMode = controller.repeatMode.toDomainRepeatMode()

        controller.setPlaybackSpeed(clampedSpeed)
        syncUiFromController(controller)

        if (descriptor != null) {
            withContext(Dispatchers.IO + NonCancellable) {
                playbackRepository.saveState(
                    playlistId = descriptor.playlistId,
                    currentAudioId = descriptor.audioId,
                    currentAudioUri = descriptor.audioUri,
                    currentAudioName = descriptor.audioTitle,
                    positionMs = positionMs,
                    repeatMode = repeatMode,
                    playbackSpeed = clampedSpeed,
                    touchLastPlayedAt = false
                )
            }
        }
    }

    fun resetPlaylist(playlistId: String) {
        scope.launch {
            commandMutex.withLock {
                val tracks = withContext(Dispatchers.IO) {
                    audioRepository.getTracksForPlaylist(playlistId)
                }
                withContext(Dispatchers.IO) {
                    playbackRepository.resetPlaylistProgress(playlistId, tracks)
                }

                val controller = mediaController
                val activePlaylistId = controller?.currentMediaItem.extractDescriptor()?.playlistId
                if (controller != null && activePlaylistId == playlistId) {
                    controller.pause()
                    controller.repeatMode = Player.REPEAT_MODE_OFF
                    controller.setPlaybackSpeed(PlaybackSpeed.DEFAULT)
                    if (controller.mediaItemCount > 0) {
                        controller.seekTo(0, 0L)
                    }
                    syncUiFromController(controller)
                }
            }
        }
    }

    fun resetAllProgress() {
        scope.launch {
            commandMutex.withLock {
                withContext(Dispatchers.IO) {
                    playbackRepository.resetAllProgress()
                }
                val controller = mediaController
                if (controller != null && controller.mediaItemCount > 0) {
                    controller.pause()
                    controller.repeatMode = Player.REPEAT_MODE_OFF
                    controller.setPlaybackSpeed(PlaybackSpeed.DEFAULT)
                    controller.seekTo(0, 0L)
                    syncUiFromController(controller)
                }
            }
        }
    }

    fun clearActivePlaybackForRootChange() {
        scope.launch {
            commandMutex.withLock {
                val controller = mediaController ?: return@withLock
                persistControllerStateInternal(controller, touchLastPlayedAt = true)
                controller.stop()
                controller.clearMediaItems()
                _currentArtworkBytes.value = null
                lastLoadedArtworkUri = null
                _uiState.value = PlaybackUiState()
            }
        }
    }

    fun persistCurrentStateNow() {
        val controller = mediaController ?: return
        scope.launch {
            persistControllerStateInternal(controller, touchLastPlayedAt = true)
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }

    private val controllerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            syncUiFromController(player)
        }

        override fun onPlayerError(error: PlaybackException) {
            _uiState.value = _uiState.value.copy(
                isPlaying = false,
                isBuffering = false,
                errorMessage = "Unable to play this audio file. It may be corrupted or moved."
            )
        }
    }

    private fun syncUiFromController(player: Player) {
        val descriptor = player.currentMediaItem.extractDescriptor()
        val duration = player.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
        val position = player.currentPosition.coerceAtLeast(0L)
        val isPlaying = player.isPlaying

        _uiState.value = PlaybackUiState(
            activePlaylistId = descriptor?.playlistId,
            activePlaylistName = descriptor?.playlistName.orEmpty(),
            activePlaylistRelativePath = descriptor?.playlistRelativePath.orEmpty(),
            currentAudioId = descriptor?.audioId,
            currentAudioTitle = descriptor?.audioTitle.orEmpty(),
            currentAudioUri = descriptor?.audioUri,
            currentTrackIndex = player.currentMediaItemIndex,
            totalTracks = player.mediaItemCount,
            positionMs = position,
            durationMs = duration,
            isPlaying = isPlaying,
            isBuffering = player.playbackState == Player.STATE_BUFFERING,
            repeatMode = player.repeatMode.toDomainRepeatMode(),
            playbackSpeed = PlaybackSpeed.clamp(player.playbackParameters.speed),
            errorMessage = if (player.playerError != null) {
                "Unable to play this audio file. It may be corrupted or moved."
            } else {
                null
            }
        )

        updateArtworkIfNeeded(descriptor?.audioUri)
        if (isPlaying) {
            startPositionTicker()
        } else {
            positionTickerJob?.cancel()
        }
    }

    private fun startPositionTicker() {
        if (positionTickerJob?.isActive == true) return
        positionTickerJob = scope.launch {
            while (isActive) {
                val controller = mediaController ?: break
                if (!controller.isPlaying) break
                val duration = controller.duration.takeIf { it > 0L && it != C.TIME_UNSET }
                    ?: _uiState.value.durationMs
                _uiState.value = _uiState.value.copy(
                    positionMs = controller.currentPosition.coerceAtLeast(0L),
                    durationMs = duration
                )
                delay(UI_TICK_INTERVAL_MS)
            }
        }
    }

    private fun updateArtworkIfNeeded(audioUri: String?) {
        if (audioUri == lastLoadedArtworkUri) return
        lastLoadedArtworkUri = audioUri
        artworkLoadJob?.cancel()

        if (audioUri.isNullOrBlank()) {
            _currentArtworkBytes.value = null
            return
        }

        artworkLoadJob = scope.launch {
            val bytes = metadataExtractor.extractEmbeddedArtwork(audioUri)
            if (lastLoadedArtworkUri == audioUri) {
                _currentArtworkBytes.value = bytes
            }
        }
    }

    private suspend fun persistControllerStateInternal(
        controller: MediaController,
        touchLastPlayedAt: Boolean
    ) {
        val descriptor = controller.currentMediaItem.extractDescriptor() ?: return
        val position = controller.currentPosition.coerceAtLeast(0L)
        val repeatMode = controller.repeatMode.toDomainRepeatMode()
        val playbackSpeed = PlaybackSpeed.clamp(controller.playbackParameters.speed)
        withContext(Dispatchers.IO + NonCancellable) {
            playbackRepository.saveState(
                playlistId = descriptor.playlistId,
                currentAudioId = descriptor.audioId,
                currentAudioUri = descriptor.audioUri,
                currentAudioName = descriptor.audioTitle,
                positionMs = position,
                repeatMode = repeatMode,
                playbackSpeed = playbackSpeed,
                touchLastPlayedAt = touchLastPlayedAt
            )
        }
    }

    companion object {
        private const val SEEK_STEP_MS = 10_000L
        private const val UI_TICK_INTERVAL_MS = 500L
    }
}
