package com.tashu.player.ui.nowplaying

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.tashu.player.domain.model.VisualizerStyle
import com.tashu.player.playback.dsp.SpectrumAnalyzer
import com.tashu.player.ui.theme.WhileStarted
import com.tashu.player.ui.theme.rememberArtworkPalette
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Pochette qui se retourne au toucher : [front] d'un côté, [back] de l'autre. */
@Composable
fun FlippableArtwork(
    flipped: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier,
    front: @Composable () -> Unit,
    back: @Composable () -> Unit,
) {
    val rotation by animateFloatAsState(if (flipped) 180f else 0f, tween(520), label = "coverFlip")
    val noRipple = remember { MutableInteractionSource() }
    Box(
        modifier
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 14f * density
            }
            .clickable(interactionSource = noRipple, indication = null, onClick = onToggle),
    ) {
        if (rotation <= 90f) front()
        else Box(Modifier.fillMaxSize().graphicsLayer { rotationY = 180f }) { back() }
    }
}

/**
 * Visualiseur au dos de la pochette, dans le style choisi dans Personnalisation ([VisualizerStyle]) :
 * disque qui tourne, pochette liquide, oscilloscope stéréo, paroles qui frappent, nuage.
 * [lyricLine] : ligne de paroles synchronisées en cours (null sans paroles synchronisées).
 */
@Composable
fun CoverVisualizer(
    style: VisualizerStyle,
    artworkPath: String?,
    analyzer: SpectrumAnalyzer,
    modifier: Modifier = Modifier,
    lyricLine: String? = null,
    title: String = "",
    artist: String = "",
) {
    val palette by rememberArtworkPalette(artworkPath)
    val fallback = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.secondary)
    val colors = remember(palette, fallback) { vivid(palette.ifEmpty { fallback }) }
    val spectrum = rememberSpectrumState(analyzer)

    Box(modifier.clip(RoundedCornerShape(6.dp)).background(Color.Black)) {
        when (style) {
            VisualizerStyle.DISC -> DiscVisualizer(spectrum, artworkPath, colors)
            VisualizerStyle.LIQUID -> LiquidVisualizer(spectrum, artworkPath)
            VisualizerStyle.SCOPE -> ScopeVisualizer(spectrum, analyzer, colors)
            VisualizerStyle.LYRICS -> LyricsVisualizer(spectrum, artworkPath, colors, lyricLine, title, artist)
            VisualizerStyle.CLOUD -> CloudVisualizer(spectrum, colors)
        }
    }
}

/**
 * Ce que les visualiseurs lisent à chaque image : niveaux par bande lissés et normalisés (minimum et maximum
 * glissants par bande, pour que les aigus comptent autant que les graves), moyennes graves / médiums / aigus,
 * et coups de basse détectés ([beat] retombe de 1 à 0 après chaque coup, [beatCount] compte les coups).
 * [timeMs] change à chaque image tant qu'il y a quelque chose à animer : le lire dans un dessin le fait redessiner.
 */
@Stable
class SpectrumState {
    val level = FloatArray(SpectrumAnalyzer.BAND_COUNT)
    private val lo = FloatArray(SpectrumAnalyzer.BAND_COUNT) { 0.2f }
    private val hi = FloatArray(SpectrumAnalyzer.BAND_COUNT) { 0.8f }
    var bass = 0f; private set
    var mid = 0f; private set
    var treble = 0f; private set
    var beat = 0f; private set
    var beatStrength = 0f; private set
    var beatCount by mutableStateOf(0); private set
    var fresh = false; private set
    var timeMs by mutableLongStateOf(0L); private set
    /** Secondes depuis l'ouverture du visualiseur (petit nombre : pas de perte de précision en Float). */
    val seconds: Float get() = if (startT == 0L) 0f else (timeMs - startT) / 1000f

    private var lastT = 0L
    private var startT = 0L
    private var lastFreshT = 0L
    private var bassAvg = 0f
    private var prevRaw = 0f
    private var lastBeatMs = 0L

    /** Met à jour l'état ; renvoie faux quand il n'y a plus rien à animer (pause, tout retombé). */
    fun update(t: Long, analyzer: SpectrumAnalyzer): Boolean {
        if (startT == 0L) startT = t
        val k = (if (lastT == 0L) 16L else (t - lastT).coerceIn(1L, 100L)) / 16.7f
        lastT = t
        fresh = SystemClock.uptimeMillis() - analyzer.updatedAt < 250
        val src = analyzer.bands
        val release = 0.86f.pow(k)
        var peak = 0f
        for (b in level.indices) {
            val x = if (fresh) src[b] else 0f
            var v = 0f
            if (fresh) {
                lo[b] = min(x, lo[b] + 0.0006f * k)
                hi[b] = max(x, hi[b] - 0.0006f * k)
                v = ((x - lo[b]) / max(hi[b] - lo[b], 0.18f)).coerceIn(0f, 1f)
            }
            level[b] = if (v > level[b]) level[b] + (v - level[b]) * 0.6f else level[b] * release + v * (1f - release)
            peak = max(peak, level[b])
        }
        bass = avg(0, 6); mid = avg(6, 28); treble = avg(28, level.size)

        // Coup de basse : énergie brute des graves nettement au-dessus de sa moyenne récente, et en montée.
        val raw = if (fresh) (0 until 7).sumOf { src[it].toDouble() }.toFloat() / 7f else 0f
        bassAvg += (raw - bassAvg) * min(1f, 0.02f * k)
        if (fresh && raw > bassAvg + 0.05f && raw - prevRaw > 0.01f && t - lastBeatMs > 220) {
            beat = 1f
            beatStrength = ((raw - bassAvg) / 0.15f).coerceIn(0.35f, 1f)
            beatCount++
            lastBeatMs = t
        } else {
            beat *= 0.90f.pow(k)
        }
        prevRaw = raw
        if (fresh) lastFreshT = t
        // En pause : encore 3 s d'animation (les ondes finissent), puis plus de redessin.
        val animating = fresh || peak > 0.004f || beat > 0.004f || t - lastFreshT < 3000
        if (animating) timeMs = t
        return animating
    }

    private fun avg(from: Int, to: Int): Float {
        var s = 0f
        for (i in from until to) s += level[i]
        return s / (to - from)
    }
}

@Composable
internal fun rememberSpectrumState(analyzer: SpectrumAnalyzer): SpectrumState {
    // L'analyse ne tourne que pendant que le visualiseur est affiché (et l'appli au premier plan).
    WhileStarted(analyzer) { on -> if (on) analyzer.acquire() else analyzer.release() }
    val state = remember(analyzer) { SpectrumState() }
    LaunchedEffect(state) {
        while (true) {
            val animating = withFrameMillis { t -> state.update(t, analyzer) }
            // Rien à animer : on vérifie 8 fois par seconde au lieu de réveiller l'écran à chaque image.
            if (!animating) kotlinx.coroutines.delay(120)
        }
    }
    return state
}

/** Pochette décodée en bitmap logiciel (pour la dessiner à la main), ou null sans pochette. */
@Composable
internal fun rememberCoverBitmap(artworkPath: String?, sizePx: Int = 640): ImageBitmap? {
    val context = LocalContext.current
    val state by produceState<ImageBitmap?>(null, artworkPath) {
        value = artworkPath?.let { path ->
            try {
                val result = context.imageLoader.execute(
                    ImageRequest.Builder(context).data(path).size(sizePx).allowHardware(false).build(),
                )
                (result as? SuccessResult)?.drawable?.toBitmap()?.asImageBitmap()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        }
    }
    return state
}

/** Couleur interpolée le long de la palette (graves -> aigus). */
internal fun paletteAt(colors: List<Color>, t: Float): Color {
    if (colors.size == 1) return colors[0]
    val pos = t.coerceIn(0f, 1f) * (colors.size - 1)
    val i = pos.toInt().coerceAtMost(colors.size - 2)
    return lerp(colors[i], colors[i + 1], pos - i)
}

/**
 * Palette triée des couleurs les plus vives aux plus ternes, saturation relevée : sur fond noir, les teintes
 * ternes d'une pochette (beiges, gris) se mélangent en une bouillie sans couleur.
 */
internal fun vivid(colors: List<Color>): List<Color> = colors
    .map { c ->
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(c.toArgb(), hsv)
        hsv[1] = (hsv[1] * 1.25f).coerceAtMost(1f)
        hsv[2] = hsv[2].coerceAtLeast(0.55f)
        Color(android.graphics.Color.HSVToColor(hsv)) to hsv[1] * hsv[2]
    }
    .sortedByDescending { it.second }
    .map { it.first }
    .ifEmpty { colors }

/** Jusqu'à [count] couleurs de teintes bien distinctes (écart ≥ 35°), les plus vives d'abord. */
internal fun distinctHues(colors: List<Color>, count: Int): List<Color> {
    val picked = mutableListOf<Pair<Color, Float>>()
    for (c in colors) {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(c.toArgb(), hsv)
        val far = picked.all { (_, h) -> kotlin.math.abs(h - hsv[0]).let { d -> kotlin.math.min(d, 360f - d) } >= 35f }
        if (far) picked += c to hsv[0]
        if (picked.size == count) break
    }
    // Pochette presque d'une seule couleur : on complète par des teintes voisines (±30°, ±60°), un peu plus claires.
    val base = picked.firstOrNull()?.first ?: colors.firstOrNull() ?: return colors
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(base.toArgb(), hsv)
    val shifts = floatArrayOf(30f, -30f, 60f, -60f)
    var k = 0
    while (picked.size < count && k < shifts.size) {
        val h = floatArrayOf((hsv[0] + shifts[k] + 360f) % 360f, hsv[1] * 0.9f, (hsv[2] * 1.1f).coerceAtMost(1f))
        picked += Color(android.graphics.Color.HSVToColor(h)) to h[0]
        k++
    }
    return picked.map { it.first }
}

/** Couleur de la palette éclaircie pour rester lisible sur fond noir. */
internal fun glowing(c: Color, amount: Float = 0.3f): Color = lerp(c, Color.White, amount)
