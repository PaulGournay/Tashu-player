package com.tashu.player.ui.nowplaying

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import com.tashu.player.ui.theme.LocalBackdropHidden
import com.tashu.player.ui.theme.awaitVisible
import coil.request.ImageRequest
import kotlinx.coroutines.flow.first

/** Vitesse sans tag BPM : celle d'un 33 tours. */
private const val DEFAULT_RPM = 100f / 3f

/**
 * Pochette du mini lecteur en petit vinyle : la pochette sert d'étiquette et le disque fait **un tour par temps**
 * (BPM du tag du fichier, écrit par tools/bpm_tag.py). Sans BPM connu : 33⅓ tours/min.
 * Il démarre et s'arrête en douceur, comme une platine, et ne calcule rien quand il est arrêté.
 */
@Composable
fun MiniDisc(artworkPath: String?, bpm: Float?, playing: Boolean, modifier: Modifier = Modifier) {
    val rpm = bpm?.takeIf { it in 30f..300f } ?: DEFAULT_RPM
    // Degrés par seconde : 1 tour/min = 6 °/s.
    val speed by animateFloatAsState(if (playing) rpm * 6f else 0f, tween(if (playing) 700 else 1400), label = "miniDiscSpeed")
    val angle = remember { mutableFloatStateOf(0f) }
    val hidden = LocalBackdropHidden.current
    LaunchedEffect(hidden) {
        var last = 0L
        while (true) {
            if (awaitVisible(hidden)) last = 0L
            if (speed == 0f) {
                last = 0L
                snapshotFlow { speed }.first { it > 0f }
            }
            withFrameNanos { t ->
                if (last != 0L) angle.floatValue = (angle.floatValue + speed * (t - last) / 1e9f) % 360f
                last = t
            }
        }
    }

    val context = LocalContext.current
    Box(modifier.clip(CircleShape), contentAlignment = Alignment.Center) {
        // Vinyle et sillons (concentriques : ils ne bougent pas à l'œil, inutile de les faire tourner).
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            drawCircle(Brush.radialGradient(listOf(Color(0xFF26262A), Color(0xFF0C0C0D)), center, r), r, center)
            for (i in 0 until 6) {
                drawCircle(Color.White.copy(alpha = 0.06f), r * (0.62f + i * 0.065f), center, style = Stroke(0.6f))
            }
        }
        // Étiquette = pochette, qui tourne.
        AsyncImage(
            model = remember(artworkPath) { ImageRequest.Builder(context).data(artworkPath).memoryCacheKey(miniArtKey(artworkPath)).build() },
            contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize(0.56f)
                .graphicsLayer { rotationZ = angle.floatValue }
                .clip(CircleShape),
        )
        // Reflet fixe et trou central.
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            drawCircle(
                Brush.sweepGradient(
                    0f to Color.Transparent, 0.12f to Color.White.copy(alpha = 0.14f), 0.24f to Color.Transparent,
                    0.6f to Color.Transparent, 0.68f to Color.White.copy(alpha = 0.08f), 0.76f to Color.Transparent, 1f to Color.Transparent,
                    center = center,
                ),
                r, center,
            )
            drawCircle(Color(0xFF0C0C0D), r * 0.07f, center)
            drawCircle(Color.White.copy(alpha = 0.5f), r * 0.035f, center)
            drawCircle(Color.Black.copy(alpha = 0.4f), r * 0.28f, center, style = Stroke(0.8f))
            drawCircle(Color.White.copy(alpha = 0.10f), r - 0.5f, center, style = Stroke(1f))
        }
    }
}
