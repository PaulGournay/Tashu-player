package com.tashu.player.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp

/** Moitiés du triangle (lecture) et barres (pause), coins dans le même ordre, sur une grille de 24. */
private val PLAY = listOf(
    floatArrayOf(8.6f, 6.4f, 13f, 9.2f, 13f, 14.8f, 8.6f, 17.6f),
    floatArrayOf(13f, 9.2f, 17.4f, 12f, 17.4f, 12f, 13f, 14.8f),
)
private val PAUSE = listOf(
    floatArrayOf(7.2f, 6f, 9.4f, 6f, 9.4f, 18f, 7.2f, 18f),
    floatArrayOf(14.6f, 6f, 16.8f, 6f, 16.8f, 18f, 14.6f, 18f),
)

/** Lecture ⇄ pause : le triangle se fend en deux et devient les barres. */
@Composable
fun PlayPauseIcon(playing: Boolean, tint: Color, size: Dp = 24.dp, modifier: Modifier = Modifier) {
    val t by animateFloatAsState(if (playing) 1f else 0f, spring(dampingRatio = 0.8f, stiffness = 500f), label = "playPause")
    val path = remember { Path() }
    Canvas(modifier.size(size).semantics { contentDescription = if (playing) "Pause" else "Lecture" }) {
        val u = this.size.minDimension / 24f
        path.rewind()
        for (half in 0..1) {
            for (i in 0..3) {
                val x = lerp(PLAY[half][i * 2], PAUSE[half][i * 2], t) * u
                val y = lerp(PLAY[half][i * 2 + 1], PAUSE[half][i * 2 + 1], t) * u
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
        }
        drawPath(path, tint, style = Fill)
        // Coins arrondis, comme les autres icônes de l'appli.
        drawPath(path, tint, style = Stroke(width = 1.8f * u, join = StrokeJoin.Round))
    }
}
