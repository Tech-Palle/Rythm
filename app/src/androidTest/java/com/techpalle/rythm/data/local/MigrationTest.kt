package com.techpalle.rythm.data.local

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val dbs = mutableListOf<String>()

    @After
    fun tearDown() {
        dbs.forEach { context.deleteDatabase(it) }
    }

    private fun createDb(name: String, version: Int, build: (SupportSQLiteDatabase) -> Unit): String {
        dbs += name
        context.deleteDatabase(name)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(version) {
                    override fun onCreate(db: SupportSQLiteDatabase) = build(db)
                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build(),
        )
        helper.writableDatabase.close()
        return name
    }

    private fun openMigrated(name: String): RythmDatabase =
        Room.databaseBuilder(context, RythmDatabase::class.java, name)
            .addMigrations(*RythmDatabase.ALL_MIGRATIONS)
            .build()

    private fun createV1(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `favorite` (`songId` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`songId`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `playlist` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `playlist_item` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `playlistId` INTEGER NOT NULL, `songId` INTEGER NOT NULL, `position` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, `snapshotTitle` TEXT NOT NULL, `snapshotArtist` TEXT NOT NULL, `snapshotDurationMs` INTEGER NOT NULL, `snapshotDisplayName` TEXT NOT NULL, FOREIGN KEY(`playlistId`) REFERENCES `playlist`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_item_playlistId` ON `playlist_item` (`playlistId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_item_playlistId_position` ON `playlist_item` (`playlistId`, `position`)")
    }

    private fun createV2(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `favorite` (`songId` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`songId`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `playlist` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `artworkUri` TEXT)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `playlist_item` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `playlistId` INTEGER NOT NULL, `songId` INTEGER NOT NULL, `position` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, `snapshotTitle` TEXT NOT NULL, `snapshotArtist` TEXT NOT NULL, `snapshotDurationMs` INTEGER NOT NULL, `snapshotDisplayName` TEXT NOT NULL, FOREIGN KEY(`playlistId`) REFERENCES `playlist`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_item_playlistId` ON `playlist_item` (`playlistId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_item_playlistId_position` ON `playlist_item` (`playlistId`, `position`)")
    }

    private fun createV3(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `favorite` (`songId` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`songId`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `playlist` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `artworkUri` TEXT, `description` TEXT NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `playlist_item` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `playlistId` INTEGER NOT NULL, `songId` INTEGER NOT NULL, `position` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, `snapshotTitle` TEXT NOT NULL, `snapshotArtist` TEXT NOT NULL, `snapshotDurationMs` INTEGER NOT NULL, `snapshotDisplayName` TEXT NOT NULL, FOREIGN KEY(`playlistId`) REFERENCES `playlist`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_item_playlistId` ON `playlist_item` (`playlistId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_item_playlistId_position` ON `playlist_item` (`playlistId`, `position`)")
    }

    @Test
    fun migrate1To4_preservesLegacyDataAndBackfillsIds() {
        val name = createDb("m1to4", 1) { db ->
            createV1(db)
            db.execSQL("INSERT INTO favorite(songId, addedAt) VALUES (101, 1000)")
            db.execSQL("INSERT INTO favorite(songId, addedAt) VALUES (202, 2000)")
            db.execSQL("INSERT INTO playlist(id, name, createdAt, updatedAt) VALUES (1, 'Road Trip', 500, 500)")
            db.execSQL("INSERT INTO playlist_item(id, playlistId, songId, position, addedAt, snapshotTitle, snapshotArtist, snapshotDurationMs, snapshotDisplayName) VALUES (10, 1, 101, 0, 600, 'T1', 'A', 30000, 't1.mp3')")
            db.execSQL("INSERT INTO playlist_item(id, playlistId, songId, position, addedAt, snapshotTitle, snapshotArtist, snapshotDurationMs, snapshotDisplayName) VALUES (11, 1, 999, 1, 700, 'Missing', 'A', 30000, 'missing.mp3')")
        }

        val room = openMigrated(name)
        val db = room.openHelper.writableDatabase
        db.execSQL("PRAGMA foreign_keys=OFF")
        db.execSQL("INSERT INTO song(id, media_store_id, volume_name, stable_key, relative_path, display_name, folder_id, title, title_sort, title_letter, artist_id, album_id, album_artist_id, artist_name, album_title, track_no, disc_no, year, duration_ms, size_bytes, mime_type, bitrate_kbps, sample_rate_hz, bit_depth, tech_scanned, kind, date_added, date_modified, first_seen_at, art_state, is_available, missing_since, is_hidden, is_visible) VALUES (1, 101, 'external_primary', 'k1', 'Music', 'a.mp3', 1, 'T1', 't1', 'T', 1, 1, 1, 'A', 'Al', 0, 0, 0, 30000, 1, 'audio/mpeg', 0, NULL, NULL, 0, 'music', 0, 0, 0, 0, 1, NULL, 0, 1)")
        db.execSQL("INSERT INTO song(id, media_store_id, volume_name, stable_key, relative_path, display_name, folder_id, title, title_sort, title_letter, artist_id, album_id, album_artist_id, artist_name, album_title, track_no, disc_no, year, duration_ms, size_bytes, mime_type, bitrate_kbps, sample_rate_hz, bit_depth, tech_scanned, kind, date_added, date_modified, first_seen_at, art_state, is_available, missing_since, is_hidden, is_visible) VALUES (2, 202, 'external_primary', 'k2', 'Music', 'b.mp3', 1, 'T2', 't2', 'T', 1, 1, 1, 'A', 'Al', 0, 0, 0, 30000, 1, 'audio/mpeg', 0, NULL, NULL, 0, 'music', 0, 0, 0, 0, 1, NULL, 0, 1)")
        db.execSQL("UPDATE favorite SET song_id = (SELECT s.id FROM song s WHERE s.media_store_id = favorite.songId LIMIT 1) WHERE song_id IS NULL")
        db.execSQL("UPDATE playlist_item SET song_id = (SELECT s.id FROM song s WHERE s.media_store_id = playlist_item.songId LIMIT 1) WHERE song_id IS NULL")

        db.query("SELECT songId, addedAt, song_id FROM favorite ORDER BY addedAt").use { c ->
            assertTrue(c.moveToFirst()); assertEquals(101L, c.getLong(0)); assertEquals(1000L, c.getLong(1)); assertEquals(1L, c.getLong(2))
            assertTrue(c.moveToNext()); assertEquals(202L, c.getLong(0)); assertEquals(2L, c.getLong(2))
        }
        db.query("SELECT songId, position, snapshotTitle, song_id FROM playlist_item ORDER BY position").use { c ->
            assertTrue(c.moveToFirst()); assertEquals(101L, c.getLong(0)); assertEquals("T1", c.getString(2)); assertEquals(1L, c.getLong(3))
            assertTrue(c.moveToNext()); assertEquals(999L, c.getLong(0)); assertTrue(c.isNull(3))
        }
        db.query("SELECT name, createdAt, updatedAt FROM playlist WHERE id=1").use { c ->
            assertTrue(c.moveToFirst()); assertEquals("Road Trip", c.getString(0)); assertEquals(500L, c.getLong(1)); assertEquals(500L, c.getLong(2))
        }
        db.query("SELECT name FROM sqlite_master WHERE type='table' AND name IN ('song','song_stats','play_event','daily_stats','artist','album','genre','folder','sync_state') ORDER BY name").use { c ->
            val names = mutableListOf<String>(); while (c.moveToNext()) names += c.getString(0)
            assertTrue(names.toString(), names.containsAll(listOf("album","artist","daily_stats","folder","genre","play_event","song","song_stats","sync_state")))
        }
        db.query("PRAGMA table_info(favorite)").use { c ->
            val cols = mutableListOf<String>(); while (c.moveToNext()) cols += c.getString(1)
            assertTrue(cols.contains("songId")); assertTrue(cols.contains("song_id"))
        }
        room.close()
    }

    @Test
    fun migrate2To4_preservesData() {
        val name = createDb("m2to4", 2) { db ->
            createV2(db)
            db.execSQL("INSERT INTO favorite(songId, addedAt) VALUES (77, 1234)")
            db.execSQL("INSERT INTO playlist(id, name, createdAt, updatedAt, artworkUri) VALUES (5, 'P2', 99, 100, NULL)")
            db.execSQL("INSERT INTO playlist_item(id, playlistId, songId, position, addedAt, snapshotTitle, snapshotArtist, snapshotDurationMs, snapshotDisplayName) VALUES (1, 5, 77, 0, 99, 'S', 'A', 1, 's.mp3')")
        }
        val room = openMigrated(name)
        val db = room.openHelper.writableDatabase
        db.query("SELECT songId, song_id FROM favorite").use { c -> assertTrue(c.moveToFirst()); assertEquals(77L, c.getLong(0)); assertTrue(c.isNull(1)) }
        db.query("SELECT songId, song_id, position FROM playlist_item").use { c -> assertTrue(c.moveToFirst()); assertEquals(77L, c.getLong(0)); assertTrue(c.isNull(1)); assertEquals(0, c.getInt(2)) }
        db.query("SELECT name, artworkUri FROM playlist WHERE id=5").use { c -> assertTrue(c.moveToFirst()); assertEquals("P2", c.getString(0)); assertTrue(c.isNull(1)) }
        room.close()
    }

    @Test
    fun migrate3To4_preservesData() {
        val name = createDb("m3to4", 3) { db ->
            createV3(db)
            db.execSQL("INSERT INTO favorite(songId, addedAt) VALUES (55, 4321)")
            db.execSQL("INSERT INTO playlist(id, name, createdAt, updatedAt, artworkUri, description) VALUES (9, 'P3', 1, 2, NULL, 'desc')")
            db.execSQL("INSERT INTO playlist_item(id, playlistId, songId, position, addedAt, snapshotTitle, snapshotArtist, snapshotDurationMs, snapshotDisplayName) VALUES (2, 9, 55, 0, 1, 'S', 'A', 1, 's.mp3')")
        }
        val room = openMigrated(name)
        val db = room.openHelper.writableDatabase
        db.query("SELECT songId, addedAt, song_id FROM favorite").use { c -> assertTrue(c.moveToFirst()); assertEquals(55L, c.getLong(0)); assertEquals(4321L, c.getLong(1)); assertTrue(c.isNull(2)) }
        db.query("SELECT name, description FROM playlist WHERE id=9").use { c -> assertTrue(c.moveToFirst()); assertEquals("P3", c.getString(0)); assertEquals("desc", c.getString(1)) }
        db.query("SELECT songId, song_id FROM playlist_item WHERE id=2").use { c -> assertTrue(c.moveToFirst()); assertEquals(55L, c.getLong(0)); assertTrue(c.isNull(1)) }
        room.close()
    }
}
