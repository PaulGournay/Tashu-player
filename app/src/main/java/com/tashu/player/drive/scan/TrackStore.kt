package com.tashu.player.drive.scan

import android.content.Context
import android.media.MediaMetadataRetriever
import android.os.Build
import android.util.Log
import com.tashu.player.data.db.ArtistEntity
import com.tashu.player.data.db.ComposerEntity
import com.tashu.player.data.db.GenreEntity
import com.tashu.player.data.db.MusicDatabase
import com.tashu.player.data.db.TrackEntity
import com.tashu.player.data.db.TrackFingerprint
import com.tashu.player.domain.model.AudioCodec
import com.tashu.player.domain.model.usableGenre
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/** Tags et infos audio d'un fichier ; [artist], [albumArtist] et [album] nuls quand le tag manque. */
class TrackTags(
    val title: String,
    val artist: String?,
    val albumArtist: String?,
    val album: String?,
    val genre: String?,
    val composer: String?,
    val year: Int?,
    val trackNumber: Int?,
    val discNumber: Int?,
    val mimeType: String,
    val codec: AudioCodec,
    val sampleRate: Int?,
    val bitDepth: Int?,
    val durationMs: Long,
    val bitrateKbps: Int?,
    val extra: ExtraTags,
    /** Pochette intégrée, si demandée et trouvée. */
    val artwork: ByteArray?,
)

/** Ce qui identifie un fichier dans la base, quelle que soit sa source. */
class TrackFile(
    val id: String, val name: String, val folderId: String, val size: Long, val md5: String?, val modifiedTime: String, val lrcFileId: String? = null,
)

/** Rien à relire : même contenu, même place, mêmes paroles .lrc (déplacer ou renommer un fichier dans Drive ne change pas sa date). */
internal fun TrackFingerprint.matches(f: TrackFile): Boolean =
    modifiedTime == f.modifiedTime && md5 == f.md5 && folderId == f.folderId && fileName == f.name && lrcFileId == f.lrcFileId

/** Tags standards par `MediaMetadataRetriever` ([open] lui donne le fichier), complétés par [TagParser]. */
fun readTrackTags(
    reader: ByteSource, fileName: String, mimeType: String, withArtwork: Boolean, open: (MediaMetadataRetriever) -> Unit,
): TrackTags {
    val extra = TagParser.parse(reader)
    val mmr = MediaMetadataRetriever()
    var art: ByteArray? = null
    val meta = HashMap<Int, String?>()
    try {
        open(mmr)
        KEYS.forEach { meta[it] = mmr.extractMetadata(it) }
        if (withArtwork) art = mmr.embeddedPicture
    } catch (e: Exception) {
        // ByteBudgetExceeded ou format non reconnu : on garde ce que TagParser a trouvé.
        Log.d("TrackTags", "MMR partiel pour $fileName: ${e.message}")
    } finally {
        runCatching { mmr.release() }
    }

    fun m(key: Int) = meta[key]?.takeIf { it.isNotBlank() }
    val c = extra.comments
    val mime = m(MediaMetadataRetriever.METADATA_KEY_MIMETYPE) ?: mimeType
    var codec = AudioCodec.fromName(fileName, mimeType)
    if (codec == AudioCodec.AAC && mime.contains("alac", true)) codec = AudioCodec.ALAC
    val sampleRate = extra.sampleRate ?: if (Build.VERSION.SDK_INT >= 31) m(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull() else null
    val durationMs = m(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        ?: extra.totalSamples?.let { s -> sampleRate?.let { s * 1000 / it } } ?: 0L
    return TrackTags(
        title = m(MediaMetadataRetriever.METADATA_KEY_TITLE) ?: c["TITLE"] ?: fileName.substringBeforeLast('.'),
        artist = m(MediaMetadataRetriever.METADATA_KEY_ARTIST) ?: c["ARTIST"],
        albumArtist = m(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST) ?: c["ALBUMARTIST"] ?: c["ALBUM ARTIST"],
        album = m(MediaMetadataRetriever.METADATA_KEY_ALBUM) ?: c["ALBUM"],
        genre = m(MediaMetadataRetriever.METADATA_KEY_GENRE) ?: c["GENRE"],
        composer = m(MediaMetadataRetriever.METADATA_KEY_COMPOSER) ?: c["COMPOSER"],
        year = (m(MediaMetadataRetriever.METADATA_KEY_YEAR) ?: c["DATE"])?.take(4)?.toIntOrNull(),
        trackNumber = (m(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER) ?: c["TRACKNUMBER"])?.substringBefore('/')?.trim()?.toIntOrNull(),
        discNumber = (m(MediaMetadataRetriever.METADATA_KEY_DISC_NUMBER) ?: c["DISCNUMBER"])?.substringBefore('/')?.trim()?.toIntOrNull(),
        mimeType = mime,
        codec = codec,
        sampleRate = sampleRate,
        bitDepth = extra.bitDepth ?: if (Build.VERSION.SDK_INT >= 31) m(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)?.toIntOrNull() else null,
        durationMs = durationMs,
        bitrateKbps = m(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()?.div(1000)
            ?: if (durationMs > 0) (reader.size * 8 / durationMs).toInt() else null,
        extra = extra,
        artwork = art,
    )
}

/** Écriture d'un morceau indexé dans la base, commune à Drive et au téléphone. */
@Singleton
class TrackStore @Inject constructor(@ApplicationContext context: Context, db: MusicDatabase) {
    val artworkDir = File(context.filesDir, "artwork").apply { mkdirs() }
    private val trackDao = db.trackDao()
    private val catalog = db.catalogDao()

    /** Dans une transaction de l'appelant. [artist] : artiste retenu quand le tag manque. */
    suspend fun save(file: TrackFile, tags: TrackTags, artist: String, albumId: Long, artworkPath: String?, now: Long) {
        val albumArtist = tags.albumArtist ?: artist
        // Catalogue : artistes / genres / compositeurs (insert-or-get).
        val artistId = catalog.artistId(albumArtist) ?: catalog.insertArtist(ArtistEntity(name = albumArtist))
        artworkPath?.let { catalog.setAlbumArtworkIfMissing(albumId, it) }
        val genreId = tags.genre?.let { catalog.genreId(it) ?: catalog.insertGenre(GenreEntity(name = it)) }
        val composerId = tags.composer?.let { catalog.composerId(it) ?: catalog.insertComposer(ComposerEntity(name = it)) }
        val existing = trackDao.byId(file.id)
        trackDao.upsert(
            TrackEntity(
                id = file.id, title = tags.title, artist = artist, albumArtist = albumArtist, album = tags.album ?: DriveMusicScanner.UNKNOWN_ALBUM,
                albumId = albumId, artistId = artistId, genre = tags.genre, genreId = genreId,
                onlineGenre = existing?.onlineGenre?.takeIf { usableGenre(tags.genre) == null && existing.artist == artist },
                composer = tags.composer, composerId = composerId, trackNumber = tags.trackNumber, discNumber = tags.discNumber,
                year = tags.year, durationMs = tags.durationMs, mimeType = tags.mimeType, codec = tags.codec.name,
                bitrateKbps = tags.bitrateKbps, sampleRateHz = tags.sampleRate, bitDepth = tags.bitDepth, channels = tags.extra.channels,
                sizeBytes = file.size, folderId = file.folderId, fileName = file.name, md5 = file.md5,
                modifiedTime = file.modifiedTime,
                rgTrackGain = tags.extra.rgTrackGain, rgTrackPeak = tags.extra.rgTrackPeak,
                rgAlbumGain = tags.extra.rgAlbumGain, rgAlbumPeak = tags.extra.rgAlbumPeak,
                embeddedLyrics = tags.extra.lyrics, lrcFileId = file.lrcFileId, artworkPath = artworkPath,
                // Conserve les données d'usage lors d'une ré-indexation.
                rating = existing?.rating ?: 0, playCount = existing?.playCount ?: 0,
                lastPlayedAt = existing?.lastPlayedAt, dateAdded = existing?.dateAdded ?: now, likedAt = existing?.likedAt,
                bpm = tags.extra.bpm,
            )
        )
    }

    fun saveArtwork(key: String, bytes: ByteArray): String = write("emb_${sha1(key.toByteArray())}.jpg", bytes)

    /** Rangée par contenu : la même image dans dix fichiers n'est écrite qu'une fois. */
    fun saveArtwork(bytes: ByteArray): String = write("img_${sha1(bytes)}.jpg", bytes)

    private fun write(name: String, bytes: ByteArray): String {
        val f = File(artworkDir, name)
        if (!f.exists()) f.writeBytes(bytes)
        return f.absolutePath
    }

    private fun sha1(bytes: ByteArray) = MessageDigest.getInstance("SHA-1").digest(bytes).joinToString("") { "%02x".format(it) }
}

private val KEYS = intArrayOf(
    MediaMetadataRetriever.METADATA_KEY_TITLE, MediaMetadataRetriever.METADATA_KEY_ARTIST,
    MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST, MediaMetadataRetriever.METADATA_KEY_ALBUM,
    MediaMetadataRetriever.METADATA_KEY_GENRE, MediaMetadataRetriever.METADATA_KEY_COMPOSER,
    MediaMetadataRetriever.METADATA_KEY_YEAR, MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER,
    MediaMetadataRetriever.METADATA_KEY_DISC_NUMBER, MediaMetadataRetriever.METADATA_KEY_DURATION,
    MediaMetadataRetriever.METADATA_KEY_BITRATE, MediaMetadataRetriever.METADATA_KEY_MIMETYPE,
) + if (Build.VERSION.SDK_INT >= 31) intArrayOf(
    MediaMetadataRetriever.METADATA_KEY_SAMPLERATE, MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE,
) else intArrayOf()
