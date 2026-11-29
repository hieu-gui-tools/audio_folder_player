package com.audiofolder.player.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.audiofolder.player.data.model.PlaylistSortOption
import com.audiofolder.player.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.audioFolderDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "audio_folder_prefs"
)

data class AppPreferences(
    val rootTreeUri: String? = null,
    val rootFolderName: String? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val sortOption: PlaylistSortOption = PlaylistSortOption.PATH_ASC,
    val lastActivePlaylistId: String? = null
)

class AppPreferencesRepository(context: Context) {

    private val dataStore = context.applicationContext.audioFolderDataStore

    private object Keys {
        val ROOT_TREE_URI = stringPreferencesKey("root_tree_uri")
        val ROOT_FOLDER_NAME = stringPreferencesKey("root_folder_name")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SORT_OPTION = stringPreferencesKey("sort_option")
        val LAST_ACTIVE_PLAYLIST_ID = stringPreferencesKey("last_active_playlist_id")
    }

    val preferencesFlow: Flow<AppPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            AppPreferences(
                rootTreeUri = prefs[Keys.ROOT_TREE_URI],
                rootFolderName = prefs[Keys.ROOT_FOLDER_NAME],
                themeMode = prefs[Keys.THEME_MODE]?.let { raw ->
                    runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.SYSTEM)
                } ?: ThemeMode.SYSTEM,
                sortOption = prefs[Keys.SORT_OPTION]?.let { raw ->
                    runCatching { PlaylistSortOption.valueOf(raw) }
                        .getOrDefault(PlaylistSortOption.PATH_ASC)
                } ?: PlaylistSortOption.PATH_ASC,
                lastActivePlaylistId = prefs[Keys.LAST_ACTIVE_PLAYLIST_ID]
            )
        }

    suspend fun getSnapshot(): AppPreferences = preferencesFlow.first()

    suspend fun setRootFolder(treeUri: String, folderName: String) {
        dataStore.edit { prefs ->
            prefs[Keys.ROOT_TREE_URI] = treeUri
            prefs[Keys.ROOT_FOLDER_NAME] = folderName
        }
    }

    suspend fun clearRootFolder() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.ROOT_TREE_URI)
            prefs.remove(Keys.ROOT_FOLDER_NAME)
            prefs.remove(Keys.LAST_ACTIVE_PLAYLIST_ID)
        }
    }

    suspend fun setThemeMode(themeMode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = themeMode.name
        }
    }

    suspend fun setSortOption(sortOption: PlaylistSortOption) {
        dataStore.edit { prefs ->
            prefs[Keys.SORT_OPTION] = sortOption.name
        }
    }

    suspend fun setLastActivePlaylistId(playlistId: String?) {
        dataStore.edit { prefs ->
            if (playlistId.isNullOrBlank()) {
                prefs.remove(Keys.LAST_ACTIVE_PLAYLIST_ID)
            } else {
                prefs[Keys.LAST_ACTIVE_PLAYLIST_ID] = playlistId
            }
        }
    }
}
