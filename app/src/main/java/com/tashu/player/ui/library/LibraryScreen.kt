package com.tashu.player.ui.library

import com.tashu.player.ui.theme.coverFlight
import com.tashu.player.ui.theme.coverKey
import com.tashu.player.ui.theme.rememberAlbumOpener
import com.tashu.player.ui.theme.rememberCoverRequest
import com.tashu.player.R
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.tashu.player.domain.model.Track
import com.tashu.player.ui.MainViewModel
import com.tashu.player.ui.menu.AppDrawer
import com.tashu.player.ui.menu.GlassOption
import com.tashu.player.ui.theme.TashuTheme
import com.tashu.player.ui.theme.rememberArtworkSeed
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.tashu.player.domain.model.Album
import com.tashu.player.domain.model.AlbumGenreIndex
import com.tashu.player.domain.model.AlbumSort
import com.tashu.player.domain.model.AlbumSortOrder
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun AlbumsGrid(vm: MainViewModel, padding: PaddingValues, onOpenAlbum: (Long) -> Unit) {
    val albums by vm.albums.collectAsStateWithLifecycle()
    val order by vm.albumSortOrder.collectAsStateWithLifecycle()
    val columns by vm.albumGridColumns.collectAsStateWithLifecycle()
    val genres by vm.albumGenres.collectAsStateWithLifecycle()
    val genreFilter by vm.albumGenreFilter.collectAsStateWithLifecycle()
    val shown = remember(albums, genres, genreFilter) {
        genreFilter?.let { g -> albums.filter { g in genres.all[it.id].orEmpty() } } ?: albums
    }
    val open = rememberAlbumOpener("grid", onOpenAlbum)
    // Espacements et textes adaptés à la densité : à 8 par ligne, pochettes seules.
    val gap = when { columns >= 6 -> 4.dp; columns >= 4 -> 8.dp; columns == 3 -> 12.dp; else -> 16.dp }
    if (albums.isEmpty()) {
        EmptyHint("Aucun album pour l'instant. Ils apparaîtront ici dès que ta musique sera trouvée.", padding)
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        contentPadding = PaddingValues(
            start = if (columns >= 6) 8.dp else 16.dp, end = if (columns >= 6) 8.dp else 16.dp,
            top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 16.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalArrangement = Arrangement.spacedBy(when { columns == 1 -> 2.dp; columns >= 4 -> gap; else -> 20.dp }),
    ) {
        if (genres.byAlbumCount.isNotEmpty()) item(key = "genres", span = { GridItemSpan(maxLineSpan) }) {
            GenreChips(genres, genreFilter) { vm.albumGenreFilter.value = it }
        }
        item(key = "sort", span = { GridItemSpan(maxLineSpan) }) {
            SortBar(
                countLabel = if (shown.size == 1) "1 album" else "${shown.size} albums",
                options = AlbumSort.entries, selected = order.sort, descending = order.descending, label = { it.label },
                onSelect = vm::selectAlbumSort, onToggleDirection = vm::toggleAlbumSortDirection,
            )
        }
        if (order.sort == AlbumSort.GENRE) {
            shown.groupBy { genres.main[it.id] }.forEach { (genre, group) ->
                item(key = "genre:$genre", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        "${genre?.let(genres::label) ?: "Genre inconnu"} · ${if (group.size == 1) "1 album" else "${group.size} albums"}",
                        style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                items(group, key = { it.id }) { a -> AlbumCell(a, columns, order.sort) { open(a) } }
            }
        } else {
            items(shown, key = { it.id }) { a -> AlbumCell(a, columns, order.sort) { open(a) } }
        }
    }
}

/** « Tous » puis chaque genre, du plus répandu au plus rare : filtre la grille quel que soit le tri. */
@Composable
internal fun GenreChips(genres: AlbumGenreIndex, selected: String?, onSelect: (String?) -> Unit) {
    val chips = rememberLazyListState()
    // Arrivée depuis une pastille de genre d'un album : la pastille choisie est amenée à l'écran.
    LaunchedEffect(Unit) { selected?.let { genres.byAlbumCount.indexOf(it) }?.takeIf { it >= 0 }?.let { chips.scrollToItem(it + 1) } }
    LazyRow(state = chips, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item(key = "all") { GlassOption("Tous", selected == null) { onSelect(null) } }
        items(genres.byAlbumCount, key = { it }) { g -> GlassOption(genres.label(g), selected == g) { onSelect(g) } }
    }
}

@Composable
private fun AlbumCell(a: Album, columns: Int, sort: AlbumSort, onClick: () -> Unit) {
    if (columns == 1) AlbumListRow(a, sort, onClick) else
    Column(Modifier.clickable(onClick = onClick)) {
        AsyncImage(
            model = rememberCoverRequest(a.artworkPath), contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.coverFlight(coverKey("grid", a.id)).fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        )
        when {
            columns >= 5 -> Unit // pochettes seules
            columns >= 3 -> Text(
                a.title, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
            else -> {
                Text(
                    a.title,
                    style = if (columns == 1) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp),
                )
                Text(a.artist, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                albumSortDetail(a, sort)?.let {
                    Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary, maxLines = 1)
                }
            }
        }
    }
}

/** Affichage « 1 par ligne » : ligne fine, pochette à gauche, infos à droite. */
@Composable
private fun AlbumListRow(a: Album, sort: AlbumSort, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = rememberCoverRequest(a.artworkPath), contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.coverFlight(coverKey("grid", a.id)).size(64.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
        )
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(a.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(a.artist, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val minutes = a.durationMs / 60_000
            val facts = listOfNotNull(
                a.year?.toString(),
                if (a.trackCount == 1) "1 morceau" else "${a.trackCount} morceaux",
                if (minutes >= 60) "${minutes / 60} h ${"%02d".format(minutes % 60)}" else "$minutes min",
            ).joinToString(", ")
            Text(
                albumSortDetail(a, sort)?.takeIf { sort != AlbumSort.YEAR && sort != AlbumSort.TRACK_COUNT && sort != AlbumSort.DURATION } ?: facts,
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Valeur du critère de tri affichée sous l'album quand elle n'est pas déjà visible (titre, artiste). */
private fun albumSortDetail(a: Album, sort: AlbumSort): String? = when (sort) {
    AlbumSort.TITLE, AlbumSort.ARTIST, AlbumSort.GENRE -> null
    AlbumSort.YEAR -> a.year?.toString() ?: "Année inconnue"
    AlbumSort.DATE_ADDED -> a.dateAdded.takeIf { it > 0 }?.let { "Ajouté le " + DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.FRENCH).format(Date(it)) }
    AlbumSort.MOST_PLAYED -> when (a.playCount) { 0 -> "Jamais écouté"; 1 -> "1 écoute"; else -> "${a.playCount} écoutes" }
    AlbumSort.LAST_PLAYED -> a.lastPlayedAt?.let { "Écouté le " + DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.FRENCH).format(Date(it)) } ?: "Jamais écouté"
    AlbumSort.TRACK_COUNT -> if (a.trackCount == 1) "1 morceau" else "${a.trackCount} morceaux"
    AlbumSort.DURATION -> (a.durationMs / 60_000).let { m -> if (m >= 60) "${m / 60} h ${"%02d".format(m % 60)}" else "$m min" }
}

@Composable
internal fun MiniPlayer(vm: MainViewModel, onOpen: () -> Unit) {
    val s by vm.player.state.collectAsStateWithLifecycle()
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Column(Modifier.navigationBarsPadding()) {
            LinearProgressIndicator(
                progress = { if (s.durationMs > 0) s.positionMs.toFloat() / s.durationMs else 0f },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = s.metadata.artworkUri?.path, contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.secondaryContainer),
                )
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(s.metadata.title?.toString().orEmpty(), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(s.metadata.artist?.toString().orEmpty(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                IconButton(onClick = { vm.player.togglePlay() }) {
                    Icon(if (s.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = if (s.isPlaying) "Pause" else "Lecture")
                }
            }
        }
    }
}

@Composable
internal fun EmptyHint(text: String, padding: PaddingValues) {
    Box(Modifier.fillMaxSize().padding(padding).padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Image(painterResource(R.drawable.tashu_logo), contentDescription = null, modifier = Modifier.size(120.dp))
            Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}
