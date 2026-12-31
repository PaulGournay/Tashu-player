package com.tashu.player.ui.nowplaying

import androidx.compose.ui.unit.dp
import com.tashu.player.domain.model.NowPlayingStyle
import com.tashu.player.domain.model.PlayerGlass
import com.tashu.player.domain.model.PlayerLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerSizesTest {
    private val bubbles = PlayerLayout(showAudioInfo = true).withGlass(PlayerGlass.BUTTONS)
    private fun pixel(layout: PlayerLayout, style: NowPlayingStyle = NowPlayingStyle.IMMERSIVE) = playerSizes(371.dp, 840.dp, 1f, style, layout)

    @Test fun `retirer des éléments agrandit lecture`() {
        val full = pixel(bubbles)
        val noInfo = pixel(bubbles.copy(showAudioInfo = false))
        val bare = pixel(bubbles.copy(showAudioInfo = false, buttons = emptySet()))
        assertTrue("$full $noInfo $bare", full.play < noInfo.play && noInfo.play < bare.play)
    }

    @Test fun `pochette plus petite, boutons plus grands`() {
        assertTrue(pixel(bubbles, NowPlayingStyle.MINIMAL).play > pixel(bubbles).play)
    }

    @Test fun `petit écran, tailles d'avant`() {
        assertEquals(PlayerSizes(), playerSizes(320.dp, 560.dp, 1f, NowPlayingStyle.IMMERSIVE, bubbles))
    }

    @Test fun `hauteur choisie, de tout en bas à sous la pochette, sans toucher aux tailles`() {
        val auto = pixel(bubbles, NowPlayingStyle.CLASSIC)
        val low = pixel(bubbles.copy(controlsHeight = 0f), NowPlayingStyle.CLASSIC)
        val high = pixel(bubbles.copy(controlsHeight = 1f), NowPlayingStyle.CLASSIC)
        assertEquals(0.dp, low.lift)
        assertEquals(high.room, high.lift)
        assertTrue("$auto", auto.lift > low.lift && auto.lift < high.lift)
        assertEquals(auto.play, low.play)
        assertEquals(auto.play, high.play)
    }

    @Test fun `les cinq commandes tiennent en largeur`() {
        for (w in 320..460) for (glass in PlayerGlass.entries) {
            val s = playerSizes(w.dp, 1000.dp, 1f, NowPlayingStyle.MINIMAL, PlayerLayout(buttons = emptySet()).withGlass(glass))
            val row = if (glass == PlayerGlass.PANEL) w - 40 else w
            val touch = maxOf(s.side, 48.dp)
            assertTrue("$w $glass", s.play + s.skip * 2 + touch * 2 <= row.dp + 0.01.dp)
        }
    }
}
