package com.audiofolder.player.service

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.audiofolder.player.AudioFolderApplication
import com.audiofolder.player.MainActivity
import com.audiofolder.player.R
import com.audiofolder.player.data.model.PlaybackSpeed
import com.audiofolder.player.media.PlaylistForwardingPlayer
import com.audiofolder.player.media.extractDescriptor
import com.audiofolder.player.media.toDomainRepeatMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var exoPlayer: ExoPlayer? = null
    private var forwardingPlayer: PlaylistForwardingPlayer? = null
    private var mediaSession: MediaSession? = null
    private var periodicSaveJob: Job? = null

    private val container
        get() = (application as AudioFolderApplication).container

    override fun onCreate() {
        super.onCreate()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .setSeekBackIncrementMs(SEEK_INCREMENT_MS)
            .setSeekForwardIncrementMs(SEEK_INCREMENT_MS)
            .build()

        player.addListener(playerListener)
        val wrapped = PlaylistForwardingPlayer(player)

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_NOW_PLAYING, true)
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val session = MediaSession.Builder(this, wrapped)
            .setSessionActivity(sessionActivityPendingIntent)
            .build()

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(NOTIFICATION_CHANNEL_ID)
            .setChannelName(R.string.notification_channel_name)
            .build()
            .apply {
                setSmallIcon(R.drawable.ic_notification_audio)
            }

        setMediaNotificationProvider(notificationProvider)

        exoPlayer = player
        forwardingPlayer = wrapped
        mediaSession = session
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = exoPlayer
        serviceScope.launch {
            persistCurrentState(touchLastPlayedAt = true)
            if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
                stopSelf()
            }
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        periodicSaveJob?.cancel()
        runBlocking {
            withTimeoutOrNull(1_000L) {
                persistCurrentState(touchLastPlayedAt = true)
            }
        }
        mediaSession?.release()
        mediaSession = null
        exoPlayer?.removeListener(playerListener)
        exoPlayer?.release()
        exoPlayer = null
        forwardingPlayer = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                startPeriodicSave()
                schedulePersist(touchLastPlayedAt = true)
            } else {
                periodicSaveJob?.cancel()
                schedulePersist(touchLastPlayedAt = true)
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (mediaItem == null) return
            // Avoid overwriting a paused restored playlist's lastPlayedAt on initial playlist load
            val shouldPersist = reason != Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED ||
                (exoPlayer?.playWhenReady == true)
            if (shouldPersist) {
                schedulePersist(touchLastPlayedAt = true)
            }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int
        ) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK ||
                reason == Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT
            ) {
                schedulePersist(touchLastPlayedAt = true)
            }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            schedulePersist(touchLastPlayedAt = false)
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            schedulePersist(touchLastPlayedAt = false)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val player = exoPlayer ?: return
            if (playbackState == Player.STATE_READY) {
                val descriptor = player.currentMediaItem.extractDescriptor()
                val duration = player.duration
                if (descriptor != null && duration > 0L && duration != C.TIME_UNSET) {
                    serviceScope.launch(Dispatchers.IO) {
                        container.audioRepository.updateTrackDurationIfMissing(
                            audioId = descriptor.audioId,
                            playlistId = descriptor.playlistId,
                            durationMs = duration
                        )
                    }
                }
            } else if (playbackState == Player.STATE_ENDED) {
                periodicSaveJob?.cancel()
                schedulePersist(touchLastPlayedAt = true)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            periodicSaveJob?.cancel()
            schedulePersist(touchLastPlayedAt = false)
        }
    }

    private fun startPeriodicSave() {
        periodicSaveJob?.cancel()
        periodicSaveJob = serviceScope.launch {
            while (isActive) {
                delay(AUTOSAVE_INTERVAL_MS)
                if (exoPlayer?.isPlaying == true) {
                    persistCurrentState(touchLastPlayedAt = true)
                }
            }
        }
    }

    private fun schedulePersist(touchLastPlayedAt: Boolean) {
        serviceScope.launch {
            persistCurrentState(touchLastPlayedAt = touchLastPlayedAt)
        }
    }

    private suspend fun persistCurrentState(touchLastPlayedAt: Boolean) {
        val player = exoPlayer ?: return
        val descriptor = player.currentMediaItem.extractDescriptor() ?: return
        val position = player.currentPosition.coerceAtLeast(0L)
        val repeatMode = player.repeatMode.toDomainRepeatMode()
        val playbackSpeed = PlaybackSpeed.clamp(player.playbackParameters.speed)

        withContext(Dispatchers.IO + NonCancellable) {
            container.playbackRepository.saveState(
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
        const val EXTRA_OPEN_NOW_PLAYING = "extra_open_now_playing"
        private const val NOTIFICATION_CHANNEL_ID = "audio_folder_playback_channel"
        private const val SEEK_INCREMENT_MS = 10_000L
        private const val AUTOSAVE_INTERVAL_MS = 4_000L
    }
}
