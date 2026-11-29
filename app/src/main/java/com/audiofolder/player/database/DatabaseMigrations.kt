package com.audiofolder.player.database

import androidx.room.migration.Migration

object DatabaseMigrations {
    /**
     * Explicit migration registry so schema upgrades preserve all user playback states
     * and never fall back to destructive database wipes.
     */
    val ALL_MIGRATIONS: Array<Migration> = emptyArray()
}
