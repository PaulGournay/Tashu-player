package com.tashu.player.drive.scan

import com.tashu.player.stems.StemLibrary
import android.app.ActivityManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat
import androidx.work.ForegroundInfo
import kotlinx.coroutines.CancellationException
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.tashu.player.data.artist.ArtistInfoWorker
import com.tashu.player.data.genre.ArtistGenreWorker
import com.tashu.player.domain.repository.SettingsRepository
import com.tashu.player.local.MusicSource
import com.tashu.player.local.MusicSourceStore
import com.tashu.player.drive.auth.AuthRequiredException
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

@HiltWorker
class ScanWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val scanner: DriveMusicScanner,
    private val settings: SettingsRepository,
    private val source: MusicSourceStore,
    private val stems: StemLibrary,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (source.opened != MusicSource.DRIVE) return Result.success()
        val roots = settings.rootFolderIds.first()
        if (roots.isEmpty()) return Result.success()
        // Données mobiles en arrière-plan coupées : sans service de premier plan (démarrable seulement app visible), l'indexation s'arrête dès que l'app quitte l'écran.
        if (appVisible()) setForeground(foregroundInfo())
        return try {
            scanner.scan(roots, force = inputData.getBoolean(KEY_FORCE, false))
            stems.refresh()
            ArtistGenreWorker.runNow(applicationContext)
            ArtistInfoWorker.runNow(applicationContext)
            Result.success()
        } catch (e: AuthRequiredException) {
            Result.failure() // L'UI proposera de se reconnecter.
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    private fun appVisible(): Boolean =
        ActivityManager.RunningAppProcessInfo().also(ActivityManager::getMyMemoryState).importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND

    private fun foregroundInfo(): ForegroundInfo {
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Indexation", NotificationManager.IMPORTANCE_LOW))
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("Recherche de musique sur Google Drive")
            .setProgress(0, 0, true)
            .setOngoing(true)
            .build()
        return ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }

    companion object {
        private const val CHANNEL = "scan"
        private const val NOTIFICATION_ID = 2
        private const val KEY_FORCE = "force"
        private const val ONE_SHOT = "drive-scan"
        private const val PERIODIC = "drive-scan-periodic"
        private val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun runNow(context: Context, force: Boolean = false) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                ONE_SHOT, ExistingWorkPolicy.KEEP,
                OneTimeWorkRequestBuilder<ScanWorker>().setConstraints(constraints)
                    .setInputData(workDataOf(KEY_FORCE to force)).build(),
            )
        }

        fun schedulePeriodic(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC, ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<ScanWorker>(12, TimeUnit.HOURS)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).setRequiresBatteryNotLow(true).build())
                    .build(),
            )
        }
    }
}
