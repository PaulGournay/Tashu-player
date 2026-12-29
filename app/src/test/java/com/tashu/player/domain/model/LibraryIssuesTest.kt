package com.tashu.player.domain.model

import com.tashu.player.testTrack
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryIssuesTest {
    private fun issues(vararg t: Track) = libraryIssues(t.toList(), "Artiste inconnu")

    @Test fun `sans artiste et sans pochette`() {
        val r = issues(testTrack("1", "A", "Artiste inconnu", artworkPath = "x"), testTrack("2", "B", "Che"))
        assertEquals(listOf("1"), r.withoutArtist.map { it.id })
        assertEquals(listOf("2"), r.withoutArtwork.map { it.id })
    }

    @Test fun `meme titre, meme artiste principal, meme duree`() {
        val r = issues(
            testTrack("1", "Hot", "Young Thug, Gunna", durationMs = 193_000),
            testTrack("2", "HOT", "Young Thug", durationMs = 194_000),
            testTrack("3", "Hot", "Young Thug", durationMs = 260_000),
            testTrack("4", "Hot", "Che", durationMs = 193_000),
        )
        assertEquals(listOf(listOf("1", "2")), r.duplicates.map { g -> g.map { it.id } })
    }

    @Test fun `des morceaux sans artiste ne sont pas des doublons`() =
        assertEquals(0, issues(testTrack("1", "A", "Artiste inconnu"), testTrack("2", "A", "Artiste inconnu")).duplicates.size)

    @Test fun `dernieres recherches`() {
        assertEquals(listOf("Punk", "che"), withRecentSearch(listOf("che", "punk"), " Punk "))
        assertEquals(listOf("che"), withRecentSearch(listOf("che"), "  "))
        assertEquals(8, withRecentSearch(List(8) { "r$it" }, "x").size)
    }
}
