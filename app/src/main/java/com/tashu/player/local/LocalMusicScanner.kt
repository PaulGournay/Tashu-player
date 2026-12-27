package com.tashu.player.local

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.room.withTransaction
import com.tashu.player.data.db.AlbumEntity
import com.tashu.player.data.db.FolderEntity
import com.tashu.player.data.db.MusicDatabase
import com.tashu.player.drive.scan.ByteSource
import com.tashu.player.drive.scan.DriveMusicScanner
import com.tashu.player.drive.scan.ScanMonitor
import com.tashu.player.drive.scan.TrackFile
import com.tashu.player.drive.scan.TrackStore
import com.tashu.player.drive.scan.readTrackTags
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import javax.inject.Inject
import javax.inject.Singleton

/** Autorisation Android qui donne accès aux fichiers audio du téléphone. */
val AUDIO_PERMISSION: String = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE

fun canReadLocalMusic(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, AUDIO_PERMISSION) == PackageManager.PERMISSION_GRANTED

private class LocalFileReader(file: File) : ByteSource, AutoCloseable {
    private val raf = RandomAccessFile(file, "r")
    override val size: Long = raf.length()

    @Synchronized
    override fun read(position: Long, dst: ByteArray, offset: Int, length: Int): Int {
        if (position >= size) return -1
        raf.seek(position)
        var total = 0
        while (total < length) {
            val n = raf.read(dst, offset + total, length - total)
            if (n < 0) break
            total += n
        }
        return total
    }

    override fun close() = raf.close()
}

/**
 * Musique du téléphone → Room. MediaStore donne la liste des fichiers ; les tags sont lus dans le fichier, comme pour
 * Drive (ReplayGain, BPM, paroles, qualité). Un fichier dont la date et la taille n'ont pas changé est ignoré.
 */
@Singleton
class LocalMusicScanner @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: MusicDatabase,
    private val store: TrackStore,
    private val monitor: ScanMonitor,
) {
    private val trackDao = db.trackDao()
    private val catalog = db.catalogDao()

    private class Found(val path: String, val mimeType: String, val version: String, val addedAt: Long)

    /** Vrai si au moins un morceau a été ajouté ou relu. Sans autorisation : rien n'est lu ni effacé. */
    suspend fun scan(): Boolean = withContext(Dispatchers.IO) {
        if (!canReadLocalMusic(context)) return@withContext false
        monitor.scan {
            val now = System.currentTimeMillis()
            val files = query()
            val known = trackDao.fingerprints().associate { it.id to it.modifiedTime }
            monitor.update { it.copy(filesFound = files.size) }

            val folders = files.flatMap { folderChain(it.path) }.distinct()
            monitor.update { it.copy(foldersVisited = folders.size) }
            db.folderDao().upsert(folders.map { folderEntity(it, now) })

            val changed = files.filter { known[localId(it.path)] != it.version }
            monitor.update { it.copy(filesSkipped = files.size - changed.size) }
            val slots = Semaphore(PARALLEL_FILES)
            coroutineScope {
                for (f in changed) launch {
                    slots.withPermit {
                        try {
                            index(f)
                            monitor.update { it.copy(filesIndexed = it.filesIndexed + 1, current = f.path.substringAfterLast('/')) }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Log.w(TAG, "Échec indexation ${f.path}", e)
                            monitor.update { it.copy(errors = it.errors + 1) }
                        }
                    }
                }
            }

            val present = files.mapTo(HashSet()) { localId(it.path) }
            // Liste vide alors que les fichiers sont là : Android reconstruit sa base, on ne vide pas la bibliothèque.
            val gone = known.keys.filter { it !in present && mounted(localPath(it)) && (files.isNotEmpty() || !File(localPath(it)).exists()) }
            gone.chunked(500).forEach { trackDao.delete(it) }
            val kept = folders.mapTo(HashSet(), ::localId)
            db.folderDao().ids().filter { it !in kept && mounted(localPath(it)) }.chunked(500).forEach { db.folderDao().delete(it) }
            catalog.pruneOrphans()
            trackDao.backfillArtwork()
            changed.isNotEmpty()
        }
    }

    @Suppress("DEPRECATION") // DATA : seul moyen d'avoir le chemin, qui sert d'identifiant stable.
    private fun query(): List<Found> {
        val columns = arrayOf(
            MediaStore.Audio.Media.DATA, MediaStore.Audio.Media.MIME_TYPE, MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_MODIFIED, MediaStore.Audio.Media.SIZE, MediaStore.Audio.Media.DATE_ADDED,
        )
        val cursor = context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, columns, "${MediaStore.Audio.Media.IS_MUSIC} != 0", null, null,
        ) ?: error("MediaStore ne répond pas")
        return cursor.use { c ->
            buildList {
                while (c.moveToNext()) {
                    val path = c.getString(0) ?: continue
                    if (!isWantedAudio(path, if (c.isNull(2)) null else c.getLong(2))) continue
                    add(Found(path, c.getString(1) ?: "audio/*", "${c.getLong(3)}-${c.getLong(4)}", c.getLong(5) * 1000))
                }
            }
        }
    }

    private suspend fun index(f: Found) {
        val file = File(f.path)
        val folder = f.path.substringBeforeLast('/')
        LocalFileReader(file).use { reader ->
            val tags = readTrackTags(reader, file.name, f.mimeType, withArtwork = true) { it.setDataSource(f.path) }
            val art = tags.artwork?.let(store::saveArtwork)
            val albumKey = localAlbumKey(tags.album, tags.albumArtist, folder)
            db.withTransaction {
                val albumId = catalog.albumIdForFolder(albumKey) ?: catalog.insertAlbum(AlbumEntity(folderId = albumKey, artworkPath = art))
                store.save(
                    TrackFile(localId(f.path), file.name, localId(folder), reader.size, md5 = null, modifiedTime = f.version),
                    tags, artist = tags.artist ?: artistFromFolder(f.path) ?: DriveMusicScanner.UNKNOWN_ARTIST, albumId = albumId, artworkPath = art, now = f.addedAt,
                )
            }
        }
    }

    private fun folderEntity(path: String, now: Long): FolderEntity {
        val root = volumeRoot(path)
        val name = when {
            path != root -> path.substringAfterLast('/')
            path.startsWith("/storage/emulated/") -> "Téléphone"
            else -> "Carte SD"
        }
        return FolderEntity(localId(path), name, if (path == root) null else localId(path.substringBeforeLast('/')), path == root, null, now)
    }

    private fun mounted(path: String): Boolean = Environment.getExternalStorageState(File(volumeRoot(path))) == Environment.MEDIA_MOUNTED

    private companion object {
        const val TAG = "LocalMusicScanner"
        const val PARALLEL_FILES = 4
    }
}
