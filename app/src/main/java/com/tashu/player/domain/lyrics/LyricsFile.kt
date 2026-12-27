package com.tashu.player.domain.lyrics

/**
 * Format « lyricsfile » de LRCLIB (YAML) : l'heure de chaque mot, que `syncedLyrics` ne donne pas.
 * Converti en LRC enrichi, le format que le reste de l'appli lit et garde en cache.
 */
object LyricsFile {
    private class Line { var text = ""; var start: Long? = null; var end: Long? = null; val words = ArrayList<Word>() }
    private class Word { var text = ""; var start: Long? = null }

    private val LINE = Regex("""^(- |  )(\w+):(?: (.*))?$""")
    private val WORD = Regex("""^ {2}(- | {2})(\w+):(?: (.*))?$""")

    /** Null si le fichier est illisible ou ne donne l'heure d'aucun mot. */
    fun toEnhancedLrc(yaml: String): String? {
        val lines = ArrayList<Line>()
        var inLines = false
        for (raw in yaml.lineSequence()) {
            if (raw.isNotEmpty() && raw[0] != ' ' && raw[0] != '-') { inLines = raw.trimEnd() == "lines:"; continue }
            if (!inLines) continue
            val word = WORD.matchEntire(raw)
            if (word != null) {
                val line = lines.lastOrNull() ?: return null
                val (dash, key, value) = word.destructured
                if (dash == "- ") line.words += Word()
                val w = line.words.lastOrNull() ?: return null
                when (key) { "text" -> w.text = scalar(value); "start_ms" -> w.start = value.toLongOrNull() }
                continue
            }
            val (dash, key, value) = LINE.matchEntire(raw)?.destructured ?: continue
            if (dash == "- ") lines += Line()
            val line = lines.lastOrNull() ?: return null
            when (key) {
                "text" -> line.text = scalar(value)
                "start_ms" -> line.start = value.toLongOrNull()
                "end_ms" -> line.end = value.toLongOrNull()
            }
        }
        if (lines.none { l -> l.words.any { it.start != null } }) return null
        return lines.filter { it.start != null }.joinToString("\n") { l ->
            val timed = l.words.isNotEmpty() && l.words.all { it.start != null }
            "[${stamp(l.start!!)}]" + if (!timed) l.text
            else l.words.joinToString("") { "<${stamp(it.start!!)}>${it.text}" } + l.end?.let { "<${stamp(it)}>" }.orEmpty()
        }
    }

    private fun stamp(ms: Long) = "%02d:%02d.%03d".format(java.util.Locale.ROOT, ms / 60_000, ms / 1_000 % 60, ms % 1_000)

    private fun scalar(v: String): String = when {
        v.length >= 2 && v.startsWith('\'') && v.endsWith('\'') -> v.substring(1, v.length - 1).replace("''", "'")
        v.length >= 2 && v.startsWith('"') && v.endsWith('"') -> ESCAPE.replace(v.substring(1, v.length - 1)) { m ->
            val e = m.groupValues[1]
            when (e[0]) { 'n', 't', 'r' -> " "; 'u', 'x' -> e.drop(1).toInt(16).toChar().toString(); else -> e }
        }
        else -> v
    }

    private val ESCAPE = Regex("""\\(u[0-9a-fA-F]{4}|x[0-9a-fA-F]{2}|.)""")
}
