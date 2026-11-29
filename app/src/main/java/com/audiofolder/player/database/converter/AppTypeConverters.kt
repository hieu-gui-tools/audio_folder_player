package com.audiofolder.player.database.converter

import androidx.room.TypeConverter
import com.audiofolder.player.data.model.RepeatMode

class AppTypeConverters {

    @TypeConverter
    fun fromRepeatMode(mode: RepeatMode?): String {
        return (mode ?: RepeatMode.OFF).name
    }

    @TypeConverter
    fun toRepeatMode(value: String?): RepeatMode {
        if (value.isNullOrBlank()) return RepeatMode.OFF
        return runCatching { RepeatMode.valueOf(value) }.getOrDefault(RepeatMode.OFF)
    }
}
