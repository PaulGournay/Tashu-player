package com.tashu.player.drive.scan

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

data class ScanProgress(
    val running: Boolean = false,
    val foldersVisited: Int = 0,
    val filesFound: Int = 0,
    val filesIndexed: Int = 0,
    val filesSkipped: Int = 0,
    val errors: Int = 0,
    val current: String? = null,
)

/** Progression affichée et verrou communs aux scans Drive et téléphone : un seul écrit dans la base à la fois. */
@Singleton
class ScanMonitor @Inject constructor() {
    private val lock = Mutex()
    private val _progress = MutableStateFlow(ScanProgress())
    val progress: StateFlow<ScanProgress> = _progress

    suspend fun <T> scan(block: suspend () -> T): T = lock.withLock {
        _progress.value = ScanProgress(running = true)
        try {
            block()
        } finally {
            update { it.copy(running = false, current = null) }
        }
    }

    fun update(block: (ScanProgress) -> ScanProgress) {
        synchronized(_progress) { _progress.value = block(_progress.value) }
    }
}
