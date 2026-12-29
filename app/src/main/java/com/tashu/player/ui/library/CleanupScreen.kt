package com.tashu.player.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tashu.player.domain.model.Track
import com.tashu.player.ui.MainViewModel
import com.tashu.player.ui.menu.GlassOption
import com.tashu.player.ui.theme.AppBackground
import com.tashu.player.ui.theme.GlassCircle
import com.tashu.player.ui.theme.TashuTheme
import com.tashu.player.ui.theme.glassColors
import com.tashu.player.ui.theme.glassSource
import com.tashu.player.ui.theme.rememberArtworkSeed
import com.tashu.player.ui.theme.rememberGlassBackdrop
import com.tashu.player.ui.theme.scrollEdgeBlur

private enum class Issue(val label: String, val empty: String, val help: String) {
    ARTIST("Sans artiste", "Tous tes morceaux ont un artiste.", "Ajoute l'artiste dans les tags de ces fichiers."),
    ARTWORK("Sans pochette", "Tous tes morceaux ont une pochette.", "Mets une image cover.jpg dans le dossier de l'album, ou une pochette dans les fichiers."),
    DUPLICATES("En double", "Aucun morceau en double.", "Même titre, même artiste et même durée. Tashu ne supprime rien : à toi de choisir le fichier à garder."),
}

/** Morceaux à corriger dans les fichiers : Tashu les montre, sans rien modifier. */
@Composable
fun CleanupScreen(vm: MainViewModel, onBack: () -> Unit, onOpenAlbum: (Long) -> Unit, onOpenArtist: (String) -> Unit) {
    val found by vm.libraryIssues.collectAsStateWithLifecycle()
    val playing by vm.playing.collectAsStateWithLifecycle()
    val seed by rememberArtworkSeed(playing.artworkPath)
    val backdrop = rememberGlassBackdrop()
    var issue by rememberSaveable { mutableStateOf(Issue.ARTIST) }

    TashuTheme(seed = seed) {
        val g = glassColors()
        val actions = rememberTrackActions(vm, onOpenAlbum, onOpenArtist)
        val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Box(Modifier.fillMaxSize().background(g.base)) {
            Box(Modifier.fillMaxSize().glassSource(backdrop)) {
                AppBackground(playing.artworkPath)
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = status + 64.dp, bottom = nav + 24.dp)) {
                    val issues = found ?: return@LazyColumn
                    val tracks = when (issue) {
                        Issue.ARTIST -> issues.withoutArtist
                        Issue.ARTWORK -> issues.withoutArtwork
                        Issue.DUPLICATES -> issues.duplicates.flatten()
                    }
                    item(key = "choices") {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Issue.entries.forEach { i -> GlassOption(i.label, i == issue, Modifier.weight(1f)) { issue = i } }
                        }
                    }
                    item(key = "help") {
                        val count = if (issue == Issue.DUPLICATES) issues.duplicates.size.let { if (it == 1) "1 morceau en double" else "$it morceaux en double" } else tracksLabel(tracks.size)
                        Text(
                            if (tracks.isEmpty()) issue.empty else "$count. ${issue.help} Puis actualise la bibliothèque.",
                            color = g.ink.copy(alpha = 0.65f), fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        )
                    }
                    itemsIndexed(tracks, key = { _, t -> t.id }) { i, t ->
                        // Un peu d'air entre deux groupes de doublons.
                        val newGroup = issue == Issue.DUPLICATES && i > 0 && issues.duplicates.none { t in it && tracks[i - 1] in it }
                        TrackListRow(
                            t, t.id == playing.mediaId, actions, onClick = { vm.play(tracks, i) },
                            modifier = if (newGroup) Modifier.padding(top = 18.dp) else Modifier,
                            subtitle = if (issue == Issue.DUPLICATES) fileLabel(t) else "${t.artist} · ${t.album}",
                        )
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(status + 72.dp).scrollEdgeBlur(backdrop))
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                GlassCircle(backdrop, Icons.AutoMirrored.Rounded.ArrowBack, "Retour", onClick = onBack)
                Text(
                    "Bibliothèque à nettoyer", fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp,
                    color = g.ink, modifier = Modifier.padding(start = 14.dp),
                )
            }
        }
    }
}

/** De quoi choisir entre deux copies : album, format, débit et poids. */
private fun fileLabel(t: Track): String = listOfNotNull(
    t.album, t.codec.label, t.bitrateKbps?.let { "$it kb/s" }, "%.1f Mo".format(t.sizeBytes / 1_000_000f),
).joinToString(" · ")
