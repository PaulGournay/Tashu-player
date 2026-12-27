package com.tashu.player.data.db

import androidx.room.DatabaseView
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.tashu.player.domain.model.PLACEHOLDER_GENRES
import com.tashu.player.domain.model.usableGenre
import com.tashu.player.drive.scan.DriveMusicScanner

@Entity(tableName = "artists", indices = [Index(value = ["name"], unique = true)])
data class ArtistEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String)

@Entity(tableName = "albums", indices = [Index(value = ["folderId"], unique = true)])
data class AlbumEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Dossier Drive, ou clé localAlbumKey d'un album du téléphone. */
    val folderId: String,
    val artworkPath: String?,
)

const val VARIOUS_ARTISTS = "Artistes divers"

/** Titre : tag Album commun à tout le dossier, sinon nom du dossier (les albums du téléphone groupés par tag n'ont pas de dossier). Artiste : album-artist de plus de la moitié des pistes, sinon [VARIOUS_ARTISTS]. */
const val ALBUM_VIEW_SQL = "SELECT a.id, a.folderId, a.artworkPath, " +
    "CASE WHEN s.albumTags = 1 AND s.album <> '${DriveMusicScanner.UNKNOWN_ALBUM}' THEN s.album ELSE COALESCE(f.name, s.album) END AS title, " +
    "COALESCE((SELECT t.albumArtist FROM tracks t WHERE t.albumId = a.id GROUP BY t.albumArtist HAVING COUNT(*) * 2 > s.trackCount), '$VARIOUS_ARTISTS') AS artistName, " +
    "s.year, s.trackCount, s.dateAdded, s.playCount, s.lastPlayedAt, s.durationMs " +
    "FROM albums a " +
    "JOIN (SELECT albumId, COUNT(*) AS trackCount, COUNT(DISTINCT album) AS albumTags, MIN(album) AS album, MAX(year) AS year, " +
    "MIN(dateAdded) AS dateAdded, SUM(playCount) AS playCount, MAX(lastPlayedAt) AS lastPlayedAt, SUM(durationMs) AS durationMs " +
    "FROM tracks GROUP BY albumId) s ON s.albumId = a.id " +
    "LEFT JOIN folders f ON f.id = a.folderId"

/** Champs d'agrégat (date d'ajout, écoutes, durée) utilisés pour trier les albums. */
@DatabaseView(viewName = "album_view", value = ALBUM_VIEW_SQL)
data class AlbumView(
    val id: Long,
    val folderId: String,
    val title: String,
    val artistName: String,
    val year: Int?,
    val artworkPath: String?,
    val trackCount: Int,
    val dateAdded: Long,
    val playCount: Int,
    val lastPlayedAt: Long?,
    val durationMs: Long,
)

@Entity(tableName = "genres", indices = [Index(value = ["name"], unique = true)])
data class GenreEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String)

@Entity(tableName = "composers", indices = [Index(value = ["name"], unique = true)])
data class ComposerEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String)

/** Arborescence indexée, Drive et téléphone (Mode Fichiers). */
@Entity(tableName = "folders", indices = [Index("parentId")])
data class FolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val parentId: String?,
    val isRoot: Boolean,
    val coverFileId: String?,
    val scannedAt: Long,
)

@Entity(
    tableName = "tracks",
    indices = [Index("albumId"), Index("artistId"), Index("genreId"), Index("composerId"), Index("folderId"), Index("title")],
    foreignKeys = [
        ForeignKey(entity = AlbumEntity::class, parentColumns = ["id"], childColumns = ["albumId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(entity = ArtistEntity::class, parentColumns = ["id"], childColumns = ["artistId"], onDelete = ForeignKey.SET_NULL),
    ],
)
data class TrackEntity(
    @PrimaryKey val id: String,            // fileId Drive, ou local:<chemin>
    val title: String,
    val artist: String,
    val albumArtist: String,
    val album: String,
    val albumId: Long?,
    val artistId: Long?,
    /** Tag du fichier, tel quel. */
    val genre: String?,
    val genreId: Long?,
    /** Genres trouvés en ligne pour l'artiste principal, quand le tag [genre] est inutilisable (séparés par [ONLINE_GENRE_SEPARATOR]). */
    val onlineGenre: String? = null,
    val composer: String?,
    val composerId: Long?,
    val trackNumber: Int?,
    val discNumber: Int?,
    val year: Int?,
    val durationMs: Long,
    val mimeType: String,
    val codec: String,                     // AudioCodec.name
    val bitrateKbps: Int?,
    val sampleRateHz: Int?,
    val bitDepth: Int?,
    val channels: Int?,
    val sizeBytes: Long,
    val folderId: String,
    val fileName: String,
    val md5: String?,
    val modifiedTime: String,
    val rgTrackGain: Float?,
    val rgTrackPeak: Float?,
    val rgAlbumGain: Float?,
    val rgAlbumPeak: Float?,
    val embeddedLyrics: String?,
    val lrcFileId: String?,
    val artworkPath: String?,
    val rating: Int = 0,
    val playCount: Int = 0,
    val lastPlayedAt: Long? = null,
    val dateAdded: Long,
    /** Moment du like (rating 5) ; nul pour les likes d'avant la version 8 de la base. */
    val likedAt: Long? = null,
    /** Tempo lu dans le tag du fichier (BPM / TBPM), nul s'il n'y en a pas. */
    val bpm: Float? = null,
)

@Entity(tableName = "smart_playlists")
data class SmartPlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val definitionJson: String,            // SmartPlaylistDefinition sérialisée
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
)

/** Pas de clé étrangère vers tracks : comme l'historique, une playlist survit aux rescans ; les morceaux absents sont ignorés à la lecture. */
@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
    foreignKeys = [ForeignKey(entity = PlaylistEntity::class, parentColumns = ["id"], childColumns = ["playlistId"], onDelete = ForeignKey.CASCADE)],
)
data class PlaylistTrackEntity(
    val playlistId: Long,
    val trackId: String,
    val position: Int,
    val addedAt: Long,
)

/** Files d'attente multiples : chacune garde sa position exacte. */
@Entity(tableName = "queues")
data class QueueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val trackIdsJson: String,
    val currentIndex: Int,
    val positionMs: Long,
    val shuffle: Boolean,
    val repeatMode: Int,
    val isActive: Boolean,
    val updatedAt: Long,
    /** Album dont la lecture a créé la file (suite automatique possible à sa fin). */
    val albumId: Long? = null,
    /** Index du premier morceau ajouté par la suite automatique. */
    val radioFrom: Int? = null,
    /** Radio d'un artiste (nom affiché) : la file entière en est une, sans album d'origine. */
    val radioArtist: String? = null,
)

/** Genres trouvés en ligne pour un artiste ; [genres] nul = rien trouvé à [checkedAt]. */
@Entity(tableName = "artist_genres")
data class ArtistGenreEntity(
    /** Artiste principal du crédit, en minuscules (voir creditedArtists). */
    @PrimaryKey val artist: String,
    val genres: String?,
    /** [GenreSource.name] de la source qui a répondu. */
    val source: String?,
    val checkedAt: Long,
)

enum class GenreSource { MUSICBRAINZ, WIKIDATA }

/** Photo (Deezer) et résumé (Wikipédia) d'un artiste ; une donnée nulle avec sa date de recherche = rien trouvé ce jour-là. */
@Entity(tableName = "artist_info")
data class ArtistInfoEntity(
    /** Artiste en minuscules, comme dans creditedArtists. */
    @PrimaryKey val artist: String,
    val deezerId: Long? = null,
    /** Photo téléchargée dans filesDir/artists. */
    val photoPath: String? = null,
    val photoCheckedAt: Long = 0,
    val summary: String? = null,
    /** Langue de la page Wikipédia du résumé : « fr » ou « en ». */
    val summaryLang: String? = null,
    val summaryUrl: String? = null,
    val summaryCheckedAt: Long = 0,
)

const val ONLINE_GENRE_SEPARATOR = "; "

fun onlineGenres(value: String?): List<String> = value?.split(ONLINE_GENRE_SEPARATOR).orEmpty()

/** Genres d'un morceau, le principal en premier : le tag du fichier s'il est utilisable, sinon ceux trouvés en ligne. */
fun trackGenres(tag: String?, online: String?): List<String> = usableGenre(tag)?.let(::listOf) ?: onlineGenres(online)

/** Même règle que Track.genre : le tag du fichier s'il est utilisable, sinon les genres trouvés en ligne, sinon le tag. */
val EFFECTIVE_GENRE_SQL = "COALESCE(CASE WHEN lower(trim(genre)) IN ('', " +
    PLACEHOLDER_GENRES.joinToString { "'$it'" } + ") THEN NULL ELSE genre END, onlineGenre, genre)"
