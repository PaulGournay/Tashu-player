package com.tashu.player.ui.nowplaying

import android.content.Context
import android.graphics.Movie
import android.graphics.Paint
import android.graphics.drawable.Animatable
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.tashu.player.domain.model.DancerSpec
import com.tashu.player.playback.dsp.MusicPulse
import com.tashu.player.ui.theme.LocalMusicPulse
import com.tashu.player.ui.theme.WhileStarted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.math.floor
import kotlin.math.roundToLong

/**
 * Danseurs posés sur une barre de lecture dont le bas de la piste est à [barBottom] du haut du conteneur :
 * chacun à son bord (gauche / droite), les pieds sur la barre. À appeler dans le [BoxScope] qui contient la barre.
 * [bpm] : tempo du morceau (tag), pour les danseurs qui suivent le temps.
 */
@Composable
fun BoxScope.Dancers(specs: List<DancerSpec>, playing: Boolean, barBottom: Dp, bpm: Float? = null) {
    specs.forEach { d -> key(d.url) {
        val size = d.sizeDp.dp
        val modifier = Modifier
            .align(if (d.rightSide) Alignment.TopEnd else Alignment.TopStart)
            .padding(start = if (d.rightSide) 0.dp else d.edgeDp.dp, end = if (d.rightSide) d.edgeDp.dp else 0.dp)
            .offset(y = barBottom - size * d.feet)
            .size(size)
        if (d.hitsMs.isNotEmpty() && d.loopMs > 0) BeatDancer(d, playing, bpm, modifier)
        else DancerGif(url = d.url, playing = playing, pixelated = d.pixelated, modifier = modifier)
    } }
}

/**
 * Petit GIF qui danse au-dessus de la barre de lecture. Il ne bouge que pendant la lecture : en pause il se fige.
 * GIF intégré à l'appli, ou lien perso téléchargé une fois puis gardé dans le cache disque de Coil.
 * [pixelated] : agrandi sans lissage, pour les GIF en pixel art.
 */
@Composable
fun DancerGif(url: String, playing: Boolean, pixelated: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val painter = rememberAsyncImagePainter(
        model = remember(url) { ImageRequest.Builder(context).data(url).crossfade(false).build() },
        filterQuality = if (pixelated) FilterQuality.None else FilterQuality.Low,
    )
    val state = painter.state
    LaunchedEffect(state, playing) {
        val anim = (state as? AsyncImagePainter.State.Success)?.result?.drawable as? Animatable ?: return@LaunchedEffect
        if (playing) anim.start() else anim.stop()
    }
    Image(painter, contentDescription = null, contentScale = ContentScale.Fit, modifier = modifier)
}

/**
 * GIF qui danse sur le temps. Une « horloge de temps » avance au tempo du morceau ([bpm] du tag, ramené entre
 * 0,55× et 1,6× la vitesse d'origine du GIF ; sans tag : vitesse d'origine). Chaque temps fait passer le GIF d'un
 * mouvement au suivant ([DancerSpec.hitsMs]). À chaque coup de basse entendu ([MusicPulse], calé sur le son
 * réellement joué), l'horloge est recalée d'un quart de son écart au temps le plus proche : le mouvement retombe
 * sur le temps en une ou deux mesures, puis y reste.
 * Le GIF est lu avec [Movie], qui permet d'afficher l'image de n'importe quel instant de la boucle.
 */
@Composable
private fun BeatDancer(spec: DancerSpec, playing: Boolean, bpm: Float?, modifier: Modifier) {
    val context = LocalContext.current
    val pulse = LocalMusicPulse.current
    val movie by produceState<Movie?>(null, spec.url) {
        value = withContext(Dispatchers.IO) { runCatching { loadGif(context, spec.url) }.getOrNull() }
    }
    val hits = spec.hitsMs
    val nativeRate = hits.size * 1000.0 / spec.loopMs // mouvements par seconde du GIF tel quel
    val rate by rememberUpdatedState(beatRate(bpm, nativeRate))
    val isPlaying by rememberUpdatedState(playing)
    val phase = remember { DoubleArray(1) } // en temps (1.0 = un mouvement)
    var frame by remember { mutableLongStateOf(0L) }

    // La pulsation n'est calculée que pendant la lecture, danseur à l'écran.
    if (playing) WhileStarted(pulse) { on -> if (on) pulse.acquire() else pulse.release() }

    LaunchedEffect(pulse) {
        var last = 0L
        var prevLevel = 0f
        var avg = 0f
        var lastOnset = 0L
        while (true) {
            withFrameMillis { t ->
                if (isPlaying && last != 0L) {
                    phase[0] += rate * (t - last) / 1000.0
                    // Coup de basse : montée nette de la pulsation au-dessus de sa moyenne récente.
                    val level = pulse.level(SystemClock.uptimeMillis())
                    avg += (level - avg) * 0.05f
                    if (level > avg + 0.2f && level - prevLevel > 0.08f && t - lastOnset > 180) {
                        lastOnset = t
                        val err = phase[0] - Math.round(phase[0])
                        phase[0] -= 0.25 * err
                    }
                    prevLevel = level
                }
                last = if (isPlaying) t else 0L
                if (isPlaying || frame == 0L) frame = t
            }
            // En pause : image figée, on vérifie seulement de temps en temps si la lecture reprend.
            if (!isPlaying) delay(150)
        }
    }

    val paint = remember(spec.pixelated) { Paint().apply { isFilterBitmap = !spec.pixelated; isAntiAlias = !spec.pixelated } }
    Canvas(modifier) {
        val m = movie ?: return@Canvas
        if (frame < 0L) return@Canvas // lecture de [frame] : redessin à chaque image
        m.setTime(gifTimeAt(phase[0], hits, spec.loopMs).toInt())
        // Comme ContentScale.Fit : ratio conservé, calé en bas (les pieds sur la barre) et centré.
        val s = minOf(size.width / m.width().coerceAtLeast(1), size.height / m.height().coerceAtLeast(1))
        drawIntoCanvas { c ->
            val nc = c.nativeCanvas
            nc.save()
            nc.translate((size.width - m.width() * s) / 2f, size.height - m.height() * s)
            if (spec.mirrored) { nc.translate(m.width() * s, 0f); nc.scale(-s, s) } else nc.scale(s, s)
            m.draw(nc, 0f, 0f, paint)
            nc.restore()
        }
    }
}

/** Mouvements par seconde : un par temps, ramené près de la vitesse d'origine du GIF (sinon un par demi-temps / deux temps). */
internal fun beatRate(bpm: Float?, nativeRate: Double): Double {
    if (bpm == null || !bpm.isFinite() || bpm !in 20f..400f) return nativeRate
    var r = bpm / 60.0
    while (r / nativeRate < 0.55) r *= 2
    while (r / nativeRate > 1.6) r /= 2
    return r
}

/** Instant du GIF pour une phase donnée : interpolation entre le mouvement en cours et le suivant. */
internal fun gifTimeAt(phase: Double, hits: List<Int>, loopMs: Int): Long {
    val n = hits.size
    val beat = floor(phase)
    val frac = phase - beat
    val i = Math.floorMod(beat.toLong(), n.toLong()).toInt()
    val t0 = hits[i].toDouble()
    val t1 = if (i + 1 < n) hits[i + 1].toDouble() else hits[0] + loopMs.toDouble()
    return Math.floorMod((t0 + frac * (t1 - t0)).roundToLong(), loopMs.toLong())
}

/**
 * Octets du GIF : depuis les assets de l'appli (`file:///android_asset/…`), sinon téléchargé une fois dans le cache.
 * Un téléchargement raté ou illisible n'est pas gardé : il sera retenté à la prochaine ouverture.
 */
private fun loadGif(context: Context, url: String): Movie? {
    val bytes = if (url.startsWith(ASSET_PREFIX)) {
        context.assets.open(url.removePrefix(ASSET_PREFIX)).use { it.readBytes() }
    } else {
        val dir = File(context.cacheDir, "dancers").apply { mkdirs() }
        val name = MessageDigest.getInstance("SHA-1").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }
        val file = File(dir, "$name.gif")
        if (!file.exists() || file.length() == 0L) {
            val tmp = File.createTempFile(name, ".part", dir)
            val conn = URL(url).openConnection() as HttpURLConnection
            try {
                conn.connectTimeout = 10_000
                conn.readTimeout = 20_000
                if (conn.responseCode !in 200..299) return null
                conn.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it) } }
                if (!tmp.renameTo(file)) return null
            } finally {
                conn.disconnect()
                tmp.delete()
            }
        }
        file.readBytes().also { b -> if (decode(b) == null) file.delete() }
    }
    return decode(bytes)
}

@Suppress("DEPRECATION")
private fun decode(b: ByteArray): Movie? = Movie.decodeByteArray(b, 0, b.size)?.takeIf { it.duration() > 0 && it.width() > 0 }

private const val ASSET_PREFIX = "file:///android_asset/"
