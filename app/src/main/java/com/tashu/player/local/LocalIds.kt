package com.tashu.player.local

import android.net.Uri
import java.io.File
import java.security.MessageDigest

/** Préfixe des morceaux et dossiers du téléphone : `local:<chemin complet>`. Un identifiant sans préfixe vient de Drive. */
const val LOCAL_PREFIX = "local:"
private const val LOCAL_ALBUM_PREFIX = "local-album:"
private const val MIN_DURATION_MS = 30_000L

/** Dossiers de sons qui ne sont pas de la musique, même quand Android les marque comme telle. */
private val EXCLUDED_FOLDERS = setOf(
    "ringtones", "alarms", "notifications", "recordings", "voice recorder", "call recordings", "callrecordings", "whatsapp", "com.whatsapp",
)

fun isLocalId(id: String): Boolean = id.startsWith(LOCAL_PREFIX)
fun localId(path: String): String = LOCAL_PREFIX + path
fun localPath(id: String): String = id.removePrefix(LOCAL_PREFIX)
fun localUri(id: String): Uri = Uri.fromFile(File(localPath(id)))

/** Racine du volume d'un fichier : `/storage/emulated/0` (téléphone) ou `/storage/XXXX-XXXX` (carte SD). */
fun volumeRoot(path: String): String {
    val parts = path.split('/').filter { it.isNotEmpty() }
    val depth = if (parts.getOrNull(1) == "emulated") 3 else 2
    return "/" + parts.take(depth).joinToString("/")
}

/**
 * Regroupement des morceaux du téléphone en albums : tag Album + artiste d'album, où que soient les fichiers.
 * Sans artiste d'album, le dossier départage : une compilation reste entière, deux albums du même nom restent séparés.
 * Sans tag Album : le dossier, comme pour Drive.
 */
fun localAlbumKey(album: String?, albumArtist: String?, folder: String): String {
    if (album.isNullOrBlank()) return localId(folder)
    val owner = albumArtist?.takeIf { it.isNotBlank() }?.trim()?.lowercase() ?: folder
    val key = album.trim().lowercase() + "\u0000" + owner
    return LOCAL_ALBUM_PREFIX + MessageDigest.getInstance("SHA-1").digest(key.toByteArray()).joinToString("") { "%02x".format(it) }
}

/** `Musique/Artiste/Album/fichier` : l'artiste, pour un morceau sans tag Artiste ; null ailleurs. */
fun artistFromFolder(path: String): String? {
    val parts = path.removePrefix(volumeRoot(path)).split('/').filter { it.isNotEmpty() }
    if (parts.size < 4 || parts.first().lowercase() !in setOf("music", "musique")) return null
    return parts[parts.size - 3]
}

/** Écarte les sons très courts, sonneries, enregistrements et messages vocaux. [durationMs] null = durée inconnue d'Android. */
fun isWantedAudio(path: String, durationMs: Long?): Boolean {
    if (durationMs != null && durationMs in 1 until MIN_DURATION_MS) return false
    return path.lowercase().split('/').dropLast(1).none { it in EXCLUDED_FOLDERS }
}

/** Dossier d'un fichier et tous ses parents jusqu'à la racine du volume, du plus proche au plus haut. */
fun folderChain(path: String): List<String> {
    val root = volumeRoot(path)
    return generateSequence(path.substringBeforeLast('/')) { it.substringBeforeLast('/') }.takeWhile { it.startsWith(root) && it.length >= root.length }.toList()
}
