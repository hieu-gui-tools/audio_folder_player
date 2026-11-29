package com.audiofolder.player.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.audiofolder.player.data.model.PlaylistSortOption
import com.audiofolder.player.data.model.PlaylistSummary
import com.audiofolder.player.data.model.ScanProgress
import com.audiofolder.player.data.model.ThemeMode
import com.audiofolder.player.data.preferences.AppPreferences
import com.audiofolder.player.data.preferences.AppPreferencesRepository
import com.audiofolder.player.media.PlaybackController
import com.audiofolder.player.repository.LibraryScanCoordinator
import com.audiofolder.player.repository.PlaylistRepository
import com.audiofolder.player.util.NaturalSortComparator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryUiState(
    val isPreferencesLoaded: Boolean = false,
    val rootTreeUri: String? = null,
    val rootFolderName: String? = null,
    val hasValidPermission: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val sortOption: PlaylistSortOption = PlaylistSortOption.PATH_ASC,
    val searchQuery: String = "",
    val playlists: List<PlaylistSummary> = emptyList(),
    val totalPlaylistsCount: Int = 0,
    val scanProgress: ScanProgress = ScanProgress(),
    val activePlaylistId: String? = null,
    val scanError: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModel(
    private val preferencesRepository: AppPreferencesRepository,
    private val playlistRepository: PlaylistRepository,
    private val scanCoordinator: LibraryScanCoordinator,
    private val playbackController: PlaybackController
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val permissionValid = MutableStateFlow(true)
    private val preferencesReady = MutableStateFlow(false)

    private val playlistsFlow = preferencesRepository.preferencesFlow.flatMapLatest { prefs ->
        preferencesReady.value = true
        val rootUri = prefs.rootTreeUri
        if (rootUri.isNullOrBlank()) {
            permissionValid.value = true
            flowOf(emptyList())
        } else {
            permissionValid.value = scanCoordinator.hasValidRootPermission(rootUri)
            playlistRepository.observePlaylistsForRoot(rootUri)
        }
    }

    private data class CoreInputs(
        val prefs: AppPreferences,
        val playlists: List<PlaylistSummary>,
        val query: String,
        val scanProgress: ScanProgress
    )

    private val coreInputsFlow = combine(
        preferencesRepository.preferencesFlow,
        playlistsFlow,
        searchQuery,
        scanCoordinator.scanProgress
    ) { prefs, playlists, query, scanProgress ->
        CoreInputs(prefs, playlists, query, scanProgress)
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        coreInputsFlow,
        playbackController.uiState,
        permissionValid,
        scanCoordinator.lastScanError,
        preferencesReady
    ) { core, playbackState, hasPerm, scanErr, prefsLoaded ->
        val filtered = filterAndSort(
            items = core.playlists,
            query = core.query,
            sortOption = core.prefs.sortOption
        )
        LibraryUiState(
            isPreferencesLoaded = prefsLoaded,
            rootTreeUri = core.prefs.rootTreeUri,
            rootFolderName = core.prefs.rootFolderName,
            hasValidPermission = hasPerm,
            themeMode = core.prefs.themeMode,
            sortOption = core.prefs.sortOption,
            searchQuery = core.query,
            playlists = filtered,
            totalPlaylistsCount = core.playlists.size,
            scanProgress = core.scanProgress,
            activePlaylistId = playbackState.activePlaylistId,
            scanError = scanErr
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LibraryUiState()
    )

    fun onFolderSelected(treeUri: String, folderNameHint: String) {
        viewModelScope.launch {
            val currentUri = preferencesRepository.getSnapshot().rootTreeUri
            if (!currentUri.isNullOrBlank() && currentUri != treeUri) {
                playbackController.clearActivePlaybackForRootChange()
                preferencesRepository.setLastActivePlaylistId(null)
            }
            preferencesRepository.setRootFolder(treeUri, folderNameHint)
            permissionValid.value = scanCoordinator.hasValidRootPermission(treeUri)
            scanCoordinator.startScan(treeUri)
        }
    }

    fun rescanLibrary() {
        viewModelScope.launch {
            val rootUri = preferencesRepository.getSnapshot().rootTreeUri ?: return@launch
            val valid = scanCoordinator.hasValidRootPermission(rootUri)
            permissionValid.value = valid
            if (valid) {
                scanCoordinator.startScan(rootUri)
            }
        }
    }

    fun validateRootPermission() {
        viewModelScope.launch {
            val rootUri = preferencesRepository.getSnapshot().rootTreeUri
            permissionValid.value = if (rootUri.isNullOrBlank()) {
                true
            } else {
                scanCoordinator.hasValidRootPermission(rootUri)
            }
        }
    }

    fun cancelScan() {
        scanCoordinator.cancelScan()
    }

    fun clearScanError() {
        scanCoordinator.clearScanError()
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun updateSortOption(option: PlaylistSortOption) {
        viewModelScope.launch {
            preferencesRepository.setSortOption(option)
        }
    }

    fun resetPlaylistProgress(playlistId: String) {
        playbackController.resetPlaylist(playlistId)
    }

    private fun filterAndSort(
        items: List<PlaylistSummary>,
        query: String,
        sortOption: PlaylistSortOption
    ): List<PlaylistSummary> {
        val trimmed = query.trim()
        val filtered = if (trimmed.isEmpty()) {
            items
        } else {
            items.filter { summary ->
                summary.playlist.name.contains(trimmed, ignoreCase = true) ||
                    summary.playlist.relativePath.contains(trimmed, ignoreCase = true)
            }
        }

        return when (sortOption) {
            PlaylistSortOption.NAME_ASC -> filtered.sortedWith { a, b ->
                val nameCmp = NaturalSortComparator.compare(a.playlist.name, b.playlist.name)
                if (nameCmp != 0) nameCmp
                else NaturalSortComparator.compare(a.playlist.relativePath, b.playlist.relativePath)
            }
            PlaylistSortOption.NAME_DESC -> filtered.sortedWith { a, b ->
                val nameCmp = NaturalSortComparator.compare(b.playlist.name, a.playlist.name)
                if (nameCmp != 0) nameCmp
                else NaturalSortComparator.compare(a.playlist.relativePath, b.playlist.relativePath)
            }
            PlaylistSortOption.PATH_ASC -> filtered.sortedWith { a, b ->
                NaturalSortComparator.compare(a.playlist.relativePath, b.playlist.relativePath)
            }
            PlaylistSortOption.RECENTLY_PLAYED -> filtered.sortedWith { a, b ->
                val timeA = a.playbackState?.lastPlayedAt ?: 0L
                val timeB = b.playbackState?.lastPlayedAt ?: 0L
                val timeCmp = timeB.compareTo(timeA)
                if (timeCmp != 0) timeCmp
                else NaturalSortComparator.compare(a.playlist.relativePath, b.playlist.relativePath)
            }
        }
    }
}
