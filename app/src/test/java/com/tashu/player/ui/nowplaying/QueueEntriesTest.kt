package com.tashu.player.ui.nowplaying

import androidx.media3.common.MediaItem
import org.junit.Assert.assertEquals
import org.junit.Test

class QueueEntriesTest {
    private fun keys(vararg ids: String) = queueEntries(ids.map { MediaItem.Builder().setMediaId(it).build() }).map { it.key }

    @Test fun `un morceau present deux fois a deux cles`() = assertEquals(listOf("a#1", "b#1", "a#2"), keys("a", "b", "a"))

    @Test fun `retirer ou deplacer une ligne ne change pas la cle des autres`() {
        assertEquals(listOf("a#1", "c#1"), keys("a", "c"))
        assertEquals(listOf("c#1", "a#1", "b#1"), keys("c", "a", "b"))
    }
}
