package com.tashu.player.ui.nowplaying

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.ui.graphics.graphicsLayer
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
/** Bascule du disque quand on appuie au bord, en degrés. */
private const val TILT = 6f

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
 * garder le doigt dessus l'isole jusqu'au relâchement. Les lumières suivent le son de chaque piste ; le caoutchouc
 * s'enfonce sous le doigt ([RubberDisc], Android 13+ ; avant : même disque sans relief calculé).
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
    val colors = remember(palette) {
        val picked = if (palette.isEmpty()) emptyList() else distinctHues(vivid(palette), Stem.entries.size)
        Stem.entries.map { picked.getOrNull(it.ordinal)?.let { c -> readableOn(c, darkBackground = true) } ?: Color.White }
    }
    val change by rememberUpdatedState(onChange)
    // Réglage à remettre quand le doigt qui isole une piste se lève.
    var beforeHold by remember { mutableStateOf<StemMix?>(null) }

    // Montée immédiate, descente douce : les lumières battent avec le son sans clignoter.
    var lights by remember { mutableStateOf(FloatArray(Stem.entries.size)) }
    LaunchedEffect(playing) {
        while (playing || lights.any { it > 0.01f }) withFrameNanos {
            val now = meters()
            lights = FloatArray(lights.size) { i -> maxOf(if (playing) now[i] else 0f, lights[i] * 0.90f) }
        }
    }

    var finger by remember { mutableStateOf(Offset.Zero) }
    var pressed by remember { mutableStateOf(false) }
    // Le caoutchouc cède vite et revient en rebondissant un peu.
    val press by animateFloatAsState(
        if (pressed) 1f else 0f, if (pressed) spring(0.8f, 1_200f) else spring(0.4f, 380f), label = "press",
    )
    val rubber = remember { if (Build.VERSION.SDK_INT >= 33) RubberDisc() else null }

    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight - 52.dp)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(
                Modifier
                    .size(side)
                    // Suit le doigt sans rien consommer : les gestes ci-dessous et le bouton du milieu gardent la main.
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (down.position.onDisc(size).getDistance() > 1f) return@awaitEachGesture
                            finger = down.position.onDisc(size)
                            pressed = true
                            try {
                                do {
                                    val event = awaitPointerEvent()
                                    event.changes.firstOrNull { it.id == down.id }?.let { change ->
                                        val at = change.position.onDisc(size)
                                        finger = at / maxOf(1f, at.getDistance())
                                    }
                                } while (event.changes.any { it.id == down.id && it.pressed })
                            } finally {
                                pressed = false
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                try {
                                    tryAwaitRelease()
                                } finally {
                                    beforeHold?.let { before -> change { before } }
                                    beforeHold = null
                                }
                            },
                            onLongPress = {
                                stemAt(it.onDisc(size))?.let { stem ->
                                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                    change { m -> beforeHold = m; m.only(stem) }
                                }
                            },
                            onTap = { stemAt(it.onDisc(size))?.let { stem -> change { m -> m.toggled(stem) } } },
                        )
                    }
                    .pointerInput(Unit) {
                        var stem: Stem? = null
                        detectDragGestures(
                            onDragStart = { stem = stemAt(it.onDisc(size)) },
                            onDrag = { event, _ ->
                                // Le doigt qui isole peut bouger sans changer le volume.
                                if (beforeHold == null) stem?.let { s ->
                                    event.consume()
                                    val level = stemLevelAt(s, event.position.onDisc(size))
                                    change { m -> m.withLevel(s, level) }
                                }
                            },
                        )
                    },
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            rotationX = -finger.y * press * TILT
                            rotationY = finger.x * press * TILT
                            cameraDistance = 12f * density
                        }
                        .shadow(24.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        if (Build.VERSION.SDK_INT >= 33 && rubber != null) {
                            with(rubber) { draw(finger, press, colors, { mix.gain(Stem.entries[it]) }, lights) }
                            return@Canvas
                        }
                        drawCircle(Brush.linearGradient(listOf(RubberLight, RubberShade)))
                        if (press > 0f) {
                            val at = center + finger * (size.minDimension / 2)
                            drawCircle(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.25f * press.coerceAtMost(1f)), Color.Transparent), at, size.minDimension * 0.15f), size.minDimension * 0.15f, at)
                        }
                        val radius = size.minDimension / 2
                        val dot = radius * 0.034f
                        for (stem in Stem.entries) {
                            val gain = mix.gain(stem)
                            val color = colors[stem.ordinal]
                            val sound = lights[stem.ordinal]
                            for (i in 0 until LIGHTS) {
                                val at = center + stem.direction() * (radius * (BRANCH_START + (BRANCH_END - BRANCH_START) * i / (LIGHTS - 1)))
                                val lit = (gain * LIGHTS - i).coerceIn(0f, 1f)
                                drawCircle(RubberInk.copy(alpha = 0.18f), dot, at)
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
                            color = RubberInk.copy(alpha = if (mix.gain(stem) > 0f) 0.9f else 0.45f),
                            modifier = Modifier.offset(
                                x = side / 2 * (if (vertical) 0f else d.x * 0.55f),
                                y = side / 2 * (if (vertical) d.y * 0.88f else 0.17f),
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
                            .clip(CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        PlayPauseIcon(playRequested, RubberInk, side * 0.10f)
                        if (loading) CircularProgressIndicator(Modifier.fillMaxSize().padding(3.dp), color = RubberInk.copy(alpha = 0.7f), strokeWidth = 2.dp)
                    }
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
