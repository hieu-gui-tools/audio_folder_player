package com.audiofolder.player.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NaturalSortComparatorTest {

    @Test
    fun `natural sort places Track2 before Track10`() {
        val input = listOf("Track10.mp3", "Track1.mp3", "Track2.mp3", "Track20.mp3", "Track3.mp3")
        val sorted = input.sortedWith(NaturalSortComparator)
        assertEquals(
            listOf("Track1.mp3", "Track2.mp3", "Track3.mp3", "Track10.mp3", "Track20.mp3"),
            sorted
        )
    }

    @Test
    fun `natural sort handles zero padded lessons and case insensitivity`() {
        val input = listOf("lesson10.m4a", "Lesson2.mp3", "Lesson01.mp3", "lesson3.mp3")
        val sorted = input.sortedWith(NaturalSortComparator)
        assertEquals(
            listOf("Lesson01.mp3", "Lesson2.mp3", "lesson3.mp3", "lesson10.m4a"),
            sorted
        )
    }

    @Test
    fun `natural sort handles very large numbers without overflowing`() {
        val first = "part999999999999999999999.mp3"
        val second = "part1000000000000000000000.mp3"
        assertTrue(NaturalSortComparator.compare(first, second) < 0)
    }
}
