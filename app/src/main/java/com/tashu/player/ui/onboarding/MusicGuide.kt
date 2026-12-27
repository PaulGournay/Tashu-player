package com.tashu.player.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tashu.player.ui.menu.GlassOption
import com.tashu.player.ui.menu.Section
import com.tashu.player.ui.theme.AppBackground
import com.tashu.player.ui.theme.GlassCircle
import com.tashu.player.ui.theme.glassColors
import com.tashu.player.ui.theme.glassSource
import com.tashu.player.ui.theme.rememberGlassBackdrop
import com.tashu.player.ui.theme.scrollEdgeBlur

/** Aide « Bien ranger sa musique » : un exemple de dossiers et les règles, pour le téléphone et pour Drive. */
@Composable
fun MusicGuideScreen(onBack: () -> Unit, startOnDrive: Boolean = false) {
    val g = glassColors()
    val backdrop = rememberGlassBackdrop()
    val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var drive by rememberSaveable { mutableStateOf(startOnDrive) }
    Box(Modifier.fillMaxSize().background(g.base)) {
        Box(Modifier.fillMaxSize().glassSource(backdrop)) { AppBackground(null) }
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).displayCutoutPadding(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = status + 68.dp, bottom = nav + 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    GlassOption("Téléphone", !drive, Modifier.weight(1f)) { drive = false }
                    GlassOption("Google Drive", drive, Modifier.weight(1f)) { drive = true }
                }
                Section(backdrop, "Un dossier par album") {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        TreeRow(0, Icons.Rounded.Folder, "Music", if (drive) "sur ton Drive" else "sur ton téléphone")
                        TreeRow(1, Icons.Rounded.Folder, "Daft Punk", "l'artiste")
                        TreeRow(2, Icons.Rounded.Folder, "Discovery", "l'album")
                        TreeRow(3, Icons.Rounded.MusicNote, "01 One More Time.mp3")
                        TreeRow(3, Icons.Rounded.MusicNote, "02 Aerodynamic.mp3")
                        if (drive) {
                            TreeRow(3, Icons.Rounded.Image, "cover.jpg", "la pochette")
                            TreeRow(3, Icons.Rounded.Lyrics, "01 One More Time.lrc", "les paroles")
                        }
                    }
                }
                Section(backdrop, "Les règles") {
                    Rule(1, if (drive) "Chaque dossier devient un album. N'y mélange pas plusieurs albums." else "Mets chaque album dans son dossier, lui-même dans celui de l'artiste.")
                    Rule(2, "Commence le nom des morceaux par leur numéro : ils se lisent dans l'ordre.")
                    Rule(
                        3,
                        if (drive) "Ajoute une image cover.jpg dans le dossier, sinon Tashu prend celle des morceaux."
                        else "La pochette doit être dans le fichier du morceau : Android ne laisse pas lire les images posées à côté.",
                    )
                }
                Section(backdrop, if (drive) "Et les tags ?" else "Déjà en vrac ?") {
                    Text(
                        if (drive) "Le nom de l'album et de l'artiste viennent des infos des morceaux (tags). Sans elles, l'album prend le nom du dossier."
                        else "Si tes morceaux contiennent leurs infos (titre, artiste, album), ne change rien : Tashu les range tout seul, même en vrac dans Téléchargements.",
                        fontSize = 15.sp, lineHeight = 21.sp, color = g.ink.copy(alpha = 0.8f),
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(status + 84.dp).scrollEdgeBlur(backdrop))
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().displayCutoutPadding().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassCircle(backdrop, Icons.AutoMirrored.Rounded.ArrowBack, "Retour", onClick = onBack)
            Text(
                "Bien ranger sa musique", fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp,
                color = g.ink, modifier = Modifier.padding(start = 14.dp),
            )
        }
    }
}

@Composable
private fun TreeRow(level: Int, icon: ImageVector, name: String, role: String? = null) {
    val g = glassColors()
    Row(
        Modifier.semantics(mergeDescendants = true) { }.fillMaxWidth().padding(start = (level * 22).dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = g.ink.copy(alpha = if (role != null && level > 0) 1f else 0.65f), modifier = Modifier.size(20.dp))
        Text(
            name, fontSize = 15.sp, fontWeight = if (icon == Icons.Rounded.Folder) FontWeight.SemiBold else FontWeight.Normal, color = g.ink,
            modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
        )
        role?.let {
            Text(
                it, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = g.ink.copy(alpha = 0.8f),
                modifier = Modifier.clip(CircleShape).background(g.fill(0.12f)).padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun Rule(number: Int, text: String) {
    val g = glassColors()
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("$number", fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold, color = g.ink)
        Text(text, fontSize = 15.sp, lineHeight = 21.sp, color = g.ink.copy(alpha = 0.8f))
    }
}
