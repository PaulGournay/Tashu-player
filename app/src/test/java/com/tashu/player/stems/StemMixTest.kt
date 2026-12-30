package com.tashu.player.stems

import org.junit.Assert.assertEquals
import org.junit.Test

class StemMixTest {
    private fun StemMix.gains() = Stem.entries.map(::gain)

    @Test fun `couper puis remettre garde le volume`() {
        val low = StemMix.ALL.withLevel(Stem.BASS, 0.4f)
        assertEquals(listOf(1f, 1f, 0f, 1f), low.toggled(Stem.BASS).gains())
        assertEquals(low, low.toggled(Stem.BASS).toggled(Stem.BASS))
    }

    @Test fun `une piste baissée à zéro se rallume à fond`() =
        assertEquals(StemMix.ALL, StemMix.ALL.withLevel(Stem.DRUMS, 0f).toggled(Stem.DRUMS))

    @Test fun `glisser rallume la piste`() =
        assertEquals(listOf(0.5f, 1f, 1f, 1f), StemMix.INSTRUMENTAL.withLevel(Stem.VOCALS, 0.5f).gains())

    @Test fun `appui long isole puis remet tout`() {
        val solo = StemMix.ALL.soloed(Stem.VOCALS)
        assertEquals(StemMix.VOCALS, solo)
        assertEquals(StemMix.ALL, solo.soloed(Stem.VOCALS))
        assertEquals(listOf(0f, 1f, 0f, 0f), solo.soloed(Stem.DRUMS).gains())
    }

    @Test fun `maintenir une piste déjà seule la garde seule`() =
        assertEquals(StemMix.VOCALS, StemMix.VOCALS.only(Stem.VOCALS))

    @Test fun `isoler une piste à zéro la fait entendre`() =
        assertEquals(listOf(0f, 0f, 1f, 0f), StemMix.ALL.withLevel(Stem.BASS, 0f).soloed(Stem.BASS).gains())

    @Test fun `la clé ignore majuscules et accents décomposés`() =
        assertEquals(stemKey("Émotion/01 - Été.mp3"), stemKey("E\u0301motion/01 - E\u0301te\u0301.MP3"))
}
