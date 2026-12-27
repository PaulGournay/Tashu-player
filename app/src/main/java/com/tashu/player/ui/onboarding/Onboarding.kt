package com.tashu.player.ui.onboarding

import android.app.Activity
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tashu.player.R
import com.tashu.player.drive.api.DriveFile
import com.tashu.player.local.MusicSource
import com.tashu.player.ui.FolderPickerViewModel
import com.tashu.player.ui.MainViewModel
import com.tashu.player.ui.theme.AppBackground
import com.tashu.player.ui.theme.GlassBackdrop
import com.tashu.player.ui.theme.GlassCircle
import com.tashu.player.ui.theme.bubbleClickable
import com.tashu.player.ui.theme.glassColors
import com.tashu.player.ui.theme.glassSource
import com.tashu.player.ui.theme.isMinimal
import com.tashu.player.ui.theme.liquidGlass
import com.tashu.player.ui.theme.rememberGlassBackdrop
import com.tashu.player.ui.theme.scrollEdgeBlur

/** Largeur maximale du contenu (tablette, paysage). */
private val CONTENT_WIDTH = 560.dp

/** Premier lancement : choisir entre la musique du téléphone, mise en avant, et Google Drive. */
@Composable
fun WelcomeScreen(vm: MainViewModel, onDrive: () -> Unit) {
    val access = rememberLocalMusicAccess(onGranted = { vm.chooseSource(MusicSource.LOCAL) })
    WelcomeContent(denied = access.denied, blocked = access.blocked, onLocal = access.request, onDrive = onDrive)
}

@Composable
internal fun WelcomeContent(denied: Boolean, blocked: Boolean, onLocal: () -> Unit, onDrive: () -> Unit) = StartScreen(
    title = "Ta musique,\npartout avec toi.",
    text = "Tashu lit les morceaux de ton téléphone : FLAC, ALAC, WAV, Opus, AAC, MP3 et Ogg. Rien n'est modifié ni supprimé.",
    error = if (denied) "Sans l'accès à ta musique, Tashu ne peut pas trouver tes morceaux." + (if (blocked) " Autorise « Musique et audio » dans les réglages d'Android." else "") else null,
    action = if (blocked) "Ouvrir les réglages" else "Écouter la musique du téléphone",
    onAction = onLocal,
    secondary = "Utiliser Google Drive", onSecondary = onDrive,
)

/** Connexion à Google Drive. */
@Composable
fun SignInScreen(vm: MainViewModel, onBack: () -> Unit) {
    val activity = LocalContext.current as Activity
    val signInError by vm.error.collectAsStateWithLifecycle()
    val authError by vm.auth.error.collectAsStateWithLifecycle()
    val busy by vm.signingIn.collectAsStateWithLifecycle()
    SignInContent(error = signInError ?: authError, busy = busy, onSignIn = { vm.signIn(activity) }, onBack = onBack)
}

@Composable
internal fun SignInContent(error: String?, busy: Boolean, onSignIn: () -> Unit, onBack: () -> Unit) = StartScreen(
    title = "Ta musique,\ndepuis ton Drive.",
    text = "Tashu lit tes fichiers directement depuis Google Drive. Lecture seule : rien n'est modifié ni supprimé.",
    error = error,
    action = if (busy) "Connexion…" else "Continuer avec Google",
    busy = busy, onAction = onSignIn, onBack = onBack,
)

/** Écran de démarrage : logo, promesse, grand bouton, et une action secondaire discrète. */
@Composable
private fun StartScreen(
    title: String, text: String, error: String?, action: String, onAction: () -> Unit, busy: Boolean = false,
    secondary: String? = null, onSecondary: () -> Unit = {}, onBack: (() -> Unit)? = null,
) {
    val g = glassColors()
    val backdrop = rememberGlassBackdrop()
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    Box(Modifier.fillMaxSize().background(g.base)) {
        Box(Modifier.fillMaxSize().glassSource(backdrop)) { AppBackground(null) }
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Le texte défile si la place manque (paysage, police agrandie) ; le bouton reste toujours visible.
            Box(Modifier.weight(1f).widthIn(max = CONTENT_WIDTH).fillMaxWidth(), contentAlignment = Alignment.BottomStart) {
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Image(
                        painterResource(R.drawable.tashu_logo), contentDescription = null,
                        modifier = Modifier.padding(bottom = 10.dp).size(if (landscape) 72.dp else 128.dp),
                    )
                    Text(title, style = MaterialTheme.typography.displaySmall, color = g.ink)
                    Text(
                        text,
                        style = MaterialTheme.typography.bodyLarge, color = g.ink.copy(alpha = 0.75f),
                    )
                }
            }
            error?.let { ErrorPanel(backdrop, it) }
            GlassAction(
                backdrop, action,
                enabled = !busy, busy = busy, onClick = onAction,
            )
            secondary?.let {
                Box(
                    Modifier.padding(top = 6.dp).bubbleClickable(pressedScale = 0.95f, onClick = onSecondary).heightIn(min = 48.dp).padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(it, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = g.ink.copy(alpha = 0.75f)) }
            }
        }
        if (onBack != null) Box(Modifier.safeDrawingPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
            GlassCircle(backdrop, Icons.AutoMirrored.Rounded.ArrowBack, "Retour", onClick = onBack)
        }
    }
}

/** [onBack] : retour à la bibliothèque, ou à l'accueil au premier lancement. */
@Composable
fun FolderPickerScreen(onDone: (Set<String>) -> Unit, onBack: (() -> Unit)?, onGuide: () -> Unit, vm: FolderPickerViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val suggestions by vm.suggestions.collectAsStateWithLifecycle()
    BackHandler(enabled = state.path.isNotEmpty()) { vm.up() }
    FolderPickerContent(
        state, selected.keys, suggestions,
        onBack = if (state.path.isNotEmpty()) ({ vm.up() }) else onBack,
        onOpen = { vm.open(it) }, onToggle = vm::toggle, onToggleAll = vm::toggleAllShown,
        onDone = { onDone(selected.keys) }, onGuide = onGuide,
    )
}

@Composable
internal fun FolderPickerContent(
    state: FolderPickerViewModel.UiState,
    selected: Set<String>,
    suggestions: FolderPickerViewModel.Suggestions,
    onBack: (() -> Unit)?,
    onOpen: (DriveFile) -> Unit,
    onToggle: (DriveFile) -> Unit,
    onToggleAll: () -> Unit,
    onDone: () -> Unit,
    onGuide: () -> Unit,
) {
    val g = glassColors()
    val backdrop = rememberGlassBackdrop()
    val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val atRoot = state.path.isEmpty()

    Box(Modifier.fillMaxSize().background(g.base)) {
        // La liste fait partie de ce que le verre laisse voir : elle passe sous le titre et sous le bouton.
        Box(Modifier.fillMaxSize().glassSource(backdrop), contentAlignment = Alignment.TopCenter) {
            AppBackground(null)
            LazyColumn(
                Modifier.windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)).widthIn(max = CONTENT_WIDTH).fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = status + 76.dp, bottom = nav + 104.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (atRoot) {
                    item(key = "found") { GroupTitle("Trouvés dans ton Drive") }
                    val found = suggestions.folders
                    when {
                        suggestions.loading -> item(key = "found-info") { InfoRow("Recherche de tes dossiers de musique…", busy = true) }
                        suggestions.error != null -> item(key = "found-info") { InfoRow(suggestions.error, error = true) }
                        found.isEmpty() -> item(key = "found-info") { InfoRow("Aucun dossier de musique trouvé. Parcours ton Drive ci-dessous.") }
                    }
                    itemsIndexed(found, key = { _, s -> "suggestion:" + s.folder.id }) { i, s ->
                        FolderRow(
                            Icons.Rounded.LibraryMusic, s.path,
                            "${s.albums} album${if (s.albums > 1) "s" else ""}, ${s.tracks} morceau${if (s.tracks > 1) "x" else ""}",
                            checked = s.folder.id in selected, first = i == 0, last = i == found.lastIndex,
                            onOpen = null, onToggle = { onToggle(s.folder) },
                        )
                    }
                    item(key = "browse") { GroupTitle("Parcourir") }
                }
                when {
                    state.loading -> item(key = "info") { InfoRow("Chargement…", busy = true) }
                    state.error != null -> item(key = "info") { InfoRow(state.error, error = true) }
                    state.folders.isEmpty() -> item(key = "info") { InfoRow("Aucun sous-dossier ici.") }
                    else -> itemsIndexed(state.folders, key = { _, f -> f.id }) { i, f ->
                        // La racine virtuelle "root" se résout en vrai ID au scan (alias Drive).
                        FolderRow(
                            Icons.Rounded.Folder, f.name, null,
                            checked = f.id in selected, first = i == 0, last = i == state.folders.lastIndex,
                            onOpen = { onOpen(f) }, onToggle = { onToggle(f) },
                        )
                    }
                }
                if (atRoot) item(key = "guide") {
                    Box(
                        Modifier.padding(top = 10.dp).bubbleClickable(pressedScale = 0.95f, onClick = onGuide).heightIn(min = 48.dp).padding(horizontal = 20.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text("Comment ranger mes albums ?", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = g.ink.copy(alpha = 0.75f)) }
                }
            }
        }

        Box(Modifier.fillMaxWidth().height(status + 84.dp).scrollEdgeBlur(backdrop))
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().displayCutoutPadding().padding(horizontal = 16.dp, vertical = 8.dp).heightIn(min = 44.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (onBack != null) GlassCircle(backdrop, Icons.AutoMirrored.Rounded.ArrowBack, if (atRoot) "Retour" else "Dossier parent", onClick = onBack)
            Column(Modifier.weight(1f)) {
                Text(
                    state.path.lastOrNull()?.name ?: "Tes dossiers",
                    fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp, color = g.ink,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (state.path.size > 1) Text(
                    state.path.dropLast(1).joinToString(" › ") { it.name },
                    fontSize = 12.sp, color = g.ink.copy(alpha = 0.65f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            if (!state.loading && state.folders.isNotEmpty()) Box(
                Modifier.bubbleClickable(onClick = onToggleAll).height(40.dp).liquidGlass(backdrop).padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (state.folders.all { it.id in selected }) "Tout décocher" else "Tout cocher",
                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = g.ink,
                )
            }
        }

        Box(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().displayCutoutPadding().padding(horizontal = 24.dp, vertical = 20.dp),
        ) {
            GlassAction(
                backdrop,
                when (selected.size) {
                    0 -> "Choisis au moins un dossier"
                    1 -> "Ajouter 1 dossier"
                    else -> "Ajouter ${selected.size} dossiers"
                },
                enabled = selected.isNotEmpty(), onClick = onDone,
            )
        }
    }
}

/** Grand bouton en verre dépoli, action principale de l'écran. */
@Composable
private fun GlassAction(backdrop: GlassBackdrop, label: String, enabled: Boolean, busy: Boolean = false, onClick: () -> Unit) {
    val g = glassColors()
    Row(
        Modifier
            .then(if (enabled) Modifier.bubbleClickable(pressedScale = 0.95f, onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) { }
            .widthIn(max = CONTENT_WIDTH).fillMaxWidth().heightIn(min = 58.dp)
            .liquidGlass(backdrop, veil = 0.35f, frost = 14.dp)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = g.ink, strokeWidth = 2.dp)
        Text(label, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = g.ink.copy(alpha = if (enabled || busy) 1f else 0.55f))
    }
}

@Composable
private fun ErrorPanel(backdrop: GlassBackdrop, text: String) {
    Text(
        text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(bottom = 14.dp).widthIn(max = CONTENT_WIDTH).fillMaxWidth().liquidGlass(backdrop, corner = 20.dp, veil = 0.6f, frost = 22.dp).padding(16.dp),
    )
}

@Composable
private fun GroupTitle(text: String) {
    Text(
        text, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp, color = glassColors().ink,
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 18.dp, bottom = 10.dp),
    )
}

/**
 * Fond d'une ligne ; les lignes d'un groupe forment un seul panneau. Voile simple, sans lentille : la liste défile
 * sous le verre du titre et du bouton, et peut compter des centaines de dossiers.
 */
@Composable
private fun Modifier.panel(first: Boolean = true, last: Boolean = true): Modifier {
    val g = glassColors()
    val top = if (first) 24.dp else 0.dp
    val bottom = if (last) 24.dp else 0.dp
    return fillMaxWidth()
        .clip(RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom))
        .background(if (isMinimal()) g.flatSurface else g.veil(0.45f))
}

@Composable
private fun InfoRow(text: String, busy: Boolean = false, error: Boolean = false) {
    val g = glassColors()
    Row(
        Modifier.panel().padding(18.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = g.ink, strokeWidth = 2.dp)
        Text(text, fontSize = 15.sp, color = if (error) MaterialTheme.colorScheme.error else g.ink.copy(alpha = 0.75f))
    }
}

/** Toucher la ligne ouvre le dossier ([onOpen]) ou, sans lui, le coche ; la pastille de droite coche toujours. */
@Composable
private fun FolderRow(
    icon: ImageVector, title: String, subtitle: String?,
    checked: Boolean, first: Boolean, last: Boolean,
    onOpen: (() -> Unit)?, onToggle: () -> Unit,
) {
    val g = glassColors()
    Column(Modifier.panel(first, last)) {
        Row(
            Modifier
                .then(
                    if (onOpen != null) Modifier.clickable(onClick = onOpen)
                    else Modifier.toggleable(checked, role = Role.Checkbox, onValueChange = { onToggle() }),
                )
                .fillMaxWidth().heightIn(min = 60.dp).padding(start = 18.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = g.ink.copy(alpha = 0.8f), modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f).padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = g.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                subtitle?.let { Text(it, fontSize = 13.sp, color = g.ink.copy(alpha = 0.65f)) }
            }
            Box(
                Modifier
                    .size(48.dp).clip(CircleShape)
                    .then(
                        if (onOpen != null) Modifier
                            .toggleable(checked, role = Role.Checkbox, onValueChange = { onToggle() })
                            .semantics { contentDescription = "Choisir $title" }
                        else Modifier,
                    ),
                contentAlignment = Alignment.Center,
            ) { CheckDot(checked) }
        }
        if (!last) Box(Modifier.padding(start = 56.dp).fillMaxWidth().height(0.5.dp).background(g.line(0.14f)))
    }
}

@Composable
private fun CheckDot(checked: Boolean) {
    val g = glassColors()
    val fill by animateColorAsState(if (checked) g.ink else Color.Transparent, label = "check")
    Box(
        Modifier.size(26.dp).clip(CircleShape).background(fill).border(1.5.dp, g.ink.copy(alpha = if (checked) 1f else 0.45f), CircleShape),
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Rounded.Check, contentDescription = null, tint = g.onInk, modifier = Modifier.size(18.dp).alpha(if (checked) 1f else 0f)) }
}
