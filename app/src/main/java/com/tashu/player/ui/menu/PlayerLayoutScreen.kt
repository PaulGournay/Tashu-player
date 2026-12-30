package com.tashu.player.ui.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.tashu.player.domain.model.NowPlayingStyle
import com.tashu.player.domain.model.PlayerButton
import com.tashu.player.domain.model.PlayerLayout
import com.tashu.player.ui.MainViewModel
import com.tashu.player.ui.nowplaying.icon
import com.tashu.player.ui.theme.AppBackground
import com.tashu.player.ui.theme.GlassCircle
import com.tashu.player.ui.theme.TashuTheme
import com.tashu.player.ui.theme.glassColors
import com.tashu.player.ui.theme.glassSource
import com.tashu.player.ui.theme.rememberArtworkSeed
import com.tashu.player.ui.theme.rememberGlassBackdrop

/** « Personnaliser le lecteur » : un petit lecteur en aperçu, toujours visible, et les réglages qui défilent dessous. */
@Composable
fun PlayerLayoutScreen(vm: MainViewModel, onBack: () -> Unit) {
    val layout = vm.themeSettings.collectAsStateWithLifecycle().value.player
    val size by vm.playerStyle.collectAsStateWithLifecycle()
    val artwork = vm.playing.collectAsStateWithLifecycle().value.artworkPath
    val seed by rememberArtworkSeed(artwork)
    val backdrop = rememberGlassBackdrop()
    val tablet = LocalConfiguration.current.smallestScreenWidthDp >= 600
    val change: ((PlayerLayout) -> PlayerLayout) -> Unit = { f -> vm.updateTheme { it.copy(player = f(it.player)) } }

    TashuTheme(seed = seed) {
        val g = glassColors()
        Box(Modifier.fillMaxSize().background(g.base)) {
            Box(Modifier.fillMaxSize().glassSource(backdrop)) { AppBackground(artwork) }
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    GlassCircle(backdrop, Icons.AutoMirrored.Rounded.ArrowBack, "Retour", onClick = onBack)
                    Text(
                        "Personnaliser le lecteur", fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp,
                        color = g.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 14.dp),
                    )
                }
                PlayerPreview(layout, size, artwork, Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp, bottom = 12.dp))
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding().padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Section(backdrop, "Taille de la pochette") {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            NowPlayingStyle.bySize.forEach { s -> GlassOption(s.label, size == s, Modifier.weight(1f)) { vm.setPlayerStyle(s) } }
                        }
                    }
                    Section(backdrop, "Boutons") {
                        PlayerButton.entries.filter { it != PlayerButton.FULLSCREEN || tablet }.forEach { b ->
                            ToggleRow(
                                title = b.title,
                                subtitle = (if (b in layout.buttons) "Sur le lecteur" else "Dans le menu …") + (if (b == PlayerButton.STEMS) ", si le morceau a des stems" else ""),
                                checked = b in layout.buttons, enabled = true,
                            ) { on -> change { it.copy(buttons = if (on) it.buttons + b else it.buttons - b) } }
                        }
                    }
                    Section(backdrop, "À afficher") {
                        ToggleRow("Nom de l'album", "En haut du lecteur", layout.showAlbum, true) { v -> change { it.copy(showAlbum = v) } }
                        ToggleRow("Cœur", if (layout.showHeart) "À côté du titre" else "Dans le menu …", layout.showHeart, true) { v -> change { it.copy(showHeart = v) } }
                        ToggleRow("Infos audio", "Format, fréquence et débit ; toucher la ligne montre la suite", layout.showAudioInfo, true) { v -> change { it.copy(showAudioInfo = v) } }
                        ToggleRow("Panneau en verre", "Derrière le titre et les commandes", layout.showPanel, true) { v -> change { it.copy(showPanel = v) } }
                    }
                    GlassOption("Remettre comme au début", selected = false, Modifier.fillMaxWidth(), enabled = layout != PlayerLayout() || size != NowPlayingStyle.CLASSIC) {
                        change { PlayerLayout() }
                        vm.setPlayerStyle(NowPlayingStyle.CLASSIC)
                    }
                }
            }
        }
    }
}

/** Le lecteur en miniature, dessiné avec les mêmes réglages. Décoratif : muet pour TalkBack. */
@Composable
private fun PlayerPreview(layout: PlayerLayout, size: NowPlayingStyle, artwork: String?, modifier: Modifier) {
    val g = glassColors()
    val shape = RoundedCornerShape(22.dp)

    @Composable
    fun Glyph(icon: ImageVector, side: Dp, alpha: Float = 0.85f) = Icon(icon, contentDescription = null, tint = g.ink.copy(alpha = alpha), modifier = Modifier.size(side))

    Column(
        modifier.clearAndSetSemantics { }.width(172.dp).height(300.dp).clip(shape).background(g.fill(0.10f)).border(1.dp, g.border, shape).padding(10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Glyph(Icons.Rounded.KeyboardArrowDown, 14.dp)
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { if (layout.showAlbum) Text("Album", fontSize = 8.sp, lineHeight = 12.sp, color = g.ink) }
            Glyph(Icons.Rounded.MoreHoriz, 14.dp)
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
            val art = Modifier.fillMaxWidth(size.artScale).aspectRatio(1f).clip(RoundedCornerShape(9.dp)).background(g.ink.copy(alpha = 0.18f))
            if (artwork != null) AsyncImage(model = artwork, contentDescription = null, contentScale = ContentScale.Crop, modifier = art) else Box(art)
        }
        val panel = RoundedCornerShape(14.dp)
        Column(
            Modifier.fillMaxWidth().then(if (layout.showPanel) Modifier.clip(panel).background(g.fill(0.14f)).border(1.dp, g.border, panel) else Modifier).padding(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Titre du morceau", fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, color = g.ink, maxLines = 1)
                    Text("Artiste", fontSize = 8.sp, lineHeight = 11.sp, color = g.ink.copy(alpha = 0.65f), maxLines = 1)
                    if (layout.showAudioInfo) Text("FLAC  44.1 kHz", fontSize = 6.sp, lineHeight = 9.sp, color = g.ink.copy(alpha = 0.45f), maxLines = 1)
                }
                if (layout.showHeart) Glyph(Icons.Rounded.Favorite, 12.dp)
            }
            Box(Modifier.padding(vertical = 7.dp).fillMaxWidth().height(2.dp).clip(CircleShape).background(g.ink.copy(alpha = 0.2f))) {
                Box(Modifier.fillMaxWidth(0.4f).fillMaxHeight().background(g.ink))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                Glyph(Icons.Rounded.SkipPrevious, 16.dp)
                Box(Modifier.size(24.dp).clip(CircleShape).background(g.ink), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = g.onInk, modifier = Modifier.size(15.dp))
                }
                Glyph(Icons.Rounded.SkipNext, 16.dp)
            }
            if (layout.buttons.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(top = 7.dp), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
                PlayerButton.entries.filter { it in layout.buttons }.forEach { b ->
                    Box(Modifier.clip(CircleShape).background(g.ink.copy(alpha = 0.10f)).padding(horizontal = 4.dp, vertical = 3.dp)) { Glyph(b.icon, 9.dp) }
                }
            }
        }
    }
}
