package com.tashu.player.stems

import android.content.Context
import android.os.Handler
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import java.nio.ByteBuffer
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Mélange les 8 canaux d'un fichier de stems en stéréo selon [StemPlayer.mix]. Inactif hors du mode stems : un vrai
 * fichier 7.1 passe alors sans être touché.
 */
class StemMixAudioProcessor(private val stems: StemPlayer) : BaseAudioProcessor() {
    private val gains = FloatArray(STEMS)
    private val energy = DoubleArray(STEMS)
    private val frame = FloatArray(CHANNELS)
    private var counted = 0
    private var window = 1
    private var step = 1f

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        val pcm = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT || inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        if (!stems.enabled.value || inputAudioFormat.channelCount != CHANNELS || !pcm) return AudioFormat.NOT_SET
        return AudioFormat(inputAudioFormat.sampleRate, 2, inputAudioFormat.encoding)
    }

    override fun onFlush() {
        window = (inputAudioFormat.sampleRate / METERS_PER_SECOND).coerceAtLeast(1)
        // De 0 à 1 en 15 ms : couper une piste ne claque pas.
        step = 1f / (inputAudioFormat.sampleRate * 0.015f).coerceAtLeast(1f)
        val mix = stems.mix.value
        for (stem in Stem.entries) gains[stem.ordinal] = mix.gain(stem)
        energy.fill(0.0)
        counted = 0
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val pcm16 = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT
        val frames = inputBuffer.remaining() / inputAudioFormat.bytesPerFrame
        if (frames == 0) return
        val out = replaceOutputBuffer(frames * outputAudioFormat.bytesPerFrame)
        val mix = stems.mix.value
        repeat(frames) {
            for (c in 0 until CHANNELS) frame[c] = if (pcm16) inputBuffer.short / 32768f else inputBuffer.float
            var left = 0f
            var right = 0f
            for (s in 0 until STEMS) {
                val target = mix.gain(Stem.entries[s])
                gains[s] += (target - gains[s]).coerceIn(-step, step)
                val l = frame[LEFT[s]] * gains[s]
                val r = frame[RIGHT[s]] * gains[s]
                left += l
                right += r
                energy[s] += (l * l + r * r) / 2.0
            }
            if (pcm16) {
                out.putShort((left * 32768f).coerceIn(-32768f, 32767f).toInt().toShort())
                out.putShort((right * 32768f).coerceIn(-32768f, 32767f).toInt().toShort())
            } else {
                out.putFloat(left)
                out.putFloat(right)
            }
            if (++counted == window) publish()
        }
        out.flip()
    }

    private fun publish() {
        stems.meters = FloatArray(STEMS) { s ->
            val db = 20 * log10(sqrt(energy[s] / counted) + 1e-9)
            ((db + 45) / 38).coerceIn(0.0, 1.0).toFloat()
        }
        energy.fill(0.0)
        counted = 0
    }

    companion object {
        const val CHANNELS = 8
        private const val STEMS = 4
        private const val METERS_PER_SECOND = 40

        /**
         * Canal gauche et droit de chaque piste à la sortie du décodeur. `stems.py` écrit voix, batterie, basse, reste (G, D),
         * mais le décodeur Opus d'Android range tout flux à 8 canaux comme du 7.1 (sortie = entrées 0 2 1 7 5 6 3 4).
         */
        private val LEFT = intArrayOf(0, 1, 7, 5)
        private val RIGHT = intArrayOf(2, 6, 4, 3)
    }
}

/** Mode stems : peu de son d'avance dans la sortie audio, pour que le disque réponde au doigt. Sinon, réglage de Media3. */
class StemBufferSize(private val stems: StemPlayer) : DefaultAudioSink.AudioTrackBufferSizeProvider {
    override fun getBufferSizeInBytes(
        minBufferSizeInBytes: Int, encoding: Int, outputMode: Int, pcmFrameSize: Int, sampleRate: Int, bitrate: Int, maxAudioTrackPlaybackSpeed: Double,
    ): Int {
        if (!stems.enabled.value || outputMode != DefaultAudioSink.OUTPUT_MODE_PCM) return DefaultAudioSink.AudioTrackBufferSizeProvider.DEFAULT
            .getBufferSizeInBytes(minBufferSizeInBytes, encoding, outputMode, pcmFrameSize, sampleRate, bitrate, maxAudioTrackPlaybackSpeed)
        return maxOf(minBufferSizeInBytes, sampleRate * BUFFER_MS / 1000 * pcmFrameSize)
    }

    private companion object { const val BUFFER_MS = 250 }
}

/**
 * Attente du fil de lecture avant de remplir à nouveau la sortie audio. Media3 dort la moitié de (tampon + latence de la
 * sortie) : avec le petit tampon du mode stems et la latence du Bluetooth, le tampon se vidait avant le réveil (coupures).
 */
internal fun stemWakeUs(stems: StemPlayer, media3Us: Long): Long = if (stems.enabled.value) minOf(media3Us, STEM_WAKE_US) else media3Us

private const val STEM_WAKE_US = 20_000L

/** Lecteur audio de Media3, réveillé selon [stemWakeUs]. */
class StemAudioRenderer(
    context: Context, codecs: MediaCodecAdapter.Factory, selector: MediaCodecSelector, decoderFallback: Boolean,
    handler: Handler, listener: AudioRendererEventListener, sink: AudioSink, private val stems: StemPlayer,
) : MediaCodecAudioRenderer(context, codecs, selector, decoderFallback, handler, listener, sink) {
    override fun getDurationToProgressUs(isOnBufferAvailableListenerRegistered: Boolean, positionUs: Long, elapsedRealtimeUs: Long): Long =
        stemWakeUs(stems, super.getDurationToProgressUs(isOnBufferAvailableListenerRegistered, positionUs, elapsedRealtimeUs))
}
