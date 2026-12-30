package com.tashu.player.ui

import android.app.Activity
import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tashu.player.domain.model.Album
import kotlinx.coroutines.flow.debounce
import com.tashu.player.domain.model.AlbumGenreIndex
import com.tashu.player.domain.model.AlbumSort
import com.tashu.player.domain.model.AlbumSortOrder
import com.tashu.player.domain.model.sortedFor
import com.tashu.player.domain.model.FolderInfo
import com.tashu.player.domain.model.Playlist
import com.tashu.player.domain.model.TrackListSort
import com.tashu.player.domain.model.TrackListSortOrder
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import com.tashu.player.domain.model.AudioSettings
import com.tashu.player.domain.model.DriveFolder
import com.tashu.player.domain.model.SmartField
import com.tashu.player.domain.model.SmartOperator
import com.tashu.player.domain.model.SmartPlaylistDefinition
import com.tashu.player.domain.model.SmartRule
import com.tashu.player.domain.model.SmartSort
import com.tashu.player.domain.model.NowPlayingStyle
import com.tashu.player.domain.model.ThemeSettings
import com.tashu.player.domain.model.Track
import com.tashu.player.domain.model.creditedArtists
import com.tashu.player.domain.model.LibraryIssues
import com.tashu.player.domain.model.libraryIssues
import com.tashu.player.domain.model.withRecentSearch
import com.tashu.player.domain.repository.LibraryRepository
import com.tashu.player.domain.repository.SettingsRepository
import com.tashu.player.domain.repository.StatsRepository
import com.tashu.player.drive.api.DriveApi
import com.tashu.player.drive.api.DriveFile
import com.tashu.player.drive.api.DriveParents
import com.tashu.player.drive.auth.GoogleAuthManager
import com.tashu.player.drive.scan.DriveMusicScanner
import com.tashu.player.drive.scan.ScanMonitor
import com.tashu.player.drive.scan.ScanWorker
import com.tashu.player.local.MusicSource
import com.tashu.player.local.MusicSourceStore
import com.tashu.player.local.LocalScanWorker
import com.tashu.player.playback.NetworkStatus
import com.tashu.player.playback.playbackNotice
import com.tashu.player.playback.PlayerConnection
import com.tashu.player.playback.PlayerUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    val auth: GoogleAuthManager,
    val player: PlayerConnection,
    private val library: LibraryRepository,
    private val settings: SettingsRepository,
    private val stats: StatsRepository,
    private val sources: MusicSourceStore,
    private val network: NetworkStatus,
    monitor: ScanMonitor,
) : ViewModel() {
    val authState = auth.state
    val scanProgress = monitor.progress
    val roots: StateFlow<Set<String>?> = settings.rootFolderIds.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val albumSortOrder: StateFlow<AlbumSortOrder> = settings.albumSortOrder.stateIn(viewModelScope, SharingStarted.Eagerly, AlbumSortOrder())
    val albumGenres: StateFlow<AlbumGenreIndex> = library.albumGenres().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AlbumGenreIndex())
    val albums: StateFlow<List<Album>> = combine(library.albums(), settings.albumSortOrder, albumGenres) { list, order, genres -> list.sortedFor(order, genres) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Pastille de genre choisie dans la grille des albums (clé genreKey), null = tous. */
    val albumGenreFilter = MutableStateFlow<String?>(null)

    /** Demande d'ouvrir la bibliothèque sur ses albums (pastille de genre touchée sur une page d'album). */
    val showAlbums = MutableStateFlow(false)

    fun showAlbumsOfGenre(group: String) {
        albumGenreFilter.value = group
        showAlbums.value = true
    }

    /** Choisir un critère applique son sens par défaut ; re-choisir le même critère inverse le sens. */
    fun selectAlbumSort(sort: AlbumSort) = viewModelScope.launch {
        val current = albumSortOrder.value
        settings.setAlbumSortOrder(
            if (current.sort == sort) current.copy(descending = !current.descending)
            else AlbumSortOrder(sort, sort.defaultDescending)
        )
    }

    /** Instant (uptimeMillis) où le lecteur a été réduit : le mini-lecteur y répond par un rebond. */
    val miniPlayerLandedAt = MutableStateFlow(0L)
    fun onPlayerCollapsed() { miniPlayerLandedAt.value = android.os.SystemClock.uptimeMillis() }

    val albumGridColumns: StateFlow<Int> = settings.albumGridColumns.stateIn(viewModelScope, SharingStarted.Eagerly, 2)

    /** Cycle 1 → 2 → 3 → … → 8 → 1… */
    fun cycleAlbumGridColumns() = viewModelScope.launch {
        settings.setAlbumGridColumns(
            albumGridColumns.value % 8 + 1
        )
    }

    fun toggleAlbumSortDirection() = viewModelScope.launch {
        settings.setAlbumSortOrder(albumSortOrder.value.let { it.copy(descending = !it.descending) })
    }
    val tracks: StateFlow<List<Track>> = library.tracks().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Écoutes par morceau, règle des statistiques (tri « Écoutes » de l'onglet Morceaux). */
    private val trackPlays: Flow<Map<String, Int>> = stats.trackListens().map { l -> l.groupBy { it.trackId }.mapValues { (_, v) -> v.sumOf { it.plays } } }
    val trackSortOrder = MutableStateFlow(TrackListSortOrder())
    val sortedTracks: StateFlow<List<Track>> = combine(library.tracks(), trackSortOrder, trackPlays) { l, order, plays -> l.sortedFor(order, plays) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Comme les albums : choisir un critère applique son sens par défaut, re-choisir le même l'inverse. */
    fun selectTrackSort(sort: TrackListSort) {
        val current = trackSortOrder.value
        trackSortOrder.value = if (current.sort == sort) current.copy(descending = !current.descending) else TrackListSortOrder(sort, sort.defaultDescending)
    }

    fun toggleTrackSortDirection() { trackSortOrder.value = trackSortOrder.value.let { it.copy(descending = !it.descending) } }

    // ---- Bibliothèque > Artistes ----
    /** Un artiste par nom crédité (« A, B feat. C » compte pour A, B et C), hors « Artiste inconnu » et « Artistes divers ». */
    val libraryArtists: StateFlow<List<LibraryArtist>> = library.tracks().map(::libraryArtistsOf).flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val artistSortOrder = MutableStateFlow(ArtistSortOrder())
    val sortedLibraryArtists: StateFlow<List<LibraryArtist>> = combine(libraryArtists, artistSortOrder) { l, o -> l.sortedFor(o) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    fun selectArtistSort(sort: ArtistSort) {
        val current = artistSortOrder.value
        artistSortOrder.value = if (current.sort == sort) current.copy(descending = !current.descending) else ArtistSortOrder(sort, sort.defaultDescending)
    }
    fun toggleArtistSortDirection() { artistSortOrder.value = artistSortOrder.value.let { it.copy(descending = !it.descending) } }
    /** Accueil, « Pas écouté depuis longtemps ». */
    val rediscover: StateFlow<List<Album>> = stats.rediscover(15).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ---- Recherche (morceaux, albums, artistes ; sans accents ni majuscules) ----
    private val searchQuery = MutableStateFlow("")
    /** Texte du champ : un état Compose, mis à jour tout de suite. Relu à travers un Flow, il arrive en retard et le clavier mélange les lettres. */
    var searchField by mutableStateOf(TextFieldValue())
        private set
    val searchText: String get() = searchField.text

    fun onSearchChange(value: TextFieldValue) {
        searchField = value
        searchQuery.value = value.text
    }

    /** Texte mis par l'appli (effacer, recherche récente) : curseur à la fin. */
    fun setSearch(text: String) = onSearchChange(TextFieldValue(text, TextRange(text.length)))

    val recentSearches: StateFlow<List<String>> = settings.recentSearches.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    /** À appeler quand la recherche a servi (résultat ouvert ou touche Rechercher), pas à chaque lettre. */
    fun rememberSearch() {
        val query = searchText
        viewModelScope.launch { settings.updateRecentSearches { withRecentSearch(it, query) } }
    }
    fun forgetSearch(query: String) = viewModelScope.launch { settings.updateRecentSearches { it - query } }
    fun forgetAllSearches() = viewModelScope.launch { settings.updateRecentSearches { emptyList() } }

    /** Page « Bibliothèque à nettoyer » ; null pendant le premier calcul. */
    val libraryIssues: StateFlow<LibraryIssues?> = library.tracks().map { libraryIssues(it, DriveMusicScanner.UNKNOWN_ARTIST) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Réseau coupé ou morceau illisible (mini-lecteur). */
    val notice: StateFlow<String?> = combine(player.state, network.online, ::playbackNotice)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    @OptIn(kotlinx.coroutines.FlowPreview::class)
    val searchResults: StateFlow<SearchResults> = combine(
        searchQuery.debounce(150), combine(library.tracks(), library.albums(), ::SearchIndex),
    ) { q, index -> index.search(q) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchResults())

    /** Pochette représentative de chaque artiste (accueil, recherche). */
    val artistCovers: StateFlow<Map<String, String?>> = combine(library.albums(), library.tracks()) { al, tr -> artistCovers(al, tr) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Photo trouvée en ligne, par artiste en minuscules. */
    val artistPhotos: StateFlow<Map<String, String>> = library.artistInfo()
        .map { m -> m.mapNotNull { (k, v) -> v.photoPath?.let { k to it } }.toMap() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Page d'un artiste : tout ce où il est crédité, ses écoutes, et ce qui a été trouvé en ligne. */
    fun artistPage(name: String): Flow<ArtistPage> {
        val key = name.trim().lowercase()
        return combine(library.tracks(), library.albums(), library.artistInfo(), stats.trackListens()) { allTracks, allAlbums, infos, listens ->
            val credited = { credit: String -> key in creditedArtists(credit) }
            val mine = allTracks.filter { credited(it.artist) }
            val albums = allAlbums.filter { credited(it.artist) }.sortedByDescending { it.year ?: 0 }
            val mineListens = listens.filter { credited(it.artist) }
            val byTrack = mineListens.groupBy { it.trackId }.mapValues { (_, l) -> l.sumOf { it.plays } to l.sumOf { it.listenedMs } }
            val top = mine.sortedWith(
                compareByDescending<Track> { byTrack[it.id]?.first ?: 0 }.thenByDescending { byTrack[it.id]?.second ?: 0L }.thenBy { it.title.lowercase() }
            )
            val genres = AlbumGenreIndex.of(mine.map { 0L to it.genres })
            val info = infos[key]
            ArtistPage(
                name = name,
                photoPath = info?.photoPath,
                cover = albums.firstNotNullOfOrNull { it.artworkPath } ?: mine.firstNotNullOfOrNull { it.artworkPath },
                genres = genres.ranked[0L].orEmpty().take(3),
                summary = info?.summary,
                summaryLang = info?.summaryLang,
                summaryUrl = info?.summaryUrl,
                albums = albums,
                tracks = top,
                plays = top.associate { it.id to (byTrack[it.id]?.first ?: 0) },
                totalPlays = mineListens.sumOf { it.plays },
                listenedMs = mineListens.sumOf { it.listenedMs },
            )
        }.flowOn(Dispatchers.Default)
    }

    fun playArtistRadio(name: String) = player.playArtistRadio(name)
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _signingIn = MutableStateFlow(false)
    /** Connexion en cours : le bouton attend et ne relance pas une deuxième demande. */
    val signingIn: StateFlow<Boolean> = _signingIn

    fun signIn(activity: Activity) {
        if (_signingIn.value) return
        _signingIn.value = true
        _error.value = null
        viewModelScope.launch {
            try {
                auth.signIn(activity)
            } catch (e: CancellationException) {
                throw e
            } catch (_: GetCredentialCancellationException) {
                // Fenêtre Google refermée : ce n'est pas une erreur.
            } catch (e: Exception) {
                _error.value = "Connexion impossible" + (e.message?.let { " : $it" } ?: ".")
            } finally {
                _signingIn.value = false
            }
        }
    }

    fun album(id: Long): Flow<Album?> = library.album(id)
    fun albumTracks(id: Long): Flow<List<Track>> = library.albumTracks(id)
    fun folderTracks(id: String): Flow<List<Track>> = library.folderTracks(id)
    val rootFolders: StateFlow<List<DriveFolder>> = library.rootFolders().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    fun subFolders(id: String): Flow<List<DriveFolder>> = library.subFolders(id)
    fun autoTracks(list: AutoList): Flow<List<Track>> = when (list) {
        AutoList.RECENT -> library.smartPlaylist(RECENTLY_ADDED)
        AutoList.MOST_PLAYED -> stats.mostPlayed(MOST_PLAYED)
        AutoList.NOT_PLAYED -> library.smartPlaylist(NOT_PLAYED)
    }

    // ---- Playlists et titres likés ----
    val playlists: StateFlow<List<Playlist>> = library.playlists().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val likedTracks: StateFlow<List<Track>> = library.likedTracks().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    fun playlist(id: Long): Flow<Playlist?> = library.playlist(id)
    fun playlistTracks(id: Long): Flow<List<Track>> = library.playlistTracks(id)
    fun createPlaylist(name: String, trackIds: List<String>, onCreated: (Long) -> Unit = {}) = viewModelScope.launch { onCreated(library.createPlaylist(name, trackIds)) }
    fun addToPlaylist(id: Long, trackIds: List<String>, onAdded: (Int) -> Unit = {}) = viewModelScope.launch { onAdded(library.addToPlaylist(id, trackIds)) }
    fun renamePlaylist(id: Long, name: String) = viewModelScope.launch { library.renamePlaylist(id, name) }
    fun deletePlaylist(id: Long) = viewModelScope.launch { library.deletePlaylist(id) }
    fun removeFromPlaylist(id: Long, trackId: String) = viewModelScope.launch { library.removeFromPlaylist(id, trackId) }
    fun reorderPlaylist(id: Long, trackIds: List<String>) = viewModelScope.launch { library.reorderPlaylist(id, trackIds) }

    /** Morceau en cours sans sa position : `player.state` change 4 fois par seconde et ferait redessiner tout l'écran. */
    val playing: StateFlow<Playing> = player.state.map(::playingOf).distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), playingOf(player.state.value))

    /** Morceau en cours, lu dans Room (cœur du mini-lecteur). */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val nowPlaying: StateFlow<Track?> = player.state.map { it.mediaId }.distinctUntilChanged()
        .flatMapLatest { id -> id?.let(library::observeTrack) ?: flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val folders: StateFlow<List<FolderInfo>> = library.folders().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun play(tracks: List<Track>, index: Int, queueName: String? = null, fromAlbum: Boolean = false) = player.play(tracks, index, queueName, fromAlbum)
    /** Cœur = note 5 étoiles ; le retirer remet la note à 0. */
    fun toggleFavorite(track: Track) = viewModelScope.launch { library.setRating(track.id, if (track.rating >= 5) 0 else 5) }

    fun rescan() = when (source.value) {
        MusicSource.LOCAL -> LocalScanWorker.runNow(context)
        MusicSource.DRIVE -> ScanWorker.runNow(context)
        null -> Unit
    }

    /** Musique du téléphone ou Google Drive ; null au premier lancement. */
    val source: StateFlow<MusicSource?> = sources.chosen

    /** Changer de source relance l'application sur l'autre bibliothèque ; pour le téléphone, l'accès doit déjà être donné. */
    fun chooseSource(source: MusicSource) {
        if (!sources.choose(source)) { rescan(); return }
        viewModelScope.launch {
            // La pause enregistre la position de lecture ; on lui laisse le temps d'être écrite.
            if (player.state.value.isPlaying) { player.togglePlay(); delay(400) }
            sources.restart()
        }
    }

    private val mediaChanges = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val mediaObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) { mediaChanges.tryEmit(Unit) }
    }

    init {
        // Appli ouverte : un scan au lancement, puis dès qu'un fichier audio est ajouté ou retiré.
        context.contentResolver.registerContentObserver(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, mediaObserver)
        @OptIn(kotlinx.coroutines.FlowPreview::class)
        viewModelScope.launch {
            if (source.value == MusicSource.LOCAL) LocalScanWorker.runNow(context)
            mediaChanges.debounce(3_000).collect { if (source.value == MusicSource.LOCAL) LocalScanWorker.runNow(context) }
        }
    }

    override fun onCleared() { context.contentResolver.unregisterContentObserver(mediaObserver) }

    val themeSettings: StateFlow<ThemeSettings> = settings.themeSettings.stateIn(viewModelScope, SharingStarted.Eagerly, ThemeSettings())
    fun updateTheme(transform: (ThemeSettings) -> ThemeSettings) = viewModelScope.launch { settings.updateTheme(transform) }

    /** Taille de la pochette du lecteur. */
    val playerStyle: StateFlow<NowPlayingStyle> = settings.nowPlayingStyle.stateIn(viewModelScope, SharingStarted.Eagerly, NowPlayingStyle.CLASSIC)
    fun setPlayerStyle(style: NowPlayingStyle) = viewModelScope.launch { settings.setNowPlayingStyle(style) }

    val audioSettings: StateFlow<AudioSettings> = settings.audioSettings.stateIn(viewModelScope, SharingStarted.Eagerly, AudioSettings())
    fun updateAudio(transform: (AudioSettings) -> AudioSettings) = viewModelScope.launch { settings.updateAudio(transform) }

    fun saveRoots(ids: Set<String>) = viewModelScope.launch {
        settings.setRootFolders(ids)
        ScanWorker.runNow(context, force = false)
    }

    private companion object {
        val RECENTLY_ADDED = SmartPlaylistDefinition(listOf(SmartRule(SmartField.DAYS_SINCE_ADDED, SmartOperator.LT, "14")), sort = SmartSort.RECENTLY_ADDED)
        val NOT_PLAYED = SmartPlaylistDefinition(listOf(SmartRule(SmartField.DAYS_SINCE_PLAYED, SmartOperator.GT, "30")), sort = SmartSort.RANDOM, limit = 200)
        const val MOST_PLAYED = 50
    }
}

data class Playing(val mediaId: String?, val artworkPath: String?)

private fun playingOf(s: PlayerUiState) = Playing(s.mediaId, s.metadata.artworkUri?.path)

/** Listes automatiques de l'onglet Playlists. */
enum class AutoList(val key: String, val title: String) {
    RECENT("recent", "Ajoutés récemment"),
    MOST_PLAYED("top", "Les plus écoutés"),
    NOT_PLAYED("unplayed", "Pas écoutés depuis 30 jours"),
}

/** Navigation dans Drive pour choisir les dossiers racine de la bibliothèque. */
@HiltViewModel
class FolderPickerViewModel @Inject constructor(
    private val api: DriveApi,
    private val settings: SettingsRepository,
) : ViewModel() {
    data class UiState(
        val path: List<DriveFile> = emptyList(),   // fil d'Ariane ; vide = racine virtuelle
        val folders: List<DriveFile> = emptyList(),
        val loading: Boolean = false,
        val error: String? = null,
    )

    data class MusicFolder(val folder: DriveFile, val path: String, val albums: Int, val tracks: Int)
    data class Suggestions(val loading: Boolean = true, val folders: List<MusicFolder> = emptyList(), val error: String? = null)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state
    val selected = MutableStateFlow<Map<String, String>>(emptyMap()) // id → nom
    private val _suggestions = MutableStateFlow(Suggestions())
    val suggestions: StateFlow<Suggestions> = _suggestions

    init {
        viewModelScope.launch { settings.rootFolderIds.collect { ids -> if (selected.value.isEmpty()) selected.value = ids.associateWith { it } } }
        open(null)
        findMusicFolders()
    }

    private fun findMusicFolders() = viewModelScope.launch {
        runCatching {
            coroutineScope {
                val audio = async { api.audioParents() }
                val folders = async { api.allFolders() }
                val rootId = async { api.file("root").id }
                suggestMusicFolders(audio.await(), folders.await(), rootId.await())
            }
        }.onSuccess { found ->
            _suggestions.value = Suggestions(loading = false, folders = found)
            if (selected.value.isEmpty() && settings.rootFolderIds.first().isEmpty()) {
                selected.value = found.associate { it.folder.id to it.folder.name }
            }
        }.onFailure { _suggestions.value = Suggestions(loading = false, error = "Recherche des dossiers de musique impossible : ${it.message}") }
    }

    private var opening: Job? = null

    /** Ouvrir un autre dossier (ou revenir) abandonne le chargement en cours : sa réponse tardive n'écrase pas la liste. */
    fun open(folder: DriveFile?) {
        opening?.cancel()
        opening = viewModelScope.launch { load(folder) }
    }

    private suspend fun load(folder: DriveFile?) {
        val path = when {
            folder == null -> emptyList()
            _state.value.path.any { it.id == folder.id } -> _state.value.path.takeWhile { it.id != folder.id } + folder
            else -> _state.value.path + folder
        }
        _state.value = _state.value.copy(path = path, loading = true, error = null)
        runCatching {
            if (folder == null) {
                // Racine virtuelle : "Mon Drive" + dossiers partagés avec moi.
                listOf(DriveFile("root", "Mon Drive", DriveApi.FOLDER_MIME)) + api.sharedFolders()
            } else api.listChildren(folder.id, foldersOnly = true)
        }.onSuccess { _state.value = _state.value.copy(folders = it, loading = false) }
            .onFailure { if (it is CancellationException) throw it; _state.value = _state.value.copy(loading = false, error = "Impossible de lister ce dossier : ${it.message}") }
    }

    fun up() = _state.value.path.dropLast(1).lastOrNull().let { open(it) }

    fun toggle(f: DriveFile) {
        selected.value = if (f.id in selected.value) selected.value - f.id else selected.value + (f.id to f.name)
    }

    /** Coche tous les dossiers affichés, ou les décoche s'ils l'étaient déjà tous. */
    fun toggleAllShown() {
        val shown = _state.value.folders
        selected.value = if (shown.all { it.id in selected.value }) selected.value - shown.map { it.id }.toSet()
        else selected.value + shown.associate { it.id to it.name }
    }
}

/** Par branche de premier niveau (enfant de Mon Drive ou dossier partagé), l'ancêtre commun le plus proche des dossiers audio. */
private fun suggestMusicFolders(audio: List<DriveParents>, folders: List<DriveFile>, rootId: String): List<FolderPickerViewModel.MusicFolder> {
    val byId = folders.associateBy { it.id }
    val tracksPerFolder = audio.flatMap { it.parents }.filter { it == rootId || it in byId }.groupingBy { it }.eachCount()
    val chains = tracksPerFolder.keys.associateWith { id ->
        generateSequence(id) { byId[it]?.parents?.firstOrNull()?.takeIf { p -> p == rootId || p in byId } }.toList().asReversed()
    }
    val myDriveHasAudio = rootId in tracksPerFolder
    val branches = chains.entries.groupBy { (_, chain) ->
        if (chain.first() == rootId && !myDriveHasAudio) chain[1] else chain.first()
    }
    return branches.values.map { members ->
        val common = members.map { it.value }.reduce { a, b -> a.zip(b).takeWhile { (x, y) -> x == y }.map { it.first } }
        val names = common.map { if (it == rootId) "Mon Drive" else byId.getValue(it).name }
        val folder = if (common.last() == rootId) DriveFile("root", "Mon Drive", DriveApi.FOLDER_MIME) else byId.getValue(common.last())
        FolderPickerViewModel.MusicFolder(folder, names.joinToString(" / "), members.size, members.sumOf { tracksPerFolder.getValue(it.key) })
    }.sortedBy { it.path.lowercase() }
}


/** [tracks] : tous ses morceaux, les plus écoutés d'abord ; [cover] : pochette de repli quand il n'a pas de photo ; [genres] : groupes genreGroup. */
data class ArtistPage(
    val name: String,
    val photoPath: String? = null,
    val cover: String? = null,
    val genres: List<String> = emptyList(),
    val summary: String? = null,
    val summaryLang: String? = null,
    val summaryUrl: String? = null,
    val albums: List<Album> = emptyList(),
    val tracks: List<Track> = emptyList(),
    val plays: Map<String, Int> = emptyMap(),
    val totalPlays: Int = 0,
    val listenedMs: Long = 0,
)

/** Image d'un crédit d'artiste (« A, B ») : photo de l'artiste principal, sinon la pochette représentative [cover]. */
fun artistImage(credit: String, photos: Map<String, String>, cover: String?): String? =
    creditedArtists(credit).firstOrNull()?.let(photos::get) ?: cover

/**
 * Pochette par artiste : son album le plus récent, sinon celle d'un morceau où il apparaît
 * (artistes présents seulement en featuring ou sur des compilations).
 */
private fun artistCovers(albums: List<Album>, tracks: List<Track>): Map<String, String?> {
    val m = HashMap<String, String?>()
    albums.sortedByDescending { it.year ?: 0 }.forEach { if (it.artworkPath != null) m.putIfAbsent(it.artist, it.artworkPath) }
    tracks.forEach { t -> if (t.artworkPath != null) m.putIfAbsent(t.artist, t.artworkPath) }
    return m
}


// ---------- Bibliothèque > Artistes ----------

/** [key] : nom en minuscules ; [genres] : groupes de genres (genreGroup) de ses morceaux ; [cover] : pochette de secours. */
data class LibraryArtist(val key: String, val name: String, val trackCount: Int, val albumCount: Int, val genres: Set<String>, val cover: String?)

enum class ArtistSort(val label: String, val defaultDescending: Boolean) { NAME("Nom", false), TRACKS("Nombre de morceaux", true) }
data class ArtistSortOrder(val sort: ArtistSort = ArtistSort.NAME, val descending: Boolean = false)

private val HIDDEN_ARTISTS = setOf(
    com.tashu.player.drive.scan.DriveMusicScanner.UNKNOWN_ARTIST.lowercase(),
    com.tashu.player.data.db.VARIOUS_ARTISTS.lowercase(),
)

internal fun libraryArtistsOf(tracks: List<Track>): List<LibraryArtist> {
    class Acc { val spellings = HashMap<String, Int>(); var tracks = 0; val albums = HashSet<Long>(); val genres = HashSet<String>(); var cover: String? = null; var coverDate = Long.MIN_VALUE }
    val acc = HashMap<String, Acc>()
    for (t in tracks) {
        for (name in com.tashu.player.domain.model.artistNames(t.artist)) {
            val key = name.lowercase()
            if (key in HIDDEN_ARTISTS) continue
            val a = acc.getOrPut(key, ::Acc)
            a.spellings.merge(name, 1, Int::plus)
            a.tracks++
            if (t.albumId >= 0) a.albums += t.albumId
            t.genres.forEach { a.genres += com.tashu.player.domain.model.genreGroup(it) }
            // Pochette de secours : celle de son morceau le plus récemment ajouté.
            if (t.artworkPath != null && t.dateAdded > a.coverDate) { a.cover = t.artworkPath; a.coverDate = t.dateAdded }
        }
    }
    return acc.map { (key, a) ->
        LibraryArtist(key, a.spellings.maxByOrNull { it.value }!!.key, a.tracks, a.albums.size, a.genres, a.cover)
    }
}

internal fun List<LibraryArtist>.sortedFor(order: ArtistSortOrder): List<LibraryArtist> {
    val collator = java.text.Collator.getInstance(java.util.Locale.FRENCH).apply { strength = java.text.Collator.PRIMARY }
    val byName = Comparator<LibraryArtist> { a, b -> collator.compare(a.name, b.name) }
    val base: Comparator<LibraryArtist> = when (order.sort) {
        ArtistSort.NAME -> byName
        ArtistSort.TRACKS -> compareBy<LibraryArtist> { it.trackCount }.then(byName)
    }
    return sortedWith(if (order.descending) base.reversed() else base)
}
