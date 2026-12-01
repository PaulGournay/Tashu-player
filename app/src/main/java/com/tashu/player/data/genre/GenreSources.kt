package com.tashu.player.data.genre

import android.os.SystemClock
import com.tashu.player.BuildConfig
import com.tashu.player.domain.model.genreKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.text.Normalizer
import javax.inject.Inject
import javax.inject.Singleton

@Serializable private data class MbArtistSearch(val artists: List<MbArtist> = emptyList())
@Serializable private data class MbArtist(
    val id: String,
    val name: String,
    val aliases: List<MbName> = emptyList(),
    val genres: List<MbGenre> = emptyList(),
)
@Serializable private data class MbName(val name: String)
@Serializable private data class MbGenre(val name: String, val count: Int = 0)
@Serializable private data class MbReleaseGroupSearch(@SerialName("release-groups") val releaseGroups: List<MbReleaseGroup> = emptyList())
@Serializable private data class MbReleaseGroup(@SerialName("artist-credit") val artistCredit: List<MbCredit> = emptyList())
@Serializable private data class MbCredit(val artist: MbCreditedArtist)
@Serializable private data class MbCreditedArtist(val id: String)

@Serializable private data class WdSearch(val search: List<WdHit> = emptyList())
@Serializable private data class WdHit(val id: String, val label: String = "", val match: WdMatch? = null)
@Serializable private data class WdMatch(val text: String)
@Serializable private data class WdEntities(val entities: Map<String, WdEntity> = emptyMap())
@Serializable private data class WdEntity(
    val claims: Map<String, List<WdClaim>> = emptyMap(),
    val labels: Map<String, WdLabel> = emptyMap(),
    val sitelinks: Map<String, WdSitelink> = emptyMap(),
)
@Serializable private data class WdClaim(val mainsnak: WdSnak, val rank: String)
@Serializable private data class WdSnak(val datavalue: WdValue? = null)
/** [value] : un élément ({"id": "Q5"…}) pour P31, P106, P136 ; date, texte ou quantité pour les autres propriétés. */
@Serializable private data class WdValue(val value: JsonElement) {
    val itemId get() = (value as? JsonObject)?.get("id")?.jsonPrimitive?.content
}
@Serializable private data class WdLabel(val value: String)
@Serializable private data class WdSitelink(val title: String)

/** Titres des pages Wikipédia d'un artiste, par langue (« fr », « en »). */
data class WikipediaPages(val titles: Map<String, String>)

/** Requêtes en file, espacées de [minIntervalMs], avec le User-Agent demandé par MusicBrainz et Wikidata ; « occupé » (503, 429) est réessayé. */
internal class PoliteHttp(private val http: OkHttpClient, private val service: String, private val minIntervalMs: Long = 1_100L) {
    private val gate = Mutex()
    private var nextRequestAt = 0L

    suspend fun get(url: HttpUrl): String = getOrNull(url) ?: throw IOException("$service HTTP 404 : ${url.encodedPath}")

    /** Comme [get], mais null si la ressource n'existe pas (404). */
    suspend fun getOrNull(url: HttpUrl): String? = gate.withLock {
        for (attempt in 0 until MAX_ATTEMPTS) {
            delay(nextRequestAt - SystemClock.elapsedRealtime())
            val call = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
            val (code, body, retryAfter) = withContext(Dispatchers.IO) {
                http.newCall(call).execute().use { Triple(it.code, it.body!!.string(), it.header("Retry-After")?.toLongOrNull()) }
            }
            nextRequestAt = SystemClock.elapsedRealtime() + minIntervalMs
            when (code) {
                200 -> return@withLock body
                404 -> return@withLock null
                429, 503 -> nextRequestAt += maxOf((retryAfter ?: 0) * 1000, (1000L shl attempt).coerceAtMost(30_000))
                else -> throw IOException("$service HTTP $code : ${url.encodedPath}")
            }
        }
        throw IOException("$service occupé après $MAX_ATTEMPTS essais : ${url.encodedPath}")
    }

    private companion object {
        const val MAX_ATTEMPTS = 8
        val USER_AGENT = "TashuPlayer/${BuildConfig.VERSION_NAME} ( https://github.com/PaulGournay/Tashu-player )"
    }
}

/** Genres d'artistes sur MusicBrainz (https://musicbrainz.org), sans clé. */
@Singleton
class MusicBrainzClient @Inject constructor(
    http: OkHttpClient,
    private val json: Json,
) {
    private val polite = PoliteHttp(http, "MusicBrainz")
    private var genreNames: Set<String>? = null

    /**
     * 1 à 3 genres les plus votés de l'artiste [name] ; vide s'il est inconnu, sans genre, ou si ses homonymes ne se
     * départagent pas par l'un de ses [albums] de la bibliothèque. Le score de recherche n'entre pas en compte : le bon
     * homonyme peut avoir un score bas (« Luther », rappeur français : 79, derrière Luther Vandross à 100).
     */
    suspend fun genres(name: String, albums: List<String>): List<String> {
        val wanted = comparable(name)
        if (wanted.isEmpty()) return emptyList()
        val homonyms = get<MbArtistSearch>(search("artist", "artist:${phrase(name)}", SEARCH_LIMIT)).artists
            .filter { a -> comparable(a.name) == wanted || a.aliases.any { comparable(it.name) == wanted } }
        val artist = homonyms.singleOrNull() ?: homonyms.takeIf { it.size > 1 }?.let { byAlbum(it, albums) } ?: return emptyList()
        val url = "$BASE/artist/${artist.id}".toHttpUrl().newBuilder()
            .addEncodedQueryParameter("inc", "genres+tags").addQueryParameter("fmt", "json").build()
        return get<MbArtist>(url).genres.filter { it.count > 0 }.sortedByDescending { it.count }.take(MAX_GENRES).map { it.name }
    }

    /** Noms de tous les genres connus de MusicBrainz, sous forme [genreKey]. */
    suspend fun genreNames(): Set<String> = genreNames ?: polite.get("$BASE/genre/all".toHttpUrl().newBuilder().addQueryParameter("fmt", "txt").build())
        .lineSequence().map(::genreKey).filter { it.isNotEmpty() }.toSet().also { genreNames = it }

    /** L'homonyme crédité sur une sortie portant le titre d'un des [albums], s'il est seul dans ce cas. */
    private suspend fun byAlbum(homonyms: List<MbArtist>, albums: List<String>): MbArtist? {
        val ids = homonyms.joinToString(" OR ") { "arid:${it.id}" }
        for (album in albums) {
            val credited = get<MbReleaseGroupSearch>(search("release-group", "releasegroup:${phrase(album)} AND ($ids)", ALBUM_LIMIT))
                .releaseGroups.flatMapTo(HashSet()) { rg -> rg.artistCredit.map { it.artist.id } }
            homonyms.filter { it.id in credited }.singleOrNull()?.let { return it }
        }
        return null
    }

    private fun search(entity: String, query: String, limit: Int): HttpUrl = "$BASE/$entity".toHttpUrl().newBuilder()
        .addQueryParameter("query", query).addQueryParameter("limit", "$limit").addQueryParameter("fmt", "json").build()

    private suspend inline fun <reified T> get(url: HttpUrl): T = json.decodeFromString(polite.get(url))

    private companion object {
        const val BASE = "https://musicbrainz.org/ws/2"
        const val SEARCH_LIMIT = 25
        const val ALBUM_LIMIT = 10
        const val MAX_GENRES = 3

        fun phrase(s: String) = "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
    }
}

/** Genres d'artistes sur Wikidata (propriété P136), sans clé, pour ceux que MusicBrainz ne connaît pas. */
@Singleton
class WikidataClient @Inject constructor(
    http: OkHttpClient,
    private val json: Json,
) {
    private val polite = PoliteHttp(http, "Wikidata")

    /**
     * 1 à 3 premiers genres (rang « préféré » d'abord) de l'élément nommé [name] qui est un musicien (humain avec une
     * profession musicale) ou un groupe : sans ce contrôle, des homonymes donnent des genres parasites (« Ken Carson »,
     * poupée Mattel ou film). Parmi plusieurs musiciens homonymes, seul celui qui a des genres compte ; s'ils sont
     * plusieurs à en avoir, rien. Les libellés sont ramenés au nom MusicBrainz quand il existe (« trap music » → « trap »).
     */
    suspend fun genres(name: String, knownGenres: Set<String>): List<String> {
        val musicians = musicians(name, "claims")
        val genreIds = musicians.map { e ->
            e.claims[GENRE].orEmpty().filter { it.rank != "deprecated" }.sortedBy { it.rank != "preferred" }
                .mapNotNull { it.mainsnak.datavalue?.itemId }.distinct().take(MAX_GENRES)
        }.filter { it.isNotEmpty() }.singleOrNull() ?: return emptyList()
        val labels = get<WdEntities>(api("wbgetentities", "ids" to genreIds.joinToString("|"), "props" to "labels", "languages" to "en")).entities
        return genreIds.mapNotNull { labels[it]?.labels?.get("en")?.value }.map { canonical(it, knownGenres) }.distinct()
    }

    /**
     * Pages Wikipédia en français et en anglais du musicien ou groupe nommé [name], même contrôle que [genres]. Parmi
     * des homonymes : celui dont l'identifiant Deezer (P2722) est [deezerId] ; ceux qui ont un autre identifiant Deezer
     * sont écartés ; parmi les autres, le seul qui a une page. [byDeezerOnly] : seul l'élément qui porte [deezerId] compte.
     * Null si personne ne se détache, ou sans page fr ni en.
     */
    suspend fun wikipediaPages(name: String, deezerId: Long?, byDeezerOnly: Boolean): WikipediaPages? {
        if (byDeezerOnly && deezerId == null) return null
        val musicians = musicians(name, "claims|sitelinks")
        val deezer = deezerId?.toString()
        val sameDeezer = musicians.filter { deezer != null && deezer in it.claims.strings(DEEZER_ARTIST) }
        val candidates = sameDeezer.ifEmpty {
            if (byDeezerOnly) return null
            musicians.filter { deezer == null || it.claims.strings(DEEZER_ARTIST).isEmpty() }
        }
        val withPage = candidates.map { e -> WIKIS.mapNotNull { (lang, site) -> e.sitelinks[site]?.let { lang to it.title } }.toMap() }
        val pages = withPage.singleOrNull() ?: withPage.filter { it.isNotEmpty() }.singleOrNull() ?: return null
        return pages.takeIf { it.isNotEmpty() }?.let(::WikipediaPages)
    }

    /** Éléments musiciens ou groupes dont le libellé ou un alias est [name], avec leurs [props]. */
    private suspend fun musicians(name: String, props: String): List<WdEntity> {
        val wanted = comparable(name)
        if (wanted.isEmpty()) return emptyList()
        val hits = get<WdSearch>(api("wbsearchentities", "search" to name, "language" to "en", "type" to "item", "limit" to "$SEARCH_LIMIT"))
            .search.filter { comparable(it.label) == wanted || it.match?.let { m -> comparable(m.text) } == wanted }
        if (hits.isEmpty()) return emptyList()
        val sites = if ("sitelinks" in props) arrayOf("sitefilter" to WIKIS.values.joinToString("|")) else emptyArray()
        return get<WdEntities>(api("wbgetentities", "ids" to hits.joinToString("|") { it.id }, "props" to props, *sites))
            .entities.values.filter(::isMusician)
    }

    private fun isMusician(e: WdEntity): Boolean {
        val kinds = e.claims.ids(INSTANCE_OF)
        return kinds.any(MUSICAL_GROUPS::contains) || (HUMAN in kinds && e.claims.ids(OCCUPATION).any(MUSICAL_OCCUPATIONS::contains))
    }

    private fun Map<String, List<WdClaim>>.ids(property: String) = get(property).orEmpty().mapNotNull { it.mainsnak.datavalue?.itemId }

    private fun Map<String, List<WdClaim>>.strings(property: String) =
        get(property).orEmpty().mapNotNull { (it.mainsnak.datavalue?.value as? JsonPrimitive)?.content }

    private fun canonical(label: String, knownGenres: Set<String>): String {
        val key = genreKey(label)
        return listOf(key, key.removeSuffix(" music")).firstOrNull { it in knownGenres } ?: key
    }

    private fun api(action: String, vararg params: Pair<String, String>): HttpUrl = "https://www.wikidata.org/w/api.php".toHttpUrl().newBuilder()
        .addQueryParameter("action", action).apply { params.forEach { (k, v) -> addQueryParameter(k, v) } }
        .addQueryParameter("format", "json").build()

    private suspend inline fun <reified T> get(url: HttpUrl): T = json.decodeFromString(polite.get(url))

    private companion object {
        const val SEARCH_LIMIT = 5
        const val MAX_GENRES = 3
        const val INSTANCE_OF = "P31"
        const val OCCUPATION = "P106"
        const val GENRE = "P136"
        const val DEEZER_ARTIST = "P2722"
        val WIKIS = linkedMapOf("fr" to "frwiki", "en" to "enwiki")
        const val HUMAN = "Q5"
        // Groupe musical, ensemble musical, groupe de rock, duo musical.
        val MUSICAL_GROUPS = setOf("Q215380", "Q2088357", "Q5741069", "Q9212979")
        // Musicien, rappeur, chanteur, auteur-compositeur-interprète, parolier, compositeur, producteur, DJ, guitariste,
        // pianiste, musicien de jazz, batteur, bassiste, multi-instrumentiste, compositeur de musique de film,
        // saxophoniste, claviériste, vocaliste.
        val MUSICAL_OCCUPATIONS = setOf(
            "Q639669", "Q2252262", "Q177220", "Q488205", "Q753110", "Q36834", "Q183945", "Q130857", "Q855091",
            "Q486748", "Q15981151", "Q386854", "Q584301", "Q1327329", "Q1415090", "Q12800682", "Q1075651", "Q2643890",
        )
    }
}

private val MARKS = Regex("\\p{M}+")

/** Nom comparable : sans accents, casse, espaces ni ponctuation (« Fèng » = « feng », « M.I.K.I » = « miki »). */
internal fun comparable(name: String): String =
    Normalizer.normalize(name, Normalizer.Form.NFD).replace(MARKS, "").lowercase().filter(Char::isLetterOrDigit)
