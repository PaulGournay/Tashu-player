package com.tashu.player.drive.scan

import com.tashu.player.data.db.TrackFingerprint
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FingerprintTest {
    private val file = TrackFile("id", "01 - a.mp3", "dossier", 10, "md5", "2026-01-01", "lrc")
    private val known = TrackFingerprint("id", "md5", "2026-01-01", "dossier", "01 - a.mp3", "lrc")

    @Test fun `fichier inchange`() = assertTrue(known.matches(file))
    @Test fun `contenu modifie`() = assertFalse(known.copy(md5 = "autre").matches(file))
    @Test fun `fichier deplace`() = assertFalse(known.copy(folderId = "ancien").matches(file))
    @Test fun `fichier renomme`() = assertFalse(known.copy(fileName = "a.mp3").matches(file))
    @Test fun `paroles lrc ajoutees apres coup`() = assertFalse(known.copy(lrcFileId = null).matches(file))
}
