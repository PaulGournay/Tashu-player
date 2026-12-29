package com.tashu.player.stems

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class StemMixAudioProcessorTest {
    private val format = AudioFormat(48_000, 8, C.ENCODING_PCM_16BIT)

    /** Une trame telle que le décodeur Opus d'Android la rend : voix 1000/2000, batterie 100/200, basse 10/20, reste 1/2. */
    private val written = shortArrayOf(1000, 2000, 100, 200, 10, 20, 1, 2)
    private val decoded = intArrayOf(0, 2, 1, 7, 5, 6, 3, 4).map { written[it] }

    private fun mixed(mix: StemMix): Pair<Int, Int> {
        val stems = StemPlayer().apply { setEnabled(true); setMix(mix) }
        val p = StemMixAudioProcessor(stems)
        assertEquals(2, p.configure(format).channelCount)
        assertTrue(p.isActive)
        p.flush()
        val input = ByteBuffer.allocateDirect(16).order(ByteOrder.nativeOrder())
        decoded.forEach(input::putShort)
        input.flip()
        p.queueInput(input)
        val out = p.output
        return out.short.toInt() to out.short.toInt()
    }

    @Test fun `tout`() = assertEquals(1111 to 2222, mixed(StemMix.ALL))
    @Test fun `instru`() = assertEquals(111 to 222, mixed(StemMix.INSTRUMENTAL))
    @Test fun `voix`() = assertEquals(1000 to 2000, mixed(StemMix.VOCALS))
    @Test fun `batterie seule`() = assertEquals(100 to 200, mixed(StemMix.ALL.soloed(Stem.DRUMS)))
    @Test fun `basse seule`() = assertEquals(10 to 20, mixed(StemMix.ALL.soloed(Stem.BASS)))

    @Test fun `inactif hors du mode stems et pour la stéréo`() {
        val off = StemMixAudioProcessor(StemPlayer())
        off.configure(format)
        assertFalse(off.isActive)
        val stereo = StemMixAudioProcessor(StemPlayer().apply { setEnabled(true) })
        stereo.configure(AudioFormat(44_100, 2, C.ENCODING_PCM_16BIT))
        assertFalse(stereo.isActive)
    }
}
