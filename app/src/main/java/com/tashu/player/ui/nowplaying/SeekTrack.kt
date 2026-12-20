package com.tashu.player.ui.nowplaying

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.tashu.player.domain.lyrics.ParsedLyrics
import com.tashu.player.domain.model.SeekShape
import com.tashu.player.ui.theme.LocalMusicPulse
import com.tashu.player.ui.theme.LocalSpectrumAnalyzer
import com.tashu.player.ui.theme.WhileStarted
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** Repère de paroles sur la barre : début de ligne (fraction du morceau) ; [refrainEnd] > 0 pour une ligne qui revient. */
data class LyricMark(val at: Float, val refrainEnd: Float)

/**
 * Repères tirés des paroles synchronisées : un par ligne ; les lignes dont le texte revient au moins deux fois
 * (refrain, gimmick) sont marquées jusqu'à la ligne suivante.
 */
fun lyricMarks(lyrics: ParsedLyrics?, durationMs: Long): List<LyricMark> {
    if (lyrics == null || !lyrics.synced || durationMs <= 0) return emptyList()
    val lines = lyrics.lines.filter { it.timeMs != null && it.text.isNotBlank() }
    fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }
    val counts = lines.groupingBy { norm(it.text) }.eachCount()
    return lines.mapIndexed { i, l ->
        val at = (l.timeMs!!.toFloat() / durationMs).coerceIn(0f, 1f)
        val next = lines.getOrNull(i + 1)?.timeMs?.let { it.toFloat() / durationMs } ?: min(1f, at + 0.03f)
        LyricMark(at, if ((counts[norm(l.text)] ?: 0) >= 2) next.coerceIn(at, 1f) else 0f)
    }
}

/**
 * Piste de la barre de lecture, dessinée selon la forme choisie dans Personnalisation :
 *  - **Ligne** : trait plein jusqu'à la position ;
 *  - **Vague** : façon Pixel, la partie écoutée ondule ; une crête passe à chaque temps (BPM du tag, sinon 1 par
 *    seconde), l'amplitude monte avec les basses ([com.tashu.player.playback.dsp.MusicPulse]) et retombe en pause ;
 *  - **Spectre** : la partie écoutée devient un petit égaliseur qui bouge avec le son.
 * [marks] : repères des paroles (traits fins, refrains soulignés).
 */
@Composable
fun SeekTrack(
    fraction: Float,
    playing: Boolean,
    shape: SeekShape,
    color: Color,
    rest: Color,
    bpm: Float?,
    marks: List<LyricMark>,
    modifier: Modifier = Modifier,
) {
    val pulse = LocalMusicPulse.current
    val animated = playing && shape == SeekShape.WAVE
    // Amplitude de la vague : monte au démarrage, retombe à plat en pause.
    val amp by animateFloatAsState(if (playing) 1f else 0f, tween(if (playing) 500 else 700), label = "seekWave")
    val beatsPerSec by rememberUpdatedState(((bpm?.takeIf { it.isFinite() && it in 30f..300f }) ?: 60f) / 60f)
    val phase = remember { FloatArray(2) } // phase de la vague (en temps), niveau des basses lissé
    var frame by remember { mutableLongStateOf(0L) }

    if (shape == SeekShape.WAVE && playing) WhileStarted(pulse) { on -> if (on) pulse.acquire() else pulse.release() }
    // L'analyse du spectre ne tourne que pendant la lecture (en pause, les barres retombent et restent à plat).
    val spectrum = if (shape == SeekShape.SPECTRUM && playing) rememberSpectrumState(LocalSpectrumAnalyzer.current) else null

    LaunchedEffect(animated) {
        if (!animated) return@LaunchedEffect
        var last = 0L
        while (true) withFrameMillis { t ->
            if (last != 0L) phase[0] = (phase[0] + beatsPerSec * (t - last) / 1000f) % 1000f
            last = t
            val level = pulse.level(SystemClock.uptimeMillis())
            phase[1] += (level - phase[1]) * (if (level > phase[1]) 0.5f else 0.08f)
            frame = t
        }
    }

    Canvas(modifier.fillMaxWidth().height(24.dp)) {
        if (frame < 0L || spectrum?.timeMs == -1L) return@Canvas // lecture : redessin à chaque image
        val cy = size.height / 2f
        val w = size.width
        val x = (if (fraction.isNaN()) 0f else fraction.coerceIn(0f, 1f)) * w
        val stroke = 4.dp.toPx()

        // Refrains soulignés, sous la piste.
        marks.forEach { m ->
            if (m.refrainEnd > m.at) {
                drawRoundRect(
                    color.copy(alpha = 0.22f), Offset(m.at * w, cy - 6.dp.toPx()), Size((m.refrainEnd - m.at) * w, 12.dp.toPx()),
                    CornerRadius(6.dp.toPx()),
                )
            }
        }
        // Reste du morceau : trait fin et discret.
        drawLine(rest, Offset(x, cy), Offset(w, cy), stroke, cap = StrokeCap.Round)

        when (shape) {
            SeekShape.LINE -> if (x > 0f) drawLine(color, Offset(0f, cy), Offset(x, cy), stroke, cap = StrokeCap.Round)
            SeekShape.WAVE -> drawWave(x, cy, color, stroke, amp, phase[0], phase[1])
            SeekShape.SPECTRUM -> drawSpectrumBars(x, cy, color, spectrum)
        }

        // Débuts de ligne des paroles.
        val tick = 1.5.dp.toPx()
        marks.forEach { m ->
            val mx = m.at * w
            drawLine(
                (if (mx <= x) Color.White else color).copy(alpha = if (m.refrainEnd > m.at) 0.9f else 0.45f),
                Offset(mx, cy - 4.dp.toPx()), Offset(mx, cy + 4.dp.toPx()), tick, cap = StrokeCap.Round,
            )
        }
    }
}

/** Vague façon Pixel : longueur d'onde fixe, crêtes qui défilent au tempo, amplitude qui s'éteint près du curseur. */
private fun DrawScope.drawWave(x: Float, cy: Float, color: Color, stroke: Float, amp: Float, phase: Float, bass: Float) {
    if (x <= 0f) return
    val wavelength = 28.dp.toPx()
    val a = (2.5.dp.toPx() + 3.dp.toPx() * bass.coerceIn(0f, 1f)) * amp
    val fade = 14.dp.toPx()
    val path = Path()
    var px = 0f
    val step = 2f
    while (px <= x) {
        val taper = min(1f, (x - px) / fade) * min(1f, px / fade + 0.3f)
        val y = cy + a * taper * sin((2 * PI * (px / wavelength - phase)).toFloat())
        if (px == 0f) path.moveTo(px, y) else path.lineTo(px, y)
        px += step
    }
    path.lineTo(x, cy)
    drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round))
}

/** Partie écoutée en petit égaliseur : barres arrondies, hauteur selon les bandes de fréquence (graves à gauche). */
private fun DrawScope.drawSpectrumBars(x: Float, cy: Float, color: Color, spectrum: SpectrumState?) {
    if (x <= 0f) return
    val gap = 2.dp.toPx()
    val barW = 3.dp.toPx()
    val n = max(1, ((x + gap) / (barW + gap)).toInt())
    val levels = spectrum?.level
    for (i in 0 until n) {
        val v = levels?.takeIf { it.isNotEmpty() }?.let { it[(i * it.size / n).coerceIn(0, it.size - 1)] }?.coerceIn(0f, 1f) ?: 0f
        val h = 4.dp.toPx() + 14.dp.toPx() * v.pow(1.3f)
        val bx = i * (barW + gap)
        drawRoundRect(color, Offset(bx, cy - h / 2f), Size(barW, h), CornerRadius(barW / 2f))
    }
}

/** Couleur lisible sur le fond : assombrie sur fond clair, éclaircie sur fond sombre. */
fun readableOn(c: Color, darkBackground: Boolean): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(c.toArgb(), hsv)
    hsv[1] = max(hsv[1], 0.45f)
    hsv[2] = if (darkBackground) max(hsv[2], 0.8f) else min(hsv[2], 0.55f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}
