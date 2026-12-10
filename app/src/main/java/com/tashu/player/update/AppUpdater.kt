package com.tashu.player.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.tashu.player.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Dernière release publiée sur GitHub : numéro de version et lien de l'APK attaché. */
data class LatestRelease(val version: String, val apkUrl: String, val apkName: String, val sizeBytes: Long)

/** Étapes affichées par le bouton « Mettre à jour » du menu. */
sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(val version: String) : UpdateState
    data class Available(val release: LatestRelease) : UpdateState
    /** [progress] dans 0..1, ou -1 si la taille est inconnue. */
    data class Downloading(val release: LatestRelease, val progress: Float) : UpdateState
    data class Ready(val release: LatestRelease, val apk: File) : UpdateState
    data class Failed(val message: String) : UpdateState
}

/**
 * Mise à jour sans Play Store : lit la dernière release du dépôt public, télécharge son APK
 * dans le cache puis le confie à l'installeur d'Android. L'APK des releases est signé avec la
 * même clé que l'app installée, donc Android l'accepte comme une mise à jour.
 */
object AppUpdater {
    private const val LATEST_URL = "https://api.github.com/repos/PaulGournay/Tashu-player/releases/latest"

    val currentVersion: String get() = BuildConfig.VERSION_NAME

    // Portée de l'application : la recherche et le téléchargement continuent si le menu se ferme.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()
    private var job: Job? = null

    fun check() {
        if (job?.isActive == true) return
        _state.value = UpdateState.Checking
        job = scope.launch {
            _state.value = try {
                val latest = fetchLatest()
                if (isNewer(latest.version)) UpdateState.Available(latest) else UpdateState.UpToDate(currentVersion)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                UpdateState.Failed(e.message ?: "Pas de connexion")
            }
        }
    }

    fun startDownload(context: Context, release: LatestRelease) {
        if (job?.isActive == true) return
        val app = context.applicationContext
        _state.value = UpdateState.Downloading(release, 0f)
        job = scope.launch {
            _state.value = try {
                // Écriture directe dans le StateFlow : la fin du téléchargement ne peut pas être écrasée par une progression en retard.
                val apk = download(app, release) { p -> _state.value = UpdateState.Downloading(release, p) }
                UpdateState.Ready(release, apk)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                UpdateState.Failed(e.message ?: "Téléchargement interrompu")
            }
        }
    }

    /** Lance l'installeur, ou ouvre d'abord le réglage « Installer des applis inconnues ». */
    fun installOrAskPermission(context: Context, apk: File) {
        try {
            if (canInstall(context)) install(context, apk) else openInstallPermissionSettings(context)
        } catch (e: Exception) {
            _state.value = UpdateState.Failed(e.message ?: "Installeur introuvable")
        }
    }

    suspend fun fetchLatest(): LatestRelease = withContext(Dispatchers.IO) {
        val conn = (URL(LATEST_URL).openConnection() as HttpURLConnection).apply {
            setRequestProperty("Accept", "application/vnd.github+json")
            connectTimeout = 10_000
            readTimeout = 15_000
        }
        try {
            if (conn.responseCode != 200) error("GitHub a répondu ${conn.responseCode}")
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val assets = json.getJSONArray("assets")
            val apk = (0 until assets.length()).map { assets.getJSONObject(it) }
                .firstOrNull { it.getString("name").endsWith(".apk") }
                ?: error("Aucun APK dans la dernière version")
            LatestRelease(
                version = json.getString("tag_name").removePrefix("v"),
                apkUrl = apk.getString("browser_download_url"),
                apkName = apk.getString("name"),
                sizeBytes = apk.optLong("size", -1),
            )
        } finally {
            conn.disconnect()
        }
    }

    /** Vrai si [remote] est strictement plus récente que [local] (comparaison numérique 0.2.10 > 0.2.9). */
    fun isNewer(remote: String, local: String = currentVersion): Boolean {
        val r = remote.split('.', '-').map { it.toIntOrNull() ?: 0 }
        val l = local.split('.', '-').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(r.size, l.size)) {
            val a = r.getOrElse(i) { 0 }
            val b = l.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    /** Télécharge l'APK dans `cache/maj/` en signalant l'avancement (0..1, ou -1 si taille inconnue). */
    suspend fun download(context: Context, release: LatestRelease, onProgress: (Float) -> Unit): File =
        withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "maj").apply { deleteRecursively(); mkdirs() }
            val target = File(dir, release.apkName)
            val conn = (URL(release.apkUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 30_000
            }
            try {
                if (conn.responseCode != 200) error("Téléchargement refusé (${conn.responseCode})")
                val total = conn.contentLengthLong.takeIf { it > 0 } ?: release.sizeBytes
                conn.inputStream.use { input ->
                    target.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var done = 0L
                        var lastReported = -1
                        var unknownReported = false
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val n = input.read(buffer)
                            if (n < 0) break
                            output.write(buffer, 0, n)
                            done += n
                            if (total > 0) {
                                val pct = (done * 100 / total).toInt()
                                if (pct != lastReported) { lastReported = pct; onProgress(done.toFloat() / total) }
                            } else if (!unknownReported) { unknownReported = true; onProgress(-1f) }
                        }
                        if (total > 0 && done != total) error("Fichier incomplet ($done sur $total octets)")
                    }
                }
                target
            } finally {
                conn.disconnect()
            }
        }

    /** Android 8+ exige l'autorisation « Installer des applis inconnues » propre à Tashu. */
    fun canInstall(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings(context: Context) {
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    fun install(context: Context, apk: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}
