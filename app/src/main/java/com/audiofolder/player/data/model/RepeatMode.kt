package com.audiofolder.player.data.model

enum class RepeatMode {
    OFF,
    ONE,
    ALL;

    fun next(): RepeatMode = when (this) {
        OFF -> ALL
        ALL -> ONE
        ONE -> OFF
    }
}
