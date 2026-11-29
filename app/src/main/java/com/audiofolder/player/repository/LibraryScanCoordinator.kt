package com.audiofolder.player.repository

import com.audiofolder.player.data.model.AudioTrack
import com.audiofolder.player.data.model.ScanProgress
import com.audiofolder.player.data.preferences.AppPreferencesRepository
import com.audiofolder.player.scanner.AudioMetadataExtractor
import com.audiofolder.player.scanner.AudioScanner
import com.audiofolder.player.scanner.SafDocumentTreeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class LibraryScanCoordinator(
    private val treeSource: SafDocumentTreeSource,
    private val audioScanner: AudioScanner,
    private val metadataExtractor: AudioMetadataExtractor,
    private val playlistRepository: PlaylistRepository,
    private val audioRepository: AudioRepository,
    private val preferencesRepository: AppPreferencesRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val scanMutex = Mutex()

    private val _scanProgress = MutableStateFlow(ScanProgress())
    val scanProgress: StateFlow<ScanProgress> = _scanProgress.asStateFlow()

    private val _lastScanError = MutableStateFlow<String?>(null)
    val lastScanError: StateFlow<String?> = _lastScanError.asStateFlow()

    private var activeScanJob: Job? = null
    private var metadataEnrichmentJob: Job? = null

    fun hasValidRootPermission(rootTreeUri: String?): Boolean {
        return treeSource.hasValidReadPermission(rootTreeUri)
    }

    fun startScan(rootTreeUri: String) {
        activeScanJob?.cancel()
        metadataEnrichmentJob?.cancel()

        activeScanJob = scope.launch {
            scanMutex.withLock {
                _lastScanError.value = null
                _scanProgress.value = ScanProgress(isScanning = true)

                try {
                    val result = withContext(Dispatchers.IO) {
                        audioScanner.scan(rootTreeUri) { progress ->
                            _scanProgress.value = progress
                        }
                    }

                    preferencesRepository.setRootFolder(rootTreeUri, result.rootName)
                    val tracksMissingDuration = playlistRepository.syncScannedLibrary(
                        rootTreeUri = rootTreeUri,
                        scanResult = result
                    )

                    _scanProgress.value = ScanProgress(
                        isScanning = false,
                        scannedFolders = result.scannedFolders,
                        discoveredPlaylists = result.playlists.size,
                        discoveredAudioFiles = result.totalAudioFiles,
                        currentPath = ""
                    )

                    if (tracksMissingDuration.isNotEmpty()) {
                        launchMetadataEnrichment(tracksMissingDuration)
                    }
                } catch (cancelled: CancellationException) {
                    _scanProgress.value = ScanProgress(isScanning = false)
                    throw cancelled
                } catch (e: Exception) {
                    _scanProgress.value = ScanProgress(isScanning = false)
                    _lastScanError.value = e.message ?: "Unable to scan audio folder."
                }
            }
        }
    }

    fun cancelScan() {
        activeScanJob?.cancel()
        metadataEnrichmentJob?.cancel()
        _scanProgress.value = ScanProgress(isScanning = false)
    }

    fun clearScanError() {
        _lastScanError.value = null
    }

    private fun launchMetadataEnrichment(tracks: List<AudioTrack>) {
        metadataEnrichmentJob?.cancel()
        metadataEnrichmentJob = scope.launch(Dispatchers.IO) {
            for (track in tracks) {
                if (!isActive) break
                val duration = metadataExtractor.extractDurationMs(track.contentUri)
                if (duration > 0L) {
                    audioRepository.updateTrackDurationIfMissing(
                        audioId = track.audioId,
                        playlistId = track.playlistId,
                        durationMs = duration
                    )
                }
            }
        }
    }
}
