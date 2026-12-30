package com.tashu.player.playback

import com.tashu.player.stems.StemAudioRenderer
import com.tashu.player.stems.StemBufferSize
import com.tashu.player.stems.StemController
import com.tashu.player.stems.StemLibrary
import com.tashu.player.stems.StemMixAudioProcessor
import com.tashu.player.stems.StemPlayer
import com.tashu.player.stems.playsStems
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioDeviceInfo
import android.os.Bundle
import android.os.Handler
import android.view.KeyEvent
import androidx.core.content.IntentCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.Util
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.common.PlaybackException
import com.tashu.player.local.isLocalId
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.ListenableFuture
import com.tashu.player.data.db.MusicDatabase
import com.tashu.player.domain.repository.LibraryRepository
import com.tashu.player.domain.repository.SettingsRepository
import com.tashu.player.playback.cache.OfflineManager
import com.tashu.player.playback.cache.PlaybackFactory
import com.tashu.player.playback.dsp.AudioEffectsController
import com.tashu.player.playback.dsp.MusicPulse
import com.tashu.player.playback.dsp.ParametricEqAudioProcessor
import com.tashu.player.playback.dsp.PulseAudioSink
import com.tashu.player.playback.dsp.SpectrumAnalyzer
import com.tashu.player.playback.dsp.SpectrumTapAudioProcessor
import com.tashu.player.ui.MainActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.guava.future
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import javax.inject.Inject

/**
 * Service de lecture : ExoPlayer + MediaLibrarySession (notification média, écran verrouillé,
 * Bluetooth, Android Auto, Wear OS).
 *
 *  - **Gapless** : une seule playlist ExoPlayer ; les délais encodeur (LAME/iTunSMPB, FLAC, Opus
 *    pre-skip) sont retirés nativement, aucune ré-préparation entre pistes.
 *  - **ReplayGain / GEQ / limiteur** : [AudioEffectsController] (DynamicsProcessing sur la session).
 *  - **PEQ 10 bandes** : [ParametricEqAudioProcessor] dans le DefaultAudioSink.
 *  - **Streaming Drive** : DataSource `gdrive://` → cache hors-ligne → cache LRU → Drive (Bearer + Range).
 *  - **Préchargement** du morceau en cours et des 3 suivants ([Preloader]), **files multiples**, **crossfade intelligent**, **DAC USB**.
 */
@AndroidEntryPoint
class MusicPlaybackService : MediaLibraryService() {

    @Inject @PlaybackFactory lateinit var dataSourceFactory: DataSource.Factory
    @Inject lateinit var library: LibraryRepository
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var offline: OfflineManager
    @Inject lateinit var db: MusicDatabase
    @Inject lateinit var json: Json
    @Inject lateinit var spectrum: SpectrumAnalyzer
    @Inject lateinit var pulse: MusicPulse
    @Inject lateinit var network: NetworkStatus
    @Inject lateinit var stems: StemPlayer
    @Inject lateinit var stemLibrary: StemLibrary

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var player: ExoPlayer
    private lateinit var session: MediaLibrarySession
    private lateinit var effects: AudioEffectsController
    private lateinit var crossfade: CrossfadeController
    private lateinit var queues: QueueManager
    private lateinit var usbRouter: UsbDacRouter
    private lateinit var listens: ListenTracker
    private lateinit var radio: AlbumRadio
    private lateinit var preloader: Preloader
    private lateinit var sleep: SleepTimer
    private lateinit var stemController: StemController
    private var headsetPresses = 0
    private var headsetAction: Job? = null
    private val peq = ParametricEqAudioProcessor()
    private val audioInfo = Bundle()

    override fun onCreate() {
        super.onCreate()

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): AudioSink =
                PulseAudioSink(
                    DefaultAudioSink.Builder(context)
                        .setAudioProcessors(arrayOf<AudioProcessor>(StemMixAudioProcessor(stems), peq, SpectrumTapAudioProcessor(spectrum, pulse)))
                        .setAudioTrackBufferSizeProvider(StemBufferSize(stems))
                        .setEnableFloatOutput(enableFloatOutput)
                        .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                        .build(),
                    pulse,
                )

            override fun buildAudioRenderers(
                context: Context, extensionRendererMode: Int, mediaCodecSelector: MediaCodecSelector, enableDecoderFallback: Boolean,
                audioSink: AudioSink, eventHandler: Handler, eventListener: AudioRendererEventListener, out: ArrayList<Renderer>,
            ) {
                super.buildAudioRenderers(context, extensionRendererMode, mediaCodecSelector, enableDecoderFallback, audioSink, eventHandler, eventListener, out)
                val i = out.indexOfFirst { it is MediaCodecAudioRenderer }
                out[i] = StemAudioRenderer(context, codecAdapterFactory, mediaCodecSelector, enableDecoderFallback, eventHandler, eventListener, audioSink, stems)
            }
        }
            // Utilise les décodeurs d'extension (FFmpeg : ALAC, etc.) s'ils sont présents dans l'APK.
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)

        // Tampons plus généreux qu'en vidéo : réseau mobile + fichiers lossless volumineux.
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(30_000, 120_000, 2_500, 5_000)
            .build()

        // file:// (musique du téléphone) est lu directement ; gdrive:// passe par la pile de caches de Drive.
        player = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(this, dataSourceFactory)).setLoadErrorHandlingPolicy(NetworkResumePolicy(network)))
            .setLoadControl(loadControl)
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            // Le fil de lecture ne se réveille que quand le décodeur ou la sortie audio en ont besoin
            // (au lieu de toutes les 10 ms) : beaucoup moins de CPU pour de l'audio seul, écran éteint compris.
            .experimentalSetDynamicSchedulingEnabled(true)
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(30_000)
            .build()

        // Session audio fixe → DynamicsProcessing attaché une seule fois.
        val audioSessionId = Util.generateAudioSessionIdV21(this)
        player.audioSessionId = audioSessionId
        effects = AudioEffectsController(peq).apply { attach(audioSessionId) }

        crossfade = CrossfadeController(player, scope).apply { start() }
        queues = QueueManager(player, db.queueDao(), library, json)
        usbRouter = UsbDacRouter(this, player) { publishOutputDevice(it) }.apply { start() }
        listens = ListenTracker(player, db.playHistoryDao(), scope).apply { start() }
        radio = AlbumRadio(player, db.trackDao(), db.playHistoryDao(), library, scope).apply { start() }
        preloader = Preloader(this, player, offline).apply { start() }

        sleep = SleepTimer(player, scope, ::publishSleep).apply { start() }
        stemController = StemController(player, stems, stemLibrary, scope).apply { start() }

        player.addListener(playerListener)
        player.addAnalyticsListener(analyticsListener)

        session = MediaLibrarySession.Builder(this, player, LibraryCallback())
            // Pas de republication de la position toutes les 3 s : les lecteurs (notification, launcher, Auto)
            // la déduisent de l'heure et de la vitesse ; on évite de les réveiller tous pendant la lecture.
            .setPeriodicPositionUpdateEnabled(false)
            .setSessionActivity(
                PendingIntent.getActivity(
                    this, 0, Intent(this, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN_PLAYER, true),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
            )
            .build()

        scope.launch {
            settings.audioSettings.collect { s ->
                effects.update(s)
                crossfade.durationMs = s.crossfadeMs
                usbRouter.enabled = s.preferUsbDac
                radio.enabled = s.continueAfterAlbum
                preloader.wifiOnly = s.preloadWifiOnly
                effects.onTrackChanged(MediaItemMapper.replayGainOf(player.currentMediaItem), isAlbumContext())
            }
        }
        scope.launch { queues.restoreActive(playWhenReady = false) }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        // Sauvegarde synchrone : le scope est annulé juste après.
        runBlocking { withTimeoutOrNull(1_000) { queues.saveCurrent() } }
        listens.stop()
        radio.stop()
        preloader.stop()
        sleep.stop()
        stemController.stop()
        stems.setEnabled(false)
        headsetAction?.cancel()
        crossfade.stop()
        usbRouter.stop()
        effects.release()
        session.release()
        player.release()
        scope.cancel()
        super.onDestroy()
    }

    // ------------------------------------------------------------------ Player events

    private val playerListener = object : Player.Listener {
        private var previous: MediaItem? = null

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            effects.onTrackChanged(MediaItemMapper.replayGainOf(mediaItem), isAlbumContext())
            crossfade.onTransition(previous, mediaItem)
            previous = mediaItem
            scope.launch { queues.saveCurrent() }
        }

        /** Fichier du téléphone supprimé, ou carte SD retirée : morceau suivant au lieu d'un arrêt. */
        override fun onPlayerError(error: PlaybackException) {
            val missing = error.errorCode == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND || error.errorCode == PlaybackException.ERROR_CODE_IO_NO_PERMISSION
            // Stems disparus : StemController revient à l'original.
            if (player.currentMediaItem?.playsStems() == true) return
            val local = player.currentMediaItem?.mediaId?.let(::isLocalId) == true
            if (!local || !missing) return
            // Pas de boucle sans fin : on n'avance que vers un morceau situé plus loin dans la file.
            val next = player.nextMediaItemIndex
            if (next == C.INDEX_UNSET || next <= player.currentMediaItemIndex) return
            player.seekToNextMediaItem()
            player.prepare()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying) scope.launch { queues.saveCurrent() } // position exacte mémorisée
        }
    }

    /** Smart ReplayGain : mode album si la piste voisine appartient au même album. */
    private fun isAlbumContext(): Boolean {
        val cur = MediaItemMapper.albumIdOf(player.currentMediaItem) ?: return false
        val prev = if (player.hasPreviousMediaItem()) MediaItemMapper.albumIdOf(player.getMediaItemAt(player.previousMediaItemIndex)) else null
        val next = if (player.hasNextMediaItem()) MediaItemMapper.albumIdOf(player.getMediaItemAt(player.nextMediaItemIndex)) else null
        return cur == prev || cur == next
    }

    /** Bouton des écouteurs : 1 appui = lecture/pause, 2 = morceau suivant, 3 ou plus = morceau précédent, 400 ms après le dernier appui. */
    private fun onHeadsetPress() {
        headsetPresses++
        headsetAction?.cancel()
        headsetAction = scope.launch {
            delay(HEADSET_TAPS_MS)
            val presses = headsetPresses
            headsetPresses = 0
            when (presses) {
                1 -> if (player.mediaItemCount == 0) queues.restoreActive(playWhenReady = true) else Util.handlePlayPauseButtonAction(player)
                2 -> player.seekToNextMediaItem()
                else -> player.seekToPreviousMediaItem()
            }
        }
    }

    /** Codec / fréquence / profondeur réelles → extras de session → UI "Now Playing". */
    private val analyticsListener = object : AnalyticsListener {
        override fun onAudioInputFormatChanged(
            eventTime: AnalyticsListener.EventTime, format: Format, decoderReuseEvaluation: DecoderReuseEvaluation?,
        ) {
            audioInfo.putString(KEY_MIME, format.sampleMimeType)
            audioInfo.putInt(KEY_SAMPLE_RATE, format.sampleRate)
            audioInfo.putInt(KEY_CHANNELS, format.channelCount)
            audioInfo.putInt(KEY_BITRATE, if (format.bitrate != Format.NO_VALUE) format.bitrate else format.averageBitrate)
            audioInfo.putInt(KEY_PCM_ENCODING, format.pcmEncoding)
            session.setSessionExtras(Bundle(audioInfo))
        }

        override fun onAudioDecoderInitialized(eventTime: AnalyticsListener.EventTime, decoderName: String, initializedTimestampMs: Long, initializationDurationMs: Long) {
            audioInfo.putString(KEY_DECODER, decoderName)
            session.setSessionExtras(Bundle(audioInfo))
        }

        override fun onAudioTrackInitialized(eventTime: AnalyticsListener.EventTime, audioTrackConfig: AudioSink.AudioTrackConfig) {
            audioInfo.putInt(KEY_OUTPUT_SAMPLE_RATE, audioTrackConfig.sampleRate)
            audioInfo.putInt(KEY_OUTPUT_ENCODING, audioTrackConfig.encoding)
            audioInfo.putBoolean(KEY_OFFLOAD, audioTrackConfig.offload)
            session.setSessionExtras(Bundle(audioInfo))
        }
    }

    private fun publishOutputDevice(device: AudioDeviceInfo?) {
        audioInfo.putString(KEY_OUTPUT_DEVICE, device?.productName?.toString())
        audioInfo.putIntArray(KEY_DEVICE_RATES, device?.sampleRates ?: IntArray(0))
        if (::session.isInitialized) session.setSessionExtras(Bundle(audioInfo))
    }

    private fun publishSleep(state: SleepState?) {
        audioInfo.putBoolean(KEY_SLEEP, state != null)
        audioInfo.putLong(KEY_SLEEP_AT, state?.atElapsedMs ?: 0L)
        session.setSessionExtras(Bundle(audioInfo))
    }

    // ------------------------------------------------------------------ Library / Auto

    private inner class LibraryCallback : MediaLibrarySession.Callback {

        override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon()
                .add(SessionCommand(CMD_SWITCH_QUEUE, Bundle.EMPTY))
                .add(SessionCommand(CMD_NEW_QUEUE, Bundle.EMPTY))
                .add(SessionCommand(CMD_ARTIST_RADIO, Bundle.EMPTY))
                .add(SessionCommand(CMD_SLEEP, Bundle.EMPTY))
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session).setAvailableSessionCommands(commands).build()
        }

        override fun onCustomCommand(
            session: MediaSession, controller: MediaSession.ControllerInfo, customCommand: SessionCommand, args: Bundle,
        ): ListenableFuture<SessionResult> = scope.future {
            when (customCommand.customAction) {
                CMD_SWITCH_QUEUE -> queues.switchTo(args.getLong(ARG_QUEUE_ID))
                CMD_ARTIST_RADIO -> radio.playArtist(checkNotNull(args.getString(ARG_NAME)))
                CMD_SLEEP -> when (val minutes = args.getInt(ARG_MINUTES)) {
                    SLEEP_OFF -> sleep.clear()
                    SLEEP_END_OF_TRACK -> sleep.atEndOfTrack()
                    else -> sleep.after(minutes)
                }
                CMD_NEW_QUEUE -> queues.createAndPlay(
                    args.getString(ARG_NAME) ?: "File",
                    args.getStringArrayList(ARG_IDS).orEmpty(),
                    args.getInt(ARG_INDEX),
                )
            }
            SessionResult(SessionResult.RESULT_SUCCESS)
        }

        /** Les contrôleurs envoient des MediaItems sans URI : on les résout depuis Room, en gardant leur origine (album). */
        override fun onAddMediaItems(
            mediaSession: MediaSession, controller: MediaSession.ControllerInfo, mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> = scope.future {
            val byId = library.tracks(mediaItems.map { it.mediaId }).associateBy { it.id }
            mediaItems.mapNotNull { item -> byId[item.mediaId]?.let { MediaItemMapper.toMediaItem(it, MediaItemMapper.originOf(item)) } }.toMutableList()
        }

        /**
         * Écouteurs filaires et Bluetooth à un bouton, transmis par le système (contrôleur « legacy »), comme le fait
         * Media3 pour son propre double appui, qu'on remplace. Les autres sources (notification) gardent l'effet immédiat.
         */
        override fun onMediaButtonEvent(session: MediaSession, controllerInfo: MediaSession.ControllerInfo, intent: Intent): Boolean {
            val key = checkNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_KEY_EVENT, KeyEvent::class.java))
            if (key.keyCode != KeyEvent.KEYCODE_HEADSETHOOK && key.keyCode != KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) return false
            if (controllerInfo.controllerVersion != MediaSession.ControllerInfo.LEGACY_CONTROLLER_VERSION) return false
            if (key.repeatCount == 0) onHeadsetPress()
            return true
        }

        override fun onPlaybackResumption(
            mediaSession: MediaSession, controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> = scope.future {
            queues.restoreActive(playWhenReady = false)
            val items = (0 until player.mediaItemCount).map { player.getMediaItemAt(it) }
            MediaSession.MediaItemsWithStartPosition(items, player.currentMediaItemIndex, player.currentPosition)
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession, browser: MediaSession.ControllerInfo, params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> = scope.future {
            LibraryResult.ofItem(MediaItemMapper.browsable(ROOT, "Tashu", type = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED), params)
        }

        override fun onGetItem(
            session: MediaLibrarySession, browser: MediaSession.ControllerInfo, mediaId: String,
        ): ListenableFuture<LibraryResult<MediaItem>> = scope.future {
            library.track(mediaId)?.let { LibraryResult.ofItem(MediaItemMapper.toMediaItem(it), null) }
                ?: LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE)
        }

        override fun onGetChildren(
            session: MediaLibrarySession, browser: MediaSession.ControllerInfo, parentId: String,
            page: Int, pageSize: Int, params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = scope.future {
            val children: List<MediaItem> = when {
                parentId == ROOT -> listOf(
                    MediaItemMapper.browsable(NODE_ALBUMS, "Albums", type = MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS),
                    MediaItemMapper.browsable(NODE_TRACKS, "Morceaux", type = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED),
                )
                parentId == NODE_ALBUMS -> library.albums().first().map {
                    MediaItemMapper.browsable("$PREFIX_ALBUM${it.id}", it.title, it.artist, it.artworkPath, MediaMetadata.MEDIA_TYPE_ALBUM)
                }
                parentId == NODE_TRACKS -> library.tracks().first().map(MediaItemMapper::toMediaItem)
                parentId.startsWith(PREFIX_ALBUM) ->
                    library.albumTracks(parentId.removePrefix(PREFIX_ALBUM).toLong()).first().map(MediaItemMapper::toMediaItem)
                else -> emptyList()
            }
            val from = (page * pageSize).coerceAtMost(children.size)
            val to = (from + pageSize).coerceAtMost(children.size)
            LibraryResult.ofItemList(ImmutableList.copyOf(children.subList(from, to)), params)
        }
    }

    companion object {
        const val CMD_SWITCH_QUEUE = "tashu.SWITCH_QUEUE"
        const val CMD_NEW_QUEUE = "tashu.NEW_QUEUE"
        const val CMD_ARTIST_RADIO = "tashu.ARTIST_RADIO"
        const val CMD_SLEEP = "tashu.SLEEP"
        const val ARG_MINUTES = "minutes"
        const val SLEEP_OFF = 0
        const val SLEEP_END_OF_TRACK = -1
        const val ARG_QUEUE_ID = "queueId"
        const val ARG_NAME = "name"
        const val ARG_IDS = "ids"
        const val ARG_INDEX = "index"

        const val KEY_SLEEP = "sleep"
        const val KEY_SLEEP_AT = "sleepAt"
        const val KEY_MIME = "mime"
        const val KEY_SAMPLE_RATE = "sampleRate"
        const val KEY_CHANNELS = "channels"
        const val KEY_BITRATE = "bitrate"
        const val KEY_PCM_ENCODING = "pcmEncoding"
        const val KEY_DECODER = "decoder"
        const val KEY_OUTPUT_SAMPLE_RATE = "outSampleRate"
        const val KEY_OUTPUT_ENCODING = "outEncoding"
        const val KEY_OFFLOAD = "offload"
        const val KEY_OUTPUT_DEVICE = "outDevice"
        const val KEY_DEVICE_RATES = "deviceRates"

        private const val ROOT = "root"
        private const val NODE_ALBUMS = "albums"
        private const val NODE_TRACKS = "tracks"
        private const val PREFIX_ALBUM = "album:"
        private const val HEADSET_TAPS_MS = 400L
    }
}
