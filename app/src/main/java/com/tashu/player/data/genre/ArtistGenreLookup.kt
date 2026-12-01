package com.tashu.player.data.genre

import android.os.SystemClock
import android.util.Log
import com.tashu.player.data.db.ArtistGenreEntity
import com.tashu.player.data.db.GenreSource
import com.tashu.player.data.db.GenreSubject
import com.tashu.player.data.db.MusicDatabase
import com.tashu.player.data.db.ONLINE_GENRE_SEPARATOR
import com.tashu.player.domain.model.creditedArtists
import com.tashu.player.domain.model.usableGenre
import com.tashu.player.drive.scan.DriveMusicScanner
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Genre des morceaux dont le tag est vide ou bidon (« Music »…), cherché en ligne pour leur artiste principal :
 * MusicBrainz, puis Wikidata si MusicBrainz n'a rien. Chaque artiste n'est cherché qu'une fois ; un artiste sans
 * résultat est recherché de nouveau après [RETRY_AFTER_MS]. Les fichiers ne sont jamais modifiés : le résultat va
 * dans tracks.onlineGenre, à côté du tag.
 */
@Singleton
class ArtistGenreLookup @Inject constructor(
    db: MusicDatabase,
    private val musicBrainz: MusicBrainzClient,
    private val wikidata: WikidataClient,
) {
    private val tracks = db.trackDao()
    private val cache = db.artistGenreDao()

    suspend fun run() {
        val started = SystemClock.elapsedRealtime()
        val byArtist = tracks.genreSubjects()
            .filter { usableGenre(it.genre) == null }
            .groupBy { creditedArtists(it.artist).firstOrNull() }
            .filterKeys { it != null && it !in UNKNOWN_ARTISTS }
        val known = cache.all().associateBy { it.artist }
        var searched = 0
        byArtist.entries.sortedByDescending { it.value.size }.forEach { (artist, subjects) ->
            val entry = known[artist]?.takeUnless { due(it) } ?: search(artist!!, subjects).also {
                cache.upsert(it)
                searched++
                Log.i(TAG, "$artist → ${it.genres ?: "rien"} (${it.source ?: "aucune source"})")
            }
            subjects.filter { it.onlineGenre != entry.genres }.map { it.id }.chunked(900).forEach { tracks.setOnlineGenre(it, entry.genres) }
        }
        Log.i(TAG, "${byArtist.size} artistes sans genre, $searched cherchés en ligne, ${SystemClock.elapsedRealtime() - started} ms")
    }

    private fun due(e: ArtistGenreEntity): Boolean = e.genres == null && System.currentTimeMillis() - e.checkedAt > RETRY_AFTER_MS

    private suspend fun search(artist: String, subjects: List<GenreSubject>): ArtistGenreEntity {
        val albums = subjects.map { it.album }.filter { it != DriveMusicScanner.UNKNOWN_ALBUM }
            .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(MAX_ALBUMS).map { it.key }
        val (source, genres) = musicBrainz.genres(artist, albums).takeIf { it.isNotEmpty() }?.let { GenreSource.MUSICBRAINZ to it }
            ?: wikidata.genres(artist, musicBrainz.genreNames()).takeIf { it.isNotEmpty() }?.let { GenreSource.WIKIDATA to it }
            ?: (null to null)
        return ArtistGenreEntity(artist, genres?.joinToString(ONLINE_GENRE_SEPARATOR), source?.name, System.currentTimeMillis())
    }

    private companion object {
        const val TAG = "ArtistGenreLookup"
        const val RETRY_AFTER_MS = 30L * 24 * 3600 * 1000
        const val MAX_ALBUMS = 3
        val UNKNOWN_ARTISTS = setOf(DriveMusicScanner.UNKNOWN_ARTIST.lowercase(), "unknown artist")
    }
}
