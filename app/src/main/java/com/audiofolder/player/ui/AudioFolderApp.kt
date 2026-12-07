package com.audiofolder.player.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.audiofolder.player.AppContainer
import com.audiofolder.player.ui.screens.LibraryScreen
import com.audiofolder.player.ui.screens.NowPlayingScreen
import com.audiofolder.player.ui.screens.PlaylistDetailScreen
import com.audiofolder.player.ui.screens.SettingsScreen
import com.audiofolder.player.ui.screens.WelcomeScreen
import com.audiofolder.player.ui.theme.AudioFolderPlayerTheme
import com.audiofolder.player.viewmodel.AppViewModelFactory
import com.audiofolder.player.viewmodel.LibraryViewModel
import com.audiofolder.player.viewmodel.NowPlayingViewModel
import com.audiofolder.player.viewmodel.PlaylistDetailViewModel
import com.audiofolder.player.viewmodel.SettingsViewModel

object AppRoutes {
    const val WELCOME = "welcome"
    const val LIBRARY = "library"
    const val PLAYLIST_DETAIL = "playlist/{playlistId}"
    const val NOW_PLAYING = "now_playing"
    const val SETTINGS = "settings"

    fun playlistDetail(playlistId: String): String = "playlist/${Uri.encode(playlistId)}"
}

@Composable
fun AudioFolderApp(
    container: AppContainer,
    openNowPlayingSignal: Int
) {
    val context = LocalContext.current
    val navController = rememberNavController()

    val libraryViewModel: LibraryViewModel = viewModel(
        factory = AppViewModelFactory(container)
    )
    val nowPlayingViewModel: NowPlayingViewModel = viewModel(
        factory = AppViewModelFactory(container)
    )

    val libraryState by libraryViewModel.uiState.collectAsStateWithLifecycle()
    val playbackState by nowPlayingViewModel.uiState.collectAsStateWithLifecycle()
    val artworkBytes by nowPlayingViewModel.artworkBytes.collectAsStateWithLifecycle()

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val folderName = runCatching {
                DocumentFile.fromTreeUri(context, treeUri)?.name
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: "AudioLibrary"

            libraryViewModel.onFolderSelected(treeUri.toString(), folderName)

            if (navController.currentDestination?.route == AppRoutes.WELCOME) {
                navController.navigate(AppRoutes.LIBRARY) {
                    popUpTo(AppRoutes.WELCOME) { inclusive = true }
                }
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                libraryViewModel.validateRootPermission()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(openNowPlayingSignal) {
        if (openNowPlayingSignal > 0 && libraryState.isPreferencesLoaded) {
            navController.navigate(AppRoutes.NOW_PLAYING) {
                launchSingleTop = true
            }
        }
    }

    AudioFolderPlayerTheme(themeMode = libraryState.themeMode) {
        if (!libraryState.isPreferencesLoaded) {
            Surface(modifier = Modifier.fillMaxSize()) {
                Box(contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        } else {
            val hasRoot = !libraryState.rootTreeUri.isNullOrBlank()
            val startDestination = remember {
                if (hasRoot && libraryState.hasValidPermission) {
                    AppRoutes.LIBRARY
                } else {
                    AppRoutes.WELCOME
                }
            }

            NavHost(
                navController = navController,
                startDestination = startDestination
            ) {
                composable(AppRoutes.WELCOME) {
                    WelcomeScreen(
                        permissionRevoked = hasRoot && !libraryState.hasValidPermission,
                        onSelectFolder = { folderPickerLauncher.launch(null) }
                    )
                }

                composable(AppRoutes.LIBRARY) {
                    LibraryScreen(
                        uiState = libraryState,
                        playbackState = playbackState,
                        onOpenPlaylist = { playlistId ->
                            navController.navigate(AppRoutes.playlistDetail(playlistId))
                        },
                        onSelectRootFolder = { folderPickerLauncher.launch(null) },
                        onRescan = { libraryViewModel.rescanLibrary() },
                        onCancelScan = { libraryViewModel.cancelScan() },
                        onSearchQueryChange = { libraryViewModel.updateSearchQuery(it) },
                        onSortOptionChange = { libraryViewModel.updateSortOption(it) },
                        onResetPlaylist = { libraryViewModel.resetPlaylistProgress(it) },
                        onDismissScanError = { libraryViewModel.clearScanError() },
                        onOpenSettings = { navController.navigate(AppRoutes.SETTINGS) },
                        onOpenNowPlaying = {
                            navController.navigate(AppRoutes.NOW_PLAYING) {
                                launchSingleTop = true
                            }
                        },
                        onTogglePlayPause = { nowPlayingViewModel.togglePlayPause() },
                        onSkipNext = { nowPlayingViewModel.skipNext() }
                    )
                }

                composable(
                    route = AppRoutes.PLAYLIST_DETAIL,
                    arguments = listOf(
                        navArgument("playlistId") { type = NavType.StringType }
                    )
                ) { backStackEntry ->
                    val encodedId = backStackEntry.arguments?.getString("playlistId").orEmpty()
                    val playlistId = Uri.decode(encodedId)
                    val detailViewModel: PlaylistDetailViewModel = viewModel(
                        key = "detail_$playlistId",
                        factory = AppViewModelFactory(container, playlistId = playlistId)
                    )
                    val detailState by detailViewModel.uiState.collectAsStateWithLifecycle()

                    PlaylistDetailScreen(
                        uiState = detailState,
                        playbackState = playbackState,
                        onBack = { navController.popBackStack() },
                        onResumeOrPlay = { detailViewModel.resumeOrPlayPlaylist() },
                        onPlayTrackFromStart = { audioId ->
                            detailViewModel.playTrackFromStart(audioId)
                        },
                        onCycleRepeat = { detailViewModel.cycleRepeatMode() },
                        onSetPlaybackSpeed = { detailViewModel.setPlaybackSpeed(it) },
                        onResetProgress = { detailViewModel.resetPlaylistProgress() },
                        onOpenNowPlaying = {
                            navController.navigate(AppRoutes.NOW_PLAYING) {
                                launchSingleTop = true
                            }
                        },
                        onTogglePlayPause = { nowPlayingViewModel.togglePlayPause() },
                        onSkipNext = { nowPlayingViewModel.skipNext() }
                    )
                }

                composable(AppRoutes.NOW_PLAYING) {
                    NowPlayingScreen(
                        uiState = playbackState,
                        artworkBytes = artworkBytes,
                        onBack = { navController.popBackStack() },
                        onOpenPlaylist = { playlistId ->
                            navController.navigate(AppRoutes.playlistDetail(playlistId)) {
                                launchSingleTop = true
                            }
                        },
                        onTogglePlayPause = { nowPlayingViewModel.togglePlayPause() },
                        onSkipNext = { nowPlayingViewModel.skipNext() },
                        onSkipPrevious = { nowPlayingViewModel.skipPrevious() },
                        onSeekTo = { nowPlayingViewModel.seekTo(it) },
                        onSeekForward10s = { nowPlayingViewModel.seekForward10s() },
                        onSeekBackward10s = { nowPlayingViewModel.seekBackward10s() },
                        onCycleRepeatMode = { nowPlayingViewModel.cycleRepeatMode() },
                        onSetPlaybackSpeed = { nowPlayingViewModel.setPlaybackSpeed(it) },
                        onDismissError = { nowPlayingViewModel.clearError() }
                    )
                }

                composable(AppRoutes.SETTINGS) {
                    val settingsViewModel: SettingsViewModel = viewModel(
                        factory = AppViewModelFactory(container)
                    )
                    val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()

                    SettingsScreen(
                        uiState = settingsState,
                        onBack = { navController.popBackStack() },
                        onChangeRootFolder = { folderPickerLauncher.launch(null) },
                        onRescanLibrary = { settingsViewModel.rescanLibrary() },
                        onSelectThemeMode = { settingsViewModel.setThemeMode(it) },
                        onResetAllProgress = { settingsViewModel.resetAllProgress() }
                    )
                }
            }
        }
    }
}
