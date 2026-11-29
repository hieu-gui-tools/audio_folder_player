package com.audiofolder.player.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.audiofolder.player.database.converter.AppTypeConverters
import com.audiofolder.player.database.dao.AudioFileDao
import com.audiofolder.player.database.dao.PlaybackStateDao
import com.audiofolder.player.database.dao.PlaylistDao
import com.audiofolder.player.database.entity.AudioFileEntity
import com.audiofolder.player.database.entity.PlaylistEntity
import com.audiofolder.player.database.entity.PlaylistPlaybackStateEntity

@Database(
    entities = [
        PlaylistEntity::class,
        AudioFileEntity::class,
        PlaylistPlaybackStateEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(AppTypeConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun playlistDao(): PlaylistDao
    abstract fun audioFileDao(): AudioFileDao
    abstract fun playbackStateDao(): PlaybackStateDao
}
