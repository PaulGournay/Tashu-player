package com.tashu.player.ui.menu

import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.text.style.TextOverflow
import com.tashu.player.drive.scan.ScanProgress
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.tashu.player.ui.theme.GlassBackdrop
import com.tashu.player.ui.theme.glassColors
import com.tashu.player.ui.theme.bubbleClickable
import com.tashu.player.ui.theme.liquidGlass
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.tashu.player.R
import com.tashu.player.ui.onboarding.rememberLocalMusicAccess
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Cloud
import com.tashu.player.local.MusicSource
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** Menu latéral : panneau flottant en verre « Clear », raccourcis de la bibliothèque et accès à la personnalisation. */
@Composable
fun AppDrawer(
    backdrop: GlassBackdrop,
    onLibrary: () -> Unit,
    source: MusicSource,
    onSource: (MusicSource) -> Unit,
    driveFolders: Int,
    onManageFolders: () -> Unit,
    onGuide: () -> Unit,
    scan: ScanProgress,
    onRescan: () -> Unit,
    onPersonalize: () -> Unit,
    onStats: () -> Unit,
    onCleanup: () -> Unit,
) {
    ModalDrawerSheet(
        windowInsets = WindowInsets(0),
        drawerContainerColor = Color.Transparent,
        drawerTonalElevation = 0.dp,
        drawerShape = RoundedCornerShape(0.dp),
    ) {
        val g = glassColors()
        Column(
            Modifier
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 10.dp)
                .fillMaxHeight()
                .liquidGlass(backdrop, corner = 34.dp, veil = 0.55f, lens = 30.dp, frost = 22.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Header()
            Spacer(Modifier.height(18.dp))
            DrawerItem(Icons.Rounded.LibraryMusic, "Bibliothèque", selected = true, onClick = onLibrary)
            SourceItem(source, onSource)
            if (source == MusicSource.DRIVE) DrawerItem(
                Icons.Rounded.FolderOpen, "Dossiers Drive", selected = false, detail = "$driveFolders", onClick = onManageFolders,
            )
            ScanCard(scan, onRescan)
            DrawerItem(Icons.AutoMirrored.Rounded.HelpOutline, "Bien ranger sa musique", selected = false, onClick = onGuide)
            DrawerItem(Icons.Rounded.CleaningServices, "Bibliothèque à nettoyer", selected = false, onClick = onCleanup)
            DrawerItem(Icons.Rounded.BarChart, "Statistiques", selected = false, onClick = onStats)
            DrawerItem(Icons.Rounded.Palette, "Personnalisation", selected = false, onClick = onPersonalize)
            UpdateCard()
            Box(Modifier.padding(vertical = 14.dp).fillMaxWidth().height(1.dp).background(g.line(0.10f)))
            Credits()
        }
    }
}

@Composable
private fun Header() {
    val scheme = MaterialTheme.colorScheme
    val g = glassColors()
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
        Image(
            painter = painterResource(R.drawable.tashu_logo),
            contentDescription = null,
            modifier = Modifier.size(52.dp).clip(CircleShape),
        )
        Column(Modifier.padding(start = 14.dp)) {
            Text(stringResource(R.string.app_name), fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp, color = g.ink)
            Text("Ta musique, partout avec toi", fontSize = 12.sp, color = g.ink.copy(alpha = 0.6f))
        }
    }
}

@Composable
private fun DrawerItem(icon: ImageVector, label: String, selected: Boolean, detail: String? = null, onClick: () -> Unit) {
    val g = glassColors()
    Row(
        Modifier
            .bubbleClickable(pressedScale = 0.95f, onClick = onClick)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) g.fill(0.13f) else Color.Transparent)
            .then(if (selected) Modifier.border(1.dp, Brush.linearGradient(listOf(g.line(0.45f), g.line(0.04f), g.line(0.25f))), RoundedCornerShape(16.dp)) else Modifier)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = g.ink.copy(alpha = if (selected) 1f else 0.75f), modifier = Modifier.size(22.dp))
        Text(label, fontSize = 15.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, color = g.ink, modifier = Modifier.weight(1f).padding(start = 14.dp))
        detail?.let { Text(it, fontSize = 13.sp, color = g.ink.copy(alpha = 0.6f)) }
    }
}

/** Source de la bibliothèque, téléphone ou Drive : la toucher propose de passer à l'autre. */
@Composable
private fun SourceItem(source: MusicSource, onSource: (MusicSource) -> Unit) {
    val g = glassColors()
    val local = source == MusicSource.LOCAL
    val access = rememberLocalMusicAccess(onGranted = { onSource(MusicSource.LOCAL) })
    var confirming by remember { mutableStateOf(false) }
    DrawerItem(
        if (local) Icons.Rounded.PhoneAndroid else Icons.Rounded.Cloud, if (local) "Musique du téléphone" else "Google Drive",
        selected = false, detail = "Changer", onClick = { confirming = true },
    )
    if (local && !access.granted || access.denied) DrawerItem(
        Icons.Rounded.Lock, if (access.blocked) "Accès à la musique refusé : ouvrir les réglages" else "Accès à la musique refusé : autoriser",
        selected = false, onClick = access.request,
    )
    if (confirming) AlertDialog(
        onDismissRequest = { confirming = false },
        containerColor = g.menu,
        title = { Text(if (local) "Passer à Google Drive ?" else "Passer à la musique du téléphone ?", color = g.ink) },
        text = {
            Text(
                "Tashu se relance avec l'autre bibliothèque. Celle-ci est gardée avec ses likes, ses playlists et ses statistiques : tu la retrouves en revenant.",
                color = g.ink.copy(alpha = 0.8f),
            )
        },
        confirmButton = {
            TextButton(onClick = { confirming = false; if (local) onSource(MusicSource.DRIVE) else access.request() }) { Text("Changer") }
        },
        dismissButton = { TextButton(onClick = { confirming = false }) { Text("Annuler") } },
    )
}

/**
 * Actualisation de la bibliothèque : bouton au repos ; pendant l'indexation, barre de progression, compteurs
 * (dossiers, fichiers indexés / inchangés / en erreur) et nom du fichier en cours.
 */
@Composable
private fun ScanCard(scan: ScanProgress, onRescan: () -> Unit) {
    if (!scan.running) {
        DrawerItem(Icons.Rounded.Refresh, "Actualiser la bibliothèque", selected = false, onClick = onRescan)
        return
    }
    val done = scan.filesIndexed + scan.filesSkipped
    val shape = RoundedCornerShape(16.dp)
    val g = glassColors()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(g.fill(0.08f))
            .border(1.dp, g.line(0.10f), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = g.ink, modifier = Modifier.size(20.dp))
            Text("Recherche de musique…", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = g.ink, modifier = Modifier.padding(start = 12.dp))
        }
        val fraction = if (scan.filesFound > 0) done.toFloat() / scan.filesFound else 0f
        if (scan.filesFound > 0) {
            LinearProgressIndicator(
                progress = { fraction.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                color = Color(0xFF34C759), trackColor = g.line(0.12f), drawStopIndicator = {},
            )
        } else {
            LinearProgressIndicator(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape), color = Color(0xFF34C759), trackColor = g.line(0.12f))
        }
        Text(
            if (scan.filesFound > 0) "$done sur ${scan.filesFound} fichiers · ${(fraction * 100).toInt()} %"
            else "Exploration des dossiers…",
            fontSize = 13.sp, color = g.ink.copy(alpha = 0.85f),
        )
        Text(
            buildList {
                add("${scan.foldersVisited} dossier${if (scan.foldersVisited > 1) "s" else ""}")
                add("${scan.filesIndexed} nouveau${if (scan.filesIndexed > 1) "x" else ""}")
                add("${scan.filesSkipped} inchangé${if (scan.filesSkipped > 1) "s" else ""}")
                if (scan.errors > 0) add("${scan.errors} erreur${if (scan.errors > 1) "s" else ""}")
            }.joinToString(" · "),
            fontSize = 12.sp, color = g.ink.copy(alpha = 0.55f),
        )
        scan.current?.let {
            Text(it, fontSize = 12.sp, color = g.ink.copy(alpha = 0.45f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Crédits des modèles 3D (licence CC BY 4.0 : attribution obligatoire). */
@Composable
private fun Credits() {
    val ink = glassColors().ink
    Column(Modifier.padding(horizontal = 4.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Label("Crédits")
        Text("« Old Walkman » par Charles48900, CC BY 4.0", fontSize = 11.sp, color = ink.copy(alpha = 0.5f))
        Text("« Cassette tapes » par FEDDYFAZBARE, CC BY 4.0", fontSize = 11.sp, color = ink.copy(alpha = 0.5f))
        Text("Modèles adaptés (pièces séparées, textures réduites).", fontSize = 11.sp, color = ink.copy(alpha = 0.4f))
        Text("Police Inter, © The Inter Project Authors, SIL Open Font License 1.1", fontSize = 11.sp, color = ink.copy(alpha = 0.4f))
    }
}
