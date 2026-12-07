package com.audiofolder.player.data.model

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

object PlaybackSpeed {
    const val DEFAULT = 1.0f
    const val MIN = 0.5f
    const val MAX = 3.0f
    const val STEP = 0.05f

    val PRESETS: List<Float> = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f)

    fun clamp(speed: Float): Float {
        if (!speed.isFinite()) return DEFAULT
        val bounded = speed.coerceIn(MIN, MAX)
        return (bounded * 100f).roundToInt() / 100f
    }

    fun stepUp(speed: Float): Float {
        val current = clamp(speed)
        val stepped = ((current / STEP).roundToInt() + 1) * STEP
        return clamp(stepped)
    }

    fun stepDown(speed: Float): Float {
        val current = clamp(speed)
        val stepped = ((current / STEP).roundToInt() - 1) * STEP
        return clamp(stepped)
    }

    fun isDefault(speed: Float): Boolean {
        return abs(clamp(speed) - DEFAULT) < 0.005f
    }

    fun format(speed: Float): String {
        val normalized = clamp(speed)
        val hundredths = (normalized * 100f).roundToInt()
        return if (hundredths % 10 == 0) {
            String.format(Locale.US, "%.1fx", normalized)
        } else {
            String.format(Locale.US, "%.2fx", normalized)
        }
    }
}
