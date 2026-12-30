package com.tashu.player.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.navigation.NavBackStackEntry
import com.tashu.player.ui.theme.CoverFlight
import com.tashu.player.ui.theme.LocalCoverFlight
import com.tashu.player.ui.theme.LocalScreenScope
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
import com.tashu.player.ui.library.CleanupScreen
import com.tashu.player.ui.library.PlaylistRef
import com.tashu.player.ui.library.PlaylistScreen
import com.tashu.player.ui.menu.PersonalizationScreen
import com.tashu.player.ui.menu.PlayerLayoutScreen
import com.tashu.player.ui.nowplaying.NowPlayingScreen
import com.tashu.player.ui.onboarding.FolderPickerScreen
import com.tashu.player.local.MusicSource
import com.tashu.player.ui.onboarding.MusicGuideScreen
import com.tashu.player.ui.onboarding.SignInScreen
import com.tashu.player.ui.onboarding.WelcomeScreen
import com.tashu.player.ui.theme.AppBackground
import com.tashu.player.ui.stats.StatsScreen
import com.tashu.player.ui.stats.WrappedScreen
import java.time.YearMonth

/** Ouvre le plein écran paysage (platine, walkman, liste, paroles) ; null hors tablette en paysage. */
val LocalOpenDeck = androidx.compose.runtime.compositionLocalOf<(() -> Unit)?> { null }

object Routes {
    /** Fond seul, le temps de lire les réglages. */
    const val START = "start"
    const val WELCOME = "welcome"
    const val SIGN_IN = "signin"
    const val PICK_FOLDERS = "folders"
    const val LIBRARY = "library"
    /** [from] et [art] : pochette qui s'envole vers la page (voir CoverFlight), absents si l'album est ouvert autrement. */
    const val ALBUM = "album/{id}?from={from}&art={art}"
    const val ARTIST = "artist/{name}"
    const val PERSONALIZATION = "personalization"
    /** [player] : ouvert depuis le lecteur, qui se rouvre au retour. */
    const val PLAYER_LAYOUT = "player-layout?player={player}"
    fun playerLayout(fromPlayer: Boolean) = "player-layout?player=$fromPlayer"
    const val STATS = "stats"
    const val CLEANUP = "cleanup"
    const val WRAPPED = "wrapped/{month}"
    const val PLAYLIST = "playlist/{key}"
    const val GUIDE = "guide?drive={drive}"
    fun guide(drive: Boolean) = "guide?drive=$drive"
    fun album(id: Long, takeoff: CoverFlight.Takeoff?) =
        "album/$id" + takeoff?.let { "?from=${Uri.encode(it.key)}&art=${Uri.encode(it.artwork)}" }.orEmpty()
    fun artist(name: String) = "artist/${Uri.encode(name)}"
    fun wrapped(month: YearMonth) = "wrapped/$month"
    fun playlist(ref: PlaylistRef) = "playlist/${Uri.encode(ref.key)}"
}

/** Page d'album rejointe par une pochette en vol : la page apparaît ou s'efface par-dessus l'écran d'avant, qui reste opaque et ne grossit pas. */
private fun NavBackStackEntry.landsCover() = destination.route == Routes.ALBUM && arguments?.getString("from") != null

/** Écrans d'avant la bibliothèque : quittés tout seuls dès qu'une source est prête. */
private val ONBOARDING = setOf(Routes.START, Routes.WELCOME, Routes.SIGN_IN, Routes.PICK_FOLDERS)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun TashuNavHost(nav: NavHostController, signedIn: Boolean, sheet: PlayerSheetState) {
    val vm: MainViewModel = hiltViewModel()
    val roots by vm.roots.collectAsStateWithLifecycle()

    val source by vm.source.collectAsStateWithLifecycle()

    // Téléphone : la bibliothèque tout de suite. Drive : connexion → choix des dossiers → bibliothèque. Rien de choisi : accueil.
    LaunchedEffect(signedIn, roots, source) {
        val folders = roots ?: return@LaunchedEffect
        val target = when (source) {
            null -> Routes.WELCOME
            MusicSource.LOCAL -> Routes.LIBRARY
            MusicSource.DRIVE -> when {
                !signedIn -> Routes.SIGN_IN
                folders.isEmpty() -> Routes.PICK_FOLDERS
                else -> Routes.LIBRARY
            }
        }
        val current = nav.currentDestination?.route
        val onboarding = current == null || current in ONBOARDING
        if (current != target && (onboarding || target != Routes.LIBRARY)) {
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
    val landscapeOverlay = landscape && route != null && route !in ONBOARDING && route != Routes.GUIDE &&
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
    SharedTransitionLayout(Modifier.graphicsLayer { alpha = if (appHidden()) 0f else 1f }) {
    val flight = remember(this) { CoverFlight(this) }
    val openAlbum: (Long) -> Unit = { nav.navigate(Routes.album(it, flight.take(it))) }
    CompositionLocalProvider(LocalBackdropHidden provides appHidden, LocalCoverFlight provides flight) { NavHost(
        nav, startDestination = Routes.START,
        // Navigation « bulle » : les écrans gonflent et se dégonflent avec un ressort au lieu de glisser.
        enterTransition = { if (targetState.landsCover()) fadeIn(tween(260)) else fadeIn(tween(200)) + scaleIn(bubbleSpring(), initialScale = 0.88f) },
        exitTransition = { if (targetState.landsCover()) ExitTransition.KeepUntilTransitionsFinished else fadeOut(tween(160)) + scaleOut(tween(220), targetScale = 1.04f) },
        popEnterTransition = { if (initialState.landsCover()) EnterTransition.None else fadeIn(tween(220)) + scaleIn(bubbleSpring(), initialScale = 1.04f) },
        popExitTransition = { if (initialState.landsCover()) fadeOut(tween(260)) else fadeOut(tween(180)) + scaleOut(bubbleSpring(Spring.StiffnessMedium), targetScale = 0.85f) },
    ) {
        composable(Routes.START) { AppBackground(null) }
        composable(Routes.WELCOME) {
            // Drive déjà choisi : on reprend son parcours. Sinon le choix relance l'application, qui s'ouvre sur la connexion.
            WelcomeScreen(vm, onDrive = {
                if (source == MusicSource.DRIVE) nav.navigate(if (signedIn) Routes.PICK_FOLDERS else Routes.SIGN_IN) { popUpTo(0) { inclusive = true } }
                else vm.chooseSource(MusicSource.DRIVE)
            })
        }
        composable(Routes.SIGN_IN) {
            // Retour mène à l'accueil, pour choisir la musique du téléphone.
            SignInScreen(vm, onBack = { nav.navigate(Routes.WELCOME) { popUpTo(0) { inclusive = true } } })
        }
        composable(Routes.GUIDE, arguments = listOf(navArgument("drive") { type = NavType.BoolType; defaultValue = false })) { entry ->
            MusicGuideScreen(onBack = { nav.popBackStack() }, startOnDrive = entry.arguments!!.getBoolean("drive"))
        }
        composable(Routes.PICK_FOLDERS) {
            val fromLibrary = remember { nav.previousBackStackEntry?.destination?.route == Routes.LIBRARY }
            FolderPickerScreen(
                onDone = { ids -> vm.saveRoots(ids); nav.navigate(Routes.LIBRARY) { popUpTo(0) } },
                onBack = { if (fromLibrary) nav.popBackStack() else nav.navigate(Routes.WELCOME) { popUpTo(0) { inclusive = true } } },
                onGuide = { nav.navigate(Routes.guide(drive = true)) },
            )
        }
        composable(Routes.LIBRARY) { Screen {
            LibraryScreen(
                vm = vm,
                onOpenAlbum = openAlbum,
                onOpenArtist = { nav.navigate(Routes.artist(it)) },
                onOpenPlaylist = { nav.navigate(Routes.playlist(it)) },
                onOpenPlayer = openPlayer,
                onManageFolders = { nav.navigate(Routes.PICK_FOLDERS) },
                onGuide = { nav.navigate(Routes.guide(drive = source == MusicSource.DRIVE)) },
                onPersonalize = { nav.navigate(Routes.PERSONALIZATION) },
                onStats = { nav.navigate(Routes.STATS) },
                onCleanup = { nav.navigate(Routes.CLEANUP) },
            )
        } }
        composable(Routes.PERSONALIZATION) { PersonalizationScreen(vm, onBack = { nav.popBackStack() }, onPlayerLayout = { nav.navigate(Routes.playerLayout(false)) }) }
        composable(Routes.PLAYER_LAYOUT, arguments = listOf(navArgument("player") { type = NavType.BoolType; defaultValue = false })) { entry ->
            val fromPlayer = entry.arguments!!.getBoolean("player")
            val back: () -> Unit = { nav.popBackStack(); if (fromPlayer) sheet.open() }
            BackHandler(enabled = fromPlayer && !sheet.isOpen, onBack = back)
            PlayerLayoutScreen(vm, onBack = back)
        }
        composable(Routes.CLEANUP) {
            CleanupScreen(vm, onBack = { nav.popBackStack() }, onOpenAlbum = openAlbum, onOpenArtist = { nav.navigate(Routes.artist(it)) })
        }
        composable(Routes.STATS) { Screen {
            StatsScreen(vm, onBack = { nav.popBackStack() }, onOpenAlbum = openAlbum, onWrapped = { nav.navigate(Routes.wrapped(it)) })
        } }
        composable(Routes.WRAPPED, arguments = listOf(navArgument("month") { type = NavType.StringType })) {
            WrappedScreen(vm, onClose = { nav.popBackStack() })
        }
        composable(Routes.ALBUM, arguments = listOf(
            navArgument("id") { type = NavType.LongType },
            navArgument("from") { type = NavType.StringType; nullable = true },
            navArgument("art") { type = NavType.StringType; nullable = true },
        )) { entry -> Screen {
            AlbumScreen(
                vm, entry.arguments!!.getLong("id"),
                coverKey = entry.arguments!!.getString("from"),
                coverPath = entry.arguments!!.getString("art"),
                onBack = { nav.popBackStack() },
                onOpenPlayer = openPlayer,
                onOpenArtist = { nav.navigate(Routes.artist(it)) },
                onOpenGenre = { vm.showAlbumsOfGenre(it); nav.popBackStack(Routes.LIBRARY, inclusive = false) },
            )
        } }
        composable(Routes.ARTIST, arguments = listOf(navArgument("name") { type = NavType.StringType })) { entry -> Screen {
            ArtistScreen(
                vm, entry.arguments!!.getString("name")!!,
                onBack = { nav.popBackStack() },
                onOpenAlbum = openAlbum,
                onOpenGenre = { vm.showAlbumsOfGenre(it); nav.popBackStack(Routes.LIBRARY, inclusive = false) },
                onOpenPlayer = openPlayer,
                onOpenArtist = { nav.navigate(Routes.artist(it)) },
            )
        } }
        composable(Routes.PLAYLIST, arguments = listOf(navArgument("key") { type = NavType.StringType })) { entry ->
            PlaylistScreen(
                vm, PlaylistRef.parse(entry.arguments!!.getString("key")!!),
                onBack = { nav.popBackStack() },
                onOpenPlayer = openPlayer,
                onOpenAlbum = openAlbum,
                onOpenArtist = { nav.navigate(Routes.artist(it)) },
            )
        }
    } }
    }
    // En paysage, la vue Paroles prend le relais sans animation : la carte n'a pas de mini-lecteur où se poser.
    // Sur tablette, l'appli reste visible en paysage : le lecteur se pose sur le mini-lecteur comme en portrait.
    val closePlayer = { if (landscape && !tablet) sheet.snapClosed() else sheet.close() }
    CompositionLocalProvider(LocalBackdropHidden provides playerHidden) { PlayerSheet(sheet, onClose = closePlayer) {
        NowPlayingScreen(onClose = closePlayer, onOpenArtist = { sheet.close(); nav.navigate(Routes.artist(it)) }, sheet = sheet,
            onPersonalize = { sheet.close(); nav.navigate(Routes.playerLayout(true)) { launchSingleTop = true } })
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

/** Dit aux pochettes quel écran les porte (voir CoverFlight). */
@Composable
private fun AnimatedVisibilityScope.Screen(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalScreenScope provides this, content = content)
