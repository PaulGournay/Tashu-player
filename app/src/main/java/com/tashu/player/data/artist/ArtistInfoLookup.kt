package com.tashu.player.data.artist

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.tashu.player.data.db.ArtistInfoEntity
import com.tashu.player.data.db.MusicDatabase
import com.tashu.player.data.genre.WikidataClient
import com.tashu.player.data.genre.comparable
import com.tashu.player.domain.model.artistNames
import com.tashu.player.drive.scan.DriveMusicScanner
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Photo (Deezer) et résumé (Wikipédia en français, sinon en anglais) de chaque artiste crédité dans la bibliothèque.
 * Un artiste qui n'est jamais crédité en premier (invité, coproducteur) n'est retenu que sur preuve : sortie Deezer
 * au titre d'un de ses morceaux ou contributeur Deezer d'un de ses morceaux, page Wikipédia d'un élément portant son
 * identifiant Deezer. Sans cela, les noms
 * courants donnaient des homonymes (« Jack Palmer », compositeur de jazz ; « Trouble », groupe de doom metal).
 * Une donnée trouvée n'est plus jamais redemandée ; une donnée introuvable est recherchée de nouveau après [RETRY_AFTER_MS].
 */
@Singleton
class ArtistInfoLookup @Inject constructor(
    @ApplicationContext context: Context,
    db: MusicDatabase,
    private val deezer: DeezerClient,
    private val wikidata: WikidataClient,
    private val wikipedia: WikipediaClient,
) {
    private val tracks = db.trackDao()
    private val infos = db.artistInfoDao()
    private val photoDir = File(context.filesDir, "artists")

    suspend fun run() {
        val started = SystemClock.elapsedRealtime()
        photoDir.mkdirs()
        val rows = tracks.artistSubjects()
        val names = HashMap<String, String>()
        val titles = HashMap<String, MutableSet<String>>()
        val trackCount = HashMap<String, Int>()
        val principal = HashSet<String>()
        val appearances = HashMap<String, MutableList<Pair<String, String>>>()
        rows.forEach { r ->
            val credited = artistNames(r.artist)
            credited.firstOrNull()?.let { principal += it.lowercase() }
            credited.drop(1).forEach { appearances.getOrPut(it.lowercase(), ::ArrayList) += credited.first() to r.title }
            credited.forEach { name ->
                val key = name.lowercase()
                if (key in UNKNOWN_ARTISTS) return@forEach
                names.putIfAbsent(key, name)
                trackCount.merge(key, 1, Int::plus)
                titles.getOrPut(key, ::HashSet).apply {
                    add(comparable(r.title))
                    if (r.album != DriveMusicScanner.UNKNOWN_ALBUM) add(comparable(r.album))
                }
            }
        }
        val known = infos.all().associateBy { it.artist }
        var searched = 0
        names.keys.sortedByDescending { trackCount[it] }.forEach { key ->
            val name = names.getValue(key)
            val before = known[key] ?: ArtistInfoEntity(key)
            var e = before
            if (e.photoPath == null && due(e.photoCheckedAt)) {
                val found = deezer.artist(name, titles.getValue(key), byTitleOnly = key !in principal)
                    ?: appearances[key]?.takeIf { key !in principal }?.let { deezer.contributor(name, it.distinct().take(MAX_APPEARANCES)) }
                val photo = found?.pictureUrl?.let { url -> File(photoDir, "${sha1(key)}.jpg").takeIf { deezer.download(url, it) } }
                e = e.copy(deezerId = found?.id, photoPath = photo?.path, photoCheckedAt = System.currentTimeMillis())
            }
            if (e.summary == null && due(e.summaryCheckedAt)) {
                val pages = wikidata.wikipediaPages(name, e.deezerId, byDeezerOnly = key !in principal)?.titles.orEmpty()
                val summary = pages.firstNotNullOfOrNull { (lang, title) -> wikipedia.summary(lang, title) }
                e = e.copy(summary = summary?.text, summaryLang = summary?.lang, summaryUrl = summary?.url, summaryCheckedAt = System.currentTimeMillis())
            }
            if (e != before) {
                infos.upsert(e)
                searched++
                Log.i(TAG, "$name → photo ${if (e.photoPath != null) "oui" else "non"} (Deezer ${e.deezerId ?: "-"}), résumé ${e.summaryLang ?: "non"}")
            }
        }
        val all = infos.all().filter { it.artist in names }
        Log.i(
            TAG,
            "${names.size} artistes, $searched cherchés en ligne ; photo ${all.count { it.photoPath != null }}, " +
                "résumé fr ${all.count { it.summaryLang == "fr" }}, en ${all.count { it.summaryLang == "en" }}, " +
                "aucun ${all.count { it.summary == null }} ; ${SystemClock.elapsedRealtime() - started} ms",
        )
    }

    private fun due(checkedAt: Long): Boolean = System.currentTimeMillis() - checkedAt > RETRY_AFTER_MS

    private fun sha1(s: String): String = MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    private companion object {
        const val TAG = "ArtistInfoLookup"
        const val RETRY_AFTER_MS = 30L * 24 * 3600 * 1000
        const val MAX_APPEARANCES = 2
        val UNKNOWN_ARTISTS = setOf(DriveMusicScanner.UNKNOWN_ARTIST.lowercase(), "unknown artist")
    }
}
