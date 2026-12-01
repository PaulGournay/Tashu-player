package com.tashu.player.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.tashu.player.ui.ArtistSort
import com.tashu.player.ui.MainViewModel
import com.tashu.player.ui.artistImage
import com.tashu.player.ui.theme.bubbleClickable
import com.tashu.player.ui.theme.glassColors

/**
 * Bibliothèque > Artistes : grille de ronds (photo de l'artiste, sinon une de ses pochettes), nom et nombre de morceaux.
 * Mêmes pastilles de genre que les albums (filtre partagé), tri par nom ou par nombre de morceaux.
 * Toucher un artiste ouvre sa page.
 */
@Composable
internal fun ArtistsContent(vm: MainViewModel, padding: PaddingValues, onOpenArtist: (String) -> Unit) {
    val g = glassColors()
    val artists by vm.sortedLibraryArtists.collectAsStateWithLifecycle()
    val order by vm.artistSortOrder.collectAsStateWithLifecycle()
    val genres by vm.albumGenres.collectAsStateWithLifecycle()
    val genreFilter by vm.albumGenreFilter.collectAsStateWithLifecycle()
    val photos by vm.artistPhotos.collectAsStateWithLifecycle()
    val shown = remember(artists, genreFilter) { genreFilter?.let { f -> artists.filter { f in it.genres } } ?: artists }
    if (artists.isEmpty()) {
        EmptyHint("Aucun artiste pour l'instant. L'indexation de vos dossiers Drive les fera apparaître ici.", padding)
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        if (genres.byAlbumCount.isNotEmpty()) item(key = "genres", span = { GridItemSpan(maxLineSpan) }) {
            GenreChips(genres, genreFilter) { vm.albumGenreFilter.value = it }
        }
        item(key = "sort", span = { GridItemSpan(maxLineSpan) }) {
            SortBar(
                countLabel = if (shown.size == 1) "1 artiste" else "${shown.size} artistes",
                options = ArtistSort.entries, selected = order.sort, descending = order.descending, label = { it.label },
                onSelect = vm::selectArtistSort, onToggleDirection = vm::toggleArtistSortDirection,
            )
        }
        items(shown, key = { it.key }) { a ->
            Column(
                Modifier.bubbleClickable(pressedScale = 0.94f) { onOpenArtist(a.name) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AsyncImage(
                    model = artistImage(a.name, photos, a.cover), contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(CircleShape).background(g.fill(0.06f)),
                )
                Text(
                    a.name, color = g.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp),
                )
                Text(tracksLabel(a.trackCount), color = g.ink.copy(alpha = 0.6f), fontSize = 12.sp, maxLines = 1)
            }
        }
    }
}
