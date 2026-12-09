package com.tashu.player.drive.scan

/** Pochette repérée sans la télécharger : les octets [start]..[end] du fichier donnent par [decode] une image de [length] octets. */
class EmbeddedPicture(val start: Long, val end: Long, val length: Int, val decode: (ByteArray) -> ByteArray)

/** Repère la pochette intégrée (FLAC PICTURE, ID3v2.3/2.4 APIC, MP4 covr) : « Front cover » d'abord, sinon la première. */
object EmbeddedPictures {
    /** Le champ de taille d'un bloc FLAC fait 24 bits : aucune pochette FLAC ne dépasse 16 Mio. */
    const val MAX_BYTES = 16 * 1024 * 1024
    private const val FRONT_COVER = 3

    fun locate(read: (Long, Int) -> ByteArray, size: Long): EmbeddedPicture? {
        if (size < 12) return null
        val magic = read(0, 12)
        val pic = when {
            magic.ascii(0, 4) == "fLaC" -> flac(read, size)
            magic.ascii(0, 3) == "ID3" -> id3(read)
            magic.ascii(4, 4) == "ftyp" -> mp4(read, size)
            else -> null
        }
        return pic?.takeIf { it.length in 1..MAX_BYTES }
    }

    private fun raw(start: Long, length: Int) = EmbeddedPicture(start, start + length - 1, length) { it }

    private fun flac(read: (Long, Int) -> ByteArray, size: Long): EmbeddedPicture? {
        var pos = 4L
        var first: EmbeddedPicture? = null
        while (pos + 4 <= size) {
            val h = read(pos, 4)
            val len = (h[1].u() shl 16) or (h[2].u() shl 8) or h[3].u()
            val blockEnd = pos + 4 + len
            if (h[0].u() and 0x7F == 6) {
                var p = pos + 4
                val type = read(p, 4).int(0)
                val mimeLen = read(p + 4, 4).int(0)
                val mime = if (mimeLen in 0..256) read(p + 8, mimeLen).ascii(0, mimeLen) else null
                p += 8 + mimeLen.coerceAtLeast(0)
                val descLen = read(p, 4).int(0)
                p += 4 + descLen.coerceAtLeast(0) + 16
                val dataLen = read(p, 4).int(0)
                p += 4
                if (mime != null && mime != "-->" && descLen >= 0 && dataLen > 0 && p + dataLen <= blockEnd) {
                    val pic = raw(p, dataLen)
                    if (type == FRONT_COVER) return pic
                    if (first == null) first = pic
                }
            }
            if (h[0].u() and 0x80 != 0) break
            pos = blockEnd
        }
        return first
    }

    private fun id3(read: (Long, Int) -> ByteArray): EmbeddedPicture? {
        val h = read(0, 10)
        val major = h[3].u()
        val flags = h[5].u()
        if (major !in 3..4 || (major == 3 && flags and 0x80 != 0)) return null
        val end = 10L + syncsafe(h, 6)
        var p = 10L
        if (flags and 0x40 != 0) p += if (major == 4) syncsafe(read(p, 4), 0) else read(p, 4).int(0) + 4
        var first: EmbeddedPicture? = null
        while (p + 10 <= end) {
            val fh = read(p, 10)
            if (fh[0].toInt() == 0) break
            val size = if (major == 4) syncsafe(fh, 4) else fh.int(4)
            val body = p + 10
            if (size <= 0 || body + size > end) break
            if (fh.ascii(0, 4) == "APIC") apic(read, body, size, major, fh[9].u())?.let { (type, pic) ->
                if (type == FRONT_COVER) return pic
                if (first == null) first = pic
            }
            p = body + size
        }
        return first
    }

    private fun apic(read: (Long, Int) -> ByteArray, body: Long, size: Int, major: Int, f: Int): Pair<Int, EmbeddedPicture>? {
        var q = body
        var decodedLen: Int? = null
        val unsync: Boolean
        if (major == 4) {
            if (f and 0x0C != 0) return null
            if (f and 0x40 != 0) q += 1
            if (f and 0x01 != 0) { decodedLen = syncsafe(read(q, 4), 0); q += 4 }
            unsync = f and 0x02 != 0
            if (unsync && decodedLen == null) return null
        } else {
            if (f and 0xC0 != 0) return null
            if (f and 0x20 != 0) q += 1
            unsync = false
        }
        val rawLen = (body + size - q).toInt()
        if (rawLen <= 0) return null
        val head = read(q, minOf(rawLen, 4096)).let { if (unsync) deunsync(it) else it }
        val (type, offset) = apicHeader(head) ?: return null
        val length = (decodedLen ?: rawLen) - offset
        return type to EmbeddedPicture(q, q + rawLen - 1, length) { b ->
            val d = if (unsync) deunsync(b) else b
            d.copyOfRange(offset, d.size)
        }
    }

    private fun apicHeader(d: ByteArray): Pair<Int, Int>? {
        val enc = d[0].u()
        var i = 1
        while (i < d.size && d[i].toInt() != 0) i++
        if (i + 2 > d.size) return null
        val type = d[i + 1].u()
        i += 2
        if (enc == 1 || enc == 2) {
            while (i + 1 < d.size && (d[i].toInt() != 0 || d[i + 1].toInt() != 0)) i += 2
            i += 2
        } else {
            while (i < d.size && d[i].toInt() != 0) i++
            i += 1
        }
        return if (i <= d.size) type to i else null
    }

    private fun deunsync(b: ByteArray): ByteArray {
        val out = java.io.ByteArrayOutputStream(b.size)
        var i = 0
        while (i < b.size) {
            out.write(b[i].toInt())
            if (b[i].u() == 0xFF && i + 1 < b.size && b[i + 1].toInt() == 0) i++
            i++
        }
        return out.toByteArray()
    }

    private fun mp4(read: (Long, Int) -> ByteArray, size: Long): EmbeddedPicture? {
        val moov = box(read, 0, size, "moov") ?: return null
        val udta = box(read, moov.first, moov.second, "udta") ?: return null
        val meta = box(read, udta.first, udta.second, "meta") ?: return null
        val children = if (read(meta.first + 4, 4).ascii(0, 4) == "hdlr") meta.first else meta.first + 4
        val ilst = box(read, children, meta.second, "ilst") ?: return null
        val covr = box(read, ilst.first, ilst.second, "covr") ?: return null
        val data = box(read, covr.first, covr.second, "data") ?: return null
        val len = data.second - data.first - 8
        return if (len in 1..MAX_BYTES) raw(data.first + 8, len.toInt()) else null
    }

    /** Contenu (début, fin exclue) de la première boîte [name] entre [from] et [to]. */
    private fun box(read: (Long, Int) -> ByteArray, from: Long, to: Long, name: String): Pair<Long, Long>? {
        var p = from
        while (p + 8 <= to) {
            val h = read(p, 8)
            var header = 8L
            var len = h.int(0).toLong() and 0xFFFFFFFFL
            if (len == 1L) {
                len = java.nio.ByteBuffer.wrap(read(p + 8, 8)).long
                header = 16
            } else if (len == 0L) len = to - p
            if (len < header || p + len > to) return null
            if (h.ascii(4, 4) == name) return (p + header) to (p + len)
            p += len
        }
        return null
    }

    private fun syncsafe(b: ByteArray, o: Int) =
        (b[o].u() shl 21) or (b[o + 1].u() shl 14) or (b[o + 2].u() shl 7) or b[o + 3].u()

    private fun ByteArray.int(o: Int) =
        (this[o].u() shl 24) or (this[o + 1].u() shl 16) or (this[o + 2].u() shl 8) or this[o + 3].u()

    private fun Byte.u() = toInt() and 0xFF
    private fun ByteArray.ascii(from: Int, len: Int) =
        if (from + len > size) "" else String(this, from, len, Charsets.ISO_8859_1)
}
