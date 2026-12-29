package com.tashu.player.ui.library

import com.tashu.player.ui.theme.coverFlight
import com.tashu.player.ui.theme.coverKey
import com.tashu.player.ui.theme.rememberAlbumOpener
import com.tashu.player.ui.theme.rememberCoverRequest
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.tashu.player.domain.model.AlbumGenreIndex
import com.tashu.player.domain.model.artistNames
import com.tashu.player.ui.ArtistPage
import com.tashu.player.ui.MainViewModel
import com.tashu.player.ui.menu.GlassOption
import com.tashu.player.ui.theme.AppBackground
import com.tashu.player.ui.theme.GlassCircle
import com.tashu.player.ui.theme.TashuTheme
import com.tashu.player.ui.theme.bubbleClickable
import com.tashu.player.ui.theme.glassColors
import com.tashu.player.ui.theme.glassSource
import com.tashu.player.ui.theme.rememberArtworkSeed
import com.tashu.player.ui.theme.rememberGlassBackdrop
import com.tashu.player.ui.theme.scrollEdgeBlur

private const val TOP_TRACKS = 10

/** Page d'un artiste, même langage que la page d'album : photo, genres, résumé, albums, morceaux les plus écoutés, écoutes. */
@Composable
fun ArtistScreen(
    vm: MainViewModel,
    name: String,
    onBack: () -> Unit,
    onOpenAlbum: (Long) -> Unit,
    onOpenGenre: (String) -> Unit,
    onOpenPlayer: () -> Unit,
    onOpenArtist: (String) -> Unit,
) {
    val page by remember(name) { vm.artistPage(name) }.collectAsStateWithLifecycle(ArtistPage(name))
    val playingId = vm.playing.collectAsStateWithLifecycle().value.mediaId
    val image = page.photoPath ?: page.cover
    val seed by rememberArtworkSeed(image)
    val backdrop = rememberGlassBackdrop()
    val list = rememberLazyListState()
    var allTracks by rememberSaveable { mutableStateOf(false) }
    val collapsed by remember { derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 600 } }
    val titleAlpha by animateFloatAsState(if (collapsed) 1f else 0f, label = "title")

    TashuTheme(seed = seed) {
        val g = glassColors()
        val actions = rememberTrackActions(vm, onOpenAlbum, onOpenArtist)
        CompositionLocalProvider(LocalContentColor provides g.ink) {
            val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val bottomSpace = nav + 24.dp + if (playingId != null) 80.dp else 0.dp

            Box(Modifier.fillMaxSize().background(g.base)) {
                Box(Modifier.fillMaxSize().glassSource(backdrop)) {
                    AppBackground(image)
                    LazyColumn(
                        state = list,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = status + 56.dp, bottom = bottomSpace),
                    ) {
                        item(key = "header") {
                            ArtistHeader(
                                page = page, image = image, onOpenGenre = onOpenGenre,
                                onPlay = { vm.play(page.tracks, 0); onOpenPlayer() },
                                onShuffle = { vm.player.playShuffled(page.tracks); onOpenPlayer() },
                                onRadio = { vm.playArtistRadio(page.name); onOpenPlayer() },
                            )
                        }
                        if (page.albums.isNotEmpty()) {
                            item(key = "albumsTitle") { ArtistSection(if (page.albums.size == 1) "Album" else "Albums · ${page.albums.size}") }
                            item(key = "albums") {
                                LazyRow(contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    items(page.albums, key = { it.id }) { a ->
                                        val open = rememberAlbumOpener("artist:$name", onOpenAlbum)
                                        Column(Modifier.bubbleClickable(pressedScale = 0.94f) { open(a) }.width(140.dp)) {
                                            AsyncImage(
                                                model = rememberCoverRequest(a.artworkPath), contentDescription = null, contentScale = ContentScale.Crop,
                                                modifier = Modifier.coverFlight(coverKey("artist:$name", a.id)).size(140.dp).clip(RoundedCornerShape(8.dp)).background(g.fill(0.06f)),
                                            )
                                            Text(a.title, color = g.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
                                            a.year?.let { Text(it.toString(), color = g.ink.copy(alpha = 0.6f), fontSize = 12.sp) }
                                        }
                                    }
                                }
                            }
                        }
                        if (page.tracks.isNotEmpty()) {
                            item(key = "tracksTitle") { ArtistSection("Les plus écoutés") }
                            val shown = if (allTracks) page.tracks else page.tracks.take(TOP_TRACKS)
                            itemsIndexed(shown, key = { _, t -> t.id }) { i, t ->
                                val plays = page.plays[t.id] ?: 0
                                TrackListRow(
                                    t, t.id == playingId, actions, onClick = { vm.play(page.tracks, i); onOpenPlayer() },
                                    subtitle = listOfNotNull(t.album, playsLabel(plays).takeIf { plays > 0 }).joinToString(" · "),
                                    horizontalPadding = 24.dp,
                                )
                            }
                            if (page.tracks.size > TOP_TRACKS) item(key = "more") {
                                Text(
                                    if (allTracks) "Afficher moins" else "Tous les morceaux · ${page.tracks.size}",
                                    color = g.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                                        .bubbleClickable { allTracks = !allTracks }
                                        .clip(CircleShape).border(1.dp, g.border, CircleShape).padding(horizontal = 14.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }
                }

                Box(Modifier.fillMaxWidth().height(status + 84.dp).scrollEdgeBlur(backdrop))
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassCircle(backdrop, Icons.AutoMirrored.Rounded.ArrowBack, "Retour", onClick = onBack)
                    Text(
                        page.name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = g.ink,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp).graphicsLayer { alpha = titleAlpha },
                    )
                    Spacer(Modifier.width(40.dp))
                }

                AnimatedVisibility(
                    playingId != null, enter = fadeIn(), exit = fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    GlassMiniPlayer(vm, backdrop, onOpenPlayer)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArtistHeader(
    page: ArtistPage,
    image: String?,
    onOpenGenre: (String) -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onRadio: () -> Unit,
) {
    val g = glassColors()
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        AsyncImage(
            model = image, contentDescription = if (page.photoPath != null) "Photo de ${page.name}" else "Pochette", contentScale = ContentScale.Crop,
            modifier = Modifier
                .padding(top = 8.dp)
                .size(220.dp)
                .shadow(30.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(CircleShape)
                .background(g.fill(0.06f)),
        )
        Text(
            page.name, fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp, color = g.ink,
            textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 20.dp),
        )
        Text(
            if (page.totalPlays == 0) "Pas encore écouté" else "${playsLabel(page.totalPlays)} · ${listenedLabel(page.listenedMs)} d'écoute",
            fontSize = 13.sp, color = g.ink.copy(alpha = 0.6f), modifier = Modifier.padding(top = 4.dp),
        )
        if (page.genres.isNotEmpty()) {
            FlowRow(
                Modifier.padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                page.genres.forEach { group -> GlassOption(AlbumGenreIndex().label(group), selected = false) { onOpenGenre(group) } }
            }
        }
        val enabled = page.tracks.isNotEmpty()
        Row(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HeaderButton(Icons.Rounded.PlayArrow, "Lecture", primary = true, enabled = enabled, modifier = Modifier.weight(1f), onClick = onPlay)
            HeaderButton(Icons.Rounded.Shuffle, "Aléatoire", primary = false, enabled = enabled, modifier = Modifier.weight(1f), onClick = onShuffle)
        }
        HeaderButton(Icons.Rounded.Radio, "Radio", primary = false, enabled = enabled, modifier = Modifier.fillMaxWidth().padding(top = 12.dp), onClick = onRadio)
        page.summary?.let { summary -> Summary(summary, page.summaryLang, page.summaryUrl) }
    }
}

/** Introduction Wikipédia, repliée sur quatre lignes, avec sa source. */
@Composable
private fun Summary(text: String, lang: String?, url: String?) {
    val g = glassColors()
    val uri = LocalUriHandler.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    var overflows by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(top = 22.dp).animateContentSize()) {
        Text(
            text, fontSize = 14.sp, lineHeight = 20.sp, color = g.ink.copy(alpha = 0.85f),
            maxLines = if (expanded) Int.MAX_VALUE else 4, overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!expanded) overflows = it.hasVisualOverflow },
            modifier = Modifier.bubbleClickable(pressedScale = 0.99f) { expanded = !expanded },
        )
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (overflows || expanded) {
                Text(
                    if (expanded) "Réduire" else "Lire la suite", fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary, modifier = Modifier.bubbleClickable { expanded = !expanded },
                )
                Spacer(Modifier.weight(1f))
            }
            Text(
                if (lang == "en") "Wikipédia (anglais)" else "Wikipédia", fontSize = 11.sp, color = g.ink.copy(alpha = 0.5f),
                modifier = if (url != null) Modifier.bubbleClickable { uri.openUri(url) } else Modifier,
            )
        }
    }
}

@Composable
private fun ArtistSection(title: String) {
    Text(
        title, color = glassColors().ink, fontSize = 22.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 12.dp),
    )
}

/**
 * Rend un crédit d'artiste cliquable : [content] reçoit l'action qui ouvre la page de l'artiste, ou, pour un crédit à
 * plusieurs artistes (« A, B », « A feat. B »), un menu pour choisir lequel.
 */
@Composable
fun ArtistCredit(credit: String, onOpenArtist: (String) -> Unit, content: @Composable (open: () -> Unit) -> Unit) {
    val g = glassColors()
    val names = remember(credit) { artistNames(credit) }
    var choosing by remember { mutableStateOf(false) }
    Box {
        content {
            when {
                names.size == 1 -> onOpenArtist(names.single())
                names.size > 1 -> choosing = true
            }
        }
        DropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }, containerColor = g.menu, shape = RoundedCornerShape(16.dp)) {
            names.forEach { n ->
                DropdownMenuItem(text = { Text(n, color = g.ink) }, onClick = { choosing = false; onOpenArtist(n) })
            }
        }
    }
}

private fun playsLabel(n: Int) = if (n == 1) "1 écoute" else "$n écoutes"

private fun listenedLabel(ms: Long): String {
    val min = ms / 60_000
    return if (min >= 60) "${min / 60} h ${"%02d".format(min % 60)}" else "$min min"
}
