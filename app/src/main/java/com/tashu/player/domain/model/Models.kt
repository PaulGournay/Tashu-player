package com.tashu.player.domain.model

import kotlinx.serialization.Serializable

/** Piste audio indexée depuis Google Drive. `id` = fileId Drive (stable). */
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val albumArtist: String,
    val album: String,
    val albumId: Long,
    /** Genre du fichier s'il est utilisable, sinon celui trouvé en ligne pour l'artiste. */
    val genre: String?,
    /** Genres du morceau, le principal en premier (voir trackGenres). */
    val genres: List<String>,
    val composer: String?,
    val trackNumber: Int?,
    val discNumber: Int?,
    val year: Int?,
    val durationMs: Long,
    val mimeType: String,
    val codec: AudioCodec,
    val bitrateKbps: Int?,
    val sampleRateHz: Int?,
    val bitDepth: Int?,
    val channels: Int?,
    val sizeBytes: Long,
    val folderId: String,
    val artworkPath: String?,
    val replayGain: ReplayGainInfo,
    val hasLyrics: Boolean,
    val rating: Int,
    val playCount: Int,
    val lastPlayedAt: Long?,
    val dateAdded: Long,
    /** Tempo du tag du fichier, nul s'il n'y en a pas. */
    val bpm: Float? = null,
)

// Valeurs mises par certains outils d'extraction à la place d'un vrai genre (« Music » sur un tiers de la bibliothèque,
// « People & Blogs » = catégorie YouTube).
val PLACEHOLDER_GENRES = setOf("music", "unknown genre", "people & blogs")

fun usableGenre(tag: String?): String? = tag?.trim()?.takeUnless { it.isEmpty() || it.lowercase() in PLACEHOLDER_GENRES }

private val GENRE_SPACES = Regex("[\\s_-]+")

/** Forme comparable d'un genre : casse, espaces et tirets ignorés (« Hip-Hop » = « hip hop »). */
fun genreKey(name: String): String = name.trim().lowercase().replace(GENRE_SPACES, " ")

/** Genres tenus pour un seul, choix de Paul. */
private val GENRE_MERGES = mapOf("rap" to "hip hop", "rage" to "rage rap", "french rap" to "french hip hop")

/** Groupe d'un genre dans la bibliothèque et la radio : [genreKey], puis fusions de [GENRE_MERGES]. */
fun genreGroup(name: String): String = genreKey(name).let { GENRE_MERGES[it] ?: it }

/** La virgule de « Tyler, The Creator » fait partie du nom. */
private val ARTIST_SEPARATORS = Regex(",(?!\\s*the creator\\b)|/|;|&| feat\\.? | ft\\.? ", RegexOption.IGNORE_CASE)

/** Artistes d'un crédit (« A, B », « A feat. B », « A & B »…), en minuscules, l'artiste principal en premier. */
fun creditedArtists(credit: String): List<String> =
    credit.split(ARTIST_SEPARATORS).map { it.trim().lowercase() }.filter { it.isNotEmpty() }

/** Noms des artistes d'un crédit tels qu'écrits, sans doublon, l'artiste principal en premier. */
fun artistNames(credit: String): List<String> =
    credit.split(ARTIST_SEPARATORS).map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }

data class ReplayGainInfo(
    val trackGainDb: Float? = null,
    val trackPeak: Float? = null,
    val albumGainDb: Float? = null,
    val albumPeak: Float? = null,
)

enum class AudioCodec(val label: String, val lossless: Boolean) {
    FLAC("FLAC", true), ALAC("ALAC", true), WAV("WAV", true),
    OPUS("Opus", false), AAC("AAC", false), MP3("MP3", false), VORBIS("Vorbis", false),
    UNKNOWN("?", false);

    companion object {
        fun fromName(name: String, mime: String?): AudioCodec {
            val ext = name.substringAfterLast('.', "").lowercase()
            return when {
                ext == "flac" || mime == "audio/flac" || mime == "audio/x-flac" -> FLAC
                ext == "wav" || mime == "audio/wav" || mime == "audio/x-wav" -> WAV
                ext == "opus" -> OPUS
                ext == "ogg" || ext == "oga" || mime == "audio/ogg" -> VORBIS
                ext == "mp3" || mime == "audio/mpeg" -> MP3
                // .m4a peut être AAC ou ALAC : affiné au scan via le mime retourné par MediaMetadataRetriever.
                ext == "m4a" || ext == "mp4" || ext == "aac" -> AAC
                ext == "alac" -> ALAC
                else -> UNKNOWN
            }
        }
        val SUPPORTED_EXTENSIONS = setOf("flac", "wav", "opus", "ogg", "oga", "mp3", "m4a", "mp4", "aac", "alac")
    }
}

data class Album(
    val id: Long,
    val title: String,
    val artist: String,
    val year: Int?,
    val artworkPath: String?,
    val trackCount: Int,
    val dateAdded: Long = 0,
    val playCount: Int = 0,
    val lastPlayedAt: Long? = null,
    val durationMs: Long = 0,
)

/** Critères de tri des albums ; [defaultDescending] = sens proposé quand on choisit le critère. */
enum class AlbumSort(val label: String, val defaultDescending: Boolean) {
    TITLE("Titre", false),
    ARTIST("Artiste", false),
    YEAR("Année", true),
    DATE_ADDED("Date d'ajout", true),
    MOST_PLAYED("Nombre d'écoutes", true),
    LAST_PLAYED("Écouté récemment", true),
    TRACK_COUNT("Nombre de morceaux", true),
    DURATION("Durée", true),
    GENRE("Genre", false),
}

data class AlbumSortOrder(val sort: AlbumSort = AlbumSort.ARTIST, val descending: Boolean = false)

/** Tri de l'onglet Morceaux ; [defaultDescending] = sens proposé quand on choisit le critère. */
enum class TrackListSort(val label: String, val defaultDescending: Boolean) {
    TITLE("Titre", false),
    ARTIST("Artiste", false),
    ALBUM("Album", false),
    DATE_ADDED("Date d'ajout", true),
    PLAYS("Écoutes", true),
}

data class TrackListSortOrder(val sort: TrackListSort = TrackListSort.TITLE, val descending: Boolean = false)

/** Ce qui a été trouvé en ligne sur un artiste : photo (fichier local) et résumé Wikipédia ([summaryLang] « fr » ou « en »). */
data class ArtistInfo(val photoPath: String?, val summary: String?, val summaryLang: String?, val summaryUrl: String?)

/** Dossier Drive (Mode Fichiers + sélection des racines). */
data class DriveFolder(val id: String, val name: String, val parentId: String?)

/** Dossier indexé avec ses sous-dossiers : nombre de morceaux et une pochette de sa musique. */
data class FolderInfo(val folder: DriveFolder, val trackCount: Int, val artworkPath: String?)

/** Playlist créée par l'utilisateur ; [covers] : pochettes différentes de ses premiers morceaux, 4 au plus (mosaïque). */
data class Playlist(val id: Long, val name: String, val trackCount: Int, val durationMs: Long, val covers: List<String>)

/**
 * Espaces et caractères invisibles laissés en bord de titre : sélecteurs de variante d'emoji (U+FE00–FE0F,
 * restés quand l'emoji a été retiré, ex. « \uFE0F Soul »), espaces de largeur nulle, BOM, etc.
 */
private fun isBlankOrInvisible(c: Char): Boolean =
    c.isWhitespace() || c in '\uFE00'..'\uFE0F' || Character.getType(c) == Character.FORMAT.toInt()

private val LEADING_NUMBER = Regex("""^(\d{1,3})(\s*[-–—.)]\s+|\s+)(\S.*)$""")

/**
 * Titre sans espaces autour ni numéro de piste collé au début (« 01 - Take Kare » → « Take Kare »), pour l'affichage seulement.
 * Le numéro est retiré s'il est suivi d'un séparateur (« - », « . », « ) ») ou s'il a un zéro devant (« 01 Titre »),
 * et seulement s'il vaut le numéro de piste du tag quand celui-ci est connu : « 0 - The Fool ? » (piste 13),
 * « 3 Meufs », « 24 » ou « 12TH HR » restent tels quels.
 */
/** Numéro de piste lu au début du nom de fichier (« 05 - tell me.mp3 »), mêmes règles que [cleanTrackTitle]. */
fun trackNumberFromFileName(fileName: String): Int? {
    val m = LEADING_NUMBER.matchEntire(fileName.substringBeforeLast('.').trim()) ?: return null
    val (digits, separator) = m.destructured
    val marked = separator.isNotBlank() || (digits.length >= 2 && digits[0] == '0')
    return digits.toInt().takeIf { marked && it > 0 }
}

/** Numéro de piste du tag, ou celui du nom de fichier quand le tag manque ou vaut 0. */
fun trackNumberOf(tag: Int?, fileName: String): Int? = tag?.takeIf { it > 0 } ?: trackNumberFromFileName(fileName)

/** Un tag de disque absent (ou 0) vaut le disque 1, sinon ces pistes passeraient avant les autres. */
fun discOf(tag: Int?): Int = tag?.takeIf { it > 0 } ?: 1

/** Ordre d'un album : disque, numéro de piste, puis titre. */
val ALBUM_ORDER: Comparator<Track> = compareBy({ discOf(it.discNumber) }, { it.trackNumber ?: Int.MAX_VALUE }, { it.title.lowercase() })

fun cleanTrackTitle(title: String, trackNumber: Int?): String {
    val trimmed = title.trim(::isBlankOrInvisible)
    val m = LEADING_NUMBER.matchEntire(trimmed) ?: return trimmed
    val (digits, separator, rest) = m.destructured
    val marked = separator.isNotBlank() || (digits.length >= 2 && digits[0] == '0')
    val known = trackNumber?.takeIf { it > 0 }
    return if (marked && (known == null || digits.toInt() == known)) rest else trimmed
}

// ---------- Smart playlists ----------

@Serializable
enum class SmartField(val column: String, val numeric: Boolean) {
    TITLE("title", false), ARTIST("artist", false), ALBUM("album", false), GENRE("genre", false),
    COMPOSER("composer", false), YEAR("year", true), RATING("rating", true), PLAY_COUNT("playCount", true),
    CODEC("codec", false), SAMPLE_RATE("sampleRateHz", true), BIT_DEPTH("bitDepth", true),
    DURATION_MS("durationMs", true),
    /** Valeur = nombre de jours. */
    DAYS_SINCE_PLAYED("lastPlayedAt", true),
    DAYS_SINCE_ADDED("dateAdded", true),
}

@Serializable
enum class SmartOperator { EQ, NEQ, CONTAINS, NOT_CONTAINS, GT, GTE, LT, LTE, IS_NULL }

@Serializable
data class SmartRule(val field: SmartField, val op: SmartOperator, val value: String = "")

@Serializable
enum class SmartSort(val sql: String) {
    TITLE("title COLLATE NOCASE ASC"), ARTIST("artist COLLATE NOCASE ASC, album, discNumber, trackNumber"),
    ALBUM("album COLLATE NOCASE ASC, discNumber, trackNumber"), RATING("rating DESC"),
    MOST_PLAYED("playCount DESC"), RECENTLY_ADDED("dateAdded DESC"), RECENTLY_PLAYED("lastPlayedAt DESC"),
    RANDOM("RANDOM()"),
}

@Serializable
data class SmartPlaylistDefinition(
    val rules: List<SmartRule>,
    val matchAll: Boolean = true,
    val sort: SmartSort = SmartSort.ARTIST,
    val limit: Int? = null,
)

// ---------- Réglages audio ----------

enum class ReplayGainMode { OFF, TRACK, ALBUM, SMART /* album si lecture d'album continue, sinon piste */ }

@Serializable
data class EqBandSetting(val frequencyHz: Float, val gainDb: Float, val q: Float = 1.41f, val type: PeqFilterType = PeqFilterType.PEAKING)

@Serializable
enum class PeqFilterType { PEAKING, LOW_SHELF, HIGH_SHELF }

@Serializable
data class AudioSettings(
    val geqEnabled: Boolean = false,
    /** 10 bandes GEQ (DynamicsProcessing), gains en dB. */
    val geqGainsDb: List<Float> = List(10) { 0f },
    val peqEnabled: Boolean = false,
    val peqBands: List<EqBandSetting> = DEFAULT_PEQ,
    val preampDb: Float = 0f,
    val replayGainMode: ReplayGainMode = ReplayGainMode.SMART,
    val replayGainPreampDb: Float = 0f,
    /** Gain appliqué aux pistes sans tags ReplayGain. */
    val replayGainFallbackDb: Float = -6f,
    val crossfadeMs: Int = 0,
    val preferUsbDac: Boolean = true,
    /** À la fin d'un album, enchaîne des morceaux proches (même artiste, même genre, artistes écoutés autour). */
    val continueAfterAlbum: Boolean = true,
    val preloadWifiOnly: Boolean = false,
) {
    companion object {
        val GEQ_FREQUENCIES = floatArrayOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)
        val DEFAULT_PEQ = GEQ_FREQUENCIES.map { EqBandSetting(it, 0f) }
    }
}

/**
 * Préréglages de l'égaliseur 10 bandes (31 Hz … 16 kHz, gains en dB).
 * Le préampli conseillé compense la bande la plus poussée pour garder de la marge avant le limiteur.
 */
enum class EqPreset(val label: String, val gainsDb: List<Float>) {
    FLAT("Plat", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
    TRAP("Rap / Trap", listOf(6f, 5f, 3f, 0f, -1f, -1f, 0f, 1f, 2f, 2f)),
    BASS("Basses", listOf(6f, 5f, 4f, 2f, 0f, 0f, 0f, 0f, 0f, 0f)),
    RNB("R&B", listOf(3f, 4f, 3f, 1f, -1f, 0f, 1f, 1f, 2f, 1f)),
    VOCAL("Voix", listOf(-2f, -2f, -1f, 1f, 3f, 3f, 2f, 1f, 0f, -1f)),
    ELECTRO("Électro", listOf(5f, 4f, 1f, 0f, -2f, 1f, 1f, 3f, 4f, 4f)),
    ROCK("Rock", listOf(4f, 3f, 2f, 0f, -1f, -1f, 1f, 2f, 3f, 3f)),
    ACOUSTIC("Acoustique", listOf(3f, 2f, 2f, 1f, 1f, 1f, 2f, 3f, 2f, 1f)),
    TREBLE("Clarté", listOf(0f, 0f, 0f, 0f, 0f, 1f, 2f, 3f, 4f, 4f)),
    NIGHT("Volume bas", listOf(5f, 4f, 2f, 0f, 0f, 0f, 0f, 1f, 3f, 4f)),
    ;

    val suggestedPreampDb: Float get() = 0f - gainsDb.max().coerceAtLeast(0f) / 2f

    companion object {
        /** Préréglage dont les gains correspondent exactement, sinon null (réglage perso). */
        fun matching(gains: List<Float>): EqPreset? =
            entries.firstOrNull { p -> p.gainsDb.size == gains.size && p.gainsDb.zip(gains).all { (a, b) -> kotlin.math.abs(a - b) < 0.05f } }
    }
}

/**
 * Un GIF posé sur la barre de lecture : côté, taille, écart au bord, et hauteur des pieds dans l'image
 * (fraction de la hauteur, mesurée sur le GIF) pour qu'ils touchent la barre.
 */
data class DancerSpec(
    val url: String, val rightSide: Boolean, val sizeDp: Int, val feet: Float, val pixelated: Boolean, val edgeDp: Int,
    /** Retourné horizontalement (un GIF tourné vers la droite placé au bout droit). */
    val mirrored: Boolean = false,
    /**
     * Pour un GIF qui danse « sur le temps » : instants (ms) de chaque mouvement dans la boucle de [loopMs].
     * Rempli : le GIF est joué au tempo du morceau et recalé sur les coups de basse. Vide : vitesse d'origine.
     */
    val hitsMs: List<Int> = emptyList(),
    val loopMs: Int = 0,
)

/** Dossier des GIF de danseurs intégrés à l'appli (app/src/main/assets/dancers ; viennent de Tenor et Giphy). */
const val DANCER_ASSETS = "file:///android_asset/dancers"

/** Danseurs proposés dans Personnalisation : GIF intégrés à l'appli, ou un lien perso. */
enum class DancerChoice(val label: String, val gifs: List<DancerSpec>) {
    NONE("Aucun", emptyList()),
    SONIC("Sonic", listOf(DancerSpec("$DANCER_ASSETS/sonic.gif", true, 36, 0.99f, true, 10))),
    HAMSTERS("Hamsters", listOf(
        DancerSpec("$DANCER_ASSETS/hamsters_1.gif", false, 72, 0.77f, false, 0),
        DancerSpec("$DANCER_ASSETS/hamsters_2.gif", true, 72, 0.75f, false, 0),
    )),
    // Hochements de tête mesurés sur le GIF (tête la plus en avant) : 13 par boucle de 6,34 s, ≈ 123 BPM d'origine.
    // Le corps sort du bord gauche de l'image : retourné et posé au bout droit (bord coupé au bout de la barre,
    // 14 dp = marge de la piste du Slider), à l'écart de la ligne de qualité audio à gauche.
    CAT("Chat", listOf(DancerSpec(
        "$DANCER_ASSETS/cat.gif", true, 56, 1.07f, false, 14, mirrored = true,
        hitsMs = listOf(230, 720, 1200, 1700, 2170, 2680, 3130, 3560, 4070, 4560, 5050, 5550, 6040), loopMs = 6340,
    ))),
    CUSTOM("Mon GIF", emptyList()),
    ;

    fun specs(customUrl: String, customPixelated: Boolean): List<DancerSpec> =
        if (this == CUSTOM) customUrl.trim().takeIf { it.isNotEmpty() }?.let { listOf(DancerSpec(it, true, 36, 1f, customPixelated, 10)) }.orEmpty()
        else gifs
}

/** Taille de la pochette du lecteur (part de la largeur). MINIMAL agrandit aussi le titre. Noms gardés : ils sont dans les réglages. */
enum class NowPlayingStyle(val label: String, val artScale: Float) {
    CLASSIC("Moyenne", 0.86f), IMMERSIVE("Grande", 1f), MINIMAL("Petite", 0.55f);

    companion object { val bySize = listOf(MINIMAL, CLASSIC, IMMERSIVE) }
}

/** Boutons secondaires du lecteur, dans l'ordre d'affichage : [label] sur la pastille, [title] dans le menu et les réglages. */
enum class PlayerButton(val label: String, val title: String) {
    LYRICS("Paroles", "Paroles"), STEMS("Stems", "Stems"), QUEUE("File", "File d'attente"), PLAYLIST("Playlist", "Ajouter à une playlist"),
    SLEEP("Minuteur", "Minuteur de sommeil"), EQUALIZER("Égaliseur", "Égaliseur"), FULLSCREEN("Plein écran", "Plein écran"),
}

/** Où le lecteur met du verre : un panneau derrière les commandes, une bulle par bouton, ou nulle part. */
enum class PlayerGlass(val label: String) { PANEL("Panneau"), BUTTONS("Boutons"), NONE("Aucun") }

/** Ce que le lecteur montre. Un bouton absent de [buttons] reste dans le menu « … ». */
@Serializable
data class PlayerLayout(
    val buttons: Set<PlayerButton> = setOf(PlayerButton.LYRICS, PlayerButton.STEMS, PlayerButton.QUEUE),
    val showAlbum: Boolean = true,
    val showHeart: Boolean = true,
    val showAudioInfo: Boolean = false,
    /** Verre dépoli derrière le titre et les commandes. */
    val showPanel: Boolean = true,
    /** Une bulle de verre par bouton, à la place du panneau. À lire et à changer par [glass] et [withGlass]. */
    val glassButtons: Boolean = false,
    /** Hauteur des commandes, de 0 (tout en bas) à 1 (juste sous la pochette). Null : choisie par l'app. */
    val controlsHeight: Float? = null,
) {
    /** Déduit des deux booléens : un panneau coupé avant la 0.3.8 reste « Aucun ». */
    val glass: PlayerGlass
        get() = when {
            glassButtons -> PlayerGlass.BUTTONS
            showPanel -> PlayerGlass.PANEL
            else -> PlayerGlass.NONE
        }

    fun withGlass(glass: PlayerGlass) = copy(showPanel = glass == PlayerGlass.PANEL, glassButtons = glass == PlayerGlass.BUTTONS)
}

// ---------- Thème ----------

enum class SeekColor(val label: String) { THEME("Thème"), ARTWORK("Pochette") }

/** Forme de la partie écoutée de la barre de lecture. */
enum class SeekShape(val label: String) { LINE("Ligne"), WAVE("Vague"), SPECTRUM("Spectre") }

/** Ce qu'affiche le dos de la pochette quand on la touche dans le lecteur. */
enum class VisualizerStyle(val label: String) {
    DISC("Disque"), LIQUID("Liquide"), SCOPE("Oscillo"), LYRICS("Paroles"), CLOUD("Nuage"),
}

enum class DeckMode(val label: String) { CD("Platine"), WALKMAN("Walkman"), FLIP("Liste"), LYRICS("Paroles") }

enum class UiStyle(val label: String) { LIQUID_GLASS("Liquid Glass"), MINIMAL("Minimaliste") }

enum class BackgroundStyle(val label: String) {
    CLOUD("Nuage vivant"), BLURRED_ARTWORK("Pochette floue"),
    /** Façon Spicy Lyrics : pochette très floutée, saturée et assombrie, qui tourne lentement. */
    ANIMATED_ARTWORK("Pochette animée"),
    PLAIN("Uni"),
}

enum class ThemeMode(val label: String) { SYSTEM("Système"), LIGHT("Clair"), DARK("Sombre") }

enum class ThemeColorSource(val label: String) { ARTWORK("Pochette"), WALLPAPER("Fond d'écran"), FIXED("Couleur fixe") }

enum class ThemeStyle(val label: String) {
    TONAL_SPOT("Tonal"), VIBRANT("Vif"), EXPRESSIVE("Expressif"), NEUTRAL("Neutre"),
    FIDELITY("Fidèle"), RAINBOW("Arc-en-ciel"), MONOCHROME("Monochrome"), ALBUM("Album"),
}

@Serializable
data class ThemeSettings(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val colorSource: ThemeColorSource = ThemeColorSource.ARTWORK,
    /** Couleur ARGB utilisée quand [colorSource] = FIXED. */
    val fixedColor: Int = 0xFF4F6D7A.toInt(),
    /** Fond noir pur en mode sombre. */
    val amoled: Boolean = true,
    val style: ThemeStyle = ThemeStyle.TONAL_SPOT,
    /** Liquid Glass (verre, nuage animé, réfraction) ou interface minimaliste (aplats sombres). */
    val uiStyle: UiStyle = UiStyle.LIQUID_GLASS,
    /** Paysage : ce que fait la pochette centrale quand on la touche (platine CD, walkman ou liste façon iOS 3). */
    val deckMode: DeckMode = DeckMode.CD,
    /** Fond de la bibliothèque, des albums et du lecteur (ignoré en style minimaliste). */
    val background: BackgroundStyle = BackgroundStyle.CLOUD,
    /** Nuage vivant en mouvement ; sinon image fixe, sans animation. */
    val cloudAnimated: Boolean = true,
    /** Vitesse du nuage, 1 = vitesse d'origine. */
    val cloudSpeed: Float = 1f,
    /** Le nuage pulse sur la musique jouée par l'app. */
    val cloudReactsToMusic: Boolean = false,
    /** Force de la pulsation sur la musique, 1 = réglage d'origine. */
    val cloudMusicIntensity: Float = 1f,
    /** Mini lecteur : la pochette devient un petit disque qui tourne au tempo du morceau. */
    val miniDisc: Boolean = false,
    /** GIF qui danse au-dessus de la barre de lecture : aucun, un des préréglages, ou un lien perso. */
    val dancer: DancerChoice = DancerChoice.NONE,
    /** Lien du GIF quand [dancer] = CUSTOM. */
    val dancerGifUrl: String = "",
    /** Lien perso agrandi sans lissage (pixel art), comme `image-rendering: pixelated`. */
    val dancerPixelated: Boolean = true,
    /** Barre de lecture : couleur, forme, repères des paroles. */
    val seekColor: SeekColor = SeekColor.THEME,
    val seekShape: SeekShape = SeekShape.LINE,
    val seekLyricMarks: Boolean = false,
    /** Visualiseur au dos de la pochette. */
    val visualizer: VisualizerStyle = VisualizerStyle.DISC,
    val player: PlayerLayout = PlayerLayout(),
)
