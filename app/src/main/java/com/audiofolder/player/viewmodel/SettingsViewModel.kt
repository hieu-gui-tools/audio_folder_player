package com.audiofolder.player.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.audiofolder.player.BuildConfig
import com.audiofolder.player.data.model.ScanProgress
import com.audiofolder.player.data.model.ThemeMode
import com.audiofolder.player.data.preferences.AppPreferencesRepository
import com.audiofolder.player.media.PlaybackController
import com.audiofolder.player.repository.LibraryScanCoordinator
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val rootTreeUri: String? = null,
    val rootFolderName: String? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val scanProgress: ScanProgress = ScanProgress(),
    val appVersion: String = BuildConfig.VERSION_NAME
)

class SettingsViewModel(
    private val preferencesRepository: AppPreferencesRepository,
    private val scanCoordinator: LibraryScanCoordinator,
    private val playbackController: PlaybackController
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesRepository.preferencesFlow,
        scanCoordinator.scanProgress
    ) { prefs, scanProgress ->
        SettingsUiState(
            rootTreeUri = prefs.rootTreeUri,
            rootFolderName = prefs.rootFolderName,
            themeMode = prefs.themeMode,
            scanProgress = scanProgress,
            appVersion = BuildConfig.VERSION_NAME
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState()
    )

    fun setThemeMode(themeMode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(themeMode)
        }
    }

    fun onFolderSelected(treeUri: String, folderNameHint: String) {
        viewModelScope.launch {
            val currentUri = preferencesRepository.getSnapshot().rootTreeUri
            if (!currentUri.isNullOrBlank() && currentUri != treeUri) {
                playbackController.clearActivePlaybackForRootChange()
                preferencesRepository.setLastActivePlaylistId(null)
            }
            preferencesRepository.setRootFolder(treeUri, folderNameHint)
            scanCoordinator.startScan(treeUri)
        }
    }

    fun rescanLibrary() {
        viewModelScope.launch {
            val rootUri = preferencesRepository.getSnapshot().rootTreeUri ?: return@launch
            if (scanCoordinator.hasValidRootPermission(rootUri)) {
                scanCoordinator.startScan(rootUri)
            }
        }
    }

    fun resetAllProgress() {
        playbackController.resetAllProgress()
    }
}
