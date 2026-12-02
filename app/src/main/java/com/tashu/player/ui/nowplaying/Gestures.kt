package com.tashu.player.ui.nowplaying

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.tashu.player.playback.PlayerConnection
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

internal val SWIPE_FLING_DP_PER_S = 700.dp
internal val SWIPE_MIN_DISTANCE = 24.dp
private const val SKIP_DISTANCE_FRACTION = 0.3f

/** Glisser ← = morceau suivant, → = précédent : suit le doigt, revient si trop court, sinon sort et le nouveau arrive de l'autre côté. */
@Composable
internal fun Modifier.swipeToSkip(player: PlayerConnection, mediaId: String?): Modifier {
    val view = LocalView.current
    val currentId by rememberUpdatedState(mediaId)
    var offset by remember { mutableFloatStateOf(0f) }
    var width by remember { mutableIntStateOf(0) }
    var settling by remember { mutableStateOf(false) }
    val flingPx = with(LocalDensity.current) { SWIPE_FLING_DP_PER_S.toPx() }
    val minPx = with(LocalDensity.current) { SWIPE_MIN_DISTANCE.toPx() }
    return this
        .onSizeChanged { width = it.width }
        .draggable(
            state = rememberDraggableState { if (!settling) offset += it },
            orientation = Orientation.Horizontal,
            onDragStopped = { velocity ->
                if (settling) return@draggable
                settling = true
                val w = width.toFloat()
                val direction = when {
                    offset < -w * SKIP_DISTANCE_FRACTION || (velocity < -flingPx && offset < -minPx) -> 1
                    offset > w * SKIP_DISTANCE_FRACTION || (velocity > flingPx && offset > minPx) -> -1
                    else -> 0
                }
                val possible = when (direction) { 1 -> player.hasNext(); -1 -> player.hasPrevious(); else -> false }
                if (possible) {
                    view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                    animate(offset, -direction * w * 1.1f, animationSpec = tween(170, easing = FastOutLinearInEasing)) { v, _ -> offset = v }
                    val before = currentId
                    if (direction == 1) player.next() else player.previousTrack()
                    withTimeoutOrNull(600) { snapshotFlow { currentId }.first { it != before } }
                    offset = direction * w * 0.6f
                    animate(offset, 0f, animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) { v, _ -> offset = v }
                } else {
                    animate(offset, 0f, velocity, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium)) { v, _ -> offset = v }
                }
                settling = false
            },
        )
        .graphicsLayer {
            translationX = offset
            alpha = 1f - (abs(offset) / width.coerceAtLeast(1)).coerceIn(0f, 1f) * 0.7f
        }
}
