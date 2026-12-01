package com.tashu.player.playback

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder
import com.tashu.player.data.db.PlayHistoryDao
import com.tashu.player.data.db.RadioCandidate
import com.tashu.player.data.db.TrackDao
import com.tashu.player.data.db.trackGenres
import com.tashu.player.domain.model.creditedArtists
import com.tashu.player.domain.model.genreGroup
import com.tashu.player.domain.repository.LibraryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * Suite automatique après un album : dès que le dernier morceau d'une file lancée depuis un album commence, ajoute
 * des morceaux proches pris dans la bibliothèque, puis recharge quand il en reste peu. Environ un sur trois du même
 * artiste, le reste du même genre ou des artistes écoutés juste avant ou après lui ; si rien de tout ça ne reste, le
 * reste de la bibliothèque. Jamais un morceau déjà dans la file ni un morceau de l'album. Même choix pour la radio
 * d'un artiste ([playArtist]), lui à la place de l'artiste de l'album. Appels sur le main thread.
 */
class AlbumRadio(
    private val player: ExoPlayer,
    private val tracks: TrackDao,
    private val history: PlayHistoryDao,
    private val library: LibraryRepository,
    private val scope: CoroutineScope,
) : Player.Listener {

    var enabled = true
        set(value) { field = value; check() }

    private var pending: Job? = null

    fun start() = player.addListener(this)

    fun stop() {
        player.removeListener(this)
        pending?.cancel()
    }

    override fun onEvents(player: Player, events: Player.Events) {
        if (events.containsAny(
                Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_TIMELINE_CHANGED,
                Player.EVENT_REPEAT_MODE_CHANGED, Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
            )
        ) check()
    }

    /** Radio de l'artiste [name] : remplace la file par des morceaux choisis comme la suite d'un album, rechargée de même. */
    fun playArtist(name: String) {
        pending?.cancel()
        pending = scope.launch {
            val radio = QueueOrigin.Radio(null, name)
            val picked = library.tracks(pick(radio, emptySet()))
            pending = null
            if (picked.isEmpty()) return@launch
            player.setMediaItems(picked.map { MediaItemMapper.toMediaItem(it, radio) })
            player.prepare()
            player.play()
        }
    }

    private fun check() {
        if (pending?.isActive == true || player.repeatMode != Player.REPEAT_MODE_OFF || player.mediaItemCount == 0) return
        val order = playOrder()
        val remaining = order.lastIndex - order.indexOf(player.currentMediaItemIndex)
        val count = player.mediaItemCount
        val tail = player.getMediaItemAt(order.last())
        val origin = MediaItemMapper.originOf(tail)
        // La radio d'un artiste, demandée exprès, se recharge même sans la suite automatique des albums.
        val due = when (origin) {
            QueueOrigin.Album -> enabled && remaining == 0
            is QueueOrigin.Radio -> (enabled || origin.albumId == null) && remaining < REFILL_BELOW
            null -> false
        }
        if (!due) return
        val queued = (0 until count).mapTo(HashSet()) { player.getMediaItemAt(it).mediaId }
        pending = scope.launch {
            val radio = origin as? QueueOrigin.Radio ?: run {
                val albumId = checkNotNull(MediaItemMapper.albumIdOf(tail))
                val album = library.album(albumId).first() ?: return@launch
                QueueOrigin.Radio(albumId, album.title)
            }
            val picked = library.tracks(pick(radio, queued))
            val unchanged = player.mediaItemCount == count && player.getMediaItemAt(playOrder().last()) == tail
            pending = null
            when {
                !unchanged -> check()
                picked.isNotEmpty() && (enabled || radio.albumId == null) && player.repeatMode == Player.REPEAT_MODE_OFF ->
                    append(picked.map { MediaItemMapper.toMediaItem(it, radio) })
            }
        }
    }

    private suspend fun pick(radio: QueueOrigin.Radio, queued: Set<String>): List<String> {
        val candidates = tracks.radioCandidates()
        val albumId = radio.albumId
        val artists: Set<String>
        val seed: List<RadioCandidate>
        if (albumId != null) {
            seed = candidates.filter { it.albumId == albumId }
            val credits = seed.flatMap { creditedArtists(it.artist) }.groupingBy { it }.eachCount()
            // Artiste de l'album : présent sur au moins la moitié des morceaux (les invités en feat. n'en sont pas) ; compilation : tous.
            artists = credits.filterValues { it * 2 >= seed.size }.keys.ifEmpty { credits.keys }
        } else {
            artists = setOf(radio.name.lowercase())
            seed = candidates.filter { c -> creditedArtists(c.artist).any(artists::contains) }
        }
        val genres = seed.flatMapTo(HashSet()) { genresOf(it) }
        val neighbours = neighboursOf(artists)
        val (sameArtist, others) = candidates
            .filter { (albumId == null || it.albumId != albumId) && it.id !in queued }
            .partition { c -> creditedArtists(c.artist).any(artists::contains) }
        val related = others.filter { c -> genresOf(c).any(genres::contains) || creditedArtists(c.artist).any(neighbours::contains) }
        if (sameArtist.isEmpty() && related.isEmpty()) return others.shuffled().take(BATCH).map { it.id }
        val fromArtist = sameArtist.shuffled().take(maxOf(BATCH / 3, BATCH - related.size))
        return (fromArtist + related.shuffled().take(BATCH - fromArtist.size)).shuffled().map { it.id }
    }

    /** Artistes écoutés juste avant ou juste après [artists], d'après l'historique d'écoute. */
    private suspend fun neighboursOf(artists: Set<String>): Set<String> {
        val listens = history.listenedArtists().map(::creditedArtists)
        val mine = listens.map { names -> names.any(artists::contains) }
        return buildSet {
            listens.indices.filter { mine[it] }.forEach { i ->
                listOf(i - 1, i + 1).filter { it in listens.indices && !mine[it] }.forEach { addAll(listens[it]) }
            }
        }
    }

    private fun genresOf(c: RadioCandidate): List<String> = trackGenres(c.genre, c.onlineGenre).map(::genreGroup)

    /** Index de la file dans l'ordre où ils seront joués (mode aléatoire compris). */
    private fun playOrder(): List<Int> {
        val timeline = player.currentTimeline
        val shuffle = player.shuffleModeEnabled
        return generateSequence(timeline.getFirstWindowIndex(shuffle).takeIf { it != C.INDEX_UNSET }) { i ->
            timeline.getNextWindowIndex(i, Player.REPEAT_MODE_OFF, shuffle).takeIf { it != C.INDEX_UNSET }
        }.toList()
    }

    private fun append(items: List<MediaItem>) {
        val order = playOrder()
        val from = player.mediaItemCount
        player.addMediaItems(items)
        // En mode aléatoire, ExoPlayer disperserait les ajouts dans l'ordre déjà tiré, parfois avant le morceau en cours.
        if (player.shuffleModeEnabled) {
            player.setShuffleOrder(DefaultShuffleOrder((order + (from until from + items.size)).toIntArray(), Random.nextLong()))
        }
    }

    private companion object {
        const val BATCH = 25
        const val REFILL_BELOW = 5
    }
}
