package com.tashu.player

import com.tashu.player.domain.lyrics.LrcParser
import com.tashu.player.domain.lyrics.LyricsCandidate
import com.tashu.player.domain.lyrics.LyricsFile
import com.tashu.player.domain.lyrics.LyricsMatcher
import com.tashu.player.domain.lyrics.estimateWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WordSyncTest {
    private val yaml = """
        version: '1.0'
        metadata:
          title: Test
          duration_ms: 200000
        lines:
        - text: I've been: "here"
          start_ms: 27100
          end_ms: 28198
          words:
          - text: 'I''ve '
            start_ms: 27139
          - text: 'been: '
            start_ms: 27528
          - text: "\"here\""
            start_ms: 28130
        - text: Sans minutage
          start_ms: 61000
        plain: |
          - text: piège
    """.trimIndent()

    @Test fun `lyricsfile donne l'heure des mots et la fin de ligne`() {
        val p = LrcParser.parse(LyricsFile.toEnhancedLrc(yaml)!!)
        assertEquals(2, p.lines.size)
        val l = p.lines[0]
        assertEquals("I've been: \"here\"", l.text)
        assertEquals(27100L, l.timeMs)
        assertEquals(28198L, l.endMs)
        assertEquals(listOf(27139L, 27528L, 28130L), l.words.map { it.startMs })
        assertEquals("Sans minutage", p.lines[1].text)
        assertEquals(61000L, p.lines[1].timeMs)
        assertTrue(p.lines[1].words.isEmpty())
    }

    @Test fun `lyricsfile sans mots ou illisible`() {
        assertNull(LyricsFile.toEnhancedLrc("lines:\n- text: a\n  start_ms: 10"))
        assertNull(LyricsFile.toEnhancedLrc("n'importe quoi"))
    }

    @Test fun `estimation, dans l'ordre, dans la ligne, texte intact`() {
        val text = "Encore une fois, extraordinairement"
        val w = estimateWords(text, 1_000, 5_000)
        assertEquals(text, w.joinToString("") { it.text })
        assertEquals(4, w.size)
        assertEquals(1_000L, w.first().startMs)
        assertTrue(w.zipWithNext().all { (a, b) -> a.startMs < b.startMs })
        assertTrue(w.last().startMs < 5_000)
    }

    @Test fun `estimation, japonais caractère par caractère`() {
        assertEquals(listOf("夜", "に", "駆", "け", "る"), estimateWords("夜に駆ける", 0, 1_000).map { it.text })
    }

    @Test fun `mots minutés préférés seulement pour la même version`() {
        fun c(title: String, ms: Long, words: Boolean) =
            LyricsCandidate(title, "Artiste", null, ms, false, if (words) "[00:01.00]<00:01.00>a" else "[00:01.00]a", null)
        val line = c("Chanson", 200_000, false)
        assertEquals(true, LyricsMatcher.best("Chanson", "Artiste", 200_000, listOf(line, c("Chanson", 201_000, true)))!!.candidate.wordSynced)
        assertEquals(false, LyricsMatcher.best("Chanson", "Artiste", 200_000, listOf(line, c("Chanson", 204_000, true)))!!.candidate.wordSynced)
    }
}
