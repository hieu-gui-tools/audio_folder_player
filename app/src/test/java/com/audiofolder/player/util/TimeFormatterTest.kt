package com.audiofolder.player.util

import org.junit.Assert.assertEquals
import org.junit.Test

class TimeFormatterTest {

    @Test
    fun `formats minutes and seconds under one hour`() {
        assertEquals("00:00", TimeFormatter.formatDuration(0L))
        assertEquals("00:00", TimeFormatter.formatDuration(-5_000L))
        assertEquals("00:45", TimeFormatter.formatDuration(45_000L))
        assertEquals("12:35", TimeFormatter.formatDuration((12 * 60 + 35) * 1000L))
    }

    @Test
    fun `formats hours minutes and seconds for long audio`() {
        assertEquals("1:05:09", TimeFormatter.formatDuration((3600 + 5 * 60 + 9) * 1000L))
        assertEquals("10:00:00", TimeFormatter.formatDuration(10 * 3600 * 1000L))
    }

    @Test
    fun `formats total duration summary cleanly`() {
        assertEquals("", TimeFormatter.formatTotalDuration(0L))
        assertEquals("< 1m", TimeFormatter.formatTotalDuration(30_000L))
        assertEquals("42m", TimeFormatter.formatTotalDuration(42 * 60_000L))
        assertEquals("1h 24m", TimeFormatter.formatTotalDuration((60 + 24) * 60_000L))
    }
}
