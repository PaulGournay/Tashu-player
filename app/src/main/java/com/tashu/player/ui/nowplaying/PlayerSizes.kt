package com.tashu.player.ui.nowplaying

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.tashu.player.domain.model.NowPlayingStyle
import com.tashu.player.domain.model.PlayerGlass
import com.tashu.player.domain.model.PlayerLayout

/**
 * Taille des boutons du lecteur : 0 = la plus petite, 1 = la plus grande ([grow]).
 * [lift] : vide laissé sous les commandes, pour que lecture reste collée à la barre et haute sur l'écran.
 * [room] : le plus grand [lift] possible sans rétrécir la pochette ; zéro quand tout est déjà occupé.
 */
internal data class PlayerSizes(val grow: Float = 0f, val lift: Dp = 0.dp, val room: Dp = 0.dp) {
    val play: Dp get() = lerp(72.dp, 108.dp, grow)
    val skip: Dp get() = lerp(56.dp, 72.dp, grow)
    val side: Dp get() = lerp(44.dp, 52.dp, grow)
    val chip: Dp get() = lerp(36.dp, 46.dp, grow)
}

/**
 * Boutons d'autant plus grands que les réglages laissent de la place. Ne dépend que de l'écran et des réglages, jamais du morceau :
 * ni les boutons ni la pochette ne changent de taille d'un titre à l'autre. La pochette passe d'abord, elle ne rétrécit pas.
 * [width] et [height] : zone du lecteur, marges et barres système déjà retirées.
 */
internal fun playerSizes(width: Dp, height: Dp, fontScale: Float, style: NowPlayingStyle, layout: PlayerLayout): PlayerSizes {
    val text = (if (style == NowPlayingStyle.MINIMAL) 60.dp else 52.dp) + 24.dp + if (layout.showAudioInfo) 16.dp else 0.dp
    val fixed = TOP_BAR + ART_MARGIN + 40.dp + 10.dp + 28.dp + 8.dp + 72.dp +
        (if (layout.showAudioInfo) 4.dp else 0.dp) + (if (layout.buttons.isNotEmpty()) 46.dp else 0.dp)
    val free = (height - fixed - text * fontScale - width * style.artScale - BREATHING).coerceAtLeast(0.dp)
    val grow = minOf(free / FULL_GROWTH, growForWidth(width, layout))
    val used = (PlayerSizes(grow).play - 72.dp) + if (layout.buttons.isNotEmpty()) PlayerSizes(grow).chip - 36.dp + 8.dp * grow else 0.dp
    val room = (free - used).coerceAtLeast(0.dp)
    val lift = layout.controlsHeight?.let { room * it.coerceIn(0f, 1f) } ?: (room * 0.75f).coerceAtMost(if (layout.glass == PlayerGlass.PANEL) 72.dp else 120.dp)
    return PlayerSizes(grow, lift, room)
}

/** Les cinq commandes tiennent toujours sur la ligne : 280 dp au plus petit, 356 dp au plus grand. */
internal fun growForWidth(width: Dp, layout: PlayerLayout): Float {
    val row = when (layout.glass) { PlayerGlass.PANEL -> width - 40.dp; PlayerGlass.BUTTONS -> width - 20.dp; PlayerGlass.NONE -> width }
    return ((row - 280.dp) / 76.dp).coerceIn(0f, 1f)
}

private val TOP_BAR = 56.dp
private val ART_MARGIN = 24.dp

/** Air gardé autour de la pochette avant d'agrandir quoi que ce soit. */
private val BREATHING = 24.dp

/** Place libre à partir de laquelle les boutons sont au plus grand. */
private val FULL_GROWTH = 180.dp
