package com.audiofolder.player.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.audiofolder.player.AppContainer

class AppViewModelFactory(
    private val container: AppContainer,
    private val playlistId: String? = null
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(LibraryViewModel::class.java) -> {
                LibraryViewModel(
                    preferencesRepository = container.preferencesRepository,
                    playlistRepository = container.playlistRepository,
                    scanCoordinator = container.scanCoordinator,
                    playbackController = container.playbackController
                ) as T
            }
            modelClass.isAssignableFrom(PlaylistDetailViewModel::class.java) -> {
                val targetPlaylistId = requireNotNull(playlistId) {
                    "playlistId is required for PlaylistDetailViewModel"
                }
                PlaylistDetailViewModel(
                    playlistId = targetPlaylistId,
                    playlistRepository = container.playlistRepository,
                    audioRepository = container.audioRepository,
                    playbackRepository = container.playbackRepository,
                    playbackController = container.playbackController
                ) as T
            }
            modelClass.isAssignableFrom(NowPlayingViewModel::class.java) -> {
                NowPlayingViewModel(
                    playbackController = container.playbackController
                ) as T
            }
            modelClass.isAssignableFrom(SettingsViewModel::class.java) -> {
                SettingsViewModel(
                    preferencesRepository = container.preferencesRepository,
                    scanCoordinator = container.scanCoordinator,
                    playbackController = container.playbackController
                ) as T
            }
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
