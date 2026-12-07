package com.audiofolder.player.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.audiofolder.player.data.model.PlaybackSpeed
import com.audiofolder.player.data.model.PlaybackUiState
import com.audiofolder.player.data.model.PlaylistSortOption
import com.audiofolder.player.data.model.PlaylistSummary
import com.audiofolder.player.data.model.RepeatMode
import com.audiofolder.player.ui.components.ConfirmActionDialog
import com.audiofolder.player.ui.components.MiniPlayerBar
import com.audiofolder.player.util.TimeFormatter
import com.audiofolder.player.viewmodel.LibraryUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    playbackState: PlaybackUiState,
    onOpenPlaylist: (String) -> Unit,
    onSelectRootFolder: () -> Unit,
    onRescan: () -> Unit,
    onCancelScan: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSortOptionChange: (PlaylistSortOption) -> Unit,
    onResetPlaylist: (String) -> Unit,
    onDismissScanError: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit
) {
    var showSearchBar by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var pendingResetTarget by remember { mutableStateOf<PlaylistSummary?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "AudioFolder Player",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitle = uiState.rootFolderName?.takeIf { it.isNotBlank() }
                        if (subtitle != null) {
                            Text(
                                text = "$subtitle • ${uiState.totalPlaylistsCount} playlists",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (showSearchBar && uiState.searchQuery.isNotEmpty()) {
                                onSearchQueryChange("")
                            }
                            showSearchBar = !showSearchBar
                        }
                    ) {
                        Icon(
                            imageVector = if (showSearchBar) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = "Search playlists"
                        )
                    }

                    Box {
                        IconButton(onClick = { showSortMenu = true }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = "Sort playlists"
                            )
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            SortMenuItem(
                                label = "Path (A–Z)",
                                selected = uiState.sortOption == PlaylistSortOption.PATH_ASC,
                                onClick = {
                                    onSortOptionChange(PlaylistSortOption.PATH_ASC)
                                    showSortMenu = false
                                }
                            )
                            SortMenuItem(
                                label = "Name (A–Z)",
                                selected = uiState.sortOption == PlaylistSortOption.NAME_ASC,
                                onClick = {
                                    onSortOptionChange(PlaylistSortOption.NAME_ASC)
                                    showSortMenu = false
                                }
                            )
                            SortMenuItem(
                                label = "Name (Z–A)",
                                selected = uiState.sortOption == PlaylistSortOption.NAME_DESC,
                                onClick = {
                                    onSortOptionChange(PlaylistSortOption.NAME_DESC)
                                    showSortMenu = false
                                }
                            )
                            SortMenuItem(
                                label = "Recently Played",
                                selected = uiState.sortOption == PlaylistSortOption.RECENTLY_PLAYED,
                                onClick = {
                                    onSortOptionChange(PlaylistSortOption.RECENTLY_PLAYED)
                                    showSortMenu = false
                                }
                            )
                        }
                    }

                    IconButton(onClick = onRescan, enabled = !uiState.scanProgress.isScanning) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Rescan folders"
                        )
                    }

                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings"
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
            AnimatedVisibility(visible = showSearchBar) {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Search playlist name or folder path...") },
                    singleLine = true,
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            if (!uiState.hasValidPermission) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "Folder access permission was lost or the folder was moved.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        Button(onClick = onSelectRootFolder) {
                            Text("Re-select Root Folder")
                        }
                    }
                }
            }

            uiState.scanError?.let { errorMsg ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = errorMsg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onDismissScanError) {
                            Text("Dismiss")
                        }
                    }
                }
            }

            AnimatedVisibility(visible = uiState.scanProgress.isScanning) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Scanning audio folders...",
                                style = MaterialTheme.typography.titleMedium
                            )
                            TextButton(onClick = onCancelScan) {
                                Text("Cancel")
                            }
                        }
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(
                            text = "${uiState.scanProgress.scannedFolders} folders • " +
                                "${uiState.scanProgress.discoveredPlaylists} playlists • " +
                                "${uiState.scanProgress.discoveredAudioFiles} audio files",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (uiState.scanProgress.currentPath.isNotBlank()) {
                            Text(
                                text = uiState.scanProgress.currentPath,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (uiState.playlists.isEmpty() && !uiState.scanProgress.isScanning) {
                EmptyLibraryState(
                    hasSearchQuery = uiState.searchQuery.isNotBlank(),
                    onClearSearch = { onSearchQueryChange("") },
                    onChangeFolder = onSelectRootFolder,
                    onRescan = onRescan
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 24.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = uiState.playlists,
                        key = { it.playlist.playlistId }
                    ) { summary ->
                        val isActive = summary.playlist.playlistId == uiState.activePlaylistId
                        PlaylistCard(
                            summary = summary,
                            isActive = isActive,
                            isActivelyPlaying = isActive && playbackState.isPlaying,
                            onClick = { onOpenPlaylist(summary.playlist.playlistId) },
                            onResetClick = { pendingResetTarget = summary }
                        )
                    }
                }
            }
        }
    }

    pendingResetTarget?.let { target ->
        ConfirmActionDialog(
            title = "Reset Playback Progress?",
            message = "This resets \"${target.playlist.name}\" (${target.playlist.relativePath}) back to the first track at 00:00. Your audio files will not be deleted, and other playlists remain untouched.",
            confirmLabel = "Reset Progress",
            onConfirm = {
                onResetPlaylist(target.playlist.playlistId)
                pendingResetTarget = null
            },
            onDismiss = { pendingResetTarget = null }
        )
    }
}

@Composable
private fun SortMenuItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = if (selected) {
            { Icon(Icons.Rounded.Check, contentDescription = null) }
        } else {
            null
        },
        onClick = onClick
    )
}

@Composable
private fun PlaylistCard(
    summary: PlaylistSummary,
    isActive: Boolean,
    isActivelyPlaying: Boolean,
    onClick: () -> Unit,
    onResetClick: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val playlist = summary.playlist
    val saved = summary.playbackState

    val containerColor = if (isActive) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val border = if (isActive) {
        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
    } else {
        null
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = border
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 14.dp, bottom = 14.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = RoundedCornerShape(14.dp),
                color = if (isActive) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isActivelyPlaying) {
                            Icons.Rounded.GraphicEq
                        } else {
                            Icons.Rounded.Folder
                        },
                        contentDescription = null,
                        tint = if (isActive) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        }
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = playlist.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (saved != null && saved.repeatMode != RepeatMode.OFF) {
                        Icon(
                            imageVector = if (saved.repeatMode == RepeatMode.ONE) {
                                Icons.Rounded.RepeatOne
                            } else {
                                Icons.Rounded.Repeat
                            },
                            contentDescription = "Repeat ${saved.repeatMode.name}",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (saved != null && !PlaybackSpeed.isDefault(saved.playbackSpeed)) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = PlaybackSpeed.format(saved.playbackSpeed),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Text(
                    text = playlist.relativePath,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val totalDurationStr = TimeFormatter.formatTotalDuration(playlist.totalDurationMs)
                val statsLine = buildString {
                    append("${playlist.audioCount} ")
                    append(if (playlist.audioCount == 1) "file" else "files")
                    if (totalDurationStr.isNotEmpty()) {
                        append(" • ")
                        append(totalDurationStr)
                    }
                }
                Text(
                    text = statsLine,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (saved != null && !saved.currentAudioName.isNullOrBlank()) {
                    val resumeLabel = "${saved.currentAudioName} • ${TimeFormatter.formatDuration(saved.positionMs)}"
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Text(
                            text = resumeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Playlist options"
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Open Playlist") },
                        leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onClick()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Reset Playback Progress") },
                        leadingIcon = { Icon(Icons.Rounded.RestartAlt, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onResetClick()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyLibraryState(
    hasSearchQuery: Boolean,
    onClearSearch: () -> Unit,
    onChangeFolder: () -> Unit,
    onRescan: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.LibraryMusic,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = if (hasSearchQuery) "No matching playlists" else "No MP3 or M4A playlists found",
            style = MaterialTheme.typography.titleLarge
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (hasSearchQuery) {
                "Try a different folder name or relative path."
            } else {
                "Make sure the selected folder or its subfolders contain MP3 or M4A audio files."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(20.dp))
        if (hasSearchQuery) {
            Button(onClick = onClearSearch) {
                Text("Clear Search")
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onRescan) {
                    Text("Rescan")
                }
                Button(onClick = onChangeFolder) {
                    Text("Change Folder")
                }
            }
        }
    }
}
