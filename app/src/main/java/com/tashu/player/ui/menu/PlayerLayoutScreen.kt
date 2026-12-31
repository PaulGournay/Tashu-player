package com.tashu.player.ui.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.tashu.player.domain.model.NowPlayingStyle
import com.tashu.player.domain.model.PlayerButton
import com.tashu.player.domain.model.PlayerGlass
import com.tashu.player.domain.model.PlayerLayout
import com.tashu.player.ui.MainViewModel
import com.tashu.player.ui.nowplaying.icon
import com.tashu.player.ui.nowplaying.PlayerSizes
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
    val saved = vm.themeSettings.collectAsStateWithLifecycle().value.player
    // Hauteur en cours de réglage : l'aperçu suit le doigt, l'enregistrement attend qu'il se lève.
    var dragged by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(saved.controlsHeight) { dragged = null }
    val layout = dragged?.let { saved.copy(controlsHeight = it) } ?: saved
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
                    Section(backdrop, "Hauteur des boutons") {
                        val sizes = screenSizes(layout, size)
                        val usable = sizes.room > 8.dp
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Slider(
                                value = if (usable) sizes.lift / sizes.room else 0f,
                                onValueChange = { dragged = it },
                                onValueChangeFinished = { dragged?.let { v -> change { it.copy(controlsHeight = v) } } },
                                enabled = usable,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White, activeTrackColor = Color(0xFF34C759), inactiveTrackColor = g.line(0.16f),
                                    disabledThumbColor = g.line(0.35f), disabledActiveTrackColor = g.line(0.22f), disabledInactiveTrackColor = g.line(0.10f),
                                ),
                                modifier = Modifier.weight(1f).semantics { contentDescription = "Hauteur des boutons" },
                            )
                            GlassOption("Auto", selected = layout.controlsHeight == null) { dragged = null; change { it.copy(controlsHeight = null) } }
                        }
                        Hint(if (usable) "À gauche, tout en bas. À droite, juste sous la pochette." else "Pas de place libre : réduis la pochette ou enlève des boutons.")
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

/** Tailles du vrai lecteur pour ces réglages, calculées depuis cet écran-ci (76 dp : barres système, 40 dp : marges). */
@Composable
private fun screenSizes(layout: PlayerLayout, size: NowPlayingStyle, fontScale: Float = LocalConfiguration.current.fontScale): PlayerSizes {
    val (w, h) = playerScreen()
    return playerSizes(w - 40.dp, h - 76.dp, fontScale, size, layout)
}

/** Écran du lecteur, toujours debout. */
@Composable
private fun playerScreen(): Pair<Dp, Dp> = LocalConfiguration.current.let { minOf(it.screenWidthDp, it.screenHeightDp).dp to maxOf(it.screenWidthDp, it.screenHeightDp).dp }

private val PREVIEW_HEIGHT = 300.dp

/**
 * Le lecteur en miniature : dessiné aux dimensions du vrai, puis réduit par la densité à [PREVIEW_HEIGHT].
 * Proportions, tailles et hauteur des commandes sont donc celles du vrai lecteur. Décoratif : muet pour TalkBack.
 */
@Composable
private fun PlayerPreview(layout: PlayerLayout, size: NowPlayingStyle, artwork: String?, modifier: Modifier) {
    val (width, height) = playerScreen()
    // Le texte de la miniature ignore la taille de police du téléphone.
    val sizes = screenSizes(layout, size, fontScale = 1f)
    val density = LocalDensity.current.density * (PREVIEW_HEIGHT / height)
    Box(modifier.clearAndSetSemantics { }) {
        CompositionLocalProvider(LocalDensity provides Density(density)) { PreviewScreen(layout, size, sizes, artwork, Modifier.size(width, height)) }
    }
}

@Composable
private fun PreviewScreen(layout: PlayerLayout, size: NowPlayingStyle, sizes: PlayerSizes, artwork: String?, modifier: Modifier) {
    val g = glassColors()
    val line = 2.5.dp
    val bubbles = layout.glass == PlayerGlass.BUTTONS
    val bubble = if (bubbles) Modifier.clip(CircleShape).background(g.fill(0.16f)).border(line, g.border, CircleShape) else Modifier
    val shape = RoundedCornerShape(56.dp)

    @Composable
    fun Glyph(icon: ImageVector, side: Dp, alpha: Float = 0.85f) = Icon(icon, contentDescription = null, tint = g.ink.copy(alpha = alpha), modifier = Modifier.size(side))

    @Composable
    fun Command(icon: ImageVector, side: Dp, glyph: Float) = Box(bubble.size(side), contentAlignment = Alignment.Center) { Glyph(icon, side * glyph) }

    Column(modifier.clip(shape).background(g.fill(0.10f)).border(line, g.border, shape).padding(start = 20.dp, end = 20.dp, top = 38.dp, bottom = 38.dp)) {
        Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            Glyph(Icons.Rounded.KeyboardArrowDown, 36.dp)
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { if (layout.showAlbum) Text("Album", fontSize = 20.sp, lineHeight = 24.sp, color = g.ink) }
            Glyph(Icons.Rounded.MoreHoriz, 36.dp)
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
            val art = Modifier.size(minOf(maxWidth * size.artScale, maxHeight)).clip(RoundedCornerShape(20.dp)).background(g.ink.copy(alpha = 0.18f))
            if (artwork != null) AsyncImage(model = artwork, contentDescription = null, contentScale = ContentScale.Crop, modifier = art) else Box(art)
        }
        val panel = RoundedCornerShape(32.dp)
        Column(
            Modifier.fillMaxWidth().padding(bottom = 8.dp + sizes.lift)
                .then(if (layout.glass == PlayerGlass.PANEL) Modifier.clip(panel).background(g.fill(0.14f)).border(line, g.border, panel).padding(horizontal = 20.dp) else Modifier)
                .padding(vertical = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Titre du morceau", fontSize = 25.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, color = g.ink, maxLines = 1)
                    Text("Artiste", fontSize = 19.sp, lineHeight = 22.sp, color = g.ink.copy(alpha = 0.65f), maxLines = 1)
                    if (layout.showAudioInfo) Text("FLAC  44.1 kHz", fontSize = 15.sp, lineHeight = 20.sp, color = g.ink.copy(alpha = 0.45f), maxLines = 1)
                }
                if (layout.showHeart) Glyph(Icons.Rounded.Favorite, 30.dp)
            }
            Box(Modifier.padding(top = 10.dp).height(52.dp), contentAlignment = Alignment.CenterStart) {
                Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(g.ink.copy(alpha = 0.2f))) {
                    Box(Modifier.fillMaxWidth(0.4f).fillMaxHeight().background(g.ink))
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Command(Icons.Rounded.Shuffle, sizes.side, 0.5f)
                Command(Icons.Rounded.SkipPrevious, sizes.skip, if (bubbles) 0.57f else 0.7f)
                Box(if (bubbles) bubble.size(sizes.play) else Modifier.size(sizes.play).clip(CircleShape).background(g.ink), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = if (bubbles) g.ink else g.onInk, modifier = Modifier.size(sizes.play * 0.55f))
                }
                Command(Icons.Rounded.SkipNext, sizes.skip, if (bubbles) 0.57f else 0.7f)
                Command(Icons.Rounded.Repeat, sizes.side, 0.5f)
            }
            if (layout.buttons.isNotEmpty()) Row(
                Modifier.fillMaxWidth().padding(top = lerp(10.dp, 18.dp, sizes.grow)).height(sizes.chip),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                PlayerButton.entries.filter { it in layout.buttons }.forEach { b ->
                    Box((if (bubbles) bubble else Modifier.clip(CircleShape).background(g.ink.copy(alpha = 0.10f))).size(sizes.chip), contentAlignment = Alignment.Center) { Glyph(b.icon, sizes.chip * 0.55f) }
                }
            }
        }
    }
}
