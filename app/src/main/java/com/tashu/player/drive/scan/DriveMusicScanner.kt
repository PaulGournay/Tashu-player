package com.tashu.player.drive.scan

import com.tashu.player.stems.StemLibrary
import android.util.Log
import androidx.room.withTransaction
import com.tashu.player.data.db.AlbumEntity
import com.tashu.player.data.db.FolderEntity
import com.tashu.player.data.db.MusicDatabase
import com.tashu.player.domain.model.AudioCodec
import com.tashu.player.drive.api.DriveApi
import com.tashu.player.drive.api.DriveFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext

/**
 * Indexeur Google Drive → Room.
 *
 * 1. Parcours récursif (BFS) des dossiers racine choisis par l'utilisateur.
 * 2. Scan **incrémental** : un fichier dont md5Checksum/modifiedTime n'a pas changé est ignoré.
 * 3. Extraction des métadonnées **sans télécharger le fichier** : [DriveRangeReader] alimente
 *    `MediaMetadataRetriever` (tags standards + durée/bitrate) et [TagParser] (ReplayGain,
 *    paroles, STREAMINFO FLAC) par HTTP Range Requests de 64 Kio.
 * 4. Pochettes : `cover|folder|front.(jpg|png)` du dossier en priorité, sinon image embarquée.
 * 5. Fichiers `.lrc` frères (même nom de base) → paroles synchronisées.
 * 6. Suppression des pistes disparues de Drive + nettoyage des albums/artistes orphelins.
 */
@Singleton
class DriveMusicScanner @Inject constructor(
    private val api: DriveApi,
    private val db: MusicDatabase,
    private val store: TrackStore,
    private val monitor: ScanMonitor,
) {
    private val artworkDir = store.artworkDir
    private val trackDao = db.trackDao()
    private val catalog = db.catalogDao()

    suspend fun scan(rootIds: Set<String>, force: Boolean = false) = withContext(Dispatchers.IO) { monitor.scan { scanLocked(rootIds, force) } }

    private suspend fun scanLocked(rootIds: Set<String>, force: Boolean) {
        val scanStart = System.currentTimeMillis()
        val known = if (force) emptyMap() else trackDao.fingerprints().associateBy { it.id }
        val seen = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        val parallelism = Semaphore(PARALLEL_FILES)

        val queue = ArrayDeque<Pair<DriveFile, Boolean>>() // (dossier, estRacine)
        rootIds.forEach { id -> queue += api.file(id) to true }
        val visited = HashSet<String>()

        while (queue.isNotEmpty()) {
            coroutineContext.ensureActive()
            val (folder, isRoot) = queue.removeFirst()
            if (!visited.add(folder.id)) {
                // Racine choisie qui est aussi le sous-dossier d'une autre racine : on la rattache à son parent.
                if (!isRoot) db.folderDao().attachToParent(folder.id, folder.parents.first())
                continue
            }
            update { it.copy(foldersVisited = it.foldersVisited + 1, current = folder.name) }

            val children = api.listChildren(folder.id)
            val subFolders = children.filter { it.mimeType == DriveApi.FOLDER_MIME && it.name != StemLibrary.FOLDER }
            val audio = children.filter { it.isAudio() }
            val lrcByBase = children.filter { it.name.endsWith(".lrc", true) }.associateBy { it.name.substringBeforeLast('.').lowercase() }
            val cover = children
                .filter { it.name.lowercase().substringBeforeLast('.') in COVER_NAMES && it.mimeType.startsWith("image/") }
                // cover.gif / cover.webp (souvent animées) passent devant cover.jpg.
                .minByOrNull { if (it.name.substringAfterLast('.', "").lowercase() in ANIMATED_EXT) 0 else 1 }

            db.folderDao().upsert(listOf(FolderEntity(folder.id, folder.name, if (isRoot) null else folder.parents.firstOrNull(), isRoot, cover?.id, scanStart)))
            subFolders.forEach { queue += it to false }
            update { it.copy(filesFound = it.filesFound + audio.size) }

            val folderArtwork = cover?.let { downloadCover(it) }
            if (audio.isEmpty()) continue
            val albumId = db.withTransaction {
                val id = catalog.albumIdForFolder(folder.id) ?: catalog.insertAlbum(AlbumEntity(folderId = folder.id, artworkPath = folderArtwork))
                folderArtwork?.let { catalog.setAlbumArtwork(id, it) }
                id
            }
            val artwork = folderArtwork ?: catalog.albumArtwork(albumId)?.takeIf { isCompleteImage(File(it)) }
                ?: runCatching { embeddedArtwork(audio.first(), folder.id, albumId) }
                    .onFailure { Log.w(TAG, "Pochette intégrée illisible dans ${audio.first().name}", it) }
                    .getOrNull()

            coroutineScope {
                for (file in audio) {
                    seen += file.id
                    val lrc = lrcByBase[file.name.substringBeforeLast('.').lowercase()]
                    val found = TrackFile(file.id, file.name, folder.id, file.size ?: 0, file.md5Checksum, file.modifiedTime, lrc?.id)
                    if (known[file.id]?.matches(found) == true) {
                        update { it.copy(filesSkipped = it.filesSkipped + 1) }
                        continue
                    }
                    launch {
                        parallelism.withPermit {
                            runCatching {
                                indexFile(file, folder.id, albumId, lrc, artwork, scanStart)
                            }.onSuccess {
                                update { it.copy(filesIndexed = it.filesIndexed + 1) }
                            }.onFailure { e ->
                                Log.w(TAG, "Échec indexation ${file.name}", e)
                                update { it.copy(errors = it.errors + 1) }
                            }
                        }
                    }
                }
            }
        }

        // Fichiers supprimés ou déplacés hors des racines.
        val removed = known.keys - seen
        if (force) {
            trackDao.fingerprints().map { it.id }.filterNot { it in seen }.chunked(500).forEach { trackDao.delete(it) }
        } else if (removed.isNotEmpty()) {
            removed.chunked(500).forEach { trackDao.delete(it) }
        }
        db.folderDao().deleteStale(scanStart)
        catalog.pruneOrphans()
        trackDao.backfillArtwork()
    }

    private suspend fun indexFile(file: DriveFile, folderId: String, albumId: Long, lrc: DriveFile?, artwork: String?, now: Long) {
        val size = file.size ?: return
        val reader = DriveRangeReader(api, file.id, size)
        val tags = readTrackTags(reader, file.name, file.mimeType, withArtwork = artwork == null) { it.setDataSource(reader.asMediaDataSource()) }
        db.withTransaction {
            val artPath = artwork ?: tags.artwork?.let { store.saveArtwork(folderId, it) } ?: catalog.albumArtwork(albumId)
            store.save(
                TrackFile(file.id, file.name, folderId, size, file.md5Checksum, file.modifiedTime, lrc?.id),
                tags, artist = tags.artist ?: UNKNOWN_ARTIST, albumId = albumId, artworkPath = artPath, now = now,
            )
        }
    }

    private suspend fun downloadCover(file: DriveFile): String? = runCatching {
        val target = File(artworkDir, "folder_${file.id}.${file.name.substringAfterLast('.', "jpg")}")
        if (!target.exists() || target.length() != file.size) api.download(file.id, target)
        target.absolutePath
    }.getOrNull()

    /** Hors du budget des tags (au-delà, `MediaMetadataRetriever` ne rend aucune image) ; la taille dans le nom évite l'ancienne image en cache. */
    private suspend fun embeddedArtwork(file: DriveFile, folderId: String, albumId: Long): String? {
        val size = file.size ?: return null
        val pic = EmbeddedPictures.locate(DriveRangeReader(api, file.id, size)::readFully, size) ?: return null
        val current = catalog.albumArtwork(albumId)?.let(::File)
        if (current != null && current.length() == pic.length.toLong()) return current.absolutePath
        val target = File(artworkDir, "emb_${sha1(folderId)}_${pic.length}.jpg")
        if (target.length() != pic.length.toLong()) {
            val bytes = pic.decode(api.readRange(file.id, pic.start, pic.end))
            check(bytes.size == pic.length) { "Pochette de ${file.name} : ${bytes.size} octets au lieu de ${pic.length}" }
            target.writeBytes(bytes)
        }
        db.withTransaction {
            catalog.setAlbumArtwork(albumId, target.absolutePath)
            trackDao.setAlbumArtwork(albumId, target.absolutePath)
        }
        if (current != null && current != target && current.parentFile == artworkDir && current.name.startsWith("emb_")) current.delete()
        return target.absolutePath
    }

    private fun isCompleteImage(f: File): Boolean {
        val len = f.length()
        if (len < 12) return false
        val head = ByteArray(4)
        val tail = ByteArray(minOf(len, 1024L).toInt())
        java.io.RandomAccessFile(f, "r").use { raf ->
            raf.readFully(head)
            raf.seek(len - tail.size)
            raf.readFully(tail)
        }
        return when {
            head[0] == 0x89.toByte() && head[1] == 'P'.code.toByte() -> tail.copyOfRange(tail.size - 12, tail.size - 4).contentEquals(PNG_IEND)
            head[0] == 0xFF.toByte() && head[1] == 0xD8.toByte() -> (0 until tail.size - 1).any { tail[it] == 0xFF.toByte() && tail[it + 1] == 0xD9.toByte() }
            else -> true
        }
    }

    private fun sha1(key: String) =
        MessageDigest.getInstance("SHA-1").digest(key.toByteArray()).joinToString("") { "%02x".format(it) }

    private fun update(block: (ScanProgress) -> ScanProgress) = monitor.update(block)

    private fun DriveFile.isAudio(): Boolean =
        mimeType.startsWith("audio/") ||
            name.substringAfterLast('.', "").lowercase() in AudioCodec.SUPPORTED_EXTENSIONS

    companion object {
        private const val TAG = "DriveMusicScanner"
        private const val PARALLEL_FILES = 6
        const val UNKNOWN_ARTIST = "Artiste inconnu"
        const val UNKNOWN_ALBUM = "Album inconnu"
        private val COVER_NAMES = setOf("cover", "folder", "front", "album", "albumart", "foldercover", "thumbnail")
        private val ANIMATED_EXT = setOf("gif", "webp", "png", "apng")
        private val PNG_IEND = byteArrayOf(0, 0, 0, 0, 'I'.code.toByte(), 'E'.code.toByte(), 'N'.code.toByte(), 'D'.code.toByte())
    }
}
