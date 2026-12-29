package com.tashu.player.ui.theme

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import coil.request.ImageRequest
import com.tashu.player.domain.model.Album

/**
 * Pochette touchée qui s'envole jusqu'à la page de l'album, et revient à sa place au retour.
 * Le même album peut être affiché plusieurs fois sur un écran : la clé dit d'où part la pochette (« recent:12 »).
 */
@OptIn(ExperimentalSharedTransitionApi::class)
class CoverFlight(internal val shared: SharedTransitionScope) {
    data class Takeoff(val albumId: Long, val key: String, val artwork: String)
    private var pending: Takeoff? = null

    fun depart(album: Album, slot: String) {
        pending = album.artworkPath?.let { Takeoff(album.id, coverKey(slot, album.id), it) }
    }

    /** Départ noté pour cet album, une seule fois ; null s'il est ouvert autrement (menu d'un morceau). */
    fun take(albumId: Long): Takeoff? = pending.also { pending = null }?.takeIf { it.albumId == albumId }
}

val LocalCoverFlight = staticCompositionLocalOf<CoverFlight?> { null }
/** Écran du NavHost où l'on se trouve : c'est son apparition et sa disparition que suit le vol. */
val LocalScreenScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

fun coverKey(slot: String, albumId: Long) = "$slot:$albumId"

/** À mettre avant la taille et la découpe de la pochette. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.coverFlight(key: String?): Modifier {
    val flight = LocalCoverFlight.current ?: return this
    val screen = LocalScreenScope.current ?: return this
    if (key == null) return this
    return with(flight.shared) {
        this@coverFlight.sharedElement(
            rememberSharedContentState(key), screen,
            boundsTransform = { _, _ -> spring(dampingRatio = 0.82f, stiffness = 320f) },
        )
    }
}

/** Image de la vignette, gardée en mémoire sous un nom connu : la page de l'album la montre dès le décollage. */
@Composable
fun rememberCoverRequest(path: String?, landing: Boolean = false): ImageRequest {
    val context = LocalContext.current
    return remember(path, landing) {
        ImageRequest.Builder(context).data(path)
            .apply { if (path != null) { if (landing) placeholderMemoryCacheKey("cover:$path") else memoryCacheKey("cover:$path") } }
            .build()
    }
}

/** Ouvre l'album en faisant partir la pochette de [slot]. */
@Composable
fun rememberAlbumOpener(slot: String, onOpenAlbum: (Long) -> Unit): (Album) -> Unit {
    val flight = LocalCoverFlight.current
    return { a -> flight?.depart(a, slot); onOpenAlbum(a.id) }
}
