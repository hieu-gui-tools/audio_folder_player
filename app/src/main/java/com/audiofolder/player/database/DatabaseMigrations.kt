package com.audiofolder.player.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object DatabaseMigrations {

    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE playlist_playback_states ADD COLUMN playbackSpeed REAL NOT NULL DEFAULT 1.0"
            )
        }
    }

    /**
     * Explicit migration registry so schema upgrades preserve all user playback states
     * and never fall back to destructive database wipes.
     */
    val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2)
}
