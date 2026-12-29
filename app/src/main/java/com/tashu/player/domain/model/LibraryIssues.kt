package com.tashu.player.domain.model

import kotlin.math.abs

/** Ce qui cloche dans la bibliothèque ; [duplicates] : groupes de fichiers qui semblent être le même morceau. */
data class LibraryIssues(
    val withoutArtist: List<Track> = emptyList(),
    val withoutArtwork: List<Track> = emptyList(),
    val duplicates: List<List<Track>> = emptyList(),
)

private const val SAME_DURATION_MS = 2_000L

/** Doublons : même titre, même artiste principal, et durées à 2 s près (un remix ou une version live n'en est pas un). */
fun libraryIssues(tracks: List<Track>, unknownArtist: String): LibraryIssues {
    val (unknown, known) = tracks.partition { it.artist == unknownArtist }
    val duplicates = known.groupBy { it.title.trim().lowercase() to creditedArtists(it.artist).firstOrNull() }.values
        .filter { it.size > 1 }
        .flatMap { same ->
            val groups = ArrayList<MutableList<Track>>()
            same.sortedBy { it.durationMs }.forEach { t ->
                val last = groups.lastOrNull()
                if (last != null && abs(t.durationMs - last.first().durationMs) <= SAME_DURATION_MS) last += t else groups += mutableListOf(t)
            }
            groups.filter { it.size > 1 }
        }
    return LibraryIssues(
        withoutArtist = unknown.sortedBy { it.title.lowercase() },
        withoutArtwork = tracks.filter { it.artworkPath == null }.sortedBy { it.title.lowercase() },
        duplicates = duplicates.sortedBy { it.first().title.lowercase() },
    )
}

private const val MAX_RECENT_SEARCHES = 8

/** [query] en tête des dernières recherches, sans doublon (majuscules ignorées). */
fun withRecentSearch(recent: List<String>, query: String): List<String> {
    val q = query.trim()
    if (q.isEmpty()) return recent
    return (listOf(q) + recent.filterNot { it.equals(q, ignoreCase = true) }).take(MAX_RECENT_SEARCHES)
}
