package com.tashu.player.ui.nowplaying

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.tashu.player.playback.dsp.SpectrumAnalyzer
import com.tashu.player.ui.theme.WhileStarted
import com.tashu.player.ui.theme.rememberArtworkPalette
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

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
 * Visualiseur au dos de la pochette : la pochette elle-même, révélée par le son.
 *
 * L'image est une grille de [SCAN_COLS] × [SpectrumAnalyzer.BAND_COUNT] cases : une ligne par bande de fréquence
 * (graves en bas, aigus en haut), une colonne par instant. Une tête de lecture balaie la grille de gauche à droite
 * (environ 10 s par passage, puis elle repart du bord gauche et réécrit). Chaque case prend la couleur du pixel
 * de la pochette au même endroit, allumée selon l'énergie de sa bande à ce moment-là : un passage calme laisse
 * une pochette fantôme, un refrain chargé la fait apparaître en entier. Les cases restent visibles (pas de lissage)
 * : on voit la trame de l'analyse. La grille repart de zéro à chaque nouvelle pochette : sur un album, les
 * morceaux s'ajoutent les uns aux autres.
 *
 * Les niveaux sont normalisés par bande (minimum et maximum glissants) pour que les aigus, toujours plus faibles
 * en absolu, allument eux aussi le haut de la pochette.
 */
@Composable
fun CoverVisualizer(artworkPath: String?, analyzer: SpectrumAnalyzer, modifier: Modifier = Modifier) {
    val palette by rememberArtworkPalette(artworkPath)
    val fallback = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.secondary)
    val colors = palette.ifEmpty { fallback }

    // L'analyse ne tourne que pendant que le visualiseur est affiché (et l'appli au premier plan).
    WhileStarted(analyzer) { on -> analyzer.active = on }

    val rows = SpectrumAnalyzer.BAND_COUNT
    val cols = SCAN_COLS
    val context = LocalContext.current

    // Pochette réduite à la taille de la grille (ARGB, ligne 0 = haut). Sans pochette : bandes de la palette.
    var cover by remember(artworkPath) { mutableStateOf<IntArray?>(null) }
    LaunchedEffect(artworkPath) {
        cover = artworkPath?.let { path ->
            try {
                val result = context.imageLoader.execute(
                    ImageRequest.Builder(context).data(path).size(256).allowHardware(false).build(),
                )
                val src = (result as? SuccessResult)?.drawable?.toBitmap() ?: return@let null
                val small = Bitmap.createScaledBitmap(src, cols, rows, true)
                IntArray(cols * rows).also { small.getPixels(it, 0, cols, 0, 0, cols, rows) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        }
    }
    val source = cover ?: remember(colors) {
        IntArray(cols * rows) { i -> paletteAt(colors, 1f - (i / cols) / (rows - 1f)).toArgb() }
    }

    val grid = remember(artworkPath) { FloatArray(cols * rows) }
    val live = remember { FloatArray(rows) }
    val lo = remember { FloatArray(rows) { 0.2f } }
    val hi = remember { FloatArray(rows) { 0.8f } }
    val pixels = remember { IntArray(cols * rows) }
    val bitmap = remember { Bitmap.createBitmap(cols, rows, Bitmap.Config.ARGB_8888) }
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    var head by remember(artworkPath) { mutableIntStateOf(0) }
    var frame by remember { mutableLongStateOf(0L) }

    // Une case = couleur de la pochette × luminosité ; la tête de lecture est éclaircie.
    fun paintColumn(c: Int, atHead: Boolean) {
        for (r in 0 until rows) {
            val i = r * cols + c
            val v = if (atHead) live[rows - 1 - r] else grid[i]
            val k = GHOST + (1f - GHOST) * v.pow(1.4f)
            val p = source[i]
            var red = (p shr 16 and 0xFF) * k
            var green = (p shr 8 and 0xFF) * k
            var blue = (p and 0xFF) * k
            if (atHead) {
                red += (255 - red) * 0.35f; green += (255 - green) * 0.35f; blue += (255 - blue) * 0.35f
            }
            pixels[i] = (0xFF shl 24) or (red.toInt() shl 16) or (green.toInt() shl 8) or blue.toInt()
        }
    }

    LaunchedEffect(artworkPath, analyzer, source) {
        var columnStart = 0L
        var lastFrame = 0L
        var idleShown = false
        java.util.Arrays.fill(live, 0f)
        for (c in 0 until cols) paintColumn(c, c == head)
        while (true) {
            withFrameMillis { t ->
                // Données périmées (pause, fin de piste) : la tête s'arrête, rien n'est écrit.
                val fresh = SystemClock.uptimeMillis() - analyzer.updatedAt < 250
                // Dérive des bornes indépendante de la fréquence d'écran (réglée pour 60 Hz).
                val drift = 0.0006f * ((t - lastFrame).coerceIn(1L, 100L) / 16.7f)
                lastFrame = t
                if (!fresh && idleShown) return@withFrameMillis // pause : image figée, plus de redessin
                idleShown = !fresh
                if (fresh) {
                    val src = analyzer.bands
                    for (b in 0 until rows) {
                        val x = src[b]
                        lo[b] = min(x, lo[b] + drift)
                        hi[b] = max(x, hi[b] - drift)
                        val span = max(hi[b] - lo[b], 0.18f)
                        val v = ((x - lo[b]) / span).coerceIn(0f, 1f)
                        if (v > live[b]) live[b] = v // maximum sur la durée de la colonne
                    }
                    if (columnStart == 0L) columnStart = t
                    if (t - columnStart >= COLUMN_MS) {
                        val c = head
                        for (b in 0 until rows) grid[(rows - 1 - b) * cols + c] = live[b]
                        java.util.Arrays.fill(live, 0f)
                        paintColumn(c, atHead = false)
                        head = (c + 1) % cols
                        columnStart = t
                    }
                } else {
                    columnStart = 0L
                }
                // Seule la colonne de la tête change d'une image à l'autre.
                paintColumn(head, atHead = true)
                bitmap.setPixels(pixels, 0, cols, 0, 0, cols, rows)
                frame = t
            }
        }
    }

    Box(modifier.clip(RoundedCornerShape(6.dp)).background(Color.Black)) {
        Canvas(Modifier.fillMaxSize()) {
            if (frame < 0L) return@Canvas // lecture de [frame] : redessin à chaque image
            drawImage(
                image,
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                filterQuality = FilterQuality.None,
            )
            // Fines lignes entre les rangées de fréquences : la trame de l'analyse reste lisible.
            val rowH = size.height / rows
            for (r in 1 until rows) {
                drawLine(Color.Black.copy(alpha = 0.35f), Offset(0f, r * rowH), Offset(size.width, r * rowH), strokeWidth = 1f)
            }
        }
    }
}

/** Colonnes de la grille (axe du temps) et durée d'une colonne : un passage ≈ 96 × 110 ms ≈ 10,5 s. */
private const val SCAN_COLS = 96
private const val COLUMN_MS = 110L
/** Luminosité d'une case sans énergie : la pochette reste devinable dans le silence. */
private const val GHOST = 0.10f

/** Couleur interpolée le long de la palette (graves à gauche -> aigus à droite). */
private fun paletteAt(colors: List<Color>, t: Float): Color {
    if (colors.size == 1) return colors[0]
    val pos = t.coerceIn(0f, 1f) * (colors.size - 1)
    val i = pos.toInt().coerceAtMost(colors.size - 2)
    return lerp(colors[i], colors[i + 1], pos - i)
}

