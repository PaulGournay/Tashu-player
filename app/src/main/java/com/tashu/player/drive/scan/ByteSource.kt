package com.tashu.player.drive.scan

import java.io.IOException

/** Accès aléatoire aux octets d'un fichier audio, sur Drive ([DriveRangeReader]) ou sur le téléphone. */
interface ByteSource {
    val size: Long

    /** Octets lus, ou -1 au-delà de la fin. */
    fun read(position: Long, dst: ByteArray, offset: Int, length: Int): Int

    fun readFully(position: Long, length: Int): ByteArray {
        val buf = ByteArray(length)
        val n = read(position, buf, 0, length)
        if (n < length) throw IOException("EOF à ${position + n}")
        return buf
    }
}
