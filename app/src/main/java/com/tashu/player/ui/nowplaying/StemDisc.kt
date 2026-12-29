package com.tashu.player.ui.nowplaying

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tashu.player.stems.Stem
import com.tashu.player.stems.StemMix
import com.tashu.player.ui.theme.PlayPauseIcon
import com.tashu.player.ui.theme.bubbleClickable
import com.tashu.player.ui.theme.glassColors
import com.tashu.player.ui.theme.rememberArtworkPalette
import kotlin.math.abs
import kotlin.math.roundToInt

/** Place des lumières sur une branche, en fraction du rayon du disque. */
private const val BRANCH_START = 0.34f
private const val BRANCH_END = 0.74f
private const val HUB = 0.22f
private const val LIGHTS = 5

/** Sens de la branche de chaque piste : voix en haut, batterie à gauche, basse à droite, reste en bas. */
private fun Stem.direction(): Offset = when (this) {
    Stem.VOCALS -> Offset(0f, -1f)
    Stem.DRUMS -> Offset(-1f, 0f)
    Stem.BASS -> Offset(1f, 0f)
    Stem.OTHER -> Offset(0f, 1f)
}

/** Branche visée par un point du disque ([p] : -1..1 depuis le centre), null sur le rond du milieu. */
internal fun stemAt(p: Offset): Stem? = when {
    p.getDistance() < HUB || p.getDistance() > 1f -> null
    abs(p.x) > abs(p.y) -> if (p.x > 0) Stem.BASS else Stem.DRUMS
    else -> if (p.y > 0) Stem.OTHER else Stem.VOCALS
}

/** Volume montré par un point le long de la branche de [stem] : 0 au centre, 1 au bord. */
internal fun stemLevelAt(stem: Stem, p: Offset): Float {
    val d = stem.direction()
    return ((p.x * d.x + p.y * d.y - BRANCH_START) / (BRANCH_END - BRANCH_START)).coerceIn(0f, 1f)
}

/**
 * Disque des stems, à la place de la pochette : glisser sur une branche règle la piste, toucher la coupe,
 * appuyer longuement l'isole. Les lumières suivent le son de chaque piste.
 */
@Composable
internal fun StemDisc(
    mix: StemMix,
    meters: () -> FloatArray,
    artworkPath: String?,
    playing: Boolean,
    playRequested: Boolean,
    loading: Boolean,
    onChange: ((StemMix) -> StemMix) -> Unit,
    onPlayPause: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val g = glassColors()
    val view = LocalView.current
    val palette by rememberArtworkPalette(artworkPath)
    val colors = remember(palette, g.dark) {
        val picked = if (palette.isEmpty()) emptyList() else distinctHues(vivid(palette), Stem.entries.size)
        Stem.entries.map { readableOn(picked.getOrNull(it.ordinal) ?: g.ink, g.dark) }
    }
    val change by rememberUpdatedState(onChange)

    // Montée immédiate, descente douce : les lumières battent avec le son sans clignoter.
    var lights by remember { mutableStateOf(FloatArray(Stem.entries.size)) }
    LaunchedEffect(playing) {
        while (playing || lights.any { it > 0.01f }) withFrameNanos {
            val now = meters()
            lights = FloatArray(lights.size) { i -> maxOf(if (playing) now[i] else 0f, lights[i] * 0.90f) }
        }
    }

    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight - 52.dp)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(
                Modifier
                    .size(side)
                    .shadow(24.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                    .clip(CircleShape)
                    .background(if (g.dark) Color(0xFF1B1B1F) else Color(0xFFE9E9EE))
                    .background(Brush.radialGradient(listOf(g.fill(0.10f), Color.Transparent)))
                    .border(1.dp, g.border, CircleShape)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onLongPress = { stemAt(it.onDisc(size))?.let { stem -> view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); change { m -> m.soloed(stem) } } },
                            onTap = { stemAt(it.onDisc(size))?.let { stem -> change { m -> m.toggled(stem) } } },
                        )
                    }
                    .pointerInput(Unit) {
                        var stem: Stem? = null
                        detectDragGestures(
                            onDragStart = { stem = stemAt(it.onDisc(size)) },
                            onDrag = { event, _ ->
                                stem?.let { s ->
                                    event.consume()
                                    val level = stemLevelAt(s, event.position.onDisc(size))
                                    change { m -> m.withLevel(s, level) }
                                }
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val radius = size.minDimension / 2
                    val dot = radius * 0.034f
                    for (stem in Stem.entries) {
                        val gain = mix.gain(stem)
                        val color = colors[stem.ordinal]
                        val sound = lights[stem.ordinal]
                        for (i in 0 until LIGHTS) {
                            val at = center + stem.direction() * (radius * (BRANCH_START + (BRANCH_END - BRANCH_START) * i / (LIGHTS - 1)))
                            val lit = (gain * LIGHTS - i).coerceIn(0f, 1f)
                            drawCircle(g.ink.copy(alpha = 0.13f), dot, at)
                            if (lit == 0f) continue
                            drawCircle(
                                Brush.radialGradient(listOf(color.copy(alpha = 0.55f * sound * lit), Color.Transparent), at, dot * 3.4f), dot * 3.4f, at,
                            )
                            drawCircle(color.copy(alpha = lit * (0.45f + 0.55f * sound)), dot * (1f + 0.35f * sound), at)
                        }
                    }
                }
                for (stem in Stem.entries) {
                    val d = stem.direction()
                    val vertical = d.x == 0f
                    // Nom : au bout des branches verticales, sous les branches horizontales.
                    Text(
                        stem.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        color = g.ink.copy(alpha = if (mix.gain(stem) > 0f) 0.85f else 0.35f),
                        modifier = Modifier.offset(
                            x = side / 2 * (if (vertical) 0f else d.x * 0.55f),
                            y = side / 2 * (if (vertical) d.y * 0.87f else 0.15f),
                        ),
                    )
                    // Zone lue par TalkBack ; les gestes passent par le disque entier.
                    Box(
                        Modifier
                            .offset(x = side / 2 * d.x * 0.55f, y = side / 2 * d.y * 0.55f)
                            .size(side * 0.24f)
                            .semantics {
                                contentDescription = stem.label
                                stateDescription = if (stem in mix.muted) "Coupée" else "${(mix.level(stem) * 100).roundToInt()} %"
                                progressBarRangeInfo = ProgressBarRangeInfo(mix.gain(stem), 0f..1f)
                                setProgress { v -> onChange { it.withLevel(stem, v) }; true }
                                onClick(if (mix.gain(stem) > 0f) "Couper" else "Remettre") { onChange { it.toggled(stem) }; true }
                                onLongClick("Isoler") { onChange { it.soloed(stem) }; true }
                            },
                    )
                }
                Box(
                    Modifier
                        .bubbleClickable(onClick = onPlayPause)
                        .size(side * HUB * 0.9f)
                        .clip(CircleShape)
                        .background(g.ink),
                    contentAlignment = Alignment.Center,
                ) {
                    PlayPauseIcon(playRequested, g.onInk, side * 0.11f)
                    if (loading) CircularProgressIndicator(Modifier.fillMaxSize().padding(3.dp), color = g.onInk.copy(alpha = 0.7f), strokeWidth = 2.dp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PresetChip("Tout", mix.soundsLike(StemMix.ALL)) { onChange { StemMix.ALL } }
                PresetChip("Instru", mix.soundsLike(StemMix.INSTRUMENTAL)) { onChange { StemMix.INSTRUMENTAL } }
                PresetChip("Voix", mix.soundsLike(StemMix.VOCALS)) { onChange { StemMix.VOCALS } }
            }
        }
    }
}

private fun Offset.onDisc(size: IntSize) = Offset(x / (size.width / 2f) - 1f, y / (size.height / 2f) - 1f)

@Composable
private fun PresetChip(label: String, active: Boolean, onClick: () -> Unit) {
    val g = glassColors()
    Box(
        Modifier
            .bubbleClickable(pressedScale = 0.92f, onClick = onClick)
            .clip(CircleShape)
            .background(if (active) g.ink else g.ink.copy(alpha = 0.08f))
            .border(1.dp, g.border, CircleShape)
            .height(36.dp)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (active) g.onInk else g.ink.copy(alpha = 0.85f)) }
}
