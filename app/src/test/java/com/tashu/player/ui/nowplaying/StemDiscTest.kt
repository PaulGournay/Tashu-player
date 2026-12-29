package com.tashu.player.ui.nowplaying

import androidx.compose.ui.geometry.Offset
import com.tashu.player.stems.Stem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StemDiscTest {
    @Test fun `chaque côté du disque vise sa piste`() {
        assertEquals(Stem.VOCALS, stemAt(Offset(0.1f, -0.6f)))
        assertEquals(Stem.OTHER, stemAt(Offset(-0.1f, 0.6f)))
        assertEquals(Stem.DRUMS, stemAt(Offset(-0.6f, 0.1f)))
        assertEquals(Stem.BASS, stemAt(Offset(0.6f, -0.1f)))
    }

    @Test fun `ni le rond du milieu ni les coins`() {
        assertNull(stemAt(Offset(0.1f, 0.1f)))
        assertNull(stemAt(Offset(0.9f, 0.9f)))
    }

    @Test fun `le volume monte vers le bord`() {
        assertEquals(0f, stemLevelAt(Stem.VOCALS, Offset(0f, -0.2f)), 0f)
        assertEquals(0.5f, stemLevelAt(Stem.VOCALS, Offset(0.3f, -0.54f)), 0.01f)
        assertEquals(1f, stemLevelAt(Stem.DRUMS, Offset(-0.95f, 0f)), 0f)
    }
}
