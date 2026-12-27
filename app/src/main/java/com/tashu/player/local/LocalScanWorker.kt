package com.tashu.player.local

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.tashu.player.data.artist.ArtistInfoWorker
import com.tashu.player.data.genre.ArtistGenreWorker
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/** Scan de la musique du téléphone : sans réseau, et sans service de premier plan (il reprend où il en était). */
@HiltWorker
class LocalScanWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val scanner: LocalMusicScanner,
    private val source: MusicSourceStore,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (source.chosen.value != MusicSource.LOCAL) return Result.success()
        if (scanner.scan()) {
            ArtistGenreWorker.runNow(applicationContext)
            ArtistInfoWorker.runNow(applicationContext)
        }
        return Result.success()
    }

    companion object {
        private const val NAME = "local-scan"

        /** Un scan en cours repart avec la liste à jour : les fichiers déjà lus sont ignorés. */
        fun runNow(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork(NAME, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<LocalScanWorker>().build())
        }
    }
}
