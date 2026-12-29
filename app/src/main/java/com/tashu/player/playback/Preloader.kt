package com.tashu.player.playback

import com.tashu.player.stems.sourceId
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import com.tashu.player.local.isLocalId
import com.tashu.player.playback.cache.OfflineManager

/** Morceaux Drive seulement. Précharge le morceau en cours puis les [AHEAD] suivants dans l'ordre réel de lecture ; [wifiOnly] sur réseau limité : le suivant seul. Main thread. */
class Preloader(context: Context, private val player: Player, private val offline: OfflineManager) : Player.Listener {

    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private var network: Network? = null
    private var unmetered = false

    var wifiOnly = false
        set(value) { field = value; update() }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(net: Network, caps: NetworkCapabilities) =
            setNetwork(net, caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED))
        override fun onLost(net: Network) { if (net == network) setNetwork(null, false) }
    }

    fun start() {
        player.addListener(this)
        connectivity.registerDefaultNetworkCallback(networkCallback, Handler(Looper.getMainLooper()))
    }

    fun stop() {
        player.removeListener(this)
        connectivity.unregisterNetworkCallback(networkCallback)
        offline.preload(emptyList())
    }

    override fun onEvents(player: Player, events: Player.Events) {
        if (events.containsAny(
                Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_TIMELINE_CHANGED,
                Player.EVENT_REPEAT_MODE_CHANGED, Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
            )
        ) update()
    }

    private fun setNetwork(net: Network?, unmetered: Boolean) {
        if (net == network && unmetered == this.unmetered) return
        network = net
        this.unmetered = unmetered
        update()
    }

    private fun update() {
        val ids = if (player.mediaItemCount == 0) emptyList() else upcoming(
            player.currentTimeline, player.currentMediaItemIndex, player.repeatMode, player.shuffleModeEnabled, 1 + AHEAD,
        ).mapNotNull { player.getMediaItemAt(it).sourceId() }.filterNot(::isLocalId)
        offline.preload(
            when {
                network == null -> emptyList()
                wifiOnly && !unmetered -> ids.drop(1).take(1)
                else -> ids
            }
        )
    }

    companion object {
        private const val AHEAD = 3

        /** [current] puis les morceaux qui joueront ensuite, sans doublon, [count] au plus (répéter un morceau : lui seul). */
        fun upcoming(timeline: Timeline, current: Int, repeatMode: Int, shuffle: Boolean, count: Int): List<Int> =
            generateSequence(current) { i -> timeline.getNextWindowIndex(i, repeatMode, shuffle).takeIf { it != C.INDEX_UNSET } }
                .take(count)
                .distinct()
                .toList()
    }
}
