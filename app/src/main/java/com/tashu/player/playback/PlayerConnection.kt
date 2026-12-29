package com.tashu.player.playback

import kotlinx.coroutines.flow.first
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.Util
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.tashu.player.domain.model.Track
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

data class AudioInfo(
    val codec: String? = null,
    val sampleRateHz: Int? = null,
    val bitDepth: Int? = null,
    val channels: Int? = null,
    val bitrateKbps: Int? = null,
    val decoder: String? = null,
    val outputSampleRateHz: Int? = null,
    val outputDevice: String? = null,
)

data class PlayerUiState(
    val connected: Boolean = false,
    val mediaId: String? = null,
    val metadata: MediaMetadata = MediaMetadata.EMPTY,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val audio: AudioInfo = AudioInfo(),
    val queue: List<MediaItem> = emptyList(),
    val queueIndex: Int = 0,
    /** Sens du dernier changement de morceau : 1 = suivant, -1 = précédent. */
    val direction: Int = 1,
    /** Lecture demandée, même si elle attend le réseau : c'est elle que montre le bouton lecture/pause. */
    val playRequested: Boolean = false,
    /** Code Media3 de l'erreur qui a arrêté la lecture. */
    val errorCode: Int? = null,
    val sleep: SleepState? = null,
)

/** Pont UI ↔ [MusicPlaybackService] via `MediaController` (même API que Auto/Wear/Bluetooth). */
@Singleton
class PlayerConnection @Inject constructor(@ApplicationContext private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controller: MediaController? = null
    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state

    /** Sens du changement de morceau demandé ; sans demande (fin du morceau), on avance. */
    private var pendingDirection = 1

    fun connect() {
        if (controller != null) return
        scope.launch {
            val token = SessionToken(context, ComponentName(context, MusicPlaybackService::class.java))
            val c = MediaController.Builder(context, token)
                .setListener(object : MediaController.Listener {
                    override fun onExtrasChanged(controller: MediaController, extras: Bundle) = publishExtras(extras)
                })
                .buildAsync().await()
            controller = c
            c.addListener(object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) {
                    snapshot(player, events.contains(Player.EVENT_TIMELINE_CHANGED))
                    // « Précédent » a pu seulement revenir au début du morceau : la demande est close dans tous les cas.
                    if (events.containsAny(Player.EVENT_POSITION_DISCONTINUITY, Player.EVENT_MEDIA_ITEM_TRANSITION)) pendingDirection = 1
                }
            })
            publishExtras(c.sessionExtras)
            snapshot(c, queueChanged = true)
            // Position : polling léger, seulement pendant la lecture et quand un écran l'affiche
            // (appli en arrière-plan : plus aucun abonné, la boucle dort jusqu'au retour).
            while (isActive) {
                if (_state.subscriptionCount.value == 0) _state.subscriptionCount.first { it > 0 }
                if (c.isPlaying) _state.update { it.copy(positionMs = c.currentPosition) }
                delay(if (c.isPlaying) 250 else 1000)
            }
        }
    }

    private fun snapshot(p: Player, queueChanged: Boolean) {
        val item = p.currentMediaItem
        val extras = item?.mediaMetadata?.extras
        _state.update { s ->
            s.copy(
                connected = true,
                mediaId = item?.mediaId,
                direction = if (item?.mediaId != s.mediaId) pendingDirection else s.direction,
                metadata = p.mediaMetadata,
                isPlaying = p.isPlaying,
                isBuffering = p.playbackState == Player.STATE_BUFFERING,
                positionMs = p.currentPosition,
                durationMs = p.duration.coerceAtLeast(0),
                shuffle = p.shuffleModeEnabled,
                repeatMode = p.repeatMode,
                queue = if (queueChanged) (0 until p.mediaItemCount).map { p.getMediaItemAt(it) } else s.queue,
                queueIndex = p.currentMediaItemIndex,
                playRequested = !Util.shouldShowPlayButton(p),
                errorCode = p.playerError?.errorCode,
                // Valeurs indexées (Room) en attendant le format réel remonté par le décodeur.
                audio = s.audio.copy(
                    codec = extras?.getString(MediaItemMapper.EXTRA_CODEC),
                    bitDepth = extras?.getInt(MediaItemMapper.EXTRA_BIT_DEPTH)?.takeIf { it > 0 },
                ),
            )
        }
    }

    private fun publishExtras(e: Bundle) {
        _state.update { s ->
            s.copy(
                sleep = if (e.getBoolean(MusicPlaybackService.KEY_SLEEP)) SleepState(e.getLong(MusicPlaybackService.KEY_SLEEP_AT).takeIf { it > 0 }) else null,
                audio = s.audio.copy(
                    sampleRateHz = e.getInt(MusicPlaybackService.KEY_SAMPLE_RATE).takeIf { it > 0 },
                    channels = e.getInt(MusicPlaybackService.KEY_CHANNELS).takeIf { it > 0 },
                    bitrateKbps = e.getInt(MusicPlaybackService.KEY_BITRATE).takeIf { it > 0 }?.div(1000),
                    decoder = e.getString(MusicPlaybackService.KEY_DECODER),
                    outputSampleRateHz = e.getInt(MusicPlaybackService.KEY_OUTPUT_SAMPLE_RATE).takeIf { it > 0 },
                    outputDevice = e.getString(MusicPlaybackService.KEY_OUTPUT_DEVICE),
                )
            )
        }
    }

    // ---------------- Actions ----------------

    /** [fromAlbum] : la file est l'album lui-même ; à sa fin, la lecture peut continuer sur des morceaux proches. */
    fun play(tracks: List<Track>, startIndex: Int = 0, queueName: String? = null, fromAlbum: Boolean = false) {
        val c = controller ?: return
        if (queueName != null) {
            // Nouvelle file nommée : l'ancienne file reste sauvegardée et rebasculable.
            c.sendCustomCommand(
                SessionCommand(MusicPlaybackService.CMD_NEW_QUEUE, Bundle.EMPTY),
                Bundle().apply {
                    putString(MusicPlaybackService.ARG_NAME, queueName)
                    putStringArrayList(MusicPlaybackService.ARG_IDS, ArrayList(tracks.map { it.id }))
                    putInt(MusicPlaybackService.ARG_INDEX, startIndex)
                },
            )
            return
        }
        c.setMediaItems(tracks.map { MediaItemMapper.toMediaItem(it, QueueOrigin.Album.takeIf { fromAlbum }) }, startIndex, 0)
        c.prepare()
        c.play()
    }

    /** Radio de l'artiste [name] (nom affiché), choisie et rechargée par le service. */
    fun playArtistRadio(name: String) {
        controller?.sendCustomCommand(
            SessionCommand(MusicPlaybackService.CMD_ARTIST_RADIO, Bundle.EMPTY),
            Bundle().apply { putString(MusicPlaybackService.ARG_NAME, name) },
        )
    }

    /** Lecture aléatoire : départ sur un morceau au hasard, mode aléatoire activé. */
    fun playShuffled(tracks: List<Track>, fromAlbum: Boolean = false) {
        val c = controller ?: return
        if (tracks.isEmpty()) return
        c.setMediaItems(tracks.map { MediaItemMapper.toMediaItem(it, QueueOrigin.Album.takeIf { fromAlbum }) }, tracks.indices.random(), 0)
        c.shuffleModeEnabled = true
        c.prepare()
        c.play()
    }

    /** Ajoute à la file : juste après le morceau en cours ([next]) ou à la fin. File vide : lance la lecture. */
    fun enqueue(tracks: List<Track>, next: Boolean) {
        val c = controller ?: return
        if (tracks.isEmpty()) return
        if (c.mediaItemCount == 0) { play(tracks); return }
        val index = if (next) c.currentMediaItemIndex + 1 else c.mediaItemCount
        c.addMediaItems(index, tracks.map(MediaItemMapper::toMediaItem))
    }

    fun removeFromQueue(index: Int) = controller?.let { if (index in 0 until it.mediaItemCount) it.removeMediaItem(index) }

    fun moveInQueue(from: Int, to: Int) = controller?.let {
        if (from != to && from in 0 until it.mediaItemCount && to in 0 until it.mediaItemCount) it.moveMediaItem(from, to)
    }

    fun switchQueue(queueId: Long) {
        controller?.sendCustomCommand(
            SessionCommand(MusicPlaybackService.CMD_SWITCH_QUEUE, Bundle.EMPTY),
            Bundle().apply { putLong(MusicPlaybackService.ARG_QUEUE_ID, queueId) },
        )
    }

    /** Après une erreur (réseau coupé) ou la fin de la file, `play()` seul ne ferait rien : Util recharge ou revient au début. */
    fun togglePlay() { controller?.let(Util::handlePlayPauseButtonAction) }

    /** Minuteur de sommeil : minutes, SLEEP_END_OF_TRACK ou SLEEP_OFF. */
    fun setSleep(minutes: Int) {
        controller?.sendCustomCommand(SessionCommand(MusicPlaybackService.CMD_SLEEP, Bundle.EMPTY), Bundle().apply { putInt(MusicPlaybackService.ARG_MINUTES, minutes) })
    }

    fun next() = controller?.let { pendingDirection = 1; it.seekToNext() }
    fun previous() = controller?.let { pendingDirection = -1; it.seekToPrevious() }
    /** Morceau précédent même au milieu du morceau ([previous] revient au début après 3 s). */
    fun previousTrack() = controller?.let { pendingDirection = -1; it.seekToPreviousMediaItem() }
    fun hasNext() = controller?.hasNextMediaItem() == true
    fun hasPrevious() = controller?.hasPreviousMediaItem() == true
    fun seekTo(ms: Long) = controller?.seekTo(ms)
    fun skipTo(index: Int) = controller?.let { pendingDirection = if (index < it.currentMediaItemIndex) -1 else 1; it.seekTo(index, 0) }
    fun toggleShuffle() = controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    fun cycleRepeat() = controller?.let {
        it.repeatMode = when (it.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }
}
