package com.tashu.player.ui.nowplaying

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tashu.player.domain.model.AudioSettings
import com.tashu.player.domain.model.EqPreset
import com.tashu.player.ui.theme.GlassBackdrop
import com.tashu.player.ui.theme.bubbleClickable
import com.tashu.player.ui.theme.bubbleSpring
import com.tashu.player.ui.theme.glassColors
import com.tashu.player.ui.theme.liquidGlass
import kotlin.math.abs
import kotlin.math.roundToInt

private const val MAX_DB = 12f
private const val PREAMP_MIN = -12f
private const val PREAMP_MAX = 6f

/**
 * Égaliseur 10 bandes (GEQ de [com.tashu.player.playback.dsp.AudioEffectsController]), dans le même panneau
 * de verre que la file d'attente : interrupteur, préréglages, une glissière verticale par bande (glisser vers le
 * haut = plus fort, double toucher = remise à 0 dB) reliées par la courbe obtenue, puis le préampli.
 * Le réglage est enregistré quand le doigt se lève, pour ne pas écrire les réglages à chaque image.
 */
@Composable
fun EqualizerSheet(
    visible: Boolean,
    settings: AudioSettings,
    haze: GlassBackdrop,
    onChange: ((AudioSettings) -> AudioSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    val g = glassColors()
    val accent = MaterialTheme.colorScheme.primary
    BackHandler(enabled = visible, onBack = onDismiss)
    AnimatedVisibility(visible, enter = fadeIn(tween(200)), exit = fadeOut(tween(200))) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.30f)).pointerInput(Unit) { detectTapGestures { onDismiss() } })
    }
    AnimatedVisibility(
        visible,
        enter = slideInVertically(bubbleSpring()) { it } + fadeIn(tween(160)),
        exit = slideOutVertically(tween(240)) { it } + fadeOut(tween(200)),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            val shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp)
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .liquidGlass(haze, corner = 34.dp, lens = 26.dp, veil = 0.55f, frost = 24.dp)
                    .pointerInput(Unit) { detectTapGestures { } }
                    .navigationBarsPadding()
                    .padding(bottom = 20.dp),
            ) {
                Box(
                    Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp)
                        .pointerInput(Unit) { detectVerticalDragGestures { _, dy -> if (dy > 12f) onDismiss() } },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(width = 40.dp, height = 5.dp).clip(CircleShape).background(g.ink.copy(alpha = 0.25f)))
                }

                // Copie locale des gains : la courbe suit le doigt, l'enregistrement se fait au lâcher.
                // Une seule liste pour toute la vie du panneau (les gestes la gardent en mémoire), resynchronisée
                // quand les réglages changent (préréglage, autre écran).
                val gains = remember { mutableStateListOf<Float>() }
                LaunchedEffect(settings.geqGainsDb) {
                    val bands = AudioSettings.GEQ_FREQUENCIES.size
                    val src = List(bands) { settings.geqGainsDb.getOrElse(it) { 0f } }
                    if (gains.toList() != src) { gains.clear(); gains.addAll(src) }
                }
                var preamp by remember(settings.preampDb) { mutableFloatStateOf(settings.preampDb) }
                val enabled = settings.geqEnabled
                val preset = EqPreset.matching(gains)

                Row(Modifier.padding(start = 24.dp, end = 20.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Égaliseur", fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp, color = g.ink)
                        Text(
                            if (!enabled) "Désactivé : le son n'est pas modifié" else preset?.label ?: "Réglage perso",
                            fontSize = 13.sp, color = g.ink.copy(alpha = 0.6f),
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { v -> onChange { it.copy(geqEnabled = v) } },
                        colors = SwitchDefaults.colors(checkedTrackColor = accent),
                    )
                }

                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EqPreset.entries.forEach { p ->
                        val selected = enabled && p == preset
                        Text(
                            p.label,
                            fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            color = if (selected) accent else g.ink.copy(alpha = 0.85f),
                            modifier = Modifier
                                .bubbleClickable(pressedScale = 0.92f) {
                                    onChange { it.copy(geqEnabled = true, geqGainsDb = p.gainsDb, preampDb = p.suggestedPreampDb) }
                                }
                                .clip(CircleShape)
                                .background(if (selected) g.ink.copy(alpha = 0.18f) else g.ink.copy(alpha = 0.06f))
                                .border(1.dp, if (selected) accent.copy(alpha = 0.6f) else g.border, CircleShape)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }

                val alpha = if (enabled) 1f else 0.45f
                if (gains.size == AudioSettings.GEQ_FREQUENCIES.size) BandSliders(
                    gains = gains,
                    color = accent.copy(alpha = alpha),
                    ink = g.ink.copy(alpha = alpha),
                    onCommit = { onChange { s -> s.copy(geqEnabled = true, geqGainsDb = gains.toList()) } },
                    modifier = Modifier.fillMaxWidth().height(230.dp).padding(horizontal = 12.dp),
                )

                Row(Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Préampli", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = g.ink, modifier = Modifier.weight(1f))
                    Text(db(preamp), fontSize = 13.sp, color = g.ink.copy(alpha = 0.7f))
                }
                Slider(
                    value = preamp,
                    onValueChange = { preamp = (it * 2f).roundToInt() / 2f },
                    onValueChangeFinished = { onChange { it.copy(preampDb = preamp) } },
                    valueRange = PREAMP_MIN..PREAMP_MAX,
                    colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Text(
                    "Baissez le préampli si le son sature quand les basses sont poussées.",
                    fontSize = 12.sp, color = g.ink.copy(alpha = 0.55f), modifier = Modifier.padding(horizontal = 24.dp),
                )
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

/** Dix glissières verticales (−12 à +12 dB) reliées par la courbe qu'elles dessinent. */
@Composable
private fun BandSliders(
    gains: MutableList<Float>,
    color: Color,
    ink: Color,
    onCommit: () -> Unit,
    modifier: Modifier,
) {
    val n = AudioSettings.GEQ_FREQUENCIES.size
    val commit by rememberUpdatedState(onCommit)
    Column(modifier) {
        Box(Modifier.fillMaxWidth().weight(1f)) {
            // Grille 0 dB + courbe passant par les curseurs.
            // Même zone verticale que les glissières : 22 dp de libellé en haut, rien en bas.
            Canvas(Modifier.fillMaxSize().padding(top = 22.dp)) {
                val step = size.width / n
                fun y(db: Float) = size.height / 2f - db / MAX_DB * size.height / 2f
                drawLine(ink.copy(alpha = 0.25f), Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), 1.dp.toPx())
                val path = Path()
                for (i in 0 until n) {
                    val x = step * (i + 0.5f)
                    val yy = y(gains[i])
                    if (i == 0) path.moveTo(x, yy) else {
                        val px = step * (i - 0.5f)
                        val py = y(gains[i - 1])
                        path.cubicTo((px + x) / 2f, py, (px + x) / 2f, yy, x, yy)
                    }
                }
                drawPath(path, color.copy(alpha = color.alpha * 0.55f), style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
            }
            Row(Modifier.fillMaxSize()) {
                for (i in 0 until n) {
                    Column(Modifier.weight(1f).fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            gains[i].roundToInt().let { if (it > 0) "+$it" else "$it" },
                            fontSize = 10.sp, color = ink.copy(alpha = 0.7f), modifier = Modifier.height(22.dp),
                        )
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .pointerInput(i) {
                                    detectTapGestures(onDoubleTap = { gains[i] = 0f; commit() })
                                }
                                .pointerInput(i) {
                                    detectVerticalDragGestures(
                                        onDragEnd = { commit() },
                                        onDragCancel = { commit() },
                                    ) { change, dy ->
                                        change.consume()
                                        if (size.height <= 0) return@detectVerticalDragGestures
                                        val perPx = 2f * MAX_DB / size.height
                                        gains[i] = (gains[i] - dy * perPx).coerceIn(-MAX_DB, MAX_DB)
                                    }
                                },
                        ) {
                            Canvas(Modifier.fillMaxSize()) {
                                val cx = size.width / 2f
                                drawLine(ink.copy(alpha = 0.18f), Offset(cx, 0f), Offset(cx, size.height), 3.dp.toPx(), cap = StrokeCap.Round)
                                val yy = size.height / 2f - gains[i] / MAX_DB * size.height / 2f
                                drawLine(color, Offset(cx, size.height / 2f), Offset(cx, yy), 3.dp.toPx(), cap = StrokeCap.Round)
                                drawCircle(color, radius = 8.dp.toPx(), center = Offset(cx, yy))
                                drawCircle(Color.White.copy(alpha = 0.85f), radius = 3.dp.toPx(), center = Offset(cx, yy))
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            AudioSettings.GEQ_FREQUENCIES.forEach { f ->
                Text(
                    if (f >= 1000f) "${(f / 1000f).let { if (abs(it - it.roundToInt()) < 0.01f) it.roundToInt().toString() else it.toString() }}k" else f.roundToInt().toString(),
                    fontSize = 10.sp, color = ink.copy(alpha = 0.6f), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun db(v: Float): String = (if (v > 0f) "+" else "") + String.format(java.util.Locale.FRANCE, "%.1f dB", v)
