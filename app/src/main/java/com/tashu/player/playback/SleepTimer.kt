package com.tashu.player.playback

import android.os.SystemClock
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Arrêt programmé : à [atElapsedMs] (horloge elapsedRealtime), ou à la fin du morceau quand elle est nulle. */
data class SleepState(val atElapsedMs: Long?)

/** Minuteur de sommeil : met la lecture en pause après un délai ou à la fin du morceau en cours. Main thread. */
class SleepTimer(private val player: ExoPlayer, private val scope: CoroutineScope, private val onChange: (SleepState?) -> Unit) : Player.Listener {
    private var timer: Job? = null
    private var active = false

    fun start() = player.addListener(this)

    fun stop() {
        timer?.cancel()
        player.removeListener(this)
    }

    fun after(minutes: Int) {
        clear()
        val at = SystemClock.elapsedRealtime() + minutes * 60_000L
        active = true
        timer = scope.launch {
            delay(minutes * 60_000L)
            player.pause()
            clear()
        }
        onChange(SleepState(at))
    }

    fun atEndOfTrack() {
        clear()
        active = true
        player.pauseAtEndOfMediaItems = true
        onChange(SleepState(null))
    }

    fun clear() {
        timer?.cancel()
        timer = null
        player.pauseAtEndOfMediaItems = false
        if (active) { active = false; onChange(null) }
    }

    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) clear()
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        // Dernier morceau de la file : elle s'arrête d'elle-même.
        if (playbackState == Player.STATE_ENDED && player.pauseAtEndOfMediaItems) clear()
    }
}
