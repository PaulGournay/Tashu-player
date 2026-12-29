package com.tashu.player.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class TrackOrderTest {
    @Test fun `un numero 0 dans le tag laisse la place a celui du nom de fichier`() {
        assertEquals(4, trackNumberOf(0, "04 - Stunna.mp3"))
        assertEquals(7, trackNumberOf(7, "04 - Stunna.mp3"))
        assertEquals(null, trackNumberOf(0, "Stunna.mp3"))
    }

    @Test fun `un disque absent vaut le disque 1`() {
        assertEquals(1, discOf(null))
        assertEquals(1, discOf(0))
        assertEquals(2, discOf(2))
    }
}
