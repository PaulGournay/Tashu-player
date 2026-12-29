package com.tashu.player.playback

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo
import com.tashu.player.local.isLocalId
import com.tashu.player.playback.datasource.GoogleDriveDataSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Le téléphone a-t-il un réseau ? Suivi pendant toute la vie de l'appli. */
@Singleton
class NetworkStatus @Inject constructor(@ApplicationContext context: Context) {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val _online = MutableStateFlow(connectivity.activeNetwork != null)
    val online: StateFlow<Boolean> = _online

    init {
        connectivity.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { _online.value = true }
            override fun onLost(network: Network) { _online.value = false }
        })
    }
}

/**
 * Réseau coupé pendant un morceau de Drive : on réessaie en boucle au lieu d'arrêter le lecteur, qui reste « en chargement »
 * (service au premier plan, position gardée) et repart seul au retour du réseau. Abandon après une dizaine de minutes.
 * Les autres erreurs gardent les trois essais de Media3.
 */
class NetworkResumePolicy(private val network: NetworkStatus) : DefaultLoadErrorHandlingPolicy() {
    // Le vrai plafond est dans networkRetryDelayMs : ici, Media3 doit seulement ne pas s'arrêter avant.
    override fun getMinimumLoadableRetryCount(dataType: Int): Int = Int.MAX_VALUE

    override fun getRetryDelayMsFor(info: LoadErrorInfo): Long {
        val default = super.getRetryDelayMsFor(info)
        val e = info.exception
        val drive = info.loadEventInfo.dataSpec.uri.scheme == GoogleDriveDataSource.SCHEME
        val networkFailure = !network.online.value || e is HttpDataSource.HttpDataSourceException && e !is HttpDataSource.InvalidResponseCodeException
        return networkRetryDelayMs(drive && networkFailure, info.errorCount, default)
    }
}

private const val NETWORK_TRIES = 120
private const val DEFAULT_TRIES = 3

/** Attente avant l'essai suivant, ou [C.TIME_UNSET] pour abandonner. [default] : réponse de Media3 à cette erreur. */
internal fun networkRetryDelayMs(networkFailure: Boolean, errorCount: Int, default: Long): Long = when {
    networkFailure -> if (errorCount > NETWORK_TRIES) C.TIME_UNSET else minOf(errorCount * 1_000L, 5_000L)
    errorCount > DEFAULT_TRIES -> C.TIME_UNSET
    else -> default
}

private val NETWORK_ERRORS = setOf(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT)

/** Phrase à montrer quand la musique ne peut pas avancer, null si tout va bien. */
internal fun playbackNotice(s: PlayerUiState, online: Boolean): String? {
    val id = s.mediaId ?: return null
    val offline = !online && !isLocalId(id)
    return when {
        s.errorCode != null -> if (offline || s.errorCode in NETWORK_ERRORS) "Réseau coupé : appuie sur lecture pour réessayer" else "Ce morceau ne peut pas être lu"
        offline && s.isBuffering && s.playRequested -> "Réseau coupé : la lecture reprendra toute seule"
        else -> null
    }
}
