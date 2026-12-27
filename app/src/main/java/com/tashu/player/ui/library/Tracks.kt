package com.tashu.player.ui.library

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.tashu.player.domain.model.FolderInfo
import com.tashu.player.domain.model.Track
import com.tashu.player.domain.model.TrackListSort
import com.tashu.player.domain.model.artistNames
import com.tashu.player.domain.model.genreGroup
import com.tashu.player.ui.MainViewModel
import com.tashu.player.ui.theme.bubbleClickable
import com.tashu.player.ui.theme.glassColors
import kotlinx.coroutines.flow.flowOf

/** Ce que propose le menu … d'un morceau ; [openAlbum] et [openArtist] nuls = entrée absente. */
@Immutable
internal class TrackActions(
    val addToPlaylist: (List<Track>) -> Unit,
    val playNext: (Track) -> Unit,
    val openAlbum: ((Long) -> Unit)?,
    val openArtist: ((String) -> Unit)?,
)

/** Actions du menu d'un morceau, avec le choix de la playlist (feuille du bas) qu'ouvre « Ajouter à une playlist ». */
@Composable
internal fun rememberTrackActions(vm: MainViewModel, onOpenAlbum: ((Long) -> Unit)?, onOpenArtist: ((String) -> Unit)?): TrackActions {
    var adding by remember { mutableStateOf<List<String>?>(null) }
    adding?.let { ids ->
        val context = LocalContext.current.applicationContext
        val playlists by vm.playlists.collectAsStateWithLifecycle()
        AddToPlaylistSheet(
            playlists = playlists,
            onPick = { p -> vm.addToPlaylist(p.id, ids) { n -> toastAdded(context, n, ids.size, p.name) }; adding = null },
            onCreate = { name -> vm.createPlaylist(name, ids) { toastAdded(context, ids.size, ids.size, name) }; adding = null },
            onDismiss = { adding = null },
        )
    }
    return TrackActions(
        addToPlaylist = { tracks -> adding = tracks.map { it.id } },
        playNext = { vm.player.enqueue(listOf(it), next = true) },
        openAlbum = onOpenAlbum,
        openArtist = onOpenArtist,
    )
}

internal fun toastAdded(context: Context, added: Int, asked: Int, playlist: String) {
    val text = when {
        added == 0 -> "Déjà dans « $playlist »"
        asked == 1 -> "Ajouté à « $playlist »"
        added == asked -> "$added titres ajoutés à « $playlist »"
        else -> "$added titres ajoutés à « $playlist », ${asked - added} déjà présents"
    }
    Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
}

/**
 * Ligne de morceau des listes (Morceaux, Dossiers, recherche, playlists, page artiste) : pochette, titre,
 * « artiste · album », petit cœur s'il est liké, durée, menu …. [handle] : poignée de glissement (playlists).
 */
@Composable
internal fun TrackListRow(
    track: Track,
    playing: Boolean,
    actions: TrackActions,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String = "${track.artist} · ${track.album}",
    horizontalPadding: Dp = 16.dp,
    handle: (@Composable () -> Unit)? = null,
) {
    val g = glassColors()
    val accent = MaterialTheme.colorScheme.primary
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier
            .fillMaxWidth()
            .bubbleClickable(pressedScale = 0.98f, onLongClick = { menuOpen = true }, onClick = onClick)
            .padding(start = horizontalPadding, end = if (handle == null) horizontalPadding - 8.dp else 0.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(contentAlignment = Alignment.Center) {
            AsyncImage(
                model = track.artworkPath, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)).background(g.fill(0.06f)),
            )
            if (playing) Icon(Icons.Rounded.Equalizer, contentDescription = "En lecture", tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(
                track.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (playing) accent else g.ink,
            )
            Text(subtitle, fontSize = 12.sp, color = g.ink.copy(alpha = 0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (track.rating >= 5) Icon(Icons.Rounded.Favorite, contentDescription = "Titre liké", tint = accent, modifier = Modifier.padding(end = 8.dp).size(14.dp))
        Text(formatDuration(track.durationMs), fontSize = 12.sp, color = g.ink.copy(alpha = 0.5f))
        TrackMenuButton(track, actions, menuOpen) { menuOpen = it }
        handle?.invoke()
    }
}

@Composable
private fun TrackMenuButton(track: Track, actions: TrackActions, open: Boolean, onOpenChange: (Boolean) -> Unit) {
    val g = glassColors()
    Box {
        Box(Modifier.size(40.dp).bubbleClickable(pressedScale = 0.8f) { onOpenChange(true) }, contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.MoreHoriz, contentDescription = "Plus d'options pour ${track.title}", tint = g.ink.copy(alpha = 0.6f))
        }
        DropdownMenu(expanded = open, onDismissRequest = { onOpenChange(false) }, containerColor = g.menu, shape = RoundedCornerShape(16.dp)) {
            MenuItem("Ajouter à une playlist", Icons.AutoMirrored.Rounded.PlaylistAdd) { onOpenChange(false); actions.addToPlaylist(listOf(track)) }
            MenuItem("Lire ensuite", Icons.Rounded.QueuePlayNext) { onOpenChange(false); actions.playNext(track) }
            actions.openAlbum?.takeIf { track.albumId >= 0 }?.let { openAlbum ->
                MenuItem("Aller à l'album", Icons.Rounded.Album) { onOpenChange(false); openAlbum(track.albumId) }
            }
            actions.openArtist?.let { openArtist ->
                val names = artistNames(track.artist)
                names.forEach { n ->
                    MenuItem(if (names.size == 1) "Aller à l'artiste" else "Aller à $n", Icons.Rounded.Person) { onOpenChange(false); openArtist(n) }
                }
            }
        }
    }
}

@Composable
internal fun MenuItem(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    val g = glassColors()
    DropdownMenuItem(
        text = { Text(label, color = g.ink) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = g.ink) },
        onClick = onClick,
    )
}

/** Onglet Morceaux : même en-tête que les albums (pastilles de genre, nombre, tri et sens), lignes avec pochette. */
@Composable
internal fun TracksContent(vm: MainViewModel, padding: PaddingValues, actions: TrackActions) {
    val tracks by vm.sortedTracks.collectAsStateWithLifecycle()
    val order by vm.trackSortOrder.collectAsStateWithLifecycle()
    val genres by vm.albumGenres.collectAsStateWithLifecycle()
    val genreFilter by vm.albumGenreFilter.collectAsStateWithLifecycle()
    val playingId = vm.player.state.collectAsStateWithLifecycle().value.mediaId
    val shown = remember(tracks, genreFilter) {
        genreFilter?.let { g -> tracks.filter { t -> t.genres.any { genreGroup(it) == g } } } ?: tracks
    }
    if (tracks.isEmpty()) {
        EmptyHint("Aucun morceau pour l'instant. Ils apparaîtront ici dès que ta musique sera trouvée.", padding)
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 16.dp)) {
        if (genres.byAlbumCount.isNotEmpty()) item(key = "genres") {
            Box(Modifier.padding(horizontal = 16.dp)) { GenreChips(genres, genreFilter) { vm.albumGenreFilter.value = it } }
        }
        item(key = "sort") {
            Box(Modifier.padding(horizontal = 16.dp)) {
                SortBar(
                    countLabel = if (shown.size == 1) "1 morceau" else "${shown.size} morceaux",
                    options = TrackListSort.entries, selected = order.sort, descending = order.descending, label = { it.label },
                    onSelect = vm::selectTrackSort, onToggleDirection = vm::toggleTrackSortDirection,
                )
            }
        }
        itemsIndexed(shown, key = { _, t -> t.id }) { i, t ->
            TrackListRow(t, t.id == playingId, actions, onClick = { vm.play(shown, i) })
        }
    }
}

/**
 * Onglet Dossiers : arborescence indexée (Drive et téléphone). Avec un seul dossier racine, on y entre directement.
 * Chaque dossier montre une pochette de sa musique, son nombre de morceaux (sous-dossiers compris) et un bouton Lecture.
 */
@Composable
internal fun FolderBrowser(vm: MainViewModel, padding: PaddingValues, actions: TrackActions) {
    val g = glassColors()
    val roots by vm.rootFolders.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val allTracks by vm.tracks.collectAsStateWithLifecycle()
    val playingId = vm.player.state.collectAsStateWithLifecycle().value.mediaId
    val stack = remember { mutableStateListOf<String>() }
    val start = roots.singleOrNull()?.id
    val currentId = stack.lastOrNull() ?: start
    val byId = remember(folders) { folders.associateBy { it.folder.id } }
    val children = remember(folders, roots, currentId) {
        if (currentId == null) roots.mapNotNull { byId[it.id] } else folders.filter { it.folder.parentId == currentId }
    }
    val files by remember(currentId) { currentId?.let(vm::folderTracks) ?: flowOf(emptyList()) }.collectAsStateWithLifecycle(emptyList())
    val tracks = remember(files) { files.sortedWith(albumOrder) }
    BackHandler(enabled = stack.isNotEmpty()) { stack.removeAt(stack.lastIndex) }

    fun playFolder(id: String) {
        val subtree = generateSequence(listOf(id)) { level -> folders.filter { it.folder.parentId in level }.map { it.folder.id }.takeIf { it.isNotEmpty() } }.flatten().toSet()
        val queue = allTracks.filter { it.folderId in subtree }
            .sortedWith(compareBy<Track> { byId[it.folderId]?.folder?.name?.lowercase() }.then(albumOrder))
        if (queue.isNotEmpty()) vm.play(queue, 0, queueName = byId[id]?.folder?.name)
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 16.dp)) {
        val current = currentId?.let(byId::get)
        if (current != null) item(key = "header") {
            val parentName = if (stack.isEmpty()) null else (stack.getOrNull(stack.lastIndex - 1) ?: start)?.let(byId::get)?.folder?.name ?: "Dossiers"
            FolderHeader(current, parentName = parentName, onUp = { stack.removeAt(stack.lastIndex) }, onPlay = { playFolder(current.folder.id) })
        }
        if (currentId == null && roots.isEmpty()) item {
            Text("Les dossiers apparaissent après la première indexation.", color = g.ink.copy(alpha = 0.6f), modifier = Modifier.padding(16.dp))
        }
        items(children, key = { it.folder.id }) { f ->
            FolderRow(f, onOpen = { stack.add(f.folder.id) }, onPlay = { playFolder(f.folder.id) })
        }
        itemsIndexed(tracks, key = { _, t -> t.id }) { i, t ->
            TrackListRow(t, t.id == playingId, actions, onClick = { vm.play(tracks, i) })
        }
    }
}

@Composable
private fun FolderHeader(folder: FolderInfo, parentName: String?, onUp: () -> Unit, onPlay: () -> Unit) {
    val g = glassColors()
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
        if (parentName != null) {
            Row(
                Modifier.bubbleClickable(pressedScale = 0.94f, onClick = onUp).clip(CircleShape).background(g.fill(0.08f)).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = g.ink, modifier = Modifier.size(16.dp))
                Text(parentName, color = g.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 6.dp))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(folder.folder.name, color = g.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(tracksLabel(folder.trackCount), color = g.ink.copy(alpha = 0.6f), fontSize = 13.sp)
            }
            HeaderButton(Icons.Rounded.PlayArrow, "Lecture", primary = true, enabled = folder.trackCount > 0, modifier = Modifier.width(132.dp), onClick = onPlay)
        }
    }
}

@Composable
private fun FolderRow(f: FolderInfo, onOpen: () -> Unit, onPlay: () -> Unit) {
    val g = glassColors()
    Row(
        Modifier.fillMaxWidth().bubbleClickable(pressedScale = 0.98f, onClick = onOpen).padding(horizontal = 16.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(6.dp)).background(g.fill(0.08f)), contentAlignment = Alignment.Center) {
            if (f.artworkPath != null) AsyncImage(model = f.artworkPath, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            else Icon(Icons.Rounded.Folder, contentDescription = null, tint = g.ink.copy(alpha = 0.5f))
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(f.folder.name, color = g.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(tracksLabel(f.trackCount), color = g.ink.copy(alpha = 0.6f), fontSize = 12.sp)
        }
        if (f.trackCount > 0) Box(
            Modifier.size(40.dp).bubbleClickable(pressedScale = 0.8f, onClick = onPlay).clip(CircleShape).background(g.fill(0.10f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = "Lire ${f.folder.name}", tint = g.ink)
        }
    }
}

/** Ordre d'un dossier d'album : disque, numéro de piste, puis titre. */
private val albumOrder = compareBy<Track>({ it.discNumber ?: 0 }, { it.trackNumber ?: Int.MAX_VALUE }, { it.title.lowercase() })

internal fun tracksLabel(n: Int) = if (n == 1) "1 morceau" else "$n morceaux"

/** En-tête de grille ou de liste : nombre d'éléments, menu des critères de tri (sens affiché) et bouton de sens. */
@Composable
internal fun <S> SortBar(
    countLabel: String,
    options: List<S>,
    selected: S,
    descending: Boolean,
    label: (S) -> String,
    onSelect: (S) -> Unit,
    onToggleDirection: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Start) {
        Text(
            countLabel,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Box {
            androidx.compose.material3.TextButton(onClick = { menuOpen = true }) {
                Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(label(selected), modifier = Modifier.padding(start = 8.dp))
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                options.forEach { s ->
                    DropdownMenuItem(
                        text = { Text(label(s)) },
                        trailingIcon = {
                            if (s == selected) Icon(
                                if (descending) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                                contentDescription = if (descending) "Décroissant" else "Croissant",
                            )
                        },
                        onClick = { onSelect(s); menuOpen = false },
                    )
                }
            }
        }
        androidx.compose.material3.IconButton(onClick = onToggleDirection) {
            Icon(
                if (descending) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                contentDescription = if (descending) "Ordre décroissant, inverser" else "Ordre croissant, inverser",
            )
        }
    }
}
