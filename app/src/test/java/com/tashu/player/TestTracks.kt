package com.tashu.player

import com.tashu.player.domain.model.AudioCodec
import com.tashu.player.domain.model.ReplayGainInfo
import com.tashu.player.domain.model.Track

fun testTrack(id: String, title: String, artist: String, album: String = "Album", durationMs: Long = 0, artworkPath: String? = null) = Track(
    id = id, title = title, artist = artist, albumArtist = artist, album = album, albumId = 1, genre = null, genres = emptyList(),
    composer = null, trackNumber = null, discNumber = null, year = null, durationMs = durationMs, mimeType = "audio/mpeg", codec = AudioCodec.MP3,
    bitrateKbps = null, sampleRateHz = null, bitDepth = null, channels = null, sizeBytes = 0, folderId = "f", artworkPath = artworkPath,
    replayGain = ReplayGainInfo(), hasLyrics = false, rating = 0, playCount = 0, lastPlayedAt = null, dateAdded = 0,
)
