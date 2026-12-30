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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.tashu.player.domain.model.NowPlayingStyle
import com.tashu.player.domain.model.PlayerButton
import com.tashu.player.domain.model.PlayerGlass
import com.tashu.player.domain.model.PlayerLayout
import com.tashu.player.ui.MainViewModel
import com.tashu.player.ui.nowplaying.icon
import com.tashu.player.ui.nowplaying.playerSizes
import com.tashu.player.ui.theme.AppBackground
import com.tashu.player.ui.theme.GlassCircle
import com.tashu.player.ui.theme.TashuTheme
import com.tashu.player.ui.theme.bubbleClickable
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
                    Section(backdrop, "Verre") {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            PlayerGlass.entries.forEach { v -> GlassOption(v.label, layout.glass == v, Modifier.weight(1f)) { change { it.withGlass(v) } } }
                        }
                        Hint(
                            when (layout.glass) {
                                PlayerGlass.PANEL -> "Un grand panneau derrière le titre et les commandes."
                                PlayerGlass.BUTTONS -> "Une bulle de verre pour chaque bouton, sans panneau."
                                PlayerGlass.NONE -> "Ni panneau ni bulles."
                            },
                        )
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

/** Entrée vers « Personnaliser le lecteur » : le lecteur tel qu'il est réglé, en petit, et le résumé des réglages. Toute la carte se touche. */
@Composable
internal fun PlayerLayoutCard(layout: PlayerLayout, size: NowPlayingStyle, artwork: String?, onClick: () -> Unit) {
    val g = glassColors()
    val tablet = LocalConfiguration.current.smallestScreenWidthDp >= 600
    val shown = layout.buttons.count { it != PlayerButton.FULLSCREEN || tablet }
    Row(Modifier.fillMaxWidth().bubbleClickable(pressedScale = 0.97f, onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        // Densité réduite : la même miniature que dans la page, à 55 %.
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density * 0.55f)) {
            PlayerPreview(layout, size, artwork, Modifier)
        }
        Column(Modifier.weight(1f).padding(start = 16.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("Personnaliser le lecteur", fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, color = g.ink, modifier = Modifier.padding(bottom = 5.dp))
            for (line in listOf(
                "Pochette ${size.label.lowercase()}",
                when (shown) { 0 -> "Aucun bouton affiché"; 1 -> "1 bouton affiché"; else -> "$shown boutons affichés" },
                "Verre : ${layout.glass.label.lowercase()}",
            )) Text(line, fontSize = 13.sp, lineHeight = 17.sp, color = g.ink.copy(alpha = 0.65f))
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = g.ink.copy(alpha = 0.6f), modifier = Modifier.size(26.dp))
    }
}

/** Le lecteur en miniature, dessiné avec les mêmes réglages. Décoratif : muet pour TalkBack. */
@Composable
private fun PlayerPreview(layout: PlayerLayout, size: NowPlayingStyle, artwork: String?, modifier: Modifier) {
    val g = glassColors()
    val screen = LocalConfiguration.current
    // Mêmes proportions que le vrai lecteur : les boutons de l'aperçu grandissent avec les réglages (76 dp : barres système).
    val sizes = playerSizes(screen.screenWidthDp.dp - 40.dp, screen.screenHeightDp.dp - 76.dp, screen.fontScale, size, layout)
    val play = sizes.play / 3
    val skip = sizes.skip / 2.8f
    val bubbles = layout.glass == PlayerGlass.BUTTONS
    val bubble = if (bubbles) Modifier.clip(CircleShape).background(g.fill(0.16f)).border(1.dp, g.border, CircleShape) else Modifier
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
            Modifier.fillMaxWidth().then(if (layout.glass == PlayerGlass.PANEL) Modifier.clip(panel).background(g.fill(0.14f)).border(1.dp, g.border, panel) else Modifier).padding(8.dp),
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
                Box(bubble.size(skip), contentAlignment = Alignment.Center) { Glyph(Icons.Rounded.SkipPrevious, if (bubbles) skip * 0.6f else skip * 0.8f) }
                Box(if (bubbles) bubble.size(play) else Modifier.size(play).clip(CircleShape).background(g.ink), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = if (bubbles) g.ink else g.onInk, modifier = Modifier.size(play * 0.62f))
                }
                Box(bubble.size(skip), contentAlignment = Alignment.Center) { Glyph(Icons.Rounded.SkipNext, if (bubbles) skip * 0.6f else skip * 0.8f) }
            }
            if (layout.buttons.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(top = 7.dp), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
                PlayerButton.entries.filter { it in layout.buttons }.forEach { b ->
                    Box((if (bubbles) bubble else Modifier.clip(CircleShape).background(g.ink.copy(alpha = 0.10f))).padding(horizontal = 4.dp, vertical = 3.dp)) { Glyph(b.icon, sizes.chip / 4) }
                }
            }
        }
    }
}
