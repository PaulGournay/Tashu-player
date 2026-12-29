package com.tashu.player.data.repo

import com.tashu.player.data.db.AlbumView
import com.tashu.player.data.db.PlaylistEntity
import com.tashu.player.data.db.PlaylistEntryRow
import com.tashu.player.data.db.VARIOUS_ARTISTS
import com.tashu.player.drive.scan.DriveMusicScanner
import com.tashu.player.domain.model.FolderInfo
import com.tashu.player.domain.model.Playlist
import com.tashu.player.domain.model.cleanTrackTitle
import com.tashu.player.domain.model.trackNumberOf
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import com.tashu.player.data.db.MusicDatabase
import com.tashu.player.data.db.SmartPlaylistQueryBuilder
import com.tashu.player.data.db.TrackEntity
import com.tashu.player.data.db.trackGenres
import com.tashu.player.domain.model.AlbumGenreIndex
import com.tashu.player.domain.model.Album
import com.tashu.player.domain.model.ArtistInfo
import com.tashu.player.domain.model.AudioCodec
import com.tashu.player.domain.model.DriveFolder
import com.tashu.player.domain.model.ReplayGainInfo
import com.tashu.player.domain.model.SmartPlaylistDefinition
import com.tashu.player.domain.model.Track
import com.tashu.player.domain.model.usableGenre
import com.tashu.player.domain.repository.LibraryRepository
import com.tashu.player.domain.model.ALBUM_ORDER
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LibraryRepositoryImpl @Inject constructor(
    private val db: MusicDatabase,
) : LibraryRepository {
    private val tracks = db.trackDao()
    private val catalog = db.catalogDao()
    private val playlistDao = db.playlistDao()

    /** Artiste de chaque album (album_view), pour les morceaux sans artiste. */
    private val albumArtists: Flow<Map<Long, String>> = catalog.observeAlbums().map { l -> l.associate { it.id to it.artistName } }

    private fun Flow<List<TrackEntity>>.toTracks(): Flow<List<Track>> = combine(albumArtists) { l, artists -> l.map { it.toDomain(artists) } }.flowOn(Dispatchers.Default)

    /** Toute la bibliothèque, lue et convertie une seule fois pour tous les écrans ; rien n'est gardé quand plus personne ne regarde. */
    private val allTracks: Flow<List<Track>> = tracks.observeAll().toTracks()
        .shareIn(CoroutineScope(SupervisorJob() + Dispatchers.Default), SharingStarted.WhileSubscribed(5_000, replayExpirationMillis = 0), replay = 1)

    override fun albums(): Flow<List<Album>> = catalog.observeAlbums().map { l -> l.map { it.toDomain() } }.flowOn(Dispatchers.Default)
    override fun album(id: Long): Flow<Album?> = catalog.observeAlbum(id).map { it?.toDomain() }
    override fun albumGenres(): Flow<AlbumGenreIndex> =
        tracks.observeAlbumTrackGenres().map { l -> AlbumGenreIndex.of(l.map { it.albumId to trackGenres(it.genre, it.onlineGenre) }) }.flowOn(Dispatchers.Default)
    override fun artistInfo(): Flow<Map<String, ArtistInfo>> = db.artistInfoDao().observeAll().map { l ->
        l.associate { it.artist to ArtistInfo(it.photoPath, it.summary, it.summaryLang, it.summaryUrl) }
    }
    override fun tracks(): Flow<List<Track>> = allTracks
    override fun albumTracks(albumId: Long) = tracks.observeAlbum(albumId).toTracks()
        .map { l -> l.sortedWith(ALBUM_ORDER) }
    override fun search(query: String) = tracks.search(query).toTracks()
    override fun smartPlaylist(definition: SmartPlaylistDefinition) =
        tracks.observeRaw(SmartPlaylistQueryBuilder.build(definition)).toTracks()
    override fun rootFolders() = db.folderDao().observeRoots().map { l -> l.map { DriveFolder(it.id, it.name, null) } }
    override fun subFolders(parentId: String) = db.folderDao().observeChildren(parentId).map { l ->
        l.map { DriveFolder(it.id, it.name, it.parentId) }
    }
    override fun folderTracks(folderId: String) = tracks.observeFolder(folderId).toTracks()
    override suspend fun track(id: String) = tracks.byId(id)?.toDomain(albumArtists.first())
    override suspend fun tracks(ids: List<String>): List<Track> {
        val artists = albumArtists.first()
        val byId = ids.chunked(900).flatMap { tracks.byIds(it) }.associateBy { it.id }
        return ids.mapNotNull { byId[it]?.toDomain(artists) } // conserve l'ordre de la file
    }
    override suspend fun setRating(trackId: String, rating: Int) = tracks.setRating(trackId, rating.coerceIn(0, 5), System.currentTimeMillis())

    override fun observeTrack(id: String): Flow<Track?> = tracks.observeById(id).combine(albumArtists) { t, artists -> t?.toDomain(artists) }
    override fun likedTracks(): Flow<List<Track>> = tracks.observeLiked().toTracks()

    override fun folders(): Flow<List<FolderInfo>> = combine(db.folderDao().observeAll(), db.folderDao().observeTrackCounts()) { folders, counts ->
        val direct = counts.associateBy { it.folderId }
        val children = folders.groupBy { it.parentId }
        val totals = HashMap<String, Pair<Int, String?>>()
        fun total(id: String): Pair<Int, String?> = totals.getOrPut(id) {
            val sub = children[id].orEmpty().map { total(it.id) }
            (direct[id]?.tracks ?: 0) + sub.sumOf { it.first } to (direct[id]?.artworkPath ?: sub.firstNotNullOfOrNull { it.second })
        }
        folders.map { f -> total(f.id).let { (n, art) -> FolderInfo(DriveFolder(f.id, f.name, f.parentId), n, art) } }
    }

    override fun playlists(): Flow<List<Playlist>> = combine(playlistDao.observePlaylists(), playlistDao.observeEntries()) { lists, entries ->
        val byList = entries.groupBy { it.playlistId }
        lists.map { it.toDomain(byList[it.id].orEmpty()) }
    }
    override fun playlist(id: Long): Flow<Playlist?> = playlists().map { l -> l.firstOrNull { it.id == id } }
    override fun playlistTracks(id: Long): Flow<List<Track>> = tracks.observePlaylist(id).toTracks()
    override suspend fun createPlaylist(name: String, trackIds: List<String>): Long = playlistDao.create(name.trim(), trackIds, System.currentTimeMillis())
    override suspend fun renamePlaylist(id: Long, name: String) = playlistDao.rename(id, name.trim(), System.currentTimeMillis())
    override suspend fun deletePlaylist(id: Long) = playlistDao.deletePlaylist(id)
    override suspend fun addToPlaylist(id: Long, trackIds: List<String>): Int = playlistDao.append(id, trackIds, System.currentTimeMillis())
    override suspend fun removeFromPlaylist(id: Long, trackId: String) = playlistDao.remove(id, trackId, System.currentTimeMillis())
    override suspend fun reorderPlaylist(id: Long, trackIds: List<String>) = playlistDao.reorder(id, trackIds, System.currentTimeMillis())
}

private fun PlaylistEntity.toDomain(entries: List<PlaylistEntryRow>) = Playlist(
    id = id, name = name, trackCount = entries.size, durationMs = entries.sumOf { it.durationMs },
    covers = entries.mapNotNull { it.artworkPath }.distinct().take(4),
)

internal fun AlbumView.toDomain() = Album(id, title, artistName, year, artworkPath, trackCount, dateAdded, playCount, lastPlayedAt, durationMs)

/** [albumArtists] : artiste de chaque album, affiché à la place de « Artiste inconnu » quand il est connu. */
fun TrackEntity.toDomain(albumArtists: Map<Long, String> = emptyMap()): Track {
    val number = trackNumberOf(trackNumber, fileName)
    return Track(
    id = id, title = cleanTrackTitle(title, number), artist = shownArtist(albumArtists), albumArtist = albumArtist, album = album, albumId = albumId ?: -1,
    genre = usableGenre(genre) ?: onlineGenre ?: genre, genres = trackGenres(genre, onlineGenre), composer = composer, trackNumber = number, discNumber = discNumber, year = year,
    durationMs = durationMs, mimeType = mimeType, codec = runCatching { AudioCodec.valueOf(codec) }.getOrDefault(AudioCodec.UNKNOWN),
    bitrateKbps = bitrateKbps, sampleRateHz = sampleRateHz, bitDepth = bitDepth, channels = channels,
    sizeBytes = sizeBytes, folderId = folderId, artworkPath = artworkPath,
    replayGain = ReplayGainInfo(rgTrackGain, rgTrackPeak, rgAlbumGain, rgAlbumPeak),
    hasLyrics = lrcFileId != null || embeddedLyrics != null,
    rating = rating, playCount = playCount, lastPlayedAt = lastPlayedAt, dateAdded = dateAdded, bpm = bpm,
    )
}

private fun TrackEntity.shownArtist(albumArtists: Map<Long, String>): String =
    if (artist != DriveMusicScanner.UNKNOWN_ARTIST) artist
    else albumId?.let(albumArtists::get)?.takeUnless { it == DriveMusicScanner.UNKNOWN_ARTIST || it == VARIOUS_ARTISTS } ?: artist
