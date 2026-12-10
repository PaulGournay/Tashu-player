package com.tashu.player.ui.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tashu.player.ui.theme.bubbleClickable
import com.tashu.player.ui.theme.glassColors
import com.tashu.player.update.AppUpdater
import com.tashu.player.update.UpdateState

/**
 * Bouton « Mettre à jour » du menu : un appui va chercher la dernière release GitHub ;
 * si elle est plus récente, un second appui télécharge l'APK, puis un troisième l'installe.
 * L'état vit dans [AppUpdater] : fermer le menu n'interrompt pas le téléchargement.
 */
@Composable
fun UpdateCard() {
    val context = LocalContext.current
    val g = glassColors()
    val state by AppUpdater.state.collectAsState()

    val s = state
    val (title, subtitle) = when (s) {
        UpdateState.Idle -> "Mettre à jour" to "Version ${AppUpdater.currentVersion}"
        UpdateState.Checking -> "Recherche…" to "Dernière version sur GitHub"
        is UpdateState.UpToDate -> "Tashu est à jour" to "Version ${s.version}"
        is UpdateState.Available -> "Télécharger la ${s.release.version}" to
            "Installée : ${AppUpdater.currentVersion}" + (if (s.release.sizeBytes > 0) " · ${s.release.sizeBytes / 1_000_000} Mo" else "")
        is UpdateState.Downloading -> "Téléchargement de la ${s.release.version}…" to
            (if (s.progress >= 0f) "${(s.progress.coerceIn(0f, 1f) * 100).toInt()} %" else "En cours")
        is UpdateState.Ready -> "Installer la ${s.release.version}" to
            (if (AppUpdater.canInstall(context)) "Appuyez pour lancer l'installation" else "Autorisez Tashu à installer des applis, puis revenez")
        is UpdateState.Failed -> "Mise à jour impossible" to "${s.message} · Appuyez pour réessayer"
    }
    val onClick: (() -> Unit)? = when (s) {
        UpdateState.Idle, is UpdateState.UpToDate, is UpdateState.Failed -> AppUpdater::check
        is UpdateState.Available -> { { AppUpdater.startDownload(context, s.release) } }
        is UpdateState.Ready -> { { AppUpdater.installOrAskPermission(context, s.apk) } }
        UpdateState.Checking, is UpdateState.Downloading -> null
    }
    val highlighted = s is UpdateState.Available || s is UpdateState.Ready
    val shape = RoundedCornerShape(16.dp)

    Column(
        Modifier
            .then(if (onClick != null) Modifier.bubbleClickable(pressedScale = 0.95f, onClick = onClick) else Modifier)
            .fillMaxWidth()
            .clip(shape)
            .background(if (highlighted) Color(0xFF34C759).copy(alpha = 0.16f) else Color.Transparent)
            .then(if (highlighted) Modifier.border(1.dp, Color(0xFF34C759).copy(alpha = 0.45f), shape) else Modifier)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = g.ink.copy(alpha = if (highlighted) 1f else 0.75f), modifier = Modifier.size(22.dp))
            Column(Modifier.padding(start = 14.dp)) {
                Text(title, fontSize = 15.sp, fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Normal, color = g.ink)
                Text(subtitle, fontSize = 12.sp, color = g.ink.copy(alpha = 0.55f))
            }
        }
        when {
            s is UpdateState.Checking || (s is UpdateState.Downloading && s.progress < 0f) ->
                LinearProgressIndicator(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape), color = Color(0xFF34C759), trackColor = g.line(0.12f))
            s is UpdateState.Downloading ->
                LinearProgressIndicator(
                    progress = { s.progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                    color = Color(0xFF34C759), trackColor = g.line(0.12f), drawStopIndicator = {},
                )
        }
    }
}
