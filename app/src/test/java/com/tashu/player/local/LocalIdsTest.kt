package com.tashu.player.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalIdsTest {
    private val sd = "/storage/emulated/0"

    @Test fun `un identifiant Drive n'est pas local`() {
        assertFalse(isLocalId("1aBcD_drive"))
        assertTrue(isLocalId(localId("$sd/Music/a.mp3")))
        assertEquals("$sd/Music/a:b.mp3", localPath(localId("$sd/Music/a:b.mp3")))
    }

    @Test fun `racine du telephone et de la carte SD`() {
        assertEquals(sd, volumeRoot("$sd/Music/a.mp3"))
        assertEquals("/storage/1A2B-3C4D", volumeRoot("/storage/1A2B-3C4D/Music/a.mp3"))
    }

    @Test fun `un album tague se regroupe meme disperse`() {
        assertEquals(localAlbumKey("Discovery", "Daft Punk", "$sd/Download"), localAlbumKey(" discovery ", "DAFT PUNK", "$sd/Music/x"))
        assertNotEquals(localAlbumKey("Greatest Hits", "Queen", "$sd/Download"), localAlbumKey("Greatest Hits", "ABBA", "$sd/Download"))
    }

    @Test fun `une compilation sans artiste d'album reste entiere dans son dossier`() {
        assertEquals(localAlbumKey("Été 2020", null, "$sd/Music/ete"), localAlbumKey("Été 2020", " ", "$sd/Music/ete"))
        assertNotEquals(localAlbumKey("Best of", null, "$sd/Music/a"), localAlbumKey("Best of", null, "$sd/Music/b"))
    }

    @Test fun `sans tag Album le dossier fait l'album`() {
        assertEquals(localId("$sd/Download"), localAlbumKey(null, "Queen", "$sd/Download"))
        assertEquals(localId("$sd/Download"), localAlbumKey("", null, "$sd/Download"))
    }

    @Test fun `artiste tire du dossier seulement dans Musique Artiste Album`() {
        assertEquals("Daft Punk", artistFromFolder("$sd/Music/Daft Punk/Discovery/01 One More Time.mp3"))
        assertEquals("Daft Punk", artistFromFolder("/storage/1A2B-3C4D/Musique/Daft Punk/Discovery/01.mp3"))
        assertNull(artistFromFolder("$sd/Music/Discovery/01.mp3"))
        assertNull(artistFromFolder("$sd/Music/01.mp3"))
        assertNull(artistFromFolder("$sd/Download/a/b/01.mp3"))
    }

    @Test fun `filtre des sons`() {
        assertTrue(isWantedAudio("$sd/Music/a.mp3", 30_000))
        assertTrue(isWantedAudio("$sd/Download/a.mp3", null))
        assertFalse(isWantedAudio("$sd/Music/a.mp3", 29_999))
        assertFalse(isWantedAudio("$sd/Recordings/reunion.m4a", 600_000))
        assertFalse(isWantedAudio("$sd/Android/media/com.whatsapp/WhatsApp/Media/x.opus", 60_000))
        // Le nom du fichier ne compte pas, seulement ses dossiers.
        assertTrue(isWantedAudio("$sd/Music/Recordings.mp3", 200_000))
    }

    @Test fun `dossiers jusqu'a la racine`() {
        assertEquals(listOf("$sd/Music/a", "$sd/Music", sd), folderChain("$sd/Music/a/x.mp3"))
        assertEquals(listOf("/storage/1A2B-3C4D"), folderChain("/storage/1A2B-3C4D/x.mp3"))
    }
}
