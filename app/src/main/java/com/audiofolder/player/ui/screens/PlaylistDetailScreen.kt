package com.audiofolder.player.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.audiofolder.player.data.model.AudioTrack
import com.audiofolder.player.data.model.PlaybackSpeed
import com.audiofolder.player.data.model.PlaybackUiState
import com.audiofolder.player.data.model.RepeatMode
import com.audiofolder.player.ui.components.ConfirmActionDialog
import com.audiofolder.player.ui.components.MiniPlayerBar
import com.audiofolder.player.ui.components.PlaybackSpeedSheet
import com.audiofolder.player.util.TimeFormatter
import com.audiofolder.player.viewmodel.PlaylistDetailUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(
    uiState: PlaylistDetailUiState,
    playbackState: PlaybackUiState,
    onBack: () -> Unit,
    onResumeOrPlay: () -> Unit,
    onPlayTrackFromStart: (String) -> Unit,
    onCycleRepeat: () -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit,
    onResetProgress: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit
) {
    var showResetDialog by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }

    val playlist = uiState.playlist

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = playlist?.name ?: "Playlist",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (playlist != null) {
                            Text(
                                text = playlist.relativePath,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    TextButton(onClick = { showSpeedSheet = true }) {
                        Text(
                            text = PlaybackSpeed.format(uiState.activePlaybackSpeed),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (!PlaybackSpeed.isDefault(uiState.activePlaybackSpeed)) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    IconButton(onClick = onCycleRepeat) {
                        Icon(
                            imageVector = if (uiState.activeRepeatMode == RepeatMode.ONE) {
                                Icons.Rounded.RepeatOne
                            } else {
                                Icons.Rounded.Repeat
                            },
                            contentDescription = "Repeat mode",
                            tint = if (uiState.activeRepeatMode != RepeatMode.OFF) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    IconButton(onClick = { showResetDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = "Reset playback progress"
                        )
                    }
                }
            )
        },
        bottomBar = {
            MiniPlayerBar(
                playbackState = playbackState,
                onOpenNowPlaying = onOpenNowPlaying,
                onTogglePlayPause = onTogglePlayPause,
                onSkipNext = onSkipNext
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (playlist != null) {
                PlaylistSummaryHeader(
                    uiState = uiState,
                    onResumeOrPlay = onResumeOrPlay,
                    onResetClick = { showResetDialog = true }
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                itemsIndexed(
                    items = uiState.tracks,
                    key = { _, track -> track.audioId }
                ) { index, track ->
                    val isSelected = track.audioId == uiState.activeAudioId
                    TrackListItem(
                        index = index,
                        track = track,
                        isSelected = isSelected,
                        isPlaying = isSelected && uiState.isPlaying,
                        savedPositionMs = if (isSelected) uiState.activePositionMs else 0L,
                        onClick = { onPlayTrackFromStart(track.audioId) }
                    )
                    if (index < uiState.tracks.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        )
                    }
                }
            }
        }
    }

    if (showResetDialog) {
        ConfirmActionDialog(
            title = "Reset Playback Progress?",
            message = "Reset \"${playlist?.name ?: "this playlist"}\" back to track 1 at 00:00 and pause playback? Audio files are never deleted, and other playlists keep their progress.",
            confirmLabel = "Reset",
            onConfirm = {
                onResetProgress()
                showResetDialog = false
            },
            onDismiss = { showResetDialog = false }
        )
    }

    if (showSpeedSheet) {
        PlaybackSpeedSheet(
            currentSpeed = uiState.activePlaybackSpeed,
            onSelectSpeed = onSetPlaybackSpeed,
            onDismiss = { showSpeedSheet = false }
        )
    }
}

@Composable
private fun PlaylistSummaryHeader(
    uiState: PlaylistDetailUiState,
    onResumeOrPlay: () -> Unit,
    onResetClick: () -> Unit
) {
    val activeTrack = uiState.tracks.firstOrNull { it.audioId == uiState.activeAudioId }
        ?: uiState.tracks.firstOrNull()
    val hasSavedOffset = uiState.activePositionMs > 0L ||
        (activeTrack != null && uiState.tracks.firstOrNull()?.audioId != activeTrack.audioId)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val totalStr = TimeFormatter.formatTotalDuration(uiState.playlist?.totalDurationMs ?: 0L)
            val repeatLabel = when (uiState.activeRepeatMode) {
                RepeatMode.OFF -> "Repeat Off"
                RepeatMode.ONE -> "Repeat One"
                RepeatMode.ALL -> "Repeat All"
            }
            Text(
                text = buildString {
                    append("${uiState.tracks.size} tracks")
                    if (totalStr.isNotEmpty()) {
                        append(" • ")
                        append(totalStr)
                    }
                    append(" • ")
                    append(repeatLabel)
                    if (!PlaybackSpeed.isDefault(uiState.activePlaybackSpeed)) {
                        append(" • ")
                        append(PlaybackSpeed.format(uiState.activePlaybackSpeed))
                    }
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (activeTrack != null) {
                Text(
                    text = if (hasSavedOffset) {
                        "Resume: ${activeTrack.displayTitle} (${TimeFormatter.formatDuration(uiState.activePositionMs)})"
                    } else {
                        "Ready: ${activeTrack.displayTitle}"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onResumeOrPlay,
                    enabled = uiState.tracks.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = if (uiState.isPlaying) {
                            Icons.Rounded.Pause
                        } else {
                            Icons.Rounded.PlayArrow
                        },
                        contentDescription = null,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Text(
                        text = when {
                            uiState.isPlaying -> "Pause"
                            hasSavedOffset -> "Resume"
                            else -> "Play"
                        }
                    )
                }

                OutlinedButton(
                    onClick = onResetClick,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Text("Reset")
                }
            }
        }
    }
}

@Composable
private fun TrackListItem(
    index: Int,
    track: AudioTrack,
    isSelected: Boolean,
    isPlaying: Boolean,
    savedPositionMs: Long,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            modifier = Modifier.size(38.dp),
            shape = RoundedCornerShape(10.dp),
            color = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            }
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (isSelected) {
                    Icon(
                        imageVector = if (isPlaying) {
                            Icons.Rounded.GraphicEq
                        } else {
                            Icons.Rounded.PlayArrow
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Text(
                        text = (index + 1).toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = track.displayTitle,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            val metaParts = buildList {
                if (isSelected && savedPositionMs > 0L) {
                    add("Saved at ${TimeFormatter.formatDuration(savedPositionMs)}")
                }
                if (track.durationMs > 0L) {
                    add(TimeFormatter.formatDuration(track.durationMs))
                }
            }
            if (metaParts.isNotEmpty()) {
                Text(
                    text = metaParts.joinToString(" • "),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}
