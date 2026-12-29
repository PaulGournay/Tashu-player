package com.tashu.player.stems

import android.content.Context
import android.util.Log
import com.tashu.player.data.db.MusicDatabase
import com.tashu.player.drive.api.DriveApi
import com.tashu.player.local.MusicSource
import com.tashu.player.local.MusicSourceStore
import com.tashu.player.local.isLocalId
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File
import java.text.Normalizer
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Morceaux déjà séparés : le dossier Drive [FOLDER] reprend les dossiers d'albums, chaque fichier s'appelle comme
 * l'original suivi de [SUFFIX]. Cette fin de nom inconnue évite que les stems passent pour des morceaux.
 */
@Singleton
class StemLibrary @Inject constructor(
    @ApplicationContext context: Context,
    private val api: DriveApi,
    private val source: MusicSourceStore,
    private val db: MusicDatabase,
    private val json: Json,
) {
    private val file = File(context.filesDir, "stems.json")
    private val serializer = MapSerializer(String.serializer(), String.serializer())

    private val _index = MutableStateFlow<Map<String, String>>(emptyMap())
    /** Chemin de l'original (`album/fichier`, voir [stemKey]) → identifiant du fichier de stems. */
    val index: StateFlow<Map<String, String>> = _index

    /** Dernière liste connue, utilisable sans réseau, puis celle de Drive. */
    suspend fun load() = withContext(Dispatchers.IO) {
        if (file.exists()) _index.value = json.decodeFromString(serializer, file.readText())
        refresh()
    }

    suspend fun refresh() = withContext(Dispatchers.IO) {
        if (source.opened != MusicSource.DRIVE) return@withContext
        try {
            val found = scan()
            file.writeText(json.encodeToString(serializer, found))
            _index.value = found
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("StemLibrary", "Liste des stems non actualisée", e)
        }
    }

    private suspend fun scan(): Map<String, String> {
        val found = HashMap<String, String>()
        var level = api.foldersNamed(FOLDER).associate { it.id to "" }
        while (level.isNotEmpty()) {
            val next = HashMap<String, String>()
            for (parents in level.keys.chunked(PARENTS_PER_QUERY)) for (child in api.childrenOf(parents)) {
                val path = level.getValue(child.parents.first { it in level }) + child.name
                when {
                    child.mimeType == DriveApi.FOLDER_MIME -> next[child.id] = "$path/"
                    child.name.endsWith(SUFFIX) -> found[stemKey(path.removeSuffix(SUFFIX))] = child.id
                }
            }
            level = next
        }
        return found
    }

    /** Fichier de stems du morceau [trackId], ou null. */
    suspend fun stemsOf(trackId: String): String? {
        val known = _index.value
        if (known.isEmpty()) return null
        val track = db.trackDao().byId(trackId) ?: return null
        var path = track.fileName
        var folder = db.folderDao().byId(track.folderId)
        // Album rangé en sous-dossiers (CD1, CD2) : on remonte jusqu'à retrouver le même chemin.
        repeat(MAX_DEPTH) {
            val f = folder ?: return null
            path = "${f.name}/$path"
            known[stemKey(path)]?.let { return it.takeIf { id -> isLocalId(id) == isLocalId(trackId) } }
            folder = f.parentId?.let { db.folderDao().byId(it) }
        }
        return null
    }

    /** Fichier disparu ou illisible : le morceau rejoue l'original jusqu'à la prochaine actualisation. */
    fun forget(stemId: String) = _index.update { known -> known.filterValues { it != stemId } }

    companion object {
        const val FOLDER = "Tashu stems"
        const val SUFFIX = ".stems"
        private const val PARENTS_PER_QUERY = 30
        private const val MAX_DEPTH = 4
    }
}

/** Même nom écrit autrement (majuscules, accents décomposés) = même clé. */
internal fun stemKey(path: String): String = Normalizer.normalize(path, Normalizer.Form.NFC).lowercase()
