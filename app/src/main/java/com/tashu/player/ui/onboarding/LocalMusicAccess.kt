package com.tashu.player.ui.onboarding

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.tashu.player.local.AUDIO_PERMISSION
import com.tashu.player.local.canReadLocalMusic

/** Demande d'accès à la musique du téléphone. [blocked] : Android ne la redemande plus, [request] ouvre alors les réglages. */
class LocalMusicAccess(val granted: Boolean, val denied: Boolean, val blocked: Boolean, val request: () -> Unit)

/** [onGranted] n'est appelé qu'après une demande faite ici, y compris si l'accès est donné dans les réglages d'Android. */
@Composable
fun rememberLocalMusicAccess(onGranted: () -> Unit): LocalMusicAccess {
    val context = LocalContext.current
    val activity = context as Activity
    val currentOnGranted by rememberUpdatedState(onGranted)
    var granted by remember { mutableStateOf(canReadLocalMusic(context)) }
    var denials by rememberSaveable { mutableStateOf(0) }
    var blocked by rememberSaveable { mutableStateOf(false) }
    var waitingSettings by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        if (ok) currentOnGranted() else {
            denials++
            // Au premier refus, « ne pas expliquer » peut n'être qu'une fenêtre refermée : on redemande une fois avant les réglages.
            blocked = denials > 1 && !ActivityCompat.shouldShowRequestPermissionRationale(activity, AUDIO_PERMISSION)
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        granted = canReadLocalMusic(context)
        if (waitingSettings) {
            waitingSettings = false
            if (granted) currentOnGranted()
        }
    }
    return LocalMusicAccess(granted, denied = denials > 0 && !granted, blocked = blocked && !granted) {
        when {
            canReadLocalMusic(context) -> currentOnGranted()
            blocked -> {
                waitingSettings = true
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
            }
            else -> launcher.launch(AUDIO_PERMISSION)
        }
    }
}
