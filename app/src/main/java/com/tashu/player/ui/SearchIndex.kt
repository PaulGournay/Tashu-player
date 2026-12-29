package com.tashu.player.ui

import com.tashu.player.domain.model.Album
import com.tashu.player.domain.model.Track

data class SearchResults(
    val query: String = "",
    val artists: List<LibraryArtist> = emptyList(),
    val albums: List<Album> = emptyList(),
    val tracks: List<Track> = emptyList(),
) {
    val isEmpty get() = artists.isEmpty() && albums.isEmpty() && tracks.isEmpty()
}

/** Textes de la bibliothèque normalisés une seule fois : à chaque lettre tapée, il ne reste qu'à comparer. */
internal class SearchIndex(tracks: List<Track>, albums: List<Album>) {
    private class Entry<T>(val item: T, val text: String)

    // Un champ par ligne : une recherche ne peut pas être à cheval sur deux champs.
    private fun <T> entry(item: T, vararg fields: String) = Entry(item, fields.joinToString("\n") { it.normalizedForSearch() })

    private val artists = libraryArtistsOf(tracks).sortedFor(ArtistSortOrder()).map { entry(it, it.name) }
    private val albums = albums.map { entry(it, it.title, it.artist) }
    private val tracks = tracks.map { entry(it, it.title, it.artist, it.album) }

    fun search(query: String): SearchResults {
        val needle = query.normalizedForSearch()
        if (needle.isBlank()) return SearchResults()
        fun <T> List<Entry<T>>.hits() = mapNotNull { e -> e.item.takeIf { needle in e.text } }
        return SearchResults(query, artists.hits(), albums.hits(), tracks.hits())
    }
}

private val ACCENTS = Regex("\\p{M}+")

/** Minuscules sans accents : « Élodie » et « elodie » se trouvent l'une l'autre. */
internal fun String.normalizedForSearch(): String =
    java.text.Normalizer.normalize(lowercase(), java.text.Normalizer.Form.NFD).replace(ACCENTS, "").trim()
