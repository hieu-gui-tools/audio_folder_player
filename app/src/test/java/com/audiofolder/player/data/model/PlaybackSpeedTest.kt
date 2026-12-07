package com.audiofolder.player.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackSpeedTest {

    @Test
    fun `clamp bounds out-of-range and non-finite speeds safely`() {
        assertEquals(1.0f, PlaybackSpeed.clamp(Float.NaN), 0.001f)
        assertEquals(1.0f, PlaybackSpeed.clamp(Float.POSITIVE_INFINITY), 0.001f)
        assertEquals(0.5f, PlaybackSpeed.clamp(0.1f), 0.001f)
        assertEquals(3.0f, PlaybackSpeed.clamp(4.5f), 0.001f)
        assertEquals(1.25f, PlaybackSpeed.clamp(1.254f), 0.001f)
    }

    @Test
    fun `stepUp and stepDown adjust by 0_05x within range`() {
        assertEquals(1.05f, PlaybackSpeed.stepUp(1.0f), 0.001f)
        assertEquals(0.95f, PlaybackSpeed.stepDown(1.0f), 0.001f)
        assertEquals(3.0f, PlaybackSpeed.stepUp(3.0f), 0.001f)
        assertEquals(0.5f, PlaybackSpeed.stepDown(0.5f), 0.001f)
    }

    @Test
    fun `isDefault and format match expected presentation`() {
        assertTrue(PlaybackSpeed.isDefault(1.0f))
        assertFalse(PlaybackSpeed.isDefault(1.25f))

        assertEquals("1.0x", PlaybackSpeed.format(1.0f))
        assertEquals("1.5x", PlaybackSpeed.format(1.5f))
        assertEquals("1.25x", PlaybackSpeed.format(1.25f))
        assertEquals("0.75x", PlaybackSpeed.format(0.75f))
        assertEquals("2.0x", PlaybackSpeed.format(2.0f))
    }
}
