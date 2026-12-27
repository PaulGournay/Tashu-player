package com.tashu.player.ui.navigation

import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.tashu.player.ui.theme.LocalBackdropHidden
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import com.tashu.player.ui.theme.bubbleSpring
import com.tashu.player.ui.coverflow.CoverFlowScreen
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import android.content.res.Configuration
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.graphicsLayer
import com.tashu.player.ui.nowplaying.LocalPlayerSheet
import com.tashu.player.ui.nowplaying.PlayerSheet
import com.tashu.player.ui.nowplaying.PlayerSheetState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.tashu.player.ui.MainViewModel
import com.tashu.player.domain.model.DeckMode
import com.tashu.player.ui.library.AlbumScreen
import com.tashu.player.ui.library.ArtistScreen
import com.tashu.player.ui.library.LibraryScreen
import com.tashu.player.ui.library.PlaylistRef
import com.tashu.player.ui.library.PlaylistScreen
import com.tashu.player.ui.menu.PersonalizationScreen
import com.tashu.player.ui.nowplaying.NowPlayingScreen
import com.tashu.player.ui.onboarding.FolderPickerScreen
import com.tashu.player.ui.onboarding.SignInScreen
import com.tashu.player.ui.stats.StatsScreen
import com.tashu.player.ui.stats.WrappedScreen
import java.time.YearMonth

/** Ouvre le plein écran paysage (platine, walkman, liste, paroles) ; null hors tablette en paysage. */
val LocalOpenDeck = androidx.compose.runtime.compositionLocalOf<(() -> Unit)?> { null }

object Routes {
    const val SIGN_IN = "signin"
    const val PICK_FOLDERS = "folders"
    const val LIBRARY = "library"
    const val ALBUM = "album/{id}"
    const val ARTIST = "artist/{name}"
    const val PERSONALIZATION = "personalization"
    const val STATS = "stats"
    const val WRAPPED = "wrapped/{month}"
    const val PLAYLIST = "playlist/{key}"
    fun album(id: Long) = "album/$id"
    fun artist(name: String) = "artist/${Uri.encode(name)}"
    fun wrapped(month: YearMonth) = "wrapped/$month"
    fun playlist(ref: PlaylistRef) = "playlist/${Uri.encode(ref.key)}"
}

@Composable
fun TashuNavHost(nav: NavHostController, signedIn: Boolean, sheet: PlayerSheetState) {
    val vm: MainViewModel = hiltViewModel()
    val roots by vm.roots.collectAsStateWithLifecycle()

    // Redirections d'onboarding : connexion → choix des dossiers → bibliothèque.
    LaunchedEffect(signedIn, roots) {
        val target = when {
            !signedIn -> Routes.SIGN_IN
            roots == null -> return@LaunchedEffect
            roots!!.isEmpty() -> Routes.PICK_FOLDERS
            else -> Routes.LIBRARY
        }
        val current = nav.currentDestination?.route
        val onboarding = current == null || current == Routes.SIGN_IN || current == Routes.PICK_FOLDERS
        if (current != target && (onboarding || !signedIn)) {
            if (target != Routes.LIBRARY) sheet.snapClosed()
            nav.navigate(target) { popUpTo(0) { inclusive = true } }
        }
    }

    // Paysage : carrousel de pochettes par-dessus l'app (hors connexion / choix des dossiers).
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    // Quitter le lecteur (chevron, geste ou bouton Retour) déclenche l'atterrissage du mini-lecteur.
    SideEffect { sheet.onCollapsed = vm::onPlayerCollapsed }
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val lyricsLandscape = vm.themeSettings.collectAsStateWithLifecycle().value.deckMode == DeckMode.LYRICS
    // Tablette (plus petit côté ≥ 600 dp) : en paysage, l'appli et le lecteur restent comme sur téléphone ; le plein écran
    // (platine, walkman, liste, paroles) s'ouvre avec « Plein écran » (accueil ou lecteur) et se quitte avec le bouton en haut
    // à droite ou Retour. Ouvert depuis le lecteur, il le recouvre sans le fermer : en sortant, on retrouve le lecteur.
    val tablet = LocalConfiguration.current.smallestScreenWidthDp >= 600
    var deckOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(landscape) { if (!landscape) deckOpen = false }
    val landscapeOverlay = landscape && signedIn && route != null && route != Routes.SIGN_IN && route != Routes.PICK_FOLDERS &&
        (!tablet || deckOpen)
    // Paysage : Cover Flow (platine, walkman, liste), ou la vue Paroles du morceau en cours ; le lecteur affiche lui-même
    // la vue Paroles quand il est ouvert.
    val showCoverFlow = landscapeOverlay && !lyricsLandscape
    val showLyrics = landscapeOverlay && lyricsLandscape && (tablet || !sheet.isShown)
    val openPlayer = { sheet.open() }

    val openDeck: (() -> Unit)? = if (tablet && landscape) ({ deckOpen = true }) else null

    // Appli cachée (lecteur ouvert ou plein écran paysage) : elle n'est plus dessinée et ses fonds animés s'arrêtent.
    val overlay by rememberUpdatedState(showCoverFlow || showLyrics)
    val appHidden = remember(sheet) { { overlay || sheet.covered } }
    val playerHidden = remember { { overlay } }

    CompositionLocalProvider(LocalPlayerSheet provides sheet, LocalOpenDeck provides openDeck) {
    Box(Modifier.fillMaxSize()) {
    CompositionLocalProvider(LocalBackdropHidden provides appHidden) { NavHost(
        nav, startDestination = Routes.SIGN_IN,
        modifier = Modifier.graphicsLayer { alpha = if (appHidden()) 0f else 1f },
        // Navigation « bulle » : les écrans gonflent et se dégonflent avec un ressort au lieu de glisser.
        enterTransition = { fadeIn(tween(200)) + scaleIn(bubbleSpring(), initialScale = 0.88f) },
        exitTransition = { fadeOut(tween(160)) + scaleOut(tween(220), targetScale = 1.04f) },
        popEnterTransition = { fadeIn(tween(220)) + scaleIn(bubbleSpring(), initialScale = 1.04f) },
        popExitTransition = { fadeOut(tween(180)) + scaleOut(bubbleSpring(Spring.StiffnessMedium), targetScale = 0.85f) },
    ) {
        composable(Routes.SIGN_IN) { SignInScreen(vm) }
        composable(Routes.PICK_FOLDERS) {
            val fromLibrary = remember { nav.previousBackStackEntry?.destination?.route == Routes.LIBRARY }
            FolderPickerScreen(
                onDone = { ids -> vm.saveRoots(ids); nav.navigate(Routes.LIBRARY) { popUpTo(0) } },
                onBack = if (fromLibrary) ({ nav.popBackStack() }) else null,
            )
        }
        composable(Routes.LIBRARY) {
            LibraryScreen(
                vm = vm,
                onOpenAlbum = { nav.navigate(Routes.album(it)) },
                onOpenArtist = { nav.navigate(Routes.artist(it)) },
                onOpenPlaylist = { nav.navigate(Routes.playlist(it)) },
                onOpenPlayer = openPlayer,
                onManageFolders = { nav.navigate(Routes.PICK_FOLDERS) },
                onPersonalize = { nav.navigate(Routes.PERSONALIZATION) },
                onStats = { nav.navigate(Routes.STATS) },
            )
        }
        composable(Routes.PERSONALIZATION) { PersonalizationScreen(vm, onBack = { nav.popBackStack() }) }
        composable(Routes.STATS) {
            StatsScreen(vm, onBack = { nav.popBackStack() }, onOpenAlbum = { nav.navigate(Routes.album(it)) }, onWrapped = { nav.navigate(Routes.wrapped(it)) })
        }
        composable(Routes.WRAPPED, arguments = listOf(navArgument("month") { type = NavType.StringType })) {
            WrappedScreen(vm, onClose = { nav.popBackStack() })
        }
        composable(Routes.ALBUM, arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
            AlbumScreen(
                vm, entry.arguments!!.getLong("id"),
                onBack = { nav.popBackStack() },
                onOpenPlayer = openPlayer,
                onOpenArtist = { nav.navigate(Routes.artist(it)) },
                onOpenGenre = { vm.showAlbumsOfGenre(it); nav.popBackStack(Routes.LIBRARY, inclusive = false) },
            )
        }
        composable(Routes.ARTIST, arguments = listOf(navArgument("name") { type = NavType.StringType })) { entry ->
            ArtistScreen(
                vm, entry.arguments!!.getString("name")!!,
                onBack = { nav.popBackStack() },
                onOpenAlbum = { nav.navigate(Routes.album(it)) },
                onOpenGenre = { vm.showAlbumsOfGenre(it); nav.popBackStack(Routes.LIBRARY, inclusive = false) },
                onOpenPlayer = openPlayer,
                onOpenArtist = { nav.navigate(Routes.artist(it)) },
            )
        }
        composable(Routes.PLAYLIST, arguments = listOf(navArgument("key") { type = NavType.StringType })) { entry ->
            PlaylistScreen(
                vm, PlaylistRef.parse(entry.arguments!!.getString("key")!!),
                onBack = { nav.popBackStack() },
                onOpenPlayer = openPlayer,
                onOpenAlbum = { nav.navigate(Routes.album(it)) },
                onOpenArtist = { nav.navigate(Routes.artist(it)) },
            )
        }
    } }
    // En paysage, la vue Paroles prend le relais sans animation : la carte n'a pas de mini-lecteur où se poser.
    // Sur tablette, l'appli reste visible en paysage : le lecteur se pose sur le mini-lecteur comme en portrait.
    val closePlayer = { if (landscape && !tablet) sheet.snapClosed() else sheet.close() }
    CompositionLocalProvider(LocalBackdropHidden provides playerHidden) { PlayerSheet(sheet, onClose = closePlayer) {
        NowPlayingScreen(onClose = closePlayer, onOpenArtist = { sheet.close(); nav.navigate(Routes.artist(it)) }, sheet = sheet)
    } }
    // Composé avant le plein écran : ses propres Retour (pochette retournée, CD éjecté…) passent en premier.
    BackHandler(enabled = tablet && landscapeOverlay) { deckOpen = false }
    if (showCoverFlow) CoverFlowScreen(vm)
    if (showLyrics) NowPlayingScreen(onClose = {}, onOpenArtist = {})
    if (tablet && (showCoverFlow || showLyrics)) {
        Box(
            Modifier.align(Alignment.TopEnd).displayCutoutPadding().padding(top = 14.dp, end = 16.dp)
                .size(44.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f))
                .clickable { deckOpen = false },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.FullscreenExit, "Quitter le plein écran", tint = Color.White, modifier = Modifier.size(24.dp))
        }
    }
    }
    }
}
