package com.tashu.player.local

import android.content.Context
import android.content.Intent
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** D'où vient la bibliothèque : une seule source à la fois, chacune avec sa base (morceaux, likes, playlists, stats, files). */
enum class MusicSource(val databaseName: String) { LOCAL("tashu-local.db"), DRIVE("tashu.db") }

/**
 * Source choisie. Lue de façon synchrone, avant l'ouverture de la base : elle décide du fichier à ouvrir, donc en changer
 * relance l'application.
 */
@Singleton
class MusicSourceStore @Inject constructor(@ApplicationContext private val context: Context) {
    private val prefs = context.getSharedPreferences("source", Context.MODE_PRIVATE)
    private val _chosen = MutableStateFlow(
        prefs.getString(KEY, null)?.let { name -> MusicSource.entries.firstOrNull { it.name == name } }
            // Installation d'avant la 0.3.0 : déjà connectée à Drive, elle y reste.
            ?: MusicSource.DRIVE.takeIf { context.getSharedPreferences("auth", Context.MODE_PRIVATE).contains("email") },
    )

    /** Null au premier lancement. */
    val chosen: StateFlow<MusicSource?> = _chosen

    /** Source dont la base est ouverte ; fixe tant que l'application tourne. */
    val opened: MusicSource = _chosen.value ?: MusicSource.LOCAL

    /** Vrai si le choix demande de relancer l'application ([restart]). */
    fun choose(source: MusicSource): Boolean {
        prefs.edit().putString(KEY, source.name).commit()
        if (source != opened) return true
        _chosen.value = source
        return false
    }

    fun restart() {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)!!
        context.startActivity(Intent.makeRestartActivityTask(launch.component))
        Runtime.getRuntime().exit(0)
    }

    private companion object { const val KEY = "source" }
}
