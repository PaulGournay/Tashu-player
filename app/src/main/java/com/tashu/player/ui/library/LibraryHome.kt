package com.tashu.player.ui.library

import com.tashu.player.ui.theme.coverFlight
import com.tashu.player.ui.theme.coverKey
import com.tashu.player.ui.theme.rememberAlbumOpener
import com.tashu.player.ui.theme.rememberCoverRequest
import com.tashu.player.ui.theme.PlayPauseIcon
import com.tashu.player.ui.navigation.LocalOpenDeck
import androidx.compose.material.icons.rounded.Fullscreen
import coil.request.ImageRequest
import androidx.compose.ui.platform.LocalContext
import com.tashu.player.ui.nowplaying.LocalPlayerSheet
import com.tashu.player.ui.nowplaying.MINI_ART_CORNER
import com.tashu.player.ui.nowplaying.MINI_ART_INSET
import com.tashu.player.ui.nowplaying.MINI_ART_SIZE
import com.tashu.player.ui.nowplaying.MiniDisc
import com.tashu.player.ui.theme.LocalThemeSettings
import com.tashu.player.ui.nowplaying.MINI_PLAYER_CORNER
import com.tashu.player.ui.nowplaying.miniArtKey
import com.tashu.player.ui.nowplaying.miniArtwork
import com.tashu.player.ui.nowplaying.miniPlayerAlpha
import com.tashu.player.ui.nowplaying.miniPlayerOffset
import com.tashu.player.ui.nowplaying.miniPlayerSheet
import com.tashu.player.ui.nowplaying.miniPlayerWarmUp
import com.tashu.player.ui.nowplaying.swipeToSkip
import com.tashu.player.R
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import com.tashu.player.ui.theme.AppBackground
import com.tashu.player.ui.theme.GlassColors
import com.tashu.player.ui.theme.glassColors
import com.tashu.player.ui.theme.GlassBackdrop
import com.tashu.player.ui.theme.glassSource
import com.tashu.player.ui.theme.liquidGlass
import com.tashu.player.ui.theme.scrollEdgeBlur
import com.tashu.player.ui.theme.rememberGlassBackdrop
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.tashu.player.drive.scan.ScanProgress
import com.tashu.player.local.MusicSource
import com.tashu.player.ui.menu.GlassOption
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.tashu.player.domain.model.Album
import com.tashu.player.domain.model.Track
import com.tashu.player.ui.LibraryArtist
import com.tashu.player.ui.MainViewModel
import com.tashu.player.ui.SearchResults
import com.tashu.player.ui.artistImage
import com.tashu.player.ui.menu.AppDrawer
import com.tashu.player.ui.theme.TashuTheme
import com.tashu.player.ui.theme.GlassCircle
import com.tashu.player.ui.theme.bubbleClickable
import com.tashu.player.ui.theme.bubbleSpring
import com.tashu.player.ui.theme.rememberArtworkSeed
import kotlinx.coroutines.launch

private enum class MainTab(val label: String, val icon: ImageVector) {
    HOME("Accueil", Icons.Rounded.Home),
    SEARCH("Recherche", Icons.Rounded.Search),
    LIBRARY("Bibliothèque", Icons.AutoMirrored.Rounded.LibraryBooks),
    PLAYLISTS("Playlists", Icons.AutoMirrored.Rounded.QueueMusic),
}

private enum class LibrarySection(val label: String) { ALBUMS("Albums"), TRACKS("Morceaux"), ARTISTS("Artistes"), FOLDERS("Dossiers") }

private enum class SearchFilter(val label: String) { ALL("Tout"), TRACKS("Morceaux"), ALBUMS("Albums"), ARTISTS("Artistes") }


/**
 * Écran principal, inspiré du concept « Liquid Glass » : fond sombre teinté par la pochette en cours,
 * pastilles de filtres, cartes compactes, et mini-lecteur + barre de navigation flottants en verre dépoli.
 */
@Composable
fun LibraryScreen(
    vm: MainViewModel,
    onOpenAlbum: (Long) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenPlaylist: (PlaylistRef) -> Unit,
    onOpenPlayer: () -> Unit,
    onManageFolders: () -> Unit,
    onGuide: () -> Unit,
    onPersonalize: () -> Unit,
    onStats: () -> Unit,
    onCleanup: () -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    var section by rememberSaveable { mutableStateOf(LibrarySection.ALBUMS) }
    val scope = rememberCoroutineScope()
    val playing by vm.playing.collectAsStateWithLifecycle()
    val scan by vm.scanProgress.collectAsStateWithLifecycle()
    val seed by rememberArtworkSeed(playing.artworkPath)
    // Pas rememberDrawerState : il retient « ouvert » si une page du menu s'affiche avant la fin de la fermeture, et le menu réapparaît au retour.
    val drawer = remember { DrawerState(DrawerValue.Closed) }
    val haze = rememberGlassBackdrop()
    BackHandler(enabled = drawer.isOpen) { scope.launch { drawer.close() } }
    BackHandler(enabled = !drawer.isOpen && tab != MainTab.HOME) { tab = MainTab.HOME }
    val showAlbums by vm.showAlbums.collectAsStateWithLifecycle()
    LaunchedEffect(showAlbums) {
        if (showAlbums) {
            tab = MainTab.LIBRARY
            section = LibrarySection.ALBUMS
            vm.showAlbums.value = false
        }
    }

    var creating by remember { mutableStateOf(false) }

    TashuTheme(seed = seed) {
        val g = glassColors()
        val actions = rememberTrackActions(vm, onOpenAlbum, onOpenArtist)
        if (creating) PlaylistNameDialog(
            "Nouvelle playlist", "", "Créer",
            onConfirm = { name -> creating = false; vm.createPlaylist(name, emptyList()) { onOpenPlaylist(PlaylistRef.User(it)) } },
            onDismiss = { creating = false },
        )
        ModalNavigationDrawer(
            drawerState = drawer,
            gesturesEnabled = drawer.isOpen,
            scrimColor = Color.Black.copy(alpha = 0.35f),
            drawerContent = {
                val source by vm.source.collectAsStateWithLifecycle()
                val driveFolders by vm.roots.collectAsStateWithLifecycle()
                AppDrawer(
                    backdrop = haze,
                    source = source ?: MusicSource.LOCAL,
                    onSource = vm::chooseSource,
                    driveFolders = driveFolders?.size ?: 0,
                    onGuide = { scope.launch { drawer.close() }; onGuide() },
                    onLibrary = { scope.launch { drawer.close() } },
                    onManageFolders = { scope.launch { drawer.close() }; onManageFolders() },
                    // Le menu reste ouvert : on y suit l'indexation en direct.
                    scan = scan,
                    onRescan = { vm.rescan() },
                    onPersonalize = { scope.launch { drawer.close() }; onPersonalize() },
                    onStats = { scope.launch { drawer.close() }; onStats() },
                    onCleanup = { scope.launch { drawer.close() }; onCleanup() },
                )
            },
        ) {
            val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val hasPlayer = playing.mediaId != null
            val topSpace = status + if (tab == MainTab.LIBRARY) 112.dp else 64.dp
            val bottomSpace = nav + 84.dp + if (hasPlayer) 72.dp else 0.dp
            val contentPadding = PaddingValues(top = topSpace, bottom = bottomSpace)

            Box(Modifier.fillMaxSize().background(g.base)) {
                // Pas de Scaffold/Surface ici : on fournit nous-mêmes la couleur de texte des listes réutilisées.
                Box(Modifier.fillMaxSize().glassSource(haze)) {
                    // Fond choisi dans le menu (nuage, pochette floue ou uni), sur toute la page : le verre le laisse deviner.
                    AppBackground(playing.artworkPath)
                    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                    AnimatedContent(
                        targetState = tab,
                        transitionSpec = {
                            (fadeIn(tween(220)) + scaleIn(bubbleSpring(), initialScale = 0.94f)) togetherWith
                                (fadeOut(tween(140)) + scaleOut(tween(180), targetScale = 1.03f))
                        },
                        label = "tab",
                    ) { shown ->
                    when (shown) {
                        MainTab.HOME -> HomeContent(vm, contentPadding, onOpenAlbum, onOpenArtist, onOpenPlaylist, onCreatePlaylist = { creating = true }, scan = scan, onGuide = onGuide, onManageFolders = onManageFolders)
                        MainTab.SEARCH -> SearchContent(vm, contentPadding, playing.mediaId, actions, onOpenAlbum, onOpenArtist)
                        MainTab.LIBRARY -> when (section) {
                            LibrarySection.ALBUMS -> AlbumsGrid(vm, contentPadding, onOpenAlbum)
                            LibrarySection.TRACKS -> TracksContent(vm, contentPadding, actions)
                            LibrarySection.ARTISTS -> ArtistsContent(vm, contentPadding, onOpenArtist)
                            LibrarySection.FOLDERS -> FolderBrowser(vm, contentPadding, actions)
                        }
                        MainTab.PLAYLISTS -> PlaylistsContent(vm, contentPadding, onOpenPlaylist, onCreate = { creating = true })
                    }
                    }
                } }

                // Bord de défilement façon iOS 26 : sous l'en-tête, le contenu se floute progressivement et se fond dans le nuage.
                Box(Modifier.fillMaxWidth().height(topSpace + 8.dp).scrollEdgeBlur(haze))
                // ---- En-tête ----
                Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlassCircle(haze, Icons.Rounded.Menu, "Ouvrir le menu") { scope.launch { drawer.open() } }
                        Text(
                            tab.label,
                            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                            color = g.ink, modifier = Modifier.weight(1f).padding(start = 14.dp),
                        )
                        if (tab == MainTab.LIBRARY && section == LibrarySection.ALBUMS) {
                            val columns by vm.albumGridColumns.collectAsStateWithLifecycle()
                            GlassPill(haze, onClick = vm::cycleAlbumGridColumns) {
                                Icon(if (columns == 1) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView, null, tint = g.ink, modifier = Modifier.size(18.dp))
                                Text("$columns", color = g.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                        }
                        // Tablette en paysage : entrée du plein écran (platine, walkman, liste ou paroles selon le réglage).
                        LocalOpenDeck.current?.let { openDeck ->
                            GlassPill(haze, onClick = openDeck) {
                                Icon(Icons.Rounded.Fullscreen, null, tint = g.ink, modifier = Modifier.size(18.dp))
                                Text("Plein écran", color = g.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                        }
                        if (tab == MainTab.PLAYLISTS) {
                            GlassPill(haze, onClick = { creating = true }) {
                                Icon(Icons.Rounded.Add, null, tint = g.ink, modifier = Modifier.size(18.dp))
                                Text("Nouvelle", color = g.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                        }
                    }
                    if (tab == MainTab.LIBRARY) {
                        Row(
                            Modifier.fillMaxWidth().padding(top = 12.dp).horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LibrarySection.entries.forEach { s -> Chip(s.label, selected = s == section) { section = s } }
                        }
                    }
                }

                // ---- Mini-lecteur et barre de navigation flottants ----
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AnimatedVisibility(hasPlayer, enter = fadeIn(), exit = fadeOut()) {
                        GlassMiniPlayer(vm, haze, onOpenPlayer)
                    }
                    val sheet = LocalPlayerSheet.current
                    Box(
                        Modifier.graphicsLayer {
                            alpha = 1f - (sheet.progress / 0.3f).coerceIn(0f, 1f)
                            translationY = sheet.progress.coerceIn(0f, 1f) * 96.dp.toPx()
                        },
                    ) { GlassNavBar(haze, tab) { tab = it } }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Verre

@Composable
private fun GlassPill(haze: GlassBackdrop, onClick: () -> Unit, content: @Composable () -> Unit) {
    Row(
        Modifier
            .bubbleClickable(onClick = onClick)
            .height(40.dp)
            .liquidGlass(haze)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    val g = glassColors()
    Text(
        label,
        color = if (selected) MaterialTheme.colorScheme.onPrimary else g.ink,
        fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .bubbleClickable(pressedScale = 0.92f, onClick = onClick)
            .clip(CircleShape)
            .background(if (selected) MaterialTheme.colorScheme.primary else g.ink.copy(alpha = 0.09f))
            .border(1.dp, if (selected) Color.Transparent else g.border, CircleShape)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

/**
 * Barre du bas façon iOS 26 : une pilule de verre (Accueil, Bibliothèque, Playlists) et un bouton rond Recherche à part.
 * L'onglet choisi est marqué par une goutte de verre bombée qui grossit le fond, frange d'arc-en-ciel sur ses bords,
 * déborde un peu de la barre et s'étire en glissant ; vers la Recherche, elle franchit l'espace entre la pilule
 * et le rond comme une goutte de liquide qui passe de l'un à l'autre.
 */
@Composable
private fun GlassNavBar(haze: GlassBackdrop, current: MainTab, onSelect: (MainTab) -> Unit) {
    val g = glassColors()
    val barH = 64.dp
    val gap = 10.dp
    val pillTabs = MainTab.entries.filter { it != MainTab.SEARCH }
    BoxWithConstraints(Modifier.fillMaxWidth().height(barH + 8.dp)) {
        val pillW = maxWidth - barH - gap
        val slot = pillW / pillTabs.size
        // Position et largeur de la goutte pour chaque onglet (dans la pilule, ou sur le rond de recherche).
        fun dropX(t: MainTab) = if (t == MainTab.SEARCH) pillW + gap else slot * pillTabs.indexOf(t)
        fun dropW(t: MainTab) = if (t == MainTab.SEARCH) barH else slot
        val x by animateDpAsState(dropX(current), bubbleSpring(Spring.StiffnessMediumLow), label = "dropX")
        val w by animateDpAsState(dropW(current), bubbleSpring(Spring.StiffnessMediumLow), label = "dropW")
        // Étirement pendant le trajet (plus large, un peu aplatie), proportionnel à la distance qui reste.
        val travel = (kotlin.math.abs((x - dropX(current)).value) / slot.value).coerceAtMost(1.2f)
        val stretch = 1f + travel * 0.45f

        // Pilule et rond de verre clair.
        Box(
            Modifier.align(Alignment.CenterStart).width(pillW).height(barH)
                .liquidGlass(haze, corner = barH / 2, lens = 22.dp, veil = 0.36f, frost = 3.dp),
        )
        Box(
            Modifier.align(Alignment.CenterEnd).size(barH)
                .liquidGlass(haze, lens = 22.dp, veil = 0.36f, frost = 3.dp),
        )
        // La goutte : plus haute que la barre, loupe sur le fond, franges colorées.
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .offset(x = x - 2.dp)
                .width(w + 4.dp)
                .height(barH + 8.dp)
                .graphicsLayer { scaleX = stretch; scaleY = 1f / kotlin.math.sqrt(stretch) }
                .liquidGlass(haze, lens = 26.dp, veil = 0.10f, magnify = 1.25f, bend = 1.25f, dispersion = 0.25f)
                // Léger voile : la goutte reste visible même sur un fond uni (une loupe sur du blanc ne montre rien).
                .background(g.ink.copy(alpha = 0.07f), CircleShape),
        )
        // Icônes et libellés par-dessus.
        Row(Modifier.align(Alignment.CenterStart).width(pillW).height(barH), verticalAlignment = Alignment.CenterVertically) {
            pillTabs.forEach { t ->
                val selected = t == current
                val tint by animateColorAsState(if (selected) g.ink else g.ink.copy(alpha = 0.6f), label = "tint")
                Column(
                    Modifier.bubbleClickable(pressedScale = 0.85f) { onSelect(t) }.weight(1f).padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(t.icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                    Text(t.label, fontSize = 11.sp, color = tint, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
        Box(
            Modifier.align(Alignment.CenterEnd).size(barH).bubbleClickable(pressedScale = 0.85f) { onSelect(MainTab.SEARCH) },
            contentAlignment = Alignment.Center,
        ) {
            val tint by animateColorAsState(if (current == MainTab.SEARCH) g.ink else g.ink.copy(alpha = 0.75f), label = "searchTint")
            Icon(MainTab.SEARCH.icon, contentDescription = MainTab.SEARCH.label, tint = tint, modifier = Modifier.size(26.dp))
        }
    }
}

@Composable
internal fun GlassMiniPlayer(vm: MainViewModel, haze: GlassBackdrop, onOpen: () -> Unit) {
    val g = glassColors()
    val s by vm.player.state.collectAsStateWithLifecycle()
    val shape = RoundedCornerShape(20.dp)
    val sheet = LocalPlayerSheet.current
    // Atterrissage après réduction du lecteur : léger écrasement au contact, puis rebond.
    val drop = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        vm.miniPlayerLandedAt.collect { at ->
            if (SystemClock.uptimeMillis() - at > 900) return@collect
            drop.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = 420f), initialVelocity = -6f)
        }
    }
    Box(
        Modifier
            .miniPlayerSheet(sheet)
            .swipeToSkip(vm.player, s.mediaId)
            .graphicsLayer {
                val d = drop.value
                translationY = -d * 18.dp.toPx() + miniPlayerOffset(sheet)
                alpha = miniPlayerAlpha(sheet)
                // Étiré en tombant (d > 0), écrasé au contact (d < 0, dépassement du ressort).
                scaleY = 1f + d * 0.03f + minOf(d, 0f) * 0.12f
                scaleX = 1f - d * 0.015f - minOf(d, 0f) * 0.06f
                transformOrigin = TransformOrigin(0.5f, 1f)
            }
            .bubbleClickable(pressedScale = 0.96f, onClick = onOpen)
            .miniPlayerWarmUp(sheet)
            .fillMaxWidth()
            .liquidGlass(haze, corner = MINI_PLAYER_CORNER, veil = 0.42f, frost = 3.dp),
    ) {
        val current by vm.nowPlaying.collectAsStateWithLifecycle()
        Row(Modifier.padding(MINI_ART_INSET), verticalAlignment = Alignment.CenterVertically) {
            val path = s.metadata.artworkUri?.path
            val context = LocalContext.current
            if (LocalThemeSettings.current.miniDisc) {
                // Petit disque qui tourne au tempo du morceau (réglage Personnalisation › Visualiseur).
                MiniDisc(
                    artworkPath = path, bpm = current?.takeIf { it.id == s.mediaId }?.bpm, playing = s.isPlaying,
                    modifier = Modifier.miniArtwork(sheet).size(MINI_ART_SIZE),
                )
            } else {
                AsyncImage(
                    model = remember(path) { ImageRequest.Builder(context).data(path).memoryCacheKey(miniArtKey(path)).build() },
                    contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.miniArtwork(sheet).size(MINI_ART_SIZE).clip(RoundedCornerShape(MINI_ART_CORNER)).background(g.fill(0.08f)),
                )
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(s.metadata.title?.toString().orEmpty(), color = g.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val notice by vm.notice.collectAsStateWithLifecycle()
                Text(notice ?: s.metadata.artist?.toString().orEmpty(), color = g.ink.copy(alpha = 0.6f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            current?.let { t ->
                val liked = t.rating >= 5
                Box(
                    Modifier.bubbleClickable(pressedScale = 0.8f) { vm.toggleFavorite(t) }.size(40.dp).clip(CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (liked) "Retirer des titres likés" else "Liker",
                        tint = if (liked) MaterialTheme.colorScheme.primary else g.ink.copy(alpha = 0.6f),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Box(
                Modifier.bubbleClickable(pressedScale = 0.8f) { vm.player.togglePlay() }.size(40.dp).clip(CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                PlayPauseIcon(s.playRequested, g.ink)
            }
        }
        // Progression : un trait discret au bas de la pastille.
        val progress = if (s.durationMs > 0) (s.positionMs.toFloat() / s.durationMs).coerceIn(0f, 1f) else 0f
        Box(Modifier.align(Alignment.BottomStart).padding(horizontal = 18.dp).fillMaxWidth().height(2.dp).background(g.line(0.12f))) {
            Box(Modifier.fillMaxWidth(progress).height(2.dp).background(MaterialTheme.colorScheme.primary))
        }
    }
}

// ---------------------------------------------------------------- Accueil

@Composable
private fun HomeContent(
    vm: MainViewModel,
    padding: PaddingValues,
    onOpenAlbum: (Long) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenPlaylist: (PlaylistRef) -> Unit,
    onCreatePlaylist: () -> Unit,
    scan: ScanProgress,
    onGuide: () -> Unit,
    onManageFolders: () -> Unit,
) {
    val g = glassColors()
    val albums by vm.albums.collectAsStateWithLifecycle()
    val artists by vm.libraryArtists.collectAsStateWithLifecycle()
    if (albums.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(padding).padding(32.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Image(painterResource(R.drawable.tashu_logo), contentDescription = null, modifier = Modifier.size(120.dp))
                if (scan.running) {
                    CircularProgressIndicator(Modifier.size(24.dp), color = g.ink, strokeWidth = 2.dp)
                    Text("Recherche de ta musique…", color = g.ink.copy(alpha = 0.7f), textAlign = TextAlign.Center)
                } else {
                    val drive = vm.source.collectAsStateWithLifecycle().value == MusicSource.DRIVE
                    Text(
                        if (!drive) "Aucun morceau trouvé pour l'instant. Copie ta musique dans le dossier Music ou Téléchargements de ton téléphone : elle apparaîtra ici toute seule."
                        else "Aucun morceau trouvé dans tes dossiers Drive. Choisis-en d'autres, ou actualise la bibliothèque dans le menu.",
                        color = g.ink.copy(alpha = 0.7f), textAlign = TextAlign.Center,
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassOption("Bien ranger sa musique", selected = true, onClick = onGuide)
                        if (drive) GlassOption("Dossiers Drive", selected = false, onClick = onManageFolders)
                    }
                }
            }
        }
        return
    }
    val recent = remember(albums) {
        albums.sortedWith(compareByDescending<Album> { it.lastPlayedAt ?: 0L }.thenByDescending { it.dateAdded }).take(8)
    }
    val added = remember(albums) { albums.sortedByDescending { it.dateAdded }.take(15) }
    val forgotten by vm.rediscover.collectAsStateWithLifecycle()
    val photos by vm.artistPhotos.collectAsStateWithLifecycle()
    val topArtists = remember(artists) { artists.sortedByDescending { it.trackCount }.take(15) }
    val liked by vm.likedTracks.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                recent.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { a -> CompactCard(a, Modifier.weight(1f), onOpenAlbum) }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        item { SectionTitle("Ajoutés récemment") }
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                items(added, key = { it.id }) { a -> AlbumCard(a, 148.dp, "recent", onOpenAlbum) }
            }
        }
        // Playlists : Titres likés d'abord, puis celles de l'utilisateur (les plus récemment modifiées), puis « Nouvelle ».
        item { SectionTitle("Tes playlists") }
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                item(key = "liked") {
                    PlaylistCard({ LikedCover(coversOf(liked), 148.dp, 8.dp) }, LIKED_TITLE, titlesLabel(liked.size)) { onOpenPlaylist(PlaylistRef.Liked) }
                }
                items(playlists, key = { it.id }) { p ->
                    PlaylistCard({ PlaylistCover(p.covers, 148.dp, 8.dp) }, p.name, titlesLabel(p.trackCount)) { onOpenPlaylist(PlaylistRef.User(p.id)) }
                }
                item(key = "new") {
                    PlaylistCard({ CreateCover(148.dp, 8.dp) }, "Nouvelle playlist", null, onCreatePlaylist)
                }
            }
        }
        if (forgotten.isNotEmpty()) {
            item { SectionTitle("Pas écouté depuis longtemps") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(forgotten, key = { it.id }) { a -> AlbumCard(a, 148.dp, "forgotten", onOpenAlbum) }
                }
            }
        }
        item { SectionTitle("Vos artistes") }
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                items(topArtists, key = { it.key }) { ar ->
                    ArtistCredit(ar.name, onOpenArtist) { open -> ArtistCircle(ar, artistImage(ar.name, photos, ar.cover), 112.dp, open) }
                }
            }
        }
    }
}

@Composable
private fun CompactCard(a: Album, modifier: Modifier, onOpenAlbum: (Long) -> Unit) {
    val g = glassColors()
    val open = rememberAlbumOpener("top", onOpenAlbum)
    Row(
        modifier
            .bubbleClickable(pressedScale = 0.95f, onClick = { open(a) })
            .height(56.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(g.fill(0.08f))
            .border(1.dp, g.line(0.06f), RoundedCornerShape(8.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(model = rememberCoverRequest(a.artworkPath), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.coverFlight(coverKey("top", a.id)).size(56.dp).clip(RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp)).background(g.fill(0.06f)))
        Text(a.title, color = g.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 10.dp))
    }
}

@Composable
internal fun SectionTitle(text: String, action: (@Composable () -> Unit)? = null) {
    val g = glassColors()
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 26.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = g.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}

/** Carte de playlist de l'Accueil : même gabarit que les cartes d'album (visuel carré, titre, nombre de titres). */
@Composable
private fun PlaylistCard(cover: @Composable () -> Unit, title: String, subtitle: String?, onClick: () -> Unit) {
    val g = glassColors()
    Column(Modifier.bubbleClickable(pressedScale = 0.94f, onClick = onClick).width(148.dp)) {
        cover()
        Text(title, color = g.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
        subtitle?.let { Text(it, color = g.ink.copy(alpha = 0.6f), fontSize = 12.sp, maxLines = 1) }
    }
}

@Composable
private fun AlbumCard(a: Album, size: Dp, slot: String, onOpenAlbum: (Long) -> Unit) {
    val g = glassColors()
    val open = rememberAlbumOpener(slot, onOpenAlbum)
    Column(Modifier.bubbleClickable(pressedScale = 0.94f) { open(a) }.width(size)) {
        AsyncImage(
            model = rememberCoverRequest(a.artworkPath), contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.coverFlight(coverKey(slot, a.id)).size(size).clip(RoundedCornerShape(8.dp)).background(g.fill(0.06f)),
        )
        Text(a.title, color = g.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
        Text(a.artist, color = g.ink.copy(alpha = 0.6f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ArtistCircle(artist: LibraryArtist, artwork: String?, size: Dp, onClick: () -> Unit) {
    val g = glassColors()
    Column(Modifier.bubbleClickable(pressedScale = 0.94f, onClick = onClick).width(size), horizontalAlignment = Alignment.CenterHorizontally) {
        AsyncImage(
            model = artwork, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(CircleShape).background(g.fill(0.06f)).border(1.dp, g.border, CircleShape),
        )
        Text(artist.name, color = g.ink, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
    }
}

// ---------------------------------------------------------------- Recherche

@Composable
private fun SearchContent(vm: MainViewModel, padding: PaddingValues, playingId: String?, actions: TrackActions, onOpenAlbum: (Long) -> Unit, onOpenArtist: (String) -> Unit) {
    val g = glassColors()
    val photos by vm.artistPhotos.collectAsStateWithLifecycle()
    val blank by remember { derivedStateOf { vm.searchText.isBlank() } }
    val results by vm.searchResults.collectAsStateWithLifecycle()
    val recent by vm.recentSearches.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(SearchFilter.ALL) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        item {
            SearchField(vm)
        }
        if (blank && recent.isNotEmpty()) {
            item { SectionTitle("Recherches récentes") { PillButton("Effacer", vm::forgetAllSearches) } }
            items(recent, key = { "recent:$it" }) { q -> RecentSearchRow(q, onPick = { vm.setSearch(q) }, onRemove = { vm.forgetSearch(q) }) }
        }
        // Tant que la première recherche n'est pas finie, rien : « Aucun résultat » serait faux.
        if (blank || results.query.isEmpty()) return@LazyColumn
        item {
            Row(
                Modifier.padding(top = 14.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SearchFilter.entries.forEach { f ->
                    val n = when (f) {
                        SearchFilter.ALL -> null
                        SearchFilter.TRACKS -> results.tracks.size
                        SearchFilter.ALBUMS -> results.albums.size
                        SearchFilter.ARTISTS -> results.artists.size
                    }
                    Chip(if (n == null) f.label else "${f.label}  $n", selected = f == filter) { filter = f }
                }
            }
        }
        if (results.isEmpty) {
            item { Text("Aucun résultat pour « ${results.query} ».", color = g.ink.copy(alpha = 0.6f), modifier = Modifier.padding(24.dp)) }
            return@LazyColumn
        }
        searchSections(results, photos, filter, playingId, vm, actions, { vm.rememberSearch(); onOpenAlbum(it) }, { vm.rememberSearch(); onOpenArtist(it) }, onSeeAll = { filter = it }, g = g)
    }
}

/** Champ de recherche en verre. À part pour que taper une lettre ne redessine que lui, pas la liste des résultats. */
@Composable
private fun SearchField(vm: MainViewModel) {
    val g = glassColors()
    val query = vm.searchText
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { if (query.isEmpty()) focus.requestFocus() }
    Row(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .height(50.dp)
            .clip(CircleShape)
            .background(g.fill(0.10f))
            .border(1.dp, g.border, CircleShape)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = g.ink.copy(alpha = 0.7f))
        Box(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            if (query.isEmpty()) Text("Artistes, morceaux, albums", color = g.ink.copy(alpha = 0.45f), fontSize = 16.sp)
            BasicTextField(
                value = vm.searchField,
                onValueChange = vm::onSearchChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = g.ink, fontSize = 16.sp),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide(); vm.rememberSearch() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        }
        if (query.isNotEmpty()) {
            Icon(Icons.Rounded.Close, "Effacer", tint = g.ink.copy(alpha = 0.7f), modifier = Modifier.clip(CircleShape).clickable { vm.setSearch("") })
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.searchSections(
    r: SearchResults,
    photos: Map<String, String>,
    filter: SearchFilter,
    playingId: String?,
    vm: MainViewModel,
    actions: TrackActions,
    onOpenAlbum: (Long) -> Unit,
    onOpenArtist: (String) -> Unit,
    onSeeAll: (SearchFilter) -> Unit,
    g: GlassColors,
) {
    val all = filter == SearchFilter.ALL
    if ((all || filter == SearchFilter.ARTISTS) && r.artists.isNotEmpty()) {
        item { SectionTitle("Artistes · ${r.artists.size}") { if (all && r.artists.size > 3) SeeAll { onSeeAll(SearchFilter.ARTISTS) } } }
        if (all) {
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(r.artists, key = { it.key }) { ar ->
                        ArtistCredit(ar.name, onOpenArtist) { open -> ArtistCircle(ar, artistImage(ar.name, photos, ar.cover), 96.dp, open) }
                    }
                }
            }
        } else {
            items(r.artists, key = { it.key }) { ar ->
                ArtistCredit(ar.name, onOpenArtist) { open ->
                Row(Modifier.fillMaxWidth().clickable(onClick = open).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    AsyncImage(model = artistImage(ar.name, photos, ar.cover), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(56.dp).clip(CircleShape).background(g.fill(0.06f)))
                    Column(Modifier.padding(start = 14.dp)) {
                        Text(ar.name, color = g.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text("${ar.albumCount} album${if (ar.albumCount > 1) "s" else ""}, ${ar.trackCount} morceaux", color = g.ink.copy(alpha = 0.6f), fontSize = 12.sp)
                    }
                }
                }
            }
        }
    }
    if ((all || filter == SearchFilter.ALBUMS) && r.albums.isNotEmpty()) {
        item { SectionTitle("Albums · ${r.albums.size}") { if (all && r.albums.size > 3) SeeAll { onSeeAll(SearchFilter.ALBUMS) } } }
        if (all) {
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(r.albums, key = { it.id }) { a -> AlbumCard(a, 132.dp, "search", onOpenAlbum) }
                }
            }
        } else {
            items(r.albums, key = { it.id }) { a ->
                val open = rememberAlbumOpener("searchList", onOpenAlbum)
                Row(Modifier.fillMaxWidth().clickable { open(a) }.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    AsyncImage(model = rememberCoverRequest(a.artworkPath), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.coverFlight(coverKey("searchList", a.id)).size(56.dp).clip(RoundedCornerShape(6.dp)).background(g.fill(0.06f)))
                    Column(Modifier.padding(start = 14.dp)) {
                        Text(a.title, color = g.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(listOfNotNull(a.artist, a.year?.toString()).joinToString(", "), color = g.ink.copy(alpha = 0.6f), fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
        }
    }
    if ((all || filter == SearchFilter.TRACKS) && r.tracks.isNotEmpty()) {
        item {
            SectionTitle("Morceaux · ${r.tracks.size}") {
                Row(
                    Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primary).clickable { vm.rememberSearch(); vm.play(r.tracks, 0) }.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                    Text("Lire les résultats", color = MaterialTheme.colorScheme.onPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp))
                }
            }
        }
        val shown = if (all) r.tracks.take(30) else r.tracks
        itemsIndexed(shown, key = { _, t -> t.id }) { i, t -> TrackListRow(t, t.id == playingId, actions, onClick = { vm.rememberSearch(); vm.play(r.tracks, i) }) }
        if (all && r.tracks.size > shown.size) item { Box(Modifier.padding(16.dp)) { SeeAll { onSeeAll(SearchFilter.TRACKS) } } }
    }
}

@Composable
private fun RecentSearchRow(query: String, onPick: () -> Unit, onRemove: () -> Unit) {
    val g = glassColors()
    Row(Modifier.fillMaxWidth().clickable(onClick = onPick).padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.History, null, tint = g.ink.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
        Text(query, color = g.ink, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 14.dp))
        Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onRemove), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Close, "Retirer « $query »", tint = g.ink.copy(alpha = 0.5f), modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun SeeAll(onClick: () -> Unit) = PillButton("Voir tout", onClick)

@Composable
private fun PillButton(label: String, onClick: () -> Unit) {
    val g = glassColors()
    Text(
        label, color = g.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.bubbleClickable(onClick = onClick).clip(CircleShape).border(1.dp, g.border, CircleShape).padding(horizontal = 14.dp, vertical = 7.dp),
    )
}
