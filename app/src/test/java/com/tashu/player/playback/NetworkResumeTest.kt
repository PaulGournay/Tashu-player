package com.tashu.player.playback

import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import com.tashu.player.local.localId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkResumeTest {
    @Test fun `reseau coupe, on insiste puis on abandonne`() {
        assertEquals(1_000L, networkRetryDelayMs(true, 1, C.TIME_UNSET))
        assertEquals(5_000L, networkRetryDelayMs(true, 60, 0))
        assertEquals(C.TIME_UNSET, networkRetryDelayMs(true, 121, 0))
    }

    @Test fun `les autres erreurs gardent trois essais`() {
        assertEquals(2_000L, networkRetryDelayMs(false, 3, 2_000))
        assertEquals(C.TIME_UNSET, networkRetryDelayMs(false, 4, 3_000))
        assertEquals(C.TIME_UNSET, networkRetryDelayMs(false, 1, C.TIME_UNSET))
    }

    private val stalled = PlayerUiState(mediaId = "drive", isBuffering = true, playRequested = true)

    @Test fun `message seulement quand la musique est vraiment arretee`() {
        assertTrue(playbackNotice(stalled, online = false)!!.contains("toute seule"))
        assertNull(playbackNotice(stalled, online = true))
        assertNull(playbackNotice(stalled.copy(isBuffering = false, isPlaying = true), online = false))
        assertNull(playbackNotice(stalled.copy(mediaId = localId("/storage/emulated/0/a.mp3")), online = false))
        assertNull(playbackNotice(PlayerUiState(), online = false))
    }

    @Test fun `erreur de lecture`() {
        assertTrue(playbackNotice(stalled.copy(errorCode = PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED), online = true)!!.contains("réessayer"))
        assertEquals("Ce morceau ne peut pas être lu", playbackNotice(stalled.copy(errorCode = PlaybackException.ERROR_CODE_DECODING_FAILED), online = true))
    }
}
