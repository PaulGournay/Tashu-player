package com.tashu.player.domain.model

import java.text.Collator
import java.util.Locale

/**
 * Tri des albums en mémoire.
 * Texte : ordre alphabétique français, sans tenir compte des accents ni de la casse.
 * Valeurs absentes (année inconnue, jamais écouté) : toujours en fin de liste, quel que soit le sens.
 * Égalités départagées par artiste, puis titre.
 */
fun List<Album>.sortedFor(order: AlbumSortOrder, genres: AlbumGenreIndex = AlbumGenreIndex()): List<Album> {
    val collator = Collator.getInstance(Locale.FRENCH).apply { strength = Collator.PRIMARY }
    val byText = Comparator<String> { a, b -> collator.compare(a, b) }
    val tieBreak = compareBy(byText) { a: Album -> a.artist }.thenBy(byText) { it.title }

    fun <T : Comparable<T>> keyed(key: (Album) -> T?): Comparator<Album> {
        val values = Comparator<Album> { a, b ->
            val x = key(a); val y = key(b)
            when {
                x == null && y == null -> 0
                x == null -> 1
                y == null -> -1
                order.descending -> y.compareTo(x)
                else -> x.compareTo(y)
            }
        }
        return values.then(tieBreak)
    }

    fun text(key: (Album) -> String): Comparator<Album> {
        val primary = compareBy(byText, key)
        return (if (order.descending) primary.reversed() else primary).then(tieBreak)
    }

    val comparator = when (order.sort) {
        AlbumSort.TITLE -> text { it.title }
        AlbumSort.ARTIST -> {
            // Par artiste, les albums d'un même artiste restent dans l'ordre chronologique.
            val artist = compareBy(byText) { a: Album -> a.artist }
            (if (order.descending) artist.reversed() else artist)
                .thenBy(nullsLast()) { it.year }
                .thenBy(byText) { it.title }
        }
        AlbumSort.YEAR -> keyed { it.year }
        AlbumSort.DATE_ADDED -> keyed { it.dateAdded.takeIf { d -> d > 0 } }
        AlbumSort.MOST_PLAYED -> keyed { it.playCount }
        AlbumSort.LAST_PLAYED -> keyed { it.lastPlayedAt }
        AlbumSort.TRACK_COUNT -> keyed { it.trackCount }
        AlbumSort.DURATION -> keyed { it.durationMs }
        AlbumSort.GENRE -> {
            val label = Comparator<String> { x, y -> collator.compare(genres.label(x), genres.label(y)).takeIf { it != 0 } ?: x.compareTo(y) }
            keyedWith(if (order.descending) label.reversed() else label) { genres.main[it.id] }.then(tieBreak)
        }
    }
    return sortedWith(comparator)
}

/**
 * Tri de l'onglet Morceaux, même règles que les albums : ordre alphabétique français sans accents ni casse ;
 * égalités départagées par artiste, album, disque puis numéro de piste. [plays] : écoutes par morceau.
 */
fun List<Track>.sortedFor(order: TrackListSortOrder, plays: Map<String, Int>): List<Track> {
    val collator = Collator.getInstance(Locale.FRENCH).apply { strength = Collator.PRIMARY }
    val byText = Comparator<String> { a, b -> collator.compare(a, b) }
    val tieBreak = compareBy(byText) { t: Track -> t.artist }.thenBy(byText) { it.album }
        .thenBy { discOf(it.discNumber) }.thenBy { it.trackNumber ?: Int.MAX_VALUE }.thenBy(byText) { it.title }
    fun <T> directed(c: Comparator<T>) = if (order.descending) c.reversed() else c
    val comparator = when (order.sort) {
        TrackListSort.TITLE -> directed(compareBy(byText) { t: Track -> t.title }).then(tieBreak)
        TrackListSort.ARTIST -> directed(compareBy(byText) { t: Track -> t.artist }).then(tieBreak)
        TrackListSort.ALBUM -> directed(compareBy(byText) { t: Track -> t.album }).then(tieBreak)
        TrackListSort.DATE_ADDED -> directed(compareBy { t: Track -> t.dateAdded }).then(tieBreak)
        TrackListSort.PLAYS -> directed(compareBy { t: Track -> plays[t.id] ?: 0 }).then(tieBreak)
    }
    return sortedWith(comparator)
}

/** Valeurs absentes toujours en fin de liste ; [values] porte déjà le sens. */
private fun <T> keyedWith(values: Comparator<T>, key: (Album) -> T?) = Comparator<Album> { a, b ->
    val x = key(a); val y = key(b)
    when {
        x == null && y == null -> 0
        x == null -> 1
        y == null -> -1
        else -> values.compare(x, y)
    }
}

/**
 * Genres des albums, par groupe [genreGroup] (« Rage Rap », « rage rap » et « rage » ne font qu'un). [main] : genre le
 * plus fréquent parmi les morceaux de l'album (pour un morceau, son premier genre) ; [all] : tous les genres de ses morceaux.
 */
data class AlbumGenreIndex(
    val main: Map<Long, String> = emptyMap(),
    val all: Map<Long, Set<String>> = emptyMap(),
    /** Genres de l'album : [main] d'abord, puis les autres par nombre de morceaux décroissant. */
    val ranked: Map<Long, List<String>> = emptyMap(),
) {
    /** Groupes de genres, par nombre d'albums décroissant. */
    val byAlbumCount: List<String> = all.values.flatten().groupingBy { it }.eachCount().entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).map { it.key }

    /** Affichage : majuscule au début seulement (« Hip hop », « Rage rap »). */
    fun label(group: String): String = group.replaceFirstChar { it.titlecase(Locale.FRENCH) }

    companion object {
        /** [tracks] : (album, genres du morceau, le principal en premier). */
        fun of(tracks: List<Pair<Long, List<String>>>): AlbumGenreIndex {
            val primaries = HashMap<Long, MutableMap<String, Int>>()
            val counts = HashMap<Long, MutableMap<String, Int>>()
            for ((album, genres) in tracks) {
                genres.map(::genreGroup).distinct().forEachIndexed { i, group ->
                    counts.getOrPut(album, ::HashMap).merge(group, 1, Int::plus)
                    if (i == 0) primaries.getOrPut(album, ::HashMap).merge(group, 1, Int::plus)
                }
            }
            val main = primaries.mapValues { (_, n) -> n.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).first().key }
            return AlbumGenreIndex(
                main = main,
                all = counts.mapValues { it.value.keys },
                ranked = counts.mapValues { (album, n) ->
                    val first = main.getValue(album)
                    listOf(first) + n.entries.filter { it.key != first }
                        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).map { it.key }
                },
            )
        }
    }
}
