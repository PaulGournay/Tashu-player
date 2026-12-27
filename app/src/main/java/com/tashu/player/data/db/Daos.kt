package com.tashu.player.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Transaction
import androidx.room.Upsert
import androidx.sqlite.db.SupportSQLiteQuery
import com.tashu.player.drive.scan.DriveMusicScanner
import kotlinx.coroutines.flow.Flow

data class ArtistWithCount(val id: Long, val name: String, val albumCount: Int, val trackCount: Int)
data class TrackFingerprint(val id: String, val md5: String?, val modifiedTime: String)

/** Ce qu'il faut pour choisir la suite automatique d'un album, sans charger les morceaux entiers. */
data class RadioCandidate(val id: String, val artist: String, val genre: String?, val onlineGenre: String?, val albumId: Long?)

data class PlaylistEntryRow(val playlistId: Long, val artworkPath: String?, val durationMs: Long)
data class FolderTrackRow(val folderId: String, val tracks: Int, val artworkPath: String?)

data class AlbumTrackGenre(val albumId: Long, val genre: String?, val onlineGenre: String?)

/** Ce qu'il faut pour chercher en ligne la photo et le résumé d'un artiste. */
data class ArtistSubject(val artist: String, val album: String, val title: String)

/** Ce qu'il faut pour chercher en ligne le genre d'un morceau. */
data class GenreSubject(val id: String, val artist: String, val album: String, val genre: String?, val onlineGenre: String?)

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks ORDER BY title COLLATE NOCASE")
    fun observeAll(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE albumId = :albumId ORDER BY discNumber, trackNumber, title")
    fun observeAlbum(albumId: Long): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE folderId = :folderId ORDER BY fileName COLLATE NOCASE")
    fun observeFolder(folderId: String): Flow<List<TrackEntity>>

    @Query(
        "SELECT * FROM tracks WHERE title LIKE '%' || :q || '%' OR artist LIKE '%' || :q || '%' " +
            "OR album LIKE '%' || :q || '%' ORDER BY title COLLATE NOCASE LIMIT 200"
    )
    fun search(q: String): Flow<List<TrackEntity>>

    /** Smart playlists : requête SQL construite dynamiquement (colonnes whitelistées). */
    @RawQuery(observedEntities = [TrackEntity::class])
    fun observeRaw(query: SupportSQLiteQuery): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE id = :id")
    suspend fun byId(id: String): TrackEntity?

    @Query("SELECT * FROM tracks WHERE id IN (:ids)")
    suspend fun byIds(ids: List<String>): List<TrackEntity>

    @Query("SELECT id, md5, modifiedTime FROM tracks")
    suspend fun fingerprints(): List<TrackFingerprint>

    @Upsert
    suspend fun upsert(track: TrackEntity)

    @Query("DELETE FROM tracks WHERE id IN (:ids)")
    suspend fun delete(ids: List<String>)

    @Query("UPDATE tracks SET rating = :rating, likedAt = CASE WHEN :rating >= 5 THEN :now ELSE NULL END WHERE id = :id")
    suspend fun setRating(id: String, rating: Int, now: Long)

    @Query("SELECT * FROM tracks WHERE id = :id")
    fun observeById(id: String): Flow<TrackEntity?>

    /** Titres likés, du plus récent au plus ancien ; les likes sans date passent après, par date d'ajout. */
    @Query("SELECT * FROM tracks WHERE rating >= 5 ORDER BY likedAt IS NULL, likedAt DESC, dateAdded DESC")
    fun observeLiked(): Flow<List<TrackEntity>>

    @Query("SELECT t.* FROM playlist_tracks p JOIN tracks t ON t.id = p.trackId WHERE p.playlistId = :playlistId ORDER BY p.position")
    fun observePlaylist(playlistId: Long): Flow<List<TrackEntity>>

    @Query("SELECT id, artist, genre, onlineGenre, albumId FROM tracks")
    suspend fun radioCandidates(): List<RadioCandidate>

    @Query("SELECT albumId, genre, onlineGenre FROM tracks WHERE albumId IS NOT NULL")
    fun observeAlbumTrackGenres(): Flow<List<AlbumTrackGenre>>

    @Query("SELECT id, artist, album, genre, onlineGenre FROM tracks")
    suspend fun genreSubjects(): List<GenreSubject>

    @Query("SELECT artist, album, title FROM tracks")
    suspend fun artistSubjects(): List<ArtistSubject>

    @Query("UPDATE tracks SET onlineGenre = :genres WHERE id IN (:ids)")
    suspend fun setOnlineGenre(ids: List<String>, genres: String?)

    /** Propage la pochette d'album aux pistes qui n'en ont pas, sauf aux morceaux du téléphone en vrac (leur « album » n'est qu'un dossier). */
    @Query("UPDATE tracks SET artworkPath = (SELECT artworkPath FROM albums WHERE albums.id = tracks.albumId) " +
            "WHERE artworkPath IS NULL AND NOT (id LIKE 'local:%' AND album = '${DriveMusicScanner.UNKNOWN_ALBUM}')")
    suspend fun backfillArtwork()

    @Query("UPDATE tracks SET artworkPath = :path WHERE albumId = :albumId")
    suspend fun setAlbumArtwork(albumId: Long, path: String)
}

@Dao
interface CatalogDao {
    @Query("SELECT id FROM artists WHERE name = :name")
    suspend fun artistId(name: String): Long?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertArtist(a: ArtistEntity): Long

    @Query("SELECT id FROM albums WHERE folderId = :folderId")
    suspend fun albumIdForFolder(folderId: String): Long?

    @Query("SELECT artworkPath FROM albums WHERE id = :id")
    suspend fun albumArtwork(id: Long): String?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAlbum(a: AlbumEntity): Long

    @Query("UPDATE albums SET artworkPath = :path WHERE id = :id AND artworkPath IS NULL")
    suspend fun setAlbumArtworkIfMissing(id: Long, path: String)

    @Query("UPDATE albums SET artworkPath = :path WHERE id = :id")
    suspend fun setAlbumArtwork(id: Long, path: String)

    @Query("SELECT id FROM genres WHERE name = :name")
    suspend fun genreId(name: String): Long?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGenre(g: GenreEntity): Long

    @Query("SELECT id FROM composers WHERE name = :name")
    suspend fun composerId(name: String): Long?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertComposer(c: ComposerEntity): Long

    @Query("SELECT * FROM album_view ORDER BY artistName COLLATE NOCASE, year")
    fun observeAlbums(): Flow<List<AlbumView>>

    @Query("SELECT * FROM album_view WHERE id = :id")
    fun observeAlbum(id: Long): Flow<AlbumView?>

    @Query(
        "SELECT ar.id, ar.name, COUNT(DISTINCT t.albumId) AS albumCount, COUNT(t.id) AS trackCount " +
            "FROM artists ar JOIN tracks t ON t.artistId = ar.id GROUP BY ar.id ORDER BY ar.name COLLATE NOCASE"
    )
    fun observeArtists(): Flow<List<ArtistWithCount>>

    /** Nettoyage des entrées orphelines après un scan. */
    @Transaction
    suspend fun pruneOrphans() {
        pruneAlbums(); pruneArtists(); pruneGenres(); pruneComposers()
    }
    @Query("DELETE FROM albums WHERE id NOT IN (SELECT DISTINCT albumId FROM tracks WHERE albumId IS NOT NULL)")
    suspend fun pruneAlbums()
    @Query("DELETE FROM artists WHERE id NOT IN (SELECT DISTINCT artistId FROM tracks WHERE artistId IS NOT NULL)")
    suspend fun pruneArtists()
    @Query("DELETE FROM genres WHERE id NOT IN (SELECT DISTINCT genreId FROM tracks WHERE genreId IS NOT NULL)")
    suspend fun pruneGenres()
    @Query("DELETE FROM composers WHERE id NOT IN (SELECT DISTINCT composerId FROM tracks WHERE composerId IS NOT NULL)")
    suspend fun pruneComposers()
}

@Dao
interface FolderDao {
    @Upsert
    suspend fun upsert(folders: List<FolderEntity>)

    @Query("SELECT * FROM folders WHERE parentId = :parentId ORDER BY name COLLATE NOCASE")
    fun observeChildren(parentId: String): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders WHERE isRoot = 1 ORDER BY name COLLATE NOCASE")
    fun observeRoots(): Flow<List<FolderEntity>>

    @Query("UPDATE folders SET parentId = :parentId, isRoot = 0 WHERE id = :id")
    suspend fun attachToParent(id: String, parentId: String)

    @Query("SELECT * FROM folders ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<FolderEntity>>

    @Query("SELECT id FROM folders")
    suspend fun ids(): List<String>

    @Query("DELETE FROM folders WHERE id IN (:ids)")
    suspend fun delete(ids: List<String>)

    @Query("SELECT folderId, COUNT(*) AS tracks, MAX(artworkPath) AS artworkPath FROM tracks GROUP BY folderId")
    fun observeTrackCounts(): Flow<List<FolderTrackRow>>

    @Query("DELETE FROM folders WHERE scannedAt < :scanStart")
    suspend fun deleteStale(scanStart: Long)
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM smart_playlists ORDER BY name")
    fun observeSmart(): Flow<List<SmartPlaylistEntity>>

    @Upsert
    suspend fun upsertSmart(p: SmartPlaylistEntity): Long

    @Query("DELETE FROM smart_playlists WHERE id = :id")
    suspend fun deleteSmart(id: Long)

    @Query("SELECT * FROM playlists ORDER BY updatedAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE id = :id")
    fun observePlaylist(id: Long): Flow<PlaylistEntity?>

    /** Morceaux présents dans la bibliothèque, dans l'ordre de chaque playlist (nombre, durée, mosaïque). */
    @Query("SELECT p.playlistId, t.artworkPath, t.durationMs FROM playlist_tracks p JOIN tracks t ON t.id = p.trackId ORDER BY p.playlistId, p.position")
    fun observeEntries(): Flow<List<PlaylistEntryRow>>

    @Insert
    suspend fun insertPlaylist(p: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name, updatedAt = :now WHERE id = :id")
    suspend fun rename(id: Long, name: String, now: Long)

    @Query("UPDATE playlists SET updatedAt = :now WHERE id = :id")
    suspend fun touch(id: Long, now: Long)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylist(id: Long)

    @Query("SELECT trackId FROM playlist_tracks WHERE playlistId = :id ORDER BY position")
    suspend fun trackIds(id: Long): List<String>

    @Query("SELECT MAX(position) FROM playlist_tracks WHERE playlistId = :id")
    suspend fun maxPosition(id: Long): Int?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEntries(entries: List<PlaylistTrackEntity>)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :id AND trackId = :trackId")
    suspend fun removeEntry(id: Long, trackId: String)

    @Query("UPDATE playlist_tracks SET position = :position WHERE playlistId = :id AND trackId = :trackId")
    suspend fun setPosition(id: Long, trackId: String, position: Int)

    /** Ajoute à la fin les morceaux absents de la playlist ; rend le nombre de morceaux ajoutés. */
    @Transaction
    suspend fun append(id: Long, trackIds: List<String>, now: Long): Int {
        val existing = trackIds(id).toSet()
        val added = trackIds.distinct().filterNot { it in existing }
        val next = (maxPosition(id) ?: -1) + 1
        insertEntries(added.mapIndexed { i, t -> PlaylistTrackEntity(id, t, next + i, now) })
        touch(id, now)
        return added.size
    }

    @Transaction
    suspend fun create(name: String, trackIds: List<String>, now: Long): Long {
        val id = insertPlaylist(PlaylistEntity(name = name, createdAt = now, updatedAt = now))
        append(id, trackIds, now)
        return id
    }

    @Transaction
    suspend fun reorder(id: Long, trackIds: List<String>, now: Long) {
        trackIds.forEachIndexed { i, t -> setPosition(id, t, i) }
        touch(id, now)
    }

    @Transaction
    suspend fun remove(id: Long, trackId: String, now: Long) {
        removeEntry(id, trackId)
        touch(id, now)
    }
}

@Dao
interface QueueDao {
    @Query("SELECT * FROM queues ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<QueueEntity>>

    @Query("SELECT * FROM queues WHERE isActive = 1 LIMIT 1")
    suspend fun active(): QueueEntity?

    @Query("SELECT * FROM queues WHERE id = :id")
    suspend fun byId(id: Long): QueueEntity?

    @Upsert
    suspend fun upsert(q: QueueEntity): Long

    @Query("UPDATE queues SET isActive = (id = :id)")
    suspend fun setActive(id: Long)

    @Query("DELETE FROM queues WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface ArtistGenreDao {
    @Query("SELECT * FROM artist_genres")
    suspend fun all(): List<ArtistGenreEntity>

    @Upsert
    suspend fun upsert(e: ArtistGenreEntity)
}

@Dao
interface ArtistInfoDao {
    @Query("SELECT * FROM artist_info")
    suspend fun all(): List<ArtistInfoEntity>

    @Query("SELECT * FROM artist_info")
    fun observeAll(): Flow<List<ArtistInfoEntity>>

    @Upsert
    suspend fun upsert(e: ArtistInfoEntity)
}
