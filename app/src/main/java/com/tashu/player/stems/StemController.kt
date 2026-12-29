package com.tashu.player.stems

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder
import com.tashu.player.local.isLocalId
import com.tashu.player.local.localUri
import com.tashu.player.playback.Preloader
import com.tashu.player.playback.datasource.GoogleDriveDataSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * Mode stems : le morceau en cours et les suivants passent à leur fichier de stems, à la même position ; tout le reste
 * de la file garde l'original. Le `mediaId` ne change jamais, donc file, paroles, likes et statistiques non plus.
 * Appels sur le main thread.
 */
class StemController(
    private val player: ExoPlayer,
    private val stems: StemPlayer,
    private val library: StemLibrary,
    private val scope: CoroutineScope,
) : Player.Listener {
    private var pending: Job? = null

    fun start() {
        player.addListener(this)
        scope.launch { combine(stems.enabled, library.index) { _, _ -> }.collect { sync() } }
        scope.launch { library.load() }
    }

    fun stop() {
        player.removeListener(this)
        pending?.cancel()
    }

    override fun onEvents(player: Player, events: Player.Events) {
        if (events.containsAny(
                Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_TIMELINE_CHANGED,
                Player.EVENT_REPEAT_MODE_CHANGED, Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
            )
        ) sync()
    }

    override fun onPlayerError(error: PlaybackException) {
        val item = player.currentMediaItem ?: return
        val network = error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
            error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
        if (item.playsStems() && !network) library.forget(checkNotNull(item.sourceId()))
    }

    private fun sync() {
        pending?.cancel()
        // Jamais depuis un rappel du lecteur : la file change ici.
        pending = scope.launch(Dispatchers.Main) {
            val wanted = if (stems.enabled.value) upcomingIds().associateWith { library.stemsOf(it) } else emptyMap()
            val upcoming = upcoming()
            for (i in 0 until player.mediaItemCount) {
                val item = player.getMediaItemAt(i)
                val source = wanted[item.mediaId]?.takeIf { i in upcoming } ?: item.mediaId
                if (item.sourceId() != source) swap(i, item.withSource(source))
            }
        }
    }

    private fun upcoming(): Set<Int> = if (player.mediaItemCount == 0) emptySet() else
        Preloader.upcoming(player.currentTimeline, player.currentMediaItemIndex, player.repeatMode, player.shuffleModeEnabled, 1 + AHEAD).toSet()

    private fun upcomingIds(): Set<String> = upcoming().mapTo(HashSet()) { player.getMediaItemAt(it).mediaId }

    private fun swap(index: Int, item: MediaItem) {
        val order = shuffledOrder()
        if (index == player.currentMediaItemIndex) {
            val position = player.currentPosition
            val failed = player.playerError != null
            player.addMediaItem(index + 1, item)
            player.seekTo(index + 1, position)
            player.removeMediaItem(index)
            if (failed) player.prepare()
        } else {
            player.replaceMediaItem(index, item)
        }
        // ExoPlayer retire une place au hasard pour tout ajout : on remet l'ordre aléatoire déjà tiré.
        player.setShuffleOrder(DefaultShuffleOrder(order, Random.nextLong()))
    }

    private fun shuffledOrder(): IntArray {
        val timeline = player.currentTimeline
        return generateSequence(timeline.getFirstWindowIndex(true).takeIf { it != C.INDEX_UNSET }) { i ->
            timeline.getNextWindowIndex(i, Player.REPEAT_MODE_OFF, true).takeIf { it != C.INDEX_UNSET }
        }.toList().toIntArray()
    }

    private companion object { const val AHEAD = 2 }
}

/** Fichier réellement lu : celui du morceau, ou ses stems. */
fun MediaItem.sourceId(): String? = localConfiguration?.customCacheKey

fun MediaItem.playsStems(): Boolean = sourceId().let { it != null && it != mediaId }

private fun MediaItem.withSource(id: String): MediaItem {
    val uri: Uri = if (isLocalId(id)) localUri(id) else GoogleDriveDataSource.uriFor(id)
    return buildUpon().setUri(uri).setCustomCacheKey(id).build()
}
