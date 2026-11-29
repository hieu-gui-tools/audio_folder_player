package com.audiofolder.player

import android.content.Context
import androidx.room.Room
import com.audiofolder.player.data.preferences.AppPreferencesRepository
import com.audiofolder.player.database.AppDatabase
import com.audiofolder.player.database.DatabaseMigrations
import com.audiofolder.player.media.PlaybackController
import com.audiofolder.player.repository.AudioRepository
import com.audiofolder.player.repository.LibraryScanCoordinator
import com.audiofolder.player.repository.PlaybackRepository
import com.audiofolder.player.repository.PlaylistRepository
import com.audiofolder.player.repository.RoomPlaybackStateStore
import com.audiofolder.player.scanner.AudioMetadataExtractor
import com.audiofolder.player.scanner.AudioScanner
import com.audiofolder.player.scanner.SafDocumentTreeSource

class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val database: AppDatabase = Room.databaseBuilder(
        appContext,
        AppDatabase::class.java,
        "audio_folder_player.db"
    )
        .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
        .build()

    val preferencesRepository = AppPreferencesRepository(appContext)
    val treeSource = SafDocumentTreeSource(appContext)
    val audioScanner = AudioScanner(treeSource)
    val metadataExtractor = AudioMetadataExtractor(appContext)

    val playbackRepository = PlaybackRepository(
        stateStore = RoomPlaybackStateStore(database.playbackStateDao())
    )

    val audioRepository = AudioRepository(
        audioFileDao = database.audioFileDao(),
        playlistDao = database.playlistDao()
    )

    val playlistRepository = PlaylistRepository(
        database = database,
        playlistDao = database.playlistDao(),
        audioFileDao = database.audioFileDao(),
        playbackRepository = playbackRepository
    )

    val scanCoordinator = LibraryScanCoordinator(
        treeSource = treeSource,
        audioScanner = audioScanner,
        metadataExtractor = metadataExtractor,
        playlistRepository = playlistRepository,
        audioRepository = audioRepository,
        preferencesRepository = preferencesRepository
    )

    val playbackController = PlaybackController(
        context = appContext,
        playlistRepository = playlistRepository,
        audioRepository = audioRepository,
        playbackRepository = playbackRepository,
        preferencesRepository = preferencesRepository,
        metadataExtractor = metadataExtractor
    )
}
