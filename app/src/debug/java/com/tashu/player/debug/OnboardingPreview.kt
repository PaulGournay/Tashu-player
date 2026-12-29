package com.tashu.player.debug

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.tashu.player.drive.api.DriveApi
import com.tashu.player.drive.api.DriveFile
import com.tashu.player.drive.scan.ScanProgress
import com.tashu.player.local.MusicSource
import com.tashu.player.ui.FolderPickerViewModel
import com.tashu.player.ui.menu.AppDrawer
import com.tashu.player.ui.onboarding.FolderPickerContent
import com.tashu.player.ui.onboarding.MusicGuideScreen
import com.tashu.player.ui.onboarding.SignInContent
import com.tashu.player.ui.onboarding.WelcomeContent
import com.tashu.player.ui.theme.rememberGlassBackdrop

/** Écrans de connexion et de choix des dossiers avec des données factices. */
@Composable
internal fun OnboardingPreview(screen: String) {
    var busy by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf("music")) }
    fun folder(id: String, name: String) = DriveFile(id, name, DriveApi.FOLDER_MIME)
    val toggle = { f: DriveFile -> selected = if (f.id in selected) selected - f.id else selected + f.id }
    when (screen) {
        "signin", "error" -> SignInContent(
            error = if (screen == "error") "Accès à Google Drive non accordé (code 16). Reconnecte-toi pour réessayer." else null,
            busy = busy, onSignIn = { busy = !busy }, onBack = {},
        )
        "welcome" -> WelcomeContent(denied = false, blocked = false, onLocal = {}, onDrive = {})
        "guide" -> MusicGuideScreen(onBack = {})
        "drivemenu" -> AppDrawer(
            backdrop = rememberGlassBackdrop(), onLibrary = {}, source = MusicSource.DRIVE, onSource = {}, driveFolders = 2,
            onManageFolders = {}, onGuide = {}, scan = ScanProgress(), onRescan = {}, onPersonalize = {}, onStats = {}, onCleanup = {},
        )
        else -> {
            val sub = screen == "subfolder"
            val folders = if (sub) List(30) { folder("f$it", "Album ${it + 1}") }
            else listOf(folder("root", "Mon Drive"), folder("shared", "Partagé par un ami avec un nom de dossier vraiment très long"))
            FolderPickerContent(
                state = FolderPickerViewModel.UiState(
                    path = if (sub) listOf(folder("root", "Mon Drive"), folder("music", "Musique")) else emptyList(), folders = folders,
                ),
                selected = selected,
                suggestions = FolderPickerViewModel.Suggestions(
                    loading = false,
                    folders = listOf(FolderPickerViewModel.MusicFolder(folder("music", "Musique"), "Mon Drive / Musique", 212, 2030)),
                ),
                onBack = if (sub) ({}) else null, onOpen = {}, onToggle = toggle,
                onToggleAll = { val ids = folders.map { it.id }.toSet(); selected = if (selected.containsAll(ids)) selected - ids else selected + ids },
                onDone = {}, onGuide = {},
            )
        }
    }
}
