package com.tashu.player.stems

import androidx.media3.common.C
import androidx.media3.exoplayer.audio.DefaultAudioSink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StemOutputTest {
    private val on = StemPlayer().apply { setEnabled(true) }

    private fun bufferUs(stems: StemPlayer): Long {
        val bytes = StemBufferSize(stems).getBufferSizeInBytes(4_000, C.ENCODING_PCM_16BIT, DefaultAudioSink.OUTPUT_MODE_PCM, 4, 48_000, -1, 1.0)
        return bytes / 4 * 1_000_000L / 48_000
    }

    /** Media3 dort la moitié de (tampon + latence de la sortie) : en Bluetooth, plus longtemps que le tampon ne dure. */
    @Test fun `le fil de lecture se réveille bien avant que le tampon soit vide`() {
        for (latencyUs in listOf(20_000L, 250_000L, 500_000L)) {
            val media3 = (bufferUs(on) + latencyUs) / 2
            assertTrue("latence $latencyUs", bufferUs(on) - stemWakeUs(on, media3) >= 200_000)
        }
    }

    @Test fun `hors du mode stems, le sommeil de Media3 est gardé`() = assertEquals(300_000L, stemWakeUs(StemPlayer(), 300_000L))
}
