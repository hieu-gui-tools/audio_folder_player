package com.audiofolder.player.scanner

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecursiveAudioScannerTest {

    private class FakeDocumentTreeSource(
        private val root: TreeEntry,
        private val childrenByParentId: Map<String, List<TreeEntry>>
    ) : DocumentTreeSource {
        override fun getRootEntry(treeUriString: String): TreeEntry = root
        override fun listChildren(treeUriString: String, parentDocumentId: String): List<TreeEntry> =
            childrenByParentId[parentDocumentId].orEmpty()
    }

    private fun dir(id: String, name: String) = TreeEntry(
        documentId = id,
        uriString = "content://test/tree/doc/$id",
        displayName = name,
        isDirectory = true,
        mimeType = "vnd.android.document/directory",
        sizeBytes = 0L,
        lastModified = 1000L
    )

    private fun file(id: String, name: String) = TreeEntry(
        documentId = id,
        uriString = "content://test/tree/doc/$id",
        displayName = name,
        isDirectory = false,
        mimeType = "audio/mpeg",
        sizeBytes = 1024L,
        lastModified = 1000L
    )

    @Test
    fun `discovers 6 playlists matching folder hierarchy without merging child tracks into parent`() = runTest {
        val root = dir("root", "AudioLibrary")
        val english = dir("eng", "English")
        val b1 = dir("eng_b1", "B1")
        val b2 = dir("eng_b2", "B2")
        val medical = dir("med", "Medical")
        val cardio = dir("med_cardio", "Cardiology")
        val neuro = dir("med_neuro", "Neurology")
        val audiobooks = dir("ab", "Audiobooks")
        val novel = dir("ab_novel", "Novel01")
        val emptyFolder = dir("empty", "EmptyFolder")

        val source = FakeDocumentTreeSource(
            root = root,
            childrenByParentId = mapOf(
                "root" to listOf(english, medical, audiobooks, emptyFolder, file("intro", "Introduction.mp3"), file("readme", "notes.txt")),
                "eng" to listOf(b1, b2),
                "eng_b1" to listOf(file("l3", "Lesson03.m4a"), file("l1", "Lesson01.mp3"), file("l2", "Lesson02.mp3")),
                "eng_b2" to listOf(file("t1", "Topic01.MP3"), file("t2", "Topic02.M4A")),
                "med" to listOf(cardio, neuro),
                "med_cardio" to listOf(file("c1", "Lecture01.mp3"), file("c2", "Lecture02.mp3")),
                "med_neuro" to listOf(file("n1", "Stroke.mp3")),
                "ab" to listOf(novel),
                "ab_novel" to listOf(file("ch1", "Chapter01.mp3"), file("ch2", "Chapter02.mp3"), file("ch3", "Chapter03.mp3")),
                "empty" to listOf(file("mac_junk", "._Ghost.mp3"))
            )
        )

        val scanner = AudioScanner(source, clock = { 5000L })
        val result = scanner.scan("content://test/tree/root")

        val paths = result.playlists.map { it.playlist.relativePath }.toSet()
        assertEquals(
            setOf(
                "AudioLibrary",
                "English/B1",
                "English/B2",
                "Medical/Cardiology",
                "Medical/Neurology",
                "Audiobooks/Novel01"
            ),
            paths
        )

        // Test 2: Parent AudioLibrary contains ONLY Introduction.mp3, not nested files
        val rootPlaylist = result.playlists.first { it.playlist.relativePath == "AudioLibrary" }
        assertEquals(listOf("Introduction.mp3"), rootPlaylist.tracks.map { it.fileName })

        // Test 8: Natural sorting inside English/B1
        val b1Playlist = result.playlists.first { it.playlist.relativePath == "English/B1" }
        assertEquals(
            listOf("Lesson01.mp3", "Lesson02.mp3", "Lesson03.m4a"),
            b1Playlist.tracks.map { it.fileName }
        )
    }

    @Test
    fun `discovers audio folder nested 5 levels deep`() = runTest {
        val root = dir("r", "Root")
        val l1 = dir("d1", "Level1")
        val l2 = dir("d2", "Level2")
        val l3 = dir("d3", "Level3")
        val l4 = dir("d4", "Level4")
        val l5 = dir("d5", "Level5")

        val source = FakeDocumentTreeSource(
            root = root,
            childrenByParentId = mapOf(
                "r" to listOf(l1),
                "d1" to listOf(l2),
                "d2" to listOf(l3),
                "d3" to listOf(l4),
                "d4" to listOf(l5),
                "d5" to listOf(file("deep1", "DeepAudio.mp3"))
            )
        )

        val result = AudioScanner(source).scan("content://test/tree/r")
        assertEquals(1, result.playlists.size)
        val deepPlaylist = result.playlists.first()
        assertEquals("Level1/Level2/Level3/Level4/Level5", deepPlaylist.playlist.relativePath)
        assertEquals("DeepAudio.mp3", deepPlaylist.tracks.first().fileName)
    }

    @Test
    fun `duplicate folder names in different branches create independent playlists`() = runTest {
        val root = dir("r", "Root")
        val year2024 = dir("y24", "2024")
        val year2025 = dir("y25", "2025")
        val lecturesA = dir("lec_2024", "Lectures")
        val lecturesB = dir("lec_2025", "Lectures")

        val source = FakeDocumentTreeSource(
            root = root,
            childrenByParentId = mapOf(
                "r" to listOf(year2024, year2025),
                "y24" to listOf(lecturesA),
                "y25" to listOf(lecturesB),
                "lec_2024" to listOf(file("a1", "Part1.mp3")),
                "lec_2025" to listOf(file("b1", "Part1.mp3"))
            )
        )

        val result = AudioScanner(source).scan("content://test/tree/r")
        assertEquals(2, result.playlists.size)
        val p1 = result.playlists[0].playlist
        val p2 = result.playlists[1].playlist

        assertEquals("Lectures", p1.name)
        assertEquals("Lectures", p2.name)
        assertNotEquals(p1.playlistId, p2.playlistId)
        assertTrue(setOf(p1.relativePath, p2.relativePath) == setOf("2024/Lectures", "2025/Lectures"))
    }
}
