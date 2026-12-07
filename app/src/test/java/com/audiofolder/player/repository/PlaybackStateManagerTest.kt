package com.audiofolder.player.repository

import com.audiofolder.player.data.model.AudioTrack
import com.audiofolder.player.data.model.PlaylistPlaybackState
import com.audiofolder.player.data.model.RepeatMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackStateManagerTest {

    private class InMemoryPlaybackStateStore : PlaybackStateStore {
        private val backing = LinkedHashMap<String, PlaylistPlaybackState>()
        private val flow = MutableStateFlow<List<PlaylistPlaybackState>>(emptyList())

        override fun observeAllStates(): Flow<List<PlaylistPlaybackState>> = flow

        override fun observeState(playlistId: String): Flow<PlaylistPlaybackState?> =
            flow.map { list -> list.firstOrNull { it.playlistId == playlistId } }

        override suspend fun getState(playlistId: String): PlaylistPlaybackState? =
            backing[playlistId]

        override suspend fun upsertState(state: PlaylistPlaybackState) {
            backing[state.playlistId] = state
            flow.value = backing.values.toList()
        }

        override suspend fun deleteState(playlistId: String) {
            backing.remove(playlistId)
            flow.value = backing.values.toList()
        }

        override suspend fun deleteAllStates() {
            backing.clear()
            flow.value = emptyList()
        }
    }

    private fun track(playlistId: String, id: String, name: String, order: Int) = AudioTrack(
        audioId = id,
        playlistId = playlistId,
        documentId = "doc_$id",
        contentUri = "content://test/$playlistId/$id",
        fileName = name,
        displayTitle = name.substringBeforeLast('.'),
        sortOrder = order,
        durationMs = 3_600_000L
    )

    @Test
    fun `playlists store and restore independent positions and repeat modes when switching`() = runTest {
        val repo = PlaybackRepository(InMemoryPlaybackStateStore(), clock = { 10_000L })

        val playlistA = "pl_english_b1"
        val tracksA = listOf(
            track(playlistA, "a1", "Lesson01.mp3", 0),
            track(playlistA, "a2", "Lesson02.mp3", 1),
            track(playlistA, "a3", "Lesson03.mp3", 2)
        )

        val playlistB = "pl_medical_cardio"
        val tracksB = listOf(
            track(playlistB, "b1", "Lecture01.mp3", 0),
            track(playlistB, "b2", "Lecture02.mp3", 1)
        )

        // Save English/B1: Lesson03 at 12:35, Repeat ALL
        val posA = (12 * 60 + 35) * 1000L
        repo.saveState(
            playlistId = playlistA,
            currentAudioId = "a3",
            currentAudioUri = tracksA[2].contentUri,
            currentAudioName = "Lesson03",
            positionMs = posA,
            repeatMode = RepeatMode.ALL
        )

        // Switch to Medical/Cardiology: Lecture02 at 35:10, Repeat ONE
        val posB = (35 * 60 + 10) * 1000L
        repo.saveState(
            playlistId = playlistB,
            currentAudioId = "b2",
            currentAudioUri = tracksB[1].contentUri,
            currentAudioName = "Lecture02",
            positionMs = posB,
            repeatMode = RepeatMode.ONE
        )

        // Return to English/B1 -> restores Lesson03 at 12:35 with Repeat ALL
        val restoredA = repo.resolvePlaybackRestore(playlistA, tracksA)
        assertEquals(2, restoredA.trackIndex)
        assertEquals("a3", restoredA.track?.audioId)
        assertEquals(posA, restoredA.positionMs)
        assertEquals(RepeatMode.ALL, restoredA.repeatMode)

        // Return to Medical/Cardiology -> restores Lecture02 at 35:10 with Repeat ONE
        val restoredB = repo.resolvePlaybackRestore(playlistB, tracksB)
        assertEquals(1, restoredB.trackIndex)
        assertEquals("b2", restoredB.track?.audioId)
        assertEquals(posB, restoredB.positionMs)
        assertEquals(RepeatMode.ONE, restoredB.repeatMode)
    }

    @Test
    fun `resetting playlist A does not affect playlist B`() = runTest {
        val repo = PlaybackRepository(InMemoryPlaybackStateStore(), clock = { 20_000L })

        val tracksA = listOf(
            track("plA", "a1", "Track1.mp3", 0),
            track("plA", "a2", "Track2.mp3", 1)
        )
        val tracksB = listOf(
            track("plB", "b1", "Chapter1.mp3", 0),
            track("plB", "b2", "Chapter2.mp3", 1)
        )

        repo.saveState("plA", "a2", tracksA[1].contentUri, "Track2", 420_000L, RepeatMode.ALL)
        repo.saveState("plB", "b2", tracksB[1].contentUri, "Chapter2", 950_000L, RepeatMode.ONE)

        repo.resetPlaylistProgress("plA", tracksA)

        val restoredA = repo.resolvePlaybackRestore("plA", tracksA)
        assertEquals(0, restoredA.trackIndex)
        assertEquals("a1", restoredA.track?.audioId)
        assertEquals(0L, restoredA.positionMs)
        assertEquals(RepeatMode.OFF, restoredA.repeatMode)

        val restoredB = repo.resolvePlaybackRestore("plB", tracksB)
        assertEquals(1, restoredB.trackIndex)
        assertEquals("b2", restoredB.track?.audioId)
        assertEquals(950_000L, restoredB.positionMs)
        assertEquals(RepeatMode.ONE, restoredB.repeatMode)
    }

    @Test
    fun `rescan preserves saved track progress even when sort order changes`() = runTest {
        val repo = PlaybackRepository(InMemoryPlaybackStateStore(), clock = { 30_000L })
        val playlistId = "pl_course"

        val initialTracks = listOf(
            track(playlistId, "id_1", "Lesson1.mp3", 0),
            track(playlistId, "id_2", "Lesson2.mp3", 1)
        )
        repo.saveState(playlistId, "id_2", initialTracks[1].contentUri, "Lesson2", 180_000L, RepeatMode.ALL)

        // New file Lesson0.mp3 added at index 0 -> Lesson2 shifts from index 1 to index 2
        val rescannedTracks = listOf(
            track(playlistId, "id_0", "Lesson0.mp3", 0),
            track(playlistId, "id_1", "Lesson1.mp3", 1),
            track(playlistId, "id_2", "Lesson2.mp3", 2)
        )

        repo.reconcileStateAfterRescan(playlistId, rescannedTracks)
        val restored = repo.resolvePlaybackRestore(playlistId, rescannedTracks)

        assertEquals(2, restored.trackIndex)
        assertEquals("id_2", restored.track?.audioId)
        assertEquals(180_000L, restored.positionMs)
        assertEquals(RepeatMode.ALL, restored.repeatMode)
    }

    @Test
    fun `deleted remembered track falls back safely to first surviving track and keeps repeat mode`() = runTest {
        val repo = PlaybackRepository(InMemoryPlaybackStateStore(), clock = { 40_000L })
        val playlistId = "pl_deleted"

        repo.saveState(
            playlistId = playlistId,
            currentAudioId = "deleted_track_id",
            currentAudioUri = "content://test/pl_deleted/deleted_track_id",
            currentAudioName = "RemovedLesson",
            positionMs = 500_000L,
            repeatMode = RepeatMode.ONE
        )

        val survivingTracks = listOf(
            track(playlistId, "surviving_1", "Lesson02.mp3", 0),
            track(playlistId, "surviving_2", "Lesson03.mp3", 1)
        )

        repo.reconcileStateAfterRescan(playlistId, survivingTracks)
        val restored = repo.resolvePlaybackRestore(playlistId, survivingTracks)

        assertEquals(0, restored.trackIndex)
        assertEquals("surviving_1", restored.track?.audioId)
        assertEquals(0L, restored.positionMs)
        assertEquals(RepeatMode.ONE, restored.repeatMode)
    }

    @Test
    fun `missing file fallback flag triggers when resolving without prior reconcile`() = runTest {
        val repo = PlaybackRepository(InMemoryPlaybackStateStore(), clock = { 50_000L })
        repo.saveState("pl", "gone", "content://gone", "Gone", 123_000L, RepeatMode.ALL)

        val surviving = listOf(track("pl", "t1", "Remaining.mp3", 0))
        val resolved = repo.resolvePlaybackRestore("pl", surviving)

        assertTrue(resolved.wasRestoredFromMissingFileFallback)
        assertEquals("t1", resolved.track?.audioId)
        assertEquals(0L, resolved.positionMs)
        assertEquals(RepeatMode.ALL, resolved.repeatMode)
    }

    @Test
    fun `reset all clears every saved playlist state`() = runTest {
        val repo = PlaybackRepository(InMemoryPlaybackStateStore(), clock = { 60_000L })
        repo.saveState("p1", "a1", "u1", "A1", 1000L, RepeatMode.ONE)
        repo.saveState("p2", "b1", "u2", "B1", 2000L, RepeatMode.ALL)

        repo.resetAllProgress()

        assertNull(repo.getState("p1"))
        assertNull(repo.getState("p2"))
    }

    @Test
    fun `playlists remember independent playback speeds across switches rescans and resets`() = runTest {
        val repo = PlaybackRepository(InMemoryPlaybackStateStore(), clock = { 70_000L })
        val tracksA = listOf(
            track("plA", "a1", "Lesson1.mp3", 0),
            track("plA", "a2", "Lesson2.mp3", 1)
        )
        val tracksB = listOf(
            track("plB", "b1", "Lecture1.mp3", 0)
        )

        repo.saveState("plA", "a2", tracksA[1].contentUri, "Lesson2", 120_000L, RepeatMode.ALL, playbackSpeed = 1.5f)
        repo.saveState("plB", "b1", tracksB[0].contentUri, "Lecture1", 45_000L, RepeatMode.ONE, playbackSpeed = 0.85f)

        // Update speed without overwriting position or repeat mode
        repo.updatePlaybackSpeed("plA", 1.75f, tracksA.first())
        val restoredA = repo.resolvePlaybackRestore("plA", tracksA)
        assertEquals(1.75f, restoredA.playbackSpeed, 0.001f)
        assertEquals(120_000L, restoredA.positionMs)
        assertEquals(RepeatMode.ALL, restoredA.repeatMode)

        // Playlist B keeps its own speed
        val restoredB = repo.resolvePlaybackRestore("plB", tracksB)
        assertEquals(0.85f, restoredB.playbackSpeed, 0.001f)

        // Rescan preserves speed even if remembered track was removed
        val newTracksA = listOf(track("plA", "a3", "Lesson3.mp3", 0))
        repo.reconcileStateAfterRescan("plA", newTracksA)
        val afterRescanA = repo.resolvePlaybackRestore("plA", newTracksA)
        assertEquals(1.75f, afterRescanA.playbackSpeed, 0.001f)
        assertEquals(0L, afterRescanA.positionMs)

        // Resetting playlist A resets speed to 1.0x without affecting playlist B
        repo.resetPlaylistProgress("plA", newTracksA)
        val afterResetA = repo.resolvePlaybackRestore("plA", newTracksA)
        assertEquals(1.0f, afterResetA.playbackSpeed, 0.001f)
        assertEquals(0.85f, repo.resolvePlaybackRestore("plB", tracksB).playbackSpeed, 0.001f)
    }
}
