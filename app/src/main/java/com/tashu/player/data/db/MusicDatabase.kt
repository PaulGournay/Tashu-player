package com.tashu.player.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TrackEntity::class, AlbumEntity::class, ArtistEntity::class, GenreEntity::class,
        ComposerEntity::class, FolderEntity::class, SmartPlaylistEntity::class, QueueEntity::class,
        LyricsEntity::class, PlayEventEntity::class, ArtistGenreEntity::class, ArtistInfoEntity::class,
        PlaylistEntity::class, PlaylistTrackEntity::class,
    ],
    views = [AlbumView::class],
    version = 10,
    exportSchema = true,
)
abstract class MusicDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun catalogDao(): CatalogDao
    abstract fun folderDao(): FolderDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun queueDao(): QueueDao
    abstract fun lyricsDao(): LyricsDao
    abstract fun playHistoryDao(): PlayHistoryDao
    abstract fun artistGenreDao(): ArtistGenreDao
    abstract fun artistInfoDao(): ArtistInfoDao
}

/** Albums par dossier Drive (titre/artiste calculés par album_view) et table des paroles. SQL figé sur schemas/2.json. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `albums_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `folderId` TEXT NOT NULL, `artworkPath` TEXT)")
        db.execSQL(
            "INSERT INTO albums_new (folderId, artworkPath) SELECT t.folderId, " +
                "(SELECT a.artworkPath FROM tracks t2 JOIN albums a ON a.id = t2.albumId WHERE t2.folderId = t.folderId AND a.artworkPath IS NOT NULL LIMIT 1) " +
                "FROM tracks t GROUP BY t.folderId"
        )
        db.execSQL("UPDATE tracks SET albumId = (SELECT n.id FROM albums_new n WHERE n.folderId = tracks.folderId)")
        db.execSQL("DROP TABLE albums")
        db.execSQL("ALTER TABLE albums_new RENAME TO albums")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_albums_folderId` ON `albums` (`folderId`)")
        db.execSQL(
            "CREATE VIEW `album_view` AS SELECT a.id, a.folderId, a.artworkPath, " +
                "CASE WHEN s.albumTags = 1 AND s.album <> 'Album inconnu' THEN s.album ELSE f.name END AS title, " +
                "COALESCE((SELECT t.albumArtist FROM tracks t WHERE t.albumId = a.id GROUP BY t.albumArtist HAVING COUNT(*) * 2 > s.trackCount), 'Artistes divers') AS artistName, " +
                "s.year, s.trackCount " +
                "FROM albums a " +
                "JOIN (SELECT albumId, COUNT(*) AS trackCount, COUNT(DISTINCT album) AS albumTags, MIN(album) AS album, MAX(year) AS year FROM tracks GROUP BY albumId) s ON s.albumId = a.id " +
                "JOIN folders f ON f.id = a.folderId"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `lyrics` (`trackId` TEXT NOT NULL, `manualText` TEXT, `ignored` INTEGER NOT NULL, `onlineText` TEXT, " +
                "`onlineInstrumental` INTEGER NOT NULL, `onlineFetchedAt` INTEGER, `offsetMs` INTEGER NOT NULL, PRIMARY KEY(`trackId`), " +
                "FOREIGN KEY(`trackId`) REFERENCES `tracks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
    }
}

/** album_view : ajout de dateAdded, playCount, lastPlayedAt, durationMs (tri des albums). */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DROP VIEW IF EXISTS `album_view`")
        db.execSQL("CREATE VIEW `album_view` AS $ALBUM_VIEW_SQL")
    }
}

/** Historique d'écoute (statistiques, Tashu Wrapped, Redécouverte). SQL figé sur schemas/4.json. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `play_history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `trackId` TEXT NOT NULL, " +
                "`albumId` INTEGER, `artist` TEXT NOT NULL, `startedAt` INTEGER NOT NULL, `listenedMs` INTEGER NOT NULL, `durationMs` INTEGER NOT NULL)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_play_history_startedAt` ON `play_history` (`startedAt`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_play_history_albumId` ON `play_history` (`albumId`)")
    }
}

/** Files d'attente : album d'origine et début de la suite automatique. */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `queues` ADD COLUMN `albumId` INTEGER")
        db.execSQL("ALTER TABLE `queues` ADD COLUMN `radioFrom` INTEGER")
    }
}

/** Genres trouvés en ligne : par artiste, et appliqués aux morceaux sans genre utilisable. SQL figé sur schemas/6.json. */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `tracks` ADD COLUMN `onlineGenre` TEXT")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `artist_genres` (`artist` TEXT NOT NULL, `genres` TEXT, `source` TEXT, " +
                "`checkedAt` INTEGER NOT NULL, PRIMARY KEY(`artist`))"
        )
    }
}

/** Photo et résumé des artistes ; radio d'un artiste dans les files. SQL figé sur schemas/7.json. */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `artist_info` (`artist` TEXT NOT NULL, `deezerId` INTEGER, `photoPath` TEXT, " +
                "`photoCheckedAt` INTEGER NOT NULL, `summary` TEXT, `summaryLang` TEXT, `summaryUrl` TEXT, " +
                "`summaryCheckedAt` INTEGER NOT NULL, PRIMARY KEY(`artist`))"
        )
        db.execSQL("ALTER TABLE `queues` ADD COLUMN `radioArtist` TEXT")
    }
}

/** Tempo des morceaux (tag BPM). SQL figé sur schemas/9.json. */
val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `tracks` ADD COLUMN `bpm` REAL")
    }
}

/** album_view : un album du téléphone n'a pas forcément de dossier du même identifiant. */
val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DROP VIEW IF EXISTS `album_view`")
        db.execSQL("CREATE VIEW `album_view` AS $ALBUM_VIEW_SQL")
    }
}

/** Playlists et date des likes. SQL figé sur schemas/8.json. */
val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `tracks` ADD COLUMN `likedAt` INTEGER")
        db.execSQL("CREATE TABLE IF NOT EXISTS `playlists` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `playlist_tracks` (`playlistId` INTEGER NOT NULL, `trackId` TEXT NOT NULL, `position` INTEGER NOT NULL, " +
                "`addedAt` INTEGER NOT NULL, PRIMARY KEY(`playlistId`, `trackId`), " +
                "FOREIGN KEY(`playlistId`) REFERENCES `playlists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
    }
}
