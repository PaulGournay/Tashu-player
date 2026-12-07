package com.tashu.player.ui.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.tashu.player.domain.model.Playlist
import com.tashu.player.domain.model.Track
import com.tashu.player.ui.AutoList
import com.tashu.player.ui.MainViewModel
import com.tashu.player.ui.theme.AppBackground
import com.tashu.player.ui.theme.GlassCircle
import com.tashu.player.ui.theme.TashuTheme
import com.tashu.player.ui.theme.bubbleClickable
import com.tashu.player.ui.theme.glassColors
import com.tashu.player.ui.theme.glassSource
import com.tashu.player.ui.theme.rememberArtworkSeed
import com.tashu.player.ui.theme.rememberGlassBackdrop
import com.tashu.player.ui.theme.scrollEdgeBlur
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Ce qu'ouvre l'écran d'une playlist ; [key] sert de paramètre de route. */
sealed interface PlaylistRef {
    val key: String

    object Liked : PlaylistRef { override val key = "liked" }
    data class Auto(val list: AutoList) : PlaylistRef { override val key get() = "auto:${list.key}" }
    data class User(val id: Long) : PlaylistRef { override val key get() = "p:$id" }

    companion object {
        fun parse(key: String): PlaylistRef = when {
            key == Liked.key -> Liked
            key.startsWith("auto:") -> Auto(AutoList.entries.first { it.key == key.removePrefix("auto:") })
            else -> User(key.removePrefix("p:").toLong())
        }
    }
}

const val LIKED_TITLE = "Titres likés"

internal fun titlesLabel(n: Int) = if (n == 1) "1 titre" else "$n titres"

/** Onglet Playlists : Titres likés, puis les playlists de l'utilisateur, puis les listes automatiques. */
@Composable
internal fun PlaylistsContent(vm: MainViewModel, padding: PaddingValues, onOpen: (PlaylistRef) -> Unit, onCreate: () -> Unit) {
    val liked by vm.likedTracks.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = padding.calculateTopPadding() + 4.dp, bottom = padding.calculateBottomPadding() + 16.dp)) {
        item(key = "liked") {
            PlaylistRow({ LikedCover(coversOf(liked), 56.dp) }, LIKED_TITLE, titlesLabel(liked.size)) { onOpen(PlaylistRef.Liked) }
        }
        item(key = "mine") { SectionTitle("Mes playlists") }
        items(playlists, key = { it.id }) { p ->
            PlaylistRow({ PlaylistCover(p.covers, 56.dp) }, p.name, titlesLabel(p.trackCount)) { onOpen(PlaylistRef.User(p.id)) }
        }
        item(key = "create") {
            PlaylistRow({ CreateCover(56.dp) }, "Nouvelle playlist", null, onClick = onCreate)
        }
        item(key = "auto") { SectionTitle("Listes automatiques") }
        items(AutoList.entries, key = { it.key }) { list ->
            val tracks by remember(list) { vm.autoTracks(list) }.collectAsStateWithLifecycle(emptyList())
            PlaylistRow({ PlaylistCover(coversOf(tracks), 56.dp) }, list.title, titlesLabel(tracks.size)) { onOpen(PlaylistRef.Auto(list)) }
        }
    }
}

@Composable
private fun PlaylistRow(cover: @Composable () -> Unit, title: String, subtitle: String?, onClick: () -> Unit) {
    val g = glassColors()
    Row(
        Modifier.fillMaxWidth().bubbleClickable(pressedScale = 0.98f, onClick = onClick).padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        cover()
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, color = g.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            subtitle?.let { Text(it, color = g.ink.copy(alpha = 0.6f), fontSize = 12.sp) }
        }
    }
}

internal fun coversOf(tracks: List<Track>) = tracks.mapNotNull { it.artworkPath }.distinct().take(4)

/** Mosaïque des 4 premières pochettes différentes ; moins de 4 : la première seule. */
@Composable
internal fun PlaylistCover(covers: List<String>, size: Dp, corner: Dp = 6.dp) {
    val g = glassColors()
    Box(Modifier.size(size).clip(RoundedCornerShape(corner)).background(g.fill(0.08f)), contentAlignment = Alignment.Center) {
        when {
            covers.size >= 4 -> Column {
                covers.chunked(2).forEach { row ->
                    Row { row.forEach { AsyncImage(model = it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(size / 2)) } }
                }
            }
            covers.isNotEmpty() -> AsyncImage(model = covers.first(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            else -> Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null, tint = g.ink.copy(alpha = 0.5f), modifier = Modifier.size(size * 0.42f))
        }
    }
}

/** Pochettes des derniers titres likés avec un badge cœur ; sans titre liké, un cœur sur dégradé. */
@Composable
internal fun LikedCover(covers: List<String>, size: Dp, corner: Dp = 6.dp) {
    val gradient = MaterialTheme.colorScheme.let { Brush.linearGradient(listOf(it.primary, it.tertiary)) }
    if (covers.isEmpty()) {
        Box(Modifier.size(size).clip(RoundedCornerShape(corner)).background(gradient), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.42f))
        }
        return
    }
    Box(Modifier.size(size)) {
        PlaylistCover(covers, size, corner)
        Box(
            Modifier.align(Alignment.BottomEnd).padding(size * 0.05f).size(size * 0.3f).clip(CircleShape).background(gradient)
                .border(1.dp, Color.White.copy(alpha = 0.8f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.17f))
        }
    }
}

@Composable
internal fun CreateCover(size: Dp, corner: Dp = 6.dp) {
    val g = glassColors()
    Box(Modifier.size(size).clip(RoundedCornerShape(corner)).background(g.fill(0.10f)), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.Add, contentDescription = null, tint = g.ink, modifier = Modifier.size(size * 0.42f))
    }
}

/** Choix de la playlist où ajouter des morceaux, avec création d'une nouvelle playlist. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddToPlaylistSheet(playlists: List<Playlist>, onPick: (Playlist) -> Unit, onCreate: (String) -> Unit, onDismiss: () -> Unit) {
    val g = glassColors()
    var naming by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = g.menu) {
        CompositionLocalProvider(LocalContentColor provides g.ink) {
            Text(
                "Ajouter à une playlist", color = g.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
            )
            LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = 24.dp)) {
                item(key = "new") { PlaylistRow({ CreateCover(48.dp) }, "Nouvelle playlist", null) { naming = true } }
                items(playlists, key = { it.id }) { p ->
                    PlaylistRow({ PlaylistCover(p.covers, 48.dp) }, p.name, titlesLabel(p.trackCount)) { onPick(p) }
                }
            }
        }
    }
    if (naming) PlaylistNameDialog("Nouvelle playlist", "", "Créer", onConfirm = { naming = false; onCreate(it) }, onDismiss = { naming = false })
}

@Composable
internal fun PlaylistNameDialog(title: String, initial: String, confirm: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    val g = glassColors()
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = g.menu,
        title = { Text(title, color = g.ink) },
        text = {
            OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, placeholder = { Text("Nom de la playlist") })
        },
        confirmButton = { TextButton(onClick = { onConfirm(name.trim()) }, enabled = name.isNotBlank()) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

/**
 * Écran d'une playlist, même langage que la page d'album : pochette (mosaïque), Lecture / Aléatoire, lignes de morceaux.
 * Playlists de l'utilisateur : renommer et supprimer (menu …), réordonner avec la poignée, retirer en glissant vers la gauche.
 */
@Composable
fun PlaylistScreen(
    vm: MainViewModel,
    ref: PlaylistRef,
    onBack: () -> Unit,
    onOpenPlayer: () -> Unit,
    onOpenAlbum: (Long) -> Unit,
    onOpenArtist: (String) -> Unit,
) {
    val tracksFlow: Flow<List<Track>> = remember(ref) {
        when (ref) {
            PlaylistRef.Liked -> vm.likedTracks
            is PlaylistRef.Auto -> vm.autoTracks(ref.list)
            is PlaylistRef.User -> vm.playlistTracks(ref.id)
        }
    }
    val tracks by tracksFlow.collectAsStateWithLifecycle(emptyList())
    val playlist by remember(ref) { (ref as? PlaylistRef.User)?.let { vm.playlist(it.id) } ?: flowOf(null) }.collectAsStateWithLifecycle(null)
    val user = ref as? PlaylistRef.User
    val title = when (ref) {
        PlaylistRef.Liked -> LIKED_TITLE
        is PlaylistRef.Auto -> ref.list.title
        is PlaylistRef.User -> playlist?.name.orEmpty()
    }
    val playingId = vm.player.state.collectAsStateWithLifecycle().value.mediaId
    val covers = remember(tracks) { coversOf(tracks) }
    val seed by rememberArtworkSeed(covers.firstOrNull())
    val backdrop = rememberGlassBackdrop()
    val list = rememberLazyListState()
    val collapsed by remember { derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 600 } }
    val titleAlpha by animateFloatAsState(if (collapsed) 1f else 0f, label = "title")

    // Réordonnancement : ordre local pendant le glissement, enregistré au lâcher.
    var dragOrder by remember { mutableStateOf<List<Track>?>(null) }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragDy by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(tracks) { if (draggingId == null) dragOrder = null }
    val shown = dragOrder ?: tracks

    fun drag(dy: Float) {
        dragDy += dy
        val current = dragOrder ?: return
        val items = list.layoutInfo.visibleItemsInfo
        val info = items.firstOrNull { it.key == draggingId } ?: return
        val center = info.offset + info.size / 2f + dragDy
        val target = items.firstOrNull { it.key != draggingId && it.contentType == TRACK && center > it.offset && center < it.offset + it.size } ?: return
        val from = current.indexOfFirst { it.id == draggingId }
        val to = current.indexOfFirst { it.id == target.key }
        if (from < 0 || to < 0) return
        dragOrder = current.toMutableList().apply { add(to, removeAt(from)) }
        dragDy += info.offset - target.offset
    }

    fun endDrag() {
        val order = dragOrder
        if (user != null && order != null && order.map { it.id } != tracks.map { it.id }) vm.reorderPlaylist(user.id, order.map { it.id })
        else dragOrder = null
        draggingId = null
        dragDy = 0f
    }

    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    TashuTheme(seed = seed) {
        val g = glassColors()
        val actions = rememberTrackActions(vm, onOpenAlbum, onOpenArtist)
        CompositionLocalProvider(LocalContentColor provides g.ink) {
            val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val bottomSpace = nav + 24.dp + if (playingId != null) 80.dp else 0.dp

            Box(Modifier.fillMaxSize().background(g.base)) {
                Box(Modifier.fillMaxSize().glassSource(backdrop)) {
                    AppBackground(covers.firstOrNull())
                    LazyColumn(state = list, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(top = status + 56.dp, bottom = bottomSpace)) {
                        item(key = "header") {
                            PlaylistHeader(
                                ref = ref, title = title, covers = covers, tracks = tracks,
                                onPlay = { if (tracks.isNotEmpty()) { vm.play(tracks, 0, queueName = title); onOpenPlayer() } },
                                onShuffle = { vm.player.playShuffled(tracks); onOpenPlayer() },
                            )
                        }
                        if (tracks.isEmpty() && user != null) item(key = "empty") {
                            Text(
                                "Ajoutez des morceaux depuis le menu … d'un morceau, d'un album ou du lecteur.",
                                color = g.ink.copy(alpha = 0.6f), fontSize = 14.sp, textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(32.dp),
                            )
                        }
                        itemsIndexed(shown, key = { _, t -> t.id }, contentType = { _, _ -> TRACK }) { i, t ->
                            val onClick = { vm.play(shown, i, queueName = title); onOpenPlayer() }
                            if (user == null) {
                                TrackListRow(t, t.id == playingId, actions, onClick, modifier = Modifier.animateItem())
                            } else {
                                val dragging = t.id == draggingId
                                val swipe = rememberSwipeToDismissBoxState(confirmValueChange = { v ->
                                    if (v == SwipeToDismissBoxValue.EndToStart) vm.removeFromPlaylist(user.id, t.id)
                                    v == SwipeToDismissBoxValue.EndToStart
                                })
                                SwipeToDismissBox(
                                    state = swipe,
                                    enableDismissFromStartToEnd = false,
                                    gesturesEnabled = draggingId == null,
                                    modifier = if (dragging) Modifier.zIndex(1f).graphicsLayer { translationY = dragDy } else Modifier.animateItem(),
                                    backgroundContent = {
                                        val active = swipe.dismissDirection == SwipeToDismissBoxValue.EndToStart
                                        Box(
                                            Modifier.fillMaxSize().background(if (active) MaterialTheme.colorScheme.error else Color.Transparent).padding(end = 24.dp),
                                            contentAlignment = Alignment.CenterEnd,
                                        ) {
                                            if (active) Icon(Icons.Rounded.Delete, contentDescription = "Retirer", tint = MaterialTheme.colorScheme.onError)
                                        }
                                    },
                                ) {
                                    TrackListRow(
                                        t, t.id == playingId, actions, onClick,
                                        modifier = if (dragging) Modifier.shadow(12.dp, RoundedCornerShape(10.dp)).background(g.menu, RoundedCornerShape(10.dp)) else Modifier,
                                        handle = {
                                            Box(
                                                Modifier.size(44.dp).pointerInput(t.id) {
                                                    detectVerticalDragGestures(
                                                        onDragStart = { dragOrder = shown; draggingId = t.id; dragDy = 0f },
                                                        onDragEnd = { endDrag() },
                                                        onDragCancel = { endDrag() },
                                                    ) { change, dy -> change.consume(); drag(dy) }
                                                }
                                                    // Appui tenu sur la poignée : réordonner, pas ouvrir le menu de la ligne.
                                                    .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume() } },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(Icons.Rounded.DragHandle, contentDescription = "Déplacer ${t.title}", tint = g.ink.copy(alpha = 0.5f))
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                Box(Modifier.fillMaxWidth().height(status + 84.dp).scrollEdgeBlur(backdrop))
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    GlassCircle(backdrop, Icons.AutoMirrored.Rounded.ArrowBack, "Retour", onClick = onBack)
                    Text(
                        title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = g.ink,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp).graphicsLayer { alpha = titleAlpha },
                    )
                    if (user != null) {
                        Box {
                            var open by remember { mutableStateOf(false) }
                            GlassCircle(backdrop, Icons.Rounded.MoreHoriz, "Options de la playlist") { open = true }
                            DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = g.menu, shape = RoundedCornerShape(16.dp)) {
                                MenuItem("Renommer", Icons.Rounded.Edit) { open = false; renaming = true }
                                MenuItem("Supprimer", Icons.Rounded.Delete) { open = false; deleting = true }
                            }
                        }
                    } else Spacer(Modifier.width(40.dp))
                }

                AnimatedVisibility(
                    playingId != null, enter = fadeIn(), exit = fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    GlassMiniPlayer(vm, backdrop, onOpenPlayer)
                }
            }

            if (renaming && user != null) PlaylistNameDialog(
                "Renommer la playlist", title, "Renommer",
                onConfirm = { renaming = false; vm.renamePlaylist(user.id, it) }, onDismiss = { renaming = false },
            )
            if (deleting && user != null) AlertDialog(
                onDismissRequest = { deleting = false },
                containerColor = g.menu,
                title = { Text("Supprimer « $title » ?", color = g.ink) },
                text = { Text("Les morceaux restent dans la bibliothèque.", color = g.ink.copy(alpha = 0.7f)) },
                confirmButton = { TextButton(onClick = { deleting = false; vm.deletePlaylist(user.id); onBack() }) { Text("Supprimer") } },
                dismissButton = { TextButton(onClick = { deleting = false }) { Text("Annuler") } },
            )
        }
    }
}

private const val TRACK = "track"

@Composable
private fun PlaylistHeader(ref: PlaylistRef, title: String, covers: List<String>, tracks: List<Track>, onPlay: () -> Unit, onShuffle: () -> Unit) {
    val g = glassColors()
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.shadow(30.dp, RoundedCornerShape(14.dp), ambientColor = Color.Black, spotColor = Color.Black).background(g.menu)) {
            if (ref == PlaylistRef.Liked) LikedCover(covers, 220.dp, 14.dp) else PlaylistCover(covers, 220.dp, 14.dp)
        }
        Text(
            title, fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp, color = g.ink,
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 22.dp),
        )
        val minutes = tracks.sumOf { it.durationMs } / 60_000
        Text(
            listOfNotNull(titlesLabel(tracks.size), (if (minutes >= 60) "${minutes / 60} h ${"%02d".format(minutes % 60)}" else "$minutes min").takeIf { tracks.isNotEmpty() })
                .joinToString(" · "),
            fontSize = 13.sp, color = g.ink.copy(alpha = 0.55f), modifier = Modifier.padding(top = 6.dp),
        )
        Row(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HeaderButton(Icons.Rounded.PlayArrow, "Lecture", primary = true, enabled = tracks.isNotEmpty(), modifier = Modifier.weight(1f), onClick = onPlay)
            HeaderButton(Icons.Rounded.Shuffle, "Aléatoire", primary = false, enabled = tracks.isNotEmpty(), modifier = Modifier.weight(1f), onClick = onShuffle)
        }
    }
}
