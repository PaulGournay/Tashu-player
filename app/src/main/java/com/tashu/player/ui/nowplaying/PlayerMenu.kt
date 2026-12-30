package com.tashu.player.ui.nowplaying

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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tashu.player.domain.model.PlayerButton
import com.tashu.player.ui.theme.GlassBackdrop
import com.tashu.player.ui.theme.bubbleClickable
import com.tashu.player.ui.theme.bubbleSpring
import com.tashu.player.ui.theme.glassColors
import com.tashu.player.ui.theme.liquidGlass

internal val PlayerButton.icon: ImageVector
    get() = when (this) {
        PlayerButton.LYRICS -> Icons.Rounded.Lyrics
        PlayerButton.STEMS -> Icons.Rounded.Tune
        PlayerButton.QUEUE -> Icons.AutoMirrored.Rounded.QueueMusic
        PlayerButton.PLAYLIST -> Icons.AutoMirrored.Rounded.PlaylistAdd
        PlayerButton.SLEEP -> Icons.Rounded.Bedtime
        PlayerButton.EQUALIZER -> Icons.Rounded.GraphicEq
        PlayerButton.FULLSCREEN -> Icons.Rounded.Fullscreen
    }

/** Ligne du menu « … ». [keepOpen] : le menu reste ouvert après le toucher. */
internal class PlayerMenuItem(
    val icon: ImageVector, val label: String, val value: String? = null, val active: Boolean = false, val keepOpen: Boolean = false, val onClick: () -> Unit,
)

/** Menu « … » du lecteur : tout ce qui n'est pas affiché directement, dans le même panneau de verre que le minuteur. */
@Composable
internal fun PlayerMenuSheet(visible: Boolean, haze: GlassBackdrop, items: List<PlayerMenuItem>, onDismiss: () -> Unit) {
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
                    .padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
            ) {
                Box(
                    Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 10.dp)
                        .pointerInput(Unit) { detectVerticalDragGestures { _, dy -> if (dy > 12f) onDismiss() } },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(width = 40.dp, height = 5.dp).clip(CircleShape).background(g.ink.copy(alpha = 0.25f)))
                }
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    for (item in items) Row(
                        Modifier
                            .fillMaxWidth()
                            .bubbleClickable(pressedScale = 0.97f) { if (!item.keepOpen) onDismiss(); item.onClick() }
                            .height(52.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val tint = if (item.active) MaterialTheme.colorScheme.primary else g.ink
                        Icon(item.icon, contentDescription = null, tint = tint.copy(alpha = 0.85f), modifier = Modifier.size(24.dp))
                        Text(
                            item.label, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(start = 16.dp),
                        )
                        if (item.value != null) Text(item.value, fontSize = 14.sp, color = g.ink.copy(alpha = 0.55f))
                    }
                }
            }
        }
    }
}
