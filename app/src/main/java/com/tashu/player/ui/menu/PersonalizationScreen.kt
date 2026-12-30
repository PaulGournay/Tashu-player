package com.tashu.player.ui.menu

import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.Link
import com.tashu.player.ui.theme.BackgroundPreview
import com.tashu.player.ui.theme.LocalSpectrumAnalyzer
import com.tashu.player.ui.theme.rememberArtworkPalette
import com.tashu.player.ui.nowplaying.CoverVisualizer
import com.tashu.player.ui.nowplaying.MiniDisc
import com.tashu.player.ui.nowplaying.DancerGif
import com.tashu.player.ui.nowplaying.SeekTrack
import com.tashu.player.ui.nowplaying.LyricMark
import com.tashu.player.ui.nowplaying.readableOn
import com.tashu.player.ui.nowplaying.vivid
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tashu.player.domain.model.BackgroundStyle
import com.tashu.player.domain.model.DeckMode
import com.tashu.player.domain.model.ThemeColorSource
import com.tashu.player.domain.model.ThemeMode
import com.tashu.player.domain.model.ThemeSettings
import com.tashu.player.domain.model.ThemeStyle
import com.tashu.player.domain.model.UiStyle
import com.tashu.player.domain.model.VisualizerStyle
import com.tashu.player.domain.model.DancerChoice
import com.tashu.player.domain.model.SeekColor
import com.tashu.player.domain.model.SeekShape
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.layout.Spacer
import com.tashu.player.ui.MainViewModel
import com.tashu.player.ui.theme.AppBackground
import com.tashu.player.ui.theme.GlassBackdrop
import com.tashu.player.ui.theme.GlassCircle
import com.tashu.player.ui.theme.TashuTheme
import com.tashu.player.ui.theme.bubbleClickable
import com.tashu.player.ui.theme.glassColors
import com.tashu.player.ui.theme.glassSource
import com.tashu.player.ui.theme.isAppInDarkTheme
import com.tashu.player.ui.theme.liquidGlass
import com.tashu.player.ui.theme.rememberArtworkSeed
import com.tashu.player.ui.theme.rememberGlassBackdrop
import com.tashu.player.ui.theme.scrollEdgeBlur
import kotlin.math.roundToInt

/** Couleurs proposées pour le thème à couleur fixe ; la première est la couleur par défaut de l'app. */
private val FIXED_COLORS = listOf(
    0xFF4F6D7A, 0xFF3F51B5, 0xFF0B7A75, 0xFF2E7D32, 0xFF9E9D24,
    0xFFE6A23C, 0xFFD2601A, 0xFFC62828, 0xFFAD1457, 0xFF6A1B9A,
).map { Color(it) }

private const val SPEED_MIN = 0.25f
private const val SPEED_MAX = 3f
private const val SPEED_STEP = 0.25f

/** Personnalisation : tous les réglages d'apparence, par sections en verre, sur le fond choisi (aperçu en direct). */
@Composable
fun PersonalizationScreen(vm: MainViewModel, onBack: () -> Unit, onPlayerLayout: () -> Unit) {
    val theme by vm.themeSettings.collectAsStateWithLifecycle()
    val audio by vm.audioSettings.collectAsStateWithLifecycle()
    val artwork = vm.playing.collectAsStateWithLifecycle().value.artworkPath
    val seed by rememberArtworkSeed(artwork)
    val backdrop = rememberGlassBackdrop()
    val onChange: ((ThemeSettings) -> ThemeSettings) -> Unit = { vm.updateTheme(it) }

    TashuTheme(seed = seed) {
        val g = glassColors()
        val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Box(Modifier.fillMaxSize().background(g.base)) {
            Box(Modifier.fillMaxSize().glassSource(backdrop)) { AppBackground(artwork) }
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = status + 64.dp, bottom = nav + 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Section(backdrop, "Fond et nuage") { BackgroundSettings(theme, artwork, onChange) }
                Section(backdrop, "Thème") { ThemeSettingsSection(theme, onChange) }
                Section(backdrop, "Style") { StyleSettings(theme, onChange) }
                Section(backdrop, "Lecteur") {
                    Hint("Boutons visibles, infos affichées et taille de la pochette.")
                    GlassOption("Personnaliser le lecteur", selected = false, Modifier.fillMaxWidth(), onClick = onPlayerLayout)
                }
                Section(backdrop, "Paysage") { DeckSettings(theme, onChange) }
                Section(backdrop, "Visualiseur") { VisualizerSettings(theme, artwork, onChange) }
                Section(backdrop, "Barre de lecture") { SeekBarSettings(theme, artwork, onChange) }
                Section(backdrop, "Lecture") {
                    ToggleRow(
                        title = "Continuer après l'album",
                        subtitle = if (audio.continueAfterAlbum) "Enchaîne des morceaux proches : même artiste, même genre." else "La lecture s'arrête à la fin de l'album.",
                        checked = audio.continueAfterAlbum, enabled = true,
                    ) { v -> vm.updateAudio { it.copy(continueAfterAlbum = v) } }
                    ToggleRow(
                        title = "Précharger seulement en Wi-Fi",
                        subtitle = if (audio.preloadWifiOnly) "Sur données mobiles, seul le morceau suivant est préparé." else "Le morceau en cours et les 3 suivants sont téléchargés à l'avance.",
                        checked = audio.preloadWifiOnly, enabled = true,
                    ) { v -> vm.updateAudio { it.copy(preloadWifiOnly = v) } }
                }
            }
            Box(Modifier.fillMaxWidth().height(status + 84.dp).scrollEdgeBlur(backdrop))
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassCircle(backdrop, Icons.AutoMirrored.Rounded.ArrowBack, "Retour", onClick = onBack)
                Text(
                    "Personnalisation", fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp,
                    color = g.ink, modifier = Modifier.padding(start = 14.dp),
                )
            }
        }
    }
}

@Composable
internal fun Section(backdrop: GlassBackdrop, title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .liquidGlass(backdrop, corner = 28.dp, veil = 0.55f, lens = 24.dp, frost = 22.dp)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp, color = glassColors().ink)
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BackgroundSettings(theme: ThemeSettings, artwork: String?, onChange: ((ThemeSettings) -> ThemeSettings) -> Unit) {
    val minimal = theme.uiStyle == UiStyle.MINIMAL
    val cloud = !minimal && theme.background == BackgroundStyle.CLOUD
    val moving = cloud && theme.cloudAnimated
    Label("Fond")
    PreviewGrid(BackgroundStyle.entries, columns = 2, height = 96.dp) { bg, m, h ->
        PreviewTile(bg.label, !minimal && theme.background == bg, m, h, enabled = !minimal, onClick = { onChange { it.copy(background = bg) } }) {
            BackgroundPreview(bg, artwork, Modifier.fillMaxSize())
        }
    }
    Hint(
        if (minimal) "Le style Minimaliste garde son fond uni."
        else when (theme.background) {
            BackgroundStyle.CLOUD -> "Nappes de couleur qui dérivent doucement."
            BackgroundStyle.BLURRED_ARTWORK -> "La pochette en cours, très floutée."
            BackgroundStyle.ANIMATED_ARTWORK -> "Comme Spicy Lyrics : les couleurs de la pochette coulent et se mélangent, plus vite quand la musique est forte."
            BackgroundStyle.PLAIN -> "Un aplat qui suit le mode clair ou sombre."
        },
    )
    ToggleRow(
        title = "Nuage animé",
        subtitle = when {
            minimal -> "Le style Minimaliste garde son fond uni."
            !cloud -> "Seulement avec le fond Nuage vivant."
            theme.cloudAnimated -> "Les nappes dérivent et respirent."
            else -> "Image fixe, sans animation (économise la batterie)."
        },
        checked = theme.cloudAnimated, enabled = cloud,
    ) { v -> onChange { it.copy(cloudAnimated = v) } }

    val off = when {
        minimal -> "Le style Minimaliste garde son fond uni."
        !cloud -> "Seulement avec le Nuage vivant animé."
        !moving -> "Nuage immobile : activez Nuage animé."
        else -> null
    }
    SliderRow("Vitesse", theme.cloudSpeed, enabled = moving, hint = off ?: "Lent à gauche, rapide à droite ; 1× = vitesse d'origine.") { v ->
        onChange { it.copy(cloudSpeed = v) }
    }
    ToggleRow(
        title = "Réagit à la musique",
        subtitle = off ?: "Le nuage pulse sur la musique jouée par Tashu.",
        checked = theme.cloudReactsToMusic, enabled = moving,
    ) { v -> onChange { it.copy(cloudReactsToMusic = v) } }
    val reacting = moving && theme.cloudReactsToMusic
    SliderRow(
        "Intensité", theme.cloudMusicIntensity, enabled = reacting,
        hint = off ?: if (!reacting) "Activez Réagit à la musique." else "Discret à gauche, très marqué à droite ; 1× = réglage d'origine.",
    ) { v -> onChange { it.copy(cloudMusicIntensity = v) } }
}

@Composable
private fun SliderRow(label: String, value: Float, enabled: Boolean, hint: String, onChange: (Float) -> Unit) {
    val g = glassColors()
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 15.sp, color = g.ink.copy(alpha = if (enabled) 1f else 0.45f), modifier = Modifier.weight(1f))
            Text(
                "%.2f".format(value).trimEnd('0').trimEnd('.', ',') + "×",
                fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = g.ink.copy(alpha = if (enabled) 0.9f else 0.45f),
            )
        }
        Slider(
            value = value,
            onValueChange = { v ->
                val snapped = (v / SPEED_STEP).roundToInt() * SPEED_STEP
                if (snapped != value) onChange(snapped)
            },
            valueRange = SPEED_MIN..SPEED_MAX,
            steps = ((SPEED_MAX - SPEED_MIN) / SPEED_STEP).roundToInt() - 1,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = Color.White, activeTrackColor = Color(0xFF34C759), inactiveTrackColor = g.line(0.16f),
                activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent,
                disabledThumbColor = g.line(0.35f), disabledActiveTrackColor = g.line(0.22f), disabledInactiveTrackColor = g.line(0.10f),
                disabledActiveTickColor = Color.Transparent, disabledInactiveTickColor = Color.Transparent,
            ),
        )
        Text(hint, fontSize = 12.sp, color = g.ink.copy(alpha = 0.55f))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemeSettingsSection(theme: ThemeSettings, onChange: ((ThemeSettings) -> ThemeSettings) -> Unit) {
    Label("Mode")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        ThemeMode.entries.forEach { mode ->
            GlassOption(mode.label, theme.mode == mode, Modifier.weight(1f)) { onChange { it.copy(mode = mode) } }
        }
    }

    Label("Couleur")
    val sources = ThemeColorSource.entries.filter { it != ThemeColorSource.WALLPAPER || Build.VERSION.SDK_INT >= 31 }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        sources.forEach { source -> GlassOption(source.label, theme.colorSource == source) { onChange { it.copy(colorSource = source) } } }
    }
    if (theme.colorSource == ThemeColorSource.FIXED) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FIXED_COLORS.forEach { color -> Swatch(color, selected = theme.fixedColor == color.toArgb()) { onChange { it.copy(fixedColor = color.toArgb()) } } }
        }
    }

    Label("Style des couleurs")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ThemeStyle.entries.forEach { style -> GlassOption(style.label, theme.style == style) { onChange { it.copy(style = style) } } }
    }

    val dark = isAppInDarkTheme()
    ToggleRow(
        title = "Noir pur",
        subtitle = if (dark) "Fond noir et nuage discret (écrans OLED)" else "Sans effet en mode clair",
        checked = theme.amoled, enabled = dark,
    ) { v -> onChange { it.copy(amoled = v) } }
}

@Composable
private fun StyleSettings(theme: ThemeSettings, onChange: ((ThemeSettings) -> ThemeSettings) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        UiStyle.entries.forEach { st ->
            GlassOption(st.label, theme.uiStyle == st, Modifier.weight(1f)) { onChange { it.copy(uiStyle = st) } }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeckSettings(theme: ThemeSettings, onChange: ((ThemeSettings) -> ThemeSettings) -> Unit) {
    Label("En paysage")
    // Largeur selon le texte (à parts égales, « Walkman » était coupé) ; passe à la ligne si la police est agrandie.
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        DeckMode.entries.forEach { m ->
            GlassOption(m.label, theme.deckMode == m) { onChange { it.copy(deckMode = m) } }
        }
    }
    Hint(
        when (theme.deckMode) {
            DeckMode.CD -> "Le disque sort de la pochette et part dans la platine 3D."
            DeckMode.WALKMAN -> "Des cassettes à la place des pochettes ; la cassette touchée entre dans le walkman."
            DeckMode.FLIP -> "La pochette se retourne et affiche la liste des titres, comme sur iOS 3."
            DeckMode.LYRICS -> "Le morceau en cours, façon Apple Music : pochette à gauche, paroles synchronisées en grand à droite."
        },
    )
}

@Composable
private fun SeekBarSettings(theme: ThemeSettings, artwork: String?, onChange: ((ThemeSettings) -> ThemeSettings) -> Unit) {
    val g = glassColors()
    val palette by rememberArtworkPalette(artwork)
    val artColor = palette.takeIf { it.isNotEmpty() }?.let { readableOn(vivid(it).first(), g.dark) } ?: g.ink
    val sampleMarks = remember { listOf(LyricMark(0.12f, 0f), LyricMark(0.3f, 0.45f), LyricMark(0.45f, 0.6f), LyricMark(0.75f, 0f)) }
    Label("Couleur")
    PreviewGrid(SeekColor.entries, columns = 2, height = 44.dp) { c, m, h ->
        PreviewTile(c.label, theme.seekColor == c, m, h, onClick = { onChange { it.copy(seekColor = c) } }) {
            SeekTrack(0.62f, true, theme.seekShape, if (c == SeekColor.THEME) g.ink else artColor, g.line(0.18f), null,
                if (theme.seekLyricMarks) sampleMarks else emptyList(), Modifier.align(Alignment.Center).padding(horizontal = 12.dp))
        }
    }
    Label("Forme")
    PreviewGrid(SeekShape.entries, columns = 3, height = 44.dp) { sh, m, h ->
        PreviewTile(sh.label, theme.seekShape == sh, m, h, onClick = { onChange { it.copy(seekShape = sh) } }) {
            SeekTrack(0.62f, true, sh, if (theme.seekColor == SeekColor.THEME) g.ink else artColor, g.line(0.18f), null,
                if (theme.seekLyricMarks) sampleMarks else emptyList(), Modifier.align(Alignment.Center).padding(horizontal = 10.dp))
        }
    }
    Hint(
        when (theme.seekShape) {
            SeekShape.LINE -> "Un trait simple."
            SeekShape.WAVE -> "La partie écoutée ondule comme sur un Pixel : une crête par temps (BPM du morceau), plus haute sur les basses."
            SeekShape.SPECTRUM -> "La partie écoutée devient un petit égaliseur qui bouge avec le son."
        },
    )
    ToggleRow(
        title = "Repères des paroles",
        subtitle = "Un trait au début de chaque ligne de paroles synchronisées ; les refrains (lignes qui reviennent) sont soulignés.",
        checked = theme.seekLyricMarks, enabled = true,
    ) { v -> onChange { it.copy(seekLyricMarks = v) } }
}

@Composable
private fun VisualizerSettings(theme: ThemeSettings, artwork: String?, onChange: ((ThemeSettings) -> ThemeSettings) -> Unit) {
    Label("Au dos de la pochette")
    // Aperçus réels (ils bougent avec la musique en cours).
    val analyzer = LocalSpectrumAnalyzer.current
    PreviewGrid(VisualizerStyle.entries, columns = 3, height = 96.dp) { v, m, h ->
        PreviewTile(v.label, theme.visualizer == v, m, h, onClick = { onChange { it.copy(visualizer = v) } }) {
            CoverVisualizer(v, artwork, analyzer, Modifier.fillMaxSize(), lyricLine = null, title = "♪", artist = "")
        }
    }
    Hint(
        when (theme.visualizer) {
            VisualizerStyle.DISC -> "Un vinyle tourne avec la pochette en étiquette ; ses sillons s'allument avec les fréquences, graves au centre."
            VisualizerStyle.LIQUID -> "La pochette reste nette ; chaque coup de basse y lâche une onde, comme une goutte dans l'eau."
            VisualizerStyle.SCOPE -> "Le signal gauche / droite en trait lumineux : un son mono fait une ligne, une large stéréo une forme ronde."
            VisualizerStyle.LYRICS -> "La ligne de paroles en cours en très grand, qui frappe sur les basses. Sans paroles : le titre."
            VisualizerStyle.CLOUD -> "Des fumées aux couleurs de la pochette, soufflées par les basses et étirées par les aigus."
        },
    )
    Hint("Touchez la pochette dans le lecteur pour l'afficher.")
    Row(verticalAlignment = Alignment.CenterVertically) {
        // Aperçu : le petit disque, ou la pochette carrée.
        if (theme.miniDisc) MiniDisc(artwork, null, playing = true, modifier = Modifier.size(44.dp))
        else coil.compose.AsyncImage(
            model = artwork, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(glassColors().fill(0.08f)),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
    ToggleRow(
        title = "Mini lecteur en disque",
        subtitle = if (theme.miniDisc) "La pochette du mini lecteur devient un petit vinyle qui fait un tour par temps (33 tours sans BPM connu)."
        else "La pochette du mini lecteur reste carrée.",
        checked = theme.miniDisc, enabled = true,
    ) { v -> onChange { it.copy(miniDisc = v) } }
        }
    }
    Label("Danseur sur la barre de lecture")
    PreviewGrid(DancerChoice.entries, columns = 3, height = 72.dp) { d, m, h ->
        PreviewTile(d.label, theme.dancer == d, m, h, onClick = { onChange { it.copy(dancer = d) } }) {
            val gif = d.specs(theme.dancerGifUrl, theme.dancerPixelated).firstOrNull()
            when {
                gif != null -> DancerGif(gif.url, playing = true, pixelated = gif.pixelated, modifier = Modifier.fillMaxSize().padding(6.dp))
                d == DancerChoice.NONE -> Text("—", color = glassColors().ink.copy(alpha = 0.4f), fontSize = 22.sp, modifier = Modifier.align(Alignment.Center))
                else -> Icon(Icons.Rounded.Link, contentDescription = null, tint = glassColors().ink.copy(alpha = 0.6f), modifier = Modifier.align(Alignment.Center).size(28.dp))
            }
        }
    }
    Hint(
        when (theme.dancer) {
            DancerChoice.NONE -> "Pas de danseur."
            DancerChoice.SONIC -> "Sonic en pixel art danse au bout droit de la barre."
            DancerChoice.HAMSTERS -> "Deux bandes de hamsters dansent, une à chaque bout de la barre."
            DancerChoice.CAT -> "Un chat passe la tête au bout droit de la barre."
            DancerChoice.CUSTOM -> "Le GIF de votre choix, au bout droit de la barre."
        } + when (theme.dancer) {
            DancerChoice.NONE -> ""
            DancerChoice.CUSTOM -> " Il ne danse que pendant la lecture ; le GIF est téléchargé une fois puis gardé."
            DancerChoice.CAT -> " Il hoche la tête au tempo du morceau (tag BPM) et se recale sur les basses."
            else -> " Ils ne dansent que pendant la lecture."
        },
    )
    if (theme.dancer == DancerChoice.CUSTOM) {
        val g = glassColors()
        // Texte local : on n'écrit les réglages qu'à chaque modification, sans perdre le curseur.
        var url by remember { mutableStateOf(theme.dancerGifUrl) }
        OutlinedTextField(
            value = url,
            onValueChange = { v -> url = v; onChange { it.copy(dancerGifUrl = v.trim()) } },
            label = { Text("Adresse du GIF") },
            placeholder = { Text("https://…/danse.gif", color = g.ink.copy(alpha = 0.4f)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = g.ink, unfocusedTextColor = g.ink,
                focusedBorderColor = g.ink.copy(alpha = 0.6f), unfocusedBorderColor = g.border,
                focusedLabelColor = g.ink.copy(alpha = 0.8f), unfocusedLabelColor = g.ink.copy(alpha = 0.6f),
                cursorColor = g.ink,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Hint("Collez le lien d'un GIF (Giphy, Tenor : appui long sur le GIF › Copier l'adresse de l'image).")
        ToggleRow(
            title = "Pixels nets",
            subtitle = if (theme.dancerPixelated) "Agrandi sans flou : idéal pour le pixel art." else "Agrandi avec lissage.",
            checked = theme.dancerPixelated, enabled = true,
        ) { v -> onChange { it.copy(dancerPixelated = v) } }
    }
}

/** Grille d'options à aperçu : [columns] par rangée, cases vides pour compléter la dernière. */
@Composable
private fun <T> PreviewGrid(items: List<T>, columns: Int, height: Dp, tile: @Composable (T, Modifier, Dp) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { tile(it, Modifier.weight(1f), height) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/**
 * Option avec aperçu : une vignette qui montre le rendu réel (avec la pochette en cours), son nom dessous ;
 * l'option choisie est entourée.
 */
@Composable
private fun PreviewTile(
    label: String, selected: Boolean, modifier: Modifier, previewHeight: Dp, enabled: Boolean = true, onClick: () -> Unit,
    preview: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
) {
    val g = glassColors()
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier
            .then(if (enabled) Modifier.bubbleClickable(pressedScale = 0.95f, onClick = onClick) else Modifier.alpha(0.4f)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.fillMaxWidth().height(previewHeight)
                .clip(shape)
                .background(g.fill(0.06f))
                .border(if (selected) 2.5.dp else 1.dp, if (selected) g.ink else g.border, shape),
        ) { preview() }
        Text(
            label, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1,
            color = g.ink.copy(alpha = if (selected) 1f else 0.75f), modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** Pastille de choix en verre, partagée par toutes les options. */
@Composable
internal fun GlassOption(label: String, selected: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val g = glassColors()
    Text(
        label,
        fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
        color = if (selected) g.onInk else g.ink.copy(alpha = 0.9f),
        textAlign = TextAlign.Center,
        modifier = modifier
            .then(if (enabled) Modifier.bubbleClickable(pressedScale = 0.92f, onClick = onClick) else Modifier.alpha(0.4f))
            .clip(CircleShape)
            .background(if (selected) g.ink.copy(alpha = 0.92f) else g.fill(0.08f))
            .border(1.dp, if (selected) Color.Transparent else g.border, CircleShape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
internal fun ToggleRow(title: String, subtitle: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    val g = glassColors()
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, fontSize = 15.sp, color = g.ink.copy(alpha = if (enabled) 1f else 0.45f))
            Text(subtitle, fontSize = 12.sp, color = g.ink.copy(alpha = 0.55f))
        }
        Switch(
            checked = checked, onCheckedChange = onChange, enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF34C759), checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = Color.White, uncheckedTrackColor = g.line(0.16f), uncheckedBorderColor = Color.Transparent,
                disabledCheckedThumbColor = Color.White, disabledCheckedTrackColor = g.line(0.16f), disabledCheckedBorderColor = Color.Transparent,
                disabledUncheckedThumbColor = Color.White, disabledUncheckedTrackColor = g.line(0.10f), disabledUncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}

@Composable
internal fun Label(text: String) {
    Text(text.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = glassColors().ink.copy(alpha = 0.5f), modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun Hint(text: String) {
    Text(text, fontSize = 12.sp, color = glassColors().ink.copy(alpha = 0.55f))
}

@Composable
private fun Swatch(color: Color, selected: Boolean, onClick: () -> Unit) {
    val g = glassColors()
    Box(
        Modifier
            .bubbleClickable(onClick = onClick)
            .size(34.dp)
            .clip(CircleShape)
            .background(color)
            .border(if (selected) 2.dp else 1.dp, if (selected) g.ink else g.line(0.2f), CircleShape)
            .semantics { contentDescription = "Couleur du thème" },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
    }
}
