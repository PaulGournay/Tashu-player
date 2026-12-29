package com.tashu.player.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class QueueIndexTest {
    private val ids = listOf("a", "b", "c", "d")

    @Test fun `rien de supprime, meme morceau`() = assertEquals(2, indexAfterRemoval(ids, ids.toSet(), 2))

    @Test fun `des morceaux supprimes avant ne decalent pas la lecture`() = assertEquals(1, indexAfterRemoval(ids, setOf("a", "d"), 3))

    @Test fun `morceau en cours supprime, on tombe sur le suivant`() = assertEquals(1, indexAfterRemoval(ids, setOf("a", "d"), 1))

    @Test fun `un doublon dans la file compte autant de fois`() = assertEquals(2, indexAfterRemoval(listOf("a", "a", "b", "c"), setOf("a", "c"), 3))
}
