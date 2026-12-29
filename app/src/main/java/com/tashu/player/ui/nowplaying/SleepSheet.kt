package com.tashu.player.ui.nowplaying

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tashu.player.playback.SleepState
import com.tashu.player.ui.menu.GlassOption
import com.tashu.player.ui.theme.GlassBackdrop
import com.tashu.player.ui.theme.bubbleSpring
import com.tashu.player.ui.theme.glassColors
import com.tashu.player.ui.theme.liquidGlass
import kotlinx.coroutines.delay

private val SLEEP_MINUTES = listOf(15, 30, 60)

/** Minuteur de sommeil, dans le même panneau de verre que l'égaliseur et la file d'attente. */
@Composable
fun SleepSheet(
    visible: Boolean,
    sleep: SleepState?,
    haze: GlassBackdrop,
    onMinutes: (Int) -> Unit,
    onEndOfTrack: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    val g = glassColors()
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
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp))
                    .liquidGlass(haze, corner = 34.dp, lens = 26.dp, veil = 0.55f, frost = 24.dp)
                    .pointerInput(Unit) { detectTapGestures { } }
                    .navigationBarsPadding()
                    .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp)
                        .pointerInput(Unit) { detectVerticalDragGestures { _, dy -> if (dy > 12f) onDismiss() } },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(width = 40.dp, height = 5.dp).clip(CircleShape).background(g.ink.copy(alpha = 0.25f)))
                }
                Text("Minuteur de sommeil", fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp, color = g.ink)
                Text(sleepLabel(sleep), fontSize = 13.sp, color = g.ink.copy(alpha = 0.6f))
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SLEEP_MINUTES.forEach { m -> GlassOption("$m min", selected = false, Modifier.weight(1f)) { onMinutes(m); onDismiss() } }
                }
                GlassOption("À la fin du morceau", selected = sleep != null && sleep.atElapsedMs == null, Modifier.fillMaxWidth()) { onEndOfTrack(); onDismiss() }
                if (sleep != null) GlassOption("Désactiver le minuteur", selected = false, Modifier.fillMaxWidth()) { onCancel(); onDismiss() }
            }
        }
    }
}

@Composable
private fun sleepLabel(sleep: SleepState?): String {
    if (sleep == null) return "La musique s'arrête toute seule"
    val at = sleep.atElapsedMs ?: return "Arrêt à la fin du morceau en cours"
    val left by produceState(at - SystemClock.elapsedRealtime(), at) {
        while (true) { value = at - SystemClock.elapsedRealtime(); delay(1_000) }
    }
    val s = (left.coerceAtLeast(0) + 999) / 1_000
    return "Arrêt dans %d:%02d".format(s / 60, s % 60)
}
