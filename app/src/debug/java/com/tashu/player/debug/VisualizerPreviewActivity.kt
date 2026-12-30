package com.tashu.player.debug

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tashu.player.domain.model.VisualizerStyle
import com.tashu.player.playback.dsp.SpectrumAnalyzer
import com.tashu.player.ui.nowplaying.CoverVisualizer
import com.tashu.player.stems.Stem
import com.tashu.player.stems.StemMix
import com.tashu.player.ui.nowplaying.MiniDisc
import com.tashu.player.ui.nowplaying.StemDisc
import com.tashu.player.ui.nowplaying.Dancers
import com.tashu.player.ui.nowplaying.LyricsPanel
import com.tashu.player.ui.nowplaying.LyricsUi
import com.tashu.player.domain.lyrics.LrcParser
import com.tashu.player.domain.repository.LyricsState
import com.tashu.player.domain.repository.LyricsSource
import com.tashu.player.playback.PlayerUiState
import com.tashu.player.ui.theme.LocalMusicPulse
import com.tashu.player.ui.theme.FlowingArtwork
import com.tashu.player.ui.theme.LocalSpectrumAnalyzer
import com.tashu.player.ui.nowplaying.SeekTrack
import com.tashu.player.ui.nowplaying.LyricMark
import com.tashu.player.domain.model.SeekShape
import com.tashu.player.playback.dsp.MusicPulse
import androidx.compose.runtime.CompositionLocalProvider
import com.tashu.player.domain.model.DancerChoice
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import com.tashu.player.ui.theme.TashuTheme
import kotlinx.coroutines.delay
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Aperçu des visualiseurs sans Drive ni lecture : un beat synthétique à 92 BPM (grosse caisse, caisse claire,
 * charleston à droite, basse, nappe d'accords élargie en stéréo) est poussé en temps réel dans un
 * [SpectrumAnalyzer] à part. Extras : `style` (nom de [VisualizerStyle]), `cover` (chemin d'une image).
 *
 * adb shell am start -n com.tashu.player/.debug.VisualizerPreviewActivity --es style DISC --es cover /sdcard/Download/cover.jpg
 */
class VisualizerPreviewActivity : ComponentActivity() {
    private val analyzer = SpectrumAnalyzer().apply { configure(RATE) }
    @Volatile private var running = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initial = intent.getStringExtra("style")?.let { s -> VisualizerStyle.entries.firstOrNull { it.name == s } } ?: VisualizerStyle.DISC
        val cover = intent.getStringExtra("cover")
        thread(name = "synth", isDaemon = true) { synth() }
        setContent {
            CompositionLocalProvider(LocalMusicPulse provides pulse, LocalSpectrumAnalyzer provides analyzer) { TashuTheme {
                if (intent.getBooleanExtra("bg", false)) {
                    // Fond « Pochette animée » (shader), énergie de musique imposée.
                    FlowingArtwork(cover, intent.getBooleanExtra("dark", true), Modifier.fillMaxSize(), previewEnergy = intent.getFloatExtra("energy", 0.5f))
                    return@TashuTheme
                }
                // Écrans de démarrage sans compte Google : `onboarding` = signin, error, folders ou subfolder.
                intent.getStringExtra("onboarding")?.let { OnboardingPreview(it); return@TashuTheme }
                // Disque des stems, sans son : lumières fixes, tous les gestes.
                if (intent.getBooleanExtra("stems", false)) {
                    var mix by remember { mutableStateOf(StemMix.ALL) }
                    Box(Modifier.fillMaxSize().background(androidx.compose.material3.MaterialTheme.colorScheme.surface).safeDrawingPadding().padding(20.dp)) {
                        StemDisc(
                            mix = mix, meters = { FloatArray(4) { mix.gain(Stem.entries[it]) * 0.7f } }, artworkPath = cover,
                            playing = true, playRequested = true, loading = false, onChange = { mix = it(mix) }, onPlayPause = {},
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    return@TashuTheme
                }
                if (intent.getBooleanExtra("lyrics", false)) {
                    // Panneau de paroles réel sur un LRC enrichi de test (mots minutés, ligne simple, chœurs, pont).
                    val parsed = remember { LrcParser.parse(SAMPLE_LRC, 40_000) }
                    Box(Modifier.fillMaxSize().background(androidx.compose.material3.MaterialTheme.colorScheme.surface).safeDrawingPadding()) {
                        LyricsPanel(
                            ui = LyricsUi(LyricsState.Found(SAMPLE_LRC, LyricsSource.MANUAL, 0), parsed),
                            player = PlayerUiState(connected = true, isPlaying = true, positionMs = intent.getLongExtra("at", 0L), durationMs = 40_000),
                            fontScale = 1f, onlineEnabled = false, fullscreen = false,
                            onSeek = {}, onShift = {}, onSearch = {}, onIgnore = {}, onReset = {}, onToggleOnline = {},
                            onFontScale = {}, onFullscreen = null, modifier = Modifier.fillMaxSize(),
                        )
                    }
                    return@TashuTheme
                }
                var style by remember { mutableStateOf(initial) }
                var line by remember { mutableStateOf<String?>(LINES[0]) }
                LaunchedEffect(Unit) {
                    var i = 0
                    while (true) { delay(2600); i = (i + 1) % LINES.size; line = LINES[i] }
                }
                Column(
                    Modifier.fillMaxSize().background(Color(0xFF101012)).safeDrawingPadding().padding(20.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
                        CoverVisualizer(
                            style = style, artworkPath = cover, analyzer = analyzer, modifier = Modifier.fillMaxSize(),
                            lyricLine = line, title = "Titre du morceau", artist = "Artiste",
                        )
                    }
                    // Danseur posé sur une barre de lecture factice (même placement que dans le lecteur).
                    val dancer = intent.getStringExtra("dancer")?.let { d -> DancerChoice.entries.firstOrNull { it.name == d } }
                    if (dancer != null) {
                        Box(Modifier.fillMaxWidth().padding(top = 40.dp)) {
                            Box(Modifier.fillMaxWidth().padding(top = 12.dp).height(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f))) {
                                Box(Modifier.fillMaxWidth(0.4f).height(4.dp).background(Color.White))
                            }
                            Dancers(dancer.gifs, playing = true, barBottom = 16.dp, bpm = intent.getStringExtra("bpm")?.toFloatOrNull())
                        }
                    }
                    // Les trois formes de la barre de lecture, avec des repères de paroles factices (refrain à 40-55 %).
                    if (intent.getBooleanExtra("seek", false)) {
                        val marks = listOf(0.1f, 0.18f, 0.26f, 0.33f).map { LyricMark(it, 0f) } +
                            listOf(LyricMark(0.4f, 0.47f), LyricMark(0.47f, 0.55f)) + listOf(0.62f, 0.7f, 0.8f).map { LyricMark(it, 0f) }
                        SeekShape.entries.forEach { sh ->
                            SeekTrack(
                                fraction = 0.6f, playing = true, shape = sh, color = Color(0xFFE88AB8), rest = Color.White.copy(alpha = 0.18f),
                                bpm = 92f, marks = marks, modifier = Modifier.padding(top = 18.dp),
                            )
                        }
                    }
                    // Mini lecteur en disque : 84 BPM, 160 BPM, sans BPM (33 tours).
                    Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                        listOf(84f, 160f, null).forEach { b ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                MiniDisc(cover, b, playing = true, modifier = Modifier.size(44.dp))
                                Text(b?.let { "${it.toInt()} BPM" } ?: "sans BPM", fontSize = 11.sp, color = Color.White, modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                    Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VisualizerStyle.entries.forEach { v ->
                            Text(
                                v.label, fontSize = 13.sp, color = if (v == style) Color.Black else Color.White,
                                modifier = Modifier.clip(CircleShape)
                                    .background(if (v == style) Color.White else Color.White.copy(alpha = 0.1f))
                                    .clickable { style = v }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            } }
        }
    }

    private val pulse = MusicPulse()

    override fun onDestroy() {
        running = false
        super.onDestroy()
    }

    /** Synthèse en temps réel : autant d'échantillons que de temps écoulé, poussés toutes les ~10 ms. */
    private fun synth() {
        val rnd = Random(7)
        val beatLen = 60.0 / 92.0
        val chords = arrayOf(doubleArrayOf(220.0, 261.6, 329.6), doubleArrayOf(196.0, 246.9, 293.7), doubleArrayOf(174.6, 220.0, 261.6), doubleArrayOf(196.0, 233.1, 293.7))
        val bassNotes = doubleArrayOf(55.0, 49.0, 43.65, 49.0)
        var n = 0L
        var kickPhase = 0.0
        var lastNoise = 0f
        val start = SystemClock.elapsedRealtime()
        while (running) {
            val target = (SystemClock.elapsedRealtime() - start) * RATE / 1000
            while (n < target) {
                val t = n.toDouble() / RATE
                val beatPos = t / beatLen
                val inBeat = (beatPos - beatPos.toLong()) * beatLen
                val beatIdx = beatPos.toLong()
                val bar = ((beatIdx / 4) % 4).toInt()
                // Grosse caisse sur chaque temps (+ une croche en plus au 3e temps), hauteur qui chute.
                var kick = 0.0
                val kt = if (beatIdx % 4 == 2L && inBeat > beatLen / 2) inBeat - beatLen / 2 else inBeat
                if (kt < 0.35) {
                    val f = 48 + 90 * exp(-kt * 35)
                    kickPhase += 2 * PI * f / RATE
                    kick = sin(kickPhase) * exp(-kt * 9) * 0.9
                }
                // Caisse claire sur les temps 2 et 4.
                val noise = rnd.nextFloat() * 2 - 1
                var snare = 0.0
                if (beatIdx % 2 == 1L && inBeat < 0.25) snare = (noise * 0.6 + sin(2 * PI * 190 * inBeat) * 0.4) * exp(-inBeat * 18) * 0.55
                // Charleston en croches (bruit filtré passe-haut), à droite.
                val eighth = (inBeat % (beatLen / 2))
                val hat = (noise - lastNoise) * exp(-eighth * 60) * 0.22
                lastNoise = noise
                // Basse et nappe.
                val bass = sin(2 * PI * bassNotes[bar] * t) * 0.28 * (0.6 + 0.4 * exp(-inBeat * 3))
                val ch = chords[bar]
                var padL = 0.0
                var padR = 0.0
                for (f in ch) {
                    padL += sin(2 * PI * f * t) + 0.3 * sin(2 * PI * f * 2 * t)
                    padR += sin(2 * PI * f * 1.004 * t + 1.3) + 0.3 * sin(2 * PI * f * 2.01 * t)
                }
                val swell = 0.05 * (0.7 + 0.3 * sin(2 * PI * t * 0.25))
                val left = (kick * 0.6 + snare + bass * 0.6 + padL * swell * 2.5 + hat * 0.3).toFloat().coerceIn(-1f, 1f)
                val right = (kick * 0.6 + snare * 0.7 + bass * 0.6 + padR * swell * 2.5 + hat).toFloat().coerceIn(-1f, 1f)
                if (analyzer.active) {
                    analyzer.push((left + right) / 2f)
                    analyzer.pushStereo(left, right)
                }
                n++
            }
            Thread.sleep(10)
        }
    }

    private companion object {
        const val RATE = 44_100
        val SAMPLE_LRC = """
[00:00.50]<00:00.50>Dans <00:00.90>la <00:01.10>nuit <00:01.60>je <00:01.80>roule <00:02.40>sans <00:02.70>m'arrêter
[00:04.00]<00:04.00>Les <00:04.30>phares <00:04.80>dessinent <00:05.60>la <00:05.80>route <00:06.40>(yeah, <00:06.80>yeah)
[00:08.00]Une ligne sans mots minutés, (oh oh) suivie mot à mot par estimation
[00:20.00]<00:20.00>Après <00:20.50>le <00:20.70>pont, <00:21.40>on <00:21.60>repart <00:22.30>encore
[00:24.00]<00:24.00>Encore <00:25.20>une <00:25.50>fois
[00:27.00]<00:27.00>Encore <00:28.20>une <00:28.50>fois
""".trimIndent()
        val LINES = listOf(
            "J'ai la main trop froide",
            "pour réchauffer ton cœur",
            "On roule toute la nuit sans s'arrêter",
            "Lumières de la ville",
            "Encore une fois",
        )
    }
}
