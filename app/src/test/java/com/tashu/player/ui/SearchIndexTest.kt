package com.tashu.player.ui

import com.tashu.player.domain.model.Album
import com.tashu.player.testTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchIndexTest {
    private fun track(id: String, title: String, artist: String, album: String) = testTrack(id, title, artist, album)

    private val index = SearchIndex(
        listOf(
            track("1", "Contagious", "Young Thug", "Punk"),
            track("2", "Recognize Real", "Young Thug, Gunna", "Punk"),
            track("3", "Été", "Élodie", "Soleil"),
        ),
        listOf(Album(1, "Punk", "Young Thug", 2021, null, 2), Album(2, "Soleil", "Élodie", 2020, null, 1)),
    )

    @Test fun `un artiste invite ne cree pas de doublon`() {
        val r = index.search("young thug")
        assertEquals(listOf("Young Thug"), r.artists.map { it.name })
        assertEquals(listOf("1", "2"), r.tracks.map { it.id })
        assertEquals(listOf("Punk"), r.albums.map { it.title })
    }

    @Test fun `accents, majuscules et espaces autour ignores`() {
        assertEquals(listOf("Élodie"), index.search(" ELODIE ").artists.map { it.name })
        assertEquals(listOf("3"), index.search("ete").tracks.map { it.id })
    }

    @Test fun `une recherche n'est pas a cheval sur deux champs`() {
        assertTrue(index.search("contagious young").isEmpty)
    }

    @Test fun `recherche vide ou sans resultat`() {
        assertEquals(SearchResults(), index.search("  "))
        assertTrue(index.search("zzz").isEmpty)
        assertEquals("zzz", index.search("zzz").query)
    }
}
