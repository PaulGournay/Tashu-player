package com.tashu.player.data.artist

import com.tashu.player.data.genre.PoliteHttp
import com.tashu.player.data.genre.comparable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Serializable private data class DzList<T>(val data: List<T> = emptyList(), val error: DzError? = null)
@Serializable private data class DzError(val message: String = "", val code: Int = 0)
@Serializable private data class DzArtist(val id: Long, val name: String, @SerialName("picture_xl") val pictureXl: String? = null)
@Serializable private data class DzAlbum(val title: String)
@Serializable private data class DzTrackHit(val id: Long)
@Serializable private data class DzTrack(val contributors: List<DzArtist> = emptyList(), val error: DzError? = null)

/** Artiste Deezer retenu ; [pictureUrl] nul quand Deezer n'a pas de photo. */
data class DeezerArtist(val id: Long, val pictureUrl: String?)

/** Photos d'artistes sur Deezer (https://developers.deezer.com/api), sans clé. */
@Singleton
class DeezerClient @Inject constructor(
    private val http: OkHttpClient,
    private val json: Json,
) {
    // Deezer refuse au-delà de 50 requêtes par 5 s.
    private val polite = PoliteHttp(http, "Deezer", minIntervalMs = 200)

    /**
     * L'artiste dont le nom est exactement [name] (accents, casse et ponctuation ignorés). S'il a des homonymes, celui
     * dont une sortie Deezer porte le titre d'un des [titles] de la bibliothèque (albums et morceaux, les singles ayant
     * le titre du morceau), s'il est seul dans ce cas ; sinon aucun. [byTitleOnly] : ce contrôle par les titres vaut
     * aussi pour un nom sans homonyme.
     */
    suspend fun artist(name: String, titles: Set<String>, byTitleOnly: Boolean): DeezerArtist? {
        val wanted = comparable(name)
        if (wanted.isEmpty()) return null
        val url = "$BASE/search/artist".toHttpUrl().newBuilder().addQueryParameter("q", name).addQueryParameter("limit", "$SEARCH_LIMIT").build()
        val homonyms = get<DzArtist>(url).filter { comparable(it.name) == wanted }
        val artist = homonyms.singleOrNull()?.takeUnless { byTitleOnly } ?: homonyms.filter { a ->
            val albums = "$BASE/artist/${a.id}/albums".toHttpUrl().newBuilder().addQueryParameter("limit", "$ALBUM_LIMIT").build()
            get<DzAlbum>(albums).any { comparable(it.title) in titles }
        }.singleOrNull() ?: return null
        return artist.toResult()
    }

    /**
     * L'artiste [name] crédité comme contributeur d'un de ses morceaux de la bibliothèque, [appearances] : (artiste
     * principal du morceau, titre). Le premier morceau trouvé sur Deezer avec un contributeur de ce nom exact décide.
     * Recherche simple « artiste titre », titre sans sa parenthèse : la syntaxe artist:"…" track:"…" de Deezer rate les
     * titres qu'il écrit « Sunset Hill (feat. Kacy Hill) ».
     */
    suspend fun contributor(name: String, appearances: List<Pair<String, String>>): DeezerArtist? {
        val wanted = comparable(name)
        if (wanted.isEmpty()) return null
        for ((main, title) in appearances) {
            val url = "$BASE/search/track".toHttpUrl().newBuilder()
                .addQueryParameter("q", "$main ${title.replace(TITLE_SUFFIX, "")}").addQueryParameter("limit", "$TRACK_LIMIT").build()
            for (hit in get<DzTrackHit>(url)) {
                val track = json.decodeFromString<DzTrack>(polite.get("$BASE/track/${hit.id}".toHttpUrl()))
                track.error?.let { throw IOException("Deezer ${it.code} : ${it.message}") }
                track.contributors.firstOrNull { comparable(it.name) == wanted }?.let { return it.toResult() }
            }
        }
        return null
    }

    // Sans photo, Deezer renvoie une adresse au chemin vide (« …/images/artist//1000x1000… »).
    private fun DzArtist.toResult() = DeezerArtist(id, pictureXl?.takeUnless { "/artist//" in it })

    /** Télécharge la photo [url] dans [target] ; false si elle n'existe plus. */
    suspend fun download(url: String, target: File): Boolean = withContext(Dispatchers.IO) {
        http.newCall(Request.Builder().url(url).build()).execute().use { r ->
            when (r.code) {
                200 -> {
                    val part = File(target.parentFile, target.name + ".part")
                    part.outputStream().use { r.body!!.byteStream().copyTo(it) }
                    check(part.renameTo(target)) { "Photo non enregistrée : $target" }
                    true
                }
                404 -> false
                else -> throw IOException("Deezer HTTP ${r.code} : $url")
            }
        }
    }

    private suspend inline fun <reified T> get(url: HttpUrl): List<T> {
        val page = json.decodeFromString<DzList<T>>(polite.get(url))
        page.error?.let { throw IOException("Deezer ${it.code} : ${it.message}") }
        return page.data
    }

    private companion object {
        const val BASE = "https://api.deezer.com"
        const val SEARCH_LIMIT = 25
        const val ALBUM_LIMIT = 100
        const val TRACK_LIMIT = 3
        val TITLE_SUFFIX = Regex("\\s*[(\\[].*$")
    }
}

@Serializable private data class WpSummary(
    val type: String,
    val extract: String = "",
    @SerialName("content_urls") val urls: WpUrls,
)
@Serializable private data class WpUrls(val desktop: WpUrl)
@Serializable private data class WpUrl(val page: String)

/** Résumé d'une page Wikipédia : son introduction en texte brut. */
data class WikipediaSummary(val text: String, val lang: String, val url: String)

@Singleton
class WikipediaClient @Inject constructor(
    http: OkHttpClient,
    private val json: Json,
) {
    private val polite = PoliteHttp(http, "Wikipédia")

    /** Introduction de la page [title] du Wikipédia [lang] ; null si la page n'existe pas, est une homonymie ou est vide. */
    suspend fun summary(lang: String, title: String): WikipediaSummary? {
        val url = "https://$lang.wikipedia.org/api/rest_v1/page/summary".toHttpUrl().newBuilder()
            .addPathSegment(title.replace(' ', '_')).build()
        val page = polite.getOrNull(url)?.let { json.decodeFromString<WpSummary>(it) } ?: return null
        return page.takeIf { it.type == "standard" && it.extract.isNotBlank() }?.let { WikipediaSummary(it.extract.trim(), lang, it.urls.desktop.page) }
    }
}
