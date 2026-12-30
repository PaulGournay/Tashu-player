package com.tashu.player.ui.nowplaying

import androidx.compose.animation.SizeTransform
import com.tashu.player.ui.theme.PlayPauseIcon
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import com.tashu.player.ui.navigation.LocalOpenDeck
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.media3.common.MediaItem
import com.tashu.player.ui.theme.bubbleSpring
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.style.TextAlign
import com.tashu.player.ui.theme.AppBackground
import com.tashu.player.ui.theme.glassColors
import com.tashu.player.ui.theme.GlassBackdrop
import com.tashu.player.ui.theme.glassSource
import com.tashu.player.ui.theme.liquidGlass
import com.tashu.player.ui.theme.rememberGlassBackdrop
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.border
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.tashu.player.ui.theme.GlassCircle
import com.tashu.player.ui.theme.bubbleClickable
import com.tashu.player.ui.theme.bubbleScale
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import com.tashu.player.ui.coverflow.ImmersiveSystemBars
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.foundation.basicMarquee
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.runtime.mutableIntStateOf
import com.tashu.player.domain.model.PlayerButton
import com.tashu.player.domain.model.PlayerLayout
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Close
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.tashu.player.domain.model.PlayerGlass
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.foundation.layout.offset
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.tashu.player.domain.model.NowPlayingStyle
import com.tashu.player.domain.repository.LyricsState
import com.tashu.player.domain.model.DeckMode
import com.tashu.player.playback.AudioInfo
import com.tashu.player.playback.MediaItemMapper
import com.tashu.player.playback.MusicPlaybackService
import com.tashu.player.ui.theme.rememberArtworkPalette
import com.tashu.player.domain.model.SeekColor
import com.tashu.player.domain.lyrics.ParsedLyrics
import com.tashu.player.playback.PlayerUiState
import com.tashu.player.playback.QueueOrigin
import com.tashu.player.ui.library.AddToPlaylistSheet
import com.tashu.player.ui.library.ArtistCredit
import com.tashu.player.ui.library.toastAdded
import androidx.compose.ui.platform.LocalContext
import com.tashu.player.ui.theme.TashuTheme
import com.tashu.player.ui.theme.LocalThemeSettings
import com.tashu.player.ui.theme.rememberArtworkSeed

/**
 * Lecteur plein écran. Le thème entier est régénéré depuis la pochette courante.
 * Allégé par défaut ; ce qu'il montre se règle dans « Personnaliser le lecteur » ([PlayerLayout]), le reste est dans « … ».
 */
@Composable
fun NowPlayingScreen(
    onClose: () -> Unit,
    onOpenArtist: (String) -> Unit,
    vm: NowPlayingViewModel = hiltViewModel(),
    /** Absent quand la vue Paroles recouvre toute l'appli en paysage (rien à réduire : on revient en portrait). */
    sheet: PlayerSheetState? = null,
    onPersonalize: () -> Unit = {},
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val style by vm.style.collectAsStateWithLifecycle()
    val lyrics by vm.lyrics.collectAsStateWithLifecycle()
    val lyricsSearch by vm.search.collectAsStateWithLifecycle()
    val lyricsOnline by vm.lyricsOnline.collectAsStateWithLifecycle()
    val lyricsScale by vm.lyricsFontScale.collectAsStateWithLifecycle()
    val lyricsFullScale by vm.lyricsFullscreenFontScale.collectAsStateWithLifecycle()
    val rating by vm.rating.collectAsStateWithLifecycle()
    val artworkPath = state.metadata.artworkUri?.path
    val seed by rememberArtworkSeed(artworkPath)
    var showLyrics by rememberSaveable { mutableStateOf(false) }
    var showQueue by rememberSaveable { mutableStateOf(false) }
    var coverFlipped by rememberSaveable { mutableStateOf(false) }
    var fullscreenLyrics by rememberSaveable { mutableStateOf(false) }
    var addingToPlaylist by rememberSaveable { mutableStateOf(false) }
    var showEq by rememberSaveable { mutableStateOf(false) }
    var showSleep by rememberSaveable { mutableStateOf(false) }
    var showMenu by rememberSaveable { mutableStateOf(false) }
    val layout = LocalThemeSettings.current.player
    val openDeck = LocalOpenDeck.current
    val notice by vm.notice.collectAsStateWithLifecycle()
    val audio by vm.audioSettings.collectAsStateWithLifecycle()
    val hasStems by vm.hasStems.collectAsStateWithLifecycle()
    val stemMode by vm.stems.enabled.collectAsStateWithLifecycle()
    val stemsOn = hasStems && stemMode

    // Boutons secondaires possibles pour ce morceau : sur le lecteur ou dans « … », selon les réglages.
    val actions = buildList {
        add(PlayerAction(PlayerButton.LYRICS, showLyrics || lyrics.state is LyricsState.Found) { showLyrics = !showLyrics })
        // Sous les paroles, le mode stems reste allumé (karaoké) : le bouton ramène alors le disque.
        if (hasStems) add(PlayerAction(PlayerButton.STEMS, stemsOn) {
            if (stemsOn && !showLyrics) vm.stems.setEnabled(false) else { showLyrics = false; vm.stems.setEnabled(true) }
        })
        add(PlayerAction(PlayerButton.QUEUE, false) { showQueue = true })
        add(PlayerAction(PlayerButton.PLAYLIST, false) { addingToPlaylist = true })
        add(PlayerAction(PlayerButton.SLEEP, state.sleep != null) { showSleep = true })
        add(PlayerAction(PlayerButton.EQUALIZER, audio.geqEnabled) { showEq = true })
        openDeck?.let { add(PlayerAction(PlayerButton.FULLSCREEN, false, it)) }
    }

    @Composable
    fun lyricsPanel(fullscreen: Boolean, modifier: Modifier) = LyricsPanel(
        ui = lyrics, player = state,
        fontScale = if (fullscreen) lyricsFullScale else lyricsScale,
        onlineEnabled = lyricsOnline, fullscreen = fullscreen,
        onSeek = { vm.player.seekTo(it) }, onShift = { vm.shiftLyrics(it) }, onSearch = { vm.openSearch() },
        onIgnore = { vm.ignoreLyrics() }, onReset = { vm.resetLyrics() }, onToggleOnline = { vm.setLyricsOnline(it) },
        onFontScale = { vm.setLyricsFontScale(fullscreen, it) },
        onFullscreen = if (fullscreen) null else ({ fullscreenLyrics = true }),
        modifier = modifier,
    )

    val haze = rememberGlassBackdrop()
    // Même esprit « Liquid Glass » que l'accueil : fond choisi dans le menu, commandes sur verre.
    TashuTheme(seed = seed) {
        val g = glassColors()
        CompositionLocalProvider(LocalContentColor provides g.ink) {
            // Téléphone tourné : vue façon Apple Music (pochette à gauche, paroles synchronisées à droite).
            // Sur tablette, le lecteur garde sa forme de téléphone : cette vue ne sert qu'au plein écran (sheet == null).
            val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
            val tabletPlayer = LocalConfiguration.current.smallestScreenWidthDp >= 600 && sheet != null
            if (landscape && !tabletPlayer && LocalThemeSettings.current.deckMode == DeckMode.LYRICS) {
                LandscapeNowPlaying(
                    state = state, artworkPath = artworkPath, lyrics = lyrics, haze = haze,
                    artworkModifier = Modifier.swipeToSkip(vm.player, state.mediaId),
                    onClose = onClose.takeIf { sheet != null }, onSeek = { vm.player.seekTo(it) },
                    onPrevious = { vm.player.previous() }, onPlayPause = { vm.player.togglePlay() }, onNext = { vm.player.next() },
                    lyricsPanel = { m ->
                        LyricsPanel(
                            ui = lyrics, player = state, fontScale = lyricsFullScale, onlineEnabled = lyricsOnline, fullscreen = true,
                            onSeek = { vm.player.seekTo(it) }, onShift = { vm.shiftLyrics(it) }, onSearch = { vm.openSearch() },
                            onIgnore = { vm.ignoreLyrics() }, onReset = { vm.resetLyrics() }, onToggleOnline = { vm.setLyricsOnline(it) },
                            onFontScale = { vm.setLyricsFontScale(true, it) }, onFullscreen = null, modifier = m, showHeader = false,
                        )
                    },
                )
                return@CompositionLocalProvider
            }
            SideEffect { sheet?.artShown = !showLyrics && !coverFlipped && !stemsOn }
            val density = LocalDensity.current
            val collapseDrag = if (sheet == null) Modifier else Modifier.draggable(
                state = rememberDraggableState { sheet.dragBy(it) },
                orientation = Orientation.Vertical,
                enabled = !showQueue && !showSleep && !showMenu && !fullscreenLyrics,
                onDragStarted = { sheet.startDrag() },
                onDragStopped = { velocity -> with(density) { sheet.settle(velocity, SWIPE_FLING_DP_PER_S.toPx(), SWIPE_MIN_DISTANCE.toPx()) } },
            )
            // Tablette en paysage : grande pochette à gauche, commandes à droite.
            val wide = landscape && tabletPlayer

            @Composable
            fun topBar() {
                Box(Modifier.sheetContent(sheet)) {
                    TopBar(
                        haze = haze,
                        onClose = onClose,
                        album = state.metadata.albumTitle?.toString()?.takeIf { layout.showAlbum },
                        onMenu = { showMenu = true },
                    )
                }
            }

            @Composable
            fun artOrLyrics(modifier: Modifier) {
                AnimatedContent(
                    targetState = when { showLyrics -> Stage.LYRICS; stemsOn -> Stage.STEMS; else -> Stage.ARTWORK },
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    modifier = modifier,
                    label = "artOrLyrics",
                ) { stage ->
                    if (stage == Stage.LYRICS) {
                        lyricsPanel(fullscreen = false, Modifier.fillMaxSize().sheetContent(sheet))
                    } else if (stage == Stage.STEMS) {
                        val mix by vm.stems.mix.collectAsStateWithLifecycle()
                        StemDisc(
                            mix = mix, meters = { vm.stems.meters }, artworkPath = artworkPath,
                            playing = state.isPlaying, playRequested = state.playRequested, loading = state.isBuffering && state.playRequested,
                            onChange = vm.stems::change, onPlayPause = { vm.player.togglePlay() },
                            modifier = Modifier.fillMaxSize().padding(vertical = 12.dp).sheetContent(sheet),
                        )
                    } else {
                        // Plus grand carré qui tient dans la zone restante (largeur ET hauteur).
                        BoxWithConstraints(Modifier.fillMaxSize().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                            val scale = if (wide && style == NowPlayingStyle.CLASSIC) 1f else style.artScale
                            // Toucher la pochette : elle se retourne sur le visualiseur (et inversement).
                            FlippableArtwork(
                                flipped = coverFlipped,
                                onToggle = { coverFlipped = !coverFlipped },
                                modifier = Modifier.size(minOf(maxWidth * scale, maxHeight)).sheetArtworkTarget(sheet).swipeToSkip(vm.player, state.mediaId),
                                front = { Artwork(artworkPath, Modifier.fillMaxSize()) },
                                back = {
                                    // Ligne de paroles en cours, recalculée seulement quand elle change.
                                    val parsed = lyrics.parsed
                                    val livePos by rememberLivePosition(state.positionMs, state.isPlaying)
                                    val line by remember(parsed) {
                                        derivedStateOf { parsed?.takeIf { it.synced }?.let { p -> p.lines.getOrNull(p.indexAt(livePos))?.text } }
                                    }
                                    CoverVisualizer(
                                        style = LocalThemeSettings.current.visualizer,
                                        artworkPath = artworkPath, analyzer = vm.spectrum, modifier = Modifier.fillMaxSize(),
                                        lyricLine = line,
                                        title = state.metadata.title?.toString().orEmpty(),
                                        artist = state.metadata.artist?.toString().orEmpty(),
                                    )
                                },
                            )
                        }
                    }
                }
            }

            @Composable
            fun controls(modifier: Modifier, sizes: PlayerSizes) {
                // Hauteur fixe quel que soit le morceau (titre long, message, chargement) : la pochette prend le reste et ne bouge pas.
                Column(
                    modifier
                        .sheetContent(sheet)
                        .padding(bottom = 8.dp + sizes.lift * 0.5f)
                        .then(if (layout.glass == PlayerGlass.PANEL) Modifier.liquidGlass(haze, corner = 32.dp, veil = 0.18f, lens = 28.dp).padding(horizontal = 20.dp) else Modifier)
                        .padding(vertical = 16.dp),
                ) {
                    TitleBlock(state, style, notice, rating, onRate = if (layout.showHeart) ({ vm.rate(it) }) else null, onOpenArtist = onOpenArtist)
                    if (layout.showAudioInfo) SignalPath(if (stemsOn) state.audio.copy(codec = "Stems", bitDepth = null, channels = 2) else state.audio)
                    Spacer(Modifier.height(10.dp))
                    SeekBar(state, onSeek = { vm.player.seekTo(it) }, lyrics = lyrics.parsed)
                    val buttonGlass = haze.takeIf { layout.glass == PlayerGlass.BUTTONS }
                    Spacer(Modifier.height(sizes.lift * 0.25f))
                    Transport(state, vm, buttonGlass, sizes)
                    Spacer(Modifier.height(sizes.lift * 0.25f))
                    // Hauteur réservée même si le morceau n'a pas de stems : la pochette ne change pas de taille.
                    if (layout.buttons.isNotEmpty()) Row(
                        Modifier.fillMaxWidth().padding(top = 10.dp).height(sizes.chip),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    ) {
                        // Au-delà de trois, les noms ne tiennent plus : icônes seules (les stems n'en ont pas d'évidente, ils gardent leur nom).
                        val named = layout.buttons.size <= 3
                        for (a in actions) if (a.button in layout.buttons) GlassChip(
                            icon = a.button.icon.takeIf { a.button != PlayerButton.STEMS },
                            label = a.button.label.takeIf { named || a.button == PlayerButton.STEMS },
                            description = a.button.title.takeIf { !named && a.button != PlayerButton.STEMS },
                            active = a.active, glass = buttonGlass, grow = sizes.grow,
                            // Seul nom parmi des icônes : il prend sa largeur, sinon il serait coupé.
                            modifier = if (a.button == PlayerButton.STEMS) Modifier else Modifier.weight(1f, fill = false), onClick = a.onClick,
                        )
                    }
                }
            }

            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().sheetBackground(sheet).background(g.base).glassSource(haze)) { AppBackground(artworkPath) }

                if (wide) Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 32.dp)) {
                    Box(collapseDrag) { topBar() }
                    Row(
                        Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(32.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        artOrLyrics(Modifier.weight(1f).fillMaxHeight().then(collapseDrag))
                        // Largeur fixe : les cinq pastilles tiennent sur une ligne, la pochette prend tout le reste.
                        controls(Modifier.width(460.dp), PlayerSizes(growForWidth(460.dp, layout)))
                    }
                } else BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp)) {
                    val sizes = playerSizes(maxWidth, maxHeight, density.fontScale, style, layout)
                    Column(Modifier.fillMaxSize()) {
                        Column(Modifier.weight(1f).then(collapseDrag)) {
                            topBar()
                            artOrLyrics(Modifier.weight(1f).fillMaxWidth())
                        }
                        controls(Modifier.fillMaxWidth(), sizes)
                    }
                }
                if (sheet != null) MorphingArtwork(sheet, artworkPath)
            }
        }
        if (fullscreenLyrics) {
            FullscreenLyrics(
                artworkPath = artworkPath,
                title = state.metadata.title?.toString().orEmpty(),
                artist = state.metadata.artist?.toString().orEmpty(),
                onClose = { fullscreenLyrics = false },
                controls = {
                    SeekBar(state, onSeek = { vm.player.seekTo(it) }, lyrics = lyrics.parsed)
                    Transport(state, vm)
                },
                content = { lyricsPanel(fullscreen = true, it) },
            )
        }
        QueueSheet(
            visible = showQueue,
            state = state,
            haze = haze,
            onSkipTo = { vm.player.skipTo(it) },
            onRemove = { vm.player.removeFromQueue(it) },
            onMove = { from, to -> vm.player.moveInQueue(from, to) },
            onDismiss = { showQueue = false },
        )
        EqualizerSheet(
            visible = showEq,
            settings = audio,
            haze = haze,
            onChange = { vm.updateAudio(it) },
            onDismiss = { showEq = false },
        )
        PlayerMenuSheet(
            visible = showMenu, haze = haze, onDismiss = { showMenu = false },
            items = buildList {
                val liked = rating >= 5
                if (!layout.showHeart) add(PlayerMenuItem(if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, if (liked) "Retirer des titres aimés" else "J'aime", active = liked, keepOpen = true) { vm.rate(if (liked) 0 else 5) })
                for (a in actions) if (a.button !in layout.buttons) add(PlayerMenuItem(a.button.icon, a.button.title, active = a.active, onClick = a.onClick))
                add(PlayerMenuItem(Icons.Rounded.PhotoSizeSelectLarge, "Taille de la pochette", value = style.label, keepOpen = true) {
                    vm.setStyle(NowPlayingStyle.bySize.let { it[(it.indexOf(style) + 1) % it.size] })
                })
                add(PlayerMenuItem(Icons.Rounded.DashboardCustomize, "Personnaliser le lecteur", onClick = onPersonalize))
            },
        )
        SleepSheet(
            visible = showSleep,
            sleep = state.sleep,
            haze = haze,
            onMinutes = { vm.player.setSleep(it) },
            onEndOfTrack = { vm.player.setSleep(MusicPlaybackService.SLEEP_END_OF_TRACK) },
            onCancel = { vm.player.setSleep(MusicPlaybackService.SLEEP_OFF) },
            onDismiss = { showSleep = false },
        )
        if (addingToPlaylist) {
            val context = LocalContext.current.applicationContext
            val playlists by vm.playlists.collectAsStateWithLifecycle()
            AddToPlaylistSheet(
                playlists = playlists,
                onPick = { p -> vm.addToPlaylist(p.id) { n -> toastAdded(context, n, 1, p.name) }; addingToPlaylist = false },
                onCreate = { name -> vm.createPlaylist(name) { toastAdded(context, 1, 1, name) }; addingToPlaylist = false },
                onDismiss = { addingToPlaylist = false },
            )
        }
        lyricsSearch?.let { search ->
            LyricsSearchSheet(search, onSearch = vm::runSearch, onPick = { vm.pick(it) }, onDismiss = vm::closeSearch)
        }
    }
}

/**
 * Lecteur en paysage, façon Apple Music : fond aux couleurs de la pochette, à gauche la pochette avec la progression,
 * le titre et les commandes, à droite les paroles synchronisées en grand (ligne en cours nette, les autres estompées).
 * Sans paroles synchronisées ni texte : titre et artiste en grand à la place.
 */
@Composable
private fun LandscapeNowPlaying(
    state: PlayerUiState,
    artworkPath: String?,
    lyrics: LyricsUi,
    haze: GlassBackdrop,
    artworkModifier: Modifier,
    onClose: (() -> Unit)?,
    onSeek: (Long) -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    lyricsPanel: @Composable (Modifier) -> Unit,
) {
    val g = glassColors()
    val m = state.metadata
    // Plein écran : barres d'état et de navigation masquées (un glissement depuis le bord les fait réapparaître).
    ImmersiveSystemBars()
    Box(Modifier.fillMaxSize().background(g.base)) {
        Box(Modifier.fillMaxSize().glassSource(haze)) { AppBackground(artworkPath) }
        // Pas de marge pour l'encoche : la colonne de gauche va jusqu'au bord de l'écran.
        BoxWithConstraints(Modifier.fillMaxSize().padding(start = 20.dp, end = 32.dp, top = 14.dp, bottom = 14.dp)) {
            // La pochette prend la hauteur qui reste une fois réservées la progression, les deux lignes de titre et les commandes.
            val side = minOf(maxHeight - 160.dp, maxWidth * 0.34f).coerceAtLeast(120.dp)
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                // ---- Pochette, progression, titre, commandes ----
                // Au moins la largeur des trois boutons, même quand la pochette est petite.
                Column(Modifier.width(maxOf(side, 230.dp)), horizontalAlignment = Alignment.CenterHorizontally) {
                    Artwork(artworkPath, Modifier.size(side).then(artworkModifier))
                    Spacer(Modifier.height(10.dp))
                    SeekBar(state, onSeek, lyrics = lyrics.parsed)
                    Text(
                        m.title?.toString().orEmpty(), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = g.ink,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                    )
                    Text(
                        listOfNotNull(m.artist?.toString(), m.albumTitle?.toString()).joinToString(" — "),
                        fontSize = 12.sp, color = g.ink.copy(alpha = 0.65f), maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                    )
                    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        IconButton(onClick = onPrevious) { Icon(Icons.Rounded.SkipPrevious, contentDescription = "Précédent", tint = g.ink, modifier = Modifier.size(30.dp)) }
                        IconButton(onClick = onPlayPause, modifier = Modifier.size(52.dp)) {
                            PlayPauseIcon(state.playRequested, g.ink, 40.dp)
                        }
                        IconButton(onClick = onNext) { Icon(Icons.Rounded.SkipNext, contentDescription = "Suivant", tint = g.ink, modifier = Modifier.size(30.dp)) }
                    }
                }
                Spacer(Modifier.width(40.dp))
                // ---- Paroles ----
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    val found = lyrics.state is LyricsState.Found
                    if (found || lyrics.state == LyricsState.Loading) {
                        lyricsPanel(Modifier.fillMaxSize())
                    } else {
                        Column(Modifier.align(Alignment.CenterStart)) {
                            Text(m.title?.toString().orEmpty(), fontSize = 34.sp, fontWeight = FontWeight.Bold, color = g.ink, lineHeight = 40.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            Text(m.artist?.toString().orEmpty(), fontSize = 20.sp, color = g.ink.copy(alpha = 0.65f), modifier = Modifier.padding(top = 6.dp))
                            Text(
                                if (lyrics.state == LyricsState.Instrumental) "Morceau instrumental" else "Pas de paroles pour ce morceau",
                                fontSize = 13.sp, color = g.ink.copy(alpha = 0.45f), modifier = Modifier.padding(top = 18.dp),
                            )
                        }
                    }
                }
            }
        }
        // Réduire le lecteur.
        if (onClose != null) Box(Modifier.align(Alignment.TopEnd).displayCutoutPadding().padding(end = 16.dp, top = 12.dp)) {
            GlassCircle(haze, Icons.Rounded.KeyboardArrowDown, "Réduire le lecteur", onClick = onClose)
        }
    }
}

@Composable
private fun TopBar(haze: GlassBackdrop, onClose: () -> Unit, album: String?, onMenu: () -> Unit) {
    val g = glassColors()
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        GlassCircle(haze, Icons.Rounded.KeyboardArrowDown, "Réduire le lecteur", onClick = onClose)
        Text(
            album.orEmpty(), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = g.ink, textAlign = TextAlign.Center,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
        )
        GlassCircle(haze, Icons.Rounded.MoreHoriz, "Plus d'options", onClick = onMenu)
    }
}

@Composable
private fun Artwork(path: String?, modifier: Modifier) {
    val g = glassColors()
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier
            .shadow(28.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(shape)
            .background(g.fill(0.06f))
            .border(1.dp, g.line(0.10f), shape),
    ) {
        if (path != null) AsyncImage(model = path, contentDescription = "Pochette", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}

/** Bouton secondaire du lecteur et ce qu'il fait. */
private class PlayerAction(val button: PlayerButton, val active: Boolean, val onClick: () -> Unit)

/** Ce qui occupe la place de la pochette. */
private enum class Stage { ARTWORK, LYRICS, STEMS }

/** Pastille pour les actions secondaires (paroles, file d'attente) : aplat translucide, ou vrai verre si [glass] est donné. */
@Composable
private fun GlassChip(icon: ImageVector?, label: String?, active: Boolean, description: String? = null, glass: GlassBackdrop? = null, grow: Float = 0f, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val g = glassColors()
    Row(
        modifier
            .bubbleClickable(pressedScale = 0.92f, onClick = onClick)
            .then(if (glass != null) Modifier.liquidGlass(glass, veil = 0.18f, lens = 14.dp) else Modifier.border(1.dp, g.border, CircleShape))
            .clip(CircleShape)
            .background(g.ink.copy(alpha = if (active) 0.18f else if (glass != null) 0f else 0.06f))
            // Même hauteur pour toutes les pastilles, avec ou sans texte (l'égaliseur n'a qu'une icône).
            .height(PlayerSizes(grow).chip)
            .padding(horizontal = if (label != null) 14.dp else 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, contentDescription = description, tint = if (active) MaterialTheme.colorScheme.primary else g.ink.copy(alpha = 0.8f), modifier = Modifier.size(lerp(18.dp, 21.dp, grow)))
        if (label != null) Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = (12 + 2 * grow).sp, fontWeight = FontWeight.SemiBold, color = if (icon == null && active) MaterialTheme.colorScheme.primary else g.ink.copy(alpha = 0.9f), modifier = Modifier.padding(start = if (icon != null) 6.dp else 0.dp))
    }
}

@Composable
private fun TitleBlock(state: PlayerUiState, style: NowPlayingStyle, notice: String?, rating: Int, onRate: ((Int) -> Unit)?, onOpenArtist: (String) -> Unit) {
    val g = glassColors()
    // « J'aime » = note 5 (même convention que le cœur de l'écran album) ; le retirer remet 0.
    var liked by remember(rating) { mutableStateOf(rating >= 5) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // Le titre part du côté où l'on glisse la pochette, le suivant arrive de l'autre.
        AnimatedContent(
            targetState = state.mediaId to state.metadata,
            contentKey = { it.first },
            transitionSpec = {
                val d = state.direction
                (slideInHorizontally(bubbleSpring()) { d * it / 3 } + fadeIn(tween(220, delayMillis = 60))) togetherWith
                    (slideOutHorizontally(tween(200)) { -d * it / 3 } + fadeOut(tween(140))) using SizeTransform(clip = false)
            },
            modifier = Modifier.weight(1f),
            label = "titre",
        ) { (_, m) -> Column(Modifier.fillMaxWidth()) {
            Text(
                m.title?.toString().orEmpty(),
                style = if (style == NowPlayingStyle.MINIMAL) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = g.ink,
                // Toujours une ligne : un titre trop long défile.
                maxLines = 1, modifier = Modifier.basicMarquee(),
            )
            val artist = m.artist?.toString().orEmpty()
            // Quand la musique ne peut pas avancer, l'explication prend la place de l'artiste.
            if (notice != null) Text(
                notice, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary,
                maxLines = 1, modifier = Modifier.basicMarquee(),
            ) else ArtistCredit(artist, onOpenArtist) { open ->
                Text(
                    artist,
                    style = MaterialTheme.typography.bodyLarge,
                    color = g.ink.copy(alpha = 0.65f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.bubbleClickable(pressedScale = 0.95f, onClick = open),
                )
            }
        } }
        if (onRate != null) IconButton(onClick = { liked = !liked; onRate(if (liked) 5 else 0) }) {
            Icon(
                if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = if (liked) "Retirer des titres aimés" else "J'aime",
                tint = if (liked) MaterialTheme.colorScheme.primary else g.ink.copy(alpha = 0.6f),
            )
        }
    }
}

/** "FLAC 24 bits, 96 kHz, 2 ch, 2 304 kb/s" puis la sortie réelle (fréquence + périphérique). */
@Composable
private fun SignalPath(a: AudioInfo) {
    val g = glassColors()
    val source = buildList {
        a.codec?.let(::add)
        a.bitDepth?.let { add("$it bits") }
        a.sampleRateHz?.let { add(khz(it)) }
        a.channels?.let { add(if (it == 2) "stéréo" else "$it canaux") }
        a.bitrateKbps?.let { add("$it kb/s") }
    }.joinToString(", ")
    val output = buildString {
        append("Sortie ")
        append(a.outputSampleRateHz?.let(::khz) ?: "en attente")
        if (a.outputSampleRateHz != null && a.sampleRateHz != null && a.outputSampleRateHz != a.sampleRateHz) append(" (rééchantillonné)")
        append(" vers ")
        append(a.outputDevice ?: "le haut-parleur du téléphone")
    }
    // Une seule ligne pâle : format, fréquence, débit. Toucher = la source en détail, puis la sortie, puis retour.
    var page by rememberSaveable { mutableIntStateOf(0) }
    val short = listOfNotNull(a.codec, a.sampleRateHz?.let(::khz), a.bitrateKbps?.let { "$it kb/s" }).joinToString("  ")
    val faded = g.ink.copy(alpha = 0.4f)
    Column(
        Modifier
            .fillMaxWidth()
            .clickable { page = (page + 1) % 3 }
            .padding(vertical = 2.dp)
            .semantics { contentDescription = "Format audio : $source. $output" },
    ) {
        Text(
            when (page) { 1 -> source.ifEmpty { "Format inconnu" }; 2 -> output; else -> short },
            style = MaterialTheme.typography.labelSmall, color = faded, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun khz(hz: Int): String =
    if (hz % 1000 == 0) "${hz / 1000} kHz" else "%.1f kHz".format(hz / 1000f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SeekBar(state: PlayerUiState, onSeek: (Long) -> Unit, lyrics: ParsedLyrics? = null) {
    val g = glassColors()
    val settings = LocalThemeSettings.current
    val palette by rememberArtworkPalette(state.metadata.artworkUri?.path)
    val barColor = when (settings.seekColor) {
        SeekColor.THEME -> g.ink
        SeekColor.ARTWORK -> palette.takeIf { it.isNotEmpty() }?.let { readableOn(vivid(it).first(), g.dark) } ?: g.ink
    }
    val marks = remember(lyrics, state.durationMs, settings.seekLyricMarks) {
        if (settings.seekLyricMarks) lyricMarks(lyrics, state.durationMs) else emptyList()
    }
    var dragging by remember { mutableStateOf<Float?>(null) }
    val duration = state.durationMs.coerceAtLeast(1)
    val fraction = dragging ?: (state.positionMs.toFloat() / duration).coerceIn(0f, 1f)
    val muted = g.ink.copy(alpha = 0.55f)
    val theme = LocalThemeSettings.current
    Box(Modifier.fillMaxWidth()) {
    // Par-dessus, sans prendre de place : le chargement ne décale rien.
    if (state.isBuffering) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), color = g.ink, trackColor = g.ink.copy(alpha = 0.15f))
    Column {
        Slider(
            value = fraction,
            onValueChange = { dragging = it },
            onValueChangeFinished = { dragging?.let { onSeek((it * duration).toLong()) }; dragging = null },
            modifier = Modifier.height(28.dp),
            thumb = {
                // Pastille discrète qui grossit quand on la saisit.
                val d = if (dragging != null) 16.dp else 10.dp
                Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) { Box(Modifier.size(d).clip(CircleShape).background(barColor)) }
            },
            track = { st ->
                val f = (st.value - st.valueRange.start) / (st.valueRange.endInclusive - st.valueRange.start)
                SeekTrack(
                    fraction = f, playing = state.isPlaying && dragging == null, shape = settings.seekShape,
                    color = barColor, rest = g.line(0.18f), bpm = MediaItemMapper.bpmOf(state.metadata), marks = marks,
                )
            },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(fmt((fraction * duration).toLong()), fontSize = 11.sp, color = muted)
            Text("-" + fmt(duration - (fraction * duration).toLong()), fontSize = 11.sp, color = muted)
        }
    }
    // Danseurs : pieds posés sur la barre (bas de la piste à 16 dp du haut), à gauche et / ou à droite.
    val barBottom = 16.dp
    Dancers(theme.dancer.specs(theme.dancerGifUrl, theme.dancerPixelated), state.isPlaying, barBottom, MediaItemMapper.bpmOf(state.metadata))
    }
}

private fun fmt(ms: Long): String {
    val s = ms / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

/** Commandes de lecture. [glass] : chaque bouton devient une bulle de verre qui réfracte ce fond ; hauteur identique dans les deux cas. */
@Composable
private fun Transport(state: PlayerUiState, vm: NowPlayingViewModel, glass: GlassBackdrop? = null, sizes: PlayerSizes = PlayerSizes()) {
    val g = glassColors()
    if (glass != null) {
        GlassTransport(state, vm, glass, sizes)
        return
    }
    val side = maxOf(sizes.side, 48.dp)
    val sideIcon = Modifier.size(lerp(24.dp, 30.dp, sizes.grow))
    val skipIcon = Modifier.size(lerp(38.dp, 50.dp, sizes.grow))
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconToggleButton(checked = state.shuffle, onCheckedChange = { vm.player.toggleShuffle() }, modifier = Modifier.size(side)) {
            Icon(Icons.Rounded.Shuffle, contentDescription = "Lecture aléatoire", modifier = sideIcon,
                tint = if (state.shuffle) MaterialTheme.colorScheme.primary else g.ink.copy(alpha = 0.6f))
        }
        IconButton(onClick = { vm.player.previous() }, modifier = Modifier.size(sizes.skip)) {
            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Précédent", tint = g.ink, modifier = skipIcon)
        }
        val playSource = remember { MutableInteractionSource() }
        FilledIconButton(
            onClick = { vm.player.togglePlay() },
            interactionSource = playSource,
            shape = CircleShape,
            modifier = Modifier.bubbleScale(playSource, 0.86f).size(sizes.play).clip(CircleShape),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = g.ink, contentColor = g.onInk),
        ) {
            PlayPauseIcon(state.playRequested, g.onInk, sizes.play * 0.55f)
        }
        IconButton(onClick = { vm.player.next() }, modifier = Modifier.size(sizes.skip)) {
            Icon(Icons.Rounded.SkipNext, contentDescription = "Suivant", tint = g.ink, modifier = skipIcon)
        }
        IconButton(onClick = { vm.player.cycleRepeat() }, modifier = Modifier.size(side)) {
            Icon(
                if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                contentDescription = "Répétition", modifier = sideIcon,
                tint = if (state.repeatMode != Player.REPEAT_MODE_OFF) MaterialTheme.colorScheme.primary else g.ink.copy(alpha = 0.6f),
            )
        }
    }
}

@Composable
private fun GlassTransport(state: PlayerUiState, vm: NowPlayingViewModel, glass: GlassBackdrop, sizes: PlayerSizes) {
    val g = glassColors()
    val accent = MaterialTheme.colorScheme.primary

    /** Bulle de [side] dans une zone tactile d'au moins 48 dp. [checked] : état annoncé par TalkBack pour les boutons à bascule. */
    @Composable
    fun bubble(side: Dp, checked: Boolean? = null, onClick: () -> Unit, content: @Composable () -> Unit) = Box(
        Modifier
            .bubbleClickable(pressedScale = 0.86f, onClick = onClick)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                if (checked != null) toggleableState = ToggleableState(checked)
            }
            .size(maxOf(side, 48.dp)),
        contentAlignment = Alignment.Center,
    ) {
        val tint = if (checked == true) Modifier.clip(CircleShape).background(g.ink.copy(alpha = 0.18f)) else Modifier
        Box(Modifier.size(side).liquidGlass(glass, veil = 0.18f, lens = side * 0.35f, magnify = 1.12f).then(tint), contentAlignment = Alignment.Center) { content() }
    }

    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        bubble(sizes.side, checked = state.shuffle, onClick = { vm.player.toggleShuffle() }) {
            Icon(Icons.Rounded.Shuffle, contentDescription = "Lecture aléatoire", tint = if (state.shuffle) accent else g.ink.copy(alpha = 0.7f), modifier = Modifier.size(sizes.side * 0.5f))
        }
        bubble(sizes.skip, onClick = { vm.player.previous() }) {
            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Précédent", tint = g.ink, modifier = Modifier.size(sizes.skip * 0.57f))
        }
        bubble(sizes.play, onClick = { vm.player.togglePlay() }) { PlayPauseIcon(state.playRequested, g.ink, sizes.play * 0.55f) }
        bubble(sizes.skip, onClick = { vm.player.next() }) {
            Icon(Icons.Rounded.SkipNext, contentDescription = "Suivant", tint = g.ink, modifier = Modifier.size(sizes.skip * 0.57f))
        }
        val repeating = state.repeatMode != Player.REPEAT_MODE_OFF
        bubble(sizes.side, checked = repeating, onClick = { vm.player.cycleRepeat() }) {
            Icon(
                if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                contentDescription = "Répétition", tint = if (repeating) accent else g.ink.copy(alpha = 0.7f), modifier = Modifier.size(sizes.side * 0.5f),
            )
        }
    }
}

/**
 * File d'attente, dans le langage de l'app : un grand panneau de verre qui monte du bas (ressort), en-tête en gras
 * (nombre de morceaux, temps restant), morceau en cours mis en avant avec un égaliseur, déjà écoutés estompés,
 * section « Suite : radio de … » en petites capitales, bouton rond pour retirer un morceau. Toucher = lire ce morceau.
 * S'ouvre calée sur le morceau en cours ; Retour, voile ou poignée vers le bas la ferment.
 */
@Composable
private fun QueueSheet(
    visible: Boolean,
    state: PlayerUiState,
    haze: GlassBackdrop,
    onSkipTo: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    onMove: (from: Int, to: Int) -> Unit,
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
            val shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp)
            Column(
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.86f)
                    .clip(shape)
                    .liquidGlass(haze, corner = 34.dp, lens = 26.dp, veil = 0.55f, frost = 24.dp)
                    // Le panneau avale les touchers (le voile derrière ferme la file).
                    .pointerInput(Unit) { detectTapGestures { } }
                    .navigationBarsPadding(),
            ) {
                // Poignée : glisser vers le bas ferme.
                Box(
                    Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp)
                        .pointerInput(Unit) { detectVerticalDragGestures { _, dy -> if (dy > 12f) onDismiss() } },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(width = 40.dp, height = 5.dp).clip(CircleShape).background(g.ink.copy(alpha = 0.25f)))
                }
                val remaining = state.queue.drop(state.queueIndex + 1)
                val remainingMs = remaining.sumOf { (it.mediaMetadata.durationMs ?: 0L).coerceAtLeast(0L) }
                Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 6.dp, bottom = 10.dp)) {
                    Text("File d'attente", fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp, color = g.ink)
                    Text(
                        if (state.queue.isEmpty()) "Vide"
                        else listOfNotNull(
                            if (state.queue.size == 1) "1 morceau" else "${state.queue.size} morceaux",
                            if (remaining.isNotEmpty()) "${queueDuration(remainingMs)} à suivre" else null,
                        ).joinToString(" · "),
                        fontSize = 13.sp, color = g.ink.copy(alpha = 0.6f),
                    )
                }
                if (state.queue.isEmpty()) {
                    Text(
                        "Lancez un album ou un morceau pour remplir la file.",
                        fontSize = 15.sp, color = g.ink.copy(alpha = 0.6f), modifier = Modifier.padding(24.dp),
                    )
                    return@Column
                }
                val listState = rememberLazyListState(initialFirstVisibleItemIndex = (state.queueIndex - 1).coerceAtLeast(0))
                val entries = remember(state.queue) { queueEntries(state.queue) }
                val currentKey = entries.getOrNull(state.queueIndex)?.key
                // Déplacement : ordre local pendant le glissement, envoyé au lecteur au lâcher.
                var dragOrder by remember { mutableStateOf<List<QueueEntry>?>(null) }
                var draggingKey by remember { mutableStateOf<String?>(null) }
                var dragDy by remember { mutableFloatStateOf(0f) }
                LaunchedEffect(entries) { if (draggingKey == null) dragOrder = null }
                val shown = dragOrder ?: entries
                val shownNow by rememberUpdatedState(shown)
                val currentShown = shown.indexOfFirst { it.key == currentKey }

                fun place() {
                    val order = dragOrder ?: return
                    val items = listState.layoutInfo.visibleItemsInfo
                    val info = items.firstOrNull { it.key == draggingKey } ?: return
                    val center = info.offset + info.size / 2f + dragDy
                    val target = items.firstOrNull { it.key != draggingKey && center > it.offset && center < it.offset + it.size } ?: return
                    val from = order.indexOfFirst { it.key == draggingKey }
                    val to = order.indexOfFirst { it.key == target.key }
                    if (from < 0 || to < 0) return
                    // La liste suit sinon la première ligne visible quand c'est elle qui change de place.
                    if (minOf(from, to) <= listState.firstVisibleItemIndex) {
                        listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
                    }
                    dragOrder = order.toMutableList().apply { add(to, removeAt(from)) }
                    dragDy += if (to > from) info.offset - (target.offset + target.size - info.size) else info.offset - target.offset
                }

                fun drop() {
                    val key = draggingKey
                    val from = entries.indexOfFirst { it.key == key }
                    val to = dragOrder?.indexOfFirst { it.key == key } ?: -1
                    draggingKey = null
                    dragDy = 0f
                    if (from >= 0 && to >= 0 && from != to) onMove(from, to) else dragOrder = null
                }

                val dropNow by rememberUpdatedState(::drop)
                // Ligne tenue près d'un bord : la file défile.
                LaunchedEffect(draggingKey) {
                    while (draggingKey != null) {
                        withFrameNanos { }
                        val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == draggingKey } ?: continue
                        val top = info.offset + dragDy
                        val over = when {
                            top < 0 -> top
                            top + info.size > listState.layoutInfo.viewportEndOffset -> top + info.size - listState.layoutInfo.viewportEndOffset
                            else -> 0f
                        }
                        if (over != 0f) {
                            dragDy += listState.scrollBy((over * 0.15f).coerceIn(-24f, 24f))
                            place()
                        }
                    }
                }
                val radioStart = shown.map { it.item }.indexOfFirst { MediaItemMapper.originOf(it) is QueueOrigin.Radio }
                LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
                    itemsIndexed(shown, key = { _, e -> e.key }) { i, (key, item) ->
                        val dragging = key == draggingKey
                        Column(if (dragging) Modifier.zIndex(1f).graphicsLayer { translationY = dragDy } else Modifier.animateItem()) {
                        if (i == radioStart) {
                            val radio = MediaItemMapper.originOf(item) as QueueOrigin.Radio
                            Text(
                                (if (radio.albumId != null) "Suite : radio de ${radio.name}" else "Radio de ${radio.name}").uppercase(),
                                fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.primary,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 6.dp),
                            )
                        }
                        QueueRow(
                            item = item,
                            current = i == currentShown,
                            played = i < currentShown,
                            dragging = dragging,
                            onClick = { onSkipTo(i) },
                            onRemove = { onRemove(i) },
                            // En aléatoire, l'ordre affiché n'est pas celui de la lecture : le changer ne servirait à rien.
                            handle = if (state.shuffle) null else Modifier.pointerInput(key) {
                                detectVerticalDragGestures(
                                    onDragStart = { dragOrder = shownNow; draggingKey = key; dragDy = 0f },
                                    onDragEnd = { dropNow() },
                                    onDragCancel = { dropNow() },
                                ) { change, dy -> change.consume(); dragDy += dy; place() }
                            },
                        )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueRow(item: MediaItem, current: Boolean, played: Boolean, dragging: Boolean, onClick: () -> Unit, onRemove: () -> Unit, handle: Modifier?) {
    val g = glassColors()
    val m = item.mediaMetadata
    val accent = MaterialTheme.colorScheme.primary
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .bubbleClickable(pressedScale = 0.98f, onClick = onClick)
            .clip(RoundedCornerShape(16.dp))
            .background(if (dragging) g.menu else if (current) g.ink.copy(alpha = 0.08f) else Color.Transparent)
            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
            .alpha(if (played) 0.45f else 1f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(contentAlignment = Alignment.Center) {
            AsyncImage(
                model = m.artworkUri?.path, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).background(g.ink.copy(alpha = 0.06f)),
            )
            if (current) {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.35f)))
                Icon(Icons.Rounded.Equalizer, contentDescription = "En lecture", tint = Color.White, modifier = Modifier.size(22.dp))
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(
                m.title?.toString().orEmpty(), fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                color = if (current) accent else g.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(m.artist?.toString().orEmpty(), fontSize = 12.sp, color = g.ink.copy(alpha = 0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        m.durationMs?.takeIf { it > 0 }?.let {
            Text(queueDuration(it), fontSize = 12.sp, color = g.ink.copy(alpha = 0.5f), modifier = Modifier.padding(end = 4.dp))
        }
        if (!current) {
            Box(
                Modifier.size(36.dp).bubbleClickable(pressedScale = 0.8f, onClick = onRemove),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(26.dp).clip(CircleShape).background(g.ink.copy(alpha = 0.08f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Close, contentDescription = "Retirer ${m.title} de la file", tint = g.ink.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                }
            }
        } else Spacer(Modifier.size(36.dp))
        if (handle != null) {
            Box(Modifier.size(width = 40.dp, height = 48.dp).then(handle), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.DragHandle, contentDescription = "Déplacer ${m.title}", tint = g.ink.copy(alpha = 0.45f), modifier = Modifier.size(22.dp))
            }
        } else Spacer(Modifier.size(8.dp))
    }
}

internal data class QueueEntry(val key: String, val item: MediaItem)

/** Clé stable par ligne, même quand un morceau est plusieurs fois dans la file : sans elle, rien ne peut glisser. */
internal fun queueEntries(queue: List<MediaItem>): List<QueueEntry> {
    val seen = HashMap<String, Int>()
    return queue.map { QueueEntry("${it.mediaId}#${seen.merge(it.mediaId, 1, Int::plus)}", it) }
}

/** « 3:42 », ou « 1 h 05 » au-delà d'une heure. */
private fun queueDuration(ms: Long): String {
    val sec = ms / 1000
    return if (sec >= 3600) "${sec / 3600} h ${"%02d".format(sec / 60 % 60)}" else "%d:%02d".format(sec / 60, sec % 60)
}
