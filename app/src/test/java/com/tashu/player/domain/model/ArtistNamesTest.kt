package com.tashu.player.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ArtistNamesTest {
    @Test fun `un credit est separe en artistes`() {
        assertEquals(listOf("Young Thug", "Gunna", "Future"), artistNames("Young Thug, Gunna feat. Future"))
        assertEquals(listOf("lil yachty", "cardi b", "offset"), creditedArtists("Lil Yachty/Cardi B/Offset"))
    }

    @Test fun `Tyler, The Creator reste un seul artiste`() {
        assertEquals(listOf("Tyler, The Creator"), artistNames("Tyler, The Creator"))
        assertEquals(listOf("tyler, the creator", "frank ocean", "steve lacy"), creditedArtists("Tyler, The Creator ft. Frank Ocean & Steve Lacy"))
        assertEquals(listOf("Brent Faiyaz", "DJ Dahi", "Tyler, the Creator"), artistNames("Brent Faiyaz & DJ Dahi feat. Tyler, the Creator"))
        assertEquals(listOf("Lil Yachty", "A\$AP Rocky", "Tyler, The Creator"), artistNames("Lil Yachty/A\$AP Rocky/Tyler, The Creator"))
    }

    @Test fun `un nom qui commence par The n'est pas colle au precedent`() {
        assertEquals(listOf("Future", "The Weeknd"), artistNames("Future, The Weeknd"))
    }
}
